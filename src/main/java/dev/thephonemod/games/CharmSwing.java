package dev.thephonemod.games;

public final class CharmSwing {
    private float side;
    private float sideSpeed;
    private float tilt;
    private float tiltSpeed;
    private float walk;

    public void update(float dt, float roll, float pitch, float turnYaw, float turnPitch, float speed) {
        dt = Math.min(dt, 0.1F);
        if (dt <= 0.0F) {
            return;
        }

        this.sideSpeed += clamp(turnYaw, -30.0F, 30.0F) * 9.0F;
        this.tiltSpeed -= clamp(turnPitch, -30.0F, 30.0F) * 7.0F;
        if (speed > 0.01F) {
            this.walk += dt * 9.0F;
            this.sideSpeed += (float)Math.sin(this.walk) * speed * 220.0F * dt;
            this.tiltSpeed += (float)Math.cos(this.walk * 2.0F) * speed * 120.0F * dt;
        }

        float sideTo = clamp(roll, -30.0F, 92.0F);
        float tiltTo = clamp(-pitch * 0.6F, -70.0F, 70.0F);
        int steps = 1 + (int)(dt / 0.008F);
        float h = dt / steps;

        for (int i = 0; i < steps; i++) {
            this.sideSpeed += (55.0F * (sideTo - this.side) - 2.0F * 0.16F * 7.416F * this.sideSpeed) * h;
            this.side += this.sideSpeed * h;
            this.tiltSpeed += (55.0F * (tiltTo - this.tilt) - 2.0F * 0.2F * 7.416F * this.tiltSpeed) * h;
            this.tilt += this.tiltSpeed * h;
        }

        if (!Float.isFinite(this.side) || !Float.isFinite(this.tilt)) {
            this.side = this.tilt = this.sideSpeed = this.tiltSpeed = 0.0F;
        }
    }

    public float side() {
        return clamp(this.side, -95.0F, 95.0F);
    }

    public float tilt() {
        return clamp(this.tilt, -85.0F, 85.0F);
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
