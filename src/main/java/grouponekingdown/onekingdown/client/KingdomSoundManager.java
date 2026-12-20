package grouponekingdown.onekingdown.client;

import grouponekingdown.onekingdown.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public class KingdomSoundManager {
    private static String activeMode = "NONE";
    private static SoundInstance currentMusic = null;
    private static int replayDelayTicks = 0;

    public static void applyServerAudioState(String musicMode, String oneShotCue) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        String normalized = (musicMode == null || musicMode.isEmpty()) ? "NONE" : musicMode;
        boolean hasCue = "HORN".equals(oneShotCue) || "VICTORY".equals(oneShotCue);

        // 1. Efeitos pontuais (trombeta / fanfarra) interrompem a trilha atual para nao sobrepor
        if ("HORN".equals(oneShotCue)) {
            stopCurrentMusic();
            mc.getMusicManager().stopPlaying();
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.INVASION_HORN.get(), 1.0F, 1.0F));
            activeMode = normalized;
            replayDelayTicks = 70; // 3,5s de trombeta antes de entrar a musica de batalha
            return;
        }

        if ("VICTORY".equals(oneShotCue)) {
            stopCurrentMusic();
            mc.getMusicManager().stopPlaying();
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.INVASION_VICTORY.get(), 1.0F, 0.9F));
            activeMode = normalized;
            replayDelayTicks = 110; // 5,5s para a fanfarra tocar inteira antes de voltar city_medieval
            return;
        }

        // 2. Troca normal de trilha (NONE / CITY / INVASION)
        if (!normalized.equals(activeMode)) {
            stopCurrentMusic();
            activeMode = normalized;
            replayDelayTicks = 5;
        }
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            stopCurrentMusic();
            activeMode = "NONE";
            return;
        }

        if ("NONE".equals(activeMode)) return;

        // Impede que o MusicManager vanilla interrompa ou sobreponha a trilha medieval
        mc.getMusicManager().stopPlaying();

        if (currentMusic != null && mc.getSoundManager().isActive(currentMusic)) {
            return;
        }

        if (replayDelayTicks > 0) {
            replayDelayTicks--;
            return;
        }

        SoundEvent track = switch (activeMode) {
            case "INVASION" -> ModSounds.INVASION_MUSIC.get();
            case "CITY" -> ModSounds.CITY_MUSIC.get();
            default -> null;
        };

        if (track != null) {
            currentMusic = SimpleSoundInstance.forMusic(track);
            mc.getSoundManager().play(currentMusic);
            replayDelayTicks = 20; // 1s entre loops quando a faixa terminar
        }
    }

    public static void stopCurrentMusic() {
        Minecraft mc = Minecraft.getInstance();
        if (currentMusic != null) {
            mc.getSoundManager().stop(currentMusic);
            currentMusic = null;
        }
    }
}
