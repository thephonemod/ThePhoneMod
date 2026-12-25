package dev.thephonemod.ui;

import dev.thephonemod.media.Images;
import java.util.HashMap;
import java.util.Map;

public final class SpriteCache {
    private static final Map<String, Entry> cache = new HashMap<>();
    private static final int MAX = 600;
    private static int next;
    public static boolean enabled = true;
    private static final Map<Integer, Integer> variants = new HashMap<>();

    private SpriteCache() {
    }

    static boolean draw(Gfx g, String key, int w, int h, int x, int y, int dw, int dh, long maxAgeMs, Pixels pixels) {
        if (!enabled) {
            return false;
        }

        if (w > 0 && h > 0 && w <= 512 && h <= 512) {
            long now = System.currentTimeMillis();
            Entry e = cache.get(key);
            if (e == null || maxAgeMs > 0L && now - e.madeAt() > maxAgeMs) {
                if (e == null && cache.size() >= 600) {
                    clear();
                }

                Images.LiveTexture tex = e != null ? e.tex() : new Images.LiveTexture("thephonemod/sprite_" + next++, false, true);
                int[] px = new int[w * h];

                for (int yy = 0; yy < h; yy++) {
                    for (int xx = 0; xx < w; xx++) {
                        px[yy * w + xx] = pixels.at(xx, yy);
                    }
                }

                tex.setArgb(px, w, h);
                e = new Entry(tex, now);
                cache.put(key, e);
            }

            Images.LiveTexture tex = e.tex();
            if (!tex.prepare()) {
                return false;
            }

            g.image(tex.id, x, y, dw, dh, 0, 0, tex.width, tex.height, tex.width, tex.height);
            return true;
        } else {
            return false;
        }
    }

    static boolean has(String key) {
        return cache.containsKey(key);
    }

    static boolean worthCaching(int sprite) {
        return variants.merge(sprite, 1, Integer::sum) <= 24;
    }

    static void clear() {
        for (Entry e : cache.values()) {
            e.tex().clear();
        }

        cache.clear();
    }

    private record Entry(Images.LiveTexture tex, long madeAt) {
    }

    interface Pixels {
        int at(int x, int y);
    }
}
