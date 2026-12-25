package dev.thephonemod.games;

import java.util.Random;

public final class Sweeper {
    public final Level level;
    public final int cols;
    public final int rows;
    private final boolean[] creeper;
    private final boolean[] open;
    private final boolean[] flag;
    private final int[] near;
    private final Random random;
    public State state = State.READY;
    public long started;
    public long ended;
    public int boom = -1;
    private int opened;

    public Sweeper(Level level, long seed) {
        this.level = level;
        this.cols = level.cols;
        this.rows = level.rows;
        int n = this.cols * this.rows;
        this.creeper = new boolean[n];
        this.open = new boolean[n];
        this.flag = new boolean[n];
        this.near = new int[n];
        this.random = new Random(seed);
    }

    public boolean creeper(int i) {
        return this.creeper[i];
    }

    public boolean open(int i) {
        return this.open[i];
    }

    public boolean flagged(int i) {
        return this.flag[i];
    }

    public int near(int i) {
        return this.near[i];
    }

    public int flags() {
        int f = 0;

        for (boolean b : this.flag) {
            if (b) {
                f++;
            }
        }

        return f;
    }

    public int creepersLeft() {
        return this.level.creepers - this.flags();
    }

    public boolean over() {
        return this.state == State.WON || this.state == State.LOST;
    }

    public float seconds(long now) {
        return this.state == State.READY ? 0.0F : (float)((this.over() ? this.ended : now) - this.started) / 1000.0F;
    }

    private void place(int first) {
        int fx = first % this.cols;
        int fy = first / this.cols;
        int placed = 0;

        while (placed < this.level.creepers) {
            int i = this.random.nextInt(this.cols * this.rows);
            int x = i % this.cols;
            int y = i / this.cols;
            if (!this.creeper[i] && (Math.abs(x - fx) > 1 || Math.abs(y - fy) > 1)) {
                this.creeper[i] = true;
                placed++;
            }
        }

        for (int i = 0; i < this.near.length; i++) {
            int x = i % this.cols;
            int y = i / this.cols;
            int c = 0;

            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int nx = x + dx;
                    int ny = y + dy;
                    if ((dx != 0 || dy != 0) && nx >= 0 && ny >= 0 && nx < this.cols && ny < this.rows && this.creeper[ny * this.cols + nx]) {
                        c++;
                    }
                }
            }

            this.near[i] = c;
        }
    }

    public void dig(int i, long now) {
        if (!this.over() && i >= 0 && i < this.open.length && !this.flag[i]) {
            if (this.state == State.READY) {
                this.place(i);
                this.state = State.PLAYING;
                this.started = now;
            }

            if (this.open[i]) {
                this.chord(i, now);
            } else {
                this.reveal(i, now);
            }
        }
    }

    private void chord(int i, long now) {
        if (this.near[i] != 0) {
            int x = i % this.cols;
            int y = i / this.cols;
            int flags = 0;

            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int nx = x + dx;
                    int ny = y + dy;
                    if (nx >= 0 && ny >= 0 && nx < this.cols && ny < this.rows && this.flag[ny * this.cols + nx]) {
                        flags++;
                    }
                }
            }

            if (flags == this.near[i]) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx;
                        int ny = y + dy;
                        if (nx >= 0 && ny >= 0 && nx < this.cols && ny < this.rows) {
                            int j = ny * this.cols + nx;
                            if (!this.open[j] && !this.flag[j]) {
                                this.reveal(j, now);
                            }
                        }
                    }
                }
            }
        }
    }

    private void reveal(int start, long now) {
        if (!this.over()) {
            if (this.creeper[start]) {
                this.open[start] = true;
                this.boom = start;
                this.state = State.LOST;
                this.ended = now;
            } else {
                int[] stack = new int[this.open.length];
                boolean[] queued = new boolean[this.open.length];
                int sp = 0;
                stack[sp++] = start;
                queued[start] = true;

                while (sp > 0) {
                    int i = stack[--sp];
                    if (!this.open[i] && !this.flag[i]) {
                        this.open[i] = true;
                        this.opened++;
                        if (this.near[i] == 0) {
                            int x = i % this.cols;
                            int y = i / this.cols;

                            for (int dy = -1; dy <= 1; dy++) {
                                for (int dx = -1; dx <= 1; dx++) {
                                    int nx = x + dx;
                                    int ny = y + dy;
                                    if (nx >= 0 && ny >= 0 && nx < this.cols && ny < this.rows) {
                                        int j = ny * this.cols + nx;
                                        if (!this.open[j] && !queued[j]) {
                                            queued[j] = true;
                                            stack[sp++] = j;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (this.opened == this.cols * this.rows - this.level.creepers) {
                    this.state = State.WON;
                    this.ended = now;

                    for (int i = 0; i < this.flag.length; i++) {
                        this.flag[i] = this.creeper[i];
                    }
                }
            }
        }
    }

    public void toggleFlag(int i) {
        if (!this.over() && this.state != State.READY && i >= 0 && i < this.open.length && !this.open[i]) {
            this.flag[i] = !this.flag[i];
        }
    }

    public enum Level {
        EASY("Easy", 8, 8, 10, 10),
        MEDIUM("Medium", 10, 12, 20, 25),
        HARD("Hard", 12, 16, 36, 60);

        public final String label;
        public final int cols;
        public final int rows;
        public final int creepers;
        public final int coins;

        Level(String label, int cols, int rows, int creepers, int coins) {
            this.label = label;
            this.cols = cols;
            this.rows = rows;
            this.creepers = creepers;
            this.coins = coins;
        }
    }

    public enum State {
        READY,
        PLAYING,
        WON,
        LOST;
    }
}
