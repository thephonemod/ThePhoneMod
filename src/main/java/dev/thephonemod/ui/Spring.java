package dev.thephonemod.ui;

public final class Spring {
    private static final float MAX_STEP = 1.0F / 240.0F;
    private final float stiffness;
    private final float damping;
    private float value;
    private float velocity;
    private float target;

    public Spring(float initial, float stiffness, float dampingRatio) {
        this.value = initial;
        this.target = initial;
        this.stiffness = stiffness;
        this.damping = 2.0F * dampingRatio * (float)Math.sqrt(stiffness);
    }

    public Spring to(float target) {
        this.target = target;
        return this;
    }

    public void snap(float v) {
        this.value = v;
        this.target = v;
        this.velocity = 0.0F;
    }

    public void impulse(float dv) {
        this.velocity += dv;
    }

    public float update(float dt) {
        float left = Math.min(dt, 0.25F);

        while (left > 0.0F) {
            float h = Math.min(left, MAX_STEP);
            this.velocity += (-this.stiffness * (this.value - this.target) - this.damping * this.velocity) * h;
            this.value += this.velocity * h;
            left -= h;
        }

        if (this.resting(0.0005F)) {
            this.value = this.target;
            this.velocity = 0.0F;
        }

        return this.value;
    }

    public boolean resting(float eps) {
        return Math.abs(this.value - this.target) < eps && Math.abs(this.velocity) < eps * 10.0F;
    }

    public float value() {
        return this.value;
    }

    public void shift(float by) {
        this.value += by;
        this.target += by;
    }

    private long steppedAt;

    public float step() {
        long now = System.nanoTime();
        float dt = this.steppedAt == 0L ? 0.0F : (now - this.steppedAt) / 1.0E9F;
        this.steppedAt = now;
        return this.update(Math.min(dt, 0.05F));
    }

    public float target() {
        return this.target;
    }
}
