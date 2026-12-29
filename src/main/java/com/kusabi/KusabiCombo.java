package com.kusabi;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Combo base de 3 golpes: espere a barra de ataque encher entre um e outro. */
@Mod.EventBusSubscriber(modid = KusabiMod.ID)
public class KusabiCombo {
    static final int JANELA_COMBO = 24;            // 1,2 s para continuar
    static final float FORCA_MINIMA = 0.9F;        // golpe apressado quebra o combo
    static final float[] DANO = {1.0F, 1.2F, 1.7F};
    static final float[] POSTURA = {8F, 12F, 22F};

    @SubscribeEvent
    public static void preparar(AttackEntityEvent e) {
        EntityPlayer p = e.getEntityPlayer();
        if (p.world.isRemote || p.getHeldItemMainhand().getItem() != KusabiMod.KUSABIMARU) return;
        NBTTagCompound d = p.getEntityData();
        if (p.getCooledAttackStrength(0.5F) < FORCA_MINIMA) {
            d.setInteger("comboPasso", 0);
            d.setInteger("comboAlvo", -1);
            return;
        }
        d.setInteger("comboAlvo", e.getTarget().getEntityId());
        d.setLong("comboGolpe", p.world.getTotalWorldTime());
    }

    // LOW: roda depois do multiplicador de postura quebrada
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void aplicar(LivingHurtEvent e) {
        EntityLivingBase alvo = e.getEntityLiving();
        DamageSource fonte = e.getSource();
        if (alvo.world.isRemote || !"player".equals(fonte.getDamageType())
                || !(fonte.getTrueSource() instanceof EntityPlayer)) return;
        EntityPlayer p = (EntityPlayer) fonte.getTrueSource();
        NBTTagCompound d = p.getEntityData();
        long agora = p.world.getTotalWorldTime();
        if (d.getInteger("comboAlvo") != alvo.getEntityId() || d.getLong("comboGolpe") != agora) return;
        d.setInteger("comboAlvo", -1);

        int passo = d.getInteger("comboPasso");
        if (passo >= DANO.length || agora - d.getLong("comboUltimo") > JANELA_COMBO) passo = 0;

        e.setAmount(e.getAmount() * DANO[passo]);
        KusabiMod.Postura.somar(alvo, POSTURA[passo]);
        if (passo == DANO.length - 1) {
            alvo.knockBack(p, 0.6F, p.posX - alvo.posX, p.posZ - alvo.posZ);
            alvo.velocityChanged = true;
            KusabiMod.som(p, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 0.8F);
            KusabiMod.faiscas(p, EnumParticleTypes.SWEEP_ATTACK, 3);
        } else {
            KusabiMod.som(p, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.0F + passo * 0.3F);
        }
        KusabiMod.aviso(p, "Combo " + (passo + 1) + "/" + DANO.length);

        d.setInteger("comboPasso", passo + 1);
        d.setLong("comboUltimo", agora);
    }
}
