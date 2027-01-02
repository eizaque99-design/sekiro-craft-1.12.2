package com.kusabi;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

/** Visual, animacoes, barras e ceu azulado da Tomoe. */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = KusabiMod.ID)
public class KusabiTomoeCliente {
    private static final ResourceLocation TEXTURA =
            new ResourceLocation(KusabiMod.ID, "textures/entity/tomoe.png");
    private static final ResourceLocation TEXTURA_IMPERATRIZ =
            new ResourceLocation(KusabiMod.ID, "textures/entity/tomoe_imperatriz.png");
    private static KusabiTomoe perto;
    private static float azul; // 0 a 1

    @SubscribeEvent
    public static void registrar(ModelRegistryEvent e) {
        RenderingRegistry.registerEntityRenderingHandler(KusabiTomoe.class, Render::new);
    }

    @SubscribeEvent
    public static void procurar(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        perto = null;
        if (mc.world != null && mc.player != null) {
            for (Entity ent : mc.world.loadedEntityList) {
                if (ent instanceof KusabiTomoe && ent.isEntityAlive() && mc.player.getDistance(ent) < 48F) {
                    perto = (KusabiTomoe) ent;
                }
            }
        }
        azul = MathHelper.clamp(azul + (perto != null ? 0.012F : -0.02F), 0F, 1F);
    }

    static boolean emBatalha() {
        return perto != null;
    }

    @SubscribeEvent
    public static void ceu(EntityViewRenderEvent.FogColors e) {
        if (azul <= 0F) return;
        e.setRed(e.getRed() * (1F - azul) + 0.05F * azul);
        e.setGreen(e.getGreen() * (1F - azul) + 0.09F * azul);
        e.setBlue(e.getBlue() * (1F - azul) + 0.22F * azul);
    }

    @SubscribeEvent
    public static void barras(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        int largura = e.getResolution().getScaledWidth();
        if (azul > 0F) { // veu azul discreto
            Gui.drawRect(0, 0, largura, e.getResolution().getScaledHeight(), ((int) (azul * 28) << 24) | 0x102060);
        }
        if (perto != null) {
            int meio = largura / 2, x = meio - 100;
            Minecraft.getMinecraft().fontRenderer.drawStringWithShadow(
                    perto.fase() == 2 ? "Tomoe, Imperatriz da Tempestade" : "Tomoe, Matriarca da Tempestade",
                    x, 14, 0xFFE8E0D0);
            float vida = MathHelper.clamp(perto.getHealth() / perto.getMaxHealth(), 0F, 1F);
            Gui.drawRect(x - 1, 24, x + 201, 31, 0xFF000000);
            Gui.drawRect(x, 25, x + 200, 30, 0xFF2A0A0A);
            Gui.drawRect(x, 25, x + (int) (200 * vida), 30, 0xFFB3201C);
            // postura: cresce do centro para os lados
            float postura = MathHelper.clamp(perto.posturaVisivel() / KusabiTomoe.POSTURA_MAXIMA, 0F, 1F);
            int meia = (int) (90 * postura);
            Gui.drawRect(meio - 91, 34, meio + 91, 39, 0x90000000);
            Gui.drawRect(meio - meia, 35, meio + meia, 38, postura > 0.75F ? 0xFFFF6A20 : 0xFFE8B23A);
            Gui.drawRect(meio, 33, meio + 1, 40, 0xFFFFFFFF);
        }
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    static final class Render extends RenderBiped<KusabiTomoe> {
        Render(RenderManager rm) {
            super(rm, new Modelo(), 0.5F);
        }

        @Override
        protected ResourceLocation getEntityTexture(KusabiTomoe e) {
            return e.fase() == 2 ? TEXTURA_IMPERATRIZ : TEXTURA;
        }
    }

    /** Corpo de bracos finos (como a Alex), com armadura leve e cabelo preso. */
    static final class Modelo extends ModelPlayer {
        Modelo() {
            super(0F, true);
            bipedHeadwear.showModel = false;
            bipedBodyWear.showModel = bipedLeftArmwear.showModel = bipedRightArmwear.showModel = false;
            bipedLeftLegwear.showModel = bipedRightLegwear.showModel = false;
            peca(bipedHead, 0, 32, -4F, -5F, 4F, 8, 10, 3);     // cabelo longo
            peca(bipedHead, 40, 32, -3F, -11F, -3F, 6, 3, 6);   // chapeu de corte
            peca(bipedRightArm, 22, 32, -3F, -3F, -3F, 4, 5, 6); // ombreiras
            peca(bipedLeftArm, 22, 32, -1F, -3F, -3F, 4, 5, 6);
            peca(bipedBody, 42, 41, -4.5F, 10F, -2.6F, 9, 6, 1); // saia de placas
            peca(bipedBody, 42, 41, -4.5F, 10F, 1.6F, 9, 6, 1);
        }

        private void peca(ModelRenderer pai, int u, int v, float x, float y, float z, int w, int h, int d) {
            ModelRenderer r = new ModelRenderer(this, u, v);
            r.addBox(x, y, z, w, h, d);
            pai.addChild(r);
        }

        private static float rampa(float t, float de, float ate) {
            float x = MathHelper.clamp((t - de) / (ate - de), 0F, 1F);
            return x * x * (3F - 2F * x);
        }

        private static float mistura(float a, float b, float p) {
            return a + (b - a) * p;
        }

        private static void pose(ModelRenderer r, float x, float y, float z, float peso) {
            r.rotateAngleX = mistura(r.rotateAngleX, x, peso);
            r.rotateAngleY = mistura(r.rotateAngleY, y, peso);
            r.rotateAngleZ = mistura(r.rotateAngleZ, z, peso);
        }

        /** Gira e inclina o corpo inteiro (aplicado no render). */
        private float giro, inclina;

        @Override
        public void render(Entity e, float a, float b, float idade, float yaw, float pitch, float escala) {
            setRotationAngles(a, b, idade, yaw, pitch, escala, e);
            GlStateManager.pushMatrix();
            GlStateManager.translate(0F, 0.75F, 0F);
            GlStateManager.rotate(giro, 0F, 1F, 0F);
            GlStateManager.rotate(inclina, 1F, 0F, 0F);
            GlStateManager.translate(0F, -0.75F, 0F);
            super.render(e, a, b, idade, yaw, pitch, escala);
            GlStateManager.popMatrix();
        }

        @Override
        public void setRotationAngles(float balanco, float forca, float idade, float yaw, float pitch,
                                      float escala, Entity ent) {
            super.setRotationAngles(balanco, forca, idade, yaw, pitch, escala, ent);
            KusabiTomoe t = (KusabiTomoe) ent;
            giro = 0F;
            inclina = 0F;
            float onda = MathHelper.sin(idade * 0.1F) * 0.05F;
            // guarda: laminas baixas e abertas
            pose(bipedRightArm, -0.35F + onda, 0.2F, 0.45F, 1F);
            pose(bipedLeftArm, -0.35F - onda, -0.2F, -0.45F, 1F);

            float k = t.ataqueCliente + (idade - t.ticksExisted);
            if (t.ataque() != KusabiTomoe.KIRIN) k *= t.fase() == 2 ? 1.5F : 1.25F;
            if (t.entrando() > 0) {
                // suspensa: recolhida, como se dormisse no vento
                float solta = t.entrando() > KusabiTomoe.DESCIDA ? 1F : t.entrando() / (float) KusabiTomoe.DESCIDA;
                inclina = 22F * solta;
                bipedHead.rotateAngleX = mistura(bipedHead.rotateAngleX, 0.45F, solta);
                bipedHead.rotateAngleZ = 0.22F * solta;
                pose(bipedRightArm, 0.25F, 0F, 0.3F, solta);
                pose(bipedLeftArm, 0.5F, 0F, -0.2F, solta);
                bipedRightLeg.rotateAngleX = mistura(bipedRightLeg.rotateAngleX, -1.15F + onda, solta);
                bipedLeftLeg.rotateAngleX = mistura(bipedLeftLeg.rotateAngleX, -0.35F - onda, solta);
            } else if (KusabiMod.Postura.quebrada(t)) {
                inclina = 28F;
                pose(bipedRightArm, -0.2F, 0F, 0.2F, 1F);
                pose(bipedLeftArm, -0.2F, 0F, -0.2F, 1F);
            } else if (t.defendendo()) {
                pose(bipedRightArm, -1.45F, -0.75F, 0F, 1F);
                pose(bipedLeftArm, -1.45F, 0.75F, 0F, 1F);
                bipedRightLeg.rotateAngleX = -0.35F;
                bipedLeftLeg.rotateAngleX = 0.35F;
            } else if (t.ataque() == KusabiTomoe.DANCA) {
                // direita, esquerda e as duas juntas, com um passo para cada corte
                float c1 = rampa(k, 5F, 9F), c2 = rampa(k, 13F, 17F), ergue = rampa(k, 18F, 24F);
                float c3 = rampa(k, 25F, 29F), p = rampa(k, 0F, 5F) * (1F - rampa(k, 31F, 36F));
                float dx = mistura(mistura(-2.6F, -0.5F, c1), mistura(-2.8F, -0.6F, c3), ergue);
                float dy = mistura(mistura(0.8F, -0.8F, c1), mistura(0.4F, -0.4F, c3), ergue);
                float ex = mistura(mistura(-1.5F, -1.5F, c2), mistura(-2.8F, -0.6F, c3), ergue);
                float ey = mistura(mistura(-1.2F, 0.9F, c2), mistura(-0.4F, 0.4F, c3), ergue);
                pose(bipedRightArm, dx, dy, 0.2F, p);
                pose(bipedLeftArm, mistura(0.4F, ex, rampa(k, 8F, 12F)), ey, -0.2F, p);
                giro = mistura(mistura(30F, -35F, c1), 30F, c2) * p * (1F - ergue);
                inclina = (-8F * ergue * (1F - c3) + 22F * c3) * p;
                bipedRightLeg.rotateAngleX = -0.55F * p;
                bipedLeftLeg.rotateAngleX = 0.55F * p;
            } else if (t.ataque() == KusabiTomoe.GIRO) {
                float arma = rampa(k, 0F, 9F), roda = rampa(k, 9F, 18F), p = arma * (1F - rampa(k, 19F, 26F));
                pose(bipedRightArm, -1.55F, 1.35F, 0F, p);
                pose(bipedLeftArm, -1.55F, -1.35F, 0F, p);
                giro = 360F * roda + 40F * arma * (1F - roda);
                inclina = 14F * p;
                bipedRightLeg.rotateAngleX = -0.7F * p;
                bipedLeftLeg.rotateAngleX = 0.5F * p;
            } else if (t.ataque() == KusabiTomoe.INVESTIDA) {
                float recua = rampa(k, 0F, 10F), corta = rampa(k, 15F, 19F), p = recua * (1F - rampa(k, 23F, 30F));
                pose(bipedRightArm, mistura(0.9F, -1.5F, corta), mistura(0.3F, -0.9F, corta), 0.3F, p);
                pose(bipedLeftArm, mistura(0.9F, -1.5F, corta), mistura(-0.3F, 0.9F, corta), -0.3F, p);
                inclina = 35F * p;
                bipedRightLeg.rotateAngleX = -0.8F * p;
                bipedLeftLeg.rotateAngleX = 0.9F * p;
            } else if (t.ataque() == KusabiTomoe.RAIO) {
                float sobe = rampa(k, 0F, 20F), desce = rampa(k, 30F, 34F), p = sobe * (1F - rampa(k, 38F, 46F));
                pose(bipedRightArm, mistura(-3.1F, -0.8F, desce), 0F, 0.15F, p);
                pose(bipedLeftArm, mistura(-0.2F, -1.5F, desce), 0.3F, -0.6F, p);
                inclina = mistura(-12F, 20F, desce) * p;
                bipedHead.rotateAngleX -= 0.4F * sobe * (1F - desce);
            } else if (t.ataque() == KusabiTomoe.ONDA) {
                // as duas laminas bem altas, depois um unico corte ate o chao
                float sobe = rampa(k, 0F, 17F), desce = rampa(k, 20F, 23F), p = sobe * (1F - rampa(k, 31F, 40F));
                pose(bipedRightArm, mistura(-3.1F, -0.35F, desce), -0.25F, 0F, p);
                pose(bipedLeftArm, mistura(-3.1F, -0.35F, desce), 0.25F, 0F, p);
                inclina = mistura(-18F, 38F, desce) * p;
                bipedRightLeg.rotateAngleX = -0.8F * p;
                bipedLeftLeg.rotateAngleX = 0.7F * p;
            } else if (t.ataque() == KusabiTomoe.KIRIN) {
                float sobe = rampa(k, 0F, 4F), desce = rampa(k, 9F, 12F), p = sobe * (1F - rampa(k, 20F, 30F));
                pose(bipedRightArm, mistura(-3.14F, -1.4F, desce), 0F, 0.05F, p);
                pose(bipedLeftArm, 0.3F, 0F, -0.9F, p);
                inclina = mistura(-10F, 16F, desce) * p;
                bipedHead.rotateAngleX -= 0.5F * p * (1F - desce);
            } else if (t.ataque() == KusabiTomoe.ESQUIVA) {
                float p = MathHelper.sin((float) Math.PI * MathHelper.clamp(k / 10F, 0F, 1F));
                inclina = -20F * p;
                pose(bipedRightArm, 0.8F, 0F, 0.9F, p);
                pose(bipedLeftArm, 0.8F, 0F, -0.9F, p);
                bipedRightLeg.rotateAngleX = -0.9F * p;
                bipedLeftLeg.rotateAngleX = 0.4F * p;
            }
            ModelBase.copyModelAngles(bipedHead, bipedHeadwear);
        }
    }
}
