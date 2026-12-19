package me.hennesg.cozywarpmenu.ui.sound;

import me.hennesg.cozywarpmenu.config.CozyConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Kleine, leise Sounds für den Screen. Weiche Holz-Klicks statt des harten Vanilla-Buttons,
 * mit etwas Zufall in der Tonhöhe, damit es nicht mechanisch klingt. Abschaltbar über {@link CozyConfig#sounds}.
 */
public final class UiSounds {

    /** Mindestabstand zwischen zwei Hover-Sounds, damit schnelles Überfahren nicht rattert. */
    private static final long HOVER_GAP_NS = 45_000_000L;
    private static long lastHover;

    private UiSounds() {}

    /** Maus kommt über ein Element. */
    public static void hover() {
        long now = System.nanoTime();
        if (now - lastHover < HOVER_GAP_NS) return;
        lastHover = now;
        play(SoundEvents.CHERRY_WOOD_BUTTON_CLICK_ON, 1.85f, 0.12f, 0.2f);
    }

    /** Normaler Klick auf ein Element. */
    public static void click() {
        play(SoundEvents.BAMBOO_WOOD_BUTTON_CLICK_ON, 1.35f, 0.08f, 0.48f);
    }

    /** Wechsel der Kategorie: etwas heller und weicher. */
    public static void select() {
        play(SoundEvents.CHERRY_WOOD_BUTTON_CLICK_ON, 1.45f, 0.06f, 0.55f);
    }

    /** Schalter: an klingt höher als aus. */
    public static void toggle(boolean on) {
        // zwei Schichten: ein knackiger Hebel-Klick plus ein heller Holz-Anschlag, an höher als aus
        play(SoundEvents.LEVER_CLICK, on ? 1.75f : 1.45f, 0.03f, 0.32f);
        play(on ? SoundEvents.BAMBOO_WOOD_BUTTON_CLICK_ON : SoundEvents.BAMBOO_WOOD_BUTTON_CLICK_OFF,
                on ? 1.9f : 1.4f, 0.03f, 0.4f);
    }

    /** Etwas hinzugefügt oder bestätigt. */
    public static void confirm() {
        play(SoundEvents.NOTE_BLOCK_PLING.value(), 1.8f, 0.05f, 0.28f);
    }

    /** Etwas entfernt. */
    public static void remove() {
        play(SoundEvents.BAMBOO_WOOD_BUTTON_CLICK_OFF, 0.9f, 0.05f, 0.5f);
    }

    /** Theme gewechselt: kleines Glitzern. */
    public static void chime() {
        play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.3f, 0.1f, 0.8f);
    }

    public static void open() {
        play(SoundEvents.UI_TOAST_IN, 1.35f, 0.0f, 0.5f);
    }

    public static void close() {
        play(SoundEvents.UI_TOAST_OUT, 1.35f, 0.0f, 0.45f);
    }

    private static void play(SoundEvent sound, float pitch, float jitter, float volume) {
        if (!CozyConfig.get().sounds) return;
        float p = pitch + (jitter > 0f ? (ThreadLocalRandom.current().nextFloat() * 2f - 1f) * jitter : 0f);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, p, volume));
    }
}
