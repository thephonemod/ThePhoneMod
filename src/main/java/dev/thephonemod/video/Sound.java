package dev.thephonemod.video;

import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusEncoder;
import io.github.jaredmdobson.concentus.OpusException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jcodec.codecs.aac.AACDecoder;
import org.jcodec.common.AudioCodecMeta;
import org.jcodec.common.AudioFormat;
import org.jcodec.common.DemuxerTrack;
import org.jcodec.common.io.SeekableByteChannel;
import org.jcodec.common.model.AudioBuffer;
import org.jcodec.common.model.Packet;
import org.jcodec.containers.mp4.demuxer.MP4Demuxer;
import org.jcodec.containers.mp4.demuxer.PCMMP4DemuxerTrack;

public final class Sound {
    public static final int RATE = 48000;
    public static final int FRAME = 960;
    public static final int MAX_BYTES = 250000;
    public static final int MAX_EVENTS = 3000;
    public static final int MAX_BIG_BYTES = 600000;
    public short[] pcm;
    public final List<Event> events = new ArrayList<>();
    private static final int[] BITRATES = new int[]{64000, 48000, 40000, 32000, 24000, 16000, 12000};
    public static volatile int lastBitrate;

    public boolean empty() {
        return (this.pcm == null || this.pcm.length == 0) && this.events.isEmpty();
    }

    public boolean hasTrack() {
        return this.pcm != null && this.pcm.length > 0;
    }

    public Sound edit(int startFrame, int endFrame, float speed, boolean reverse) {
        return this.edit(startFrame, endFrame, speed, reverse, 12);
    }

    public Sound edit(int startFrame, int endFrame, float speed, boolean reverse, int fps) {
        Sound out = new Sound();
        int fromMs = (int)(startFrame * 1000L / fps);
        int toMs = (int)(endFrame * 1000L / fps);
        int lengthMs = Math.round((toMs - fromMs) / speed);
        if (this.hasTrack()) {
            int a = (int)Math.min(this.pcm.length, startFrame * 48000L / fps);
            int b = (int)Math.min(this.pcm.length, endFrame * 48000L / fps);
            int want = (int)Math.round(((long)endFrame - startFrame) * 48000.0 / fps / speed);
            short[] cut = Arrays.copyOfRange(this.pcm, a, Math.max(a, b));
            short[] t = speed == 1.0F ? cut : stretch(cut, speed);
            t = Arrays.copyOf(t, Math.max(0, want));
            if (reverse) {
                int i = 0;

                for (int j = t.length - 1; i < j; j--) {
                    short x = t[i];
                    t[i] = t[j];
                    t[j] = x;
                    i++;
                }
            }

            fade(t);
            out.pcm = t;
        }

        for (Event e : this.events) {
            if (e.ms() >= fromMs && e.ms() < toMs) {
                int ms = Math.round((e.ms() - fromMs) / speed);
                if (reverse) {
                    ms = Math.max(0, lengthMs - ms - 1);
                }

                out.events.add(new Event(ms, e.id(), e.source(), e.volume(), e.pitch(), e.right(), e.up(), e.forward(), e.relative()));
            }
        }

        out.events.sort((xx, y) -> Integer.compare(xx.ms(), y.ms()));
        return out;
    }

    static void fade(short[] t) {
        int n = Math.min(t.length / 2, 240);

        for (int i = 0; i < n; i++) {
            float g = (float)i / n;
            t[i] = (short)Math.round(t[i] * g);
            t[t.length - 1 - i] = (short)Math.round(t[t.length - 1 - i] * g);
        }
    }

    public static short[] stretch(short[] in, float speed) {
        int outLen = Math.round(in.length / speed);
        if (in.length >= 4096 && outLen > 0) {
            int n = 1536;
            int hs = 768;
            int tol = 384;
            float[] win = new float[1536];

            for (int i = 0; i < 1536; i++) {
                win[i] = (float)(0.5 - 0.5 * Math.cos((Math.PI * 2) * i / 1536.0));
            }

            float[] acc = new float[outLen + 1536];
            int prev = 0;

            for (int k = 0; k * 768 < outLen; k++) {
                int ideal = Math.round(k * 768 * speed);
                int pos = ideal;
                if (k > 0) {
                    int natural = prev + 768;
                    long best = Long.MIN_VALUE;

                    for (int d = -384; d <= 384; d += 4) {
                        int c = ideal + d;
                        if (c >= 0 && c + 768 < in.length && natural + 768 < in.length) {
                            long sum = 0L;

                            for (int i = 0; i < 768; i += 4) {
                                sum += (long)in[c + i] * in[natural + i];
                            }

                            if (sum > best) {
                                best = sum;
                                pos = c;
                            }
                        }
                    }
                }

                pos = Math.max(0, Math.min(in.length - 1, pos));
                int o = k * 768;

                for (int i = 0; i < 1536 && o + i < acc.length; i++) {
                    int si = pos + i;
                    acc[o + i] = acc[o + i] + (si < in.length ? in[si] : 0) * win[i];
                }

                prev = pos;
            }

            short[] out = new short[outLen];

            for (int i = 0; i < outLen; i++) {
                out[i] = (short)Math.max(0xFFFF8000, Math.min(32767, Math.round(acc[i])));
            }

            return out;
        } else {
            short[] out = new short[Math.max(0, outLen)];

            for (int i = 0; i < out.length; i++) {
                out[i] = in.length == 0 ? 0 : in[Math.min(in.length - 1, (int)(i * speed))];
            }

            return out;
        }
    }

    public double trackSeconds() {
        return this.hasTrack() ? this.pcm.length / 48000.0 : 0.0;
    }

    public byte[] encode() throws IOException {
        return this.encodeFitting(250000);
    }

    public byte[] encodeFitting(int maxBytes) throws IOException {
        double secs = this.trackSeconds();
        int events = Math.min(3000, this.events.size()) * 60;
        byte[] out = null;

        for (int br : BITRATES) {
            double guess = secs * br / 8.0 * 1.04 + secs * 48000.0 / 960.0 * 2.0 + events + 16.0;
            if (!(guess > maxBytes) || br == BITRATES[BITRATES.length - 1]) {
                out = this.encode(br);
                lastBitrate = br;
                if (out.length <= maxBytes) {
                    return out;
                }
            }
        }

        return out;
    }

    public byte[] encode(int bitrate) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream o = new DataOutputStream(bytes);
        o.writeByte(80);
        o.writeByte(83);
        o.writeByte(1);
        if (this.hasTrack()) {
            OpusEncoder enc;
            try {
                enc = new OpusEncoder(48000, 1, OpusApplication.OPUS_APPLICATION_AUDIO);
            } catch (OpusException e) {
                throw new IOException(e);
            }

            enc.setBitrate(bitrate);
            enc.setUseVBR(true);
            enc.setComplexity(10);
            int frames = (this.pcm.length + 960 - 1) / 960;
            o.writeInt(frames);
            short[] f = new short[960];
            byte[] buf = new byte[1275];

            for (int k = 0; k < frames; k++) {
                Arrays.fill(f, (short)0);
                System.arraycopy(this.pcm, k * 960, f, 0, Math.min(960, this.pcm.length - k * 960));

                int n;
                try {
                    n = enc.encode(f, 0, 960, buf, 0, buf.length);
                } catch (OpusException e) {
                    throw new IOException(e);
                }

                o.writeShort(n);
                o.write(buf, 0, n);
            }
        } else {
            o.writeInt(0);
        }

        int count = Math.min(3000, this.events.size());
        o.writeInt(count);

        for (int i = 0; i < count; i++) {
            writeEvent(o, this.events.get(i));
        }

        o.flush();
        return bytes.toByteArray();
    }

    public static void writeEvent(DataOutputStream o, Event e) throws IOException {
        o.writeInt(e.ms());
        o.writeUTF(e.id());
        o.writeUTF(e.source());
        o.writeFloat(e.volume());
        o.writeFloat(e.pitch());
        o.writeFloat(e.right());
        o.writeFloat(e.up());
        o.writeFloat(e.forward());
        o.writeBoolean(e.relative());
    }

    public static Event readEvent(DataInputStream in) throws IOException {
        int ms = in.readInt();
        String id = in.readUTF();
        String source = in.readUTF();
        float vol = in.readFloat();
        float pitch = in.readFloat();
        float r = in.readFloat();
        float u = in.readFloat();
        float f = in.readFloat();
        boolean rel = in.readBoolean();
        if (id.length() <= 120 && source.length() <= 20 && Float.isFinite(vol + pitch + r + u + f)) {
            return new Event(
                ms, id, source, Math.max(0.0F, Math.min(4.0F, vol)), Math.max(0.1F, Math.min(4.0F, pitch)), clampPos(r), clampPos(u), clampPos(f), rel
            );
        } else {
            throw new IOException("bad sound event");
        }
    }

    private static float clampPos(float v) {
        return Math.max(-64.0F, Math.min(64.0F, v));
    }

    public static Sound decode(byte[] data, boolean decodeTrack) throws IOException {
        if (data.length > 600000) {
            throw new IOException("sound too big");
        }

        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
        if (in.readByte() == 80 && in.readByte() == 83 && in.readByte() == 1) {
            Sound s = new Sound();
            int frames = in.readInt();
            if (frames >= 0 && frames <= 3100) {
                OpusDecoder dec = null;
                if (frames > 0 && decodeTrack) {
                    try {
                        dec = new OpusDecoder(48000, 1);
                    } catch (OpusException e) {
                        throw new IOException(e);
                    }

                    s.pcm = new short[frames * 960];
                }

                byte[] buf = new byte[1275];

                for (int k = 0; k < frames; k++) {
                    int n = in.readUnsignedShort();
                    if (n > buf.length) {
                        throw new IOException("bad sound frame");
                    }

                    in.readFully(buf, 0, n);
                    if (dec != null) {
                        try {
                            dec.decode(buf, 0, n, s.pcm, k * 960, 960, false);
                        } catch (OpusException ignored) {
                        }
                    }
                }

                int count = in.readInt();
                if (count >= 0 && count <= 3000) {
                    for (int i = 0; i < count; i++) {
                        s.events.add(readEvent(in));
                    }

                    return s;
                } else {
                    throw new IOException("too many sound events");
                }
            } else {
                throw new IOException("sound too long");
            }
        } else {
            throw new IOException("not a Mine sound");
        }
    }

    public static short[] trackFrom(SeekableByteChannel ch, double maxSeconds) {
        try {
            MP4Demuxer d = MP4Demuxer.createMP4Demuxer(ch);
            if (d.getAudioTracks().isEmpty()) {
                return null;
            }

            DemuxerTrack t = d.getAudioTracks().get(0);
            if (t instanceof PCMMP4DemuxerTrack) {
                return pcmFrom(t, maxSeconds);
            }

            AACDecoder dec = new AACDecoder(t.getMeta().getCodecPrivate());
            ByteBuffer out = ByteBuffer.allocate(65536);
            List<short[]> chunks = new ArrayList<>();
            int rate = 0;
            int total = 0;

            Packet p;
            while ((p = t.nextFrame()) != null) {
                out.clear();
                AudioBuffer ab = dec.decodeFrame(p.getData(), out);
                AudioFormat f = ab.getFormat();
                rate = f.getSampleRate();
                int ch2 = Math.max(1, f.getChannels());
                ByteBuffer b = ab.getData().order(f.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
                int n = b.remaining() / 2 / ch2;
                short[] mono = new short[n];

                for (int i = 0; i < n; i++) {
                    int sum = 0;

                    for (int c = 0; c < ch2; c++) {
                        sum += b.getShort();
                    }

                    mono[i] = (short)(sum / ch2);
                }

                chunks.add(mono);
                total += n;
                if (rate > 0 && total > maxSeconds * rate) {
                    break;
                }
            }

            if (rate > 0 && total != 0) {
                short[] all = new short[total];
                int at = 0;

                for (short[] c : chunks) {
                    System.arraycopy(c, 0, all, at, c.length);
                    at += c.length;
                }

                return resample(all, rate, 48000);
            } else {
                return null;
            }
        } catch (Throwable e) {
            return null;
        }
    }

    private static short[] pcmFrom(DemuxerTrack t, double maxSeconds) throws IOException {
        AudioCodecMeta acm = t.getMeta().getAudioCodecMeta();
        if (acm != null && acm.getFormat() != null) {
            AudioFormat f = acm.getFormat();
            int rate = f.getSampleRate();
            int chans = Math.max(1, f.getChannels());
            if (f.getSampleSizeInBits() == 16 && rate > 0 && rate <= 192000 && chans <= 8) {
                int max = (int)Math.min(536870911L, (long)(maxSeconds * rate));
                short[] all = new short[max];
                int total = 0;

                Packet p;
                while (total < max && (p = t.nextFrame()) != null) {
                    ByteBuffer b = p.getData().duplicate().order(f.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);

                    while (b.remaining() >= 2 * chans && total < max) {
                        int sum = 0;

                        for (int c = 0; c < chans; c++) {
                            sum += b.getShort();
                        }

                        all[total++] = (short)(sum / chans);
                    }
                }

                return total == 0 ? null : resample(Arrays.copyOf(all, total), rate, 48000);
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    static short[] resample(short[] in, int from, int to) {
        if (from == to) {
            return in;
        }

        int n = (int)((long)in.length * to / from);
        short[] out = new short[n];
        double step = (double)from / to;

        for (int i = 0; i < n; i++) {
            double src = i * step;
            int i0 = (int)src;
            double f = src - i0;
            int s0 = in[Math.min(in.length - 1, i0)];
            int s1 = in[Math.min(in.length - 1, i0 + 1)];
            out[i] = (short)Math.round(s0 + (s1 - s0) * f);
        }

        return out;
    }

    public record Event(int ms, String id, String source, float volume, float pitch, float right, float up, float forward, boolean relative) {
    }
}
