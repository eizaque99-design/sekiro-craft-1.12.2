package com.kusabi;

import io.netty.buffer.ByteBuf;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.HashMap;
import net.minecraft.advancements.Advancement;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Encanto de Tomoe e a habilidade Trovao de Tomoe (RMB + LMB, depois LMB). */
@Mod.EventBusSubscriber(modid = KusabiMod.ID)
public class KusabiTrovao {
    static final int ETAPA = 11;              // animacao na tabela de golpes
    static final int JANELA = 50;             // tempo para o segundo clique
    static final int RECARGA = 400;           // 20 s
    static final float DANO = 35F;
    private static final String APRENDIDO = "kusabi_trovao";

    public static final Item ENCANTO = new Item() {
        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand mao) {
            ItemStack s = p.getHeldItem(mao);
            if (w.isRemote) return new ActionResult<>(EnumActionResult.SUCCESS, s);
            if (aprendeu(p)) return recusar(p, s, "Você já domina o Trovão de Tomoe.");
            if (!temEmma((EntityPlayerMP) p)) return recusar(p, s, "Só quem tem a conquista Emma pode consumir.");
            if (!p.inventory.hasItemStack(new ItemStack(KusabiShirasaya.SHIRASAYA))) {
                return recusar(p, s, "Você precisa estar com a Shirasaya.");
            }
            NBTTagCompound t = p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
            t.setBoolean(APRENDIDO, true);
            p.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, t);
            s.shrink(1);
            KusabiMod.som(p, SoundEvents.ENTITY_LIGHTNING_THUNDER, 1.4F);
            p.sendMessage(new TextComponentString(
                    "Trovão de Tomoe aprendido! Defendendo, clique o esquerdo; depois clique de novo."));
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }
    }.setRegistryName(KusabiMod.ID, "encanto_tomoe").setUnlocalizedName("encanto_tomoe").setMaxStackSize(1);

    private static ActionResult<ItemStack> recusar(EntityPlayer p, ItemStack s, String motivo) {
        p.sendMessage(new TextComponentString(motivo));
        return new ActionResult<>(EnumActionResult.FAIL, s);
    }

    private static boolean temEmma(EntityPlayerMP p) {
        Advancement a = p.getServer().getAdvancementManager()
                .getAdvancement(new ResourceLocation(KusabiMod.ID, "emma"));
        return a != null && p.getAdvancements().getProgress(a).isDone();
    }

    private static boolean aprendeu(EntityPlayer p) {
        return p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getBoolean(APRENDIDO);
    }

    @SubscribeEvent
    public static void itens(RegistryEvent.Register<Item> e) {
        e.getRegistry().register(ENCANTO);
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public static void modelos(ModelRegistryEvent e) {
        ModelLoader.setCustomModelResourceLocation(ENCANTO, 0,
                new ModelResourceLocation(ENCANTO.getRegistryName(), "inventory"));
    }

    // ---------------- Rede ----------------
    public static class Pedido implements IMessage {
        public Pedido() {}

        @Override
        public void toBytes(ByteBuf b) {}

        @Override
        public void fromBytes(ByteBuf b) {}
    }

    public static class Receber implements IMessageHandler<Pedido, IMessage> {
        @Override
        public IMessage onMessage(Pedido m, MessageContext ctx) {
            final EntityPlayerMP p = ctx.getServerHandler().player;
            p.getServerWorld().addScheduledTask(() -> {
                if (!segundoClique(p)) preparar(p);
            });
            return null;
        }
    }

    // ---------------- Logica ----------------
    private static final class Estado {
        long preparado = -1000, inicio = -1, recargaAte, semQuedaAte;
        double dx, dz, x, y, z, chao; // chao = altura de onde saltou
        int passos;
        final Set<Integer> atingidos = new HashSet<>();
    }

    private static final Map<UUID, Estado> estados = new HashMap<>();

    private static Estado estado(EntityPlayer p) {
        Estado s = estados.get(p.getUniqueID());
        if (s == null) estados.put(p.getUniqueID(), s = new Estado());
        return s;
    }

    private static boolean apto(EntityPlayer p) {
        return p.isEntityAlive() && !p.isSpectator() && aprendeu(p) && !KusabiMod.Postura.quebrada(p)
                && KusabiBraco.caido(p) == 0
                && p.getHeldItemMainhand().getItem() == KusabiShirasaya.SHIRASAYA;
    }

    /** Primeiro passo: RMB + LMB deixa o trovao preparado. */
    private static void preparar(EntityPlayerMP p) {
        if (!apto(p) || !p.isHandActive()) return;
        Estado s = estado(p);
        long agora = p.getServer().getTickCounter();
        if (agora < s.recargaAte) {
            p.sendStatusMessage(new TextComponentString(
                    "Trovão recarregando: " + ((s.recargaAte - agora) / 20 + 1) + " s"), true);
            return;
        }
        s.preparado = agora;
        KusabiMod.som(p, SoundEvents.ENTITY_LIGHTNING_IMPACT, 1.8F);
        p.sendStatusMessage(new TextComponentString("Trovão preparado! Clique de novo."), true);
    }

    /** Segundo passo: LMB. Devolve true se o clique foi usado pelo trovao. */
    static boolean segundoClique(EntityPlayerMP p) {
        Estado s = estados.get(p.getUniqueID());
        if (s == null) return false;
        if (s.inicio >= 0) return true; // ja esta executando
        long agora = p.getServer().getTickCounter();
        if (agora - s.preparado > JANELA || agora - s.preparado < 2 || !apto(p)) return false;
        s.preparado = -1000;
        s.inicio = agora;
        s.recargaAte = agora + RECARGA;
        s.semQuedaAte = agora + 120;
        s.passos = 0;
        s.chao = p.posY;
        p.getEntityData().setBoolean("comboAtivo", false);
        p.getEntityData().setBoolean("kusabiNoAr", true);
        p.stopActiveHand();
        p.motionX = p.motionZ = 0D;
        p.motionY = 0.9D;
        p.velocityChanged = true;
        KusabiCombo.Golpe anim = new KusabiCombo.Golpe(p.getEntityId(), ETAPA);
        KusabiExtras.rede.sendToAllTracking(anim, p);
        KusabiExtras.rede.sendTo(anim, p);
        return true;
    }

    private static void soltar(EntityPlayer p) {
        if (p.getEntityData().getBoolean("kusabiNoAr")) {
            p.setNoGravity(false);
            p.getEntityData().setBoolean("kusabiNoAr", false);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP p = (EntityPlayerMP) e.player;
        Estado s = estados.get(p.getUniqueID());
        if (s == null || s.inicio < 0) {
            soltar(p); // ex.: saiu do mundo no meio do salto
            if (s != null && s.passos > 0) avancar(p, s);
            return;
        }
        long t = p.getServer().getTickCounter() - s.inicio;
        p.fallDistance = 0F;
        if (!apto(p)) {
            s.inicio = -1;
            soltar(p);
            return;
        }
        WorldServer w = p.getServerWorld();
        if (t == 9) { // para no alto segurando a espada com as duas maos
            p.setNoGravity(true);
            p.motionY = 0D;
            p.velocityChanged = true;
        }
        if (t >= 9 && t < 24) {
            w.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, p.posX, p.posY + 2.4D, p.posZ,
                    6, 0.3D, 0.6D, 0.3D, 0.05D);
        }
        if (t == 15) {
            w.addWeatherEffect(new EntityLightningBolt(w, p.posX, p.posY + 1D, p.posZ, true));
        }
        if (t == 24) { // redireciona o raio para a frente
            double rad = Math.toRadians(p.rotationYaw);
            s.dx = -Math.sin(rad);
            s.dz = Math.cos(rad);
            s.x = p.posX;
            s.y = s.chao + 1.1D; // na altura do peito de quem esta no chao
            s.z = p.posZ;
            s.passos = 20;
            s.atingidos.clear();
            s.inicio = -1;
            soltar(p);
            KusabiMod.som(p, SoundEvents.ENTITY_LIGHTNING_THUNDER, 1.6F);
            KusabiMod.som(p, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.6F);
        }
    }

    /** Corte horizontal de relampagos que avanca e vai abrindo. */
    private static void avancar(EntityPlayerMP p, Estado s) {
        s.passos--;
        s.x += s.dx * 1.1D;
        s.z += s.dz * 1.1D;
        WorldServer w = p.getServerWorld();
        double meia = 2D + (20 - s.passos) * 0.12D;
        for (double l = -meia; l <= meia; l += 0.35D) {
            double curva = Math.cos(l / meia * Math.PI / 2D) * 1.3D;
            double px = s.x - s.dz * l + s.dx * curva, pz = s.z + s.dx * l + s.dz * curva;
            w.spawnParticle(EnumParticleTypes.END_ROD, px, s.y, pz, 1, 0.03D, 0.06D, 0.03D, 0D);
            w.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, px, s.y, pz, 1, 0.1D, 0.25D, 0.1D, 0.02D);
        }
        for (EntityLivingBase alvo : w.getEntitiesWithinAABB(EntityLivingBase.class,
                p.getEntityBoundingBox().grow(30D, 6D, 30D))) {
            // nao fere jogadores (parceiros), pets do dono nem suportes de armadura
            if (alvo instanceof EntityPlayer || alvo instanceof EntityArmorStand
                    || alvo instanceof IEntityOwnable && ((IEntityOwnable) alvo).getOwner() == p) continue;
            double ax = alvo.posX - s.x, az = alvo.posZ - s.z;
            double frente = ax * s.dx + az * s.dz, lado = az * s.dx - ax * s.dz;
            if (Math.abs(frente) > 1.4D || Math.abs(lado) > meia + alvo.width / 2
                    || alvo.posY > s.y + 3D || alvo.posY + alvo.height < s.y - 3D
                    || !s.atingidos.add(alvo.getEntityId())) continue;
            if (alvo.attackEntityFrom(new EntityDamageSourceIndirect("kusabiTrovao", null, p), DANO)) {
                KusabiMod.Postura.somar(alvo, 50F);
            }
        }
    }

    @SubscribeEvent
    public static void queda(LivingFallEvent e) {
        if (!(e.getEntityLiving() instanceof EntityPlayerMP)) return;
        Estado s = estados.get(e.getEntityLiving().getUniqueID());
        if (s != null && ((EntityPlayerMP) e.getEntityLiving()).getServer().getTickCounter() < s.semQuedaAte) {
            e.setCanceled(true);
        }
    }
}
