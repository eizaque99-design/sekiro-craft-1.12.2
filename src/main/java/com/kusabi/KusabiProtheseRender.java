package com.kusabi;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

/** Camada visual da prótese, presa ao antebraço esquerdo e às animações do jogador. */
public class KusabiProtheseRender implements LayerRenderer<EntityPlayer> {
    private static final ResourceLocation TEXTURA =
            new ResourceLocation(KusabiMod.ID, "textures/entity/protese_shinobi.png");
    private final RenderPlayer render;
    private final Modelo modelo = new Modelo();

    public KusabiProtheseRender(RenderPlayer render) {
        this.render = render;
    }

    @Override
    public void doRenderLayer(EntityPlayer jogador, float swing, float swingAmount,
                              float partialTicks, float age, float yaw, float pitch, float scale) {
        if (!KusabiCliente.temProthese(jogador.getEntityId())) return;
        ModelPlayer corpo = (ModelPlayer) render.getMainModel();
        net.minecraft.client.Minecraft.getMinecraft().getTextureManager().bindTexture(TEXTURA);
        GlStateManager.pushMatrix();
        corpo.bipedLeftArm.postRender(scale);
        // O antebraço começa abaixo do braço superior dividido pelo modelo do Kusabi.
        GlStateManager.translate(0F, 4F * scale, 0F);
        modelo.render(scale);
        GlStateManager.popMatrix();
    }

    @Override
    public boolean shouldCombineTextures() { return false; }

    private static final class Modelo extends ModelBase {
        private final ModelRenderer madeira;
        private final ModelRenderer aroSuperior;
        private final ModelRenderer aroInferior;
        private final ModelRenderer encaixe;
        private final ModelRenderer dedos;

        Modelo() {
            textureWidth = 32;
            textureHeight = 32;
            madeira = new ModelRenderer(this, 0, 0);
            madeira.addBox(-1F, 0F, -2F, 4, 6, 4);
            aroSuperior = new ModelRenderer(this, 0, 12);
            aroSuperior.addBox(-1.2F, 0.4F, -2.2F, 4.4F, 1F, 4.4F);
            aroInferior = new ModelRenderer(this, 0, 19);
            aroInferior.addBox(-1.2F, 4.8F, -2.2F, 4.4F, 1F, 4.4F);
            encaixe = new ModelRenderer(this, 18, 0);
            encaixe.addBox(-0.5F, 5.7F, -1.5F, 3F, 2F, 3F);
            dedos = new ModelRenderer(this, 18, 8);
            dedos.addBox(-0.5F, 7.2F, -1.5F, 3F, 2F, 3F);
        }

        void render(float scale) {
            madeira.render(scale);
            aroSuperior.render(scale);
            aroInferior.render(scale);
            encaixe.render(scale);
            dedos.render(scale);
        }
    }
}
