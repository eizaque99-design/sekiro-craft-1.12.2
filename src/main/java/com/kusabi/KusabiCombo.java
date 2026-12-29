package com.kusabi;

import io.netty.buffer.ByteBuf;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Combo controlado pelo servidor: cada clique avanca um golpe. */
@Mod.EventBusSubscriber(modid = KusabiMod.ID)
public class KusabiCombo {
    // Uma posicao por golpe (20 ticks = 1 segundo)
    static final int[] DURACAO = {12, 12, 18};
    static final int[] IMPACTO = {6, 6, 10};
    static final float[] DANO = {1.0F, 1.2F, 1.7F};
    static final float[] POSTURA = {8F, 12F, 22F};
    static final int JANELA_COMBO = 14;   // tempo para continuar depois do golpe
    static final double ALCANCE = 3.5D;

    // ---------------- Rede ----------------
    /** Cliente -> servidor: o jogador clicou. */
    public static class Clique implements IMessage {
        int alvo;

        public Clique() {}

        Clique(int alvo) { this.alvo = alvo; }

        @Override
        public void toBytes(ByteBuf b) { b.writeInt(alvo); }

        @Override
        public void fromBytes(ByteBuf b) { alvo = b.readInt(); }
    }

    /** Servidor -> clientes: animar o golpe (etapa -1 = cancelado). */
    public static class Golpe implements IMessage {
        int id;
        int etapa;

        public Golpe() {}

        Golpe(int id, int etapa) {
            this.id = id;
            this.etapa = etapa;
        }

        @Override
        public void toBytes(ByteBuf b) {
            b.writeInt(id);
            b.writeInt(etapa);
        }

        @Override
        public void fromBytes(ByteBuf b) {
            id = b.readInt();
            etapa = b.readInt();
        }
    }

    public static class ReceberClique implements IMessageHandler<Clique, IMessage> {
        @Override
        public IMessage onMessage(final Clique m, MessageContext ctx) {
            final EntityPlayerMP p = ctx.getServerHandler().player;
            p.getServerWorld().addScheduledTask(() -> clicar(p, m.alvo));
            return null;
        }
    }

    public static class ReceberGolpe implements IMessageHandler<Golpe, IMessage> {
        @Override
        public IMessage onMessage(Golpe m, MessageContext ctx) {
            KusabiAnim.receber(m.id, m.etapa);
            return null;
        }
    }

    // ---------------- Logica ----------------
    static boolean podeAtacar(EntityPlayer p) {
        return p.isEntityAlive() && !p.isSpectator() && !p.isHandActive()
                && p.getHeldItemMainhand().getItem() == KusabiMod.KUSABIMARU
                && !KusabiMod.Postura.quebrada(p);
    }

    static void clicar(EntityPlayerMP p, int alvo) {
        if (!podeAtacar(p)) return;
        NBTTagCompound d = p.getEntityData();
        d.setInteger("comboAlvo", alvo);
        long agora = p.world.getTotalWorldTime();
        if (d.getBoolean("comboAtivo")) {
            // guarda no maximo um clique para o proximo golpe
            if (agora - d.getLong("comboInicio") >= 3) d.setBoolean("comboFila", true);
            return;
        }
        long parado = agora - d.getLong("comboFim");
        int etapa = parado >= 0 && parado <= JANELA_COMBO ? d.getInteger("comboProxima") : 0;
        comecar(p, etapa);
    }

    private static void comecar(EntityPlayer p, int etapa) {
        if (etapa < 0 || etapa >= DURACAO.length) etapa = 0;
        NBTTagCompound d = p.getEntityData();
        d.setBoolean("comboAtivo", true);
        d.setBoolean("comboFila", false);
        d.setBoolean("comboFeito", false);
        d.setInteger("comboEtapa", etapa);
        d.setLong("comboInicio", p.world.getTotalWorldTime());
        avisarClientes(p, etapa);
        KusabiMod.som(p, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, etapa == 2 ? 0.7F : 1.2F + etapa * 0.2F);
    }

    private static void avisarClientes(EntityPlayer p, int etapa) {
        if (!(p instanceof EntityPlayerMP)) return;
        Golpe m = new Golpe(p.getEntityId(), etapa);
        KusabiExtras.rede.sendToAllTracking(m, p);
        KusabiExtras.rede.sendTo(m, (EntityPlayerMP) p);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.player.world.isRemote) return;
        EntityPlayer p = e.player;
        NBTTagCompound d = p.getEntityData();
        if (!d.getBoolean("comboAtivo")) return;

        if (!podeAtacar(p)) { // defesa e postura quebrada tem prioridade
            d.setBoolean("comboAtivo", false);
            d.setInteger("comboProxima", 0);
            avisarClientes(p, -1);
            return;
        }
        int etapa = d.getInteger("comboEtapa");
        long passou = p.world.getTotalWorldTime() - d.getLong("comboInicio");
        if (!d.getBoolean("comboFeito") && passou >= IMPACTO[etapa]) {
            d.setBoolean("comboFeito", true);
            acertar(p, etapa);
        }
        if (passou >= DURACAO[etapa] || passou < 0) {
            d.setBoolean("comboAtivo", false);
            d.setLong("comboFim", p.world.getTotalWorldTime());
            d.setInteger("comboProxima", (etapa + 1) % DURACAO.length);
            if (d.getBoolean("comboFila")) comecar(p, d.getInteger("comboProxima"));
        }
    }

    private static boolean naFrente(EntityPlayer p, EntityLivingBase e) {
        if (e == p || e instanceof EntityArmorStand || !e.isEntityAlive()
                || p.getDistance(e) > ALCANCE + e.width / 2 || !p.canEntityBeSeen(e)) return false;
        Vec3d olhar = p.getLookVec();
        Vec3d para = new Vec3d(e.posX - p.posX, 0, e.posZ - p.posZ).normalize();
        return para.dotProduct(new Vec3d(olhar.x, 0, olhar.z).normalize()) > 0.4D;
    }

    /** Alvo travado/apontado primeiro; senao, o mais proximo na frente. */
    private static EntityLivingBase escolher(EntityPlayer p) {
        Entity pedido = p.world.getEntityByID(p.getEntityData().getInteger("comboAlvo"));
        if (pedido instanceof EntityLivingBase && naFrente(p, (EntityLivingBase) pedido)) {
            return (EntityLivingBase) pedido;
        }
        EntityLivingBase melhor = null;
        for (EntityLivingBase e : p.world.getEntitiesWithinAABB(EntityLivingBase.class,
                p.getEntityBoundingBox().grow(ALCANCE))) {
            if (e instanceof IEntityOwnable && ((IEntityOwnable) e).getOwner() == p) continue;
            if (naFrente(p, e) && (melhor == null || p.getDistance(e) < p.getDistance(melhor))) melhor = e;
        }
        return melhor;
    }

    private static void acertar(EntityPlayer p, int etapa) {
        EntityLivingBase alvo = escolher(p);
        if (alvo == null) return;
        ItemStack espada = p.getHeldItemMainhand();
        float dano = (float) p.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue()
                * DANO[etapa] + EnchantmentHelper.getModifierForCreature(espada, alvo.getCreatureAttribute());
        // false = bloqueado, aparado ou invulneravel
        if (!alvo.attackEntityFrom(DamageSource.causePlayerDamage(p), dano)) return;

        KusabiMod.Postura.somar(alvo, POSTURA[etapa]);
        int fogo = EnchantmentHelper.getFireAspectModifier(p);
        if (fogo > 0) alvo.setFire(fogo * 4);
        p.setLastAttackedEntity(alvo);
        p.addExhaustion(0.1F);
        espada.hitEntity(alvo, p);
        if (etapa == 2) {
            alvo.knockBack(p, 0.6F, p.posX - alvo.posX, p.posZ - alvo.posZ);
            alvo.velocityChanged = true;
            KusabiMod.som(p, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 0.8F);
        } else {
            KusabiMod.som(p, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.0F + etapa * 0.3F);
        }
        KusabiMod.faiscas(p, EnumParticleTypes.SWEEP_ATTACK, 1);
    }
}
