package dev.thephonemod.video;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

public final class FrameStore extends AbstractList<int[]> {
    private static final float QUALITY = 0.88F;
    private static final int CACHE = 8;
    private static final int AHEAD = 3;
    private static final ExecutorService ahead = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod video frames");
        t.setDaemon(true);
        return t;
    });
    public final int w;
    public final int h;
    private final boolean raw;
    private final List<Object> items = new ArrayList<>();
    private final Map<Integer, int[]> cache = new LinkedHashMap<Integer, int[]>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Entry<Integer, int[]> e) {
            return this.size() > 8;
        }
    };
    private final Set<Integer> wanted = ConcurrentHashMap.newKeySet();
    private long bytes;
    private static final ExecutorService encoders = Executors.newFixedThreadPool(Mp4.threads(), r -> {
        Thread t = new Thread(r, "The Phone Mod video jpeg");
        t.setDaemon(true);
        t.setPriority(Math.max(1, 3));
        return t;
    });

    public FrameStore(int w, int h) {
        this.w = w;
        this.h = h;
        this.raw = w * h <= 36864;
    }

    public boolean compressed() {
        return !this.raw;
    }

    @Override
    public synchronized int size() {
        return this.items.size();
    }

    public boolean add(int[] px) {
        if (px.length != this.w * this.h) {
            throw new IllegalArgumentException("frame size");
        }

        Object item = this.raw ? px : encode(px, this.w, this.h);
        synchronized (this) {
            this.items.add(item);
            this.bytes = this.bytes + (this.raw ? px.length * 4L : ((byte[])item).length);
            return true;
        }
    }

    public void addAll(List<int[]> batch, List<Integer> repeats) throws Exception {
        Object[] enc = new Object[batch.size()];
        if (this.raw) {
            for (int i = 0; i < enc.length; i++) {
                enc[i] = batch.get(i);
            }
        } else {
            List<Future<byte[]>> fs = new ArrayList<>();

            for (int[] px : batch) {
                fs.add(encoders.submit(() -> encode(px, this.w, this.h)));
            }

            for (int i = 0; i < enc.length; i++) {
                enc[i] = fs.get(i).get();
            }
        }

        synchronized (this) {
            for (int i = 0; i < enc.length; i++) {
                if (batch.get(i).length != this.w * this.h) {
                    throw new IllegalArgumentException("frame size");
                }

                this.items.add(enc[i]);
                this.bytes = this.bytes + (this.raw ? this.w * this.h * 4L : ((byte[])enc[i]).length);

                for (int k = 0; k < repeats.get(i); k++) {
                    this.items.add(enc[i]);
                }
            }
        }
    }

    public synchronized void repeatLast() {
        if (!this.items.isEmpty()) {
            this.items.add(this.items.get(this.items.size() - 1));
        }
    }

    public synchronized void repeat(int index) {
        this.items.add(this.items.get(index));
    }

    public synchronized long bytes() {
        return this.bytes;
    }

    public int[] get(int i) {
        Object item;
        synchronized (this) {
            item = this.items.get(i);
            if (this.raw) {
                return (int[])item;
            }

            int[] c = this.cache.get(i);
            if (c != null) {
                return c;
            }
        }

        int[] px = decode((byte[])item, this.w, this.h);
        synchronized (this) {
            this.cache.put(i, px);
            return px;
        }
    }

    public int[] peek(int i) {
        int n;
        int[] hit;
        synchronized (this) {
            n = this.items.size();
            if (i < 0 || i >= n) {
                return null;
            }

            if (this.raw) {
                return (int[])this.items.get(i);
            }

            hit = this.cache.get(i);
        }

        for (int k = 0; k <= 3; k++) {
            int at = (i + k) % n;
            boolean have;
            synchronized (this) {
                have = this.cache.containsKey(at);
            }

            if (!have && this.wanted.add(at)) {
                ahead.execute(() -> {
                    try {
                        this.get(at);
                    } catch (RuntimeException ignored) {
                    } finally {
                        this.wanted.remove(at);
                    }
                });
            }
        }

        return hit;
    }

    private synchronized Object item(int i) {
        return this.items.get(i);
    }

    public Clip.Reader reader() {
        return this.raw ? i -> (int[])this.item(i) : new Clip.Reader() {
            final BufferedImage img = new BufferedImage(FrameStore.this.w, FrameStore.this.h, 5);
            final int[] out = new int[FrameStore.this.w * FrameStore.this.h];
            ImageReader reader;
            boolean slow;

            @Override
            public int[] read(int i) {
                byte[] jpeg = (byte[])FrameStore.this.item(i);
                if (!this.slow) {
                    try {
                        if (this.reader == null) {
                            this.reader = ImageIO.getImageReadersByFormatName("jpeg").next();
                        }

                        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(jpeg))) {
                            this.reader.setInput(in, true, true);
                            ImageReadParam p = this.reader.getDefaultReadParam();
                            p.setDestination(this.img);
                            this.reader.read(0, p);
                        }

                        byte[] d = ((DataBufferByte)this.img.getRaster().getDataBuffer()).getData();
                        int k = 0;

                        for (int o = 0; k < this.out.length; o += 3) {
                            this.out[k] = 0xFF000000 | (d[o + 2] & 255) << 16 | (d[o + 1] & 255) << 8 | d[o] & 255;
                            k++;
                        }

                        return this.out;
                    } catch (Exception e) {
                        this.slow = true;
                    }
                }

                int[] px = FrameStore.decode(jpeg, FrameStore.this.w, FrameStore.this.h);
                System.arraycopy(px, 0, this.out, 0, this.out.length);
                return this.out;
            }
        };
    }

    public static byte[] encode(int[] px, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, 1);
        img.setRGB(0, 0, w, h, px, 0, w);
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        ByteArrayOutputStream b = new ByteArrayOutputStream(32768);

        try (ImageOutputStream out = ImageIO.createImageOutputStream(b)) {
            writer.setOutput(out);
            ImageWriteParam p = writer.getDefaultWriteParam();
            p.setCompressionMode(2);
            p.setCompressionQuality(0.88F);
            writer.write(null, new IIOImage(img, null, null), p);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } finally {
            writer.dispose();
        }

        return b.toByteArray();
    }

    public static int[] decode(byte[] jpeg, int w, int h) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(jpeg));
            return img.getWidth() == w && img.getHeight() == h ? img.getRGB(0, 0, w, h, null, 0, w) : Clip.fit(img, w, h);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
