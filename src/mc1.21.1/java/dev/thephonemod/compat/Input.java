package dev.thephonemod.compat;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;

final class Input {
    private Input() {
    }

    static boolean down(int key) {
        int k = Glfw.key(key);
        return k > 0 && InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), k);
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
        Util.getPlatform().openUri(url);
    }

    static void openFile(String heading, String kind, String endings, Consumer<String> then) {
        Glfw.openFile(heading, kind, endings, then);
    }
}
