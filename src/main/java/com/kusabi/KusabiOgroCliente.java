package com.kusabi;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

/** Modelo e animacoes do Chained Ogre. */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = KusabiMod.ID)
public class KusabiOgroCliente {
    private static final ResourceLocation TEXTURA =
            new ResourceLocation(KusabiMod.ID, "textures/entity/ogro.png");

    @SubscribeEvent
    public static void registrar(ModelRegistryEvent e) {
        RenderingRegistry.registerEntityRenderingHandler(KusabiOgro.class, Render::new);
    }

    public static class Render extends RenderLiving<KusabiOgro> {
        Render(RenderManager rm) {
            super(rm, new Modelo(), 1.7F);
        }

        @Override
        protected ResourceLocation getEntityTexture(KusabiOgro e) {
            return TEXTURA;
        }

        @Override
        protected void preRenderCallback(KusabiOgro e, float parcial) {
            GlStateManager.scale(2.3F, 2.3F, 2.3F);
        }
    }

    public static class Modelo extends ModelBase {
        private final ModelRenderer corpo, cabeca, bracoD, bracoE, pernaD, pernaE, correnteD, correnteE;

        Modelo() {
            textureWidth = 128;
            textureHeight = 128;

            corpo = new ModelRenderer(this);
            corpo.setRotationPoint(0F, 13F, 0F);
            corpo.setTextureOffset(40, 0).addBox(-9F, -14F, -5F, 18, 14, 10);
            corpo.setTextureOffset(0, 64).addBox(-9.5F, -2F, -5.5F, 19, 5, 11);
            corpo.setTextureOffset(64, 64).addBox(-6F, -15F, -5.5F, 12, 3, 11); // coleira

            cabeca = parte(corpo, 0, 0, 0F, -13F, -3F);
            cabeca.addBox(-5F, -9F, -5F, 10, 9, 9);

            bracoD = parte(corpo, 0, 24, -11F, -11F, 0F);
            bracoD.addBox(-4F, -2F, -3F, 6, 18, 6);
            bracoD.setTextureOffset(64, 80).addBox(-4.5F, 11F, -3.5F, 7, 3, 7);
            bracoE = parte(corpo, 0, 24, 11F, -11F, 0F);
            bracoE.mirror = true;
            bracoE.addBox(-2F, -2F, -3F, 6, 18, 6);
            bracoE.setTextureOffset(64, 80).addBox(-2.5F, 11F, -3.5F, 7, 3, 7);

            correnteD = parte(bracoD, 64, 92, -1F, 14F, -3F);
            correnteD.addBox(-1F, 0F, -1F, 2, 8, 2);
            correnteE = parte(bracoE, 64, 92, 1F, 14F, -3F);
            correnteE.addBox(-1F, 0F, -1F, 2, 8, 2);

            pernaD = new ModelRenderer(this, 28, 24);
            pernaD.setRotationPoint(-4.5F, 13F, 0F);
            pernaD.addBox(-3.5F, 0F, -3.5F, 7, 11, 7);
            pernaE = new ModelRenderer(this, 28, 24);
            pernaE.mirror = true;
            pernaE.setRotationPoint(4.5F, 13F, 0F);
            pernaE.addBox(-3.5F, 0F, -3.5F, 7, 11, 7);
        }

        private ModelRenderer parte(ModelRenderer pai, int u, int v, float x, float y, float z) {
            ModelRenderer r = new ModelRenderer(this, u, v);
            r.setRotationPoint(x, y, z);
            pai.addChild(r);
            return r;
        }

        @Override
        public void render(Entity e, float a, float b, float idade, float yaw, float pitch, float escala) {
            setRotationAngles(a, b, idade, yaw, pitch, escala, e);
            corpo.render(escala);
            pernaD.render(escala);
            pernaE.render(escala);
        }

        @Override
        public void setRotationAngles(float balanco, float forca, float idade, float yaw, float pitch,
                                      float escala, Entity e) {
            KusabiOgro o = (KusabiOgro) e;
            cabeca.rotateAngleY = yaw * 0.017453292F * 0.6F;
            cabeca.rotateAngleX = pitch * 0.017453292F * 0.6F - 0.2F;
            float passo = MathHelper.cos(balanco * 0.5F) * forca;
            pernaD.rotateAngleX = passo;
            pernaE.rotateAngleX = -passo;
            float x = 0.25F, y = 0F, tronco = 0.25F;
            float bdx = -passo * 0.6F, bex = passo * 0.6F, abre = 0.15F;
            float t = o.ataqueCliente + (idade - o.ticksExisted);
            if (o.ataque() == KusabiOgro.ESMAGAR) {
                // levanta devagar, desce de uma vez
                float sobe = MathHelper.clamp(t / 18F, 0F, 1F);
                float desce = MathHelper.clamp((t - 19F) / 5F, 0F, 1F);
                bdx = bex = -2.9F * sobe + 2.2F * desce;
                tronco = 0.25F - 0.5F * sobe + 1.0F * desce;
            } else if (o.ataque() == KusabiOgro.VARRER) {
                float arma = MathHelper.clamp(t / 9F, 0F, 1F);
                float corte = MathHelper.clamp((t - 9F) / 6F, 0F, 1F);
                y = 0.9F * arma - 1.8F * corte;
                bdx = -1.4F * arma;
                abre = 0.15F + 0.5F * arma;
            }
            if (KusabiMod.Postura.quebrada(o)) {
                tronco = 0.8F;
                bdx = bex = -0.6F;
            }
            corpo.rotateAngleX = tronco;
            corpo.rotateAngleY = y;
            bracoD.rotateAngleX = bdx - tronco * 0.5F;
            bracoE.rotateAngleX = bex - tronco * 0.5F;
            bracoD.rotateAngleZ = abre;
            bracoE.rotateAngleZ = -abre;
            // as correntes sempre tentam cair para baixo
            correnteD.rotateAngleX = -(bracoD.rotateAngleX + tronco) * 0.8F;
            correnteE.rotateAngleX = -(bracoE.rotateAngleX + tronco) * 0.8F;
        }
    }
}
