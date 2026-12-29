package com.kusabi;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Lado do servidor da movimentacao Okami: velocidade, queda e avisos. */
@Mod.EventBusSubscriber(modid = KusabiMod.ID)
public class KusabiMovimento {
    static final int PARAR = 0, CORRER = 1, DASH = 2;
    static final double LEVEZA = 0.15D;   // +15% sempre
    static final double CORRIDA = 0.60D;  // +60% correndo

    private static final UUID ID_LEVEZA = UUID.fromString("b1d4c0a2-3f5e-4a7b-9c21-6e8f0a1b2c3d");
    private static final UUID ID_CORRIDA = UUID.fromString("c2e5d1b3-4a6f-4b8c-ad32-7f9a1b2c3d4e");

    // ---------------- Rede ----------------
    public static class Pedido implements IMessage {
        int tipo;
        float angulo;

        public Pedido() {}

        Pedido(int tipo, float angulo) {
            this.tipo = tipo;
            this.angulo = angulo;
        }

        @Override
        public void toBytes(ByteBuf b) {
            b.writeInt(tipo);
            b.writeFloat(angulo);
        }

        @Override
        public void fromBytes(ByteBuf b) {
            tipo = b.readInt();
            angulo = b.readFloat();
        }
    }

    public static class Aviso implements IMessage {
        int id, tipo;
        float angulo;

        public Aviso() {}

        Aviso(int id, int tipo, float angulo) {
            this.id = id;
            this.tipo = tipo;
            this.angulo = angulo;
        }

        @Override
        public void toBytes(ByteBuf b) {
            b.writeInt(id);
            b.writeInt(tipo);
            b.writeFloat(angulo);
        }

        @Override
        public void fromBytes(ByteBuf b) {
            id = b.readInt();
            tipo = b.readInt();
            angulo = b.readFloat();
        }
    }

    public static class ReceberPedido implements IMessageHandler<Pedido, IMessage> {
        @Override
        public IMessage onMessage(final Pedido m, MessageContext ctx) {
            final EntityPlayerMP p = ctx.getServerHandler().player;
            p.getServerWorld().addScheduledTask(() -> aplicar(p, m));
            return null;
        }
    }

    public static class ReceberAviso implements IMessageHandler<Aviso, IMessage> {
        @Override
        public IMessage onMessage(Aviso m, MessageContext ctx) {
            KusabiMovimentoCliente.receber(m.id, m.tipo, m.angulo);
            return null;
        }
    }

    // ---------------- Logica ----------------
    static void aplicar(EntityPlayerMP p, Pedido m) {
        if (!p.getEntityData().getBoolean("okami")) return;
        if (m.tipo == DASH) {
            long agora = p.world.getTotalWorldTime();
            if (agora - p.getEntityData().getLong("ultimoDash") < 8) return;
            p.getEntityData().setLong("ultimoDash", agora);
            KusabiMod.som(p, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.8F);
            ((WorldServer) p.world).spawnParticle(EnumParticleTypes.CLOUD,
                    p.posX, p.posY + 0.4D, p.posZ, 8, 0.25D, 0.3D, 0.25D, 0.02D);
        } else {
            p.getEntityData().setBoolean("correndo", m.tipo == CORRER);
        }
        Aviso a = new Aviso(p.getEntityId(), m.tipo, m.angulo);
        KusabiExtras.rede.sendToAllTracking(a, p);
        KusabiExtras.rede.sendTo(a, p);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.player.world.isRemote) return;
        EntityPlayer p = e.player;
        if (p.ticksExisted % 10 == 0 && p instanceof EntityPlayerMP) {
            p.getEntityData().setBoolean("okami", KusabiExtras.conquista((EntityPlayerMP) p));
        }
        boolean okami = p.getEntityData().getBoolean("okami");
        modificar(p, ID_LEVEZA, LEVEZA, okami);
        modificar(p, ID_CORRIDA, CORRIDA, okami && p.getEntityData().getBoolean("correndo")
                && !KusabiMod.Postura.quebrada(p));
        if (okami && p.getEntityData().getBoolean("correndo")) p.addExhaustion(0.005F);
    }

    private static void modificar(EntityPlayer p, UUID id, double valor, boolean ativo) {
        IAttributeInstance vel = p.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED);
        AttributeModifier atual = vel.getModifier(id);
        if (ativo && atual == null) {
            vel.applyModifier(new AttributeModifier(id, "kusabi", valor, 2).setSaved(false));
        } else if (!ativo && atual != null) {
            vel.removeModifier(atual);
        }
    }

    @SubscribeEvent
    public static void queda(LivingFallEvent e) {
        if (e.getEntityLiving() instanceof EntityPlayer
                && e.getEntityLiving().getEntityData().getBoolean("okami")) {
            e.setDistance(Math.max(0F, e.getDistance() - 2F)); // salto maior sem castigo
        }
    }
}
