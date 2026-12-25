package dev.thephonemod.games;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

public final class SnakeGame {
    public static final int W = 15;
    public static final int H = 21;
    public static final int UP = 0;
    public static final int RIGHT = 1;
    public static final int DOWN = 2;
    public static final int LEFT = 3;
    private static final int[] DX = new int[]{0, 1, 0, -1};
    private static final int[] DY = new int[]{-1, 0, 1, 0};
    static final int START_MS = 160;
    static final int MIN_MS = 70;
    static final int GOLD_MS = 6000;
    private final Random random;
    private final Deque<Integer> body = new ArrayDeque<>();
    private final boolean[] occupied = new boolean[315];
    private final Deque<Integer> turns = new ArrayDeque<>();
    private int dir = 1;
    private int grow;
    private int apple = -1;
    private int gold = -1;
    private long goldLeft;
    private long acc;
    private int score;
    private int apples;
    private int goldEaten;
    private long elapsed;
    private boolean over;
    private boolean started;

    public SnakeGame(long seed) {
        this.random = new Random(seed);
        int y = 10;

        for (int x = 4; x >= 2; x--) {
            this.body.addLast(y * 15 + x);
            this.occupied[y * 15 + x] = true;
        }

        this.apple = this.freeCell();
    }

    public void turn(int d) {
        if (!this.over && d >= 0 && d <= 3) {
            int last = this.turns.isEmpty() ? this.dir : this.turns.peekLast();
            if (d != last && d != (last + 2) % 4 && this.turns.size() < 3) {
                this.turns.addLast(d);
                this.started = true;
            }
        }
    }

    public void update(long dt) {
        if (!this.over && this.started) {
            this.elapsed += dt;
            if (this.gold >= 0) {
                this.goldLeft -= dt;
                if (this.goldLeft <= 0L) {
                    this.gold = -1;
                }
            }

            this.acc += dt;

            while (this.acc >= this.stepMs() && !this.over) {
                this.acc = this.acc - this.stepMs();
                this.step();
            }
        }
    }

    public void step() {
        if (!this.over) {
            if (!this.turns.isEmpty()) {
                this.dir = this.turns.pollFirst();
            }

            int head = this.body.peekFirst();
            int x = head % 15 + DX[this.dir];
            int y = head / 15 + DY[this.dir];
            if (x >= 0 && y >= 0 && x < 15 && y < 21) {
                int next = y * 15 + x;
                int tail = this.body.peekLast();
                boolean tailMoves = this.grow == 0;
                if (!this.occupied[next] || tailMoves && next == tail) {
                    if (tailMoves) {
                        this.occupied[this.body.pollLast()] = false;
                    } else {
                        this.grow--;
                    }

                    this.body.addFirst(next);
                    this.occupied[next] = true;
                    if (next == this.apple) {
                        this.apples++;
                        this.score += 10;
                        this.grow++;
                        this.apple = this.freeCell();
                        if (this.apples % 5 == 0 && this.gold < 0) {
                            this.gold = this.freeCell();
                            this.goldLeft = 6000L;
                        }
                    } else if (next == this.gold) {
                        this.apples++;
                        this.score += 50;
                        this.grow += 3;
                        this.goldEaten++;
                        this.gold = -1;
                    }

                    if (this.apple < 0) {
                        this.over = true;
                    }
                } else {
                    this.over = true;
                }
            } else {
                this.over = true;
            }
        }
    }

    private int freeCell() {
        int free = 0;

        for (int i = 0; i < 315; i++) {
            if (!this.occupied[i] && i != this.apple && i != this.gold) {
                free++;
            }
        }

        if (free == 0) {
            return -1;
        }

        int k = this.random.nextInt(free);

        for (int i = 0; i < 315; i++) {
            if (!this.occupied[i] && i != this.apple && i != this.gold && k-- == 0) {
                return i;
            }
        }

        return -1;
    }

    public int stepMs() {
        return Math.max(70, 160 - this.apples * 3);
    }

    public Iterable<Integer> body() {
        return this.body;
    }

    public int head() {
        return this.body.peekFirst();
    }

    public int length() {
        return this.body.size();
    }

    public int direction() {
        return this.dir;
    }

    public int apple() {
        return this.apple;
    }

    public int gold() {
        return this.gold;
    }

    public long goldLeft() {
        return this.goldLeft;
    }

    public int score() {
        return this.score;
    }

    public int apples() {
        return this.apples;
    }

    public int goldEaten() {
        return this.goldEaten;
    }

    public long elapsed() {
        return this.elapsed;
    }

    public boolean over() {
        return this.over;
    }

    public boolean started() {
        return this.started;
    }

    public float progress() {
        return Math.min(1.0F, (float)this.acc / this.stepMs());
    }

    public void debugApple(int x, int y) {
        this.apple = y * 15 + x;
    }
}
