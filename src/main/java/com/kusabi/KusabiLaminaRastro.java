package com.kusabi;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;

/** Rastro em X: vermelho com listras quase pretas, desenhado no mundo. */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = KusabiMod.ID)
public class KusabiLaminaRastro {
    private static final int VIDA = 18;      // ticks na tela
    private static final int PARTES = 24;    // suavidade do arco
    private static final int LISTRAS = 7;    // vermelho e preto alternados

    private static final class Corte {
        Vec3d inicio, fim, frente;
        int idade;
    }

    private static final List<Corte> cortes = new ArrayList<>();

    static void criar(EntityPlayer p, int etapa) {
        double yaw = Math.toRadians(p.rotationYaw);
        Vec3d frente = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d direita = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3d centro = new Vec3d(p.posX, p.posY + 1.1D, p.posZ).add(frente.scale(2.3D));
        double lado = etapa == KusabiCombo.MORTAL ? 1D : -1D;

        Corte c = new Corte();
        c.inicio = centro.add(direita.scale(2.6D * lado)).add(new Vec3d(0, 1.8D, 0));
        c.fim = centro.add(direita.scale(-2.6D * lado)).add(new Vec3d(0, -1.2D, 0));
        c.frente = frente;
        c.idade = -KusabiCombo.IMPACTO[etapa] + 2; // aparece junto com o golpe
        cortes.add(c);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || Minecraft.getMinecraft().isGamePaused()) return;
        if (Minecraft.getMinecraft().world == null) cortes.clear();
        for (Iterator<Corte> it = cortes.iterator(); it.hasNext(); ) {
            if (++it.next().idade > VIDA) it.remove();
        }
    }

    @SubscribeEvent
    public static void desenhar(RenderWorldLastEvent e) {
        Entity camera = Minecraft.getMinecraft().getRenderViewEntity();
        if (cortes.isEmpty() || camera == null) return;
        float t = e.getPartialTicks();
        double cx = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * t;
        double cy = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * t;
        double cz = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * t;

        GlStateManager.pushMatrix();
        GlStateManager.translate(-cx, -cy, -cz);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.depthMask(false);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);

        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (Corte c : cortes) {
            float idade = c.idade + t;
            if (idade < 0) continue;
            float visivel = Math.min(1F, idade / 3F);
            float alfa = idade < 9 ? 1F : Math.max(0F, 1F - (idade - 9F) / (VIDA - 9F));
            Vec3d largura = c.fim.subtract(c.inicio).crossProduct(c.frente).normalize();
            for (int i = 0; i < PARTES; i++) {
                float s0 = visivel * i / PARTES, s1 = visivel * (i + 1) / PARTES;
                for (int k = 0; k < LISTRAS; k++) {
                    boolean preto = k % 2 == 1;
                    float r = preto ? 0.04F : 0.85F, g = 0F, b = preto ? 0F : 0.03F;
                    ponto(buf, c, largura, s0, k, r, g, b, alfa);
                    ponto(buf, c, largura, s0, k + 1, r, g, b, alfa);
                    ponto(buf, c, largura, s1, k + 1, r, g, b, alfa);
                    ponto(buf, c, largura, s1, k, r, g, b, alfa);
                }
            }
        }
        tes.draw();

        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    /** s = posicao ao longo do corte; borda = 0 a LISTRAS, de um lado ao outro. */
    private static void ponto(BufferBuilder buf, Corte c, Vec3d largura, float s, int borda,
                              float r, float g, float b, float alfa) {
        double curva = Math.sin(Math.PI * s);
        double desvio = curva * 0.55D * (2D * borda / LISTRAS - 1D); // pontas finas
        Vec3d p = c.inicio.add(c.fim.subtract(c.inicio).scale(s))
                .add(c.frente.scale(curva * 0.7D))
                .add(largura.scale(desvio));
        buf.pos(p.x, p.y, p.z).color(r, g, b, alfa).endVertex();
    }
}
