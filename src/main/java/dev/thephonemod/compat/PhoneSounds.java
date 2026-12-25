package dev.thephonemod.compat;

import dev.thephonemod.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public final class PhoneSounds {
    public static final int DEFAULT_VOLUME = 45;
    private static long played;

    private PhoneSounds() {
    }

    public enum Kind { TAP, OPEN, CLOSE, UNLOCK, LOCK, ON, OFF, TICK, GRAB, DROP, RINGBACK, CONNECTED, ENDED, NOTIFY }

    public static float volume() {
        return Config.num("sound.volume", DEFAULT_VOLUME) / 100.0F;
    }

    public static void play(Kind k) {
        played = System.nanoTime();
        switch (k) {
            case TAP -> ui(SoundEvents.UI_BUTTON_CLICK.value(), 1.7F, 0.18F, 0);
            case OPEN -> ui(SoundEvents.NOTE_BLOCK_BIT.value(), 1.5F, 0.25F, 0);
            case CLOSE -> ui(SoundEvents.NOTE_BLOCK_BIT.value(), 1.05F, 0.22F, 0);
            case UNLOCK -> ui(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.6F, 0.3F, 0);
            case LOCK -> ui(SoundEvents.NOTE_BLOCK_HAT.value(), 0.8F, 0.25F, 0);
            case ON -> ui(SoundEvents.NOTE_BLOCK_HAT.value(), 1.7F, 0.3F, 0);
            case OFF -> ui(SoundEvents.NOTE_BLOCK_HAT.value(), 1.2F, 0.3F, 0);
            case TICK -> ui(SoundEvents.UI_BUTTON_CLICK.value(), 2.0F, 0.07F, 0);
            case GRAB -> ui(SoundEvents.NOTE_BLOCK_HAT.value(), 1.0F, 0.3F, 0);
            case DROP -> ui(SoundEvents.NOTE_BLOCK_HAT.value(), 1.4F, 0.3F, 0);
            case NOTIFY -> ui(SoundEvents.NOTE_BLOCK_BELL.value(), 1.25F, 0.45F, 0);
            case RINGBACK -> {
                ui(SoundEvents.NOTE_BLOCK_FLUTE.value(), 0.84F, 0.3F, 0);
                ui(SoundEvents.NOTE_BLOCK_FLUTE.value(), 0.84F, 0.3F, 8);
            }
            case CONNECTED -> {
                ui(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.33F, 0.4F, 0);
                ui(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.78F, 0.4F, 3);
            }
            case ENDED -> {
                ui(SoundEvents.NOTE_BLOCK_BIT.value(), 1.0F, 0.35F, 0);
                ui(SoundEvents.NOTE_BLOCK_BIT.value(), 0.75F, 0.35F, 4);
            }
        }
    }

    public static void click(float pitch) {
        played = System.nanoTime();
        ui(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.35F, 0);
    }

    public static boolean since(long nanos) {
        return played >= nanos;
    }

    private static void ui(SoundEvent e, float pitch, float vol, int delay) {
        float v = vol * volume();
        if (v > 0.002F) {
            SimpleSoundInstance s = SimpleSoundInstance.forUI(e, pitch, v);
            if (delay > 0) {
                Minecraft.getInstance().getSoundManager().playDelayed(s, delay);
            } else {
                Minecraft.getInstance().getSoundManager().play(s);
            }
        }
    }
}
