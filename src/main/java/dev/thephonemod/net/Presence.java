package dev.thephonemod.net;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.proto.Proto;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

public final class Presence {
    public static final long IDLE_AFTER_MS = 300000L;
    private static long lastActive = System.currentTimeMillis();
    private static double lastX;
    private static double lastY;
    private static double lastZ;
    private static double lastMouseX;
    private static double lastMouseY;
    private static float lastYaw;
    private static float lastPitch;
    private static int sent = -1;
    public static long debugAwayMs;

    private Presence() {
    }

    public static String label(int presence) {
        return switch (presence) {
            case 1 -> "Idle";
            case 2 -> "Do not disturb";
            case 3 -> "Offline";
            default -> "Online";
        };
    }

    public static int color(int presence) {
        return switch (presence) {
            case 1 -> 0xFFFFC300;
            case 2 -> 0xFFFF453A;
            case 3 -> 0xFF8E8E93;
            default -> 0xFF34C759;
        };
    }

    public static int next(int presence) {
        return switch (presence) {
            case 0 -> 2;
            case 1 -> 3;
            case 2 -> 1;
            default -> 0;
        };
    }

    public static boolean away() {
        return System.currentTimeMillis() - lastActive + debugAwayMs >= 300000L;
    }

    public static int current() {
        int chosen = Config.presence;
        return chosen == 0 && away() ? 1 : chosen;
    }

    public static boolean dnd() {
        return Config.presence == 2;
    }

    public static void active() {
        lastActive = System.currentTimeMillis();
        debugAwayMs = 0L;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p != null && (p.getX() != lastX || p.getY() != lastY || p.getZ() != lastZ || p.getYRot() != lastYaw || p.getXRot() != lastPitch)) {
            if (lastX != 0.0 || lastZ != 0.0) {
                active();
            }

            lastX = p.getX();
            lastY = p.getY();
            lastZ = p.getZ();
            lastYaw = p.getYRot();
            lastPitch = p.getXRot();
        }

        double mx = mc.mouseHandler.xpos();
        double my = mc.mouseHandler.ypos();
        if (mx != lastMouseX || my != lastMouseY) {
            lastMouseX = mx;
            lastMouseY = my;
            active();
        }

        if (!ThePhoneMod.relay.online()) {
            sent = -1;
        } else {
            int now = current();
            if (sent == -1) {
                sent = now;
            }

            if (now != sent) {
                sent = now;
                ThePhoneMod.relay.send((byte)44, Proto.w().i(now).done());
            }
        }
    }
}
