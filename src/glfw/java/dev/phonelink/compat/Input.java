package dev.phonelink.compat;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Type;
import dev.phonelink.PhoneLink;
import java.net.URI;
import java.util.Arrays;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

// The UI and saved settings use SDL scancodes, GLFW versions translate here
final class Input {
    static final int LEFT_BUTTON = 0;
    private static final int[] KEYS = new int[]{
        39, 48, 30, 49, 31, 50, 32, 51, 33, 52, 34, 53, 35, 54, 36, 55, 37, 56, 38, 57, 4, 65, 5, 66,
        6, 67, 7, 68, 8, 69, 9, 70, 10, 71, 11, 72, 12, 73, 13, 74, 14, 75, 15, 76, 16, 77, 17, 78, 18, 79,
        19, 80, 20, 81, 21, 82, 22, 83, 23, 84, 24, 85, 25, 86, 26, 87, 27, 88, 28, 89, 29, 90, 58, 290,
        59, 291, 60, 292, 61, 293, 62, 294, 63, 295, 64, 296, 65, 297, 66, 298, 67, 299, 68, 300, 69, 301,
        104, 302, 105, 303, 106, 304, 107, 305, 108, 306, 109, 307, 110, 308, 111, 309, 112, 310, 113, 311,
        114, 312, 115, 313, 83, 282, 98, 320, 89, 321, 90, 322, 91, 323, 92, 324, 93, 325, 94, 326,
        95, 327, 96, 328, 97, 329, 99, 330, 86, 333, 84, 331, 101, 348, 88, 335, 103, 336, 81, 264, 80, 263, 79, 262, 82, 265,
        87, 334, 52, 39, 49, 92, 54, 44, 46, 61, 53, 96, 47, 91, 45, 45, 85, 332, 55, 46, 48, 93, 51, 59,
        56, 47, 44, 32, 43, 258, 226, 342, 224, 341, 225, 340, 227, 343, 230, 346, 228, 345, 229, 344,
        231, 347, 40, 257, 41, 256, 42, 259, 76, 261, 77, 269, 74, 268, 73, 260, 78, 267, 75, 266, 57, 280,
        72, 284, 71, 281, 70, 283, 100, 161
    };
    private static final int[] TO_GLFW = new int[512];
    private static final int[] TO_SDL = new int[512];

    static {
        Arrays.fill(TO_GLFW, InputConstants.UNKNOWN.getValue());

        for (int i = 0; i < KEYS.length; i += 2) {
            TO_GLFW[KEYS[i]] = KEYS[i + 1];
            TO_SDL[KEYS[i + 1]] = KEYS[i];
        }
    }

    private Input() {
    }

    private static int glfw(int key) {
        return key > 0 && key < TO_GLFW.length ? TO_GLFW[key] : InputConstants.UNKNOWN.getValue();
    }

    static KeyMapping mapping(String name, int key, Category category) {
        return new KeyMapping(name, glfw(key), category);
    }

    static int key(KeyEvent e) {
        int k = e.key();
        return k > 0 && k < TO_SDL.length ? TO_SDL[k] : 0;
    }

    static int code(KeyEvent e) {
        return e.scancode();
    }

    static int mods(KeyEvent e) {
        int m = e.modifiers();
        return ((m & 1) != 0 ? 1 : 0) | ((m & 2) != 0 ? 64 : 0) | ((m & 4) != 0 ? 256 : 0) | ((m & 8) != 0 ? 1024 : 0);
    }

    static KeyEvent event(int key, int code) {
        return new KeyEvent(glfw(key), code, 0);
    }

    static int button(int button) {
        return button;
    }

    static boolean down(int key) {
        int k = glfw(key);
        return k > 0 && InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), k);
    }

    static String name(int key) {
        return Type.KEYSYM.getOrCreate(glfw(key)).getDisplayName().getString();
    }

    static InputConstants.Key pressed(int key) {
        return Type.KEYSYM.getOrCreate(glfw(key));
    }

    static String typing() {
        return "always";
    }

    static void openUrl(String url) {
        Util.getPlatform().openUri(URI.create(url));
    }

    // Hands over the file's path, null when nothing was picked, or "" when there is no dialog. Not on the game's thread
    static void openFile(String title, String kind, String endings, Consumer<String> then) {
        Thread t = new Thread(() -> {
            String path;

            try (MemoryStack stack = MemoryStack.stackPush()) {
                String[] all = endings.split(";");
                PointerBuffer filters = stack.mallocPointer(all.length);

                for (String s : all) {
                    filters.put(stack.UTF8("*." + s));
                }

                filters.flip();
                path = TinyFileDialogs.tinyfd_openFileDialog(title, null, filters, kind, false);
            } catch (Throwable e) {
                PhoneLink.LOG.warn("No file dialog: {}", e.toString());
                path = "";
            }

            then.accept(path);
        }, "The Phone Mod file picker");
        t.setDaemon(true);
        t.start();
    }
}
