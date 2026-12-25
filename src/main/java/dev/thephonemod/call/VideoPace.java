package dev.thephonemod.call;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;

// Keeps outgoing video within the connection's upload. Otherwise frames queue up and block voice and game traffic.
public final class VideoPace {
    private static final double[] MOST = {220_000, 400_000, 700_000, 1_250_000};
    private static final double LEAST = 30_000;
    private static final int SMOOTH_FPS = 20;
    private static final int LATE_MS = 220;

    private static double budget;
    private static double saved;
    private static long savedAt;
    private static long lastCut;
    private static long lastRise;
    private static float sharp = 0.6F;
    private static int level = 3;
    private static int tooBig;
    private static int small;
    private static int cuts;
    // What turned out to be too much for the line. Below it the budget grows fast again, near it slowly
    private static double ceiling;
    private static long ceilingAt;
    private static long lastTrouble;
    private static int lateBefore;
    private static long holdUntil;
    private static long settledAt;

    private VideoPace() {
    }

    private static double most() {
        return MOST[Config.videoQuality.ordinal()];
    }

    static synchronized void begin() {
        long now = System.currentTimeMillis();
        budget = Math.min(most(), 420_000);
        saved = 0.0;
        savedAt = now;
        lastCut = now;
        lastRise = now;
        sharp = 0.6F;
        level = Config.videoQuality.ordinal();
        tooBig = 0;
        small = 0;
        cuts = 0;
        ceiling = Double.MAX_VALUE;
        lateBefore = 0;
        holdUntil = 0L;
        settledAt = 0L;
    }

    public static synchronized boolean room() {
        long now = System.currentTimeMillis();
        if (budget <= 0.0) {
            begin();
        }

        if (now - lastRise >= 1000L) {
            lastRise = now;
            if (now - lastCut > 3500L && budget < most()) {
                boolean near = budget > ceiling * 0.8;
                budget = Math.min(most(), near ? budget * 1.02 + 500 : budget * 1.12 + 8_000);
                if (near && now - lastCut > 20000L && now - ceilingAt > 10000L) {
                    ceiling *= 1.5;
                    ceilingAt = now;
                }
            }
        }

        budget = Math.min(budget, most());
        saved = Math.min(budget * 0.25, saved + budget * Math.min(1000L, now - savedAt) / 1000.0);
        savedAt = now;
        return saved >= 0.0 && now >= holdUntil;
    }

    public static synchronized Config.VideoQuality size(Config.VideoQuality chosen) {
        level = Math.max(0, Math.min(level, chosen.ordinal()));
        return Config.VideoQuality.values()[level];
    }

    public static synchronized float sharpness(float most) {
        return Math.min(sharp, most);
    }

    public static synchronized void sent(int bytes, float most, Config.VideoQuality chosen) {
        saved -= bytes;
        double want = budget / Math.max(5, Math.min(SMOOTH_FPS, Config.videoFps));
        if (bytes > want * 1.1) {
            small = 0;
            if (sharp > 0.42F) {
                sharp = Math.max(0.42F, sharp - (bytes > want * 1.6 ? 0.05F : 0.02F));
            } else if (bytes > want * 1.35 && ++tooBig >= 8 && level > 0) {
                level--;
                tooBig = 0;
                sharp = 0.55F;
            }
        } else if (bytes < want * 0.85) {
            tooBig = 0;
            if (sharp < most) {
                sharp = Math.min(most, sharp + 0.01F);
            } else if (level < chosen.ordinal() && bytes < want * 0.5 && ++small >= 40) {
                level++;
                small = 0;
                sharp = 0.55F;
            }
        }
    }

    public static void slow() {
        cut(0.7, false);
    }

    static void reaching(float part) {
        if (part < 0.9F) {
            cut(Math.max(0.5, part), true);
        }
    }

    // delay over normal in ms. Pauses until the queue has drained, then continues smaller.
    public static synchronized void late(int ms) {
        long now = System.currentTimeMillis();
        boolean twice = lateBefore > LATE_MS / 2;
        lateBefore = ms;
        if ((ms > LATE_MS || ms > LATE_MS / 2 && twice) && now >= settledAt) {
            lastCut = Math.min(lastCut, now - 800L);
            cut(ms > 900 ? 0.55 : ms > 450 ? 0.7 : 0.82, ms < 4000);
            holdUntil = now + Math.min(1500L, ms - 80L);
            // The next answers were already on their way and still tell of the same queue
            settledAt = now + Math.min(3000L, ms) + 700L;
        }
    }

    private static synchronized void cut(double to, boolean measured) {
        long now = System.currentTimeMillis();
        if (now - lastCut >= 800L) {
            lastCut = now;
            if (measured || now - lastTrouble > 3000L) {
                // Could be a dropped connection, which says nothing about bandwidth
                ceiling = Math.min(ceiling, budget);
                ceilingAt = now;
            }

            lastTrouble = now;
            budget = Math.max(LEAST, budget * to);
            saved = Math.min(saved, 0.0);
            if (++cuts == 1 && ThePhoneMod.calls.state() == CallManager.State.ACTIVE) {
                ThePhoneMod.LOG.info("The Phone Mod: the connection can't keep up with the video, making it smaller");
            }
        }
    }

    public static synchronized String debugStats() {
        return Math.round(budget / 1000.0) + " kB/s, " + Config.VideoQuality.values()[level] + " at " + Math.round(sharp * 100.0F) + "%, " + cuts + " cuts";
    }
}
