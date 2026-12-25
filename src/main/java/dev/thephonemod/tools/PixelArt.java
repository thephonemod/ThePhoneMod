package dev.thephonemod.tools;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.video.Clip;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;

public final class PixelArt {
    public static final int[] SIZES = new int[]{16, 24, 32, 48, 64, 96, 128};
    public static final int MAX_FRAMES = 24;
    public static final int MAX_LAYERS = 8;
    public static final int MIN_FPS = 1;
    public static final int MAX_FPS = 12;
    public static final int UNDO = 40;
    public int size;
    public final List<Layer> layers = new ArrayList<>();
    public final List<int[][]> frames = new ArrayList<>();
    public int frame;
    public int layer;
    public int fps = 6;
    public Selection sel;
    private static int[] clip;
    private static int clipW;
    private static int clipH;
    private final Deque<Step> undo = new ArrayDeque<>();
    private final Deque<Step> redo = new ArrayDeque<>();
    public int version;
    private static int versions;
    private static final ThreadPoolExecutor SAVER = new ThreadPoolExecutor(0, 1, 2L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
        Thread t = new Thread(r, "The Phone Mod pixel save");
        t.setDaemon(false);
        return t;
    });
    private static final AtomicReference<Runnable> PENDING = new AtomicReference<>();

    public PixelArt(int size) {
        this.version = ++versions;
        this.size = size;
        this.layers.add(new Layer("Layer 1"));
        this.frames.add(new int[][]{new int[size * size]});
    }

    private void changed() {
        this.version = ++versions;
    }

    public int[] current() {
        return this.frames.get(this.frame)[this.layer];
    }

    public int get(int x, int y) {
        return x >= 0 && y >= 0 && x < this.size && y < this.size ? this.current()[y * this.size + x] : 0;
    }

    public int shown(int x, int y) {
        return x >= 0 && y >= 0 && x < this.size && y < this.size ? this.composite(this.frame)[y * this.size + x] : 0;
    }

    public int layerPixel(int l, int x, int y) {
        return x >= 0 && y >= 0 && x < this.size && y < this.size && l >= 0 && l < this.layers.size() ? this.cel(this.frame, l)[y * this.size + x] : 0;
    }

    public int[] cel(int f, int l) {
        int[] px = this.frames.get(f)[l];
        if (this.sel != null && this.sel.px != null && this.sel.frame == f && this.sel.layer == l) {
            int[] out = (int[])px.clone();
            this.stamp(out, this.sel);
            return out;
        } else {
            return px;
        }
    }

    private void stamp(int[] dst, Selection s) {
        for (int y = 0; y < s.h; y++) {
            int ty = s.y + y;
            if (ty >= 0 && ty < this.size) {
                for (int x = 0; x < s.w; x++) {
                    int tx = s.x + x;
                    int c = s.px[y * s.w + x];
                    if (tx >= 0 && tx < this.size && c >>> 24 != 0) {
                        dst[ty * this.size + tx] = c;
                    }
                }
            }
        }
    }

    public int[] composite(int f) {
        int[] out = new int[this.size * this.size];

        for (int l = 0; l < this.layers.size(); l++) {
            Layer L = this.layers.get(l);
            if (L.visible && L.opacity > 0) {
                int[] px = this.cel(f, l);
                int op = L.opacity;

                for (int i = 0; i < out.length; i++) {
                    int c = px[i];
                    if (c >>> 24 != 0) {
                        out[i] = over(out[i], c, op);
                    }
                }
            }
        }

        return out;
    }

    public static int over(int dst, int src, int op) {
        int sa = (src >>> 24) * op / 255;
        if (sa == 0) {
            return dst;
        } else {
            int da = dst >>> 24;
            if (sa != 255 && da != 0) {
                int dw = da * (255 - sa) / 255;
                int oa = sa + dw;
                int r = ((src >> 16 & 0xFF) * sa + (dst >> 16 & 0xFF) * dw) / oa;
                int g = ((src >> 8 & 0xFF) * sa + (dst >> 8 & 0xFF) * dw) / oa;
                int b = ((src & 0xFF) * sa + (dst & 0xFF) * dw) / oa;
                return oa << 24 | r << 16 | g << 8 | b;
            } else {
                return sa << 24 | src & 16777215;
            }
        }
    }

    public void checkpoint() {
        this.undo.push(new Step(this.frame, this.layer, (int[])this.current().clone()));

        while (this.undo.size() > 40) {
            this.undo.removeLast();
        }

        this.redo.clear();
    }

    public boolean set(int x, int y, int argb) {
        if (x >= 0 && y >= 0 && x < this.size && y < this.size) {
            int[] px = this.current();
            if (px[y * this.size + x] == argb) {
                return false;
            }

            px[y * this.size + x] = argb;
            this.changed();
            return true;
        } else {
            return false;
        }
    }

    public void line(int x0, int y0, int x1, int y1, int argb, int brush) {
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;

        while (true) {
            this.dab(x0, y0, argb, brush);
            if (x0 == x1 && y0 == y1) {
                return;
            }

            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x0 += sx;
            }

            if (e2 <= dx) {
                err += dx;
                y0 += sy;
            }
        }
    }

    private void dab(int x, int y, int argb, int brush) {
        int r = brush - 1;

        for (int oy = -r / 2; oy <= r - r / 2; oy++) {
            for (int ox = -r / 2; ox <= r - r / 2; ox++) {
                this.set(x + ox, y + oy, argb);
            }
        }
    }

    public void fill(int x, int y, int argb) {
        if (x >= 0 && y >= 0 && x < this.size && y < this.size) {
            int target = this.get(x, y);
            if (target != argb) {
                int[] px = this.current();
                int[] stack = new int[this.size * this.size];
                boolean[] seen = new boolean[this.size * this.size];
                int sp = 0;
                stack[sp++] = y * this.size + x;
                seen[y * this.size + x] = true;

                while (sp > 0) {
                    int i = stack[--sp];
                    px[i] = argb;
                    int cx = i % this.size;
                    int cy = i / this.size;
                    if (cx > 0) {
                        sp = push(px, stack, seen, sp, i - 1, target);
                    }

                    if (cx < this.size - 1) {
                        sp = push(px, stack, seen, sp, i + 1, target);
                    }

                    if (cy > 0) {
                        sp = push(px, stack, seen, sp, i - this.size, target);
                    }

                    if (cy < this.size - 1) {
                        sp = push(px, stack, seen, sp, i + this.size, target);
                    }
                }

                this.changed();
            }
        }
    }

    private static int push(int[] px, int[] stack, boolean[] seen, int sp, int j, int target) {
        if (!seen[j] && px[j] == target) {
            seen[j] = true;
            stack[sp++] = j;
        }

        return sp;
    }

    public boolean undo() {
        this.dropFloating();
        Step s = this.undo.poll();
        if (s == null) {
            return false;
        }

        this.redo.push(this.snapshotFor(s));
        this.restore(s);
        return true;
    }

    public boolean redo() {
        this.dropFloating();
        Step s = this.redo.poll();
        if (s == null) {
            return false;
        }

        this.undo.push(this.snapshotFor(s));
        this.restore(s);
        return true;
    }

    private void dropFloating() {
        if (this.sel != null && this.sel.px != null) {
            this.changed();
        }

        this.sel = null;
    }

    private Step snapshotFor(Step s) {
        boolean ok = s.frame() < this.frames.size() && s.layer() < this.layers.size();
        return new Step(s.frame(), s.layer(), ok ? (int[])this.frames.get(s.frame())[s.layer()].clone() : new int[this.size * this.size]);
    }

    private void restore(Step s) {
        if (s.frame() < this.frames.size() && s.layer() < this.layers.size()) {
            this.frames.get(s.frame())[s.layer()] = (int[])s.pixels().clone();
            this.frame = s.frame();
            this.layer = s.layer();
        }

        this.changed();
    }

    private void structural() {
        this.commitSelection();
        this.undo.clear();
        this.redo.clear();
        this.changed();
    }

    public void clearFrame() {
        this.commitSelection();
        this.checkpoint();
        Arrays.fill(this.current(), 0);
        this.changed();
    }

    public void setFrame(int f) {
        f = Math.max(0, Math.min(this.frames.size() - 1, f));
        if (f != this.frame) {
            this.commitSelection();
            this.frame = f;
            this.changed();
        }
    }

    public boolean addFrame(boolean copy) {
        if (this.frames.size() >= 24) {
            return false;
        }

        this.structural();
        int[][] cur = this.frames.get(this.frame);
        int[][] nf = new int[this.layers.size()][];

        for (int l = 0; l < nf.length; l++) {
            nf[l] = copy ? (int[])cur[l].clone() : new int[this.size * this.size];
        }

        this.frames.add(this.frame + 1, nf);
        this.frame++;
        return true;
    }

    public void deleteFrame() {
        this.structural();
        if (this.frames.size() > 1) {
            this.frames.remove(this.frame);
            this.frame = Math.min(this.frame, this.frames.size() - 1);
        } else {
            for (int[] px : this.frames.get(0)) {
                Arrays.fill(px, 0);
            }
        }
    }

    public void moveFrame(int by) {
        int to = this.frame + by;
        if (to >= 0 && to < this.frames.size()) {
            this.structural();
            int[][] f = this.frames.remove(this.frame);
            this.frames.add(to, f);
            this.frame = to;
        }
    }

    public void setLayer(int l) {
        l = Math.max(0, Math.min(this.layers.size() - 1, l));
        if (l != this.layer) {
            this.commitSelection();
            this.layer = l;
            this.changed();
        }
    }

    public boolean addLayer() {
        if (this.layers.size() >= 8) {
            return false;
        }

        this.structural();
        int at = this.layer + 1;
        int n = 1;

        for (Layer L : this.layers) {
            n = Math.max(n, number(L.name) + 1);
        }

        this.layers.add(at, new Layer("Layer " + Math.max(n, this.layers.size() + 1)));

        for (int f = 0; f < this.frames.size(); f++) {
            List<int[]> l = new ArrayList<>(Arrays.asList(this.frames.get(f)));
            l.add(at, new int[this.size * this.size]);
            this.frames.set(f, l.toArray(new int[0][]));
        }

        this.layer = at;
        return true;
    }

    private static int number(String name) {
        try {
            return name.startsWith("Layer ") ? Integer.parseInt(name.substring(6).trim()) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public void deleteLayer() {
        this.structural();
        if (this.layers.size() <= 1) {
            for (int[][] f : this.frames) {
                Arrays.fill(f[0], 0);
            }
        } else {
            this.layers.remove(this.layer);

            for (int f = 0; f < this.frames.size(); f++) {
                List<int[]> l = new ArrayList<>(Arrays.asList(this.frames.get(f)));
                l.remove(this.layer);
                this.frames.set(f, l.toArray(new int[0][]));
            }

            this.layer = Math.min(this.layer, this.layers.size() - 1);
        }
    }

    public boolean moveLayer(int by) {
        int to = this.layer + by;
        if (to >= 0 && to < this.layers.size()) {
            this.structural();
            this.layers.add(to, this.layers.remove(this.layer));

            for (int[][] f : this.frames) {
                int[] t = f[this.layer];
                f[this.layer] = f[to];
                f[to] = t;
            }

            this.layer = to;
            return true;
        } else {
            return false;
        }
    }

    public void setVisible(int l, boolean on) {
        if (l >= 0 && l < this.layers.size()) {
            this.layers.get(l).visible = on;
            this.changed();
        }
    }

    public void setOpacity(int l, int op) {
        if (l >= 0 && l < this.layers.size()) {
            this.layers.get(l).opacity = Math.max(0, Math.min(255, op));
            this.changed();
        }
    }

    public void select(int x0, int y0, int x1, int y1) {
        this.commitSelection();
        int ax = Math.max(0, Math.min(x0, x1));
        int ay = Math.max(0, Math.min(y0, y1));
        int bx = Math.min(this.size - 1, Math.max(x0, x1));
        int by = Math.min(this.size - 1, Math.max(y0, y1));
        this.sel = bx >= ax && by >= ay ? new Selection(ax, ay, bx - ax + 1, by - ay + 1) : null;
        this.changed();
    }

    public void selectAll() {
        this.select(0, 0, this.size - 1, this.size - 1);
    }

    public void clearSelection() {
        this.commitSelection();
        if (this.sel != null) {
            this.changed();
        }

        this.sel = null;
    }

    public void commitSelection() {
        if (this.sel != null && this.sel.px != null) {
            if (this.sel.frame < this.frames.size() && this.sel.layer < this.layers.size()) {
                this.stamp(this.frames.get(this.sel.frame)[this.sel.layer], this.sel);
            }

            this.sel.px = null;
            this.changed();
        }
    }

    private void lift() {
        if (this.sel != null && this.sel.px == null) {
            this.checkpoint();
            int[] src = this.current();
            this.sel.px = new int[this.sel.w * this.sel.h];

            for (int y = 0; y < this.sel.h; y++) {
                for (int x = 0; x < this.sel.w; x++) {
                    int tx = this.sel.x + x;
                    int ty = this.sel.y + y;
                    if (tx >= 0 && ty >= 0 && tx < this.size && ty < this.size) {
                        this.sel.px[y * this.sel.w + x] = src[ty * this.size + tx];
                        src[ty * this.size + tx] = 0;
                    }
                }
            }

            this.sel.frame = this.frame;
            this.sel.layer = this.layer;
            this.changed();
        }
    }

    public void moveSelection(int dx, int dy) {
        if (this.sel != null && (dx != 0 || dy != 0)) {
            this.lift();
            this.sel.x += dx;
            this.sel.y += dy;
            this.changed();
        }
    }

    public void flipSelection(boolean horizontal) {
        if (this.sel != null) {
            this.lift();
            int w = this.sel.w;
            int h = this.sel.h;
            int[] p = this.sel.px;
            int[] out = new int[p.length];

            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    out[(horizontal ? y : h - 1 - y) * w + (horizontal ? w - 1 - x : x)] = p[y * w + x];
                }
            }

            this.sel.px = out;
            this.changed();
        }
    }

    public boolean copySelection() {
        if (this.sel == null) {
            return false;
        }

        int[] c = new int[this.sel.w * this.sel.h];
        if (this.sel.px != null) {
            System.arraycopy(this.sel.px, 0, c, 0, c.length);
        } else {
            int[] src = this.current();

            for (int y = 0; y < this.sel.h; y++) {
                for (int x = 0; x < this.sel.w; x++) {
                    int tx = this.sel.x + x;
                    int ty = this.sel.y + y;
                    if (tx >= 0 && ty >= 0 && tx < this.size && ty < this.size) {
                        c[y * this.sel.w + x] = src[ty * this.size + tx];
                    }
                }
            }
        }

        clip = c;
        clipW = this.sel.w;
        clipH = this.sel.h;
        return true;
    }

    public void deleteSelection() {
        if (this.sel != null) {
            if (this.sel.px == null) {
                this.lift();
            }

            this.sel.px = null;
            this.changed();
        }
    }

    public boolean cutSelection() {
        if (!this.copySelection()) {
            return false;
        }

        this.deleteSelection();
        return true;
    }

    public static boolean canPaste() {
        return clip != null;
    }

    public static int[] clipSize() {
        return clip == null ? new int[]{0, 0} : new int[]{clipW, clipH};
    }

    public boolean paste(int x, int y) {
        if (clip == null) {
            return false;
        }

        this.commitSelection();
        this.checkpoint();
        this.sel = new Selection(x, y, clipW, clipH);
        this.sel.px = (int[])clip.clone();
        this.sel.frame = this.frame;
        this.sel.layer = this.layer;
        this.changed();
        return true;
    }

    public void mirror() {
        this.commitSelection();
        this.checkpoint();
        int[] px = this.current();

        for (int y = 0; y < this.size; y++) {
            for (int x = 0; x < this.size / 2; x++) {
                int a = y * this.size + x;
                int b = y * this.size + this.size - 1 - x;
                int t = px[a];
                px[a] = px[b];
                px[b] = t;
            }
        }

        this.changed();
    }

    public void shift(int dx, int dy) {
        this.commitSelection();
        this.checkpoint();
        int[] px = this.current();
        int[] out = new int[px.length];

        for (int y = 0; y < this.size; y++) {
            for (int x = 0; x < this.size; x++) {
                out[Math.floorMod(y + dy, this.size) * this.size + Math.floorMod(x + dx, this.size)] = px[y * this.size + x];
            }
        }

        System.arraycopy(out, 0, px, 0, px.length);
        this.changed();
    }

    public int playing(long now) {
        return (int)(now * this.fps / 1000L % this.frames.size());
    }

    public BufferedImage image(int f, int scale, int background) {
        int n = this.size * scale;
        BufferedImage img = new BufferedImage(n, n, background == 0 ? 2 : 1);
        int[] px = this.composite(f);
        int[] row = new int[n];

        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int c = px[y / scale * this.size + x / scale];
                row[x] = background != 0 ? over(0xFF000000 | background, c, 255) : c;
            }

            img.setRGB(0, y, n, 1, row, 0, n);
        }

        return img;
    }

    public Clip toClip(int background) {
        int scale = Math.max(1, Math.min(144 / this.size, 256 / this.size));
        int w = Math.min(144, this.size * scale);
        int h = Math.min(256, this.size * scale);
        int ox = (144 - w) / 2;
        int oy = (256 - h) / 2;
        int bg = 0xFF000000 | background;
        List<int[]> pics = new ArrayList<>();

        for (int f = 0; f < this.frames.size(); f++) {
            int[] px = this.composite(f);
            int[] out = new int[36864];
            Arrays.fill(out, bg);

            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int c = px[y / scale * this.size + x / scale];
                    if (c >>> 24 != 0) {
                        out[(oy + y) * 144 + ox + x] = 0xFF000000 | over(bg, c, 255);
                    }
                }
            }

            pics.add(out);
        }

        int perFrame = Math.max(1, Math.round(12.0F / this.fps));
        int loop = perFrame * pics.size();
        int total = Math.min(240, Math.max(loop, 48));
        List<int[]> out = new ArrayList<>();

        for (int i = 0; i < total; i++) {
            out.add(pics.get(i / perFrame % pics.size()));
        }

        return new Clip(out);
    }

    private static Path dir() {
        return Config.dataDir().resolve("pixel");
    }

    public void save() {
        this.save(dir());
    }

    public void save(Path dir) {
        int n = this.size;
        int nf = this.frames.size();
        int nl = this.layers.size();
        int[][] looks = new int[nf][];
        int[][][] cels = new int[nf][nl][];

        for (int f = 0; f < nf; f++) {
            looks[f] = this.composite(f);

            for (int l = 0; l < nl; l++) {
                cels[f][l] = (int[])this.cel(f, l).clone();
            }
        }

        StringBuilder txt = new StringBuilder("size=" + n + "\nfps=" + this.fps + "\nlayers=" + nl + "\nactive=" + this.layer + "\n");

        for (int l = 0; l < nl; l++) {
            Layer L = this.layers.get(l);
            txt.append("layer.")
                .append(l)
                .append('=')
                .append(L.visible ? 1 : 0)
                .append(',')
                .append(L.opacity)
                .append(',')
                .append(L.name.replace('\n', ' '))
                .append('\n');
        }

        Runnable job = () -> {
            try {
                Files.createDirectories(dir);
                BufferedImage strip = new BufferedImage(n * nf, n, 2);

                for (int f = 0; f < nf; f++) {
                    strip.setRGB(f * n, 0, n, n, looks[f], 0, n);
                }

                BufferedImage grid = new BufferedImage(n * nf, n * nl, 2);

                for (int f = 0; f < nf; f++) {
                    for (int l = 0; l < nl; l++) {
                        grid.setRGB(f * n, l * n, n, n, cels[f][l], 0, n);
                    }
                }

                write(dir, "layers.png", grid);
                write(dir, "current.png", strip);
                Files.writeString(dir.resolve("current.txt"), txt);
            } catch (IOException e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't save the drawing", e);
            }
        };
        if (PENDING.getAndSet(job) == null) {
            SAVER.execute(() -> {
                Runnable j = PENDING.getAndSet(null);
                if (j != null) {
                    j.run();
                }
            });
        }
    }

    private static void write(Path dir, String name, BufferedImage img) throws IOException {
        Path tmp = dir.resolve(name + ".tmp");
        ImageIO.write(img, "png", tmp.toFile());
        Files.move(tmp, dir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
    }

    public static void flushSaves() {
        try {
            SAVER.submit(() -> {}).get(10L, TimeUnit.SECONDS);
        } catch (Exception e) {
            ThePhoneMod.LOG.info("The Phone Mod: waiting for the drawing to save: {}", e.toString());
        }
    }

    public static PixelArt load() {
        PixelArt a = load(dir());
        return a != null ? a : new PixelArt(32);
    }

    public static PixelArt load(Path dir) {
        try {
            Path png = dir.resolve("current.png");
            Path txt = dir.resolve("current.txt");
            if (Files.exists(png) && Files.exists(txt)) {
                int size = 32;
                int fps = 6;
                int nl = 0;
                int active = 0;
                List<String> meta = new ArrayList<>();

                for (String l : Files.readAllLines(txt)) {
                    if (l.startsWith("size=")) {
                        size = Integer.parseInt(l.substring(5).trim());
                    } else if (l.startsWith("fps=")) {
                        fps = Integer.parseInt(l.substring(4).trim());
                    } else if (l.startsWith("layers=")) {
                        nl = Integer.parseInt(l.substring(7).trim());
                    } else if (l.startsWith("active=")) {
                        active = Integer.parseInt(l.substring(7).trim());
                    } else if (l.startsWith("layer.")) {
                        meta.add(l);
                    }
                }

                boolean ok = false;

                for (int s : SIZES) {
                    ok |= s == size;
                }

                BufferedImage strip = ImageIO.read(png.toFile());
                if (ok && strip != null && strip.getHeight() == size && strip.getWidth() % size == 0) {
                    int nf = strip.getWidth() / size;
                    if (nf >= 1 && nf <= 24) {
                        PixelArt a = new PixelArt(size);
                        a.fps = Math.max(1, Math.min(12, fps));
                        a.frames.clear();
                        Path lp = dir.resolve("layers.png");
                        BufferedImage grid = nl >= 1 && nl <= 8 && Files.exists(lp) ? ImageIO.read(lp.toFile()) : null;
                        if (grid != null && grid.getWidth() == size * nf && grid.getHeight() == size * nl) {
                            a.layers.clear();

                            for (int l = 0; l < nl; l++) {
                                a.layers.add(new Layer("Layer " + (l + 1)));
                            }

                            for (String m : meta) {
                                int eq = m.indexOf('=');
                                int l = Integer.parseInt(m.substring(6, eq).trim());
                                if (l >= 0 && l < nl) {
                                    String[] p = m.substring(eq + 1).split(",", 3);
                                    Layer L = a.layers.get(l);
                                    L.visible = !p[0].trim().equals("0");
                                    if (p.length > 1) {
                                        L.opacity = Math.max(0, Math.min(255, Integer.parseInt(p[1].trim())));
                                    }

                                    if (p.length > 2 && !p[2].isBlank()) {
                                        L.name = p[2].strip();
                                    }
                                }
                            }

                            for (int f = 0; f < nf; f++) {
                                int[][] cels = new int[nl][];

                                for (int l = 0; l < nl; l++) {
                                    cels[l] = grid.getRGB(f * size, l * size, size, size, null, 0, size);
                                }

                                a.frames.add(cels);
                            }

                            a.layer = Math.max(0, Math.min(nl - 1, active));
                        } else {
                            for (int f = 0; f < nf; f++) {
                                a.frames.add(new int[][]{strip.getRGB(f * size, 0, size, size, null, 0, size)});
                            }
                        }

                        return a;
                    } else {
                        return null;
                    }
                } else {
                    return null;
                }
            } else {
                return null;
            }
        } catch (Exception e) {
            ThePhoneMod.LOG.info("The Phone Mod: couldn't read the last drawing: {}", e.toString());
            return null;
        }
    }

    public static final class Layer {
        public String name;
        public boolean visible = true;
        public int opacity = 255;

        public Layer(String name) {
            this.name = name;
        }
    }

    public static final class Selection {
        public int x;
        public int y;
        public int w;
        public int h;
        public int[] px;
        int frame;
        int layer;

        Selection(int x, int y, int w, int h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        public boolean floating() {
            return this.px != null;
        }

        public boolean contains(int cx, int cy) {
            return cx >= this.x && cy >= this.y && cx < this.x + this.w && cy < this.y + this.h;
        }
    }

    private record Step(int frame, int layer, int[] pixels) {
    }
}
