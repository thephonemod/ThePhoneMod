package dev.thephonemod.games;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class FlapGame {
    public static final float W = 100.0F;
    public static final float H = 160.0F;
    public static final float GROUND = 146.0F;
    public static final float BIRD_X = 30.0F;
    public static final float BIRD_R = 5.2F;
    public static final float PILLAR_W = 17.0F;
    static final float GRAVITY = 560.0F;
    static final float FLAP = -172.0F;
    static final float MAX_FALL = 260.0F;
    private final Random random;
    private final List<Pillar> pillars = new ArrayList<>();
    private float y = 67.2F;
    private float vy;
    private int score;
    private int eggs;
    private int flaps;
    private long elapsed;
    private boolean started;
    private boolean over;
    private long sinceFlap = 1000L;

    public FlapGame(long seed) {
        this.random = new Random(seed);
        float x = 130.0F;

        for (int i = 0; i < 3; i++) {
            this.pillars.add(this.next(x));
            x += this.spacing();
        }
    }

    private float speed() {
        return Math.min(80.0F, 52.0F + this.score * 0.9F);
    }

    private float spacing() {
        return 66.0F;
    }

    private float gapSize() {
        return Math.max(40.0F, 56.0F - this.score * 0.45F);
    }

    private Pillar next(float x) {
        float gap = this.gapSize();
        float top = 14.0F + this.random.nextFloat() * (118.0F - gap);
        return new Pillar(x, top, gap, this.score >= 3 && this.random.nextInt(6) == 0);
    }

    public void flap() {
        if (!this.over) {
            this.started = true;
            this.vy = -172.0F;
            this.flaps++;
            this.sinceFlap = 0L;
        }
    }

    public void update(long dtMs) {
        if (!this.over) {
            this.sinceFlap += dtMs;
            if (!this.started) {
                this.elapsed += dtMs;
                this.y = 67.2F + (float)Math.sin(this.elapsed / 220.0) * 3.0F;
            } else {
                long left = dtMs;

                while (left > 0L && !this.over) {
                    long step = Math.min(8L, left);
                    left -= step;
                    this.step((float)step / 1000.0F);
                }

                this.elapsed += dtMs;
            }
        }
    }

    private void step(float dt) {
        this.vy = Math.min(260.0F, this.vy + 560.0F * dt);
        this.y = this.y + this.vy * dt;
        if (this.y < 5.2F) {
            this.y = 5.2F;
            this.vy = Math.max(0.0F, this.vy);
        }

        float sp = this.speed();

        for (Pillar p : this.pillars) {
            p.x -= sp * dt;
            if (!p.passed && p.x + 17.0F < 24.8F) {
                p.passed = true;
                this.score++;
            }

            if (p.egg && Math.abs(p.x + 8.5F - 30.0F) < 8.2F && Math.abs(p.gapTop + p.gap / 2.0F - this.y) < 8.2F) {
                p.egg = false;
                this.eggs++;
            }

            if (this.hits(p)) {
                this.over = true;
                return;
            }
        }

        if (this.y + 5.2F >= 146.0F) {
            this.y = 140.8F;
            this.over = true;
        } else {
            if (!this.pillars.isEmpty() && this.pillars.get(0).x + 17.0F < -4.0F) {
                this.pillars.remove(0);
                this.pillars.add(this.next(this.pillars.get(this.pillars.size() - 1).x + this.spacing()));
            }
        }
    }

    private boolean hits(Pillar p) {
        float r = 4.42F;
        if (!(30.0F + r <= p.x) && !(30.0F - r >= p.x + 17.0F)) {
            float cx = Math.max(p.x, Math.min(30.0F, p.x + 17.0F));
            float topY = Math.min(this.y, p.gapTop);
            float botY = Math.max(this.y, p.gapTop + p.gap);
            boolean top = this.dist2(cx, topY) < r * r || this.y < p.gapTop;
            boolean bottom = this.dist2(cx, botY) < r * r || this.y > p.gapTop + p.gap;
            return top || bottom;
        } else {
            return false;
        }
    }

    private float dist2(float x, float yy) {
        float dx = x - 30.0F;
        float dy = yy - this.y;
        return dx * dx + dy * dy;
    }

    public List<Pillar> pillars() {
        return this.pillars;
    }

    public float birdY() {
        return this.y;
    }

    public float velocity() {
        return this.vy;
    }

    public long sinceFlap() {
        return this.sinceFlap;
    }

    public int score() {
        return this.score;
    }

    public int eggs() {
        return this.eggs;
    }

    public int flaps() {
        return this.flaps;
    }

    public boolean started() {
        return this.started;
    }

    public boolean over() {
        return this.over;
    }

    public float scroll() {
        return (float)this.elapsed * 0.001F * (this.started ? this.speed() : 30.0F);
    }

    public static final class Pillar {
        public float x;
        public final float gapTop;
        public final float gap;
        public boolean passed;
        public boolean egg;

        Pillar(float x, float gapTop, float gap, boolean egg) {
            this.x = x;
            this.gapTop = gapTop;
            this.gap = gap;
            this.egg = egg;
        }
    }
}
