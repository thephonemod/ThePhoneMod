package dev.thephonemod.games;

import dev.thephonemod.compat.BlockArt;
import dev.thephonemod.compat.BlockArt.Tex;
import dev.thephonemod.games.CaseDesign.Mix;
import dev.thephonemod.games.CaseDesign.Shape;
import dev.thephonemod.games.CaseDesign.Sticker;
import dev.thephonemod.games.Cosmetics.Quad;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 32 voxels per block, screen is 12x24. +x is right of the screen, +z towards the camera.
public final class PhoneMesh {
    public static final float P = 1.0F / 32.0F;
    public static final float HX = 7.0F * P;
    public static final float HY = 13.0F * P;
    private static final float BACK = -1.35F * P;
    private static final float GLASS = 0.0322F;
    private static final float RIM = 0.0405F;
    private static final float LIP = 0.0428F;
    private static final int STRAP_SETS = 8;
    private static final int MAX = 96;
    private static final Map<String, Mesh> CACHE = new LinkedHashMap<>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Mesh> e) {
            return this.size() > MAX;
        }
    };

    private PhoneMesh() {
    }

    // lit quads shine at full brightness
    public record Mesh(List<Quad> quads, List<Quad> lit) {
        Mesh() {
            this(new ArrayList<>(), new ArrayList<>());
        }
    }

    interface Paint {
        int at(int i, int j, int k);
    }

    static float side(Shape s) {
        return P * switch (s) {
            case SLIM -> 0.18F;
            case BLOCK, RIDGED -> 0.28F;
            case BUMPER, CRATE -> 0.34F;
            case RUGGED -> 0.4F;
            case BRICK -> 0.45F;
        };
    }

    private static float corner(Shape s) {
        return s == Shape.RUGGED ? 0.22F * P : 0.0F;
    }

    static float depth(Shape s, int i, int j) {
        return P * switch (s) {
            case SLIM -> 0.15F;
            case BLOCK -> 0.28F;
            case RUGGED -> 0.38F;
            case BUMPER -> 0.0F;
            case RIDGED -> Math.floorMod(j, 3) == 1 ? 0.5F : 0.22F;
            case CRATE -> crateBeam(i, j) ? 0.55F : 0.22F;
            case BRICK -> 0.8F;
        };
    }

    static boolean crateBeam(int i, int j) {
        return i < 1 || i >= CaseDesign.W - 1 || j < 1 || j >= CaseDesign.H - 1 || j >= 16 && j < 18;
    }

    private static float deepest(Shape s) {
        return P * switch (s) {
            case SLIM -> 0.15F;
            case BLOCK -> 0.28F;
            case RUGGED -> 0.38F;
            case BUMPER -> 0.0F;
            case RIDGED -> 0.5F;
            case CRATE -> 0.55F;
            case BRICK -> 0.8F;
        };
    }

    public static float halfWidth(CaseDesign c) {
        return HX + (c == null ? 0.0F : side(c.shape()));
    }

    public static float halfHeight(CaseDesign c) {
        return HY + (c == null ? 0.0F : side(c.shape()));
    }

    public static Mesh phone(String finish, CaseDesign c, Cosmetics.Item topper) {
        long now = System.currentTimeMillis();
        boolean moves = c != null && c.animated() || BlockArt.block(finish).moving() || topper != null;
        String key = finish + "/" + (c == null ? "" : c.encode()) + "/" + (topper == null ? "" : topper.id() + topper.color() + topper.accent());
        // Only the newest frame of something that moves is worth keeping
        String full = moves ? key + "#" : key;
        long slot = moves ? now / (topper != null && Cosmetics.animated(topper) ? 33L : 90L) : 0L;
        Mesh m = CACHE.get(full);
        if (m == null || moves && SLOTS.getOrDefault(full, -1L) != slot) {
            m = build(finish, c, topper, now);
            CACHE.put(full, m);
            if (SLOTS.size() > 4 * MAX) {
                SLOTS.clear();
            }

            SLOTS.put(full, slot);
        }

        return m;
    }

    private static final Map<String, Long> SLOTS = new java.util.HashMap<>();

    private static Mesh build(String finish, CaseDesign c, Cosmetics.Item topper, long ms) {
        Mesh m = new Mesh();
        body(m, finish, c != null && c.shape() != Shape.BUMPER, ms);
        if (c != null) {
            shell(m, finish, c, ms);
            stickers(m, c, ms);
        }

        float x = halfWidth(c);
        camera(m, finish, c, ms);
        buttons(m, x + (c == null ? 0.0F : 0.0F), finish, c, ms);
        if (topper != null) {
            Cosmetics.topperShape(m.quads(), topper, halfHeight(c), ms % 1_000_000L / 1000.0F);
        }

        return m;
    }

    static int finish(String finish, int i, int j, long ms) {
        return 0xFF000000 | BlockArt.block(finish).at(i + 1, j + 3, ms);
    }

    private static boolean cut(int i, int j, int w, int h) {
        return (i == 0 || i == w - 1) && (j == 0 || j == h - 1);
    }

    private static void body(Mesh m, String finish, boolean covered, long ms) {
        int w = CaseDesign.W;
        int h = CaseDesign.H;
        Grid g = new Grid(w, h);

        for (int i = 0; i <= w; i++) {
            g.xs[i] = HX - i * P;
        }

        for (int j = 0; j <= h; j++) {
            g.ys[j] = HY - j * P;
        }

        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                boolean rim = i == 0 || j == 0 || i == w - 1 || j == h - 1;
                g.set(i, j, BACK, cut(i, j, w, h) ? BACK : rim ? RIM : GLASS);
            }
        }

        g.emit(
            (n, argb, face) -> m.quads().add(new Quad(face, n[0], n[1], n[2], argb)),
            (i, j, k) -> finish(finish, i, j + k * 5, ms),
            (i, j) -> i > 0 && j > 0 && i < w - 1 && j < h - 1,
            covered
        );
        Cosmetics.face(m.quads(), null, 0xFF0B0B0F, 0.0F, 0.0F, 1.0F, -6.0F * P, -12.0F * P, GLASS, 6.0F * P, -12.0F * P, GLASS, 6.0F * P, 12.0F * P, GLASS, -6.0F * P, 12.0F * P, GLASS);
    }

    private static void shell(Mesh m, String finish, CaseDesign c, long ms) {
        Shape s = c.shape();
        int w = CaseDesign.W + 4;
        int h = CaseDesign.H + 4;
        float t = side(s);
        float e = corner(s);
        Grid g = new Grid(w, h);
        lines(g.xs, HX, t, e, w);
        lines(g.ys, HY, t, e, h);

        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int x = i - 2;
                int y = j - 2;
                boolean in = x >= 0 && y >= 0 && x < CaseDesign.W && y < CaseDesign.H;
                int ring = Math.max(Math.max(-x, x - CaseDesign.W + 1), Math.max(-y, y - CaseDesign.H + 1));
                boolean both = (x < 0 || x >= CaseDesign.W) && (y < 0 || y >= CaseDesign.H);
                float back = BACK - (in ? depth(s, x, y) : deepest(s) * (s == Shape.CRATE || s == Shape.RIDGED ? 0.7F : 1.0F));
                if (in) {
                    boolean gone = cut(x, y, CaseDesign.W, CaseDesign.H);
                    if (gone) {
                        g.set(i, j, back - (s == Shape.BUMPER ? 0.2F * P : 0.0F), LIP);
                    } else if (s != Shape.BUMPER) {
                        g.set(i, j, back, BACK);
                    }
                } else if (ring == 1 && (!both || s == Shape.RUGGED || s == Shape.BRICK)) {
                    g.set(i, j, back - (s == Shape.BUMPER ? 0.2F * P : 0.0F), LIP + (s == Shape.RUGGED && nearCorner(x, y) ? 0.004F : 0.0F));
                } else if (ring == 2 && s == Shape.RUGGED && nearCorner(x, y) && !(both && Math.min(edge(x, CaseDesign.W), edge(y, CaseDesign.H)) == 2)) {
                    g.set(i, j, back - 0.1F * P, LIP + 0.004F);
                }
            }
        }

        boolean trim = !c.trim().isEmpty();
        g.emit((n, argb, face) -> {
            boolean lit = c.glow() && Math.max(argb >> 16 & 0xFF, Math.max(argb >> 8 & 0xFF, argb & 0xFF)) > 130;
            (lit ? m.lit() : m.quads()).add(new Quad(face, n[0], n[1], n[2], argb));
        }, (i, j, k) -> {
            int x = i - 2;
            int y = j - 2;
            boolean in = x >= 0 && y >= 0 && x < CaseDesign.W && y < CaseDesign.H;
            boolean edge = !in || cut(x, y, CaseDesign.W, CaseDesign.H) || s == Shape.CRATE && crateBeam(x, y);
            int col = edge && trim ? c.trimColor(x, y + k * 5, ms) : c.color(x < 0 ? x - k : x + k, y, ms);
            if (s == Shape.CRATE && in && crateBeam(x, y) && !trim) {
                col = Cosmetics.shade(col, 0.8F) | col & 0xFF000000;
            }

            return over(finish(finish, x, y, ms), col);
        }, (i, j) -> i >= 2 && j >= 2 && i < w - 2 && j < h - 2 && !cut(i - 2, j - 2, CaseDesign.W, CaseDesign.H), false);
    }

    private static int edge(int v, int n) {
        return v < 0 ? -v : Math.max(0, v - n + 1);
    }

    private static boolean nearCorner(int x, int y) {
        int dx = Math.min(x, CaseDesign.W - 1 - x);
        int dy = Math.min(y, CaseDesign.H - 1 - y);
        return dx < 3 && dy < 3;
    }

    private static void lines(float[] a, float half, float t, float e, int n) {
        a[0] = half + t + e;
        a[1] = half + t;

        for (int i = 2; i <= n - 2; i++) {
            a[i] = half - (i - 2) * P;
        }

        a[n - 1] = -half - t;
        a[n] = -half - t - e;
    }

    static int over(int below, int c) {
        int a = c >>> 24;
        if (a == 255) {
            return c;
        }

        a = Math.max(a, 40);
        int r = ((c >> 16 & 0xFF) * a + (below >> 16 & 0xFF) * (255 - a)) / 255;
        int g = ((c >> 8 & 0xFF) * a + (below >> 8 & 0xFF) * (255 - a)) / 255;
        int b = ((c & 0xFF) * a + (below & 0xFF) * (255 - a)) / 255;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    static float stickerSize(int size) {
        return size == 0 ? 6.0F : size == 1 ? 9.0F : 13.0F;
    }

    private static void stickers(Mesh m, CaseDesign c, long ms) {
        float z = BACK - deepest(c.shape()) - 0.0012F;

        for (Sticker st : c.stickers()) {
            Tex t = CaseDesign.Stickers.art(st.art());
            float px = stickerSize(st.size()) / Math.max(t.w(), t.h());
            float left = st.x() / 2.0F - t.w() * px / 2.0F;
            float top = st.y() / 2.0F - t.h() * px / 2.0F;
            Grid g = new Grid(t.w(), t.h());

            for (int i = 0; i <= t.w(); i++) {
                g.xs[i] = HX - (left + i * px) * P;
            }

            for (int j = 0; j <= t.h(); j++) {
                g.ys[j] = HY - (top + j * px) * P;
            }

            float front = z;
            z -= 0.005F;

            for (int j = 0; j < t.h(); j++) {
                for (int i = 0; i < t.w(); i++) {
                    float cx = left + (i + 0.5F) * px;
                    float cy = top + (j + 0.5F) * px;
                    if (t.at(i, j, ms) >>> 24 >= 128 && cx > 0.0F && cy > 0.0F && cx < CaseDesign.W && cy < CaseDesign.H) {
                        g.set(i, j, z, front);
                    }
                }
            }

            g.emit((n, argb, face) -> m.quads().add(new Quad(face, n[0], n[1], n[2], argb)), (i, j, k) -> 0xFF000000 | t.at(i, j, ms), (i, j) -> true, false);
        }
    }

    // The camera block, top left when you look at the back: x, y, width and height in voxels
    static final float[] PLATE = new float[]{1.0F, 1.0F, 5.0F, 6.5F};
    static final float[][] LENSES = new float[][]{{1.6F, 1.6F, 2.2F, 2.2F}, {1.6F, 4.6F, 2.2F, 2.2F}};
    static final float[] FLASH = new float[]{4.5F, 2.2F, 0.9F, 0.9F};
    static final int LENS_RING = 0xFF14141A;
    static final int LENS_GLASS = 0xFF1F2F55;
    static final int LENS_GLINT = 0xFF9DB6EC;
    static final int FLASH_COLOR = 0xFFFFF0C0;

    static int plate(String finish, CaseDesign c, long ms) {
        int col = c == null ? CaseDesign.average(finish) : CaseDesign.average(c.trim().isEmpty() ? c.mix() == Mix.PLAIN ? c.main() : c.second() : c.trim());
        return Cosmetics.shade(col, 0.62F) | 0xFF000000;
    }

    private static void camera(Mesh m, String finish, CaseDesign c, long ms) {
        float z = BACK - (c == null ? 0.0F : deepest(c.shape()) + 0.0005F + 0.0052F * c.stickers().size());
        float top = z - 0.45F * P;
        part(m, PLATE, 0.0F, top, BACK - (c == null ? -0.001F : 0.0F), plate(finish, c, ms));

        for (float[] l : LENSES) {
            part(m, l, 0.0F, top - 0.32F * P, top, LENS_RING);
            part(m, l, 0.45F, top - 0.38F * P, top - 0.32F * P, LENS_GLASS);
            part(m, new float[]{l[0] + 0.45F, l[1] + 0.45F, 0.45F, 0.45F}, 0.0F, top - 0.42F * P, top - 0.38F * P, LENS_GLINT);
        }

        part(m, FLASH, 0.0F, top - 0.12F * P, top, FLASH_COLOR);
    }

    private static void part(Mesh m, float[] r, float inset, float z0, float z1, int color) {
        float x1 = HX - (r[0] + inset) * P;
        float x0 = HX - (r[0] + r[2] - inset) * P;
        float y1 = HY - (r[1] + inset) * P;
        float y0 = HY - (r[1] + r[3] - inset) * P;
        Cosmetics.box(m.quads(), x0, y0, z0, x1, y1, z1, color, null);
    }

    private static void buttons(Mesh m, float x, String finish, CaseDesign c, long ms) {
        int col = c == null ? Cosmetics.shade(CaseDesign.average(finish), 0.8F) | 0xFF000000 : plate(finish, c, ms);
        float d = 0.28F * P;
        float z0 = -0.75F * P;
        float z1 = 0.45F * P;
        Cosmetics.box(m.quads(), x, 2.0F * P, z0, x + d, 6.0F * P, z1, col, null);
        Cosmetics.box(m.quads(), -x - d, 3.0F * P, z0, -x, 5.5F * P, z1, col, null);
        Cosmetics.box(m.quads(), -x - d, 0.0F, z0, -x, 2.5F * P, z1, col, null);
    }

    public static float[] ring(CaseDesign c) {
        return new float[]{-halfWidth(c) - 0.6F * P, 9.5F * P, 0.7F * P};
    }

    public static final int[][] STRAPS = new int[][]{
        {0xFFF4A6C8, 0xFFFFF4FA}, {0xFF9FD8F4, 0xFFF4FCFF}, {0xFF2A2D36, 0xFF8A8F9C}, {0xFFF2C14E, 0xFFFFF1C4},
        {0xFF6FCF5B, 0xFFD6FFC9}, {0xFFC2301E, 0xFF5A1008}, {0xFF9B6BE0, 0xFFE9DBFF}, null
    };
    public static final String[] STRAP_NAMES = {"Blossom", "Sky", "Charcoal", "Gold", "Slime", "Redstone", "Amethyst", "Rainbow"};

    public static int strapColor(int set, int bead) {
        int[] s = STRAPS[Math.floorMod(set, STRAP_SETS)];
        return s == null ? Cosmetics.hue(Math.floorMod(bead, 7) / 7.0F) | 0xFF000000 : s[bead & 1];
    }

    private static final float BEAD = 0.36F * P;
    private static final float STEP = 0.6F * P;
    private static final float CHARM_PIXEL = 0.45F * P;

    public static int beads(boolean second) {
        return second ? 12 : 5;
    }

    public static float[] charmSize(Cosmetics.Item i) {
        Charms.Charm p = i.shape() == Cosmetics.Shape.PIXEL ? Charms.of(i.id()) : null;
        if (p == null) {
            return new float[]{2.0F * P, 4.5F * P};
        }

        float px = p.is3d() ? CHARM_PIXEL * 0.85F : CHARM_PIXEL;
        return new float[]{p.width() * px / 2.0F, p.height() * px};
    }

    public static Mesh charm(Cosmetics.Item i, int strap, boolean second) {
        boolean moves = Cosmetics.animated(i);
        String key = "charm/" + i.id() + "/" + i.color() + "/" + i.accent() + "/" + strap + "/" + second;
        long slot = moves ? System.currentTimeMillis() / 40L : 0L;
        Mesh m = CACHE.get(key);
        if (m != null && (!moves || SLOTS.getOrDefault(key, -1L) == slot)) {
            return m;
        }

        m = new Mesh();
        List<Quad> q = m.quads();
        int n = beads(second);

        for (int k = 0; k < n; k++) {
            float y = -k * STEP - 0.1F * P;
            Cosmetics.box(q, -BEAD / 2, y - BEAD, -BEAD / 2, BEAD / 2, y, BEAD / 2, strapColor(strap, k), null);
            Cosmetics.box(q, -0.06F * P, y - STEP, -0.06F * P, 0.06F * P, y - BEAD, 0.06F * P, 0xFF33303C, null);
        }

        float y = -n * STEP - 0.1F * P;
        Cosmetics.box(q, -0.2F * P, y - 0.25F * P, -0.1F * P, 0.2F * P, y, 0.1F * P, 0xFFB9BECB, null);
        List<Quad> part = new ArrayList<>();
        Charms.Charm p = i.shape() == Cosmetics.Shape.PIXEL ? Charms.of(i.id()) : null;
        if (p == null) {
            Cosmetics.charmShape(part, i, System.currentTimeMillis() % 1_000_000L / 1000.0F);
        } else if (p.is3d()) {
            float s = CHARM_PIXEL * 0.85F;
            float mx = -p.width() * s / 2.0F;

            for (Charms.Vox b : p.model()) {
                Cosmetics.box(part, mx + b.x0() * s, -b.y1() * s, b.z0() * s, mx + b.x1() * s, -b.y0() * s, b.z1() * s, b.color(), null);
            }
        } else {
            sprite(part, p);
        }

        for (Quad f : part) {
            float[] v = f.xyz();

            for (int k = 1; k < 12; k += 3) {
                v[k] += y - 0.2F * P;
            }

            q.add(f);
        }

        CACHE.put(key, m);
        SLOTS.put(key, slot);
        return m;
    }

    private static void sprite(List<Quad> out, Charms.Charm p) {
        int w = p.rows()[0].length();
        int h = p.rows().length;
        Grid g = new Grid(w, h);

        for (int i = 0; i <= w; i++) {
            g.xs[i] = (w / 2.0F - i) * CHARM_PIXEL;
        }

        for (int j = 0; j <= h; j++) {
            g.ys[j] = -j * CHARM_PIXEL;
        }

        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                if (p.color(w - 1 - i, j) != 0) {
                    g.set(i, j, -0.22F * P, 0.22F * P);
                }
            }
        }

        g.emit((n, argb, face) -> out.add(new Quad(face, n[0], n[1], n[2], argb)), (i, j, k) -> p.color(w - 1 - i, j), (i, j) -> false, false);
    }

    public static void loop(List<Quad> out, CaseDesign c) {
        float[] r = ring(c);
        float x1 = -halfWidth(c) + 0.1F * P;
        Cosmetics.box(out, r[0] - 0.3F * P, r[1] + 0.05F * P, r[2] - 0.15F * P, x1, r[1] + 0.3F * P, r[2] + 0.15F * P, 0xFFB9BECB, null);
        Cosmetics.box(out, r[0] - 0.3F * P, r[1] - 0.55F * P, r[2] - 0.15F * P, x1, r[1] - 0.3F * P, r[2] + 0.15F * P, 0xFFB9BECB, null);
        Cosmetics.box(out, r[0] - 0.3F * P, r[1] - 0.3F * P, r[2] - 0.15F * P, r[0] - 0.1F * P, r[1] + 0.05F * P, r[2] + 0.15F * P, 0xFFB9BECB, null);
    }

    interface Sink {
        void add(float[] normal, int argb, float[] corners);
    }

    interface Test {
        boolean at(int i, int j);
    }

    // Columns from z0 to z1, visible faces only. i runs left to right seen from behind.
    private static final class Grid {
        final int nx;
        final int ny;
        final float[] xs;
        final float[] ys;
        final float[] z0;
        final float[] z1;

        Grid(int nx, int ny) {
            this.nx = nx;
            this.ny = ny;
            this.xs = new float[nx + 1];
            this.ys = new float[ny + 1];
            this.z0 = new float[nx * ny];
            this.z1 = new float[nx * ny];
        }

        void set(int i, int j, float back, float front) {
            this.z0[j * this.nx + i] = back;
            this.z1[j * this.nx + i] = front;
        }

        // hideFront skips the front of the cells it names; noBack skips the whole back
        void emit(Sink out, Paint paint, Test hideFront, boolean noBack) {
            float[] front = new float[]{0.0F, 0.0F, 1.0F};
            float[] back = new float[]{0.0F, 0.0F, -1.0F};

            for (int j = 0; j < this.ny; j++) {
                float y1 = this.ys[j];
                float y0 = this.ys[j + 1];

                for (int i = 0; i < this.nx; i++) {
                    float a = this.z0[j * this.nx + i];
                    float b = this.z1[j * this.nx + i];
                    if (b <= a) {
                        continue;
                    }

                    float x1 = this.xs[i];
                    float x0 = this.xs[i + 1];
                    int col = paint.at(i, j, 0);
                    if (!noBack) {
                        out.add(back, col, new float[]{x1, y0, a, x0, y0, a, x0, y1, a, x1, y1, a});
                    }

                    if (!hideFront.at(i, j)) {
                        out.add(front, col, new float[]{x0, y0, b, x1, y0, b, x1, y1, b, x0, y1, b});
                    }

                    this.side(out, paint, i, j, i - 1, j, a, b, 0, x0, y0, x1, y1);
                    this.side(out, paint, i, j, i + 1, j, a, b, 1, x0, y0, x1, y1);
                    this.side(out, paint, i, j, i, j - 1, a, b, 2, x0, y0, x1, y1);
                    this.side(out, paint, i, j, i, j + 1, a, b, 3, x0, y0, x1, y1);
                }
            }
        }

        private void side(Sink out, Paint paint, int i, int j, int ni, int nj, float a, float b, int dir, float x0, float y0, float x1, float y1) {
            float na = 0.0F;
            float nb = 0.0F;
            if (ni >= 0 && nj >= 0 && ni < this.nx && nj < this.ny) {
                na = this.z0[nj * this.nx + ni];
                nb = this.z1[nj * this.nx + ni];
            }

            if (nb <= na) {
                this.strip(out, paint, i, j, a, b, a, dir, x0, y0, x1, y1);
            } else {
                this.strip(out, paint, i, j, a, Math.min(b, na), a, dir, x0, y0, x1, y1);
                this.strip(out, paint, i, j, Math.max(a, nb), b, a, dir, x0, y0, x1, y1);
            }
        }

        private void strip(Sink out, Paint paint, int i, int j, float from, float to, float base, int dir, float x0, float y0, float x1, float y1) {
            float z = from;

            while (z < to - 1.0E-5F) {
                int k = (int)Math.floor((z - base) / P + 1.0E-3F);
                float end = Math.min(to, base + (k + 1) * P);
                int col = Cosmetics.shade(paint.at(i, j, k), dir == 2 ? 0.95F : dir == 3 ? 0.7F : 0.82F);
                switch (dir) {
                    case 0 -> out.add(new float[]{1.0F, 0.0F, 0.0F}, col, new float[]{x1, y0, end, x1, y0, z, x1, y1, z, x1, y1, end});
                    case 1 -> out.add(new float[]{-1.0F, 0.0F, 0.0F}, col, new float[]{x0, y0, z, x0, y0, end, x0, y1, end, x0, y1, z});
                    case 2 -> out.add(new float[]{0.0F, 1.0F, 0.0F}, col, new float[]{x0, y1, end, x1, y1, end, x1, y1, z, x0, y1, z});
                    default -> out.add(new float[]{0.0F, -1.0F, 0.0F}, col, new float[]{x0, y0, z, x1, y0, z, x1, y0, end, x0, y0, end});
                }

                z = end;
            }
        }
    }
}
