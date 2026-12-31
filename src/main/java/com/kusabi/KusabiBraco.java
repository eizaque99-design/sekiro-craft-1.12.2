package com.kusabi;

import io.netty.buffer.ByteBuf;
import net.minecraft.advancements.Advancement;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketTitle;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.StartTracking;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Consequencias do combate (servidor): queda, perda do braco esquerdo e conquista Sekiro. */
@Mod.EventBusSubscriber(modid = KusabiMod.ID)
public class KusabiBraco {
    // Ajustes
    static final float LIMITE_IMPACTO = 2F;     // golpe pesado = 1, comum = 0,34
    static final int MEMORIA_IMPACTO = 200;     // 10 s sem apanhar zera o contador
    static final float VIDA_PARA_PERDER = 10F;  // 5 coracoes
    static final float CHANCE_PERDA = 1F;       // 1 = sempre que a condicao bater
    static final int QUEDA_COMUM = 40, QUEDA_PERDA = 70;

    private static final String CHAVE = "kusabi_sem_braco";
    private static final String PENDENTE = "kusabi_braco_pendente";
    private static final String NA_MORTE = "kusabi_perdeu_na_morte"; // so uma vez
    static SimpleNetworkWrapper rede;

    static void registrarRede() {
        rede = NetworkRegistry.INSTANCE.newSimpleChannel("kusabi_braco");
        rede.registerMessage(Receber.class, Estado.class, 0, Side.CLIENT);
    }

    /** PERSISTED_NBT_TAG sobrevive a morte, dimensao e reinicio. */
    static boolean semBraco(EntityPlayer p) {
        return p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getBoolean(CHAVE);
    }

    private static void definir(EntityPlayer p, boolean valor) {
        NBTTagCompound t = p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        t.setBoolean(CHAVE, valor);
        p.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, t);
    }

    static int caido(EntityPlayer p) {
        return p.getEntityData().getInteger("kusabiCaido");
    }

    /** LivingDamageEvent: depois da armadura e antes de tirar a vida. Defesa e parry nem chegam aqui. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void dano(LivingDamageEvent e) {
        if (!(e.getEntityLiving() instanceof EntityPlayerMP) || e.getAmount() <= 0
                || !(e.getSource().getTrueSource() instanceof KusabiOgro)) return;
        EntityPlayerMP p = (EntityPlayerMP) e.getEntityLiving();
        if (p.isCreative() || p.isSpectator()) return;
        boolean pesado = ((KusabiOgro) e.getSource().getTrueSource()).golpePesado;

        if (pesado && p.getHealth() <= VIDA_PARA_PERDER && !semBraco(p)
                && p.getRNG().nextFloat() < CHANCE_PERDA) {
            e.setAmount(Math.min(e.getAmount(), Math.max(0F, p.getHealth() - 2F))); // o golpe nao mata
            perder(p);
            return;
        }
        if (caido(p) > 0) return; // uma queda por vez
        long agora = p.world.getTotalWorldTime();
        NBTTagCompound n = p.getEntityData();
        float soma = agora - n.getLong("kusabiUltimo") > MEMORIA_IMPACTO ? 0F : n.getFloat("kusabiImpacto");
        soma += pesado ? 1F : 0.34F;
        n.setLong("kusabiUltimo", agora);
        if (soma >= LIMITE_IMPACTO) {
            soma = 0F;
            derrubar(p, QUEDA_COMUM);
        }
        n.setFloat("kusabiImpacto", soma);
    }

    private static void derrubar(EntityPlayerMP p, int ticks) {
        p.resetActiveHand();
        p.getEntityData().setInteger("kusabiCaido", ticks);
        p.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, ticks, 6, false, false));
        KusabiMod.som(p, SoundEvents.ENTITY_PLAYER_BIG_FALL, 0.7F);
        avisar(p, ticks);
    }

    private static void perder(EntityPlayerMP p) {
        definir(p, true);
        p.getEntityData().setBoolean("kusabi_sekiro_protese", false);
        p.getEntityData().setBoolean("kusabi_sekiro_protese_entregue", false);
        KusabiExtras.sincronizarBraco(p);
        derrubar(p, QUEDA_PERDA);
        p.addPotionEffect(new PotionEffect(MobEffects.RESISTANCE, QUEDA_PERDA + 20, 4, false, false));
        if (p.world instanceof WorldServer) {
            WorldServer w = (WorldServer) p.world;
            w.spawnParticle(EnumParticleTypes.CRIT_MAGIC, p.posX, p.posY + 1.2D, p.posZ, 40, 0.3D, 0.3D, 0.3D, 0.4D);
            w.spawnParticle(EnumParticleTypes.SMOKE_LARGE, p.posX, p.posY + 0.3D, p.posZ, 25, 0.6D, 0.1D, 0.6D, 0.02D);
        }
        KusabiMod.som(p, SoundEvents.ENTITY_LIGHTNING_THUNDER, 1.6F);
        p.connection.sendPacket(new SPacketTitle(SPacketTitle.Type.TITLE,
                new TextComponentString("Braço perdido")));
        conquistar(p);
    }

    private static void conquistar(EntityPlayerMP p) {
        Advancement a = p.getServer().getAdvancementManager()
                .getAdvancement(new ResourceLocation(KusabiMod.ID, "sekiro"));
        if (a == null) return;
        for (String c : p.getAdvancements().getProgress(a).getRemaningCriteria()) {
            p.getAdvancements().grantCriterion(a, c);
        }
    }

    /** Para testes (/kusabi braco) e para a futura protese. */
    static void restaurar(EntityPlayerMP p) {
        definir(p, false);
        avisar(p, 0);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.player.world.isRemote) return;
        EntityPlayer p = e.player;
        int t = caido(p);
        if (t > 0) p.getEntityData().setInteger("kusabiCaido", t - 1);
        if (!semBraco(p)) return;
        p.setPrimaryHand(EnumHandSide.RIGHT);
        ItemStack s = p.getHeldItemOffhand();
        if (s.isEmpty()) return;
        p.setHeldItem(EnumHand.OFF_HAND, ItemStack.EMPTY);
        if (!p.inventory.addItemStackToInventory(s)) p.dropItem(s, false);
    }

    // Enquanto caido: nada de atacar ou usar itens. Sem o braco: nada na segunda mao.
    @SubscribeEvent
    public static void atacar(AttackEntityEvent e) {
        if (!e.getEntityPlayer().world.isRemote && caido(e.getEntityPlayer()) > 0) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void usar(PlayerInteractEvent.RightClickItem e) {
        if (bloqueado(e)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void usarNoBloco(PlayerInteractEvent.RightClickBlock e) {
        if (bloqueado(e)) e.setCanceled(true);
    }

    private static boolean bloqueado(PlayerInteractEvent e) {
        EntityPlayer p = e.getEntityPlayer();
        return !p.world.isRemote && (caido(p) > 0 || (e.getHand() == EnumHand.OFF_HAND && semBraco(p)));
    }

    /** Morrer depois de obter Okami custa o braco esquerdo (ao renascer). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void morrer(LivingDeathEvent e) {
        if (!(e.getEntityLiving() instanceof EntityPlayer)) return;
        EntityPlayer p = (EntityPlayer) e.getEntityLiving();
        p.getEntityData().setInteger("kusabiCaido", 0);
        if (!(p instanceof EntityPlayerMP) || semBraco(p) || marca(p, NA_MORTE)) return;
        Advancement okami = ((EntityPlayerMP) p).getServer().getAdvancementManager()
                .getAdvancement(new ResourceLocation(KusabiMod.ID, "okami"));
        if (okami != null && ((EntityPlayerMP) p).getAdvancements().getProgress(okami).isDone()) {
            marcar(p, PENDENTE, true);
        }
    }

    private static boolean marca(EntityPlayer p, String chave) {
        return p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getBoolean(chave);
    }

    private static void marcar(EntityPlayer p, String chave, boolean valor) {
        NBTTagCompound t = p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        t.setBoolean(chave, valor);
        p.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, t);
    }

    /** Para o comando de teste: permite perder de novo ao morrer. */
    static void zerarMorte(EntityPlayer p) {
        marcar(p, NA_MORTE, false);
        marcar(p, PENDENTE, false);
    }

    private static void perderNaMorte(EntityPlayerMP p) {
        marcar(p, PENDENTE, false);
        marcar(p, NA_MORTE, true);
        definir(p, true);
        p.getEntityData().setBoolean("kusabi_sekiro_protese", false);
        p.getEntityData().setBoolean("kusabi_sekiro_protese_entregue", false);
        KusabiExtras.sincronizarBraco(p);
        p.connection.sendPacket(new SPacketTitle(SPacketTitle.Type.TITLE,
                new TextComponentString("Braço perdido")));
        conquistar(p);
    }

    // ---------------- Sincronizacao ----------------
    private static void avisar(EntityPlayerMP p, int queda) {
        Estado m = new Estado(p.getEntityId(), semBraco(p), queda);
        rede.sendTo(m, p);
        for (EntityPlayer outro : ((WorldServer) p.world).getEntityTracker().getTrackingPlayers(p)) {
            rede.sendTo(m, (EntityPlayerMP) outro);
        }
    }

    @SubscribeEvent
    public static void entrar(PlayerEvent.PlayerLoggedInEvent e) {
        avisar((EntityPlayerMP) e.player, 0);
    }

    @SubscribeEvent
    public static void renascer(PlayerEvent.PlayerRespawnEvent e) {
        if (marca(e.player, PENDENTE)) perderNaMorte((EntityPlayerMP) e.player);
        avisar((EntityPlayerMP) e.player, 0);
    }

    @SubscribeEvent
    public static void dimensao(PlayerEvent.PlayerChangedDimensionEvent e) {
        avisar((EntityPlayerMP) e.player, 0);
    }

    @SubscribeEvent
    public static void comecarAVer(StartTracking e) {
        if (e.getTarget() instanceof EntityPlayer) {
            EntityPlayer alvo = (EntityPlayer) e.getTarget();
            rede.sendTo(new Estado(alvo.getEntityId(), semBraco(alvo), caido(alvo)),
                    (EntityPlayerMP) e.getEntityPlayer());
        }
    }

    public static class Estado implements IMessage {
        int id, queda;
        boolean sem;

        public Estado() {
        }

        Estado(int id, boolean sem, int queda) {
            this.id = id;
            this.sem = sem;
            this.queda = queda;
        }

        @Override
        public void fromBytes(ByteBuf b) {
            id = b.readInt();
            sem = b.readBoolean();
            queda = b.readInt();
        }

        @Override
        public void toBytes(ByteBuf b) {
            b.writeInt(id);
            b.writeBoolean(sem);
            b.writeInt(queda);
        }
    }

    public static class Receber implements IMessageHandler<Estado, IMessage> {
        @Override
        public IMessage onMessage(Estado m, MessageContext ctx) {
            KusabiBracoCliente.receber(m.id, m.sem, m.queda);
            return null;
        }
    }
}
