package dev.thephonemod.video;

import dev.thephonemod.proto.Mp4Check;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import org.jcodec.api.FrameGrab;
import org.jcodec.common.DemuxerTrackMeta;
import org.jcodec.common.VideoCodecMeta;
import org.jcodec.common.io.ByteBufferSeekableByteChannel;
import org.jcodec.common.model.Picture;
import org.jcodec.containers.mp4.demuxer.MP4Demuxer;
import org.jcodec.scale.AWTUtil;

public final class VideoStream {
    private static final int AHEAD = 8;
    public final byte[] mp4;
    public final int w;
    public final int h;
    public final int fps;
    public volatile int count;
    public volatile boolean failed;
    public volatile long decoded;
    private final ArrayDeque<Frame> ready = new ArrayDeque<>();
    private volatile boolean stopped;

    private VideoStream(byte[] mp4, int w, int h, int fps, int count) {
        this.mp4 = mp4;
        this.w = w;
        this.h = h;
        this.fps = fps;
        this.count = count;
    }

    public static VideoStream open(byte[] mp4) throws IOException {
        if (!Mp4.looksLikeMp4(mp4)) {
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
        int w = vm != null && vm.getSize() != null ? vm.getSize().getWidth() : 144;
        int h = vm != null && vm.getSize() != null ? vm.getSize().getHeight() : 256;
        if (w > 0 && h > 0 && w <= 720 && h <= 1280) {
            int count = meta == null ? 0 : meta.getTotalFrames();
            double seconds = meta == null ? 0.0 : meta.getTotalDuration();
            int fps = count > 0 && seconds > 0.0 ? (int)Math.round(count / seconds) : 12;
            fps = Math.max(1, Math.min(60, fps));
            if (count > fps * 70) {
                throw new IOException("video too long");
            }

            VideoStream s = new VideoStream(mp4, w, h, fps, Math.max(0, count));
            Thread t = new Thread(s::loop, "The Phone Mod video stream");
            t.setDaemon(true);
            t.start();
            return s;
        } else {
            throw new IOException("video too large");
        }
    }

    private void loop() {
        long seq = 0L;

        try {
            while (!this.stopped) {
                FrameGrab grab = FrameGrab.createFrameGrab(new ByteBufferSeekableByteChannel(ByteBuffer.wrap(this.mp4), this.mp4.length));

                int n;
                Picture p;
                for (n = 0; !this.stopped && (this.count <= 0 || n < this.count) && (p = grab.getNativeFrame()) != null; this.decoded++) {
                    BufferedImage img = AWTUtil.toBufferedImage(p);
                    int[] px = img.getWidth() == this.w && img.getHeight() == this.h
                        ? img.getRGB(0, 0, this.w, this.h, null, 0, this.w)
                        : Clip.fit(img, this.w, this.h);
                    synchronized (this.ready) {
                        while (true) {
                            if (!this.stopped && this.ready.size() >= 8) {
                                this.ready.wait(200L);
                            } else {
                                if (this.stopped) {
                                    return;
                                }

                                this.ready.addLast(new Frame(seq++, px));
                                break;
                            }
                        }
                    }

                    n++;
                }

                if (n == 0) {
                    this.failed = true;
                    return;
                }

                if (this.count <= 0 || n < this.count) {
                    this.count = n;
                }
            }
        } catch (Throwable e) {
            this.failed = true;
        }
    }

    public Frame take(long upTo) {
        Frame got = null;
        synchronized (this.ready) {
            while (!this.ready.isEmpty() && this.ready.peekFirst().seq() <= upTo) {
                got = this.ready.pollFirst();
            }

            if (got != null) {
                this.ready.notifyAll();
            }

            return got;
        }
    }

    public boolean buffered() {
        synchronized (this.ready) {
            return !this.ready.isEmpty();
        }
    }

    public void stop() {
        this.stopped = true;
        synchronized (this.ready) {
            this.ready.clear();
            this.ready.notifyAll();
        }
    }

    public record Frame(long seq, int[] px) {
    }
}
