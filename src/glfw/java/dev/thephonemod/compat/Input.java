package dev.thephonemod.compat;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.net.URI;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.util.Util;

final class Input {
    static final int LEFT_BUTTON = 0;

    private Input() {
    }

    static KeyMapping mapping(String name, int key, Category category) {
        return new KeyMapping(name, Glfw.key(key), category);
    }

    static int key(KeyEvent e) {
        return Glfw.scancode(e.key());
    }

    static int code(KeyEvent e) {
        return e.scancode();
    }

    static int mods(KeyEvent e) {
        return Glfw.mods(e.modifiers());
    }

    static KeyEvent event(int key, int code) {
        return new KeyEvent(Glfw.key(key), code, 0);
    }

    static int button(int button) {
        return button;
    }

    static boolean down(int key) {
        int k = Glfw.key(key);
        return k > 0 && InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), k);
    }

    static String name(int key) {
        return Type.KEYSYM.getOrCreate(Glfw.key(key)).getDisplayName().getString();
    }

    static InputConstants.Key pressed(int key) {
        return Type.KEYSYM.getOrCreate(Glfw.key(key));
    }

    static String typing() {
        return "always";
    }

    static void openUrl(String url) {
        Util.getPlatform().openUri(URI.create(url));
    }

    static void openFile(String title, String kind, String endings, Consumer<String> then) {
        Glfw.openFile(title, kind, endings, then);
    }
}
