package dev.thephonemod.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;

final class Game {
    private Game() {
    }

    static RenderTarget mainTarget() {
        return Minecraft.getInstance().getMainRenderTarget();
    }

    static Screen screen() {
        return Minecraft.getInstance().screen;
    }

    static void setScreen(Screen s) {
        Minecraft.getInstance().setScreen(s);
    }

    static boolean hudHidden() {
        return Minecraft.getInstance().options.hideGui;
    }

    static long clock(ClientLevel lvl) {
        return lvl.getDayTime();
    }

    static String mobPicture(String pth) {
        return switch (pth) {
            case "pig/pig_temperate" -> "pig/pig";
            case "cow/cow_temperate" -> "cow/cow";
            case "chicken/chicken_temperate" -> "chicken";
            case "blaze/blaze" -> "blaze";
            default -> pth;
        };
    }
}
