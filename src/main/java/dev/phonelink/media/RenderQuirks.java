package dev.phonelink.media;

import dev.phonelink.Config;
import dev.phonelink.PhoneLink;
import dev.phonelink.ui.Notifications;
import net.fabricmc.loader.api.FabricLoader;

public final class RenderQuirks {
    private static Boolean vulkan;
    private static Boolean ownChunkRenderer;
    public static boolean debugForceScreenLeak;
    private static boolean screenBroken;
    private static int screenRenders;
    private static int screenFails;
    private static long screenLastProbe;

    private RenderQuirks() {
    }

    public static boolean vulkanMod() {
        if (vulkan == null) {
            boolean v;
            try {
                v = FabricLoader.getInstance().isModLoaded("vulkanmod");
            } catch (Throwable t) {
                v = false;
            }

            vulkan = v;
        }

        return vulkan;
    }

    public static boolean ownChunkRenderer() {
        if (ownChunkRenderer == null) {
            boolean v;
            try {
                FabricLoader fl = FabricLoader.getInstance();
                v = fl.isModLoaded("sodium") || fl.isModLoaded("embeddium") || fl.isModLoaded("rubidium");
            } catch (Throwable t) {
                v = false;
            }

            ownChunkRenderer = v;
        }

        return ownChunkRenderer;
    }

    public static boolean bottomRowFirst() {
        return switch (Config.screenFlip) {
            case 1 -> false;
            case 2 -> true;
            default -> !vulkanMod();
        };
    }

    public static boolean phoneScreenBroken() {
        return screenBroken;
    }

    public static void phoneScreenRecreated() {
        screenRenders = 0;
        screenFails = 0;
    }

    public static void resetPhoneScreenCheck() {
        screenBroken = false;
        screenRenders = 0;
        screenFails = 0;
        screenLastProbe = 0L;
    }

    public static boolean phoneScreenCheckDue() {
        if (screenBroken) {
            return false;
        }

        screenRenders++;
        if (screenRenders <= 2) {
            return false;
        }

        long now = System.nanoTime();
        if (screenRenders > 14 && now - screenLastProbe < 3000000000L) {
            return false;
        }

        screenLastProbe = now;
        return true;
    }

    public static void phoneScreenProbed(boolean clear) {
        if (!screenBroken) {
            if (!clear) {
                screenFails = 0;
            } else if (++screenFails >= 5) {
                screenBroken = true;
                PhoneLink.LOG
                    .warn(
                        "The Phone Mod: the phone screen in your hand stayed blank for {} checks in a row, so the phone is shown flat instead. Another mod is drawing the phone's offscreen screen pass to the main window (likely VulkanMod, ImmediatelyFast HUD batching, or a mod that replaces GUI rendering){}",
                        screenFails,
                        vulkanMod() ? "; VulkanMod is installed" : ""
                    );

                try {
                    PhoneLink.ui().toast("Your graphics mods block the phone in your hand, so it's shown flat instead");
                    PhoneLink.ui()
                        .notifications
                        .post(Notifications.Kind.SYSTEM, "Phone shown flat", "Graphics mods block the phone in your hand", "phone-screen-broken");
                } catch (RuntimeException ignored) {
                }
            }
        }
    }
}
