package com.kusabi;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;

/** Tecla J e tela da arvore da Shirasaya. */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = KusabiMod.ID)
public class KusabiShirasayaCliente {
    private static KeyBinding tecla;

    static void iniciar() {
        tecla = new KeyBinding("key.kusabi.arvore_shira", Keyboard.KEY_J, "key.categories.kusabi");
        ClientRegistry.registerKeyBinding(tecla);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || Minecraft.getMinecraft().player == null || tecla == null) return;
        while (tecla.isPressed()) KusabiExtras.rede.sendToServer(new KusabiShirasaya.Pedido(0));
    }

    static void mostrar(final int compradas, final int niveis) {
        final Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> mc.displayGuiScreen(new Tela(compradas, niveis)));
    }

    private static final class Tela extends GuiScreen {
        private static final String[] NOMES = {"Reflexo: janela de parry maior",
                "Maré calma: parry cura 1 coração", "Quarto corte no combo"};
        private final int compradas, niveis;

        Tela(int compradas, int niveis) {
            this.compradas = compradas;
            this.niveis = niveis;
        }

        @Override
        public void initGui() {
            buttonList.clear();
            for (int i = 0; i < NOMES.length; i++) {
                boolean tem = (compradas & (1 << i)) != 0;
                String texto = NOMES[i] + (tem ? "  [aprendida]" : "  (" + KusabiShirasaya.CUSTO[i] + " níveis)");
                GuiButton b = new GuiButton(i + 1, width / 2 - 125, height / 2 - 40 + i * 28, 250, 20, texto);
                b.enabled = !tem && niveis >= KusabiShirasaya.CUSTO[i];
                buttonList.add(b);
            }
        }

        @Override
        protected void actionPerformed(GuiButton b) {
            KusabiExtras.rede.sendToServer(new KusabiShirasaya.Pedido(b.id));
        }

        @Override
        public void drawScreen(int x, int y, float parcial) {
            drawDefaultBackground();
            drawCenteredString(fontRenderer, "Árvore da Shirasaya", width / 2, height / 2 - 70, 0xF2E2C4);
            drawCenteredString(fontRenderer, "Seus níveis: " + niveis, width / 2, height / 2 - 56, 0x80FF80);
            super.drawScreen(x, y, parcial);
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }
}
