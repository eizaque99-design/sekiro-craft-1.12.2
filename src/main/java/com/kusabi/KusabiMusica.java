package com.kusabi;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

/** Musica de batalha da Tomoe. Volume pelo controle "Jukebox / Blocos Musicais". */
public class KusabiMusica {
    private static final ResourceLocation ID = new ResourceLocation(KusabiMod.ID, "musica.tomoe");
    static final SoundEvent BATALHA = new SoundEvent(ID).setRegistryName(ID);

    @Mod.EventBusSubscriber(modid = KusabiMod.ID)
    public static class Registro {
        @SubscribeEvent
        public static void sons(RegistryEvent.Register<SoundEvent> e) {
            e.getRegistry().register(BATALHA);
        }
    }

    @Mod.EventBusSubscriber(value = Side.CLIENT, modid = KusabiMod.ID)
    public static class Cliente {
        private static Faixa faixa;
        private static ISound ambiente; // ultima musica normal que comecou

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.world == null) {
                faixa = null;
                return;
            }
            boolean lutando = KusabiTomoeCliente.emBatalha();
            if (lutando && (faixa == null || faixa.isDonePlaying())) {
                if (ambiente != null) mc.getSoundHandler().stopSound(ambiente); // cala a musica ambiente
                faixa = new Faixa();
                mc.getSoundHandler().playSound(faixa);
            }
            if (faixa != null) faixa.subindo = lutando;
        }

        /** Enquanto a batalha toca, a musica normal nao recomeca por cima. */
        @SubscribeEvent
        public static void semMusicaAmbiente(PlaySoundEvent e) {
            if (e.getSound() == null || e.getSound().getCategory() != SoundCategory.MUSIC) return;
            if (faixa != null && !faixa.isDonePlaying()) e.setResultSound(null);
            else ambiente = e.getSound();
        }
    }

    private static final class Faixa extends MovingSound {
        boolean subindo = true;

        Faixa() {
            super(BATALHA, SoundCategory.RECORDS);
            repeat = true;
            repeatDelay = 0;
            volume = 0.05F;
            attenuationType = ISound.AttenuationType.NONE;
        }

        @Override
        public void update() {
            // entra e sai suavemente
            volume = subindo ? Math.min(0.9F, volume + 0.02F) : volume - 0.015F;
            if (volume <= 0F) donePlaying = true;
        }
    }
}
