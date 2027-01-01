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

/** Ogro Acorrentado: alto e magro, bracos de gorila, cabeca de estatua e canga no pescoco. */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = KusabiMod.ID)
public class KusabiOgroCliente {
    private static final float ESCALA = 1.2F; // cerca de 5 blocos de altura
    private static final ResourceLocation TEXTURA =
            new ResourceLocation(KusabiMod.ID, "textures/entity/ogro.png");

    @SubscribeEvent
    public static void registrar(ModelRegistryEvent e) {
        RenderingRegistry.registerEntityRenderingHandler(KusabiOgro.class, Render::new);
    }

    public static class Render extends RenderLiving<KusabiOgro> {
        Render(RenderManager rm) {
            super(rm, new Modelo(), 1.4F);
        }

        @Override
        protected ResourceLocation getEntityTexture(KusabiOgro e) {
            return TEXTURA;
        }

        @Override
        protected void preRenderCallback(KusabiOgro e, float parcial) {
            GlStateManager.scale(ESCALA, ESCALA, ESCALA);
        }
    }

    public static class Modelo extends ModelBase {
        private final ModelRenderer raiz,
                tronco,
                tangaF,
                tangaT,
                cabeca,
                correnteND,
                correnteNE,
                bracoD,
                anteD,
                correnteD,
                coxaD_,
                canelaD,
                bracoE,
                anteE,
                correnteE,
                coxaE_,
                canelaE;

        Modelo() {
            textureWidth = 256;
            textureHeight = 256;

            raiz = new ModelRenderer(this);
            tronco = parte(raiz, 0F, -4F, 0F);
            tronco.setTextureOffset(130, 28).addBox(-5.5F, -2F, -3.5F, 11, 4, 7);
            tronco.setTextureOffset(41, 0).addBox(-6F, -17F, -3F, 12, 16, 6);
            tronco.setTextureOffset(43, 28).addBox(-6.5F, -9F, -3.5F, 13, 7, 7);
            tronco.setTextureOffset(216, 28).addBox(-5F, -17F, -3.8F, 2, 9, 1);
            tronco.setTextureOffset(216, 28).addBox(1F, -16F, -3.8F, 2, 9, 1);
            tronco.setTextureOffset(223, 28).addBox(-2F, -21F, -2F, 4, 6, 4);
            tronco.setTextureOffset(137, 0).addBox(-14F, -20F, -7F, 28, 3, 14);
            tronco.setTextureOffset(38, 45).addBox(-12F, -21F, -8F, 2, 4, 2);
            tronco.setTextureOffset(38, 45).addBox(10F, -21F, -8F, 2, 4, 2);
            tangaF = parte(tronco, 0F, 1F, -4F);
            tangaF.setTextureOffset(113, 28).addBox(-3.5F, 0F, -0.5F, 7, 11, 1);
            tangaT = parte(tronco, 0F, 1F, 4F);
            tangaT.setTextureOffset(113, 28).addBox(-3.5F, 0F, -0.5F, 7, 11, 1);
            cabeca = parte(tronco, 0F, -20F, -1F);
            cabeca.setTextureOffset(0, 0).addBox(-5F, -17F, -6F, 10, 17, 10);
            cabeca.setTextureOffset(47, 45).addBox(-6F, -14F, -8F, 12, 3, 3);
            cabeca.setTextureOffset(167, 28).addBox(-2F, -12F, -9F, 4, 8, 3);
            cabeca.setTextureOffset(87, 45).addBox(-4F, -3F, -7.5F, 8, 3, 2);
            cabeca.setTextureOffset(182, 28).addBox(-6F, -12F, -2F, 1, 8, 3);
            cabeca.setTextureOffset(182, 28).addBox(5F, -12F, -2F, 1, 8, 3);
            correnteND = parte(tronco, -13F, -17F, -6F);
            correnteND.setTextureOffset(108, 45).addBox(-1.5F, 0F, -0.5F, 3, 4, 1);
            correnteND.setTextureOffset(29, 45).addBox(-0.5F, 3F, -1.5F, 1, 4, 3);
            correnteND.setTextureOffset(108, 45).addBox(-1.5F, 6F, -0.5F, 3, 4, 1);
            correnteND.setTextureOffset(29, 45).addBox(-0.5F, 9F, -1.5F, 1, 4, 3);
            correnteND.setTextureOffset(108, 45).addBox(-1.5F, 12F, -0.5F, 3, 4, 1);
            correnteND.setTextureOffset(29, 45).addBox(-0.5F, 15F, -1.5F, 1, 4, 3);
            correnteNE = parte(tronco, 13F, -17F, -6F);
            correnteNE.setTextureOffset(108, 45).addBox(-1.5F, 0F, -0.5F, 3, 4, 1);
            correnteNE.setTextureOffset(29, 45).addBox(-0.5F, 3F, -1.5F, 1, 4, 3);
            correnteNE.setTextureOffset(108, 45).addBox(-1.5F, 6F, -0.5F, 3, 4, 1);
            correnteNE.setTextureOffset(29, 45).addBox(-0.5F, 9F, -1.5F, 1, 4, 3);
            correnteNE.setTextureOffset(108, 45).addBox(-1.5F, 12F, -0.5F, 3, 4, 1);
            correnteNE.setTextureOffset(29, 45).addBox(-0.5F, 15F, -1.5F, 1, 4, 3);
            bracoD = parte(tronco, -8F, -14F, 0F);
            bracoD.setTextureOffset(78, 0).addBox(-2F, -2F, -2F, 4, 17, 4);
            anteD = parte(bracoD, 0F, 15F, 0F);
            anteD.setTextureOffset(95, 0).addBox(-2.5F, 0F, -2.5F, 5, 16, 5);
            anteD.setTextureOffset(0, 45).addBox(-3.5F, 10F, -3.5F, 7, 3, 7);
            anteD.setTextureOffset(84, 28).addBox(-4F, 15F, -3F, 8, 7, 6);
            anteD.setTextureOffset(78, 45).addBox(-4F, 22F, -3F, 2, 4, 2);
            anteD.setTextureOffset(78, 45).addBox(-1F, 22F, -3F, 2, 4, 2);
            anteD.setTextureOffset(78, 45).addBox(2F, 22F, -3F, 2, 4, 2);
            correnteD = parte(anteD, -3F, 12F, -4F);
            correnteD.setTextureOffset(108, 45).addBox(-1.5F, 0F, -0.5F, 3, 4, 1);
            correnteD.setTextureOffset(29, 45).addBox(-0.5F, 3F, -1.5F, 1, 4, 3);
            correnteD.setTextureOffset(108, 45).addBox(-1.5F, 6F, -0.5F, 3, 4, 1);
            correnteD.setTextureOffset(29, 45).addBox(-0.5F, 9F, -1.5F, 1, 4, 3);
            correnteD.setTextureOffset(108, 45).addBox(-1.5F, 12F, -0.5F, 3, 4, 1);
            coxaD_ = parte(raiz, -3.5F, -4F, 0F);
            coxaD_.setTextureOffset(116, 0).addBox(-2.5F, 0F, -2.5F, 5, 14, 5);
            canelaD = parte(coxaD_, 0F, 13F, 0F);
            canelaD.setTextureOffset(222, 0).addBox(-2F, 0F, -2F, 4, 13, 4);
            canelaD.setTextureOffset(191, 28).addBox(-3F, -2F, -3F, 6, 5, 6);
            canelaD.setTextureOffset(0, 28).addBox(-4F, 12F, -10F, 8, 3, 13);
            canelaD.setTextureOffset(117, 45).addBox(-4F, 13F, -12F, 2, 2, 2);
            canelaD.setTextureOffset(117, 45).addBox(-1F, 13F, -12F, 2, 2, 2);
            canelaD.setTextureOffset(117, 45).addBox(2F, 13F, -12F, 2, 2, 2);
            bracoE = parte(tronco, 8F, -14F, 0F);
            bracoE.setTextureOffset(78, 0).addBox(-2F, -2F, -2F, 4, 17, 4);
            anteE = parte(bracoE, 0F, 15F, 0F);
            anteE.setTextureOffset(95, 0).addBox(-2.5F, 0F, -2.5F, 5, 16, 5);
            anteE.setTextureOffset(0, 45).addBox(-3.5F, 10F, -3.5F, 7, 3, 7);
            anteE.setTextureOffset(84, 28).addBox(-4F, 15F, -3F, 8, 7, 6);
            anteE.setTextureOffset(78, 45).addBox(-4F, 22F, -3F, 2, 4, 2);
            anteE.setTextureOffset(78, 45).addBox(-1F, 22F, -3F, 2, 4, 2);
            anteE.setTextureOffset(78, 45).addBox(2F, 22F, -3F, 2, 4, 2);
            correnteE = parte(anteE, 3F, 12F, -4F);
            correnteE.setTextureOffset(108, 45).addBox(-1.5F, 0F, -0.5F, 3, 4, 1);
            correnteE.setTextureOffset(29, 45).addBox(-0.5F, 3F, -1.5F, 1, 4, 3);
            correnteE.setTextureOffset(108, 45).addBox(-1.5F, 6F, -0.5F, 3, 4, 1);
            correnteE.setTextureOffset(29, 45).addBox(-0.5F, 9F, -1.5F, 1, 4, 3);
            correnteE.setTextureOffset(108, 45).addBox(-1.5F, 12F, -0.5F, 3, 4, 1);
            coxaE_ = parte(raiz, 3.5F, -4F, 0F);
            coxaE_.setTextureOffset(116, 0).addBox(-2.5F, 0F, -2.5F, 5, 14, 5);
            canelaE = parte(coxaE_, 0F, 13F, 0F);
            canelaE.setTextureOffset(222, 0).addBox(-2F, 0F, -2F, 4, 13, 4);
            canelaE.setTextureOffset(191, 28).addBox(-3F, -2F, -3F, 6, 5, 6);
            canelaE.setTextureOffset(0, 28).addBox(-4F, 12F, -10F, 8, 3, 13);
            canelaE.setTextureOffset(117, 45).addBox(-4F, 13F, -12F, 2, 2, 2);
            canelaE.setTextureOffset(117, 45).addBox(-1F, 13F, -12F, 2, 2, 2);
            canelaE.setTextureOffset(117, 45).addBox(2F, 13F, -12F, 2, 2, 2);
        }

        private ModelRenderer parte(ModelRenderer pai, float x, float y, float z) {
            ModelRenderer r = new ModelRenderer(this);
            r.setRotationPoint(x, y, z);
            pai.addChild(r);
            return r;
        }

        @Override
        public void render(Entity e, float a, float b, float idade, float yaw, float pitch, float escala) {
            setRotationAngles(a, b, idade, yaw, pitch, escala, e);
            raiz.render(escala);
        }

        private static float rampa(float t, float de, float ate) {
            float x = MathHelper.clamp((t - de) / (ate - de), 0F, 1F);
            return x * x * (3F - 2F * x);
        }

        /** Sacudida que aparece no impacto e vai sumindo. */
        private static float tremor(float t, float impacto) {
            float x = t - impacto;
            return x < 0F || x > 12F ? 0F : MathHelper.sin(x * 1.6F) * (1F - x / 12F);
        }

        private static float mistura(float a, float b, float p) {
            return a + (b - a) * p;
        }

        @Override
        public void setRotationAngles(float balanco, float forca, float idade, float yaw, float pitch,
                                      float escala, Entity e) {
            KusabiOgro o = (KusabiOgro) e;
            float f = Math.min(1F, forca);
            float passo = MathHelper.cos(balanco * 0.45F) * f;
            float onda = MathHelper.sin(balanco * 0.45F) * f;
            float respira = MathHelper.sin(idade * 0.07F) * 0.04F;

            float inclina = 0.28F + respira, torce = passo * 0.12F, desce = 0F;
            float coxaD = passo * 0.7F - 0.1F, coxaE = -passo * 0.7F - 0.1F;
            float joelhoD = 0.2F + Math.max(0F, onda) * 0.9F, joelhoE = 0.2F + Math.max(0F, -onda) * 0.9F;
            // angulos dos bracos em relacao ao chao (0 = pendurado)
            float bracoDx = -passo * 0.5F, bracoEx = passo * 0.5F, cotovelo = -0.25F, abre = 0.14F;

            float t = o.ataqueCliente + (idade - o.ticksExisted);
            float cabecada = 0F, gingado = 0F;
            if (o.ataque() == KusabiOgro.ESMAGAR) {
                // curva o corpo, ergue as maos devagar, desaba e levanta pesado
                float prepara = rampa(t, 0F, 10F), sobe = rampa(t, 6F, 29F), bate = rampa(t, 31F, 36F);
                float volta = rampa(t, 45F, 60F), p = 1F - volta;
                float alto = -3.0F * sobe + 0.45F * prepara * (1F - sobe);
                bracoDx = mistura(bracoDx, mistura(alto, -0.95F, bate), prepara * p);
                bracoEx = mistura(bracoEx, mistura(alto, -0.95F, rampa(t, 32F, 37F)), prepara * p);
                // o antebraco chega atrasado: e o que solta o movimento
                float atraso = rampa(t, 34F, 41F);
                float dobra = -0.9F * sobe * (1F - atraso) - 0.05F * atraso;
                cotovelo = mistura(cotovelo, dobra, prepara * p);
                inclina = mistura(inclina, mistura(mistura(0.55F, -0.3F, sobe), 1.05F, bate), prepara * p);
                float agacha = mistura(0.25F * prepara * (1F - sobe), 1F, bate) * p;
                coxaD = mistura(coxaD, -1.2F, agacha);
                coxaE = mistura(coxaE, -1.2F, agacha);
                joelhoD = mistura(joelhoD, 2.1F, agacha);
                joelhoE = mistura(joelhoE, 2.1F, agacha);
                desce = 13F * agacha + tremor(t, 36F) * 1.5F;
                abre = 0.14F + 0.55F * sobe * (1F - bate) + 0.2F * bate * p;
                cabecada = -0.35F * sobe * (1F - bate) + tremor(t, 37F) * 0.35F;
                torce = mistura(torce, 0F, prepara * p);
            } else if (o.ataque() == KusabiOgro.VARRER) {
                // balanca o peso, ergue a perna bem alto, segura e pisa
                float peso = rampa(t, 0F, 9F), ergue = rampa(t, 6F, 19F), pisa = rampa(t, 21F, 24F);
                float volta = rampa(t, 31F, 44F);
                float alto = ergue * (1F - pisa);
                gingado = 0.22F * peso * (1F - pisa) - 0.1F * pisa * (1F - volta);
                coxaD = mistura(coxaD, -1.9F, alto);
                joelhoD = mistura(joelhoD, 2.0F, alto);
                float impacto = pisa * (1F - volta);
                inclina += -0.5F * alto + 0.45F * impacto;
                torce += 0.35F * alto - 0.25F * impacto;
                desce = 3F * impacto + tremor(t, 24F) * 1.5F;
                joelhoE += 0.3F * peso * (1F - volta) + 0.4F * impacto;
                coxaE -= 0.3F * impacto;
                bracoDx += 0.8F * alto - 0.4F * impacto;
                bracoEx += -1.3F * alto + 0.5F * impacto;
                cotovelo -= 0.7F * alto;
                abre = 0.14F + 0.8F * alto + 0.3F * impacto;
                cabecada = tremor(t, 25F) * 0.35F;
            }
            if (o.ataque() == KusabiOgro.AGARRAR) {
                // abre os bracos (aviso), fecha, levanta e arremessa
                float abreMais = rampa(t, 0F, 18F), fecha = rampa(t, 23F, 28F), ergue = rampa(t, 31F, 46F);
                float joga = rampa(t, 49F, 54F), volta = rampa(t, 58F, 70F), p = abreMais * (1F - volta);
                float bracos = mistura(mistura(-1.1F, -1.5F, fecha), -2.5F, ergue);
                bracos = mistura(bracos, -0.9F, joga);
                bracoDx = mistura(bracoDx, bracos, p);
                bracoEx = mistura(bracoEx, bracos, p);
                abre = mistura(abre, mistura(mistura(1.25F, 0.02F, fecha), 0.7F, joga), p);
                cotovelo = mistura(cotovelo, -0.7F * fecha * (1F - joga), p);
                inclina = mistura(inclina, mistura(mistura(0.6F, -0.2F, ergue), 0.9F, joga), p);
                cabecada = -0.4F * ergue * (1F - joga) + tremor(t, 52F) * 0.3F;
                float agacha = (abreMais * (1F - ergue) + joga) * (1F - volta);
                coxaD = mistura(coxaD, -0.7F, agacha);
                joelhoD = mistura(joelhoD, 1.1F, agacha);
                joelhoE = mistura(joelhoE, 0.9F, agacha);
                desce = 5F * agacha;
            }
            if (KusabiMod.Postura.quebrada(o)) {
                inclina = 0.9F;
                coxaD = coxaE = -1.0F;
                joelhoD = joelhoE = 1.8F;
                desce = 10F;
                bracoDx = bracoEx = -0.7F;
            }

            raiz.rotationPointY = desce;
            tronco.rotateAngleX = inclina;
            tronco.rotateAngleY = torce;
            tronco.rotateAngleZ = gingado + onda * 0.06F;
            cabeca.rotateAngleY = yaw * 0.017453292F * 0.6F - torce;
            cabeca.rotateAngleX = pitch * 0.017453292F * 0.6F - inclina * 0.8F + cabecada;
            cabeca.rotateAngleZ = -gingado * 0.7F;

            bracoD.rotateAngleX = bracoDx - inclina;
            bracoE.rotateAngleX = bracoEx - inclina;
            bracoD.rotateAngleZ = abre;
            bracoE.rotateAngleZ = -abre;
            anteD.rotateAngleX = anteE.rotateAngleX = cotovelo;
            coxaD_.rotateAngleX = coxaD;
            coxaE_.rotateAngleX = coxaE;
            canelaD.rotateAngleX = joelhoD;
            canelaE.rotateAngleX = joelhoE;
            tangaF.rotateAngleX = Math.min(0F, Math.min(coxaD, coxaE)) - inclina;
            tangaT.rotateAngleX = Math.max(0F, Math.max(coxaD, coxaE)) - inclina * 0.3F;

            // correntes sempre caindo, com um balanco
            float solto = MathHelper.sin(idade * 0.09F) * 0.08F + passo * 0.25F;
            correnteND.rotateAngleX = correnteNE.rotateAngleX = solto - inclina;
            correnteD.rotateAngleX = solto - (bracoDx + cotovelo);
            correnteE.rotateAngleX = -solto - (bracoEx + cotovelo);
        }
    }
}
