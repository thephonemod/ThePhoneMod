package dev.thephonemod.chat;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.Photos;
import dev.thephonemod.proto.Proto;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;

public final class CustomEmoji {
    public static final int SIZE = 32;
    private static final Map<String, Images.LiveTexture> textures = new ConcurrentHashMap<>();
    private static final Set<String> asked = ConcurrentHashMap.newKeySet();
    public static volatile String lastAdded;

    private CustomEmoji() {
    }

    private static Path dir() {
        return Config.dataDir().resolve("emoji");
    }

    public static Images.LiveTexture texture(String id) {
        Images.LiveTexture t = textures.get(id);
        if (t != null) {
            return t;
        }

        Path f = dir().resolve(id + ".png");
        if (Files.exists(f)) {
            Images.LiveTexture nt = new Images.LiveTexture("emoji/" + id, false, true);
            textures.put(id, nt);
            Photos.async(() -> {
                try {
                    nt.set(Images.read(f, 128, 128));
                } catch (Exception ignored) {
                }
            });
            return nt;
        }

        if (asked.add(id) && ThePhoneMod.relay.online()) {
            ThePhoneMod.relay.send((byte)57, Proto.w().s(id).done());
        }

        return null;
    }

    public static String upload(String name, BufferedImage img) {
        if (!ThePhoneMod.relay.online()) {
            return ThePhoneMod.noService();
        }

        try {
            int s = Math.min(img.getWidth(), img.getHeight());
            BufferedImage out = new BufferedImage(32, 32, 2);
            Graphics2D g = out.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(img, 0, 0, 32, 32, (img.getWidth() - s) / 2, (img.getHeight() - s) / 2, (img.getWidth() + s) / 2, (img.getHeight() + s) / 2, null);
            g.dispose();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            ImageIO.write(out, "png", b);
            if (b.size() > 12000) {
                return "That picture is too detailed for an emoji";
            }

            ThePhoneMod.relay.send((byte)56, Proto.w().s(name).b(b.toByteArray()).done());
            return null;
        } catch (Exception e) {
            return "Couldn't make an emoji from that picture";
        }
    }

    public static void onAdded(String id, String name) {
        if (!Config.myEmoji.contains(id)) {
            Config.myEmoji.add(0, id);
        }

        Config.emojiNames.put(id, name);
        Config.save();
        lastAdded = id;
        asked.remove(id);
        textures.remove(id);
        texture(id);
        ThePhoneMod.ui().toast("Added :" + name + ":");
    }

    public static void onEmoji(String id, String name, byte[] png) {
        if (png.length != 0 && id.matches("[0-9a-f]{12}")) {
            try {
                BufferedImage img = Images.decode(png, 128, 128);
                Files.createDirectories(dir());
                Files.write(dir().resolve(id + ".png"), png);
                if (!name.isEmpty()) {
                    Config.emojiNames.putIfAbsent(id, name);
                }

                Images.LiveTexture t = textures.computeIfAbsent(id, k -> new Images.LiveTexture("emoji/" + id, false, true));
                t.set(img);
            } catch (Exception ignored) {
            }
        }
    }
}
