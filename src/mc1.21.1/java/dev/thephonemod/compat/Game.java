package dev.thephonemod.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;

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

    static long clock(ClientLevel level) {
        return level.getDayTime();
    }

    static LevelSettings testLevel(String name) {
        return new LevelSettings(
            name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT
        );
    }

    // Case codes store the newest version's names
    static String mobPicture(String path) {
        return switch (path) {
            case "pig/pig_temperate" -> "pig/pig";
            case "cow/cow_temperate" -> "cow/cow";
            case "chicken/chicken_temperate" -> "chicken";
            case "blaze/blaze" -> "blaze";
            default -> path;
        };
    }
}
