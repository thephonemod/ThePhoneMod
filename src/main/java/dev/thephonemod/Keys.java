package dev.thephonemod;

import com.mojang.blaze3d.platform.InputConstants;
import dev.thephonemod.call.AudioIO;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.media.Capture;
import dev.thephonemod.media.WebView;
import dev.thephonemod.music.Music;
import dev.thephonemod.music.Spotify;
import dev.thephonemod.net.Presence;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class Keys {
    private static final List<Bind> BINDS = new ArrayList<>();
    public static KeyMapping photo;

    private Keys() {
    }

    private static KeyMapping add(String name, int key, Runnable action) {
        KeyMapping k = Compat.createKey("key.thephonemod." + name, key);
        Compat.registerKey(k);
        BINDS.add(new Bind(k, action));
        return k;
    }

    static void register() {
        int none = 0;
        photo = add("photo", 13, Keys::photo);
        add("mute", none, Keys::mute);
        add("deafen", none, Keys::deafen);
        add("answer", none, Keys::answer);
        add("status", none, Keys::status);
        add("media_pause", none, () -> media(Music.togglePause() ? "Paused" : "Playing"));
        add("volume_up", none, () -> media("Volume " + Math.round(Music.changeVolume(0.1F) * 100.0F) + "%"));
        add("volume_down", none, () -> media("Volume " + Math.round(Music.changeVolume(-0.1F) * 100.0F) + "%"));
        add("open_settings", none, () -> open("SETTINGS"));
        add("open_messages", none, () -> open("MESSAGES"));
        add("open_camera", none, () -> open("CAMERA"));
        add("open_mitch", none, () -> open("MITCH"));
        add("open_clock", none, () -> open("CLOCK"));
        add("inspect", 12, HandPhone::inspect);
    }

    public static void debugPress(String name) {
        for (Bind b : BINDS) {
            if (b.key().getName().equals("key.thephonemod." + name)) {
                b.action().run();
            }
        }
    }

    // Iris also uses K by default. The phone takes the press so shaders don't reload.
    public static void pressed(InputConstants.Key key) {
        Minecraft mc = Minecraft.getInstance();
        if (ThePhoneMod.openKey == null || mc == null || mc.options == null) {
            return;
        }

        KeyMapping ours = is(ThePhoneMod.openKey, key) ? ThePhoneMod.openKey : null;
        if (ours == null && HandPhone.visible()) {
            for (Bind b : BINDS) {
                if (b.key().getName().equals("key.thephonemod.inspect") && is(b.key(), key)) {
                    ours = b.key();
                }
            }
        }

        if (ours == null) {
            return;
        }

        for (KeyMapping k : mc.options.keyMappings) {
            if (k.getName().startsWith("iris.keybind.") && is(k, key)) {
                boolean had = false;
                while (k.consumeClick()) {
                    had = true;
                }

                if (had && ours == ThePhoneMod.openKey && !Config.flag("told.iris.key", false)) {
                    Config.hold("told.iris.key", true);
                    Config.save();
                    String name = k.getTranslatedKeyMessage().getString();
                    ThePhoneMod.ui().notifications.post(
                        dev.thephonemod.ui.Notifications.Kind.SYSTEM, name + " now only opens your phone", "Set a new shader key in Controls", "keys:iris"
                    );
                }
            }
        }
    }

    private static boolean is(KeyMapping k, InputConstants.Key key) {
        return !k.isUnbound() && k.saveString().equals(key.getName());
    }

    static void tick() {
        for (Bind b : BINDS) {
            while (b.key().consumeClick()) {
                b.action().run();
            }
        }
    }

    public static boolean onPhoneKey(int key, int scancode) {
        if (key <= 0) {
            return false;
        }

        for (Bind b : BINDS) {
            if (Compat.keyMatches(b.key(), key, scancode)) {
                b.action().run();
                return true;
            }
        }

        return false;
    }

    public static void hint(String s) {
        if (Compat.phoneOpen()) {
            ThePhoneMod.ui().toast(s);
        } else {
            ThePhoneMod.ui().hudHint(s);
        }
    }

    static void photo() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            if (!HandPhone.visible() && !HandPhone.holdingOut() && !Compat.phoneOpen()) {
                hint("Hold your phone out (" + ThePhoneMod.openKey.getTranslatedKeyMessage().getString() + ") to take a photo");
            } else if (Compat.phoneOpen() && !ThePhoneMod.ui().inCameraApp()) {
                ThePhoneMod.ui().openFromKey("CAMERA");
            } else {
                if (ThePhoneMod.ui().cameraVideoOn()) {
                    ThePhoneMod.ui().debugToggleRecording();
                } else {
                    Capture.takePhoto();
                }
            }
        }
    }

    static void mute() {
        if (ThePhoneMod.calls.state() == CallManager.State.NONE) {
            hint("Not in a call");
        } else {
            AudioIO.muted = !AudioIO.muted;
            hint(AudioIO.muted ? "Microphone muted" : "Microphone on");
        }
    }

    static void deafen() {
        AudioIO.setDeafened(!AudioIO.deafened);
        hint(AudioIO.deafened ? "Deafened: you hear no one, mic off" : "You can hear everyone again");
    }

    static void answer() {
        CallManager c = ThePhoneMod.calls;
        switch (c.state()) {
            case INCOMING:
                c.accept();
                break;
            case NONE:
                hint("No call to answer");
                break;
            default:
                c.hangUp();
                hint("Call ended");
        }
    }

    static void status() {
        Config.presence = Presence.next(Config.presence);
        Presence.active();
        Config.save();
        hint("Status: " + Presence.label(Config.presence));
    }

    static void media(String what) {
        hint(WebView.current() == null && !Spotify.active() ? "Nothing playing" : what);
    }

    static void open(String app) {
        if (Minecraft.getInstance().level != null || Compat.phoneOpen()) {
            if (!Compat.phoneOpen()) {
                Compat.openPhone();
            }

            ThePhoneMod.ui().openFromKey(app);
        }
    }

    private record Bind(KeyMapping key, Runnable action) {
    }
}
