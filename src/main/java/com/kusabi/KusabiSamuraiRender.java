package com.kusabi;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.registry.IRenderFactory;
import net.minecraftforge.fml.client.registry.RenderingRegistry;

/** Visual proprio do Samurai Errante: chapeu de palha, ombreiras e saiote. */
public class KusabiSamuraiRender extends RenderBiped<EntitySamuraiErrante> {
    private static final ResourceLocation TEXTURA =
            new ResourceLocation(KusabiMod.ID, "textures/entity/samurai_errante.png");

    KusabiSamuraiRender(RenderManager manager) {
        super(manager, new Modelo(), 0.5F);
    }

    static void registrar() {
        RenderingRegistry.registerEntityRenderingHandler(EntitySamuraiErrante.class,
                new IRenderFactory<EntitySamuraiErrante>() {
                    @Override
                    public KusabiSamuraiRender createRenderFor(RenderManager manager) {
                        return new KusabiSamuraiRender(manager);
                    }
                });
    }

    @Override
    protected ResourceLocation getEntityTexture(EntitySamuraiErrante entidade) {
        return TEXTURA;
    }

    private static final class Modelo extends ModelBiped {
        Modelo() {
            super(0F, 0F, 64, 64);
            bipedHeadwear.showModel = false;
            peca(bipedHead, 0, 32, -7F, -8F, -7F, 14, 1, 14);   // aba do chapeu
            peca(bipedHead, 0, 47, -5F, -9F, -5F, 10, 1, 10);
            peca(bipedHead, 0, 58, -2F, -10F, -2F, 4, 1, 4);
            peca(bipedRightArm, 40, 48, -4F, -3F, -3F, 5, 4, 6); // ombreiras
            peca(bipedLeftArm, 40, 48, -1F, -3F, -3F, 5, 4, 6);
            peca(bipedBody, 32, 0, -5F, 10F, -2.5F, 10, 4, 5);   // saiote
        }

        private void peca(ModelRenderer pai, int u, int v, float x, float y, float z,
                          int w, int h, int d) {
            ModelRenderer r = new ModelRenderer(this, u, v);
            r.addBox(x, y, z, w, h, d);
            pai.addChild(r);
        }

        private void bracos(float dx, float dy, float dz, float ex, float ey, float peso) {
            bipedRightArm.rotateAngleX = mistura(bipedRightArm.rotateAngleX, dx, peso);
            bipedRightArm.rotateAngleY = mistura(bipedRightArm.rotateAngleY, dy, peso);
            bipedRightArm.rotateAngleZ = mistura(bipedRightArm.rotateAngleZ, dz, peso);
            bipedLeftArm.rotateAngleX = mistura(bipedLeftArm.rotateAngleX, ex, peso);
            bipedLeftArm.rotateAngleY = mistura(bipedLeftArm.rotateAngleY, ey, peso);
        }

        private static float mistura(float a, float b, float p) {
            return a + (b - a) * p;
        }

        private static float rampa(float t, float de, float ate) {
            float x = MathHelper.clamp((t - de) / (ate - de), 0F, 1F);
            return x * x * (3F - 2F * x);
        }

        @Override
        public void setRotationAngles(float balanco, float forca, float idade, float yaw,
                                      float pitch, float escala, Entity ent) {
            super.setRotationAngles(balanco, forca, idade, yaw, pitch, escala, ent);
            EntitySamuraiErrante s = (EntitySamuraiErrante) ent;
            float torce = 0F;
            if (s.isHandActive()) {
                // bloqueio: espada atravessada na frente do corpo
                bracos(-1.45F, -0.65F, 0F, -1.25F, 0.65F, 1F);
            } else if (s.corte() != 0) {
                float t = s.corteCliente + (idade - s.ticksExisted);
                float arma = rampa(t, 0F, 8F), corta = rampa(t, 8F, 13F);
                float volta = rampa(t, 14F, EntitySamuraiErrante.DURACAO_CORTE);
                float peso = arma * (1F - volta);
                if (s.corte() == 1) { // diagonal de cima para baixo
                    bracos(mistura(-2.8F, -0.4F, corta), mistura(0.5F, -0.7F, corta), 0.25F,
                            mistura(-2.3F, -0.6F, corta), mistura(0.9F, 0.1F, corta), peso);
                    torce = mistura(0.5F, -0.55F, corta) * peso;
                } else {              // horizontal da direita para a esquerda
                    bracos(-1.5F, mistura(1.1F, -0.95F, corta), 0.1F,
                            -1.3F, mistura(1.3F, -0.2F, corta), peso);
                    torce = mistura(0.7F, -0.65F, corta) * peso;
                }
                // avanca a perna no golpe
                bipedRightLeg.rotateAngleX = mistura(bipedRightLeg.rotateAngleX, -0.55F, corta * peso);
                bipedLeftLeg.rotateAngleX = mistura(bipedLeftLeg.rotateAngleX, 0.45F, corta * peso);
            } else if (s.emGuarda()) {
                // guarda: as duas maos no cabo, ponta voltada para o alvo
                float onda = MathHelper.sin(idade * 0.09F) * 0.04F;
                bracos(-0.75F + onda, -0.3F, 0F, -0.9F + onda, 0.55F, 1F);
            }
            // o tronco gira e leva os ombros junto
            if (torce != 0F) {
                bipedBody.rotateAngleY = torce;
                bipedRightArm.rotationPointX = -MathHelper.cos(torce) * 5F;
                bipedRightArm.rotationPointZ = MathHelper.sin(torce) * 5F;
                bipedLeftArm.rotationPointX = MathHelper.cos(torce) * 5F;
                bipedLeftArm.rotationPointZ = -MathHelper.sin(torce) * 5F;
                bipedRightArm.rotateAngleY += torce;
                bipedLeftArm.rotateAngleY += torce;
            }
        }
    }
}
