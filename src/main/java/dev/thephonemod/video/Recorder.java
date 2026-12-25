package dev.thephonemod.video;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.AudioIO;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.sound.sampled.TargetDataLine;

public final class Recorder {
    private static volatile boolean on;
    private static long started;
    private static long lastFrame;
    private static final Object lock = new Object();
    private static volatile Clip.Spec spec = Clip.SMALL;
    private static FrameStore frames = new FrameStore(144, 256);
    private static final List<Sound.Event> events = new ArrayList<>();
    private static volatile boolean gameSound;
    private static volatile boolean micSound;
    private static volatile short[] micPcm;
    private static volatile int micLength;
    private static volatile Thread micThread;
    public static volatile String micError;
    public static volatile Clip last;

    private Recorder() {
    }

    public static boolean recording() {
        return on;
    }

    public static void start() {
        start(false, false);
    }

    public static Clip.Spec spec() {
        return on ? spec : Clip.offered();
    }

    public static int width() {
        return spec.w();
    }

    public static int height() {
        return spec.h();
    }

    public static void start(boolean game, boolean mic) {
        Clip.Spec sp = Clip.offered();
        synchronized (lock) {
            spec = sp;
            frames = new FrameStore(sp.w(), sp.h());
            events.clear();
        }

        gameSound = game;
        micSound = mic;
        micPcm = null;
        micLength = 0;
        micError = null;
        started = System.currentTimeMillis();
        lastFrame = 0L;
        last = null;
        on = true;
        if (mic) {
            Thread t = new Thread(Recorder::micLoop, "The Phone Mod video mic");
            t.setDaemon(true);
            micThread = t;
            t.start();
        }
    }

    private static void micLoop() {
        short[] pcm = new short[48000 * (spec.maxSeconds() + 1)];
        micPcm = pcm;
        long t0 = started;

        try (TargetDataLine line = AudioIO.openMic48()) {
            int at = (int)Math.min(pcm.length, (System.currentTimeMillis() - t0) * 48000L / 1000L);
            byte[] buf = new byte[1920];

            while (on && started == t0 && at < pcm.length) {
                int read = 0;

                while (read < buf.length) {
                    read += Math.max(0, line.read(buf, read, buf.length - read));
                }

                int n = Math.min(960, pcm.length - at);

                for (int i = 0; i < n; i++) {
                    pcm[at + i] = (short)(buf[2 * i] & 0xFF | buf[2 * i + 1] << 8);
                }

                at += n;
                micLength = at;
            }
        } catch (Exception e) {
            micError = "Microphone unavailable";
            ThePhoneMod.LOG.info("The Phone Mod: no microphone for the video: {}", e.toString());
        }
    }

    public static Clip stop() {
        boolean was = on;
        on = false;
        return !was && last != null ? last : finish();
    }

    private static Clip finish() {
        Thread t = micThread;
        micThread = null;
        if (t != null) {
            try {
                t.join(400L);
            } catch (InterruptedException ignored) {
            }
        }

        synchronized (lock) {
            if (frames.isEmpty()) {
                return null;
            }

            Clip.Spec sp = spec;
            Clip c = new Clip(frames, sp.w(), sp.h(), sp.fps());
            Sound s = new Sound();
            s.events.addAll(events);
            short[] mic = micPcm;
            if (mic != null && micLength > 0) {
                int len = (int)Math.min(micLength, c.frames.size() * 48000L / sp.fps());
                s.pcm = Arrays.copyOf(mic, len);
            }

            c.sound = s.empty() ? null : s;
            frames = new FrameStore(sp.w(), sp.h());
            events.clear();
            last = c;
            return c;
        }
    }

    public static float seconds() {
        return on ? (float)(System.currentTimeMillis() - started) / 1000.0F : 0.0F;
    }

    public static int frameCount() {
        synchronized (lock) {
            return frames.size();
        }
    }

    public static int maxSeconds() {
        return spec().maxSeconds();
    }

    public static boolean wantsGameSound() {
        return on && gameSound;
    }

    public static void addEvent(String id, String source, float volume, float pitch, float right, float up, float forward, boolean relative) {
        if (wantsGameSound()) {
            int ms = (int)(System.currentTimeMillis() - started);
            synchronized (lock) {
                if (events.size() < 3000) {
                    events.add(new Sound.Event(ms, id, source, volume, pitch, right, up, forward, relative));
                }
            }
        }
    }

    public static boolean due() {
        return on && System.currentTimeMillis() - lastFrame >= 1000 / spec.fps() - 5;
    }

    public static void markRequested() {
        lastFrame = System.currentTimeMillis();
    }

    public static void add(int[] px) {
        if (on) {
            Clip.Spec sp = spec;
            if (px.length == sp.w() * sp.h()) {
                boolean full;
                synchronized (lock) {
                    int max = sp.maxFrames();
                    int want = Math.min(max, (int)((System.currentTimeMillis() - started) * sp.fps() / 1000L) + 1);
                    if (frames.size() >= max) {
                        return;
                    }

                    frames.add(px);

                    while (frames.size() < want) {
                        frames.repeatLast();
                    }

                    full = frames.size() >= max;
                }

                if (full) {
                    on = false;
                    finish();
                }
            }
        }
    }
}
