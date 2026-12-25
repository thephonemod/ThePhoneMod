package dev.thephonemod.compat;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Type;
import dev.thephonemod.ThePhoneMod;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDLKeyboard;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.sdl.SDL_DialogFileFilter.Buffer;
import org.lwjgl.system.MemoryUtil;

final class Input {
    static final int LEFT_BUTTON = 1;

    private Input() {
    }

    static KeyMapping mapping(String name, int key, Category category) {
        return new KeyMapping(name, key, category);
    }

    static int key(KeyEvent e) {
        return e.key();
    }

    static int code(KeyEvent e) {
        return e.keycode();
    }

    static int mods(KeyEvent e) {
        return e.modifiers();
    }

    static KeyEvent event(int key, int code) {
        return new KeyEvent(key, code, 0);
    }

    static int button(int button) {
        return switch (button) {
            case 1 -> 0;
            case 2 -> 2;
            case 3 -> 1;
            default -> button - 1;
        };
    }

    static boolean down(int key) {
        return key > 0 && InputConstants.isKeyDown(key);
    }

    static String name(int key) {
        return Type.KEYBOARD.getOrCreate(key).getDisplayName().getString();
    }

    static InputConstants.Key pressed(int key) {
        return Type.KEYBOARD.getOrCreate(key);
    }

    static String typing() {
        return "sdl=" + SDLKeyboard.SDL_TextInputActive(Minecraft.getInstance().getWindow().handle());
    }

    static void openUrl(String url) {
        Blaze3D.openUri(URI.create(url));
    }

    // Hands over the file's path, null when nothing was picked, or "" when there is no dialog. Not on the game's thread
    static void openFile(String title, String kind, String endings, Consumer<String> then) {
        try {
            Buffer filters = SDL_DialogFileFilter.calloc(1);
            ByteBuffer name = MemoryUtil.memUTF8(kind);
            ByteBuffer pattern = MemoryUtil.memUTF8(endings);
            ((SDL_DialogFileFilter)filters.get(0)).name(name).pattern(pattern);
            SDL_DialogFileCallback[] cb = new SDL_DialogFileCallback[1];
            cb[0] = SDL_DialogFileCallback.create((user, list, filter) -> {
                String path;
                if (list == 0L) {
                    path = "";
                } else {
                    long first = MemoryUtil.memGetAddress(list);
                    path = first == 0L ? null : MemoryUtil.memUTF8(first);
                }

                filters.free();
                MemoryUtil.memFree(name);
                MemoryUtil.memFree(pattern);
                cb[0].free();
                Thread t = new Thread(() -> then.accept(path), "The Phone Mod file picker");
                t.setDaemon(true);
                t.start();
            });
            SDLDialog.SDL_ShowOpenFileDialog(cb[0], 0L, Minecraft.getInstance().getWindow().handle(), filters, (CharSequence)null, false);
        } catch (Throwable e) {
            ThePhoneMod.LOG.warn("No file dialog: {}", e.toString());
            then.accept("");
        }
    }
}
