package dev.thephonemod.games;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;

public final class StackerGame {
    public static final int W = 10;
    public static final int H = 40;
    public static final int VISIBLE = 20;
    public static final int I = 0;
    public static final int O = 1;
    public static final int T = 2;
    public static final int S = 3;
    public static final int Z = 4;
    public static final int J = 5;
    public static final int L = 6;
    public static final String NAMES = "IOTSZJL";
    public static final int GARBAGE = 8;
    public static final int MARATHON_LINES = 150;
    public static final int SPRINT_LINES = 40;
    public static final long BLITZ_MS = 120000L;
    private static final int[][][] SPAWN = new int[][][]{
        {{0, 2}, {1, 2}, {2, 2}, {3, 2}},
        {{0, 1}, {1, 1}, {0, 0}, {1, 0}},
        {{1, 2}, {0, 1}, {1, 1}, {2, 1}},
        {{1, 2}, {2, 2}, {0, 1}, {1, 1}},
        {{0, 2}, {1, 2}, {1, 1}, {2, 1}},
        {{0, 2}, {0, 1}, {1, 1}, {2, 1}},
        {{2, 2}, {0, 1}, {1, 1}, {2, 1}}
    };
    private static final int[][][] KICKS_JLSTZ = new int[][][]{
        {{0, 0}, {-1, 0}, {-1, 1}, {0, -2}, {-1, -2}},
        {{0, 0}, {1, 0}, {1, -1}, {0, 2}, {1, 2}},
        {{0, 0}, {1, 0}, {1, 1}, {0, -2}, {1, -2}},
        {{0, 0}, {-1, 0}, {-1, -1}, {0, 2}, {-1, 2}}
    };
    private static final int[][][] KICKS_I = new int[][][]{
        {{0, 0}, {-2, 0}, {1, 0}, {-2, -1}, {1, 2}},
        {{0, 0}, {-1, 0}, {2, 0}, {-1, 2}, {2, -1}},
        {{0, 0}, {2, 0}, {-1, 0}, {2, 1}, {-1, -2}},
        {{0, 0}, {1, 0}, {-2, 0}, {1, -2}, {-2, 1}}
    };
    private static final int[][] KICKS_180 = new int[][]{{0, 0}, {0, 1}, {1, 0}, {-1, 0}, {1, 1}, {-1, 1}, {0, -1}};
    private static final int[] ATTACK = new int[]{0, 0, 1, 2, 4};
    private static final int[] ATTACK_TSPIN = new int[]{0, 2, 4, 6};
    private static final int[] ATTACK_MINI = new int[]{0, 0, 1};
    private static final int[] COMBO_ATTACK = new int[]{0, 0, 1, 1, 1, 2, 2, 3, 3, 4, 4, 4, 5};
    public static final long LOCK_DELAY = 500L;
    public static final int MAX_LOCK_RESETS = 15;
    public static final int NEXT_SHOWN = 5;
    public final Mode mode;
    private final Random bagRandom;
    private final Random garbageRandom;
    private final int[][] board = new int[40][10];
    private final Deque<Integer> queue = new ArrayDeque<>();
    private int kind = -1;
    private int rot;
    private int px;
    private int py;
    private int hold = -1;
    private boolean holdUsed;
    private long gravityAcc;
    private long lockStart = -1L;
    private int lockResets;
    private int lowestY;
    private boolean lastRotate;
    private boolean lastKickFar;
    private long score;
    private int lines;
    private int level = 1;
    private int combo = -1;
    private int pieces;
    private int quads;
    private int tspins;
    private boolean b2b;
    private long elapsed;
    private boolean over;
    private boolean won;
    private String endReason = "";
    private int attackSent;
    private int keys;
    private Clear lastClear;
    private final List<Clear> clears = new ArrayList<>();
    private final Deque<int[]> incoming = new ArrayDeque<>();
    private int outgoing;
    private int garbageReceived;

    public StackerGame(Mode mode, long seed) {
        this.mode = mode;
        this.bagRandom = new Random(seed);
        this.garbageRandom = new Random(seed * 31L + 7L);
        this.refill();
        this.spawn(this.next());
    }

    private void refill() {
        while (this.queue.size() < 14) {
            List<Integer> bag = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5, 6));
            Collections.shuffle(bag, this.bagRandom);
            this.queue.addAll(bag);
        }
    }

    private int next() {
        int k = this.queue.removeFirst();
        this.refill();
        return k;
    }

    public List<Integer> preview() {
        List<Integer> l = new ArrayList<>(5);

        for (int k : this.queue) {
            if (l.size() == 5) {
                break;
            }

            l.add(k);
        }

        return l;
    }

    public static int[][] cells(int kind, int r) {
        int[][] base = SPAWN[kind];
        int size = kind == 0 ? 4 : (kind == 1 ? 2 : 3);
        int[][] out = new int[4][2];

        for (int i = 0; i < 4; i++) {
            int x = base[i][0];
            int y = base[i][1];

            for (int k = 0; k < (r & 3); k++) {
                int nx = y;
                int ny = size - 1 - x;
                x = nx;
                y = ny;
            }

            out[i][0] = x;
            out[i][1] = y;
        }

        return out;
    }

    private boolean fits(int kind, int r, int x, int y) {
        for (int[] c : cells(kind, r)) {
            int cx = x + c[0];
            int cy = y + c[1];
            if (cx < 0 || cx >= 10 || cy < 0 || cy >= 40 || this.board[cy][cx] != 0) {
                return false;
            }
        }

        return true;
    }

    private void spawn(int k) {
        this.kind = k;
        this.rot = 0;
        this.px = k == 1 ? 4 : 3;
        this.py = 20 - (k == 0 ? 2 : 1);
        this.lockStart = -1L;
        this.lockResets = 0;
        this.gravityAcc = 0L;
        this.lastRotate = false;
        this.lowestY = this.py;
        if (!this.fits(this.kind, this.rot, this.px, this.py)) {
            this.end("Topped out", false);
        } else {
            if (this.fits(this.kind, this.rot, this.px, this.py - 1)) {
                this.py--;
            }

            this.lowestY = this.py;
        }
    }

    public boolean move(int dx) {
        if (!this.over && this.fits(this.kind, this.rot, this.px + dx, this.py)) {
            this.px += dx;
            this.keys++;
            this.lastRotate = false;
            this.touched();
            return true;
        } else {
            return false;
        }
    }

    public boolean rotate(int dir) {
        if (!this.over && this.kind != 1) {
            int to = this.rot + (dir == 2 ? 2 : dir) + 4 & 3;
            int[][] kicks;
            if (dir == 2) {
                kicks = KICKS_180;
            } else {
                int[][][] table = this.kind == 0 ? KICKS_I : KICKS_JLSTZ;
                if (dir == 1) {
                    kicks = table[this.rot];
                } else {
                    int[][] rev = table[to];
                    kicks = new int[rev.length][2];

                    for (int i = 0; i < rev.length; i++) {
                        kicks[i][0] = -rev[i][0];
                        kicks[i][1] = -rev[i][1];
                    }
                }
            }

            this.keys++;

            for (int i = 0; i < kicks.length; i++) {
                int nx = this.px + kicks[i][0];
                int ny = this.py + kicks[i][1];
                if (this.fits(this.kind, to, nx, ny)) {
                    this.px = nx;
                    this.py = ny;
                    this.rot = to;
                    this.lastRotate = true;
                    this.lastKickFar = dir != 2 && i == 4;
                    this.touched();
                    return true;
                }
            }

            return false;
        } else {
            if (!this.over) {
                this.keys++;
            }

            return false;
        }
    }

    private void touched() {
        if (this.lockStart >= 0L && this.lockResets < 15) {
            this.lockStart = this.elapsed;
            this.lockResets++;
        }

        if (!this.onGround()) {
            this.lockStart = -1L;
        }
    }

    public void softDrop(int rows) {
        for (int i = 0; i < rows && !this.over && this.fits(this.kind, this.rot, this.px, this.py - 1); i++) {
            this.py--;
            this.score++;
            this.lastRotate = false;
            this.fell();
        }
    }

    public void hardDrop() {
        if (!this.over) {
            this.keys++;

            int d;
            for (d = 0; this.fits(this.kind, this.rot, this.px, this.py - 1); d++) {
                this.py--;
            }

            if (d > 0) {
                this.lastRotate = false;
            }

            this.score += 2L * d;
            this.lock();
        }
    }

    public boolean holdPiece() {
        if (!this.over && !this.holdUsed) {
            this.keys++;
            int k = this.kind;
            if (this.hold < 0) {
                this.hold = k;
                this.spawn(this.next());
            } else {
                int h = this.hold;
                this.hold = k;
                this.spawn(h);
            }

            this.holdUsed = true;
            return true;
        } else {
            return false;
        }
    }

    private void fell() {
        if (this.py < this.lowestY) {
            this.lowestY = this.py;
            this.lockResets = 0;
        }
    }

    private boolean onGround() {
        return !this.fits(this.kind, this.rot, this.px, this.py - 1);
    }

    public long gravityMs() {
        int lv = switch (this.mode) {
            case SPRINT -> 1;
            case BATTLE -> 1 + (int)Math.min(14L, this.elapsed / 30000L);
            default -> this.level;
        };
        double secs = Math.pow(0.8 - (lv - 1) * 0.007, lv - 1);
        return Math.max(1L, Math.round(secs * 1000.0));
    }

    public void update(long dt) {
        if (!this.over) {
            this.elapsed += dt;
            if (this.mode == Mode.BLITZ && this.elapsed >= 120000L) {
                this.elapsed = 120000L;
                this.end("Time's up", true);
            } else {
                this.gravityAcc += dt;
                long g = this.gravityMs();

                while (this.gravityAcc >= g && !this.over) {
                    this.gravityAcc -= g;
                    if (!this.fits(this.kind, this.rot, this.px, this.py - 1)) {
                        this.gravityAcc = 0L;
                        break;
                    }

                    this.py--;
                    this.lastRotate = false;
                    this.fell();
                }

                if (this.onGround()) {
                    if (this.lockStart < 0L) {
                        this.lockStart = this.elapsed;
                    }

                    if (this.elapsed - this.lockStart >= 500L || this.lockResets >= 15 && this.elapsed - this.lockStart >= 100L) {
                        this.lock();
                    }
                } else {
                    this.lockStart = -1L;
                }
            }
        }
    }

    private void lock() {
        int[][] cs = cells(this.kind, this.rot);
        boolean allHidden = true;

        for (int[] c : cs) {
            this.board[this.py + c[1]][this.px + c[0]] = this.kind + 1;
            if (this.py + c[1] < 20) {
                allHidden = false;
            }
        }

        this.pieces++;
        boolean tspin = false;
        boolean mini = false;
        if (this.kind == 2 && this.lastRotate) {
            int cx = this.px + 1;
            int cy = this.py + 1;
            boolean[] corner = new boolean[]{this.solid(cx - 1, cy + 1), this.solid(cx + 1, cy + 1), this.solid(cx + 1, cy - 1), this.solid(cx - 1, cy - 1)};
            int filled = 0;

            for (boolean b : corner) {
                if (b) {
                    filled++;
                }
            }

            if (filled >= 3) {
                tspin = true;
                int a = this.rot;
                int b = this.rot + 1 & 3;
                boolean front = corner[a] && corner[b];
                mini = !front && !this.lastKickFar;
            }
        }

        int cleared = this.clearLines();
        boolean perfect = cleared > 0 && this.empty();
        boolean difficult = cleared == 4 || tspin && cleared > 0;
        int attack = 0;
        if (cleared > 0) {
            this.combo++;
            boolean wasB2b = this.b2b && difficult;
            long base;
            if (tspin && mini) {
                base = cleared == 1 ? 200L : 400L;
            } else if (tspin) {
                base = new long[]{400L, 800L, 1200L, 1600L}[Math.min(3, cleared)];
            } else {
                base = new long[]{0L, 100L, 300L, 500L, 800L}[cleared];
            }

            int lv = this.mode != Mode.MARATHON && this.mode != Mode.BLITZ ? 1 : this.level;
            this.score = this.score + (long)((wasB2b ? 1.5 : 1.0) * base * lv) + 50L * this.combo * lv;
            if (perfect) {
                this.score += 3500L * lv;
            }

            attack = tspin ? (mini ? ATTACK_MINI[Math.min(2, cleared)] : ATTACK_TSPIN[Math.min(3, cleared)]) : ATTACK[cleared];
            if (wasB2b) {
                attack++;
            }

            attack += COMBO_ATTACK[Math.min(COMBO_ATTACK.length - 1, this.combo)];
            if (perfect) {
                attack += 10;
            }

            if (difficult) {
                this.b2b = true;
            } else {
                this.b2b = false;
            }

            if (cleared == 4) {
                this.quads++;
            }

            if (tspin) {
                this.tspins++;
            }

            this.lines += cleared;
            this.level = 1 + this.lines / 10;
            int left = attack;

            while (left > 0 && !this.incoming.isEmpty()) {
                int[] chunk = this.incoming.peekFirst();
                int use = Math.min(left, chunk[0]);
                chunk[0] -= use;
                left -= use;
                if (chunk[0] == 0) {
                    this.incoming.removeFirst();
                }
            }

            this.outgoing += left;
            this.attackSent += left;
            this.lastClear = new Clear(cleared, tspin, mini, wasB2b, this.combo, perfect, attack, this.elapsed);
            this.clears.add(this.lastClear);
        } else {
            this.combo = -1;
            if (tspin) {
                this.score += mini ? 100L : 400L;
                this.lastClear = new Clear(0, true, mini, false, -1, false, 0, this.elapsed);
                this.clears.add(this.lastClear);
            }

            int room = 8;

            while (room > 0 && !this.incoming.isEmpty()) {
                int[] chunk = this.incoming.peekFirst();
                int n = Math.min(room, chunk[0]);
                this.raise(n, chunk[1]);
                chunk[0] -= n;
                room -= n;
                if (chunk[0] == 0) {
                    this.incoming.removeFirst();
                }
            }
        }

        if (allHidden) {
            this.end("Locked out", false);
        } else if (this.mode == Mode.SPRINT && this.lines >= 40) {
            this.end("Finished", true);
        } else if (this.mode == Mode.MARATHON && this.lines >= 150) {
            this.end("Marathon complete", true);
        } else {
            this.holdUsed = false;
            this.spawn(this.next());
        }
    }

    private boolean solid(int x, int y) {
        return x < 0 || x >= 10 || y < 0 || y >= 40 || this.board[y][x] != 0;
    }

    private int clearLines() {
        int n = 0;

        for (int y = 0; y < 40; y++) {
            boolean full = true;

            for (int x = 0; x < 10 && full; x++) {
                full = this.board[y][x] != 0;
            }

            if (full) {
                n++;

                for (int yy = y; yy < 39; yy++) {
                    this.board[yy] = (int[])this.board[yy + 1].clone();
                }

                this.board[39] = new int[10];
                y--;
            }
        }

        return n;
    }

    private boolean empty() {
        for (int[] row : this.board) {
            for (int c : row) {
                if (c != 0) {
                    return false;
                }
            }
        }

        return true;
    }

    private void raise(int n, int hole) {
        for (int y = 39; y >= n; y--) {
            this.board[y] = (int[])this.board[y - n].clone();
        }

        for (int y = 0; y < n; y++) {
            this.board[y] = new int[10];

            for (int x = 0; x < 10; x++) {
                this.board[y][x] = x == hole ? 0 : 8;
            }
        }

        for (int x = 0; x < 10; x++) {
            if (this.board[39][x] != 0) {
                this.end("Topped out", false);
                return;
            }
        }

        while (!this.over && !this.fits(this.kind, this.rot, this.px, this.py) && this.py < 40) {
            this.py++;
        }
    }

    public int garbageReceived() {
        return this.garbageReceived;
    }

    public void receiveGarbage(int n) {
        if (!this.over && n > 0) {
            this.garbageReceived += n;
            this.incoming.addLast(new int[]{Math.min(n, 20), this.garbageRandom.nextInt(10)});
        }
    }

    public int incomingLines() {
        int n = 0;

        for (int[] c : this.incoming) {
            n += c[0];
        }

        return n;
    }

    public int takeOutgoing() {
        int n = this.outgoing;
        this.outgoing = 0;
        return n;
    }

    private void end(String reason, boolean win) {
        if (!this.over) {
            this.over = true;
            this.won = win;
            this.endReason = reason;
        }
    }

    public void finish(String reason, boolean win) {
        this.end(reason, win);
    }

    public int cell(int x, int y) {
        return this.board[y][x];
    }

    public int kind() {
        return this.kind;
    }

    public int rot() {
        return this.rot;
    }

    public int px() {
        return this.px;
    }

    public int py() {
        return this.py;
    }

    public int hold() {
        return this.hold;
    }

    public boolean holdUsed() {
        return this.holdUsed;
    }

    public int ghostY() {
        int y = this.py;

        while (this.fits(this.kind, this.rot, this.px, y - 1)) {
            y--;
        }

        return y;
    }

    public float lockProgress() {
        return this.lockStart < 0L ? 0.0F : Math.min(1.0F, (float)(this.elapsed - this.lockStart) / 500.0F);
    }

    public long score() {
        return this.score;
    }

    public int lines() {
        return this.lines;
    }

    public int level() {
        return this.level;
    }

    public int combo() {
        return this.combo;
    }

    public boolean b2b() {
        return this.b2b;
    }

    public int pieces() {
        return this.pieces;
    }

    public int quads() {
        return this.quads;
    }

    public int tspins() {
        return this.tspins;
    }

    public int attackSent() {
        return this.attackSent;
    }

    public long elapsed() {
        return this.elapsed;
    }

    public boolean over() {
        return this.over;
    }

    public boolean won() {
        return this.won;
    }

    public String endReason() {
        return this.endReason;
    }

    public Clear lastClear() {
        return this.lastClear;
    }

    public List<Clear> clears() {
        return this.clears;
    }

    public float pps() {
        return this.elapsed <= 0L ? 0.0F : this.pieces * 1000.0F / (float)this.elapsed;
    }

    public short[] snapshot() {
        short[] rows = new short[20];

        for (int y = 0; y < 20; y++) {
            int bits = 0;

            for (int x = 0; x < 10; x++) {
                if (this.board[y][x] != 0) {
                    bits |= 1 << x;
                }
            }

            rows[y] = (short)bits;
        }

        return rows;
    }

    public void debugSet(int x, int y, int v) {
        this.board[y][x] = v;
    }

    public void debugPiece(int k, int r, int x, int y) {
        this.kind = k;
        this.rot = r;
        this.px = x;
        this.py = y;
        this.lastRotate = false;
        this.lockStart = -1L;
    }

    public record Clear(int lines, boolean tspin, boolean mini, boolean b2b, int combo, boolean perfect, int attack, long at) {
    }

    public enum Mode {
        MARATHON("Marathon", "150 lines, levels speed up"),
        SPRINT("Sprint", "Clear 40 lines fast"),
        BLITZ("Blitz", "Most points in 2 minutes"),
        BATTLE("Battle", "Last one standing wins");

        public final String title;
        public final String blurb;

        Mode(String title, String blurb) {
            this.title = title;
            this.blurb = blurb;
        }
    }
}
