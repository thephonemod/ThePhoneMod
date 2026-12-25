package dev.thephonemod.video;

import dev.thephonemod.net.Mine;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import org.jcodec.api.FrameGrab;
import org.jcodec.api.awt.AWTSequenceEncoder;
import org.jcodec.common.DemuxerTrackMeta;
import org.jcodec.common.io.ByteBufferSeekableByteChannel;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.common.io.SeekableByteChannel;
import org.jcodec.common.model.Picture;
import org.jcodec.scale.AWTUtil;

public final class Clip {
    public static final int W = 144;
    public static final int H = 256;
    public static final int FPS = 12;
    public static final int MAX_SECONDS = 20;
    public static final int MAX_FRAMES = 240;
    public static final int MAX_BYTES = 900000;
    public static final Spec SMALL = new Spec(144, 256, 12, 20, 900000);
    public static final Spec BIG = new Spec(288, 512, 24, 60, 6000000);
    public final List<int[]> frames;
    public final int w;
    public final int h;
    public final int fps;
    public Sound sound;
    private final Supplier<Reader> readers;
    private static BufferedImage capFor;
    private static int[] capPixels;

    public static Spec offered() {
        return Mine.bigOffered() ? BIG : SMALL;
    }

    public Clip(List<int[]> frames) {
        this(frames, 144, 256, 12);
    }

    public Clip(List<int[]> frames, int w, int h, int fps) {
        this(frames, w, h, fps, null);
    }

    public Clip(List<int[]> frames, int w, int h, int fps, Supplier<Reader> readers) {
        this.frames = frames;
        this.w = w;
        this.h = h;
        this.fps = fps;
        this.readers = readers;
    }

    public Clip withSound(Sound s) {
        Clip c = new Clip(this.frames, this.w, this.h, this.fps, this.readers);
        c.sound = s;
        return c;
    }

    public Reader reader() {
        if (this.readers != null) {
            return this.readers.get();
        } else if (this.frames instanceof FrameStore fs) {
            return fs.reader();
        } else {
            List<int[]> f = this.frames;
            return f::get;
        }
    }

    public float seconds() {
        return (float)this.frames.size() / this.fps;
    }

    public boolean big() {
        return this.w > 144 || this.h > 256 || this.fps > 12 || this.frames.size() > 240;
    }

    public Spec spec() {
        return this.w <= 144 && this.fps <= 12 ? SMALL : BIG;
    }

    public static Clip fromFile(Path file) throws Exception {
        return fromFile(file, offered());
    }

    public static Clip fromFile(Path file, Spec spec) throws Exception {
        Clip c;
        try (SeekableByteChannel ch = NIOUtils.readableChannel(file.toFile())) {
            c = read(ch, spec);
        }

        try (SeekableByteChannel ch = NIOUtils.readableChannel(file.toFile())) {
            short[] track = Sound.trackFrom(ch, spec.maxSeconds() + 1);
            if (track != null) {
                c.sound = new Sound();
                c.sound.pcm = track;
            }
        }

        return c;
    }

    public static Clip fromBytes(byte[] mp4) throws Exception {
        return fromBytes(mp4, SMALL);
    }

    public static Clip fromBytes(byte[] mp4, Spec spec) throws Exception {
        return read(new ByteBufferSeekableByteChannel(ByteBuffer.wrap(mp4), mp4.length), spec);
    }

    private static Clip read(SeekableByteChannel ch, Spec spec) throws Exception {
        FrameGrab grab = FrameGrab.createFrameGrab(ch);
        double srcFps = spec.fps();

        try {
            DemuxerTrackMeta meta = grab.getVideoTrack().getMeta();
            if (meta != null && meta.getTotalDuration() > 0.0 && meta.getTotalFrames() > 0) {
                srcFps = meta.getTotalFrames() / meta.getTotalDuration();
            }
        } catch (Exception ignored) {
        }

        int max = spec.maxFrames();
        FrameStore out = new FrameStore(spec.w(), spec.h());
        List<int[]> batch = new ArrayList<>();
        List<Integer> repeats = new ArrayList<>();
        int i = 0;
        int count = 0;
        double nextT = 0.0;

        Picture p;
        while (count < max && (p = grab.getNativeFrame()) != null) {
            double t = i++ / srcFps;
            if (!(t + 1.0E-6 < nextT)) {
                int copies = 0;

                while (nextT <= t + 1.0E-6 && count < max) {
                    copies++;
                    count++;
                    nextT += 1.0 / spec.fps();
                }

                if (copies != 0) {
                    batch.add(fit(AWTUtil.toBufferedImage(p), spec.w(), spec.h()));
                    repeats.add(copies - 1);
                    if (batch.size() >= 32) {
                        out.addAll(batch, repeats);
                        batch.clear();
                        repeats.clear();
                    }
                }
            }
        }

        if (!batch.isEmpty()) {
            out.addAll(batch, repeats);
        }

        if (out.isEmpty()) {
            throw new IllegalStateException("no frames");
        } else {
            return new Clip(out, spec.w(), spec.h(), spec.fps());
        }
    }

    public static int[] fit(BufferedImage img) {
        return fit(img, 144, 256);
    }

    public static int[] fit(BufferedImage img, int w, int h) {
        int sw = img.getWidth();
        int sh = img.getHeight();
        int cw = sw;
        int ch = sh;
        if ((long)sw * h > (long)sh * w) {
            cw = (int)((long)sh * w / h);
        } else {
            ch = (int)((long)sw * h / w);
        }

        BufferedImage out = new BufferedImage(w, h, 1);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(img, 0, 0, w, h, (sw - cw) / 2, (sh - ch) / 2, (sw - cw) / 2 + cw, (sh - ch) / 2 + ch, null);
        g.dispose();
        return out.getRGB(0, 0, w, h, null, 0, w);
    }

    public static int[] scale(int[] px, int sw, int sh, int w, int h) {
        return sw == w && sh == h ? px : scaleInto(px, sw, sh, new int[w * h], w, h);
    }

    public static int[] scaleInto(int[] px, int sw, int sh, int[] out, int w, int h) {
        if (sw == w && sh == h) {
            System.arraycopy(px, 0, out, 0, out.length);
            return out;
        }

        if (sw == w * 2 && sh == h * 2) {
            for (int y = 0; y < h; y++) {
                int a = 2 * y * sw;
                int b = a + sw;

                for (int x = 0; x < w; x++) {
                    int p0 = px[a + 2 * x];
                    int p1 = px[a + 2 * x + 1];
                    int p2 = px[b + 2 * x];
                    int p3 = px[b + 2 * x + 1];
                    int r = (p0 >> 16 & 0xFF) + (p1 >> 16 & 0xFF) + (p2 >> 16 & 0xFF) + (p3 >> 16 & 0xFF) + 2 >> 2;
                    int g = (p0 >> 8 & 0xFF) + (p1 >> 8 & 0xFF) + (p2 >> 8 & 0xFF) + (p3 >> 8 & 0xFF) + 2 >> 2;
                    int bl = (p0 & 0xFF) + (p1 & 0xFF) + (p2 & 0xFF) + (p3 & 0xFF) + 2 >> 2;
                    out[y * w + x] = 0xFF000000 | r << 16 | g << 8 | bl;
                }
            }

            return out;
        } else {
            BufferedImage img = new BufferedImage(sw, sh, 1);
            img.setRGB(0, 0, sw, sh, px, 0, sw);
            int[] f = fit(img, w, h);
            System.arraycopy(f, 0, out, 0, out.length);
            return out;
        }
    }

    public Clip toSpec(Spec spec) {
        if (this.w == spec.w() && this.h == spec.h() && this.fps == spec.fps() && this.frames.size() <= spec.maxFrames()) {
            return this;
        }

        final List<int[]> src = this.frames;
        final int sw = this.w;
        final int sh = this.h;
        final int tw = spec.w();
        final int th = spec.h();
        final double step = (double)this.fps / spec.fps();
        final int n = (int)Math.max(1.0, Math.min(spec.maxFrames(), Math.floor(src.size() / step)));
        List<int[]> lazy = new AbstractList<int[]>() {
            public int[] get(int i) {
                return Clip.scale(src.get(Math.min(src.size() - 1, (int)(i * step))), sw, sh, tw, th);
            }

            @Override
            public int size() {
                return n;
            }
        };
        Clip self = this;
        int last = src.size() - 1;
        Clip out = new Clip(lazy, tw, th, spec.fps(), () -> {
            Reader rd = self.reader();
            int[] buf = new int[tw * th];
            return i -> scaleInto(rd.read(Math.min(last, (int)(i * step))), sw, sh, buf, tw, th);
        });
        if (this.sound != null) {
            out.sound = this.sound.edit(0, Math.min(src.size(), (int)Math.ceil(n * step)), 1.0F, false, this.fps);
        }

        return out;
    }

    public List<int[]> materialized() {
        return !(this.frames instanceof FrameStore) && !(this.frames instanceof ArrayList) ? new ArrayList<>(this.frames) : this.frames;
    }

    public List<int[]> render(Edit e) {
        return this.rendered(e).frames;
    }

    public Clip rendered(Edit e) {
        int s = Math.max(0, Math.min(e.start(), this.frames.size() - 1));
        int end = Math.max(s + 1, Math.min(e.end(), this.frames.size()));
        int max = this.spec().maxFrames();
        List<Integer> picked = new ArrayList<>();

        for (double i = s; i < end && picked.size() < max; i += e.speed()) {
            picked.add((int)i);
        }

        if (e.reverse()) {
            Collections.reverse(picked);
        }

        final int[] idx = new int[picked.size()];

        for (int i = 0; i < idx.length; i++) {
            idx[i] = picked.get(i);
        }

        BufferedImage cap = e.caption().isBlank() ? null : captionLayer(e.caption(), this.w, this.h);
        final List<int[]> src = this.frames;
        final Filter filter = e.filter();
        final int cw = this.w;
        final int ch = this.h;
        final int[] capPx = cap == null ? null : cap.getRGB(0, 0, cw, ch, null, 0, cw);
        List<int[]> lazy = new AbstractList<int[]>() {
            public int[] get(int i) {
                int[] out = new int[cw * ch];
                Clip.filterInto(src.get(idx[i]), out, filter);
                if (capPx != null) {
                    Clip.blend(out, capPx);
                }

                return out;
            }

            @Override
            public int size() {
                return idx.length;
            }
        };
        Clip self = this;
        return new Clip(lazy, this.w, this.h, this.fps, () -> {
            Reader r = self.reader();
            int[] out = new int[cw * ch];
            return i -> {
                filterInto(r.read(idx[i]), out, filter);
                if (capPx != null) {
                    blend(out, capPx);
                }

                return out;
            };
        });
    }

    public Sound soundFor(Edit e) {
        if (this.sound != null && !this.sound.empty()) {
            int s = Math.max(0, Math.min(e.start(), this.frames.size() - 1));
            int end = Math.max(s + 1, Math.min(e.end(), this.frames.size()));
            int count = (int)Math.min(this.spec().maxFrames(), Math.ceil((double)(end - s) / e.speed()));
            int used = (int)Math.min(end, Math.ceil(s + (double)count * e.speed()));
            Sound out = this.sound.edit(s, used, e.speed(), e.reverse(), this.fps);
            if (out.pcm != null) {
                out.pcm = Arrays.copyOf(out.pcm, (int)(count * 48000L / this.fps));
                Sound.fade(out.pcm);
            }

            long lenMs = count * 1000L / this.fps;
            out.events.removeIf(ev -> ev.ms() >= lenMs);
            return out;
        } else {
            return null;
        }
    }

    public static int[] apply(int[] src, Filter filter, BufferedImage caption) {
        return apply(src, filter, caption, 144, 256);
    }

    public static int[] apply(int[] src, Filter filter, BufferedImage caption, int w, int h) {
        int[] px = new int[src.length];
        filterInto(src, px, filter);
        if (caption != null) {
            blend(px, captionPixels(caption, w, h));
        }

        return px;
    }

    private static synchronized int[] captionPixels(BufferedImage caption, int w, int h) {
        if (caption != capFor || capPixels == null || capPixels.length != w * h) {
            capFor = caption;
            capPixels = caption.getWidth() == w && caption.getHeight() == h ? caption.getRGB(0, 0, w, h, null, 0, w) : new int[w * h];
        }

        return capPixels;
    }

    public static void blend(int[] px, int[] cap) {
        for (int i = 0; i < px.length; i++) {
            int c = cap[i];
            int a = c >>> 24;
            if (a != 0) {
                int d = px[i];
                if (a == 255) {
                    px[i] = 0xFF000000 | c;
                } else {
                    int na = 255 - a;
                    int r = ((c >> 16 & 0xFF) * a + (d >> 16 & 0xFF) * na + 127) / 255;
                    int g = ((c >> 8 & 0xFF) * a + (d >> 8 & 0xFF) * na + 127) / 255;
                    int b = ((c & 0xFF) * a + (d & 0xFF) * na + 127) / 255;
                    px[i] = 0xFF000000 | r << 16 | g << 8 | b;
                }
            }
        }
    }

    public static void filterInto(int[] src, int[] px, Filter filter) {
        if (filter == Filter.NONE) {
            System.arraycopy(src, 0, px, 0, Math.min(src.length, px.length));
        } else {
            int n = Math.min(src.length, px.length);

            for (int i = 0; i < n; i++) {
                int c = src[i];
                int r = c >> 16 & 0xFF;
                int g = c >> 8 & 0xFF;
                int b = c & 0xFF;
                switch (filter) {
                    case WARM:
                        r = Math.min(255, r + 22);
                        b = Math.max(0, b - 18);
                        break;
                    case COOL:
                        r = Math.max(0, r - 18);
                        b = Math.min(255, b + 24);
                        break;
                    case MONO:
                        r = g = b = r * 77 + g * 151 + b * 28 >> 8;
                        break;
                    case VIVID: {
                        int l = r * 77 + g * 151 + b * 28 >> 8;
                        r = clamp(l + (r - l) * 16 / 10);
                        g = clamp(l + (g - l) * 16 / 10);
                        b = clamp(l + (b - l) * 16 / 10);
                        break;
                    }
                    case NIGHT: {
                        int l = r * 77 + g * 151 + b * 28 >> 8;
                        r = l / 4;
                        g = Math.min(255, l * 5 / 4);
                        b = l / 3;
                    }
                }

                px[i] = 0xFF000000 | r << 16 | g << 8 | b;
            }
        }
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    public static BufferedImage captionLayer(String text) {
        return captionLayer(text, 144, 256);
    }

    public static BufferedImage captionLayer(String text, int w, int h) {
        float k = w / 144.0F;
        BufferedImage img = new BufferedImage(w, h, 2);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font("SansSerif", 1, Math.round(14.0F * k)));
        FontMetrics fm = g.getFontMetrics();
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();

        for (String word : text.strip().split("\\s+")) {
            String tryLine = line.isEmpty() ? word : line + " " + word;
            if (fm.stringWidth(tryLine) > w - Math.round(12.0F * k) && !line.isEmpty()) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(tryLine);
            }
        }

        if (!line.isEmpty()) {
            lines.add(line.toString());
        }

        if (lines.size() > 4) {
            lines = lines.subList(0, 4);
        }

        int y = h * 2 / 3 - lines.size() * fm.getHeight() / 2 + fm.getAscent();
        int o = Math.max(1, Math.round(k));

        for (String l : lines) {
            int x = (w - fm.stringWidth(l)) / 2;
            g.setColor(new Color(0, 0, 0, 200));

            for (int dx = -o; dx <= o; dx += o) {
                for (int dy = -o; dy <= o; dy += o) {
                    if (dx != 0 || dy != 0) {
                        g.drawString(l, x + dx, y + dy);
                    }
                }
            }

            g.setColor(Color.WHITE);
            g.drawString(l, x, y);
            y += fm.getHeight();
        }

        g.dispose();
        return img;
    }

    public static byte[] toMp4(List<int[]> frames) throws Exception {
        Path tmp = Files.createTempFile("thephonemod-mine", ".mp4");

        try {
            AWTSequenceEncoder enc = AWTSequenceEncoder.createSequenceEncoder(tmp.toFile(), 12);
            BufferedImage img = new BufferedImage(144, 256, 5);

            for (int[] f : frames) {
                img.setRGB(0, 0, 144, 256, f, 0, 144);
                enc.encodeImage(img);
            }

            enc.finish();
            return Files.readAllBytes(tmp);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    public static byte[] jpeg(int[] frame) throws Exception {
        BufferedImage img = new BufferedImage(144, 256, 1);
        img.setRGB(0, 0, 144, 256, frame, 0, 144);
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        ImageIO.write(img, "jpg", b);
        return b.toByteArray();
    }

    public record Edit(int start, int end, float speed, Filter filter, boolean reverse, String caption) {
        public static Edit of(Clip c) {
            return new Edit(0, c.frames.size(), 1.0F, Filter.NONE, false, "");
        }
    }

    public enum Filter {
        NONE("Normal"),
        WARM("Warm"),
        COOL("Cool"),
        MONO("Mono"),
        VIVID("Vivid"),
        NIGHT("Night");

        public final String label;

        Filter(String label) {
            this.label = label;
        }
    }

    public interface Reader {
        int[] read(int frame);
    }

    public record Spec(int w, int h, int fps, int maxSeconds, int maxBytes) {
        public int maxFrames() {
            return this.fps * this.maxSeconds;
        }

        public boolean big() {
            return this.w > 144;
        }
    }
}
