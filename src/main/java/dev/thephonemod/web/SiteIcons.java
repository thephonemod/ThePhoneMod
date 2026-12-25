package dev.thephonemod.web;

import dev.thephonemod.Folders;
import dev.thephonemod.media.Images;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

public final class SiteIcons {
    private static final int SIZE = 96;
    private static final int MAX_BYTES = 1500000;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final ExecutorService THREAD = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "The Phone Mod site icons");
        t.setDaemon(true);
        return t;
    });
    private static final Map<String, Images.LiveTexture> textures = new HashMap<>();
    private static final Map<String, Integer> sizes = new HashMap<>();
    private static final Set<String> asked = new HashSet<>();
    private static int next;

    private SiteIcons() {
    }

    private static Path dir() {
        return Folders.DATA.resolve("safari-icons");
    }

    private static String fileName(String host) {
        return host.replaceAll("[^a-z0-9.-]", "_") + ".png";
    }

    public static Images.LiveTexture of(String url) {
        String host = Address.host(url);
        if (host.isEmpty() || !Address.web(url)) {
            return null;
        }

        synchronized (textures) {
            if (asked.add(host)) {
                THREAD.execute(() -> look(host, url));
            }

            Images.LiveTexture t = textures.get(host);
            return t != null && t.prepare() ? t : null;
        }
    }

    private static void look(String host, String url) {
        try {
            Path f = dir().resolve(fileName(host));
            if (Files.isRegularFile(f)) {
                BufferedImage img = ImageIO.read(f.toFile());
                if (img != null) {
                    show(host, img, SIZE);
                    return;
                }
            }

            HttpResponse<InputStream> r = get(url);
            String base = r.uri().toString();
            String html;
            try (InputStream in = r.body()) {
                html = new String(in.readNBytes(300000), java.nio.charset.StandardCharsets.UTF_8);
            }

            String best = null;
            int size = -1;
            Matcher m = Pattern.compile("(?is)<link\\b[^>]*\\brel\\s*=\\s*[\"']?([^\"'>]*icon[^\"'>]*)[\"']?[^>]*>").matcher(html);

            while (m.find()) {
                String rel = m.group(1).toLowerCase();
                Matcher h = Pattern.compile("(?i)\\bhref\\s*=\\s*[\"']?([^\"'\\s>]+)").matcher(m.group());
                Matcher z = Pattern.compile("(?i)\\bsizes\\s*=\\s*[\"']?(\\d+)").matcher(m.group());
                if (h.find() && !rel.contains("mask") && !h.group(1).contains(".svg") && !h.group(1).startsWith("data:")) {
                    int s = (z.find() ? Integer.parseInt(z.group(1)) : 16) + (rel.contains("apple") ? 1000 : 0);
                    if (s > size) {
                        size = s;
                        best = h.group(1).replace("&amp;", "&");
                    }
                }
            }

            fetch(host, URI.create(base).resolve(best == null ? "/favicon.ico" : best).toString(), true);
        } catch (Exception ignored) {
        }
    }

    static void found(String url, String icon, boolean keep) {
        String host = Address.host(url);
        if (icon == null || !Address.web(icon) || !Address.web(url)) {
            return;
        }

        synchronized (textures) {
            asked.add(host);
            if (!asked.add(host + " " + icon)) {
                return;
            }
        }

        THREAD.execute(() -> fetch(host, icon, keep));
    }

    private static HttpResponse<InputStream> get(String url) throws IOException, InterruptedException {
        return HTTP.send(
            HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(12L))
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/146.0.0.0 Mobile Safari/537.36")
                .build(),
            BodyHandlers.ofInputStream()
        );
    }

    private static void fetch(String host, String icon, boolean keep) {
        try {
            HttpResponse<InputStream> r = get(icon);
            byte[] data;
            try (InputStream in = r.body()) {
                data = in.readNBytes(MAX_BYTES);
            }

            BufferedImage img = r.statusCode() == 200 ? decode(data) : null;
            if (img != null) {
                BufferedImage tile = tile(img);
                show(host, tile, img.getWidth());
                if (keep) {
                    Files.createDirectories(dir());
                    ImageIO.write(tile, "png", dir().resolve(fileName(host)).toFile());
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void show(String host, BufferedImage img, int from) {
        synchronized (textures) {
            if (from < sizes.getOrDefault(host, 0) && from < 60) {
                return;
            }

            sizes.put(host, from);
            textures.computeIfAbsent(host, k -> new Images.LiveTexture("thephonemod/site_" + next++, true, true)).set(img);
        }
    }

    public static void forgetAll() {
        synchronized (textures) {
            textures.values().forEach(Images.LiveTexture::clear);
            textures.clear();
            sizes.clear();
            asked.clear();
        }

        THREAD.execute(() -> {
            try (var files = Files.list(dir())) {
                for (Path p : files.toList()) {
                    Files.deleteIfExists(p);
                }
            } catch (IOException ignored) {
            }
        });
    }

    private static BufferedImage tile(BufferedImage img) {
        BufferedImage out = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Float(0, 0, SIZE, SIZE, SIZE * 0.45F, SIZE * 0.45F));
        g.setComposite(AlphaComposite.SrcAtop);
        boolean fill = img.getWidth() >= 100 && solid(img);
        int s = fill ? SIZE : Math.min(SIZE * 5 / 8, Math.max(SIZE / 2, img.getWidth()));
        BufferedImage from = img;

        while (from.getWidth() > s * 2) {
            BufferedImage half = new BufferedImage(from.getWidth() / 2, Math.max(1, from.getHeight() / 2), BufferedImage.TYPE_INT_ARGB);
            Graphics2D h = half.createGraphics();
            h.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            h.drawImage(from, 0, 0, half.getWidth(), half.getHeight(), null);
            h.dispose();
            from = half;
        }

        g.drawImage(from, (SIZE - s) / 2, (SIZE - s) / 2, s, s, null);
        g.dispose();
        return out;
    }

    private static boolean solid(BufferedImage i) {
        int w = i.getWidth() - 1;
        int h = i.getHeight() - 1;
        int[][] at = {{w / 2, 1}, {w / 2, h - 1}, {1, h / 2}, {w - 1, h / 2}};

        for (int[] p : at) {
            if (i.getRGB(Math.max(0, p[0]), Math.max(0, p[1])) >>> 24 < 200) {
                return false;
            }
        }

        return true;
    }

    static BufferedImage decode(byte[] d) throws IOException {
        if (d.length > 22 && d[0] == 0 && d[1] == 0 && d[2] == 1 && d[3] == 0) {
            ByteBuffer b = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN);
            int n = b.getShort(4) & 0xFFFF;
            int best = -1;
            int most = -1;

            for (int i = 0; i < n && 22 + i * 16 <= d.length; i++) {
                int w = d[6 + i * 16] & 0xFF;
                int bits = b.getShort(12 + i * 16) & 0xFFFF;
                int v = (w == 0 ? 256 : w) * 64 + bits;
                if (v > most) {
                    most = v;
                    best = i;
                }
            }

            if (best < 0) {
                return null;
            }

            int len = b.getInt(14 + best * 16);
            int off = b.getInt(18 + best * 16);
            if (off < 0 || len <= 40 || off + (long)len > d.length) {
                return null;
            }

            if ((d[off] & 0xFF) == 0x89) {
                return small(ImageIO.read(new ByteArrayInputStream(d, off, len)));
            }

            return bitmap(b, off, len);
        }

        BufferedImage img = ImageIO.read(new ByteArrayInputStream(d));
        return small(img);
    }

    private static BufferedImage small(BufferedImage i) {
        return i == null || i.getWidth() < 1 || i.getWidth() > 2048 || i.getHeight() > 2048 ? null : i;
    }

    private static BufferedImage bitmap(ByteBuffer b, int off, int len) {
        int head = b.getInt(off);
        int w = b.getInt(off + 4);
        int h = b.getInt(off + 8) / 2;
        int bits = b.getShort(off + 14);
        if (w < 1 || h < 1 || w > 256 || h > 256 || bits != 32 && bits != 24 && bits != 8 && bits != 4 && bits != 1) {
            return null;
        }

        int colors = bits > 8 ? 0 : b.getInt(off + 32) == 0 ? 1 << bits : b.getInt(off + 32);
        int px = off + head + colors * 4;
        int row = (w * bits + 31) / 32 * 4;
        int mask = px + row * h;
        int maskRow = (w + 31) / 32 * 4;
        if (mask > off + len) {
            return null;
        }

        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        boolean seen = false;

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int at = px + (h - 1 - y) * row;
                int c;
                if (bits == 32) {
                    c = b.getInt(at + x * 4);
                    seen |= c >>> 24 != 0;
                } else if (bits == 24) {
                    c = 0xFF000000 | (b.get(at + x * 3 + 2) & 0xFF) << 16 | (b.get(at + x * 3 + 1) & 0xFF) << 8 | b.get(at + x * 3) & 0xFF;
                } else {
                    int i = (b.get(at + x * bits / 8) & 0xFF) >> 8 - bits - x * bits % 8 & (1 << bits) - 1;
                    c = 0xFF000000 | b.getInt(off + head + Math.min(i, colors - 1) * 4) & 0xFFFFFF;
                }

                int m = mask + (h - 1 - y) * maskRow + x / 8;
                if (bits != 32 && m < off + len && (b.get(m) >> 7 - x % 8 & 1) == 1) {
                    c = 0;
                }

                img.setRGB(x, y, c);
            }
        }

        if (bits == 32 && !seen) {
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    img.setRGB(x, y, img.getRGB(x, y) | 0xFF000000);
                }
            }
        }

        return img;
    }
}
