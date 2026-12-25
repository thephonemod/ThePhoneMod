package dev.thephonemod.compat;

import dev.thephonemod.ui.Gfx;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterRender;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.AfterKeyPress;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class Hooks {
    private Hooks() {
    }

    static void registerKey(KeyMapping key) {
        KeyBindingHelper.registerKeyBinding(key);
    }

    static void addToHud(Consumer<Gfx> draw) {
        HudRenderCallback.EVENT.register((g, ticks) -> {
            if (!Game.hudHidden()) {
                GfxImpl.onTop(g, draw);
            }
        });
    }

    static void addToMenus(Predicate<Screen> where, String label, Runnable open, KeyMapping key, Consumer<Gfx> draw) {
        ScreenEvents.AFTER_INIT.register((AfterInit)(mc, screen, w, h) -> {
            if (where.test(screen)) {
                Screens.getButtons(screen).add(Button.builder(Component.literal(label), b -> open.run()).bounds(4, 4, 50, 20).build());
                ScreenKeyboardEvents.afterKeyPress(screen).register((AfterKeyPress)(s, k, scancode, mods) -> {
                    if (key.matches(k, scancode)) {
                        open.run();
                    }
                });
                ScreenEvents.afterRender(screen).register((AfterRender)(s, g, mx, my, delta) -> GfxImpl.onTop(g, draw));
            }
        });
    }
}
