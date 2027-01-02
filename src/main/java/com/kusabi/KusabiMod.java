package com.kusabi;

import java.util.Collections;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.*;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.common.registry.EntityRegistry;

@Mod(modid = KusabiMod.ID, name = "Kusabimaru", version = "2.2")
@Mod.EventBusSubscriber(modid = KusabiMod.ID)
public class KusabiMod {
    public static final String ID = "kusabi";

    // Ajustes (20 ticks = 1 segundo)
    static final int JANELA_PARRY = 6;             // 0,3 s
    static final int ESPERA_NOVO_PARRY = 8;        // evita spam do botao
    static final int INTERVALO_BLOQUEIO = 10;      // evita dano de postura repetido
    static final float POSTURA_PARRY = 35F;
    static final float POSTURA_POR_DANO = 6F;
    static final float TETO_POR_GOLPE = 60F;        // um golpe nunca quebra sozinho
    static final float MULTIPLICADOR = 2.5F;

    public static final Item KUSABIMARU = new ItemKusabimaru();
    public static final Item PROTESE_SHINOBI = new ItemProthese();
    public static final Item KATANA_ERRANTE = new ItemKatanaErrante();
    public static final Potion QUEBRADA = new EfeitoQuebrada();

    @Mod.EventHandler
    public void preIniciar(FMLPreInitializationEvent e) {
        KusabiConfig.carregar(e.getSuggestedConfigurationFile());
        // renderizador de entidade precisa ser registrado aqui, antes do init
        if (e.getSide().isClient()) KusabiSamuraiRender.registrar();
        EntityRegistry.registerModEntity(new ResourceLocation(ID, "samurai_errante"),
                EntitySamuraiErrante.class, "samurai_errante", 2, this, 64, 3, true,
                0x29252A, 0x8C2424);
    }

    @Mod.EventHandler
    public void iniciar(FMLInitializationEvent e) {
        KusabiExtras.registrarRede();
        GameRegistry.registerWorldGenerator(new KusabiMundo(), 10);
        GameRegistry.registerWorldGenerator(new KusabiConstrucoes(), 20);
        KusabiBraco.registrarRede();
        if (e.getSide().isClient()) KusabiCliente.iniciar();
    }

    @Mod.EventHandler
    public void registrarComandos(FMLServerStartingEvent e) {
        e.registerServerCommand(new KusabiComando());
    }

    // ---------------- Registro ----------------
    @SubscribeEvent
    public static void itens(RegistryEvent.Register<Item> e) {
        e.getRegistry().register(KUSABIMARU);
        e.getRegistry().register(PROTESE_SHINOBI);
        e.getRegistry().register(KATANA_ERRANTE);
    }

    @SubscribeEvent
    public static void efeitos(RegistryEvent.Register<Potion> e) {
        e.getRegistry().register(QUEBRADA);
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public static void modelos(ModelRegistryEvent e) {
        ModelLoader.setCustomModelResourceLocation(KUSABIMARU, 0,
                new ModelResourceLocation(KUSABIMARU.getRegistryName(), "inventory"));
        ModelLoader.setCustomModelResourceLocation(PROTESE_SHINOBI, 0,
                new ModelResourceLocation(PROTESE_SHINOBI.getRegistryName(), "inventory"));
        ModelLoader.setCustomModelResourceLocation(KATANA_ERRANTE, 0,
                new ModelResourceLocation(KATANA_ERRANTE.getRegistryName(), "inventory"));
    }

    // ---------------- Item ----------------
    public static class ItemKusabimaru extends ItemSword {
        ItemKusabimaru() {
            this("kusabimaru");
        }

        /** Outras katanas com a mesma defesa e parry usam este construtor. */
        protected ItemKusabimaru(String nome) {
            super(ToolMaterial.WOOD);
            setRegistryName(ID, nome);
            setUnlocalizedName(nome);
            setCreativeTab(CreativeTabs.COMBAT);
            addPropertyOverride(new ResourceLocation("blocking"), (stack, world, ent) ->
                    ent != null && ent.isHandActive() && ent.getActiveItemStack() == stack ? 1F : 0F);
        }

        // Durabilidade infinita (tambem conserta espadas ja usadas)
        @Override
        public int getDamage(ItemStack stack) { return 0; }

        @Override
        public void setDamage(ItemStack stack, int damage) { super.setDamage(stack, 0); }

        @Override
        public boolean isDamageable() { return false; }

        @Override
        public boolean showDurabilityBar(ItemStack stack) { return false; }

        @Override
        public EnumAction getItemUseAction(ItemStack stack) { return EnumAction.BLOCK; }

        @Override
        public int getMaxItemUseDuration(ItemStack stack) { return 72000; }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer p, EnumHand hand) {
            ItemStack stack = p.getHeldItem(hand);
            if (Postura.quebrada(p)) return new ActionResult<>(EnumActionResult.FAIL, stack);
            long desdeSoltar = world.getTotalWorldTime() - p.getEntityData().getLong("soltou");
            p.getEntityData().setBoolean("semParry", desdeSoltar < ESPERA_NOVO_PARRY);
            p.setActiveHand(hand);
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }

        @Override
        public void onPlayerStoppedUsing(ItemStack stack, World world, EntityLivingBase ent, int timeLeft) {
            ent.getEntityData().setLong("soltou", world.getTotalWorldTime());
        }
    }


    /** Katana exclusiva do Samurai Errante; visual e postura de bloqueio proprios. */
    public static class ItemKatanaErrante extends ItemSword {
        ItemKatanaErrante() {
            super(ToolMaterial.WOOD);
            setRegistryName(ID, "katana_errante");
            setUnlocalizedName("katana_errante");
            setCreativeTab(CreativeTabs.COMBAT);
        }

        @Override public EnumAction getItemUseAction(ItemStack stack) { return EnumAction.BLOCK; }
        @Override public int getMaxItemUseDuration(ItemStack stack) { return 72000; }
        @Override public int getDamage(ItemStack stack) { return 0; }
        @Override public void setDamage(ItemStack stack, int damage) { super.setDamage(stack, 0); }
        @Override public boolean isDamageable() { return false; }
        @Override public boolean showDurabilityBar(ItemStack stack) { return false; }
    }

    /** Item instalavel: consome a unidade e substitui o estado de ausencia do antebraco. */
    public static class ItemProthese extends Item {
        ItemProthese() {
            setRegistryName(ID, "protese_shinobi");
            setUnlocalizedName("protese_shinobi");
            setCreativeTab(CreativeTabs.TOOLS);
            setMaxStackSize(1);
        }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
            ItemStack stack = player.getHeldItem(hand);
            if (!world.isRemote && (!KusabiBraco.semBraco(player) || !KusabiExtras.podeInstalarProthese(player))) {
                player.sendStatusMessage(
                        new TextComponentString("A prótese não pode ser instalada neste estado."), true);
                return new ActionResult<>(EnumActionResult.FAIL, stack);
            }
            if (world.isRemote) return new ActionResult<>(EnumActionResult.SUCCESS, stack);

            player.getEntityData().setBoolean("kusabi_sekiro_protese", true);
            stack.shrink(1);
            KusabiBraco.restaurar((net.minecraft.entity.player.EntityPlayerMP) player);
            KusabiExtras.sincronizarBraco(player);
            player.sendMessage(new TextComponentString("A Prótese Shinobi foi instalada. Seu braço agora está revestido e a segunda mão está funcional."));
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
    }

    // ---------------- Postura (reutilizavel por outras armas) ----------------
    public static class Postura {
        public static final float MAX = 100F;          // mobs
        public static final float MAX_JOGADOR = 300F;
        public static final int TEMPO_QUEBRADA = 46; // 2,3 s

        public static float get(EntityLivingBase ent) {
            return ent.getEntityData().getFloat("postura");
        }

        public static float max(EntityLivingBase ent) {
            return ent instanceof EntityPlayer ? MAX_JOGADOR
                    : ent instanceof KusabiTomoe ? KusabiTomoe.POSTURA_MAXIMA : MAX;
        }

        public static boolean quebrada(Entity ent) {
            if (ent.getEntityData().getInteger("quebrado") > 0) return true;
            // O efeito de pocao avisa o cliente do proprio jogador
            return ent instanceof EntityLivingBase && ((EntityLivingBase) ent).isPotionActive(QUEBRADA);
        }

        public static void somar(EntityLivingBase ent, float valor) {
            if (ent.world.isRemote || quebrada(ent)) return;
            float nova = Math.min(max(ent), get(ent) + valor);
            ent.getEntityData().setFloat("postura", nova);
            if (nova < max(ent)) return;
            ent.getEntityData().setInteger("quebrado", TEMPO_QUEBRADA);
            ent.resetActiveHand();
            PotionEffect efeito = new PotionEffect(QUEBRADA, TEMPO_QUEBRADA, 0);
            efeito.setCurativeItems(Collections.<ItemStack>emptyList()); // leite nao cura
            ent.addPotionEffect(efeito);
            som(ent, SoundEvents.ENTITY_ITEM_BREAK, 0.6F);
        }

        static void atualizar(EntityLivingBase ent) {
            int t = ent.getEntityData().getInteger("quebrado");
            if (t <= 0) return;
            ent.getEntityData().setInteger("quebrado", t - 1);
            if (t == 1) ent.getEntityData().setFloat("postura", 0F);
        }
    }

    public static class EfeitoQuebrada extends Potion {
        EfeitoQuebrada() {
            super(true, 0x8B0000);
            setRegistryName(ID, "postura_quebrada");
            setPotionName("effect.kusabi.quebrada");
            registerPotionAttributeModifier(SharedMonsterAttributes.MOVEMENT_SPEED,
                    "7f3b2c1a-5d4e-4f6a-9b8c-1a2b3c4d5e6f", -0.95D, 2);
        }
    }

    // ---------------- Combate ----------------
    @SubscribeEvent
    public static void aoSerAtacado(LivingAttackEvent e) {
        EntityLivingBase alvo = e.getEntityLiving();
        if (alvo.world.isRemote) return;
        Entity atacante = e.getSource().getTrueSource();

        if (atacante != null && atacante != alvo && Postura.quebrada(atacante)) {
            e.setCanceled(true);
            return;
        }
        if (alvo instanceof KusabiTomoe && atacante instanceof EntityPlayer
                && e.getSource().getImmediateSource() == atacante && !e.getSource().isExplosion()
                && ((KusabiTomoe) alvo).defender((EntityPlayer) atacante)) {
            e.setCanceled(true); // esquivado, bloqueado ou aparado
            return;
        }
        if (alvo instanceof EntitySamuraiErrante && atacante instanceof EntityPlayer
                && e.getSource().getImmediateSource() == atacante && !e.getSource().isExplosion()
                && ((EntitySamuraiErrante) alvo).defender((EntityPlayer) atacante)) {
            e.setCanceled(true); // bloqueado ou aparado
            return;
        }

        if (!(alvo instanceof EntityPlayer) || atacante == null || atacante == alvo
                || e.getSource().getImmediateSource() == null || e.getSource().isExplosion()) return;
        EntityPlayer p = (EntityPlayer) alvo;
        if (!p.isHandActive() || !(p.getActiveItemStack().getItem() instanceof ItemKusabimaru)) return;

        e.setCanceled(true); // bloqueado: sem perda de vida

        long agora = p.world.getTotalWorldTime();
        if (p.getEntityData().getInteger("ultimoAtacante") == atacante.getEntityId()
                && agora - p.getEntityData().getLong("ultimoBloqueio") < INTERVALO_BLOQUEIO) return;
        p.getEntityData().setInteger("ultimoAtacante", atacante.getEntityId());
        p.getEntityData().setLong("ultimoBloqueio", agora);

        p.knockBack(atacante, 0.15F, atacante.posX - p.posX, atacante.posZ - p.posZ);
        p.velocityChanged = true;

        boolean parry = !p.getEntityData().getBoolean("semParry")
                && p.getItemInUseMaxCount() <= JANELA_PARRY + KusabiShirasaya.janelaExtra(p);
        if (parry) {
            som(p, SoundEvents.BLOCK_ANVIL_LAND, 1.8F);
            KusabiShirasaya.aoAparar(p);
            faiscas(p, EnumParticleTypes.CRIT, 25);
            if (atacante instanceof EntityLivingBase) {
                EntityLivingBase inimigo = (EntityLivingBase) atacante;
                Postura.somar(inimigo, POSTURA_PARRY);
                aviso(p, "PARRY! Postura do inimigo: " + (int) Postura.get(inimigo));
            }
        } else {
            som(p, SoundEvents.ITEM_SHIELD_BLOCK, 1F);
            faiscas(p, EnumParticleTypes.SMOKE_NORMAL, 6);
            Postura.somar(p, Math.min(TETO_POR_GOLPE, e.getAmount() * POSTURA_POR_DANO));
            aviso(p, "Sua postura: " + (int) Postura.get(p));
        }
    }

    @SubscribeEvent
    public static void aoSofrerDano(LivingHurtEvent e) {
        if (e.getEntityLiving().world.isRemote) return;
        if (Postura.quebrada(e.getEntityLiving())) {
            e.setAmount(e.getAmount() * MULTIPLICADOR);
            return;
        }
        if (e.getEntityLiving() instanceof EntitySamuraiErrante
                && e.getSource().getTrueSource() instanceof EntityPlayer) {
            ((EntitySamuraiErrante) e.getEntityLiving()).registrarDanoPostura(
                    Math.min(28F, Math.max(10F, e.getAmount() * 5F)));
        }
    }

    @SubscribeEvent
    public static void aoGolpear(AttackEntityEvent e) {
        if (Postura.quebrada(e.getEntityPlayer())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void aoUsarItem(PlayerInteractEvent.RightClickItem e) {
        if (Postura.quebrada(e.getEntityPlayer())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void aCadaTick(LivingEvent.LivingUpdateEvent e) {
        if (!e.getEntityLiving().world.isRemote) Postura.atualizar(e.getEntityLiving());
    }

    // ---------------- Feedback ----------------
    static void som(EntityLivingBase ent, SoundEvent s, float tom) {
        ent.world.playSound(null, ent.posX, ent.posY, ent.posZ, s, SoundCategory.PLAYERS, 0.7F, tom);
    }

    static void faiscas(EntityLivingBase ent, EnumParticleTypes tipo, int qtd) {
        if (!(ent.world instanceof WorldServer)) return;
        Vec3d olhar = ent.getLookVec();
        ((WorldServer) ent.world).spawnParticle(tipo, ent.posX + olhar.x, ent.posY + 1.2,
                ent.posZ + olhar.z, qtd, 0.2, 0.2, 0.2, 0.1);
    }

    static void aviso(EntityPlayer p, String texto) {
        p.sendStatusMessage(new TextComponentString(texto), true);
    }
}
