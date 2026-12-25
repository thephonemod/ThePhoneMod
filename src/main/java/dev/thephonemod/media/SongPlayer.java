package dev.thephonemod.media;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

public final class SongPlayer {
    private final short[] pcm;
    private final int rate;
    private volatile boolean stopped;
    private volatile SourceDataLine line;
    private volatile long startNanos;
    private double base = Double.NaN;
    private double lastClock;
    public static boolean silent;
    public volatile float gain = 1.0F;

    public SongPlayer(short[] pcm, int rate) {
        this.pcm = pcm;
        this.rate = rate;
    }

    public void start() {
        this.startNanos = System.nanoTime();
        if (!silent) {
            Thread t = new Thread(this::run, "The Phone Mod song");
            t.setDaemon(true);
            t.setPriority(10);
            t.start();
        }
    }

    private void run() {
        AudioFormat fmt = new AudioFormat(this.rate, 16, 1, true, false);
        SourceDataLine l = null;

        try {
            l = AudioSystem.getSourceDataLine(fmt);
            l.open(fmt, 8192);
            byte[] buf = new byte[2048];
            int pos = 0;
            l.start();
            this.line = l;

            while (!this.stopped && pos < this.pcm.length) {
                int n = Math.min(1024, this.pcm.length - pos);
                float vol = Config.mediaVolume * this.gain;

                for (int i = 0; i < n; i++) {
                    int v = Math.round(this.pcm[pos + i] * vol);
                    buf[2 * i] = (byte)v;
                    buf[2 * i + 1] = (byte)(v >> 8);
                }

                l.write(buf, 0, n * 2);
                pos += n;
            }

            if (!this.stopped) {
                l.drain();
            }
        } catch (Exception e) {
            ThePhoneMod.LOG.warn("The Phone Mod: couldn't play a song (keeping time without sound)", e);
        } finally {
            this.line = null;
            if (l != null) {
                l.stop();
                l.close();
            }
        }
    }

    public double clock() {
        double wall = (System.nanoTime() - this.startNanos) / 1.0E9;
        SourceDataLine l = this.line;
        if (l == null) {
            return this.lastClock = Double.isNaN(this.base) ? wall : wall + this.base;
        }

        double heard = (double)l.getLongFramePosition() / this.rate;
        if (Double.isNaN(this.base)) {
            this.base = heard - wall;
        }

        double t = wall + this.base;
        double err = heard - t;
        if (Math.abs(err) > 0.06) {
            this.base += err;
        } else {
            this.base += err * 0.03;
        }

        t = wall + this.base;
        if (t < this.lastClock) {
            t = this.lastClock;
        }

        return this.lastClock = t;
    }

    public void stop() {
        this.stopped = true;
    }

    public boolean playing() {
        return !this.stopped;
    }
}
