package dev.thephonemod.games;

import java.util.Arrays;
import java.util.Random;

public final class CatGrid {
    public static final String[] BREEDS = new String[]{
        "Tabby", "Tuxedo", "Red", "Siamese", "British Shorthair", "Calico", "Persian", "Ragdoll", "White", "Jellie", "All Black"
    };
    public final Level level;
    public final int n;
    public final int[] solution;
    public final int[] grid;
    public final boolean[] given;
    public final int[] notes;
    public final int[] cats;
    public int mistakes;
    public int hints;
    public final long startedAt;
    public long solvedAt;

    public CatGrid(Level level, long seed) {
        this.level = level;
        this.n = level.n;
        Random r = new Random(seed);
        this.solution = new int[this.n * this.n];
        Arrays.fill(this.solution, -1);
        this.fill(this.solution, 0, r);
        this.grid = (int[])this.solution.clone();
        this.given = new boolean[this.n * this.n];
        this.notes = new int[this.n * this.n];
        int[] order = shuffled(this.n * this.n, r);
        int left = this.n * this.n;

        for (int i : order) {
            if (left <= level.givens) {
                break;
            }

            int keep = this.grid[i];
            this.grid[i] = -1;
            if (this.countSolutions((int[])this.grid.clone(), 2) != 1) {
                this.grid[i] = keep;
            } else {
                left--;
            }
        }

        for (int i = 0; i < this.n * this.n; i++) {
            this.given[i] = this.grid[i] >= 0;
        }

        int[] breeds = shuffled(BREEDS.length, r);
        this.cats = Arrays.copyOf(breeds, this.n);
        this.startedAt = System.currentTimeMillis();
    }

    private static int[] shuffled(int count, Random r) {
        int[] a = new int[count];
        int i = 0;

        while (i < count) {
            a[i] = i++;
        }

        for (int ix = count - 1; ix > 0; ix--) {
            int j = r.nextInt(ix + 1);
            int t = a[ix];
            a[ix] = a[j];
            a[j] = t;
        }

        return a;
    }

    public boolean allowed(int[] g, int cell, int v) {
        int row = cell / this.n;
        int col = cell % this.n;

        for (int k = 0; k < this.n; k++) {
            if (g[row * this.n + k] == v && row * this.n + k != cell) {
                return false;
            }

            if (g[k * this.n + col] == v && k * this.n + col != cell) {
                return false;
            }
        }

        int br = row / this.level.boxR * this.level.boxR;
        int bc = col / this.level.boxC * this.level.boxC;

        for (int y = br; y < br + this.level.boxR; y++) {
            for (int x = bc; x < bc + this.level.boxC; x++) {
                if (g[y * this.n + x] == v && y * this.n + x != cell) {
                    return false;
                }
            }
        }

        return true;
    }

    private boolean fill(int[] g, int cell, Random r) {
        if (cell == this.n * this.n) {
            return true;
        }

        for (int v : shuffled(this.n, r)) {
            if (this.allowed(g, cell, v)) {
                g[cell] = v;
                if (this.fill(g, cell + 1, r)) {
                    return true;
                }
            }
        }

        g[cell] = -1;
        return false;
    }

    public int countSolutions(int[] g, int cap) {
        int best = -1;
        int bestCount = this.n + 1;

        for (int i = 0; i < this.n * this.n; i++) {
            if (g[i] < 0) {
                int c = 0;

                for (int v = 0; v < this.n; v++) {
                    if (this.allowed(g, i, v)) {
                        c++;
                    }
                }

                if (c < bestCount) {
                    best = i;
                    bestCount = c;
                    if (c == 0) {
                        return 0;
                    }
                }
            }
        }

        if (best < 0) {
            return 1;
        }

        int found = 0;

        for (int v = 0; v < this.n && found < cap; v++) {
            if (this.allowed(g, best, v)) {
                g[best] = v;
                found += this.countSolutions(g, cap - found);
                g[best] = -1;
            }
        }

        return found;
    }

    public boolean place(int cell, int v) {
        if (cell >= 0 && cell < this.n * this.n && !this.given[cell] && !this.solved()) {
            if (v < 0) {
                this.grid[cell] = -1;
                return true;
            }

            this.grid[cell] = v;
            this.notes[cell] = 0;
            if (v != this.solution[cell]) {
                this.mistakes++;
                return false;
            }

            for (int i = 0; i < this.n * this.n; i++) {
                if (this.grid[i] < 0 && this.sees(i, cell)) {
                    this.notes[i] = this.notes[i] & ~(1 << v);
                }
            }

            if (this.solved()) {
                this.solvedAt = System.currentTimeMillis();
            }

            return true;
        } else {
            return true;
        }
    }

    public void toggleNote(int cell, int v) {
        if (cell >= 0 && cell < this.n * this.n && this.grid[cell] < 0) {
            this.notes[cell] = this.notes[cell] ^ 1 << v;
        }
    }

    public boolean sees(int a, int b) {
        int ra = a / this.n;
        int ca = a % this.n;
        int rb = b / this.n;
        int cb = b % this.n;
        return ra == rb || ca == cb || ra / this.level.boxR == rb / this.level.boxR && ca / this.level.boxC == cb / this.level.boxC;
    }

    public boolean wrong(int cell) {
        return this.grid[cell] >= 0 && this.grid[cell] != this.solution[cell];
    }

    public boolean solved() {
        for (int i = 0; i < this.n * this.n; i++) {
            if (this.grid[i] != this.solution[i]) {
                return false;
            }
        }

        return true;
    }

    public int hint(int preferred) {
        int cell = -1;
        if (preferred >= 0 && preferred < this.n * this.n && this.grid[preferred] != this.solution[preferred]) {
            cell = preferred;
        } else {
            for (int i = 0; i < this.n * this.n && cell < 0; i++) {
                if (this.grid[i] != this.solution[i]) {
                    cell = i;
                }
            }
        }

        if (cell < 0) {
            return -1;
        }

        this.hints++;
        this.grid[cell] = this.solution[cell];
        this.notes[cell] = 0;
        if (this.solved()) {
            this.solvedAt = System.currentTimeMillis();
        }

        return cell;
    }

    public int placed(int v) {
        int c = 0;

        for (int i = 0; i < this.n * this.n; i++) {
            if (this.grid[i] == v && this.solution[i] == v) {
                c++;
            }
        }

        return c;
    }

    public float seconds(long now) {
        return (float)((this.solvedAt > 0L ? this.solvedAt : now) - this.startedAt) / 1000.0F;
    }

    public int coins() {
        return Math.max(this.level.coins / 5, this.level.coins - this.hints * this.level.coins / 8);
    }

    public enum Level {
        MINI("Mini", 4, 2, 2, 7, 10),
        EASY("Easy", 6, 2, 3, 14, 20),
        MEDIUM("Medium", 9, 3, 3, 34, 40),
        HARD("Hard", 9, 3, 3, 26, 70);

        public final String label;
        public final int n;
        public final int boxR;
        public final int boxC;
        public final int givens;
        public final int coins;

        Level(String label, int n, int boxR, int boxC, int givens, int coins) {
            this.label = label;
            this.n = n;
            this.boxR = boxR;
            this.boxC = boxC;
            this.givens = givens;
            this.coins = coins;
        }
    }
}
