package dev.thephonemod.media;

import com.mojang.blaze3d.platform.NativeImage;
import dev.thephonemod.Perf;
import dev.thephonemod.compat.Compat;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Locale;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

public final class Images {
    public static final int MAX_SIDE = 8192;
    public static final long MAX_PIXELS = 40000000L;
    public static final int VIDEO_FRAME_SIDE = 1280;
    public static final int EMOJI_SIDE = 128;

    private Images() {
    }

    public static BufferedImage fromNative(NativeImage img, int maxW, int maxH) {
        int sw = img.getWidth();
        int sh = img.getHeight();
        float s = Math.min(1.0F, Math.min((float)maxW / sw, (float)maxH / sh));
        int w = Math.max(1, Math.round(sw * s));
        int h = Math.max(1, Math.round(sh * s));
        int[] px;
        if (w == sw && h == sh) {
            px = Compat.argbPixels(img);
        } else {
            try (NativeImage small = new NativeImage(w, h, false)) {
                img.resizeSubRectTo(0, 0, sw, sh, small);
                px = Compat.argbPixels(small);
            }
        }

        return fromArgb(px, w, h);
    }

    public static int[] cropScaled(NativeImage img, int outW, int outH) {
        int sw = img.getWidth();
        int sh = img.getHeight();
        float target = (float)outW / outH;
        int cw = sw;
        int ch = sh;
        if ((float)sw / sh > target) {
            cw = Math.max(1, Math.round(sh * target));
        } else {
            ch = Math.max(1, Math.round(sw / target));
        }

        int x0 = (sw - cw) / 2;
        int y0 = (sh - ch) / 2;

        try (NativeImage small = new NativeImage(outW, outH, false)) {
            img.resizeSubRectTo(x0, y0, cw, ch, small);
            return Compat.argbPixels(small);
        }
    }

    public static BufferedImage fromArgb(int[] px, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, 1);
        img.setRGB(0, 0, w, h, px, 0, w);
        return img;
    }

    public static BufferedImage scaleToFit(BufferedImage src, int maxW, int maxH) {
        float s = Math.min(1.0F, Math.min((float)maxW / src.getWidth(), (float)maxH / src.getHeight()));
        if (s >= 1.0F && src.getType() == 1) {
            return src;
        }

        int w = Math.max(1, Math.round(src.getWidth() * s));
        int h = Math.max(1, Math.round(src.getHeight() * s));
        BufferedImage out = new BufferedImage(w, h, 1);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    public static byte[] jpeg(BufferedImage img, float quality) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        try (ImageOutputStream out = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(out);
            ImageWriteParam p = writer.getDefaultWriteParam();
            p.setCompressionMode(2);
            p.setCompressionQuality(quality);
            writer.write(null, new IIOImage(img, null, null), p);
        } finally {
            writer.dispose();
        }

        return bytes.toByteArray();
    }

    public static BufferedImage decode(byte[] data) throws IOException {
        return decode(data, 8192, 8192);
    }

    public static BufferedImage decode(byte[] data, int maxW, int maxH) throws IOException {
        return safeRead(ImageIO.createImageInputStream(new ByteArrayInputStream(data)), "image", maxW, maxH);
    }

    public static BufferedImage decodeVideoFrame(byte[] data) throws IOException {
        return decode(data, 1280, 1280);
    }

    public static BufferedImage read(Path file) throws IOException {
        return read(file, 8192, 8192);
    }

    public static BufferedImage read(Path file, int maxW, int maxH) throws IOException {
        return safeRead(ImageIO.createImageInputStream(file.toFile()), file.toString(), maxW, maxH);
    }

    public static void check(byte[] data) throws IOException {
        check(data, 8192, 8192);
    }

    public static void check(byte[] data, int maxW, int maxH) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            readerFor(in, "image", maxW, maxH).dispose();
        }
    }

    private static ImageReader readerFor(ImageInputStream in, String what, int maxW, int maxH) throws IOException {
        if (in == null) {
            throw new IOException("unreadable " + what);
        }

        Iterator<ImageReader> it = ImageIO.getImageReaders(in);

        while (it.hasNext()) {
            ImageReader r = it.next();
            String fmt = r.getFormatName().toLowerCase(Locale.ROOT);
            if (fmt.equals("jpeg") || fmt.equals("png")) {
                r.setInput(in, true, true);
                int w = r.getWidth(0);
                int h = r.getHeight(0);
                if (w > 0 && h > 0 && w <= Math.min(maxW, 8192) && h <= Math.min(maxH, 8192) && (long)w * h <= 40000000L) {
                    return r;
                }

                r.dispose();
                throw new IOException(what + " is too big (" + w + "x" + h + ")");
            }

            r.dispose();
        }

        throw new IOException("unreadable " + what + " (only JPEG and PNG are allowed)");
    }

    private static BufferedImage safeRead(ImageInputStream stream, String what, int maxW, int maxH) throws IOException {
        try (ImageInputStream in = stream) {
            ImageReader r = readerFor(in, what, maxW, maxH);

            try {
                BufferedImage img = r.read(0, r.getDefaultReadParam());
                if (img == null) {
                    throw new IOException("unreadable " + what);
                } else {
                    return img;
                }
            } finally {
                r.dispose();
            }
        } catch (RuntimeException e) {
            throw new IOException("unreadable " + what, e);
        }
    }

    public static final class LiveTexture {
        public final Object id;
        private Object texture;
        private volatile LiveTexture.Frame pending;
        public int width;
        public int height;
        private final boolean smooth;
        private final boolean alpha;

        public LiveTexture(String path) {
            this(path, false);
        }

        public LiveTexture(String path, boolean smooth) {
            this(path, smooth, false);
        }

        public LiveTexture(String path, boolean smooth, boolean alpha) {
            this.id = Compat.textureId(path);
            this.smooth = smooth;
            this.alpha = alpha;
        }

        public void set(BufferedImage img) {
            int w = img.getWidth();
            int h = img.getHeight();
            this.setArgb(img.getRGB(0, 0, w, h, null, 0, w), w, h);
        }

        public void setArgb(int[] src, int w, int h) {
            int[] px = new int[src.length];

            for (int i = 0; i < px.length; i++) {
                int c = src[i];
                px[i] = (this.alpha ? c & 0xFF000000 : 0xFF000000) | (c & 0xFF) << 16 | c & 0xFF00 | c >> 16 & 0xFF;
            }

            this.pending = new LiveTexture.Frame(px, w, h);
        }

        public boolean hasImage() {
            return this.texture != null || this.pending != null;
        }

        public boolean prepare() {
            LiveTexture.Frame img = this.pending;
            if (img != null) {
                this.pending = null;
                int w = img.w();
                int h = img.h();
                if (this.texture == null || w != this.width || h != this.height) {
                    this.release();
                    this.texture = Compat.createTexture(this.id, w, h, this.smooth);
                    this.width = w;
                    this.height = h;
                }

                long t0 = System.nanoTime();
                Compat.uploadTexture(this.texture, img.abgr(), w, h);
                Perf.upload(System.nanoTime() - t0);
            }

            return this.texture != null;
        }

        public void clear() {
            this.pending = null;
            this.release();
        }

        private void release() {
            if (this.texture != null) {
                Compat.releaseTexture(this.id);
                this.texture = null;
            }
        }

        private record Frame(int[] abgr, int w, int h) {
        }
    }
}
