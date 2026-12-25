package dev.thephonemod.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.thephonemod.ui.Gfx;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterRender;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.AfterKeyPress;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;

final class Game {
    private Game() {
    }

    static void registerKey(KeyMapping key) {
        KeyBindingHelper.registerKeyBinding(key);
    }

    static void addToHud(Identifier id, Consumer<Gfx> draw) {
        HudElementRegistry.addLast(id, (g, ticks) -> draw.accept(new GfxImpl(g)));
    }

    static void addToMenus(Predicate<Screen> where, String label, Runnable open, KeyMapping key, Consumer<Gfx> draw) {
        ScreenEvents.AFTER_INIT.register((AfterInit)(mc, screen, w, h) -> {
            if (where.test(screen)) {
                Screens.getButtons(screen).add(Button.builder(Component.literal(label), b -> open.run()).bounds(4, 4, 50, 20).build());
                ScreenKeyboardEvents.afterKeyPress(screen).register((AfterKeyPress)(s, event) -> {
                    if (key.matches(event)) {
                        open.run();
                    }
                });
                ScreenEvents.afterRender(screen).register((AfterRender)(s, g, mx, my, delta) -> draw.accept(new GfxImpl(g)));
            }
        });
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
            name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT
        );
    }

    // Case codes store the newest version's names
    static String mobPicture(String path) {
        return switch (path) {
            case "pig/pig_temperate" -> "pig/temperate_pig";
            case "cow/cow_temperate" -> "cow/temperate_cow";
            case "chicken/chicken_temperate" -> "chicken/temperate_chicken";
            case "blaze/blaze" -> "blaze";
            default -> path;
        };
    }
}
