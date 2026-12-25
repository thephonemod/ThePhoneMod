package dev.thephonemod.video;

import dev.thephonemod.proto.Mp4Check;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.jcodec.api.FrameGrab;
import org.jcodec.codecs.h264.H264Encoder;
import org.jcodec.codecs.h264.encode.RateControl;
import org.jcodec.codecs.h264.io.model.SliceType;
import org.jcodec.common.AudioFormat;
import org.jcodec.common.Codec;
import org.jcodec.common.DemuxerTrack;
import org.jcodec.common.DemuxerTrackMeta;
import org.jcodec.common.MuxerTrack;
import org.jcodec.common.VideoCodecMeta;
import org.jcodec.common.VideoEncoder.EncodedFrame;
import org.jcodec.common.io.ByteBufferSeekableByteChannel;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.common.io.SeekableByteChannel;
import org.jcodec.common.model.ColorSpace;
import org.jcodec.common.model.Packet;
import org.jcodec.common.model.Picture;
import org.jcodec.common.model.Size;
import org.jcodec.common.model.Packet.FrameType;
import org.jcodec.containers.mp4.demuxer.MP4Demuxer;
import org.jcodec.containers.mp4.muxer.MP4Muxer;
import org.jcodec.containers.mp4.muxer.PCMMP4MuxerTrack;
import org.jcodec.scale.AWTUtil;

public final class Mp4 {
    private static final byte[] SOUND_MAGIC = new byte[]{80, 76, 115, 111, 117, 110, 100, 49};
    public static volatile int lastQpMin;
    public static volatile int lastQpMax;
    public static volatile int lastPasses;
    public static volatile int lastThreads;
    private static final int SEGMENT = 100;
    private static final int KEY_INTERVAL = 50;

    private Mp4() {
    }

    public static int threads() {
        return Math.max(1, Math.min(6, Runtime.getRuntime().availableProcessors() - 2));
    }

    public static byte[] encode(List<int[]> frames, int qp, int every, short[] pcm) throws Exception {
        return encode(frames, 144, 256, 12, qp, every, pcm, null);
    }

    public static byte[] encode(List<int[]> frames, int w, int h, int fps, int qp, int every, short[] pcm, Progress progress) throws Exception {
        return encode(new Clip(frames, w, h, fps), qp, every, pcm, progress);
    }

    public static byte[] encode(Clip c, int qp, int every, short[] pcm, Progress progress) throws Exception {
        RcFactory f = qp <= 0 ? null : (n, q) -> new FixedQp(qp);
        return mux(c, every, segments(c, every, f, progress, 0, 1), pcm);
    }

    public static byte[] encodeTarget(List<int[]> frames, int w, int h, int fps, int maxBytes, Progress progress) throws Exception {
        return encodeTarget(new Clip(frames, w, h, fps), maxBytes, progress);
    }

    public static byte[] encodeTarget(Clip c, int maxBytes, Progress progress) throws Exception {
        int n = c.frames.size();
        long budget = (long)(maxBytes * 0.96) - 24000L - n * 16L;
        int[] offsets = new int[]{0, 4, 9};
        byte[] best = null;

        for (int pass = 0; pass < offsets.length; pass++) {
            long b = Math.max(budget, n * 200L);
            int off = offsets[pass];
            lastQpMin = 99;
            lastQpMax = 0;
            RcFactory f = (segFrames, startQp) -> new Target(b * segFrames / Math.max(1, n), segFrames, off, startQp);
            byte[] mp4 = mux(c, 1, segments(c, 1, f, progress, pass, pass == 0 ? 1 : offsets.length), null);
            lastPasses = pass + 1;
            if (best == null || mp4.length < best.length) {
                best = mp4;
            }

            if (mp4.length <= maxBytes) {
                return mp4;
            }

            budget = (long)((double)(budget * maxBytes) / mp4.length * 0.95);
        }

        throw new IOException("video too detailed (" + best.length / 1024 + " KB)");
    }

    private static Encoded[] segments(Clip c, int every, RcFactory rcs, Progress progress, int pass, int passes) throws Exception {
        int step = Math.max(1, every);
        int count = (c.frames.size() + step - 1) / step;
        if (count == 0) {
            throw new IOException("no frames");
        }

        Encoded[] out = new Encoded[count];
        int segs = (count + 100 - 1) / 100;
        int threads = Math.min(threads(), segs);
        lastThreads = threads;
        AtomicInteger nextSeg = new AtomicInteger();
        AtomicInteger done = new AtomicInteger();
        AtomicInteger startQp = new AtomicInteger(30);
        AtomicBoolean stop = new AtomicBoolean();
        AtomicReference<Throwable> failed = new AtomicReference<>();
        Object progressLock = new Object();
        int w = c.w;
        int h = c.h;
        Runnable worker = () -> {
            try {
                Clip.Reader reader = c.reader();
                Picture yuv = Picture.create(w, h, ColorSpace.YUV420J);
                ByteBuffer buf = ByteBuffer.allocate(w * h * 3);

                int seg;
                while (!stop.get() && (seg = nextSeg.getAndIncrement()) < segs) {
                    int from = seg * 100;
                    int to = Math.min(count, from + 100);
                    RateControl rc = rcs == null ? null : rcs.make(to - from, startQp.get());
                    H264Encoder enc = rc == null ? H264Encoder.createH264Encoder() : new H264Encoder(rc);
                    enc.setKeyInterval(50);

                    for (int k = from; k < to && !stop.get(); k++) {
                        toYuv(reader.read(k * step), w, h, yuv);
                        buf.clear();
                        EncodedFrame ef = enc.encodeFrame(yuv, buf);
                        ByteBuffer d = ef.getData();
                        byte[] bytes = new byte[d.remaining()];
                        d.get(bytes);
                        out[k] = new Encoded(bytes, ef.isKeyFrame());
                        if (rc instanceof Target tx) {
                            tx.frameDone(bytes.length);
                            synchronized (progressLock) {
                                lastQpMin = Math.min(lastQpMin, tx.used);
                                lastQpMax = Math.max(lastQpMax, tx.used);
                            }
                        }

                        int n = done.incrementAndGet();
                        if (progress != null && (n % 8 == 0 || n == count)) {
                            boolean go;
                            synchronized (progressLock) {
                                int total = count * passes;
                                go = progress.step(Math.min(total, pass * count + n), total);
                            }

                            if (!go) {
                                stop.set(true);
                            }
                        }
                    }

                    if (rc instanceof Target txx && txx.done > 0) {
                        startQp.set(Math.round((float)txx.qpSum / txx.done));
                    }
                }
            } catch (Throwable e) {
                failed.compareAndSet(null, e);
                stop.set(true);
            }
        };
        List<Thread> pool = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            Thread t = new Thread(worker, "The Phone Mod video encode " + (i + 1));
            t.setDaemon(true);
            t.setPriority(Math.max(1, 3));
            pool.add(t);
            t.start();
        }

        try {
            for (Thread t : pool) {
                t.join();
            }
        } catch (InterruptedException e) {
            stop.set(true);
            throw e;
        }

        if (failed.get() != null) {
            throw new IOException("couldn't encode the video", failed.get());
        } else if (stop.get()) {
            throw new Cancelled();
        } else {
            return out;
        }
    }

    static void toYuv(int[] px, int w, int h, Picture pic) {
        byte[] yp = pic.getPlaneData(0);
        byte[] up = pic.getPlaneData(1);
        byte[] vp = pic.getPlaneData(2);
        int cw = w >> 1;

        for (int y = 0; y < h >> 1; y++) {
            int r0 = 2 * y * w;
            int r1 = r0 + w;

            for (int x = 0; x < cw; x++) {
                int us = 0;
                int vs = 0;

                for (int k = 0; k < 4; k++) {
                    int at = (k < 2 ? r0 : r1) + 2 * x + (k & 1);
                    int c = px[at];
                    int r = c >> 16 & 0xFF;
                    int g = c >> 8 & 0xFF;
                    int b = c & 0xFF;
                    int yy = 77 * r + 150 * g + 15 * b + 128 >> 8;
                    yp[at] = (byte)Math.max(-128, Math.min(127, yy - 128));
                    us += Math.max(-128, Math.min(127, -43 * r - 85 * g + 128 * b + 128 >> 8));
                    vs += Math.max(-128, Math.min(127, 128 * r - 107 * g - 21 * b + 128 >> 8));
                }

                up[y * cw + x] = (byte)(us + 2 >> 2);
                vp[y * cw + x] = (byte)(vs + 2 >> 2);
            }
        }
    }

    private static byte[] mux(Clip c, int every, Encoded[] frames, short[] pcm) throws Exception {
        Path tmp = Files.createTempFile("thephonemod-video", ".mp4");

        try {
            try (SeekableByteChannel ch = NIOUtils.writableChannel(tmp.toFile())) {
                MP4Muxer mux = MP4Muxer.createMP4MuxerToChannel(ch);
                int outFps = Math.max(1, c.fps / Math.max(1, every));
                MuxerTrack video = mux.addVideoTrack(Codec.H264, VideoCodecMeta.createSimpleVideoCodecMeta(new Size(c.w, c.h), ColorSpace.YUV420J));

                for (int n = 0; n < frames.length; n++) {
                    Encoded e = frames[n];
                    video.addFrame(Packet.createPacket(ByteBuffer.wrap(e.data()), n, outFps, 1L, n, e.key() ? FrameType.KEY : FrameType.INTER, null));
                }

                addPcm(mux, pcm);
                mux.finish();
            }

            return Files.readAllBytes(tmp);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static void addPcm(MP4Muxer mux, short[] pcm) throws IOException {
        if (pcm != null && pcm.length != 0) {
            PCMMP4MuxerTrack audio = mux.addPCMAudioTrack(AudioFormat.MONO_S16_LE(48000));
            ByteBuffer b = ByteBuffer.allocate(pcm.length * 2).order(ByteOrder.LITTLE_ENDIAN);

            for (short sm : pcm) {
                b.putShort(sm);
            }

            b.flip();
            audio.addSamples(b);
        }
    }

    public static byte[] remuxWithPcm(byte[] mp4, short[] pcm) throws Exception {
        MP4Demuxer d = MP4Demuxer.createMP4Demuxer(new ByteBufferSeekableByteChannel(ByteBuffer.wrap(mp4), mp4.length));
        DemuxerTrack track = d.getVideoTrack();
        if (track == null) {
            throw new IOException("no video track");
        }

        VideoCodecMeta vm = track.getMeta() == null ? null : track.getMeta().getVideoCodecMeta();
        if (vm != null && vm.getSize() != null) {
            Path tmp = Files.createTempFile("thephonemod-video", ".mp4");

            try {
                try (SeekableByteChannel ch = NIOUtils.writableChannel(tmp.toFile())) {
                    MP4Muxer mux = MP4Muxer.createMP4MuxerToChannel(ch);
                    MuxerTrack video = mux.addVideoTrack(Codec.H264, VideoCodecMeta.createSimpleVideoCodecMeta(vm.getSize(), ColorSpace.YUV420J));
                    int n = 0;

                    Packet p;
                    while ((p = track.nextFrame()) != null) {
                        ByteBuffer data = ByteBuffer.allocate(p.getData().remaining());
                        data.put(p.getData().duplicate());
                        data.flip();
                        video.addFrame(Packet.createPacket(data, p.getPts(), p.getTimescale(), p.getDuration(), n++, p.getFrameType(), null));
                    }

                    if (n == 0) {
                        throw new IOException("no frames");
                    }

                    addPcm(mux, pcm);
                    mux.finish();
                }

                return Files.readAllBytes(tmp);
            } finally {
                Files.deleteIfExists(tmp);
            }
        } else {
            throw new IOException("unknown video size");
        }
    }

    public static byte[] withPcm(List<int[]> frames, short[] pcm) throws Exception {
        return encode(frames, 0, 1, pcm);
    }

    public static byte[] withPcm(Clip c, short[] pcm, Progress progress) throws Exception {
        return encode(c, 26, 1, pcm, progress);
    }

    public static ChatVideo forChat(Clip clip, Sound sound, int maxBytes) throws Exception {
        Clip small = clip.withSound(sound).toSpec(Clip.SMALL);
        Sound snd = small.sound;
        if (snd != null && snd.trackSeconds() > small.seconds() + 0.05) {
            snd = snd.edit(0, small.frames.size(), 1.0F, false, small.fps);
        }

        Clip.Reader r = small.reader();
        List<int[]> frames = new ArrayList<>(small.frames.size());

        for (int i = 0; i < small.frames.size(); i++) {
            frames.add((int[])r.read(i).clone());
        }

        return forChat(frames, snd, maxBytes);
    }

    public static ChatVideo forChat(List<int[]> frames, Sound sound, int maxBytes) throws Exception {
        if (frames.isEmpty()) {
            throw new IOException("no frames");
        }

        byte[] soundBox = soundBox(sound, maxBytes / 4);
        int budget = maxBytes - soundBox.length;
        int[][] tries = new int[][]{{0, 1}, {32, 1}, {38, 1}, {44, 1}, {44, 2}, {50, 2}};
        byte[] best = null;
        int[] used = null;

        for (int[] t : tries) {
            byte[] mp4 = encode(frames, t[0], t[1], null);
            if (best == null || mp4.length < best.length) {
                best = mp4;
                used = t;
            }

            if (mp4.length <= budget) {
                return new ChatVideo(join(mp4, soundBox), frames.size() / 12.0F, false, soundBox.length > 0);
            }
        }

        List<int[]> keep = frames;

        for (int round = 0; round < 6; round++) {
            int n = Math.max(6, (int)(keep.size() * ((double)budget / best.length) * 0.92));
            if (n >= keep.size()) {
                n = keep.size() - 6;
            }

            if (n < 6) {
                break;
            }

            keep = new ArrayList<>(keep.subList(0, n));
            Sound cut = sound == null ? null : sound.edit(0, n, 1.0F, false);
            soundBox = soundBox(cut, maxBytes / 4);
            budget = maxBytes - soundBox.length;
            best = encode(keep, used[0], used[1], null);
            if (best.length <= budget) {
                return new ChatVideo(join(best, soundBox), keep.size() / 12.0F, true, soundBox.length > 0);
            }
        }

        throw new IOException("video too detailed to send");
    }

    private static byte[] join(byte[] a, byte[] b) {
        if (b.length == 0) {
            return a;
        }

        byte[] out = new byte[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    static byte[] soundBox(Sound s, int limit) throws IOException {
        if (s != null && !s.empty()) {
            int max = Math.min(250000, limit);
            byte[] enc = s.encodeFitting(max);
            if (enc.length > max) {
                return new byte[0];
            }

            ByteArrayOutputStream b = new ByteArrayOutputStream(enc.length + 16);
            DataOutputStream o = new DataOutputStream(b);
            o.writeInt(8 + SOUND_MAGIC.length + enc.length);
            o.writeBytes("free");
            o.write(SOUND_MAGIC);
            o.write(enc);
            o.flush();
            return b.toByteArray();
        } else {
            return new byte[0];
        }
    }

    public static Sound soundOf(byte[] mp4) {
        try {
            int at = 0;

            while (at + 8 <= mp4.length) {
                long size = ByteBuffer.wrap(mp4, at, 4).getInt() & 4294967295L;
                String type = new String(mp4, at + 4, 4, StandardCharsets.ISO_8859_1);
                int header = 8;
                if (size == 1L) {
                    if (at + 16 > mp4.length) {
                        return null;
                    }

                    size = ByteBuffer.wrap(mp4, at + 8, 8).getLong();
                    header = 16;
                } else if (size == 0L) {
                    size = mp4.length - at;
                }

                if (size < header || at + size > mp4.length) {
                    return null;
                }

                if (type.equals("free") && header == 8 && size >= 8 + SOUND_MAGIC.length) {
                    boolean ours = true;

                    for (int i = 0; i < SOUND_MAGIC.length; i++) {
                        ours &= mp4[at + 8 + i] == SOUND_MAGIC[i];
                    }

                    if (ours) {
                        int from = at + 8 + SOUND_MAGIC.length;
                        byte[] snd = Arrays.copyOfRange(mp4, from, (int)(at + size));
                        return Sound.decode(snd, true);
                    }
                }

                at += (int)size;
            }

            return null;
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean looksLikeMp4(byte[] b) {
        return b != null && b.length > 12 && b[4] == 102 && b[5] == 116 && b[6] == 121 && b[7] == 112;
    }

    public static Clip decodeChecked(byte[] mp4) throws Exception {
        if (!looksLikeMp4(mp4)) {
            throw new IOException("not an MP4");
        }

        String bad = Mp4Check.problem(mp4, 720, 1280);
        if (bad != null) {
            throw new IOException(bad);
        }

        MP4Demuxer d = MP4Demuxer.createMP4Demuxer(new ByteBufferSeekableByteChannel(ByteBuffer.wrap(mp4), mp4.length));
        if (d.getVideoTrack() == null) {
            throw new IOException("no video track");
        }

        DemuxerTrackMeta meta = d.getVideoTrack().getMeta();
        VideoCodecMeta vm = meta == null ? null : meta.getVideoCodecMeta();
        if (vm == null || vm.getSize() == null || vm.getSize().getWidth() <= 720 && vm.getSize().getHeight() <= 1280) {
            if (meta != null && meta.getTotalFrames() > 2400) {
                throw new IOException("video too long");
            } else {
                return Clip.fromBytes(mp4);
            }
        } else {
            throw new IOException("video too large");
        }
    }

    public static int[] firstFrame(byte[] mp4) throws Exception {
        if (!looksLikeMp4(mp4)) {
            throw new IOException("not an MP4");
        }

        String bad = Mp4Check.problem(mp4, 720, 1280);
        if (bad != null) {
            throw new IOException(bad);
        }

        FrameGrab grab = FrameGrab.createFrameGrab(new ByteBufferSeekableByteChannel(ByteBuffer.wrap(mp4), mp4.length));
        DemuxerTrackMeta meta = grab.getVideoTrack().getMeta();
        VideoCodecMeta vm = meta == null ? null : meta.getVideoCodecMeta();
        if (vm == null || vm.getSize() == null || vm.getSize().getWidth() <= 720 && vm.getSize().getHeight() <= 1280) {
            Picture p = grab.getNativeFrame();
            if (p == null) {
                throw new IOException("no frames");
            } else {
                return Clip.fit(AWTUtil.toBufferedImage(p));
            }
        } else {
            throw new IOException("video too large");
        }
    }

    public static final class Cancelled extends IOException {
        public Cancelled() {
            super("cancelled");
        }
    }

    public record ChatVideo(byte[] bytes, float seconds, boolean shortened, boolean hasSound) {
    }

    private record Encoded(byte[] data, boolean key) {
    }

    private static final class FixedQp implements RateControl {
        final int qp;

        FixedQp(int qp) {
            this.qp = qp;
        }

        @Override
        public int startPicture(Size sz, int maxSize, SliceType type) {
            return type == SliceType.I ? Math.max(10, this.qp - 2) : this.qp;
        }

        @Override
        public int initialQpDelta() {
            return 0;
        }

        @Override
        public int accept(int bits) {
            return 0;
        }
    }

    public interface Progress {
        boolean step(int done, int total);
    }

    private interface RcFactory {
        RateControl make(int width, int height);
    }

    private static final class Target implements RateControl {
        final long budget;
        final int frames;
        final int offset;
        long spent;
        int done;
        int qp;
        int used;
        int qpSum;
        double complexity = -1.0;

        Target(long budget, int frames, int offset, int startQp) {
            this.budget = budget;
            this.frames = frames;
            this.offset = offset;
            this.qp = startQp;
        }

        @Override
        public int startPicture(Size sz, int maxSize, SliceType type) {
            if (this.complexity > 0.0) {
                double left = Math.max((double)this.budget / this.frames * 0.2, (double)(this.budget - this.spent) / Math.max(1, this.frames - this.done));
                int want = (int)Math.round(30.0 + 6.0 * Math.log(this.complexity / left) / Math.log(2.0));
                this.qp = Math.max(18, Math.min(50, Math.max(this.qp - 2, Math.min(this.qp + 2, want))));
            }

            int q = Math.max(12, Math.min(51, this.qp + this.offset));
            this.used = type == SliceType.I ? Math.max(10, q - 2) : q;
            return this.used;
        }

        void frameDone(int bytes) {
            this.spent += bytes;
            this.done++;
            this.qpSum = this.qpSum + this.qp;
            double c = bytes * Math.pow(2.0, (this.used - 30) / 6.0);
            this.complexity = this.complexity < 0.0 ? c : this.complexity * 0.85 + c * 0.15;
        }

        @Override
        public int initialQpDelta() {
            return 0;
        }

        @Override
        public int accept(int bits) {
            return 0;
        }
    }
}
