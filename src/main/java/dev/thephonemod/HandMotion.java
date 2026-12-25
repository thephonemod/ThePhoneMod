package dev.thephonemod;

import dev.thephonemod.ui.Spring;

final class HandMotion {
    enum Mode {
        HIDDEN,
        LOWERED,
        HELD,
        OPEN
    }

    static final float INSPECT_SECS = 4.0F;
    private final Spring x = new Spring(0.0F, 130.0F, 0.9F);
    private final Spring y = new Spring(-1.3F, 130.0F, 0.9F);
    private final Spring z = new Spring(-0.8F, 130.0F, 0.95F);
    private final Spring yaw = new Spring(0.0F, 120.0F, 0.88F);
    private final Spring pitch = new Spring(-30.0F, 110.0F, 0.85F);
    private final Spring roll = new Spring(0.0F, 110.0F, 0.85F);
    private final Spring size = new Spring(1.0F, 150.0F, 1.0F);
    private final Spring side = new Spring(0.0F, 62.0F, 0.86F);
    // 0 away, 1 in hand, 2 close up
    private final Spring raise = new Spring(0.0F, 110.0F, 1.0F);
    private final Spring walk = new Spring(0.0F, 40.0F, 1.0F);
    private float step;
    private float idle;

    // target: x, y, z, yaw, pitch, roll, size
    void update(float dt, Mode mode, float[] hidden, float[] target, boolean sideways, float spin, float turnYaw, float turnPitch, float speed, float sway) {
        if (mode != Mode.HIDDEN && this.gone()) {
            this.start(hidden);
            this.side.snap(sideways ? 1.0F : 0.0F);
        }

        float[] t = mode == Mode.HIDDEN ? hidden : target;
        this.x.to(t[0]);
        this.y.to(t[1]);
        this.z.to(t[2]);
        this.yaw.to(t[3] + spin);
        this.pitch.to(t[4]);
        this.roll.to(t[5]);
        this.size.to(t[6]);
        this.raise.to(mode == Mode.HIDDEN ? 0.0F : mode == Mode.OPEN ? 2.0F : 1.0F);
        this.side.to(sideways ? 1.0F : 0.0F);
        if (mode == Mode.LOWERED || mode == Mode.HELD) {
            this.yaw.impulse(-turnYaw * 0.3F);
            this.pitch.impulse(-turnPitch * 0.3F);
            this.x.impulse(turnYaw * 0.0016F);
            this.y.impulse(turnPitch * 0.0016F);
        }

        this.walk.to(mode == Mode.OPEN ? 0.0F : sway * Math.min(1.0F, speed / 0.13F));

        for (Spring s : new Spring[]{this.x, this.y, this.z, this.yaw, this.pitch, this.roll, this.size, this.side, this.raise, this.walk}) {
            s.update(dt);
        }

        this.step = (this.step + dt * (5.5F + Math.min(0.3F, speed) * 16.0F)) % (float)(Math.PI * 200.0);
        this.idle = (this.idle + dt) % 1000.0F;
    }

    private void start(float[] p) {
        Spring[] s = new Spring[]{this.x, this.y, this.z, this.yaw, this.pitch, this.roll, this.size};

        for (int i = 0; i < s.length; i++) {
            s[i].snap(p[i]);
        }
    }

    void vanish() {
        this.raise.snap(0.0F);
        this.walk.snap(0.0F);
    }

    void unwind(float degrees) {
        this.yaw.shift(-degrees);
    }

    boolean gone() {
        return this.raise.value() < 0.012F && this.raise.target() == 0.0F || this.raise.value() <= 0.0F;
    }

    float raised() {
        return Math.max(0.0F, Math.min(2.0F, this.raise.value()));
    }

    float sideways() {
        return this.side.value();
    }

    // x, y, z, yaw, pitch, roll, size, sideways
    float[] pose(boolean middle) {
        float w = this.walk.value();
        float l = this.side.value();
        float on = Math.max(0.0F, Math.min(1.0F, l));
        float near = Math.max(0.0F, Math.min(1.0F, this.raise.value() - 1.0F));
        float still = 1.0F - near;
        float in = middle ? 1.0F : 0.22F * still;
        float px = this.x.value() * (1.0F - in * on) + (float)Math.sin(this.step) * 0.013F * w;
        float py = this.y.value()
            + 0.05F * still * on
            - (float)Math.abs(Math.cos(this.step)) * 0.011F * w
            + (float)Math.sin(this.idle * 1.5F) * 0.0022F * still;
        float arc = (float)Math.sin(Math.PI * on);
        return new float[]{
            px,
            py - 0.02F * arc,
            this.z.value() + 0.06F * near * on - 0.07F * arc,
            this.yaw.value() * (middle ? 1.0F - on : 1.0F),
            this.pitch.value() - 9.0F * arc + (float)Math.cos(this.step * 2.0F) * 0.5F * w,
            this.roll.value() * (1.0F - on) + (float)Math.sin(this.step) * 0.9F * w + (float)Math.sin(this.idle * 1.1F) * 0.25F * still,
            this.size.value() * (1.0F + 0.12F * still * on),
            l
        };
    }

    static float turns(float u) {
        u = Math.max(0.0F, Math.min(1.0F, (u - 0.06F) / 0.82F));
        return u - (float)(Math.sin(u * Math.PI * 4.0) / (Math.PI * 4.0));
    }

    static float held(float u) {
        return ease(u / 0.24F) * ease((1.0F - u) / 0.2F);
    }

    static float ease(float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        return t * t * t * (t * (t * 6.0F - 15.0F) + 10.0F);
    }
}
