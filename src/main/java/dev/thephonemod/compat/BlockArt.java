package dev.thephonemod.compat;

import com.mojang.blaze3d.platform.NativeImage;
import dev.thephonemod.ThePhoneMod;
import java.io.BufferedReader;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

public final class BlockArt {
    public static final int N = 16;
    private static final long KEEP_MS = 600_000L;
    private static final Pattern FRAME_TIME = Pattern.compile("\"frametime\"\\s*:\\s*(\\d+)");
    private static final Pattern NAME = Pattern.compile("[a-z0-9_.\\-]{1,40}(:[a-z0-9_.\\-/]{1,60})?");
    private static final Map<String, Tex> CACHE = new HashMap<>();
    private static final Tex MISSING = new Tex(1, 1, new int[][]{{0xFF7A5CC8}}, 1, 0xFF7A5CC8, 1.0F, false);
    private static List<String> names;

    private BlockArt() {
    }

    public record Tex(int w, int h, int[][] frames, int ticks, int average, float cover, boolean found, long at) {
        Tex(int w, int h, int[][] frames, int ticks, int average, float cover, boolean found) {
            this(w, h, frames, ticks, average, cover, found, System.currentTimeMillis());
        }

        public boolean moving() {
            return this.frames.length > 1;
        }

        public int at(int x, int y, long ms) {
            int[] f = this.frames[this.frames.length == 1 ? 0 : (int)(ms / 50L / this.ticks % this.frames.length)];
            return f[Math.floorMod(y, this.h) * this.w + Math.floorMod(x, this.w)];
        }
    }

    public static boolean okName(String s) {
        return s != null && NAME.matcher(s).matches() && !s.contains("..");
    }

    public static Tex block(String name) {
        return get("block/" + name, name, "textures/block/", null);
    }

    public static Tex item(String name) {
        return get("item/" + name, name, "textures/item/", null);
    }

    public static Tex mob(String path, int x, int y, int w, int h) {
        return get("mob/" + path + "/" + x + "," + y + "," + w + "," + h, Game.mobPicture(path), "textures/entity/", new int[]{x, y, w, h});
    }

    public static List<String> search(String words, int max) {
        if (names == null) {
            TreeSet<String> all = new TreeSet<>();

            try {
                ResourceManager rm = Minecraft.getInstance().getResourceManager();

                for (Identifier id : rm.listResources("textures/block", p -> p.getPath().endsWith(".png")).keySet()) {
                    String p = id.getPath();
                    p = p.substring("textures/block/".length(), p.length() - 4);
                    String n = id.getNamespace().equals("minecraft") ? p : id.getNamespace() + ":" + p;
                    if (okName(n) && !p.contains("destroy_") && !p.startsWith("debug") && !p.contains("_overlay")) {
                        all.add(n);
                    }
                }
            } catch (RuntimeException e) {
                ThePhoneMod.LOG.warn("Could not list block textures", e);
            }

            names = List.copyOf(all);
        }

        String[] want = words.toLowerCase(java.util.Locale.ROOT).trim().split("[\\s_]+");
        List<String> out = new ArrayList<>();

        next:
        for (String n : names) {
            for (String w : want) {
                if (!n.contains(w)) {
                    continue next;
                }
            }

            if (block(n).cover() >= 0.6F) {
                out.add(n);
                if (out.size() >= max) {
                    break;
                }
            }
        }

        return out;
    }

    private static Tex get(String key, String name, String folder, int[] cut) {
        Tex t = CACHE.get(key);
        if (t == null || System.currentTimeMillis() - t.at() > KEEP_MS) {
            if (CACHE.size() > 1500) {
                CACHE.clear();
            }

            t = load(name, folder, cut);
            CACHE.put(key, t);
        }

        return t;
    }

    private static Tex load(String name, String folder, int[] cut) {
        if (name == null || cut == null && !okName(name)) {
            return MISSING;
        }

        int colon = name.indexOf(':');
        String ns = colon < 0 ? "minecraft" : name.substring(0, colon);
        String path = folder + (colon < 0 ? name : name.substring(colon + 1)) + ".png";

        try {
            ResourceManager rm = Minecraft.getInstance().getResourceManager();
            Optional<Resource> r = rm.getResource(Identifier.fromNamespaceAndPath(ns, path));
            if (r.isEmpty()) {
                return MISSING;
            }

            int[] px;
            int w;
            int h;

            try (InputStream in = r.get().open(); NativeImage img = NativeImage.read(in)) {
                w = img.getWidth();
                h = img.getHeight();
                px = Compat.argbPixels(img);
            }

            if (cut != null) {
                float k = w / 64.0F;
                return finish(cut[2], cut[3], new int[][]{shrink(px, w, Math.round(cut[0] * k), Math.round(cut[1] * k), Math.round(cut[2] * k), Math.round(cut[3] * k), cut[2], cut[3])}, 1);
            }

            int count = h > w && h % w == 0 ? Math.min(64, h / w) : 1;
            int side = count > 1 ? w : h;
            int[][] frames = new int[count][];

            for (int f = 0; f < count; f++) {
                frames[f] = shrink(px, w, 0, f * side, w, side, N, N);
            }

            int ticks = 1;
            if (count > 1) {
                Optional<Resource> meta = rm.getResource(Identifier.fromNamespaceAndPath(ns, path + ".mcmeta"));
                if (meta.isPresent()) {
                    try (BufferedReader b = meta.get().openAsReader()) {
                        Matcher m = FRAME_TIME.matcher(b.lines().reduce("", String::concat));
                        if (m.find()) {
                            ticks = Math.max(1, Integer.parseInt(m.group(1)));
                        }
                    }
                }
            }

            int tint = tint(name);
            if (tint != -1) {
                for (int[] f : frames) {
                    for (int i = 0; i < f.length; i++) {
                        f[i] = mul(f[i], tint);
                    }
                }
            }

            return finish(N, N, frames, ticks);
        } catch (Exception e) {
            ThePhoneMod.LOG.debug("No texture {}", path, e);
            return MISSING;
        }
    }

    // These textures are greyscale and tinted by biome
    private static int tint(String n) {
        if (n.equals("grass_block_top") || n.equals("vine") || n.equals("lily_pad")) {
            return 0xFF7CBD6B;
        }

        if (n.startsWith("water_")) {
            return 0xFF3F76E4;
        }

        if (n.endsWith("_leaves")) {
            return switch (n) {
                case "oak_leaves", "jungle_leaves", "acacia_leaves", "dark_oak_leaves" -> 0xFF6FA84E;
                case "mangrove_leaves" -> 0xFF8DB127;
                case "spruce_leaves" -> 0xFF619961;
                case "birch_leaves" -> 0xFF80A755;
                default -> -1;
            };
        }

        return -1;
    }

    private static Tex finish(int w, int h, int[][] frames, int ticks) {
        long a = 0;
        long r = 0;
        long g = 0;
        long b = 0;

        for (int c : frames[0]) {
            int k = c >>> 24;
            a += k;
            r += (long)(c >> 16 & 0xFF) * k;
            g += (long)(c >> 8 & 0xFF) * k;
            b += (long)(c & 0xFF) * k;
        }

        int avg = a == 0 ? 0xFF808080 : 0xFF000000 | (int)(r / a) << 16 | (int)(g / a) << 8 | (int)(b / a);
        return new Tex(w, h, frames, ticks, avg, a / 255.0F / frames[0].length, true);
    }

    private static int[] shrink(int[] src, int stride, int x0, int y0, int w, int h, int tw, int th) {
        int[] out = new int[tw * th];

        for (int y = 0; y < th; y++) {
            for (int x = 0; x < tw; x++) {
                int ax = x0 + x * w / tw;
                int bx = Math.max(ax + 1, x0 + (x + 1) * w / tw);
                int ay = y0 + y * h / th;
                int by = Math.max(ay + 1, y0 + (y + 1) * h / th);
                long a = 0;
                long r = 0;
                long g = 0;
                long b = 0;
                int n = 0;

                for (int yy = ay; yy < by; yy++) {
                    for (int xx = ax; xx < bx; xx++) {
                        int i = yy * stride + xx;
                        int c = i < src.length ? src[i] : 0;
                        int k = c >>> 24;
                        a += k;
                        r += (long)(c >> 16 & 0xFF) * k;
                        g += (long)(c >> 8 & 0xFF) * k;
                        b += (long)(c & 0xFF) * k;
                        n++;
                    }
                }

                out[y * tw + x] = a == 0 ? 0 : (int)(a / n) << 24 | (int)(r / a) << 16 | (int)(g / a) << 8 | (int)(b / a);
            }
        }

        return out;
    }

    private static int mul(int c, int t) {
        return c & 0xFF000000 | (c >> 16 & 0xFF) * (t >> 16 & 0xFF) / 255 << 16 | (c >> 8 & 0xFF) * (t >> 8 & 0xFF) / 255 << 8 | (c & 0xFF) * (t & 0xFF) / 255;
    }
}
