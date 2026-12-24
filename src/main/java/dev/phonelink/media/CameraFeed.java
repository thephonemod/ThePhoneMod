package dev.phonelink.media;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.phonelink.PhoneLink;
import dev.phonelink.compat.Gpu;
import java.util.ArrayDeque;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

public final class CameraFeed {
    private static final int MAX_IN_FLIGHT = 3;
    private static final ArrayDeque<Gpu.Pixels> buffers = new ArrayDeque<>();
    private static final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod camera");
        t.setDaemon(true);
        return t;
    });
    private static final int[] RECIPROCALS = new int[17];
    private static long bufferSize;
    private static volatile int inFlight;
    private static volatile int scaling;
    private static volatile long epoch;
    private static long lastGrab;
    private static int counted;
    private static long countStart;
    private static volatile int fps;
    private static boolean broken;

    static {
        for (int n = 1; n < RECIPROCALS.length; n++) {
            RECIPROCALS[n] = (65536 + n - 1) / n;
        }
    }

    private CameraFeed() {
    }

    public record Sink(int width, int height, Consumer<int[]> to) {
    }

    public static void flush() {
        epoch++;
    }

    public static int fps() {
        return System.nanoTime() - countStart > 2_000_000_000L ? 0 : fps;
    }

    public static boolean busy() {
        if (inFlight > 0 && System.currentTimeMillis() - lastGrab > 1500L) {
            inFlight = 0;
            epoch++;
        }

        return broken || inFlight >= MAX_IN_FLIGHT || scaling >= 2;
    }

    public static boolean broken() {
        return broken;
    }

    public static void rest() {
        if (inFlight == 0 && !buffers.isEmpty()) {
            for (Gpu.Pixels b : buffers) {
                b.close();
            }

            buffers.clear();
        }
    }

    public static void grab(RenderTarget target, float aspect, float zoom, List<Sink> sinks) {
        if (target.getColorTexture() == null || sinks.isEmpty()) {
            return;
        }

        if (!Gpu.readable(target)) {
            broken = true;
            PhoneLink.LOG.warn("The Phone Mod: the live camera can't read this screen format ({})", target.getColorTexture().getFormat());
            return;
        }

        int sw = target.width;
        int sh = target.height;
        int cw = Math.min(sw, Math.round(sh * aspect));
        int ch = Math.min(sh, Math.round(cw / aspect));
        cw = Math.round(cw / Math.max(1.0F, zoom));
        ch = Math.round(ch / Math.max(1.0F, zoom));
        if (cw < 8 || ch < 8) {
            return;
        }

        int w = cw;
        int h = ch;
        Gpu.Pixels buf = buffer(Gpu.room(target, (long)w * h * 4L));
        if (buf == null) {
            return;
        }

        long e = epoch;
        inFlight++;
        lastGrab = System.currentTimeMillis();

        try {
            buf.copy(target, 0L, (sw - w) / 2, (sh - h) / 2, w, h, () -> {
                inFlight = Math.max(0, inFlight - 1);

                try {
                    if (e == epoch && !buf.closed()) {
                        int[] px = buf.read(w * h);
                        scaling++;
                        worker.execute(() -> deliver(px, w, h, sinks, e));
                    }
                } catch (Throwable t) {
                    PhoneLink.LOG.debug("The Phone Mod: a camera frame couldn't be read", t);
                } finally {
                    release(buf);
                }
            });
        } catch (Throwable t) {
            inFlight = Math.max(0, inFlight - 1);
            release(buf);
            broken = true;
            PhoneLink.LOG.warn("The Phone Mod: the live camera stopped working", t);
        }
    }

    private static void deliver(int[] px, int w, int h, List<Sink> sinks, long e) {
        try {
            for (Sink s : sinks) {
                if (e != epoch) {
                    return;
                }

                s.to.accept(scale(px, w, h, s.width, s.height));
            }

            long now = System.nanoTime();
            counted++;
            if (now - countStart >= 1_000_000_000L) {
                fps = counted;
                counted = 0;
                countStart = now;
            }
        } catch (Throwable t) {
            PhoneLink.LOG.debug("The Phone Mod: a camera frame couldn't be used", t);
        } finally {
            Minecraft.getInstance().execute(() -> scaling = Math.max(0, scaling - 1));
        }
    }

    private static Gpu.Pixels buffer(long size) {
        if (size != bufferSize) {
            for (Gpu.Pixels b : buffers) {
                b.close();
            }

            buffers.clear();
            bufferSize = size;
        }

        Gpu.Pixels b = buffers.pollFirst();
        if (b != null && !b.closed()) {
            return b;
        }

        try {
            return new Gpu.Pixels("The Phone Mod camera", size);
        } catch (Throwable t) {
            return null;
        }
    }

    private static void release(Gpu.Pixels b) {
        if (!b.closed()) {
            if (b.size() == bufferSize && buffers.size() < MAX_IN_FLIGHT) {
                buffers.addLast(b);
            } else {
                b.close();
            }
        }
    }

    // 4x4 box filter. Input is ABGR, bottom row first.
    static int[] scale(int[] src, int sw, int sh, int ow, int oh) {
        int[] out = new int[ow * oh];
        int[] columns = new int[ow * 4];
        int[] widths = new int[ow];

        for (int x = 0; x < ow; x++) {
            int start = (int)((long)x * sw / ow);
            int span = Math.max(1, (int)((long)(x + 1) * sw / ow) - start);
            int count = widths[x] = Math.min(4, span);

            for (int i = 0; i < count; i++) {
                columns[x * 4 + i] = start + (2 * i + 1) * span / (2 * count);
            }
        }

        int[] rows = new int[4];

        for (int y = 0; y < oh; y++) {
            int start = (int)((long)y * sh / oh);
            int span = Math.max(1, (int)((long)(y + 1) * sh / oh) - start);
            int height = Math.min(4, span);

            for (int i = 0; i < height; i++) {
                rows[i] = (sh - 1 - start - (2 * i + 1) * span / (2 * height)) * sw;
            }

            int offset = y * ow;

            for (int x = 0; x < ow; x++) {
                int column = x * 4;
                int width = widths[x];
                int redBlue = 0;
                int green = 0;

                for (int sy = 0; sy < height; sy++) {
                    int row = rows[sy];

                    for (int sx = 0; sx < width; sx++) {
                        int c = src[row + columns[column + sx]];
                        redBlue += c & 0x00FF00FF;
                        green += c >>> 8 & 0xFF;
                    }
                }

                int reciprocal = RECIPROCALS[height * width];
                int r = (redBlue & 0xFFFF) * reciprocal >>> 16;
                int g = green * reciprocal >>> 16;
                int b = (redBlue >>> 16) * reciprocal >>> 16;
                out[offset + x] = 0xFF000000 | r << 16 | g << 8 | b;
            }
        }

        return out;
    }
}
