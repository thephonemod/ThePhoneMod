package dev.thephonemod.games;

final class PixelPatterns {
    private PixelPatterns() {
    }

    static int color(Cosmetics.Shape s, float u, float v, float t) {
        return switch (s) {
            case CASE_SPACE -> galaxy(u, v, t, 0.15f, 0, 0);
            case CASE_HOLO -> holo(u, v, t, 0.2f, 0.3f * (float) Math.sin(t * 0.7f));
            case CASE_LIGHTS -> aurora(u, v, t, 0.3f);
            default -> neonGrid(u, v, t, 0.2f);
        };
    }

    private static int galaxy(float u, float v, float t, float react, float tilt, float tap) {
        float px = u + tilt * 0.35f, py = v * 1.7f;
        float drift = t * (0.05f + 0.25f * react);
        float n = fbm(px * 3.2f + drift, py * 3.2f - drift * 0.6f);
        float m = fbm(px * 5.5f - drift * 0.8f + 7.1f, py * 5.5f + 3.3f);
        float r = 0.05f + 0.10f * v, g = 0.03f + 0.04f * v, b = 0.16f + 0.12f * (1 - v);
        float neb = smooth(0.42f, 0.85f, n) * (0.75f + 0.6f * react);
        float neb2 = smooth(0.5f, 0.9f, m) * (0.55f + 0.5f * react);
        r += neb * 0.75f + neb2 * 0.10f;
        g += neb * 0.18f + neb2 * 0.55f;
        b += neb * 0.70f + neb2 * 0.75f;
        int cx = (int) Math.floor((u + tilt * 0.6f) * 14), cy = (int) Math.floor(v * 24);
        int h = hash(cx, cy);
        if ((h & 15) == 0) {
            float tw = 0.5f + 0.5f * (float) Math.sin(t * (1.5f + 5f * react) + (h >>> 8 & 255) * 0.1f);
            float s = 0.45f + 0.55f * tw;
            r = Math.max(r, s); g = Math.max(g, s); b = Math.max(b, s * 1.05f);
        }
        float ring = tap > 0.02f ? ring(u, v, tap) : 0;
        r += ring * 0.6f; g += ring * 0.5f; b += ring * 0.9f;
        return rgb(r, g, b);
    }

    private static int holo(float u, float v, float t, float react, float tilt) {
        float k = (u * 0.8f + v * 1.1f) + tilt * 2.2f + t * 0.05f;
        float r = 0.72f + 0.28f * (float) Math.sin(k * 6.283f);
        float g = 0.72f + 0.28f * (float) Math.sin(k * 6.283f + 2.09f);
        float b = 0.78f + 0.22f * (float) Math.sin(k * 6.283f + 4.19f);
        float glint = 1 - Math.min(1, Math.abs(((u + v + tilt * 3 + t * 0.15f) % 1.4f + 1.4f) % 1.4f - 0.7f) * 9);
        float add = glint * (0.25f + 0.4f * react);
        return rgb(r + add, g + add, b + add);
    }

    private static int aurora(float u, float v, float t, float react) {
        float speed = 0.3f + 0.9f * react;
        float wave = (float) Math.sin(u * 7 + t * speed + (float) Math.sin(v * 3 + t * 0.4f) * 1.5f);
        float band = smooth(0.2f, 1f, wave) * smooth(1.0f, 0.15f, v);
        float band2 = smooth(0.4f, 1f, (float) Math.sin(u * 4.5f - t * speed * 0.7f + 2)) * smooth(0.9f, 0.3f, v) * 0.6f;
        float r = 0.02f + band2 * 0.55f, g = 0.06f + band * 0.85f + band2 * 0.15f, b = 0.12f + band * 0.45f + band2 * 0.7f;
        return rgb(r, g, b);
    }

    private static int lavaLamp(float u, float v, float t, float react) {
        float speed = 0.12f + 0.4f * react;
        float f = 0;
        for (int i = 0; i < 5; i++) {
            float bx = 0.5f + 0.32f * (float) Math.sin(t * 0.21f + i * 1.7f);
            float by = 1.15f - frac(t * speed * (0.6f + 0.13f * i) + i * 0.29f) * 1.3f;
            float dx = (u - bx) * 1.0f, dy = (v - by) * 1.75f;
            f += 0.028f / (dx * dx + dy * dy + 0.004f);
        }
        float blob = smooth(0.9f, 1.4f, f);
        float r = 0.30f + 0.10f * v + blob * 0.70f, g = 0.06f + blob * 0.45f, b = 0.32f - 0.12f * v - blob * 0.15f;
        return rgb(r, g, b);
    }

    private static int neonGrid(float u, float v, float t, float react) {
        float r = 0.05f, g = 0.02f, b = 0.12f;
        if (v < 0.45f) {
            float dx = u - 0.5f, dy = (v - 0.33f) * 1.6f;
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            float sun = 0.22f + 0.03f * react;
            boolean stripe = v > 0.3f && ((int) (v * 60)) % 3 == 0;
            if (d < sun && !stripe) { r = 1f; g = 0.35f + 0.5f * (0.45f - v); b = 0.55f; }
            else { r += (0.45f - v) * 0.2f; b += (0.45f - v) * 0.4f; }
        } else {
            float depth = (v - 0.45f) / 0.55f + 0.02f;
            float z = 1 / depth + t * (0.6f + 2.5f * react);
            float x = (u - 0.5f) / depth;
            float line = Math.max(near(frac(z * 0.7f), 0.12f), near(frac(x * 1.2f + 0.5f), 0.09f));
            float glow = 0.55f + 0.45f * react;
            r += 0.04f + line * glow; g += line * 0.3f * glow; b += 0.08f + line * 0.95f * glow;
            if (v < 0.5f) { r += 0.5f; g += 0.15f; b += 0.6f; }
        }
        return rgb(r, g, b);
    }

    private static float ring(float u, float v, float react) {
        float dx = u - 0.3f, dy = (v - 0.2f) * 1.7f;
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        float radius = (1 - react) * 1.6f;
        return Math.max(0, 1 - Math.abs(d - radius) * 7) * Math.min(1, react * 1.6f);
    }

    private static float near(float f, float w) {
        float d = Math.min(f, 1 - f);
        return d < w ? 1 - d / w : 0;
    }

    private static float frac(float x) { return x - (float) Math.floor(x); }

    private static float clamp(float x) { return x < 0 ? 0 : Math.min(1, x); }

    private static float smooth(float a, float b, float x) {
        float k = clamp((x - a) / (b - a));
        return k * k * (3 - 2 * k);
    }

    static int hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }

    private static float noise(float x, float y) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        float a = (hash(ix, iy) & 1023) / 1023f, b = (hash(ix + 1, iy) & 1023) / 1023f;
        float c = (hash(ix, iy + 1) & 1023) / 1023f, d = (hash(ix + 1, iy + 1) & 1023) / 1023f;
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }

    private static float fbm(float x, float y) {
        return noise(x, y) * 0.65f + noise(x * 2.1f + 5.2f, y * 2.1f + 1.3f) * 0.35f;
    }

    private static int rgb(float r, float g, float b) {
        return 0xFF000000 | to8(r) << 16 | to8(g) << 8 | to8(b);
    }

    private static int to8(float f) { return Math.max(0, Math.min(255, Math.round(f * 255))); }
}
