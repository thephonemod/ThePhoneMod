package dev.thephonemod.games;

import java.util.Random;

public final class ConnectFour {
    public static final int COLS = 7;
    public static final int ROWS = 6;
    public final int[][] cells = new int[6][7];
    public int turn = 1;
    public int winner;
    public int[][] line;
    public int lastRow = -1;
    public int lastCol = -1;
    public int moves;

    public boolean canDrop(int col) {
        return this.winner == 0 && col >= 0 && col < 7 && this.cells[0][col] == 0;
    }

    public boolean drop(int col) {
        if (!this.canDrop(col)) {
            return false;
        }

        int r = 5;

        while (this.cells[r][col] != 0) {
            r--;
        }

        this.cells[r][col] = this.turn;
        this.lastRow = r;
        this.lastCol = col;
        this.moves++;
        int[][] w = this.winAt(r, col);
        if (w != null) {
            this.winner = this.turn;
            this.line = w;
        } else if (this.moves == 42) {
            this.winner = 3;
        }

        this.turn = 3 - this.turn;
        return true;
    }

    private int[][] winAt(int r, int c) {
        int p = this.cells[r][c];
        int[][] dirs = new int[][]{{0, 1}, {1, 0}, {1, 1}, {1, -1}};

        for (int[] d : dirs) {
            int n = 1;
            int sr = r;

            int sc;
            for (sc = c; in(sr - d[0], sc - d[1]) && this.cells[sr - d[0]][sc - d[1]] == p; sc -= d[1]) {
                sr -= d[0];
            }

            int er = r;

            int ec;
            for (ec = c; in(er + d[0], ec + d[1]) && this.cells[er + d[0]][ec + d[1]] == p; n++) {
                er += d[0];
                ec += d[1];
            }

            n = 1;
            int rr = sr;

            for (int cc = sc; rr != er || cc != ec; n++) {
                rr += d[0];
                cc += d[1];
            }

            if (n >= 4) {
                int[][] out = new int[4][];

                for (int i = 0; i < 4; i++) {
                    out[i] = new int[]{sr + d[0] * i, sc + d[1] * i};
                }

                return out;
            }
        }

        return null;
    }

    private static boolean in(int r, int c) {
        return r >= 0 && c >= 0 && r < 6 && c < 7;
    }

    public ConnectFour copy() {
        ConnectFour g = new ConnectFour();

        for (int r = 0; r < 6; r++) {
            g.cells[r] = (int[])this.cells[r].clone();
        }

        g.turn = this.turn;
        g.winner = this.winner;
        g.moves = this.moves;
        return g;
    }

    public int botMove(int depth, Random rnd) {
        int me = this.turn;
        int best = -1;
        int bestScore = Integer.MIN_VALUE;
        int[] order = new int[]{3, 2, 4, 1, 5, 0, 6};

        for (int col : order) {
            if (this.canDrop(col)) {
                ConnectFour g = this.copy();
                g.drop(col);
                int s = -negamax(g, depth - 1, -2147483647, Integer.MAX_VALUE, 3 - me) + (rnd == null ? 0 : rnd.nextInt(3));
                if (s > bestScore) {
                    bestScore = s;
                    best = col;
                }
            }
        }

        return best;
    }

    private static int negamax(ConnectFour g, int depth, int alpha, int beta, int player) {
        if (g.winner == 3) {
            return 0;
        }

        if (g.winner != 0) {
            return g.winner == player ? 100000 + depth : -100000 - depth;
        }

        if (depth == 0) {
            return g.score(player) - g.score(3 - player);
        }

        int[] order = new int[]{3, 2, 4, 1, 5, 0, 6};
        int best = -2147483647;

        for (int col : order) {
            if (g.canDrop(col)) {
                ConnectFour n = g.copy();
                n.drop(col);
                int v = -negamax(n, depth - 1, -beta, -alpha, 3 - player);
                best = Math.max(best, v);
                alpha = Math.max(alpha, v);
                if (alpha >= beta) {
                    break;
                }
            }
        }

        return best;
    }

    private int score(int p) {
        int s = 0;

        for (int r = 0; r < 6; r++) {
            if (this.cells[r][3] == p) {
                s += 3;
            }
        }

        int[][] dirs = new int[][]{{0, 1}, {1, 0}, {1, 1}, {1, -1}};

        for (int r = 0; r < 6; r++) {
            for (int c = 0; c < 7; c++) {
                for (int[] d : dirs) {
                    int er = r + 3 * d[0];
                    int ec = c + 3 * d[1];
                    if (in(er, ec)) {
                        int mine = 0;
                        int empty = 0;

                        for (int i = 0; i < 4; i++) {
                            int v = this.cells[r + i * d[0]][c + i * d[1]];
                            if (v == p) {
                                mine++;
                            } else if (v == 0) {
                                empty++;
                            }
                        }

                        if (mine == 3 && empty == 1) {
                            s += 8;
                        } else if (mine == 2 && empty == 2) {
                            s += 2;
                        }
                    }
                }
            }
        }

        return s;
    }
}
