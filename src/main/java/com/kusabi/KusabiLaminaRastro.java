package com.kusabi;

import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;

/** Rastro que a lamina deixa no ar, calculado a partir da propria animacao. */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = KusabiMod.ID)
public class KusabiLaminaRastro {
    private static final int AMOSTRAS = 28;   // suavidade do arco
    private static final int LISTRAS = 7;     // faixas ao longo da largura

    @SubscribeEvent
    public static void desenhar(RenderWorldLastEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity camera = mc.getRenderViewEntity();
        if (mc.world == null || camera == null || KusabiAnim.anims.isEmpty()) return;
        float parcial = e.getPartialTicks();

        GlStateManager.pushMatrix();
        GlStateManager.translate(-interpolar(camera.lastTickPosX, camera.posX, parcial),
                -interpolar(camera.lastTickPosY, camera.posY, parcial),
                -interpolar(camera.lastTickPosZ, camera.posZ, parcial));
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.depthMask(false);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);

        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (Map.Entry<Integer, KusabiAnim.Anim> par : KusabiAnim.anims.entrySet()) {
            Entity ent = mc.world.getEntityByID(par.getKey());
            if (ent instanceof EntityPlayer) rastro(buf, (EntityPlayer) ent, par.getValue(), parcial);
        }
        tes.draw();

        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    private static double interpolar(double antes, double agora, float parcial) {
        return antes + (agora - antes) * parcial;
    }

    private static void rastro(BufferBuilder buf, EntityPlayer p, KusabiAnim.Anim a, float parcial) {
        boolean mortal = KusabiCombo.mortal(a.etapa);
        int dur = KusabiCombo.DURACAO[a.etapa];
        float agora = p.ticksExisted + parcial - a.inicio;
        float cauda = mortal ? 8F : 3F;                 // quanto tempo o rastro dura
        float comeco = dur * (mortal ? 0.45F : 0.2F);   // ignora a armada do golpe
        if (agora < comeco || agora > dur + cauda) return;
        float de = mortal ? 0.5F : 0.6F;                // distancia da mao, em blocos
        float ate = mortal ? 4.2F : a.etapa >= KusabiCombo.SHIRA ? 2.2F : 1.6F;               // a lamina mortal alonga o corte

        Vec3d[] dentroAntes = null;
        float alfaAntes = 0F;
        for (int i = 0; i <= AMOSTRAS; i++) {
            float t = agora - cauda * i / AMOSTRAS;
            if (t < comeco) break;
            if (t > dur) continue;
            Vec3d[] lamina = lamina(p, a.etapa, t / dur, parcial, de, ate);
            float alfa = 1F - (float) i / AMOSTRAS;
            if (dentroAntes != null) {
                for (int k = 0; k < LISTRAS; k++) {
                    boolean escura = k % 2 == 1;
                    float r, g, b, opaco;
                    float u0 = (float) k / LISTRAS, u1 = (float) (k + 1) / LISTRAS;
                    if (mortal) {
                        // Alterna pinceladas pretas e vermelhas, com bordas irregulares.
                        r = escura ? 0.025F : 0.92F;
                        g = escura ? 0.005F : 0.015F;
                        b = escura ? 0.018F : 0.035F;
                        float fase = (float) i / AMOSTRAS;
                        float tremor = (float) Math.sin(i * 1.71F + k * 2.37F) * 0.018F;
                        float largura = 0.72F + 0.28F * (float) Math.sin(Math.PI * fase);
                        float centro = (u0 + u1) * 0.5F + tremor;
                        float meia = (u1 - u0) * 0.5F * largura;
                        u0 = Math.max(0F, centro - meia);
                        u1 = Math.min(1F, centro + meia);
                        float variacao = 0.72F + 0.28F * (float) Math.sin(i * 0.83F + k * 1.91F);
                        opaco = (escura ? 0.78F : 0.96F) * variacao;
                    } else {
                        r = g = 0.9F;
                        b = 1F;
                        opaco = escura ? 0.12F : 0.35F;
                    }
                    ponto(buf, dentroAntes, u0, r, g, b, alfaAntes * opaco);
                    ponto(buf, dentroAntes, u1, r, g, b, alfaAntes * opaco);
                    ponto(buf, lamina, u1, r, g, b, alfa * opaco);
                    ponto(buf, lamina, u0, r, g, b, alfa * opaco);
                }
            }
            dentroAntes = lamina;
            alfaAntes = alfa;
        }
    }

    private static void ponto(BufferBuilder buf, Vec3d[] lamina, float u, float r, float g, float b, float a) {
        Vec3d v = lamina[0].add(lamina[1].subtract(lamina[0]).scale(u));
        buf.pos(v.x, v.y, v.z).color(r, g, b, a).endVertex();
    }

    // direcoes no referencial do corpo: x = esquerda, y = cima, z = frente
    private static Vec3d direcao(float az, float el) {
        double a = Math.toRadians(az), e = Math.toRadians(el);
        return new Vec3d(-Math.sin(a) * Math.cos(e), Math.sin(e), Math.cos(a) * Math.cos(e));
    }

    /** Os dois extremos do rastro no mundo, na pose do momento pedido. */
    private static Vec3d[] lamina(EntityPlayer p, int etapa, float t, float parcial, float de, float ate) {
        float[] q = KusabiAnim.pose(KusabiAnim.GOLPES[etapa], t);
        Vec3d braco = direcao(q[0], q[1]);
        Vec3d alvo = direcao(q[2], q[3]);
        Vec3d fio = alvo.subtract(braco.scale(alvo.dotProduct(braco))).normalize();
        fio = fio.scale(0.985D).add(braco.scale(0.174D)); // inclinacao da espada na mao (10 graus)

        double tronco = q[6];
        Vec3d ombro = new Vec3d(-MathHelper.cos((float) tronco) * 0.33D, 1.29D,
                -MathHelper.sin((float) tronco) * 0.33D);
        Vec3d mao = ombro.add(braco.scale(0.58D));

        float yaw = p.prevRenderYawOffset
                + MathHelper.wrapDegrees(p.renderYawOffset - p.prevRenderYawOffset) * parcial;
        Vec3d pes = new Vec3d(interpolar(p.lastTickPosX, p.posX, parcial),
                interpolar(p.lastTickPosY, p.posY, parcial) - q[11],
                interpolar(p.lastTickPosZ, p.posZ, parcial));
        return new Vec3d[] {
            noMundo(mao.add(fio.scale(de)), q[9], q[10], yaw).add(pes),
            noMundo(mao.add(fio.scale(ate)), q[9], q[10], yaw).add(pes)
        };
    }

    /** Mesmas rotacoes aplicadas ao corpo: inclinacao, giro e direcao do jogador. */
    private static Vec3d noMundo(Vec3d v, float giro, float inclina, float yaw) {
        double i = Math.toRadians(inclina);
        double y = v.y - 0.7D;
        double z = y * Math.sin(i) + v.z * Math.cos(i);
        y = y * Math.cos(i) - v.z * Math.sin(i) + 0.7D;
        double g = Math.toRadians(-giro - yaw);
        return new Vec3d(v.x * Math.cos(g) + z * Math.sin(g), y, -v.x * Math.sin(g) + z * Math.cos(g));
    }
}
