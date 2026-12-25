package dev.thephonemod;

public final class Perf {
    private static long captureNanos;
    private static long selfieNanos;
    private static long uploadNanos;
    private static long since = System.nanoTime();
    private static long selfieStart;

    private Perf() {
    }

    public static void capture(long nanos) {
        captureNanos += nanos;
    }

    public static void upload(long nanos) {
        uploadNanos += nanos;
    }

    public static void selfieBegin() {
        selfieStart = System.nanoTime();
    }

    public static void selfieEnd() {
        selfieNanos = selfieNanos + (System.nanoTime() - selfieStart);
    }

    public static void reset() {
        uploadNanos = 0L;
        selfieNanos = 0L;
        captureNanos = 0L;
        since = System.nanoTime();
    }

    public static String report() {
        double secs = (System.nanoTime() - since) / 1.0E9;
        return String.format(
            "capture %.1f ms/s, selfie render %.1f ms/s, texture upload %.1f ms/s",
            captureNanos / 1000000.0 / secs,
            selfieNanos / 1000000.0 / secs,
            uploadNanos / 1000000.0 / secs
        );
    }
}
