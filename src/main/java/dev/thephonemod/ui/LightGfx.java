package dev.thephonemod.ui;

import dev.thephonemod.Config;
import java.util.ArrayDeque;
import java.util.Arrays;

final class LightGfx implements Gfx {
    private static final int KEPT = 1;
    private static final int MAPPED = 0;
    private static final int MAX_RECTS = 30000;
    private static int[] rects = new int[20480];
    private final Gfx g;
    private final float area;
    private final ArrayDeque<float[]> stack = new ArrayDeque<>();
    private float tx;
    private float ty;
    private float sc = 1.0F;
    private int turned;
    private int raw;
    private int scope;
    private int scopes;
    private int n;
    private int cacheScope = -1;
    private int cacheIn;
    private int cacheOut;
    private int cacheKind;

    private LightGfx(Gfx g, float area, boolean raw) {
        this.g = g;
        this.area = area;
        this.raw = raw ? 1 : 0;
    }

    static Gfx wrap(Gfx g, int w, int h, boolean raw) {
        return !Config.lightMode ? g : new LightGfx(g, Math.max(1, w * h), raw);
    }

    static void raw(Gfx g, Runnable r) {
        if (g instanceof LightGfx l) {
            l.raw++;

            try {
                r.run();
            } finally {
                l.raw--;
            }
        } else {
            r.run();
        }
    }

    static boolean light(Gfx g) {
        return g instanceof LightGfx l && l.raw == 0;
    }

    static boolean grey(int c) {
        int r = c >> 16 & 0xFF;
        int gr = c >> 8 & 0xFF;
        int b = c & 0xFF;
        int max = Math.max(r, Math.max(gr, b));
        int min = Math.min(r, Math.min(gr, b));
        int chroma = max - min;
        return chroma <= 20 || max < 56 && chroma <= 28;
    }

    static int mapGrey(int c) {
        int r = c >> 16 & 0xFF;
        int gr = c >> 8 & 0xFF;
        int b = c & 0xFF;
        int max = Math.max(r, Math.max(gr, b));
        int min = Math.min(r, Math.min(gr, b));
        float l = (max + min) / 510.0F;
        float t;
        if (l < 0.09F) {
            t = 0.955F;
        } else if (l < 0.145F) {
            t = 1.0F;
        } else if (l < 0.26F) {
            t = 0.93F - (l - 0.145F) / 0.115F * 0.09F;
        } else if (l < 0.45F) {
            t = 0.82F - (l - 0.26F) / 0.19F * 0.2F;
        } else {
            t = Math.max(0.06F, 1.07F - l);
        }

        int v = Math.round(t * 255.0F);
        int mean = (r + gr + b) / 3;
        return c & 0xFF000000 | clamp(v + r - mean) << 16 | clamp(v + gr - mean) << 8 | clamp(v + b - mean);
    }

    static int deepen(int c) {
        int r = c >> 16 & 0xFF;
        int gr = c >> 8 & 0xFF;
        int b = c & 0xFF;
        float lum = (0.2126F * r + 0.7152F * gr + 0.0722F * b) / 255.0F;
        if (lum <= 0.5F) {
            return c;
        }

        float f = 0.45F / lum;
        return c & 0xFF000000 | Math.round(r * f) << 16 | Math.round(gr * f) << 8 | Math.round(b * f);
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : Math.min(255, v);
    }

    private void record(float x1, float y1, float x2, float y2, int kind) {
        if (this.turned <= 0 && this.n < 30000) {
            if (5 * this.n + 5 > rects.length) {
                rects = Arrays.copyOf(rects, rects.length * 2);
            }

            int i = 5 * this.n++;
            rects[i] = (int)Math.floor(this.tx + Math.min(x1, x2) * this.sc);
            rects[i + 1] = (int)Math.floor(this.ty + Math.min(y1, y2) * this.sc);
            rects[i + 2] = (int)Math.ceil(this.tx + Math.max(x1, x2) * this.sc);
            rects[i + 3] = (int)Math.ceil(this.ty + Math.max(y1, y2) * this.sc);
            rects[i + 4] = kind;
        }
    }

    private int beneath(float x, float y) {
        float px = this.tx + x * this.sc;
        float py = this.ty + y * this.sc;

        for (int k = this.n - 1; k >= 0; k--) {
            int i = 5 * k;
            if (px >= rects[i] && px < rects[i + 2] && py >= rects[i + 1] && py < rects[i + 3]) {
                return rects[i + 4];
            }
        }

        return 0;
    }

    @Override
    public int width() {
        return this.g.width();
    }

    @Override
    public int height() {
        return this.g.height();
    }

    @Override
    public void fill(int x1, int y1, int x2, int y2, int argb) {
        int a = argb >>> 24;
        if (this.raw <= 0 && this.turned <= 0 && grey(argb)) {
            int out;
            int kind;
            if (this.scope > 0 && this.cacheScope == this.scope && this.cacheIn == argb) {
                out = this.cacheOut;
                kind = this.cacheKind;
            } else {
                kind = this.beneath((x1 + x2) / 2.0F, (y1 + y2) / 2.0F);
                if (kind == 1) {
                    out = argb;
                } else if (a < 224
                    && Math.max(argb >> 16 & 0xFF, Math.max(argb >> 8 & 0xFF, argb & 0xFF)) < 60
                    && Math.abs((x2 - x1) * (y2 - y1)) * this.sc * this.sc >= this.area * 0.4F) {
                    out = Math.round(a * 0.55F) << 24;
                } else {
                    out = mapGrey(argb);
                }

                if (this.scope > 0) {
                    this.cacheScope = this.scope;
                    this.cacheIn = argb;
                    this.cacheOut = out;
                    this.cacheKind = kind;
                }
            }

            if (a >= 128) {
                this.record(x1, y1, x2, y2, kind);
            }

            this.g.fill(x1, y1, x2, y2, out);
        } else {
            if (a >= 128) {
                this.record(x1, y1, x2, y2, 1);
            }

            this.g.fill(x1, y1, x2, y2, argb);
        }
    }

    private int textColor(int argb, float x, float y) {
        if (this.raw <= 0 && this.turned <= 0 && this.beneath(x, y) != 1) {
            return grey(argb) ? mapGrey(argb) : deepen(argb);
        } else {
            return argb;
        }
    }

    @Override
    public void text(String s, int x, int y, int argb) {
        this.g.text(s, x, y, this.textColor(argb, x + 3, y + 4));
    }

    @Override
    public void textScaled(String s, float x, float y, float scale, int argb) {
        this.g.textScaled(s, x, y, scale, this.textColor(argb, x + 3.0F * scale, y + 4.0F * scale));
    }

    @Override
    public void image(Object tex, int x, int y, int w, int h, int u, int v, int rw, int rh, int texW, int texH) {
        this.record(x, y, x + w, y + h, 1);
        this.g.image(tex, x, y, w, h, u, v, rw, rh, texW, texH);
    }

    @Override
    public void stamp(Object tex, float x, float y, float w, float h, int u, int v, int rw, int rh, int texW, int texH, int argb) {
        this.record(x, y, x + w, y + h, 1);
        this.g.stamp(tex, x, y, w, h, u, v, rw, rh, texW, texH, argb);
    }

    @Override
    public void push(float x, float y, float scale) {
        this.stack.push(new float[]{this.tx, this.ty, this.sc, this.turned, this.scope});
        this.tx = this.tx + x * this.sc;
        this.ty = this.ty + y * this.sc;
        this.sc *= scale;
        this.scope = ++this.scopes;
        this.g.push(x, y, scale);
    }

    @Override
    public void pop() {
        float[] p = this.stack.poll();
        if (p != null) {
            this.tx = p[0];
            this.ty = p[1];
            this.sc = p[2];
            this.turned = (int)p[3];
            this.scope = (int)p[4];
        }

        this.g.pop();
    }

    @Override
    public void pushTurned(float x, float y) {
        this.stack.push(new float[]{this.tx, this.ty, this.sc, this.turned, this.scope});
        this.turned++;
        this.scope = ++this.scopes;
        this.g.pushTurned(x, y);
    }

    @Override
    public void item(Object stack, int x, int y) {
        this.g.item(stack, x, y);
    }

    @Override
    public void scissor(int x1, int y1, int x2, int y2) {
        this.g.scissor(x1, y1, x2, y2);
    }

    @Override
    public void endScissor() {
        this.g.endScissor();
    }
}
