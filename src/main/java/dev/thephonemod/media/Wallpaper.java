package dev.thephonemod.media;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;

public final class Wallpaper {
    private static final int MAX_W = 720;
    private static final int MAX_H = 1440;
    private static Images.LiveTexture texture;
    private static boolean loading;
    private static boolean loaded;

    private Wallpaper() {
    }

    private static Path file() {
        return Config.dataDir().resolve("wallpaper.png");
    }

    public static boolean custom() {
        return Files.exists(file());
    }

    public static Images.LiveTexture texture() {
        if (texture != null && texture.prepare()) {
            return texture;
        } else if (!loaded && !loading && custom()) {
            loading = true;
            Photos.async(() -> {
                Images.LiveTexture t = null;

                try {
                    t = new Images.LiveTexture("wallpaper", true);
                    t.set(Images.read(file()));
                } catch (Exception e) {
                    ThePhoneMod.LOG.warn("Could not load the wallpaper: {}", e.toString());
                    t = null;
                }

                Images.LiveTexture done = t;
                Minecraft.getInstance().execute(() -> {
                    loading = false;
                    loaded = true;
                    texture = done;
                });
            });
            return null;
        } else {
            return null;
        }
    }

    public static void set(BufferedImage img) throws Exception {
        BufferedImage scaled = Images.scaleToFit(img, 720, 1440);
        Files.createDirectories(file().getParent());
        Path tmp = file().resolveSibling("wallpaper.tmp");
        ImageIO.write(scaled, "png", tmp.toFile());
        Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
        Minecraft.getInstance().execute(Wallpaper::reload);
    }

    public static void reset() {
        try {
            Files.deleteIfExists(file());
        } catch (Exception ignored) {
        }

        reload();
    }

    public static void reload() {
        if (texture != null) {
            texture.clear();
        }

        texture = null;
        loaded = false;
    }

    public static void pickFile(String title, Consumer<BufferedImage> then) {
        Compat.openPictureDialog(title, path -> {
            if (path != null) {
                if (path.isEmpty()) {
                    toast("Couldn't open a file picker here");
                } else {
                    try {
                        Path p = Path.of(path);
                        if (Files.size(p) > 33554432L) {
                            toast("That picture is too big");
                            return;
                        }

                        then.accept(Images.read(p));
                    } catch (Exception e) {
                        toast("Couldn't read that picture");
                    }
                }
            }
        });
    }

    public static void toastLater(String s) {
        toast(s);
    }

    static void toast(String s) {
        Minecraft.getInstance().execute(() -> ThePhoneMod.ui().toast(s));
    }
}
