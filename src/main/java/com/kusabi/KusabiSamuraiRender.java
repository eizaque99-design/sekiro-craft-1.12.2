package com.kusabi;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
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

        @Override
        public void setRotationAngles(float balanco, float forca, float idade, float yaw,
                                      float pitch, float escala, Entity ent) {
            super.setRotationAngles(balanco, forca, idade, yaw, pitch, escala, ent);
            if (ent instanceof EntityLivingBase && ((EntityLivingBase) ent).isHandActive()) {
                // guarda: espada atravessada na frente do corpo
                bipedRightArm.rotateAngleX = -1.45F;
                bipedRightArm.rotateAngleY = -0.65F;
                bipedLeftArm.rotateAngleX = -1.25F;
                bipedLeftArm.rotateAngleY = 0.65F;
            }
        }
    }
}
