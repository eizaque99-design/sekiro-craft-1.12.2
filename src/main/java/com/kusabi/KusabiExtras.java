package com.kusabi;

import io.netty.buffer.ByteBuf;
import net.minecraft.advancements.Advancement;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Lado do servidor: sincronizacao, recuperacao de postura e conquista. */
@Mod.EventBusSubscriber(modid = KusabiMod.ID)
public class KusabiExtras {
    // Ajustes (por tick; 20 ticks = 1 segundo)
    static final float RECUPERA_NORMAL = 0.30F;     // 6 por segundo
    static final float RECUPERA_DEFENDENDO = 1.50F; // 30 por segundo
    static final int PAUSA_APOS_GOLPE = 20;

    static SimpleNetworkWrapper rede;

    static void registrarRede() {
        rede = NetworkRegistry.INSTANCE.newSimpleChannel(KusabiMod.ID);
        rede.registerMessage(Receber.class, Estado.class, 0, Side.CLIENT);
        rede.registerMessage(KusabiCombo.ReceberClique.class, KusabiCombo.Clique.class, 1, Side.SERVER);
        rede.registerMessage(KusabiCombo.ReceberGolpe.class, KusabiCombo.Golpe.class, 2, Side.CLIENT);
        rede.registerMessage(KusabiMovimento.ReceberPedido.class, KusabiMovimento.Pedido.class, 3, Side.SERVER);
        rede.registerMessage(KusabiMovimento.ReceberAviso.class, KusabiMovimento.Aviso.class, 4, Side.CLIENT);
    }

    public static class Estado implements IMessage {
        int id;
        float postura;
        boolean quebrada;
        int okami; // -1 = nao informado, 0 = nao, 1 = sim

        public Estado() {}

        Estado(EntityLivingBase ent, int okami) {
            this.id = ent.getEntityId();
            this.postura = KusabiMod.Postura.get(ent);
            this.quebrada = KusabiMod.Postura.quebrada(ent);
            this.okami = okami;
        }

        @Override
        public void toBytes(ByteBuf b) {
            b.writeInt(id);
            b.writeFloat(postura);
            b.writeBoolean(quebrada);
            b.writeInt(okami);
        }

        @Override
        public void fromBytes(ByteBuf b) {
            id = b.readInt();
            postura = b.readFloat();
            quebrada = b.readBoolean();
            okami = b.readInt();
        }
    }

    public static class Receber implements IMessageHandler<Estado, IMessage> {
        @Override
        public IMessage onMessage(Estado m, MessageContext ctx) {
            KusabiCliente.receber(m);
            return null;
        }
    }

    @SubscribeEvent
    public static void sincronizar(LivingEvent.LivingUpdateEvent e) {
        EntityLivingBase ent = e.getEntityLiving();
        if (ent.world.isRemote) return;
        float postura = KusabiMod.Postura.get(ent);
        boolean quebrada = KusabiMod.Postura.quebrada(ent);
        float marca = quebrada ? -1F : postura;
        if (marca == ent.getEntityData().getFloat("enviado")) return;
        ent.getEntityData().setFloat("enviado", marca);
        Estado m = new Estado(ent, -1);
        rede.sendToAllTracking(m, ent);
        if (ent instanceof EntityPlayerMP) rede.sendTo(m, (EntityPlayerMP) ent);
    }

    @SubscribeEvent
    public static void comecarAVer(PlayerEvent.StartTracking e) {
        Entity alvo = e.getTarget();
        if (alvo instanceof EntityLivingBase && e.getEntityPlayer() instanceof EntityPlayerMP) {
            rede.sendTo(new Estado((EntityLivingBase) alvo, -1), (EntityPlayerMP) e.getEntityPlayer());
        }
    }

    @SubscribeEvent
    public static void tickDoJogador(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.player.world.isRemote) return;
        EntityPlayer p = e.player;
        recuperar(p);
        if (p instanceof EntityPlayerMP && p.ticksExisted % 10 == 0) {
            boolean okami = conquista((EntityPlayerMP) p);
            rede.sendTo(new Estado(p, okami ? 1 : 0), (EntityPlayerMP) p);
        }
    }

    static void recuperar(EntityPlayer p) {
        float atual = KusabiMod.Postura.get(p);
        int pausa = p.getEntityData().getInteger("pausaPostura");
        if (atual > p.getEntityData().getFloat("posturaAntes")) pausa = PAUSA_APOS_GOLPE;
        if (pausa > 0) {
            pausa--;
        } else if (atual > 0 && !KusabiMod.Postura.quebrada(p)) {
            boolean defendendo = p.isHandActive()
                    && p.getActiveItemStack().getItem() == KusabiMod.KUSABIMARU;
            atual = Math.max(0F, atual - (defendendo ? RECUPERA_DEFENDENDO : RECUPERA_NORMAL));
            p.getEntityData().setFloat("postura", atual);
        }
        p.getEntityData().setInteger("pausaPostura", pausa);
        p.getEntityData().setFloat("posturaAntes", atual);
    }

    /** Concede a conquista a quem tem a espada e informa se ja foi desbloqueada. */
    static boolean conquista(EntityPlayerMP p) {
        Advancement a = p.getServer().getAdvancementManager()
                .getAdvancement(new ResourceLocation(KusabiMod.ID, "okami"));
        if (a == null) return false;
        if (p.getAdvancements().getProgress(a).isDone()) return true;
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
            ItemStack s = p.inventory.getStackInSlot(i);
            if (s.getItem() == KusabiMod.KUSABIMARU) {
                p.getAdvancements().grantCriterion(a, "obter");
                return true;
            }
        }
        return false;
    }
}
