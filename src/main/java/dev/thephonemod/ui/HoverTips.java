package dev.thephonemod.ui;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.ToIntFunction;

final class HoverTips {
    private final Map<String, String> cut = new HashMap<>();
    private final Map<String, String> lastCut = new HashMap<>();
    private String hovered;
    private String shown;
    final List<Object[]> spots = new ArrayList<>();
    private long since;

    void cut(String shortened, String full) {
        if (this.cut.size() < 400) {
            this.cut.put(shortened, full);
        }
    }

    Watch begin(Gfx g, float mx, float my, ToIntFunction<String> width) {
        this.lastCut.clear();
        this.lastCut.putAll(this.cut);
        this.cut.clear();
        this.hovered = null;
        this.spots.clear();
        return new Watch(g, mx, my, width);
    }

    String settle() {
        long now = System.currentTimeMillis();
        if (this.hovered == null || !this.hovered.equals(this.shown)) {
            this.shown = this.hovered;
            this.since = now;
        }

        return this.shown != null && now - this.since >= 250L ? this.shown : null;
    }

    String debugHovered() {
        return this.hovered;
    }

    static void draw(Gfx g, String text, int mx, int my, ToIntFunction<String> width, BiFunction<String, Integer, List<String>> wrap) {
        int maxW = Math.max(60, Math.min(220, g.width() - 16));
        List<String> lines = wrap.apply(text, maxW);
        int w = 0;

        for (String l : lines) {
            w = Math.max(w, width.applyAsInt(l));
        }

        int h = lines.size() * 10;
        int x = mx + 10;
        int y = my - h - 8;
        if (x + w + 6 > g.width() - 2) {
            x = Math.max(2, mx - w - 12);
        }

        if (y < 2) {
            y = Math.min(g.height() - h - 6, my + 14);
        }

        g.fill(x - 4, y - 4, x + w + 4, y + h + 2, -267382504);
        g.fill(x - 4, y - 4, x + w + 4, y - 3, 0xFF5A6CFF);
        g.fill(x - 4, y + h + 1, x + w + 4, y + h + 2, 0xFF2A2D38);
        g.fill(x - 4, y - 3, x - 3, y + h + 1, 0xFF2A2D38);
        g.fill(x + w + 3, y - 3, x + w + 4, y + h + 1, 0xFF2A2D38);

        for (int i = 0; i < lines.size(); i++) {
            g.text(lines.get(i), x, y + i * 10, -1);
        }
    }

    final class Watch implements Gfx {
        private final Gfx g;
        private final float mx;
        private final float my;
        private final ToIntFunction<String> width;
        private float tx;
        private float ty;
        private float sc = 1.0F;
        private int turned;
        private final ArrayDeque<float[]> stack = new ArrayDeque<>();
        private final ArrayDeque<float[]> clips = new ArrayDeque<>();

        Watch(Gfx g, float mx, float my, ToIntFunction<String> width) {
            this.g = g;
            this.mx = mx;
            this.my = my;
            this.width = width;
        }

        private void check(String s, float x, float y, float scale) {
            if (this.turned <= 0 && !HoverTips.this.lastCut.isEmpty()) {
                String full = HoverTips.this.lastCut.get(s);
                if (full != null) {
                    float x0 = this.tx + x * this.sc;
                    float y0 = this.ty + y * this.sc;
                    float k = scale * this.sc;
                    if (HoverTips.this.spots.size() < 200) {
                        HoverTips.this.spots.add(new Object[]{full, x0 + this.width.applyAsInt(s) * k / 2.0F, y0 + 4.0F * k});
                    }

                    if (!Float.isNaN(this.mx) && !Float.isNaN(this.my)) {
                        if (!(this.mx < x0) && !(this.my < y0 - k) && !(this.mx > x0 + this.width.applyAsInt(s) * k) && !(this.my > y0 + 9.0F * k)) {
                            float[] c = this.clips.peek();
                            if (c == null || !(this.mx < c[0]) && !(this.my < c[1]) && !(this.mx >= c[2]) && !(this.my >= c[3])) {
                                HoverTips.this.hovered = full;
                            }
                        }
                    }
                }
            }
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
            this.g.fill(x1, y1, x2, y2, argb);
        }

        @Override
        public void text(String s, int x, int y, int argb) {
            this.g.text(s, x, y, argb);
            this.check(s, x, y, 1.0F);
        }

        @Override
        public void textScaled(String s, float x, float y, float scale, int argb) {
            this.g.textScaled(s, x, y, scale, argb);
            this.check(s, x, y, scale);
        }

        @Override
        public void image(Object tex, int x, int y, int w, int h, int u, int v, int rw, int rh, int texW, int texH) {
            this.g.image(tex, x, y, w, h, u, v, rw, rh, texW, texH);
        }

        @Override
        public void stamp(Object tex, float x, float y, float w, float h, int u, int v, int rw, int rh, int texW, int texH, int argb) {
            this.g.stamp(tex, x, y, w, h, u, v, rw, rh, texW, texH, argb);
        }

        @Override
        public void push(float x, float y, float scale) {
            this.stack.push(new float[]{this.tx, this.ty, this.sc, this.turned});
            this.tx = this.tx + x * this.sc;
            this.ty = this.ty + y * this.sc;
            this.sc *= scale;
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
            }

            this.g.pop();
        }

        @Override
        public void pushTurned(float x, float y) {
            this.stack.push(new float[]{this.tx, this.ty, this.sc, this.turned});
            this.turned++;
            this.g.pushTurned(x, y);
        }

        @Override
        public void item(Object stack, int x, int y) {
            this.g.item(stack, x, y);
        }

        @Override
        public void scissor(int x1, int y1, int x2, int y2) {
            float[] c = new float[]{this.tx + x1 * this.sc, this.ty + y1 * this.sc, this.tx + x2 * this.sc, this.ty + y2 * this.sc};
            float[] o = this.clips.peek();
            if (o != null) {
                c = new float[]{Math.max(c[0], o[0]), Math.max(c[1], o[1]), Math.min(c[2], o[2]), Math.min(c[3], o[3])};
            }

            this.clips.push(c);
            this.g.scissor(x1, y1, x2, y2);
        }

        @Override
        public void endScissor() {
            this.clips.poll();
            this.g.endScissor();
        }
    }
}
