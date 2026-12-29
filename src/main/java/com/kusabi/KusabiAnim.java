package com.kusabi;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

/** Lado do cliente: clique do combo e animacoes do corpo. */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = KusabiMod.ID)
public class KusabiAnim {
    // Pose: braco direito x,y,z | braco esquerdo x,y,z | tronco y | perna direita x | perna esquerda x
    // Cada linha: momento (0 a 1) + pose. Angulos em radianos.
    private static final float[][][] GOLPES = {
        { // 1: diagonal descendente (alto direita -> baixo esquerda)
            {0.00F, -1.00F, -0.10F,  0.10F,  0.00F, 0F, -0.10F,  0.00F,  0.00F, 0.00F},
            {0.30F, -2.70F,  0.60F,  0.50F, -0.60F, 0F, -0.30F,  0.50F,  0.15F, -0.15F},
            {0.55F, -0.90F, -0.60F, -0.10F,  0.50F, 0F, -0.35F, -0.35F, -0.45F, 0.35F},
            {1.00F, -0.45F, -0.75F, -0.25F,  0.60F, 0F, -0.35F, -0.50F, -0.45F, 0.35F},
        },
        { // 2: diagonal ascendente, volta pela mesma trajetoria
            {0.00F, -0.45F, -0.75F, -0.25F,  0.60F, 0F, -0.35F, -0.50F, -0.45F, 0.35F},
            {0.30F, -0.30F, -0.85F, -0.30F,  0.60F, 0F, -0.35F, -0.60F, -0.45F, 0.35F},
            {0.58F, -2.20F,  0.30F,  0.40F,  0.20F, 0F, -0.30F,  0.30F, -0.20F, 0.20F},
            {1.00F, -2.80F,  0.60F,  0.55F, -0.20F, 0F, -0.30F,  0.45F, -0.10F, 0.10F},
        },
        { // 3 (provisorio): corte vertical com as duas maos
            {0.00F, -2.80F,  0.60F,  0.55F, -0.20F, 0F, -0.30F,  0.45F, -0.10F, 0.10F},
            {0.40F, -3.00F, -0.20F,  0.00F, -3.00F, 0.4F, 0F,    0.00F,  0.20F, -0.20F},
            {0.60F, -0.60F, -0.30F,  0.00F, -0.60F, 0.5F, 0F,    0.00F, -0.70F, 0.55F},
            {1.00F, -0.45F, -0.30F,  0.00F, -0.45F, 0.5F, 0F,    0.00F, -0.70F, 0.55F},
        },
    };
    private static final float ENTRADA = 3F;  // ticks para sair da pose anterior
    private static final float SEGURA = 4F;   // ticks parado no fim do golpe
    private static final float SAIDA = 6F;    // ticks para voltar ao normal

    private static final class Anim {
        int etapa, inicio;
        float[] origem;   // pose de onde o golpe partiu (null = pose normal)
        float[] atual;    // ultima pose desenhada
        float peso;
    }

    private static final Map<Integer, Anim> anims = new HashMap<>();

    /** Troca apenas o modelo do jogador; o renderizador e suas camadas continuam. */
    static void instalar() {
        Map<String, RenderPlayer> mapa = Minecraft.getMinecraft().getRenderManager().getSkinMap();
        for (Map.Entry<String, RenderPlayer> r : mapa.entrySet()) {
            ObfuscationReflectionHelper.setPrivateValue(RenderLivingBase.class, r.getValue(),
                    new ModeloOkami("slim".equals(r.getKey())), "field_77045_g"); // mainModel
        }
    }

    static void receber(final int id, final int etapa) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            Entity ent = mc.world == null ? null : mc.world.getEntityByID(id);
            if (!(ent instanceof EntityPlayer)) return;
            Anim a = anims.get(id);
            if (etapa < 0 || etapa >= GOLPES.length) {
                anims.remove(id);
                return;
            }
            Anim nova = new Anim();
            nova.etapa = etapa;
            nova.inicio = ent.ticksExisted;
            nova.origem = a != null && a.peso > 0.5F ? a.atual : null;
            anims.put(id, nova);
            // pequeno avanco no proprio jogador, com colisao normal do jogo
            if (ent == mc.player && ent.onGround) {
                float yaw = ent.rotationYaw * 0.017453292F;
                double forca = etapa == 2 ? 0.30D : 0.18D;
                ent.motionX -= MathHelper.sin(yaw) * forca;
                ent.motionZ += MathHelper.cos(yaw) * forca;
            }
        });
    }

    @SubscribeEvent
    public static void clique(MouseEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP p = mc.player;
        if (p == null || mc.currentScreen != null || !e.isButtonstate() || p.isSpectator()
                || e.getButton() != mc.gameSettings.keyBindAttack.getKeyCode() + 100
                || p.getHeldItemMainhand().getItem() != KusabiMod.KUSABIMARU) return;
        RayTraceResult mira = mc.objectMouseOver;
        int alvo = -1;
        if (mira != null) {
            if (mira.typeOfHit == RayTraceResult.Type.BLOCK) return; // minerar continua normal
            if (mira.typeOfHit == RayTraceResult.Type.ENTITY) {
                if (!(mira.entityHit instanceof EntityLivingBase)) return;
                alvo = mira.entityHit.getEntityId();
            }
        }
        EntityLivingBase travado = KusabiCliente.alvoTravado();
        if (travado != null) alvo = travado.getEntityId();
        e.setCanceled(true);
        KusabiExtras.rede.sendToServer(new KusabiCombo.Clique(alvo));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) {
            anims.clear();
            return;
        }
        for (Map.Entry<Integer, Anim> par : anims.entrySet()) {
            Entity ent = mc.world.getEntityByID(par.getKey());
            if (ent instanceof EntityPlayer
                    && ent.ticksExisted - par.getValue().inicio < KusabiCombo.DURACAO[par.getValue().etapa]) {
                ((EntityPlayer) ent).renderYawOffset = ent.rotationYaw; // corpo acompanha o golpe
            }
        }
    }

    private static float suave(float x) {
        x = MathHelper.clamp(x, 0F, 1F);
        return x * x * (3F - 2F * x);
    }

    private static float[] pose(float[][] quadros, float t) {
        int i = 1;
        while (i < quadros.length - 1 && t > quadros[i][0]) i++;
        float[] a = quadros[i - 1], b = quadros[i];
        float f = suave((t - a[0]) / (b[0] - a[0]));
        float[] r = new float[a.length - 1];
        for (int k = 0; k < r.length; k++) r[k] = a[k + 1] + (b[k + 1] - a[k + 1]) * f;
        return r;
    }

    private static float mistura(float de, float para, float peso) {
        return de + (para - de) * peso;
    }

    public static class ModeloOkami extends ModelPlayer {
        ModeloOkami(boolean bracoFino) {
            super(0F, bracoFino);
        }

        @Override
        public void setRotationAngles(float limbSwing, float limbSwingAmount, float idade,
                                      float yawCabeca, float pitchCabeca, float escala, Entity ent) {
            super.setRotationAngles(limbSwing, limbSwingAmount, idade, yawCabeca, pitchCabeca, escala, ent);
            Anim a = anims.get(ent.getEntityId());
            if (a == null) return;
            float t = Math.max(0F, idade - a.inicio);
            int dur = KusabiCombo.DURACAO[a.etapa];
            float peso = 1F - suave((t - dur - SEGURA) / SAIDA);
            if (peso <= 0F) {
                a.peso = 0F;
                return;
            }
            float[] p = pose(GOLPES[a.etapa], Math.min(1F, t / dur));
            float entrada = suave(t / ENTRADA);
            if (a.origem != null) {
                for (int k = 0; k < p.length; k++) p[k] = mistura(a.origem[k], p[k], entrada);
            } else {
                peso *= entrada;
            }
            if (entrada >= 1F) a.origem = null;
            a.atual = p;
            a.peso = peso;

            float tronco = p[6] * peso;
            bipedBody.rotateAngleY = tronco;
            bipedRightArm.rotationPointX = -MathHelper.cos(tronco) * 5F;
            bipedRightArm.rotationPointZ = MathHelper.sin(tronco) * 5F;
            bipedLeftArm.rotationPointX = MathHelper.cos(tronco) * 5F;
            bipedLeftArm.rotationPointZ = -MathHelper.sin(tronco) * 5F;

            bipedRightArm.rotateAngleX = mistura(bipedRightArm.rotateAngleX, p[0], peso);
            bipedRightArm.rotateAngleY = mistura(bipedRightArm.rotateAngleY, p[1] + tronco, peso);
            bipedRightArm.rotateAngleZ = mistura(bipedRightArm.rotateAngleZ, p[2], peso);
            bipedLeftArm.rotateAngleX = mistura(bipedLeftArm.rotateAngleX, p[3], peso);
            bipedLeftArm.rotateAngleY = mistura(bipedLeftArm.rotateAngleY, p[4] + tronco, peso);
            bipedLeftArm.rotateAngleZ = mistura(bipedLeftArm.rotateAngleZ, p[5], peso);

            // as pernas so fazem a base quando o jogador nao esta andando
            float parado = peso * (1F - Math.min(1F, limbSwingAmount * 2F));
            bipedRightLeg.rotateAngleX = mistura(bipedRightLeg.rotateAngleX, p[7], parado);
            bipedLeftLeg.rotateAngleX = mistura(bipedLeftLeg.rotateAngleX, p[8], parado);

            // camadas da skin acompanham
            ModelBase.copyModelAngles(bipedBody, bipedBodyWear);
            ModelBase.copyModelAngles(bipedRightArm, bipedRightArmwear);
            ModelBase.copyModelAngles(bipedLeftArm, bipedLeftArmwear);
            ModelBase.copyModelAngles(bipedRightLeg, bipedRightLegwear);
            ModelBase.copyModelAngles(bipedLeftLeg, bipedLeftLegwear);
        }
    }
}
