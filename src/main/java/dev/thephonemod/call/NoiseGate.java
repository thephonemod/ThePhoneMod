package dev.thephonemod.call;

public final class NoiseGate {
    private final int sampleRate;
    private float hpPrevIn;
    private float hpPrevOut;
    private float noiseFloor = -1.0F;
    private int hangover;
    private float gain;

    public NoiseGate(int sampleRate) {
        this.sampleRate = sampleRate;
    }

    public float noiseFloor() {
        return Math.max(0.0F, this.noiseFloor);
    }

    public boolean process(short[] pcm, Mode mode) {
        if (mode == Mode.OFF) {
            this.gain = 1.0F;
            return true;
        }

        this.highPass(pcm, mode.cutoffHz);
        float rms = rms(pcm);
        if (this.noiseFloor < 0.0F) {
            this.noiseFloor = rms;
        } else if (rms < this.noiseFloor) {
            this.noiseFloor = this.noiseFloor + (rms - this.noiseFloor) * 0.1F;
        } else {
            this.noiseFloor = this.noiseFloor + (rms - this.noiseFloor) * 0.001F;
        }

        this.noiseFloor = Math.max(this.noiseFloor, 5.0E-4F);
        float threshold = Math.max(mode.minOpen, this.noiseFloor * mode.ratio);
        if (this.gain > 0.0F) {
            threshold *= 0.6F;
        }

        boolean open;
        if (rms > threshold) {
            this.hangover = mode.hangoverFrames;
            open = true;
        } else if (this.hangover > 0) {
            this.hangover--;
            open = true;
        } else {
            open = false;
        }

        float target = open ? 1.0F : 0.0F;
        if (this.gain == target) {
            if (!open) {
                return false;
            }
        } else {
            float start = this.gain;

            for (int i = 0; i < pcm.length; i++) {
                float g = start + (target - start) * (i + 1) / pcm.length;
                pcm[i] = (short)Math.round(pcm[i] * g);
            }

            this.gain = target;
        }

        return true;
    }

    private void highPass(short[] pcm, int cutoffHz) {
        if (cutoffHz > 0) {
            float rc = 1.0F / ((float) (Math.PI * 2) * cutoffHz);
            float dt = 1.0F / this.sampleRate;
            float a = rc / (rc + dt);

            for (int i = 0; i < pcm.length; i++) {
                float x = pcm[i];
                float y = a * (this.hpPrevOut + x - this.hpPrevIn);
                this.hpPrevIn = x;
                this.hpPrevOut = y;
                pcm[i] = (short)Math.max(0xFFFF8000, Math.min(32767, Math.round(y)));
            }
        }
    }

    static float rms(short[] pcm) {
        double sum = 0.0;

        for (short s : pcm) {
            sum += (double)s * s;
        }

        return (float)(Math.sqrt(sum / pcm.length) / 32768.0);
    }

    public enum Mode {
        OFF(0, 0.0F, 0.0F, 0),
        LOW(100, 3.0F, 0.004F, 15),
        HIGH(150, 4.0F, 0.01F, 10);

        final int cutoffHz;
        final float ratio;
        final float minOpen;
        final int hangoverFrames;

        Mode(int cutoffHz, float ratio, float minOpen, int hangoverFrames) {
            this.cutoffHz = cutoffHz;
            this.ratio = ratio;
            this.minOpen = minOpen;
            this.hangoverFrames = hangoverFrames;
        }

        public Mode next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }
}
