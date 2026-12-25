package dev.thephonemod.compat;

import dev.thephonemod.ui.Gfx;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

final class Hooks {
    static RegisterKeyMappingsEvent keys;

    private Hooks() {
    }

    static void registerKey(KeyMapping key) {
        keys.register(key);
    }

    static void addToHud(Consumer<Gfx> draw) {
        NeoForge.EVENT_BUS.addListener(RenderGuiEvent.Post.class, e -> {
            if (!Game.hudHidden()) {
                GfxImpl.onTop(e.getGuiGraphics(), draw);
            }
        });
    }

    static void addToMenus(Predicate<Screen> where, String label, Runnable open, KeyMapping key, Consumer<Gfx> draw) {
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Init.Post.class, e -> {
            if (where.test(e.getScreen())) {
                e.addListener(Button.builder(Component.literal(label), b -> open.run()).bounds(4, 4, 50, 20).build());
            }
        });
        NeoForge.EVENT_BUS.addListener(ScreenEvent.KeyPressed.Post.class, e -> {
            if (where.test(e.getScreen()) && key.matches(e.getKeyCode(), e.getScanCode())) {
                open.run();
            }
        });
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Render.Post.class, e -> {
            if (where.test(e.getScreen())) {
                GfxImpl.onTop(e.getGuiGraphics(), draw);
            }
        });
    }
}
