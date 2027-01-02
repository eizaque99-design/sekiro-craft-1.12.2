package com.kusabi;

import io.netty.buffer.ByteBuf;
import net.minecraft.enchantment.EnchantmentHelper;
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
    // 1 diagonal desce | 2 diagonal sobe | 3 giro | 4 corte para tras | 5 vertical
    static final int[] DURACAO = {8, 8, 11, 8, 16, 16, 20, 11, 12, 11, 18, 36};
    static final int[] IMPACTO = {4, 4, 6, 4, 9, 9, 11, 6, 7, 6, 11, 24};
    static final float[] DANO = {1.0F, 1.1F, 1.3F, 1.2F, 2.0F, 1F, 1F, 1.1F, 1.2F, 1.8F, 2.4F};
    static final float[] POSTURA = {8F, 10F, 14F, 12F, 30F, 60F, 60F, 9F, 9F, 20F, 28F};
    static final int JANELA_COMBO = 14;   // tempo para continuar depois do golpe
    static final double ALCANCE = 4.2D;
    static final int GIRO = 2;            // 3o ataque: acerta em volta
    static final int FINAL = 4;
    static final int SHIRA = 7;           // 7 a 10: combo da Shirasaya (o 4o vem da arvore)

    static boolean mortal(int etapa) { return etapa == MORTAL || etapa == MORTAL + 1; }
    static final int TOTAL_KUSABI = 5;    // golpes do combo da Kusabimaru
    static final int MORTAL = 5;          // 5 e 6: o X da Lamina Mortal
    static final float DANO_MORTAL = 40F; // por corte
    static final int RECARGA_MORTAL = 300; // 15 s, depois do 2o corte
    static final int JANELA_MORTAL = 24;   // tempo para clicar o 2o corte
    static final double ALCANCE_MORTAL = 7.0D;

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
    static boolean podeAtacar(EntityPlayer p, int etapa) {
        boolean mortalPermitida = !mortal(etapa)
                || (p.getEntityData().getBoolean("kusabi_mortal_desbloqueada")
                && p.getEntityData().getBoolean("kusabi_mortal_equipada")
                && p.getEntityData().getBoolean("kusabi_mortal_troca_ativa"));
        return mortalPermitida && p.isEntityAlive() && !p.isSpectator() && !p.isHandActive()
                && p.getHeldItemMainhand().getItem()
                        == (mortal(etapa) ? KusabiLamina.LAMINA
                                : etapa >= SHIRA ? KusabiShirasaya.SHIRASAYA : KusabiMod.KUSABIMARU)
                && !KusabiMod.Postura.quebrada(p) && KusabiBraco.caido(p) == 0;
    }

    static void clicar(EntityPlayerMP p, int alvo) {
        if (KusabiTrovao.segundoClique(p)) return; // trovao preparado tem prioridade
        boolean mortal = p.getHeldItemMainhand().getItem() == KusabiLamina.LAMINA;
        int base = p.getHeldItemMainhand().getItem() == KusabiShirasaya.SHIRASAYA ? SHIRA : 0;
        if (!podeAtacar(p, mortal ? MORTAL : base)) return;
        NBTTagCompound d = p.getEntityData();
        d.setInteger("comboAlvo", alvo);
        long agora = p.world.getTotalWorldTime();
        if (d.getBoolean("comboAtivo")) {
            // guarda no maximo um clique para o proximo golpe
            if (agora - d.getLong("comboInicio") >= 1) d.setBoolean("comboFila", true);
            return;
        }
        if (mortal) {
            if (p.getCooldownTracker().hasCooldown(KusabiLamina.LAMINA)) return;
            boolean segundo = d.getBoolean("mortalPendente") && agora - d.getLong("comboFim") <= JANELA_MORTAL;
            comecar(p, segundo ? MORTAL + 1 : MORTAL);
            return;
        }
        long parado = agora - d.getLong("comboFim");
        int etapa = parado >= 0 && parado <= JANELA_COMBO ? d.getInteger("comboProxima") : base;
        int total = base == SHIRA ? KusabiShirasaya.golpes(p) : TOTAL_KUSABI;
        if (etapa < base || etapa >= base + total) etapa = base;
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
        if (etapa == MORTAL) d.setBoolean("mortalPendente", true);
        if (mortal(etapa) && p instanceof EntityPlayerMP) KusabiHabilidades.marcarGolpe((EntityPlayerMP) p);
        if (etapa == MORTAL + 1) recarregar(p);
        avisarClientes(p, etapa);
        KusabiMod.som(p, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, etapa == FINAL ? 0.6F : etapa >= SHIRA ? 1.7F : 1.2F + etapa * 0.15F);
    }

    private static void recarregar(EntityPlayer p) {
        p.getEntityData().setBoolean("mortalPendente", false);
        p.getCooldownTracker().setCooldown(KusabiLamina.LAMINA, RECARGA_MORTAL);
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
        if (!d.getBoolean("comboAtivo")) {
            // quem nao deu o 2o corte a tempo tambem entra em recarga
            if (d.getBoolean("mortalPendente")
                    && p.world.getTotalWorldTime() - d.getLong("comboFim") > JANELA_MORTAL) recarregar(p);
            return;
        }

        if (!podeAtacar(p, d.getInteger("comboEtapa"))) { // defesa e postura quebrada tem prioridade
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
            d.setInteger("comboProxima", etapa == MORTAL ? MORTAL + 1 : etapa == MORTAL + 1 ? 0
                    : etapa >= SHIRA ? SHIRA + (etapa - SHIRA + 1) % KusabiShirasaya.golpes(p)
                    : (etapa + 1) % TOTAL_KUSABI);
            if (etapa != MORTAL + 1 && d.getBoolean("comboFila")) comecar(p, d.getInteger("comboProxima"));
        }
    }

    private static double alcance(int etapa) {
        return mortal(etapa) ? ALCANCE_MORTAL : etapa >= SHIRA ? 4.8D : ALCANCE;
    }

    /** O giro pega em volta; os outros golpes pegam um arco largo na frente. */
    private static boolean atingivel(EntityPlayer p, EntityLivingBase e, int etapa) {
        if (e == p || e instanceof EntityArmorStand || !e.isEntityAlive()
                || p.getDistance(e) > alcance(etapa) + e.width / 2 || !p.canEntityBeSeen(e)) return false;
        if (e instanceof IEntityOwnable && ((IEntityOwnable) e).getOwner() == p) return false;
        if (etapa == GIRO || etapa == SHIRA + 1) return true; // giros pegam em volta
        Vec3d olhar = p.getLookVec();
        Vec3d para = new Vec3d(e.posX - p.posX, 0, e.posZ - p.posZ).normalize();
        double minimo = etapa == FINAL || etapa == SHIRA + 3 ? 0.7D : 0.25D;
        return para.dotProduct(new Vec3d(olhar.x, 0, olhar.z).normalize()) > minimo;
    }

    private static void acertar(EntityPlayer p, int etapa) {
        KusabiMod.faiscas(p, EnumParticleTypes.SWEEP_ATTACK, etapa == GIRO || etapa == SHIRA + 1 ? 4 : 1);
        boolean acertou = false;
        for (EntityLivingBase e : p.world.getEntitiesWithinAABB(EntityLivingBase.class,
                p.getEntityBoundingBox().grow(alcance(etapa)))) {
            if (atingivel(p, e, etapa)) acertou |= ferir(p, e, etapa);
        }
        if (mortal(etapa)) KusabiMod.som(p, SoundEvents.ENTITY_LIGHTNING_IMPACT, 0.6F);
        if (!acertou) return;
        p.addExhaustion(0.1F);
        if (etapa == FINAL) {
            KusabiMod.som(p, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 0.8F);
            KusabiMod.som(p, SoundEvents.BLOCK_ANVIL_LAND, 0.9F);
        } else {
            KusabiMod.som(p, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, etapa >= SHIRA ? 1.5F : 1.0F + etapa * 0.15F);
        }
    }

    private static boolean ferir(EntityPlayer p, EntityLivingBase alvo, int etapa) {
        ItemStack espada = p.getHeldItemMainhand();
        float base = mortal(etapa) ? DANO_MORTAL
                : (float) p.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue() * DANO[etapa];
        float dano = base + EnchantmentHelper.getModifierForCreature(espada, alvo.getCreatureAttribute());
        alvo.hurtResistantTime = 0; // golpes rapidos do combo tambem contam
        // false = bloqueado, aparado ou invulneravel
        if (!alvo.attackEntityFrom(DamageSource.causePlayerDamage(p), dano)) return false;

        KusabiMod.Postura.somar(alvo, POSTURA[etapa]);
        int fogo = EnchantmentHelper.getFireAspectModifier(p);
        if (fogo > 0) alvo.setFire(fogo * 4);
        p.setLastAttackedEntity(alvo);
        espada.hitEntity(alvo, p);
        if (etapa == FINAL || etapa >= SHIRA + 2) { // golpes finais empurram
            alvo.knockBack(p, 0.8F, p.posX - alvo.posX, p.posZ - alvo.posZ);
            alvo.velocityChanged = true;
        }
        return true;
    }
}
