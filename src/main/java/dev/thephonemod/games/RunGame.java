package dev.thephonemod.games;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class RunGame {
    static final float START_SPEED = 11.0F;
    static final float MAX_SPEED = 28.0F;
    static final float SPAWN_Z = 70.0F;
    static final float JUMP_MS = 620.0F;
    static final float SLIDE_MS = 650.0F;
    static final float JUMP_HEIGHT = 1.35F;
    static final float REACH = 0.7F;
    private final Random random;
    private final List<Thing> things = new ArrayList<>();
    private int lane;
    private int emeralds;
    private float laneX;
    private float distance;
    private float nextSpawn = 26.0F;
    private long jumpT = -1L;
    private long slideT = -1L;
    private long elapsed;
    private boolean started;
    private boolean over;
    private Kind hit;

    public RunGame(long seed) {
        this.random = new Random(seed);
    }

    public float speed() {
        return Math.min(28.0F, 11.0F + this.distance / 70.0F);
    }

    public void move(int dir) {
        if (!this.over) {
            this.started = true;
            this.lane = Math.max(-1, Math.min(1, this.lane + dir));
        }
    }

    public void jump() {
        if (!this.over) {
            this.started = true;
            if (this.jumpT < 0L) {
                this.jumpT = 0L;
                this.slideT = -1L;
            }
        }
    }

    public void slide() {
        if (!this.over) {
            this.started = true;
            if (this.jumpT >= 0L) {
                this.jumpT = Math.max(this.jumpT, 465L);
            }

            this.slideT = 0L;
        }
    }

    public void update(long dtMs) {
        if (!this.over && this.started) {
            long left = dtMs;

            while (left > 0L && !this.over) {
                long step = Math.min(10L, left);
                left -= step;
                this.step(step);
            }
        }
    }

    private void step(long ms) {
        float dt = (float)ms / 1000.0F;
        this.elapsed += ms;
        float sp = this.speed();
        this.distance += sp * dt;
        this.laneX = this.laneX + Math.signum(this.lane - this.laneX) * Math.min(Math.abs(this.lane - this.laneX), dt * 9.0F);
        if (this.jumpT >= 0L && (float)(this.jumpT += ms) >= 620.0F) {
            this.jumpT = -1L;
        }

        if (this.slideT >= 0L && (float)(this.slideT += ms) >= 650.0F) {
            this.slideT = -1L;
        }

        for (Thing t : this.things) {
            t.z -= sp * dt;
            if (t.kind == Kind.CART) {
                t.z -= 5.0F * dt;
            }

            if (!t.gone && !(t.z > 0.7F) && !(t.z < -0.7F) && !(Math.abs(t.lane - this.laneX) > 0.45F)) {
                switch (t.kind) {
                    case FENCE:
                        if (this.height() < 0.45F) {
                            this.end(t);
                        }
                        break;
                    case BEAM:
                        if (!this.sliding()) {
                            this.end(t);
                        }
                        break;
                    case CART:
                        this.end(t);
                        break;
                    case EMERALD:
                        t.gone = true;
                        this.emeralds++;
                        break;
                    case HIGH_EMERALD:
                        if (this.height() > 0.6F) {
                            t.gone = true;
                            this.emeralds++;
                        }
                }

                if (this.over) {
                    return;
                }
            }
        }

        this.things.removeIf(tx -> tx.z < -3.0F);
        this.nextSpawn -= sp * dt;
        if (this.nextSpawn <= 0.0F) {
            this.spawnRow();
        }
    }

    private void end(Thing t) {
        this.over = true;
        this.hit = t.kind;
    }

    private void spawnRow() {
        float z = 70.0F;
        int open = this.random.nextInt(3) - 1;
        int blocked = 0;

        for (int l = -1; l <= 1; l++) {
            if (l != open) {
                int roll = this.random.nextInt(10);
                if (roll < 3) {
                    this.things.add(new Thing(Kind.FENCE, l, z));
                    blocked++;
                } else if (roll < 5) {
                    this.things.add(new Thing(Kind.BEAM, l, z));
                    blocked++;
                } else if (roll < 7 && this.distance > 60.0F) {
                    this.things.add(new Thing(Kind.CART, l, z + 6.0F));
                    blocked++;
                }
            }
        }

        boolean high = this.random.nextInt(4) == 0;

        for (int i = 0; i < 4; i++) {
            this.things.add(new Thing(high ? Kind.HIGH_EMERALD : Kind.EMERALD, open, z - 4.0F - i * 2.2F));
        }

        float gap = Math.max(10.0F, 20.0F - this.distance / 120.0F);
        this.nextSpawn = gap + this.random.nextFloat() * 6.0F + (blocked == 0 ? -4 : 0);
    }

    public float height() {
        if (this.jumpT < 0L) {
            return 0.0F;
        }

        float t = (float)this.jumpT / 620.0F;
        return 5.4F * t * (1.0F - t);
    }

    public boolean sliding() {
        return this.slideT >= 0L;
    }

    public List<Thing> things() {
        return this.things;
    }

    public float laneX() {
        return this.laneX;
    }

    public int lane() {
        return this.lane;
    }

    public int emeralds() {
        return this.emeralds;
    }

    public int distance() {
        return (int)this.distance;
    }

    public float exactDistance() {
        return this.distance;
    }

    public int score() {
        return (int)this.distance + this.emeralds * 10;
    }

    public long elapsed() {
        return this.elapsed;
    }

    public boolean started() {
        return this.started;
    }

    public boolean over() {
        return this.over;
    }

    public Kind hitBy() {
        return this.hit;
    }

    public void debugPlace(Kind kind, int lane, float z) {
        this.things.add(new Thing(kind, lane, z));
        this.nextSpawn = 1000.0F;
    }

    public enum Kind {
        FENCE,
        BEAM,
        CART,
        EMERALD,
        HIGH_EMERALD;
    }

    public static final class Thing {
        public final Kind kind;
        public final int lane;
        public float z;
        public boolean gone;

        Thing(Kind kind, int lane, float z) {
            this.kind = kind;
            this.lane = lane;
            this.z = z;
        }
    }
}
