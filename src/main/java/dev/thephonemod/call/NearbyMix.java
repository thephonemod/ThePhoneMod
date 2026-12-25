package dev.thephonemod.call;

public final class NearbyMix {
    public static float gainFor(float distance, float range, boolean whispering) {
        float r = Math.max(1.0F, range);
        float d = distance < 0.0F ? r / 2.0F : distance;
        float g = Math.max(0.0F, Math.min(1.0F, 1.0F - d / r));
        return whispering ? g * 0.5F : g;
    }

    public static short[] scaled(short[] pcm48, float gain) {
        short[] out = new short[pcm48.length];

        for (int i = 0; i < out.length; i++) {
            out[i] = clamp(Math.round(pcm48[i] * gain));
        }

        return out;
    }

    public static void addInto(short[] dst, short[] src) {
        int n = Math.min(dst.length, src.length);

        for (int i = 0; i < n; i++) {
            dst[i] = clamp(dst[i] + src[i]);
        }
    }

    static short clamp(int v) {
        return (short)Math.max(0xFFFF8000, Math.min(32767, v));
    }
}
