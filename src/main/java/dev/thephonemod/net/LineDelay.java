package dev.thephonemod.net;

// One-way delay. Clocks on both ends can differ, only the change over the minimum of the last minute counts.
public final class LineDelay {
    private static final long WINDOW_MS = 30000L;
    private long usual = Long.MAX_VALUE;
    private long before = Long.MAX_VALUE;
    private long since;

    public synchronized int over(long took, long now) {
        if (now - this.since > WINDOW_MS) {
            this.since = now;
            this.before = this.usual;
            this.usual = Long.MAX_VALUE;
        }

        this.usual = Math.min(this.usual, took);
        return (int)Math.min(60000L, took - Math.min(this.usual, this.before));
    }

    public synchronized void reset() {
        this.usual = Long.MAX_VALUE;
        this.before = Long.MAX_VALUE;
        this.since = 0L;
    }
}
