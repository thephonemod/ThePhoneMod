package dev.thephonemod.call;

import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.function.LongSupplier;

public final class JitterBuffer {
    static final int MIN_TARGET = 2;
    static final int MAX_TARGET = 8;
    static final int START_TARGET = 3;
    static final int MAX_CONCEAL = 3;
    private static final int MAX_QUEUE = 25;
    private static final long SHRINK_AFTER_MS = 15000L;
    private final OpusDecoder decoder;
    private final ArrayDeque<byte[]> queue = new ArrayDeque<>();
    private final short[] pcm = new short[960];
    private boolean playing;
    private int expected;
    private int concealed;
    private int target = 3;
    private long starvedAt;
    LongSupplier clock = System::currentTimeMillis;
    private long lastGrowth = Long.MIN_VALUE;
    int lost;
    int recovered;
    int skipped;
    int underruns;

    public JitterBuffer() {
        try {
            this.decoder = new OpusDecoder(48000, 1);
        } catch (OpusException e) {
            throw new IllegalStateException(e);
        }
    }

    public synchronized void push(byte[] packet) {
        if (packet != null && packet.length >= 2) {
            if (this.starvedAt != 0L && !this.playing) {
                if (this.clock.getAsLong() - this.starvedAt < 1000L) {
                    this.grow();
                }

                this.starvedAt = 0L;
            }

            this.queue.add(packet);

            while (this.queue.size() > 25) {
                this.queue.poll();
            }
        }
    }

    public synchronized int target() {
        return this.target;
    }

    public synchronized int queued() {
        return this.queue.size();
    }

    private void grow() {
        this.target = Math.min(8, this.target + 1);
        this.lastGrowth = this.clock.getAsLong();
    }

    public synchronized short[] next() {
        long now = this.clock.getAsLong();
        if (this.lastGrowth == Long.MIN_VALUE) {
            this.lastGrowth = now;
        }

        if (now - this.lastGrowth > 15000L && this.target > 2) {
            this.target--;
            this.lastGrowth = now;
        }

        if (!this.playing) {
            if (this.queue.isEmpty()) {
                return null;
            }

            if (VoiceCodec.isEndMarker(this.queue.peek())) {
                this.queue.poll();
                return null;
            }

            if (this.queue.size() < this.target && !this.queue.stream().anyMatch(VoiceCodec::isEndMarker)) {
                return null;
            }

            this.playing = true;
            this.expected = VoiceCodec.seq(this.queue.peek());
            this.concealed = 0;
        }

        while (true) {
            byte[] p = this.queue.peek();
            if (p == null) {
                this.underruns++;
                if (this.concealed < 3) {
                    this.concealed++;
                    this.expected = this.expected + 1 & 65535;
                    return fade(this.conceal(), 1.0F - this.concealed / 4.0F);
                }

                this.playing = false;
                this.starvedAt = now;
                return null;
            }

            int gap = (short)(VoiceCodec.seq(p) - this.expected);
            if (gap < 0) {
                this.queue.poll();
            } else {
                if (gap <= 5) {
                    if (gap > 0) {
                        this.lost++;
                        this.expected = this.expected + 1 & 65535;
                        this.concealed = 0;
                        if (gap == 1 && !VoiceCodec.isEndMarker(p)) {
                            this.recovered++;
                            return this.decode(p, true);
                        }

                        return this.conceal();
                    }

                    this.queue.poll();
                    this.expected = this.expected + 1 & 65535;
                    if (VoiceCodec.isEndMarker(p)) {
                        this.playing = false;
                        this.starvedAt = 0L;
                        return null;
                    }

                    this.concealed = 0;
                    short[] out = this.decode(p, false);
                    if (this.queue.size() > this.target + 3) {
                        byte[] extra = this.queue.peek();
                        if (extra != null && !VoiceCodec.isEndMarker(extra) && VoiceCodec.seq(extra) == this.expected) {
                            this.queue.poll();
                            this.expected = this.expected + 1 & 65535;
                            this.skipped++;
                            this.crossfadeInto(out, extra);
                        }
                    }

                    return out;
                }

                this.lost += gap;
                this.expected = VoiceCodec.seq(p);
            }
        }
    }

    private short[] decode(byte[] packet, boolean fec) {
        try {
            int n = this.decoder.decode(packet, 2, packet.length - 2, this.pcm, 0, 960, fec);
            if (n < 960) {
                Arrays.fill(this.pcm, Math.max(0, n), 960, (short)0);
            }
        } catch (OpusException | RuntimeException e) {
            return this.conceal();
        }

        return this.pcm;
    }

    private short[] conceal() {
        try {
            this.decoder.decode(null, 0, 0, this.pcm, 0, 960, false);
        } catch (OpusException | RuntimeException e) {
            Arrays.fill(this.pcm, (short)0);
        }

        return this.pcm;
    }

    private void crossfadeInto(short[] out, byte[] skippedPacket) {
        short[] first = (short[])out.clone();
        short[] second = this.decode(skippedPacket, false);
        int n = 960;

        for (int i = 0; i < n; i++) {
            float t = (float)i / n;
            out[i] = (short)Math.round(first[i] * (1.0F - t) + second[i] * t);
        }
    }

    private static short[] fade(short[] pcm, float to) {
        int n = pcm.length;
        float from = Math.min(1.0F, to + 0.25F);

        for (int i = 0; i < n; i++) {
            pcm[i] = (short)Math.round(pcm[i] * (from + (to - from) * i / n));
        }

        return pcm;
    }
}
