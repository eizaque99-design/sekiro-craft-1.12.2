package com.kusabi;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

/** Lado do cliente: clique do combo e animacoes do corpo. */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = KusabiMod.ID)
public class KusabiAnim {
    // Cada linha e um quadro. Direcoes em graus: az 0 = frente, 90 = direita; el + = para cima.
    // momento | braco direito az,el | lamina az,el | braco esquerdo az,el |
    // torcao do tronco (rad) | perna direita, esquerda (rad) | giro, inclinacao (graus) | abaixa (blocos)
    static final float[][][] GOLPES = {
        { // 1: diagonal descendente
            {0.00F,  20, -50,    0,  10,  -20, -80,   0.0F,  0.0F,  0.0F,    0,  0, 0.00F},
            {0.25F, 110,  55,  160,  30,  -30, -20,   0.6F,  0.2F, -0.2F,    0, -8, 0.00F},
            {0.60F,   0,   0,  -20,   5, -110, -45,  -0.3F, -0.6F,  0.5F,    0, 14, 0.10F},
            {1.00F, -55, -45, -100, -20, -140, -35,  -0.6F, -0.6F,  0.5F,    0, 18, 0.12F},
        },
        { // 2: diagonal ascendente, termina no alto
            {0.00F, -55, -45, -100, -20, -140, -35,  -0.6F, -0.6F,  0.5F,    0, 18, 0.12F},
            {0.50F,   0,   5,  -10,  40, -110, -40,   0.1F, -0.5F,  0.4F,    0,  8, 0.08F},
            {1.00F,  60,  75,  150,  35,  -70, -45,   0.6F, -0.3F,  0.3F,    0, -6, 0.00F},
        },
        { // 3: giro horario no pe direito com corte horizontal
            {0.00F,  60,  75,  150,  35,  -70, -45,   0.6F, -0.3F,  0.3F,    0, -6, 0.00F},
            {0.18F,  95,   0,   20,   0, -120, -20,   0.3F, -0.9F,  0.9F,    0, 22, 0.25F},
            {0.80F,  70,   0,  -10,   0, -120, -20,  -0.2F, -0.9F,  0.9F,  360, 22, 0.25F},
            {1.00F,  90,   0,   20,   0, -110, -30,   0.4F, -0.8F,  0.7F,  360, 16, 0.18F},
        },
        { // 4: horizontal da direita para a esquerda ate atras
            {0.00F,  90,   0,   20,   0, -110, -30,   0.4F, -0.8F,  0.7F,    0, 16, 0.18F},
            {0.25F, 110,   5,   80,   5, -100, -30,   0.7F, -0.6F,  0.5F,    0,  8, 0.12F},
            {0.65F,   0,   0,  -60,   0, -130, -30,  -0.4F, -0.7F,  0.6F,    0, 18, 0.15F},
            {1.00F, -70,  -5, -165,  -5, -140, -30,  -0.9F, -0.6F,  0.5F,    0, 14, 0.12F},
        },
        { // 5: vertical potente terminando no joelho
            {0.00F, -70,  -5, -165,  -5, -140, -30,  -0.9F, -0.6F,  0.5F,    0, 14, 0.12F},
            {0.40F,   0,  80,  180,  10,   25,  75,   0.0F, -0.2F,  0.2F,    0,-18, 0.00F},
            {0.58F,   0, -30,    0,  30,   30, -30,   0.0F, -1.45F, 0.15F,    0, 22, 0.31F},
            {1.00F,   0, -55,    0,  10,   30, -55,   0.0F, -1.45F, 0.15F,    0, 26, 0.33F},
        },
        { // Lamina Mortal 1: armada longa e corte do alto direito ao baixo esquerdo
            {0.00F,  30,   0,   10,  20,   10, -10,   0.1F, -0.2F,  0.2F,    0,   0, 0.00F},
            {0.25F,  95,  30,  150,  10,   50,  10,   0.7F, -0.4F,  0.4F,    0,  -6, 0.08F},
            {0.45F, 110,  60,  170,  30,   55,  45,   0.9F, -0.6F,  0.5F,    0, -12, 0.14F},
            {0.58F,  15,  10,    5,  10,   25,   5,   0.0F, -1.0F,  0.9F,    0,  20, 0.25F},
            {0.70F, -50, -35,  -95, -20,  -20, -35,  -0.8F, -1.0F,  0.9F,    0,  28, 0.30F},
            {1.00F, -70, -50, -135, -10,  -35, -45,  -1.0F, -0.9F,  0.8F,    0,  22, 0.26F},
        },
        { // Lamina Mortal 2: do alto esquerdo ao baixo direito, fechando o X
            {0.00F, -70, -50, -135, -10,  -35, -45,  -1.0F, -0.9F,  0.8F,    0,  22, 0.26F},
            {0.30F, -75,  20, -150,  20,  -50,  20,  -1.0F, -0.6F,  0.5F,    0,   0, 0.10F},
            {0.45F, -65,  65, -170,  35,  -45,  60,  -0.9F, -0.6F,  0.5F,    0, -14, 0.14F},
            {0.58F,  -5,  10,   -5,  15,  -15,   5,   0.0F, -1.1F,  1.0F,    0,  22, 0.28F},
            {0.70F,  55, -30,   80, -20,   20, -35,   0.8F, -1.1F,  1.0F,    0,  30, 0.34F},
            {1.00F,  80, -45,  130, -10,   30, -45,   1.0F, -1.0F,  0.9F,    0,  26, 0.30F},
        },
        { // Shirasaya 1: da ponta para baixo, sobe ate o topo da cabeca
            {0.00F,  85, -55,    0, -35, -140, -45,   0.3F, -0.35F, 0.35F,    0,  4, 0.04F},
            {0.28F,  60, -70,  150, -30, -120, -30,   0.6F, -0.6F,  0.5F,     0, 14, 0.14F},
            {0.58F,  10,   0,    0,  60, -140, -35,  -0.1F, -0.6F,  0.5F,     0,  4, 0.08F},
            {1.00F,  10,  75,  180,  20, -150, -20,  -0.4F, -0.4F,  0.4F,     0,-10, 0.00F},
        },
        { // Shirasaya 2: giro com corte horizontal
            {0.00F,  10,  75,  180,  20, -150, -20,  -0.4F, -0.4F,  0.4F,     0,-10, 0.00F},
            {0.18F,  95,   0,   20,   0, -110, -10,   0.4F, -0.8F,  0.8F,     0, 16, 0.18F},
            {0.82F,  70,   0,  -10,   0, -110, -10,  -0.2F, -0.8F,  0.8F,   360, 16, 0.18F},
            {1.00F,  30,  10,  -70,  10, -130, -30,  -0.5F, -0.6F,  0.5F,   360, 10, 0.12F},
        },
        { // Shirasaya 3: transversal, do alto esquerdo para baixo direito
            {0.00F,  30,  10,  -70,  10, -130, -30,  -0.5F, -0.6F,  0.5F,     0, 10, 0.12F},
            {0.30F, -40,  60, -150,  30,  -90, -10,  -0.8F, -0.3F,  0.3F,     0,-10, 0.04F},
            {0.60F,  20,   0,    0,   0, -130, -40,   0.1F, -1.0F,  0.8F,     0, 20, 0.22F},
            {1.00F,  80, -45,  120, -20, -150, -40,   0.7F, -0.9F,  0.7F,     0, 16, 0.18F},
        },
        { // Shirasaya 4 (arvore): corte vertical
            {0.00F,  80, -45,  120, -20, -150, -40,   0.7F, -0.9F,  0.7F,     0, 16, 0.18F},
            {0.45F,   0,  80,  180,  15, -120,  20,   0.0F, -0.2F,  0.2F,     0,-16, 0.00F},
            {0.65F,   0, -25,    0,  30, -140, -30,   0.0F, -1.0F,  0.9F,     0, 28, 0.22F},
            {1.00F,   0, -50,    0,  10, -140, -40,   0.0F, -1.0F,  0.9F,     0, 30, 0.24F},
        },
        { // Trovao de Tomoe: salta, ergue com as duas maos, recebe o raio e corta na horizontal
            {0.00F,  85, -55,    0, -35, -140, -45,   0.0F,  0.0F,  0.0F,    0,  0, 0.00F},
            {0.22F,   0,  75,    0,  80,   18,  72,   0.0F, -0.9F,  0.3F,    0,-10, 0.00F},
            {0.56F,   0,  85,  180,  85,   18,  80,   0.0F, -0.9F,  0.3F,    0,-16, 0.00F},
            {0.64F, 115,   5,  150,   0,   70,   0,   0.8F, -0.6F,  0.5F,    0,  6, 0.05F},
            {0.72F, -60,   0, -130,   0,  -60,  -5,  -0.8F, -0.8F,  0.7F,    0, 18, 0.18F},
            {1.00F, -75, -10, -150, -10,  -75, -15,  -0.9F, -0.8F,  0.7F,    0, 16, 0.18F},
        },
    };
    // Dobras por golpe: cotovelo na armada, cotovelo no corte, joelho direito, joelho esquerdo (rad)
    private static final float[][] JUNTAS = {
        {-1.6F, -0.15F, 0.7F, 0.3F},   // 1
        {-0.5F, -0.15F, 0.6F, 0.4F},   // 2
        {-1.0F, -0.10F, 1.1F, 0.1F},   // 3: giro, perna de tras esticada
        {-1.4F, -0.10F, 0.8F, 0.3F},   // 4
        {-1.7F, -0.10F, 1.4F, 1.6F},   // 5: ajoelhado
        {-1.5F, -0.05F, 1.1F, 0.3F},   // Lamina Mortal 1
        {-1.5F, -0.05F, 1.2F, 0.3F},   // Lamina Mortal 2
        {-1.2F, -0.05F, 0.9F, 0.3F},   // Shirasaya 1
        {-1.4F, -0.10F, 0.8F, 0.3F},   // Shirasaya 2
        {-1.8F,  0.00F, 1.2F, 0.2F},   // Shirasaya 3
        {-1.6F, -0.05F, 1.1F, 0.8F},   // Shirasaya 4
        {-0.4F, -0.05F, 1.3F, 0.9F},   // Trovao
    };
    private static final float[] SEGURA = {3F, 3F, 2F, 3F, 8F, 6F, 10F, 3F, 3F, 5F, 8F, 6F}; // ticks parado no fim
    private static final float ENTRADA = 2F;  // ticks para sair da pose anterior
    private static final float SAIDA = 6F;    // ticks para voltar ao normal

    static final class Anim {
        int etapa, inicio;
        float[] origem;   // pose de onde o golpe partiu (null = pose normal)
        float[] atual;    // ultima pose desenhada
        float peso;
    }

    static final Map<Integer, Anim> anims = new HashMap<>();

    /** Troca apenas o modelo do jogador; o renderizador e suas camadas continuam. */
    static void instalar() {
        Map<String, RenderPlayer> mapa = Minecraft.getMinecraft().getRenderManager().getSkinMap();
        for (Map.Entry<String, RenderPlayer> r : mapa.entrySet()) {
            ObfuscationReflectionHelper.setPrivateValue(RenderLivingBase.class, r.getValue(),
                    new ModeloOkami("slim".equals(r.getKey())), "field_77045_g"); // mainModel
        }
    }

    static void receber(final int id, final int etapa) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            Entity ent = mc.world == null ? null : mc.world.getEntityByID(id);
            if (!(ent instanceof EntityPlayer)) return;
            Anim a = anims.get(id);
            if (etapa < 0 || etapa >= GOLPES.length) {
                anims.remove(id);
                return;
            }
            Anim nova = new Anim();
            nova.etapa = etapa;
            nova.inicio = ent.ticksExisted;
            nova.origem = a != null && a.peso > 0.5F ? a.atual : null;
            anims.put(id, nova);
            // pequeno avanco no proprio jogador, com colisao normal do jogo
            if (ent == mc.player && ent.onGround && !KusabiCombo.mortal(etapa) && etapa != KusabiTrovao.ETAPA) {
                float yaw = ent.rotationYaw * 0.017453292F;
                double forca = etapa == KusabiCombo.FINAL ? 0.60D : 0.38D;
                ent.motionX -= MathHelper.sin(yaw) * forca;
                ent.motionZ += MathHelper.cos(yaw) * forca;
            }
        });
    }

    private static long trovaoAte; // janela do segundo clique do trovao

    @SubscribeEvent
    public static void clique(MouseEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP p = mc.player;
        if (p == null || mc.currentScreen != null || !e.isButtonstate() || p.isSpectator()
                || e.getButton() != mc.gameSettings.keyBindAttack.getKeyCode() + 100
                || KusabiBracoCliente.caido(p)) return;

        // defendendo com a Kusabimaru, o clique esquerdo saca a Lamina Mortal
        // (na Shirasaya, o mesmo gesto prepara o Trovao de Tomoe)
        if (p.isHandActive() && p.getActiveItemStack().getItem() instanceof KusabiMod.ItemKusabimaru
                && p.getHeldItemMainhand().getItem() instanceof KusabiMod.ItemKusabimaru) {
            e.setCanceled(true);
            if (p.getHeldItemMainhand().getItem() == KusabiShirasaya.SHIRASAYA) {
                KusabiExtras.rede.sendToServer(new KusabiTrovao.Pedido());
                trovaoAte = mc.world.getTotalWorldTime() + KusabiTrovao.JANELA;
            } else {
                KusabiExtras.rede.sendToServer(new KusabiHabilidades.Acao(3));
            }
            return;
        }
        if (p.getHeldItemMainhand().getItem() != KusabiMod.KUSABIMARU
                && p.getHeldItemMainhand().getItem() != KusabiLamina.LAMINA
                && p.getHeldItemMainhand().getItem() != KusabiShirasaya.SHIRASAYA) return;
        RayTraceResult mira = mc.objectMouseOver;
        int alvo = -1;
        if (mira != null) {
            boolean trovao = p.getHeldItemMainhand().getItem() == KusabiShirasaya.SHIRASAYA
                    && mc.world.getTotalWorldTime() <= trovaoAte;
            if (mira.typeOfHit == RayTraceResult.Type.BLOCK && !trovao) return; // minerar continua normal
            if (mira.typeOfHit == RayTraceResult.Type.ENTITY) {
                if (!(mira.entityHit instanceof EntityLivingBase)) return;
                alvo = mira.entityHit.getEntityId();
            }
        }
        EntityLivingBase travado = KusabiCliente.alvoTravado();
        if (travado != null) alvo = travado.getEntityId();
        e.setCanceled(true);
        KusabiExtras.rede.sendToServer(new KusabiCombo.Clique(alvo));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) {
            anims.clear();
            return;
        }
        for (Map.Entry<Integer, Anim> par : anims.entrySet()) {
            Entity ent = mc.world.getEntityByID(par.getKey());
            if (ent instanceof EntityPlayer
                    && ent.ticksExisted - par.getValue().inicio < KusabiCombo.DURACAO[par.getValue().etapa]) {
                ((EntityPlayer) ent).renderYawOffset = ent.rotationYaw; // corpo acompanha o golpe
                // Lamina Mortal: o avanco vem junto com o corte, depois da armada
                Anim a = par.getValue();
                if (ent == mc.player && ent.onGround && KusabiCombo.mortal(a.etapa)
                        && ent.ticksExisted - a.inicio == KusabiCombo.IMPACTO[a.etapa] - 1) {
                    float yaw = ent.rotationYaw * 0.017453292F;
                    ent.motionX -= MathHelper.sin(yaw) * 0.9D;
                    ent.motionZ += MathHelper.cos(yaw) * 0.9D;
                }
            }
        }
    }

    private static float suave(float x) {
        x = MathHelper.clamp(x, 0F, 1F);
        return x * x * (3F - 2F * x);
    }

    static float[] pose(float[][] quadros, float t) {
        int i = 1;
        while (i < quadros.length - 1 && t > quadros[i][0]) i++;
        float[] a = quadros[i - 1], b = quadros[i];
        float f = MathHelper.clamp((t - a[0]) / (b[0] - a[0]), 0F, 1F);
        float[] r = new float[a.length - 1];
        // Lamina Mortal: curva continua, sem parar em cada quadro
        boolean curva = quadros == GOLPES[KusabiCombo.MORTAL] || quadros == GOLPES[KusabiCombo.MORTAL + 1]
                || quadros == GOLPES[KusabiCombo.SHIRA] || quadros == GOLPES[KusabiCombo.SHIRA + 1];
        float[] antes = quadros[Math.max(0, i - 2)], depois = quadros[Math.min(quadros.length - 1, i + 1)];
        for (int k = 0; k < r.length; k++) {
            float p1 = a[k + 1], p2 = b[k + 1];
            if (!curva) {
                r[k] = p1 + (p2 - p1) * suave(f);
                continue;
            }
            float p0 = antes[k + 1], p3 = depois[k + 1];
            r[k] = 0.5F * (2F * p1 + (p2 - p0) * f + (2F * p0 - 5F * p1 + 4F * p2 - p3) * f * f
                    + (3F * p1 - p0 - 3F * p2 + p3) * f * f * f);
        }
        return r;
    }

    private static float mistura(float de, float para, float peso) {
        return de + (para - de) * peso;
    }

    /** Angulo entre a pose "de" e "para" pelo caminho mais curto. */
    private static float angulo(float de, float para, float peso) {
        return de + (float) Math.IEEEremainder(para - de, Math.PI * 2) * peso;
    }

    private static Vec3d direcao(float az, float el) {
        double a = Math.toRadians(az), e = Math.toRadians(el);
        return new Vec3d(-Math.sin(a) * Math.cos(e), -Math.sin(e), -Math.cos(a) * Math.cos(e));
    }

    /** Gira o braco para apontar em "braco", com a lamina (perpendicular) voltada para "lamina". */
    private static void apontar(ModelRenderer parte, Vec3d braco, Vec3d lamina, float peso) {
        Vec3d b = lamina.subtract(braco.scale(lamina.dotProduct(braco)));
        if (b.lengthSquared() < 1.0E-4D) {
            Vec3d cima = new Vec3d(0, -1, 0);
            b = cima.subtract(braco.scale(cima.dotProduct(braco)));
        }
        Vec3d cz = b.normalize().scale(-1);
        Vec3d cx = braco.crossProduct(cz);
        double seno = MathHelper.clamp(-cx.z, -1D, 1D);
        float y = (float) Math.asin(seno);
        float x, z;
        if (Math.abs(seno) < 0.999D) {
            x = (float) MathHelper.atan2(braco.z, cz.z);
            z = (float) MathHelper.atan2(cx.y, cx.x);
        } else {
            x = (float) MathHelper.atan2(-cz.y, braco.y);
            z = 0F;
        }
        parte.rotateAngleX = angulo(parte.rotateAngleX, x, peso);
        parte.rotateAngleY = angulo(parte.rotateAngleY, y, peso);
        parte.rotateAngleZ = angulo(parte.rotateAngleZ, z, peso);
    }

    /** Calcula a pose do momento; devolve null quando a animacao acabou. */
    private static Anim atualizar(Entity ent, float idade) {
        Anim a = anims.get(ent.getEntityId());
        if (a == null) return null;
        float t = Math.max(0F, idade - a.inicio);
        int dur = KusabiCombo.DURACAO[a.etapa];
        float peso = 1F - suave((t - dur - SEGURA[a.etapa]) / SAIDA);
        if (peso <= 0F) {
            a.peso = 0F;
            return null;
        }
        float[] p = pose(GOLPES[a.etapa], Math.min(1F, t / dur));
        float entrada = suave(t / ENTRADA);
        if (a.origem != null) {
            for (int k = 0; k < p.length; k++) {
                if (k != 9) p[k] = mistura(a.origem[k], p[k], entrada); // 9 = giro
            }
        } else {
            peso *= entrada;
        }
        if (entrada >= 1F) a.origem = null;
        a.atual = p;
        a.peso = peso;
        return a;
    }

    // ---------------- Giro, inclinacao e agachamento do corpo inteiro ----------------
    private static boolean empurrado;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void antesDoCorpo(RenderPlayerEvent.Pre e) {
        EntityPlayer ent = e.getEntityPlayer();
        float parcial = e.getPartialRenderTick();
        Anim a = atualizar(ent, ent.ticksExisted + parcial);
        empurrado = a != null;
        if (a == null) return;
        float yaw = ent.prevRenderYawOffset
                + MathHelper.wrapDegrees(ent.renderYawOffset - ent.prevRenderYawOffset) * parcial;
        float giro = MathHelper.wrapDegrees(a.atual[9]) * a.peso;
        GlStateManager.pushMatrix();
        GlStateManager.translate(e.getX(), e.getY() - a.atual[11] * a.peso, e.getZ());
        GlStateManager.rotate(-yaw, 0F, 1F, 0F);
        GlStateManager.rotate(-giro, 0F, 1F, 0F);             // negativo = sentido horario
        GlStateManager.translate(0F, 0.7F, 0F);
        GlStateManager.rotate(a.atual[10] * a.peso, 1F, 0F, 0F); // coluna para a frente
        GlStateManager.translate(0F, -0.7F, 0F);
        GlStateManager.rotate(yaw, 0F, 1F, 0F);
        GlStateManager.translate(-e.getX(), -e.getY(), -e.getZ());
    }

    @SubscribeEvent
    public static void depoisDoCorpo(RenderPlayerEvent.Post e) {
        if (empurrado) GlStateManager.popMatrix();
        empurrado = false;
    }

    static boolean atacando(Entity ent) {
        Anim a = anims.get(ent.getEntityId());
        return a != null && ent.ticksExisted - a.inicio
                < KusabiCombo.DURACAO[a.etapa] + SEGURA[a.etapa] + SAIDA;
    }

    /** As camadas da skin acompanham o corpo. */
    static void copiarCamadas(ModelPlayer m) {
        ModelBase.copyModelAngles(m.bipedBody, m.bipedBodyWear);
        ModelBase.copyModelAngles(m.bipedRightArm, m.bipedRightArmwear);
        ModelBase.copyModelAngles(m.bipedLeftArm, m.bipedLeftArmwear);
        ModelBase.copyModelAngles(m.bipedRightLeg, m.bipedRightLegwear);
        ModelBase.copyModelAngles(m.bipedLeftLeg, m.bipedLeftLegwear);
    }

    /** Pose de ataque, corrida, defesa e passo: usada pelo corpo e pela armadura. */
    static void animar(ModelBiped m, KusabiEsqueleto.Juntas j, Entity ent,
                       float limbSwing, float limbSwingAmount, float idade) {
        if (idade == 0F) return; // mao em primeira pessoa fica reta
        dobrasNaturais(j, (EntityPlayer) ent, limbSwing, limbSwingAmount);
        guardaShirasaya(m, j, (EntityPlayer) ent, limbSwingAmount, idade);
        Anim a = atualizar(ent, idade);
        if (a == null) {
            KusabiMovimentoCliente.posar(m, j, ent, limbSwing, limbSwingAmount, idade);
            return;
        }
        float[] p = a.atual;
        float peso = a.peso;

        float tronco = p[6] * peso;
        m.bipedBody.rotateAngleY = tronco;
        m.bipedRightArm.rotationPointX = -MathHelper.cos(tronco) * 5F;
        m.bipedRightArm.rotationPointZ = MathHelper.sin(tronco) * 5F;
        m.bipedLeftArm.rotationPointX = MathHelper.cos(tronco) * 5F;
        m.bipedLeftArm.rotationPointZ = -MathHelper.sin(tronco) * 5F;

        apontar(m.bipedRightArm, direcao(p[0], p[1]), direcao(p[2], p[3]), peso);
        apontar(m.bipedLeftArm, direcao(p[4], p[5]), direcao(0F, 0F), peso);

        // no giro e no final as pernas sempre fazem a base
        boolean base = a.etapa == KusabiCombo.GIRO || a.etapa == KusabiCombo.FINAL || a.etapa >= KusabiCombo.MORTAL; // Shirasaya inclusa
        float pernas = base ? peso : peso * (1F - Math.min(1F, limbSwingAmount * 2F));
        m.bipedRightLeg.rotateAngleX = mistura(m.bipedRightLeg.rotateAngleX, p[7], pernas);
        m.bipedLeftLeg.rotateAngleX = mistura(m.bipedLeftLeg.rotateAngleX, p[8], pernas);

        // cotovelos: dobrados na armada, esticados no corte; joelhos descem junto
        float t = Math.max(0F, idade - a.inicio) / KusabiCombo.DURACAO[a.etapa];
        float[] d = JUNTAS[a.etapa];
        float cotovelo = d[0] * suave(t / 0.3F) * (1F - suave((t - 0.3F) / 0.3F)) + d[1] * suave((t - 0.3F) / 0.3F);
        float descida = suave(t / 0.55F);
        KusabiEsqueleto.Juntas.dobrar(j.cotoveloD, cotovelo, peso);
        KusabiEsqueleto.Juntas.dobrar(j.cotoveloE, cotovelo - 0.2F, peso);
        KusabiEsqueleto.Juntas.dobrar(j.joelhoD, d[2] * descida, pernas);
        KusabiEsqueleto.Juntas.dobrar(j.joelhoE, d[3] * descida, pernas);
    }

    /** Postura da Shirasaya: ponta para baixo, um pe a frente e passo leve. */
    private static void guardaShirasaya(ModelBiped m, KusabiEsqueleto.Juntas j, EntityPlayer p,
                                        float forca, float idade) {
        if (p.getHeldItemMainhand().getItem() != KusabiShirasaya.SHIRASAYA || p.isHandActive()) return;
        float andando = Math.min(1F, forca * 1.5F);
        float respira = MathHelper.sin(idade * 0.07F);
        apontar(m.bipedRightArm, direcao(85F, -55F + respira * 2F), direcao(0F, -35F), 1F);
        m.bipedLeftArm.rotateAngleX += 0.25F;
        m.bipedLeftArm.rotateAngleZ -= 0.15F + respira * 0.03F;
        // passada curta ao andar; parado, direita a frente e esquerda atras
        m.bipedRightLeg.rotateAngleX = m.bipedRightLeg.rotateAngleX * (0.4F + 0.3F * andando) - 0.3F * (1F - andando);
        m.bipedLeftLeg.rotateAngleX = m.bipedLeftLeg.rotateAngleX * (0.4F + 0.3F * andando) + 0.3F * (1F - andando);
        j.joelhoD.rotateAngleX += 0.25F * (1F - andando);
        j.joelhoE.rotateAngleX += 0.1F * (1F - andando);
    }

    /** Dobras de andar e defender. */
    private static void dobrasNaturais(KusabiEsqueleto.Juntas j, EntityPlayer p, float balanco, float forca) {
        float f = Math.min(1F, forca);
        float passo = MathHelper.sin(balanco * 0.6662F);
        j.joelhoD.rotateAngleX = Math.max(0F, passo) * 1.1F * f;
        j.joelhoE.rotateAngleX = Math.max(0F, -passo) * 1.1F * f;
        j.cotoveloD.rotateAngleX = j.cotoveloE.rotateAngleX = -0.12F - 0.25F * f;
        if (p.isHandActive() && p.getHeldItemMainhand().getItem() instanceof KusabiMod.ItemKusabimaru) {
            j.cotoveloD.rotateAngleX = -0.55F;
            j.cotoveloE.rotateAngleX = -0.75F;
            j.joelhoD.rotateAngleX += 0.3F;
            j.joelhoE.rotateAngleX += 0.3F;
        }
    }

    public static class ModeloOkami extends ModelPlayer {
        private final KusabiEsqueleto.Juntas juntas, mangas;
        private final ModelRenderer coto; // ombro sem o braco esquerdo

        ModeloOkami(boolean bracoFino) {
            super(0F, bracoFino);
            float xDireito = bracoFino ? -2F : -3F;
            int larg = bracoFino ? 3 : 4;
            juntas = divide(bipedRightArm, bipedLeftArm, bipedRightLeg, bipedLeftLeg,
                    40, 16, 32, 48, 0, 16, 16, 48, xDireito, -1F, larg, 0F);
            mangas = divide(bipedRightArmwear, bipedLeftArmwear, bipedRightLegwear, bipedLeftLegwear,
                    40, 32, 48, 48, 0, 32, 0, 48, xDireito, -1F, larg, 0.25F);
            coto = new ModelRenderer(this, 32, 48);
            coto.addBox(4F, 0F, -2F, 2, 4, 4);
            coto.setTextureOffset(32, 48).addBox(4F, 3F, -2F, 2, 1, 4, 0.2F); // amarra da manga
            coto.showModel = false;
            bipedBody.addChild(coto);
        }

        private KusabiEsqueleto.Juntas divide(ModelRenderer bd, ModelRenderer be, ModelRenderer pd,
                ModelRenderer pe, int bdu, int bdv, int beu, int bev, int pdu, int pdv, int peu, int pev,
                float xD, float xE, int larg, float folga) {
            KusabiEsqueleto.Juntas j = new KusabiEsqueleto.Juntas();
            j.cotoveloD = KusabiEsqueleto.dividir(this, bd, bdu, bdv, xD, -2F, larg, folga, false);
            j.cotoveloE = KusabiEsqueleto.dividir(this, be, beu, bev, xE, -2F, larg, folga, false);
            j.joelhoD = KusabiEsqueleto.dividir(this, pd, pdu, pdv, -2F, 0F, 4, folga, false);
            j.joelhoE = KusabiEsqueleto.dividir(this, pe, peu, pev, -2F, 0F, 4, folga, false);
            return j;
        }

        @Override
        public void postRenderArm(float escala, EnumHandSide lado) {
            super.postRenderArm(escala, lado);
            KusabiEsqueleto.seguirAntebraco(juntas, lado, escala);
        }

        @Override
        public void setRotationAngles(float limbSwing, float limbSwingAmount, float idade,
                                      float yawCabeca, float pitchCabeca, float escala, Entity ent) {
            super.setRotationAngles(limbSwing, limbSwingAmount, idade, yawCabeca, pitchCabeca, escala, ent);
            juntas.zerar();
            animar(this, juntas, ent, limbSwing, limbSwingAmount, idade);
            KusabiBracoCliente.posar(this, juntas, ent, idade);
            coto.showModel = KusabiBracoCliente.semBraco(ent);
            if (coto.showModel) bipedLeftArm.showModel = bipedLeftArmwear.showModel = false;
            juntas.copiarPara(mangas);
            copiarCamadas(this);
        }
    }
}
