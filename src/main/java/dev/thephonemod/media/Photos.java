package dev.thephonemod.media;

import dev.thephonemod.ThePhoneMod;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;

public final class Photos {
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss.SSS");
    private static final ExecutorService loader = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod photos");
        t.setDaemon(true);
        return t;
    });
    private static volatile List<String> roll = List.of();
    private static volatile List<String> videos = List.of();
    private static final Map<String, Images.LiveTexture> thumbs = new LinkedHashMap<>(32, 0.75F, true);
    private static final Map<String, Boolean> loading = new HashMap<>();
    private static final java.util.Set<String> broken = new java.util.HashSet<>();
    private static int texCounter;
    private static final String SHOT = "shot:";

    private Photos() {
    }

    public static Path screenshotsDir() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
    }

    public static Path dir() {
        return screenshotsDir().resolve("phone");
    }

    public static Path resolve(String rel) {
        Path base = rel.startsWith("shot:") ? screenshotsDir() : dir();
        Path p = base.resolve(rel.startsWith("shot:") ? rel.substring("shot:".length()) : rel).normalize();
        if (!p.startsWith(base.normalize())) {
            throw new IllegalArgumentException("photo path outside the photos folder: " + rel);
        } else {
            return p;
        }
    }

    public static boolean isScreenshot(String rel) {
        return rel.startsWith("shot:");
    }

    public static List<String> roll() {
        return roll;
    }

    public static List<String> roll(Filter filter) {
        if (filter == Filter.ALL) {
            return roll;
        }

        if (filter == Filter.VIDEOS) {
            return videos;
        }

        List<String> out = new ArrayList<>();

        for (String rel : roll) {
            if (isScreenshot(rel) == (filter == Filter.SCREENSHOTS)) {
                out.add(rel);
            }
        }

        return out;
    }

    public static List<String> videos() {
        return videos;
    }

    private static void refreshVideos() {
        Path d = dir().resolve("videos");
        if (Files.isDirectory(d)) {
            try (Stream<Path> s = Files.list(d)) {
                videos = s.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp4"))
                    .map(p -> Map.entry("videos/" + p.getFileName(), p.toFile().lastModified()))
                    .sorted(Entry.<String, Long>comparingByValue().reversed())
                    .map(Entry::getKey)
                    .toList();
            } catch (IOException e) {
                ThePhoneMod.LOG.warn("Could not list videos in {}", d, e);
            }
        } else {
            videos = List.of();
        }
    }

    public static void refresh() {
        loader.execute(() -> {
            List<Entry<String, Long>> found = new ArrayList<>();
            list(dir(), "", found);
            list(screenshotsDir(), "shot:", found);
            found.sort(Entry.<String, Long>comparingByValue().reversed());
            roll = found.stream().map(Entry::getKey).toList();
            refreshVideos();
        });
    }

    private static void list(Path d, String prefix, List<Entry<String, Long>> into) {
        if (Files.isDirectory(d)) {
            try (Stream<Path> s = Files.list(d)) {
                s.filter(p -> {
                    String n = p.getFileName().toString().toLowerCase();
                    return Files.isRegularFile(p) && (n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png"));
                }).forEach(p -> into.add(Map.entry(prefix + p.getFileName(), p.toFile().lastModified())));
            } catch (IOException e) {
                ThePhoneMod.LOG.warn("Could not list photos in {}", d, e);
            }
        }
    }

    static void savePhoto(BufferedImage img) {
        try {
            Files.createDirectories(dir());
            String name = "PL_" + LocalDateTime.now().format(NAME) + ".jpg";
            Files.write(dir().resolve(name), Images.jpeg(img, 0.92F));
            List<String> next = new ArrayList<>(roll);
            next.add(0, name);
            roll = next;
            Minecraft.getInstance().execute(() -> ThePhoneMod.ui().toast("Photo saved"));
        } catch (Exception e) {
            ThePhoneMod.LOG.warn("Could not save photo", e);
            Minecraft.getInstance().execute(() -> ThePhoneMod.ui().toast("Couldn't save photo"));
        }
    }

    public static String saveImported(BufferedImage img, boolean png) throws IOException {
        Files.createDirectories(dir());
        boolean keepPng = png && img.getWidth() <= 1024 && img.getHeight() <= 1024;
        BufferedImage fitted = keepPng ? img : Images.scaleToFit(img, 2048, 2048);
        String name = "PL_" + LocalDateTime.now().format(NAME) + "_drop" + (keepPng ? ".png" : ".jpg");
        if (keepPng) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            ImageIO.write(fitted, "png", b);
            Files.write(dir().resolve(name), b.toByteArray(), StandardOpenOption.CREATE_NEW);
        } else {
            BufferedImage rgb = new BufferedImage(fitted.getWidth(), fitted.getHeight(), 1);
            Graphics2D g = rgb.createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
            g.drawImage(fitted, 0, 0, null);
            g.dispose();
            Files.write(dir().resolve(name), Images.jpeg(rgb, 0.92F), StandardOpenOption.CREATE_NEW);
        }

        List<String> next = new ArrayList<>(roll);
        next.add(0, name);
        roll = next;
        return name;
    }

    public static String saveReceived(long msgId, byte[] image) throws IOException {
        Images.check(image);
        Path d = dir().resolve("received");
        Files.createDirectories(d);
        boolean png = image.length > 4 && (image[0] & 255) == 137 && image[1] == 80 && image[2] == 78 && image[3] == 71;
        String name = "received/" + UUID.randomUUID().toString().replace("-", "") + (png ? ".png" : ".jpg");
        Files.write(dir().resolve(name), image, StandardOpenOption.CREATE_NEW);
        return name;
    }

    public static byte[] forSending(String rel) throws IOException {
        BufferedImage img = Images.read(resolve(rel));
        if (rel.toLowerCase(Locale.ROOT).endsWith(".png") && img.getWidth() <= 720 && img.getHeight() <= 720) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            ImageIO.write(img, "png", b);
            if (b.size() <= 524288) {
                return b.toByteArray();
            }
        }

        return Images.jpeg(Images.scaleToFit(img, 720, 720), 0.8F);
    }

    public static void delete(String rel) {
        if (!isScreenshot(rel)) {
            try {
                Files.deleteIfExists(resolve(rel));
            } catch (IOException e) {
                ThePhoneMod.LOG.warn("Could not delete {}", rel, e);
            }

            List<String> next = new ArrayList<>(roll);
            next.remove(rel);
            roll = next;
            videos = videos.stream().filter(v -> !v.equals(rel)).toList();
            thumbs.entrySet().removeIf(e -> {
                if (!e.getKey().startsWith(rel + "@")) {
                    return false;
                }

                e.getValue().clear();
                return true;
            });
        }
    }

    public static Images.LiveTexture texture(String rel, int maxSize) {
        String key = rel + "@" + maxSize;
        Images.LiveTexture t = thumbs.get(key);
        if (t != null) {
            return t.prepare() ? t : null;
        }

        if (loading.containsKey(key)) {
            return null;
        }

        loading.put(key, true);
        Images.LiveTexture tex = new Images.LiveTexture("photo/" + texCounter++);
        loader.execute(() -> {
            boolean read = false;
            try {
                tex.set(Images.scaleToFit(Images.read(resolve(rel)), maxSize, maxSize));
                read = true;
            } catch (Exception e) {
                ThePhoneMod.LOG.debug("Could not load {}", rel, e);
            }

            boolean fine = read;
            Minecraft.getInstance().execute(() -> {
                loading.remove(key);
                if (fine) {
                    broken.remove(rel);
                } else {
                    broken.add(rel);
                }

                thumbs.put(key, tex);

                while (thumbs.size() > 40) {
                    Iterator<Entry<String, Images.LiveTexture>> it = thumbs.entrySet().iterator();
                    it.next().getValue().clear();
                    it.remove();
                }
            });
        });
        return null;
    }

    public static String waiting(String rel) {
        return broken.contains(rel) ? "Photo deleted" : "Loading...";
    }

    public static void async(Runnable r) {
        loader.execute(r);
    }

    public enum Filter {
        ALL,
        CAMERA,
        VIDEOS,
        SCREENSHOTS;
    }
}
