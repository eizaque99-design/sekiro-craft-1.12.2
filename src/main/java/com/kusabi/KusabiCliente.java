package com.kusabi;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.util.ResourceLocation;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MouseHelper;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;

/** Lado do cliente: HUD, barras dos mobs, camera e trava de mira. */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = KusabiMod.ID)
public class KusabiCliente {
    static final double ALCANCE = 20.0D;
    static final double ALCANCE_PERDA = 24.0D;

    private static final Map<Integer, KusabiExtras.Estado> estados = new HashMap<>();
    private static final Set<Integer> jogadoresSemAntebraco = new HashSet<>();
    private static final Set<Integer> jogadoresComProthese = new HashSet<>();
    private static boolean okami;
    private static EntityLivingBase alvo;
    private static int semVisao;
    private static float barraSuave;
    private static long ultimoQuadro;
    private static KeyBinding teclaTravar, teclaTrocar, teclaArvore;

    static boolean ehOkami() {
        return okami;
    }

    static boolean semAntebraco(int id) {
        return jogadoresSemAntebraco.contains(id);
    }

    static boolean temProthese(int id) {
        return jogadoresComProthese.contains(id);
    }

    static void receberBraco(final int id, final boolean semAntebraco, final boolean protese) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            if (semAntebraco) jogadoresSemAntebraco.add(id);
            else jogadoresSemAntebraco.remove(id);
            if (protese) jogadoresComProthese.add(id);
            else jogadoresComProthese.remove(id);
        });
    }

    static EntityLivingBase alvoTravado() {
        return alvo;
    }

    static void iniciar() {
        KusabiAnim.instalar();
        KusabiEsqueleto.instalarArmadura();
        for (net.minecraft.client.renderer.entity.RenderPlayer render
                : Minecraft.getMinecraft().getRenderManager().getSkinMap().values()) {
            render.addLayer(new KusabiProtheseRender(render));
        }
        KusabiMovimentoCliente.iniciar();
        net.minecraftforge.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                EntitySamuraiErrante.class, manager -> new RenderBiped<EntitySamuraiErrante>(
                        manager, new ModelBiped(), 0.5F) {
                    private final ResourceLocation textura = new ResourceLocation(
                            KusabiMod.ID, "textures/entity/samurai_errante.png");
                    @Override protected ResourceLocation getEntityTexture(EntitySamuraiErrante entidade) {
                        return textura;
                    }
                });
        teclaTravar = new KeyBinding("key.kusabi.travar", Keyboard.KEY_R, "key.categories.kusabi");
        teclaTrocar = new KeyBinding("key.kusabi.trocar", Keyboard.KEY_V, "key.categories.kusabi");
        teclaArvore = new KeyBinding("key.kusabi.arvore", Keyboard.KEY_K, "key.categories.kusabi");
        ClientRegistry.registerKeyBinding(teclaTravar);
        ClientRegistry.registerKeyBinding(teclaTrocar);
        ClientRegistry.registerKeyBinding(teclaArvore);
        // Ignora o mouse enquanto a mira estiver travada
        Minecraft.getMinecraft().mouseHelper = new MouseHelper() {
            @Override
            public void mouseXYChange() {
                super.mouseXYChange();
                if (alvo != null) {
                    deltaX = 0;
                    deltaY = 0;
                }
            }
        };
    }

    static void receber(final KusabiExtras.Estado m) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            estados.put(m.id, m);
            if (m.okami >= 0) okami = m.okami == 1;
        });
    }

    @SubscribeEvent
    public static void sair(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            estados.clear();
            jogadoresSemAntebraco.clear();
            jogadoresComProthese.clear();
            okami = false;
            alvo = null;
            barraSuave = 0;
        });
    }

    // ---------------- Barra do jogador ----------------
    @SubscribeEvent
    public static void hud(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) return;
        KusabiExtras.Estado s = estados.get(mc.player.getEntityId());
        float max = KusabiMod.Postura.MAX_JOGADOR;
        float real = s == null ? 0 : s.quebrada ? max : s.postura;
        barraSuave += (real - barraSuave) * 0.15F;
        if (barraSuave < 0.5F && real == 0) return;

        int meio = e.getResolution().getScaledWidth() / 2;
        int y = e.getResolution().getScaledHeight() - 57;
        int metade = (int) (60 * Math.min(1F, barraSuave / max)); // cresce do centro
        boolean pisca = s != null && s.quebrada && (System.currentTimeMillis() / 120) % 2 == 0;
        int cor = s != null && s.quebrada ? (pisca ? 0xFFFFFFFF : 0xFFD01818)
                : barraSuave > max * 0.7F ? 0xFFFF6A00 : 0xFFF2B600;
        Gui.drawRect(meio - 61, y - 1, meio + 61, y + 5, 0xB0000000);
        Gui.drawRect(meio - metade, y, meio + metade, y + 4, cor);
        Gui.drawRect(meio, y - 2, meio + 1, y + 6, 0xFFFFFFFF);
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    // ---------------- Barra e marcador sobre os mobs ----------------
    @SubscribeEvent
    public static void sobreOMob(RenderLivingEvent.Specials.Post e) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityLivingBase ent = e.getEntity();
        if (ent == mc.player || !combatente(ent)) return;
        KusabiExtras.Estado s = estados.get(ent.getEntityId());
        boolean samurai = ent instanceof EntitySamuraiErrante;
        boolean barra = s != null && (s.postura > 0 || s.quebrada);
        if (!barra && ent != alvo && !samurai) return;

        if (samurai) {
            abrir(e.getX(), e.getY() + ent.height + 0.48D, e.getZ());
            float vida = Math.max(0F, ent.getHealth() / ent.getMaxHealth());
            int larguraVida = (int) (40F * Math.min(1F, vida));
            Gui.drawRect(-21, -1, 21, 4, 0xC0000000);
            Gui.drawRect(-20, 0, -20 + larguraVida, 3, 0xFFE13B32);
            fechar();

            float posturaSamurai = s == null ? 0F : s.postura;
            boolean quebradaSamurai = s != null && s.quebrada;
            abrir(e.getX(), e.getY() + ent.height + 0.62D, e.getZ());
            int larguraPostura = quebradaSamurai ? 40 : (int) (40F * Math.min(1F, posturaSamurai / 100F));
            boolean pisca = quebradaSamurai && (System.currentTimeMillis() / 120) % 2 == 0;
            Gui.drawRect(-21, -1, 21, 4, 0xC0000000);
            Gui.drawRect(-20, 0, -20 + larguraPostura, 3,
                    quebradaSamurai ? (pisca ? 0xFFFFFFFF : 0xFFD01818) : 0xFFF2B600);
            fechar();
        } else if (barra) {
            abrir(e.getX(), e.getY() + ent.height + 0.55D, e.getZ());
            int largura = s.quebrada ? 40 : (int) (40 * Math.min(1F, s.postura / 100F));
            boolean pisca = s.quebrada && (System.currentTimeMillis() / 120) % 2 == 0;
            Gui.drawRect(-21, -1, 21, 4, 0xB0000000);
            Gui.drawRect(-largura / 2, 0, largura - largura / 2, 3,
                    s.quebrada ? (pisca ? 0xFFFFFFFF : 0xFFD01818) : 0xFFF2B600);
            fechar();
        }
        if (ent == alvo) {
            abrir(e.getX(), e.getY() + ent.height * 0.6D, e.getZ());
            GlStateManager.disableDepth();
            Gui.drawRect(-2, -2, 2, 2, 0xC0A00000);
            Gui.drawRect(-1, -1, 1, 1, 0xFFFFFFFF);
            GlStateManager.enableDepth();
            fechar();
        }
    }

    private static void abrir(double x, double y, double z) {
        RenderManager rm = Minecraft.getMinecraft().getRenderManager();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(-rm.playerViewY, 0F, 1F, 0F);
        GlStateManager.rotate(rm.playerViewX, 1F, 0F, 0F);
        GlStateManager.scale(-0.025F, -0.025F, 0.025F);
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
    }

    private static void fechar() {
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.color(1F, 1F, 1F, 1F);
        GlStateManager.popMatrix();
    }

    // ---------------- Trava de mira e camera ----------------
    static boolean combatente(EntityLivingBase e) {
        return !(e instanceof EntityArmorStand) && (e instanceof EntityLiving || e instanceof EntityPlayer);
    }

    private static boolean valido(EntityPlayerSP p, EntityLivingBase e, double alcance) {
        return e != p && combatente(e) && e.isEntityAlive() && !e.isInvisible()
                && e.world == p.world && p.getDistance(e) <= alcance;
    }

    private static double angulo(EntityPlayerSP p, EntityLivingBase e) {
        Vec3d para = new Vec3d(e.posX - p.posX, e.posY + e.height / 2 - (p.posY + p.getEyeHeight()),
                e.posZ - p.posZ).normalize();
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, para.dotProduct(p.getLookVec())))));
    }

    private static List<EntityLivingBase> candidatos(EntityPlayerSP p) {
        List<EntityLivingBase> lista = new ArrayList<>();
        for (EntityLivingBase e : p.world.getEntitiesWithinAABB(EntityLivingBase.class,
                p.getEntityBoundingBox().grow(ALCANCE))) {
            if (valido(p, e, ALCANCE) && p.canEntityBeSeen(e)) lista.add(e);
        }
        // Menor nota = dentro da visao e mais perto
        lista.sort(Comparator.comparingDouble(e ->
                angulo(p, e) + p.getDistance(e) * 2 + (angulo(p, e) > 60 ? 500 : 0)));
        return lista;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP p = mc.player;
        if (p == null) return;

        while (teclaTravar.isPressed()) {
            if (alvo != null) {
                alvo = null;
            } else {
                List<EntityLivingBase> l = candidatos(p);
                alvo = l.isEmpty() ? null : l.get(0);
                semVisao = 0;
            }
        }
        while (teclaTrocar.isPressed()) {
            if (alvo == null) continue;
            List<EntityLivingBase> l = candidatos(p);
            l.sort(Comparator.comparingInt(EntityLivingBase::getEntityId));
            if (!l.isEmpty()) alvo = l.get((l.indexOf(alvo) + 1) % l.size());
            semVisao = 0;
        }
        if (alvo != null) {
            semVisao = p.canEntityBeSeen(alvo) ? 0 : semVisao + 1;
            if (!valido(p, alvo, ALCANCE_PERDA) || semVisao > 40 || !p.isEntityAlive()) alvo = null;
        }
    }

    @SubscribeEvent
    public static void teclas(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null || mc.currentScreen != null) return;
        while (teclaArvore != null && teclaArvore.isPressed()) abrirArvore();
    }


    // Aba de habilidades integrada à tela do inventário vanilla.
    private static final int BOTAO_ABA_HABILIDADES = 18765;

    static void abrirArvore() {
        Minecraft.getMinecraft().displayGuiScreen(new TelaHabilidades());
    }

    @SubscribeEvent
    public static void abaInventario(GuiScreenEvent.InitGuiEvent.Post e) {
        if (!(e.getGui() instanceof GuiInventory)) return;
        int x = e.getGui().width / 2 + 10;
        int y = e.getGui().height / 2 - 78;
        e.getButtonList().add(new GuiButton(BOTAO_ABA_HABILIDADES, x, y, 72, 20, "Habilidades"));
    }

    @SubscribeEvent
    public static void clicarAbaInventario(GuiScreenEvent.ActionPerformedEvent.Post e) {
        if (e.getGui() instanceof GuiInventory && e.getButton().id == BOTAO_ABA_HABILIDADES) {
            abrirArvore();
        }
    }

    private static class TelaHabilidades extends GuiScreen {
        private static final int DESBLOQUEAR = 0;
        private static final int EQUIPAR = 1;

        @Override
        public void initGui() {
            buttonList.clear();
            int cx = width / 2;
            int base = height / 2;
            buttonList.add(new GuiButton(DESBLOQUEAR, cx - 105, base + 76, 210, 20,
                    "Desbloquear habilidade (5 níveis)"));
            buttonList.add(new GuiButton(EQUIPAR, cx - 105, base + 100, 210, 20,
                    "Equipar Fushigiri no slot"));
        }

        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            drawDefaultBackground();
            int cx = width / 2;
            int top = Math.max(8, height / 2 - 112);
            drawCenteredString(fontRenderer, "SHINOBI — ÁRVORE DE HABILIDADES", cx, top, 0xE8E2D8);
            drawCenteredString(fontRenderer, "CAMINHO DA LÂMINA", cx, top + 20, 0xB8A18A);

            // Linha visual da árvore: nó principal ligado ao nó da técnica.
            Gui.drawRect(cx - 1, top + 47, cx + 1, top + 91, 0xFF766052);
            Gui.drawRect(cx - 5, top + 39, cx + 5, top + 49, 0xFFB9A28A);
            Gui.drawRect(cx - 7, top + 75, cx + 7, top + 89, 0xFF8F252B);
            drawCenteredString(fontRenderer, "Fundamentos do combate", cx, top + 33, 0xCFCFCF);
            drawCenteredString(fontRenderer, "MORTAL BLADE", cx, top + 58, 0xFFF0D5C0);
            drawCenteredString(fontRenderer, "FUSHIGIRI — segundo corte", cx, top + 91, 0xFFD36B70);

            // Slot dedicado, separado dos espaços normais da hotbar.
            int sx = cx - 90;
            int sy = top + 117;
            Gui.drawRect(sx, sy, sx + 180, sy + 37, 0xCC171313);
            Gui.drawRect(sx, sy, sx + 180, sy + 1, 0xFF8F252B);
            Gui.drawRect(sx, sy + 36, sx + 180, sy + 37, 0xFF8F252B);
            drawString(fontRenderer, "SLOT DE HABILIDADE", sx + 7, sy + 5, 0xFFB9A28A);
            drawString(fontRenderer, "[ I ]  Fushigiri / Mortal Blade", sx + 7, sy + 19, 0xFFF0E5DC);
            drawCenteredString(fontRenderer, "RMB + LMB: Mortal Draw  |  LMB novamente: Fushigiri", cx, top + 161, 0xFFBDBDBD);
            drawCenteredString(fontRenderer, "Recarga: 15 segundos  •  Custo de uso: nenhum", cx, top + 174, 0xFFAAAAAA);
            super.drawScreen(mouseX, mouseY, partialTicks);
        }

        @Override
        protected void actionPerformed(GuiButton button) {
            if (KusabiExtras.rede != null) KusabiExtras.rede.sendToServer(new KusabiHabilidades.Acao(button.id));
        }

        @Override public boolean doesGuiPauseGame() { return false; }
    }

    @SubscribeEvent
    public static void quadro(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getMinecraft();
        long agora = System.nanoTime();
        float dt = Math.min(0.1F, (agora - ultimoQuadro) / 1.0e9F);
        ultimoQuadro = agora;
        EntityPlayerSP p = mc.player;
        if (p == null) return;
        if (okami) mc.gameSettings.thirdPersonView = 1;
        if (alvo == null || mc.isGamePaused() || mc.currentScreen != null) return;

        float t = e.renderTickTime;
        Vec3d olhos = p.getPositionEyes(t);
        double x = alvo.lastTickPosX + (alvo.posX - alvo.lastTickPosX) * t - olhos.x;
        double y = alvo.lastTickPosY + (alvo.posY - alvo.lastTickPosY) * t + alvo.height * 0.65 - olhos.y;
        double z = alvo.lastTickPosZ + (alvo.posZ - alvo.lastTickPosZ) * t - olhos.z;
        double plano = MathHelper.sqrt(x * x + z * z);
        float yaw = (float) Math.toDegrees(MathHelper.atan2(z, x)) - 90F;
        float pitch = (float) -Math.toDegrees(MathHelper.atan2(y, plano));
        pitch = MathHelper.clamp(pitch + (plano > 4 ? 10F : 3F), -60F, 60F);

        float f = 1F - (float) Math.exp(-12F * dt); // suavizacao
        p.rotationYaw += MathHelper.wrapDegrees(yaw - p.rotationYaw) * f;
        p.rotationPitch += (pitch - p.rotationPitch) * f;
        p.prevRotationYaw = p.rotationYaw;
        p.prevRotationPitch = p.rotationPitch;
    }
}
