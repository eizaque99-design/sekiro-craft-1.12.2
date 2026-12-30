package com.kusabi;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;

/**
 * Cotovelos e joelhos. Cada braco e perna vira duas partes: a de cima continua
 * sendo a peca original do modelo e a de baixo e filha dela.
 */
public class KusabiEsqueleto {

    /** As quatro articulacoes novas de um modelo. */
    static final class Juntas {
        ModelRenderer cotoveloD, cotoveloE, joelhoD, joelhoE;

        /** Zera tudo no comeco de cada quadro. */
        void zerar() {
            cotoveloD.rotateAngleX = cotoveloE.rotateAngleX = 0F;
            joelhoD.rotateAngleX = joelhoE.rotateAngleX = 0F;
        }

        void copiarPara(Juntas outra) {
            outra.cotoveloD.rotateAngleX = cotoveloD.rotateAngleX;
            outra.cotoveloE.rotateAngleX = cotoveloE.rotateAngleX;
            outra.joelhoD.rotateAngleX = joelhoD.rotateAngleX;
            outra.joelhoE.rotateAngleX = joelhoE.rotateAngleX;
        }

        /** Mistura a articulacao com o angulo desejado. */
        static void dobrar(ModelRenderer junta, float angulo, float peso) {
            junta.rotateAngleX += (angulo - junta.rotateAngleX) * peso;
        }
    }

    /** Refaz a parte com a metade de cima e cria a metade de baixo como filha. */
    static ModelRenderer dividir(ModelBiped modelo, ModelRenderer parte, int u, int v,
                                 float x, float y, int largura, float folga, boolean espelhar) {
        parte.cubeList.clear();
        parte.mirror = espelhar;
        parte.setTextureOffset(u, v).addBox(x, y, -2F, largura, 6, 4, folga);

        ModelRenderer baixo = new ModelRenderer(modelo, u, v + 6);
        baixo.mirror = espelhar;
        baixo.addBox(x, 0F, -2F, largura, 6, 4, folga);
        baixo.setRotationPoint(0F, y + 6F, 0F);
        parte.addChild(baixo);
        return baixo;
    }

    /** Depois do ombro, segue o cotovelo: e assim que a espada acompanha o antebraco. */
    static void seguirAntebraco(Juntas j, EnumHandSide lado, float escala) {
        ModelRenderer ante = lado == EnumHandSide.RIGHT ? j.cotoveloD : j.cotoveloE;
        ante.postRender(escala);
        GlStateManager.translate(-ante.rotationPointX * escala, -ante.rotationPointY * escala,
                -ante.rotationPointZ * escala);
    }

    // ---------------- Armadura articulada ----------------
    public static class Armadura extends ModelBiped {
        final Juntas juntas = new Juntas();

        Armadura(float folga) {
            super(folga);
            juntas.cotoveloD = dividir(this, bipedRightArm, 40, 16, -3F, -2F, 4, folga, false);
            juntas.cotoveloE = dividir(this, bipedLeftArm, 40, 16, -1F, -2F, 4, folga, true);
            juntas.joelhoD = dividir(this, bipedRightLeg, 0, 16, -2F, 0F, 4, folga, false);
            juntas.joelhoE = dividir(this, bipedLeftLeg, 0, 16, -2F, 0F, 4, folga, true);
        }

        @Override
        public void setRotationAngles(float balanco, float forca, float idade,
                                      float yaw, float pitch, float escala, Entity ent) {
            super.setRotationAngles(balanco, forca, idade, yaw, pitch, escala, ent);
            juntas.zerar();
            if (ent instanceof EntityPlayer) {
                KusabiAnim.animar(this, juntas, ent, balanco, forca, idade);
                KusabiBracoCliente.posar(this, juntas, ent, idade);
                if (KusabiBracoCliente.semBraco(ent)) bipedLeftArm.showModel = false;
            }
        }

        @Override
        public void postRenderArm(float escala, EnumHandSide lado) {
            super.postRenderArm(escala, lado);
            seguirAntebraco(juntas, lado, escala);
        }
    }

    /** Troca os modelos da armadura para ela dobrar junto. Busca pelos tipos, sem nomes internos. */
    static void instalarArmadura() {
        Map<String, RenderPlayer> mapa = Minecraft.getMinecraft().getRenderManager().getSkinMap();
        try {
            for (RenderPlayer render : mapa.values()) {
                for (Field campo : RenderLivingBase.class.getDeclaredFields()) {
                    if (!List.class.isAssignableFrom(campo.getType())) continue;
                    campo.setAccessible(true);
                    for (Object camada : (List<?>) campo.get(render)) {
                        if (camada instanceof LayerBipedArmor) trocarModelos(camada);
                    }
                }
            }
        } catch (IllegalAccessException erro) {
            System.out.println("[Kusabi] Armadura sem articulacoes: " + erro);
        }
    }

    private static void trocarModelos(Object camada) throws IllegalAccessException {
        for (Field campo : LayerArmorBase.class.getDeclaredFields()) {
            campo.setAccessible(true);
            Object valor = campo.get(camada);
            if (!(valor instanceof ModelBiped)) continue;
            // a cabeca comeca em -4 - folga: assim se sabe se e a peca de 0.5 ou de 1.0
            float folga = -4F - ((ModelBiped) valor).bipedHead.cubeList.get(0).posX1;
            campo.set(camada, new Armadura(MathHelper.clamp(folga, 0F, 1F)));
        }
    }
}
