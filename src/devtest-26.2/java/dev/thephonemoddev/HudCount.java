package dev.thephonemoddev;

public final class HudCount {
    public static int frames, asked, off;

    public static String take() {
        String s = frames + " frames, HUD asked " + asked + " times, switched off for " + off;
        frames = asked = off = 0;
        return s;
    }
}
