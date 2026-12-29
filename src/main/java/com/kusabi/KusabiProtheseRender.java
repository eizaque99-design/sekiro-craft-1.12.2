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
        // A prótese cobre o braço inteiro: o braço vanilla continua existindo
        // para animações e uso da mão, mas fica visualmente revestido de madeira.
        corpo.bipedLeftArm.postRender(scale);
        modelo.render(scale);
        GlStateManager.popMatrix();
    }

    @Override
    public boolean shouldCombineTextures() { return false; }

    private static final class Modelo extends ModelBase {
        private final ModelRenderer madeira;
        private final ModelRenderer aroOmbro;
        private final ModelRenderer aroCotovelo;
        private final ModelRenderer aroPulso;
        private final ModelRenderer encaixeMao;
        private final ModelRenderer palma;

        Modelo() {
            textureWidth = 32;
            textureHeight = 32;

            // Revestimento principal: acompanha todo o braço esquerdo do modelo.
            madeira = new ModelRenderer(this, 0, 0);
            madeira.addBox(-1.15F, -2.15F, -2.15F, 4, 12, 4);

            // Aros metálicos/adornos que caracterizam a Prótese Shinobi.
            aroOmbro = new ModelRenderer(this, 32, 0);
            aroOmbro.addBox(-1.35F, -1.8F, -2.35F, 4, 1, 4);
            aroCotovelo = new ModelRenderer(this, 32, 8);
            aroCotovelo.addBox(-1.35F, 3.2F, -2.35F, 4, 1, 4);
            aroPulso = new ModelRenderer(this, 32, 16);
            aroPulso.addBox(-1.35F, 8.0F, -2.35F, 4, 1, 4);

            encaixeMao = new ModelRenderer(this, 48, 0);
            encaixeMao.addBox(-1.0F, 9.0F, -1.9F, 3, 2, 3);
            palma = new ModelRenderer(this, 48, 12);
            palma.addBox(-1.0F, 10.5F, -1.9F, 3, 2, 3);
        }

        void render(float scale) {
            madeira.render(scale);
            aroOmbro.render(scale);
            aroCotovelo.render(scale);
            aroPulso.render(scale);
            encaixeMao.render(scale);
            palma.render(scale);
        }
    }

}
