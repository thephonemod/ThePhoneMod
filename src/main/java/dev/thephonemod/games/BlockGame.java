package dev.thephonemod.games;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class BlockGame {
    public static final int SIZE = 8;
    private static final String[] SHAPES = new String[]{
        "#",
        "##",
        "#/#",
        "###",
        "#/#/#",
        "####",
        "#/#/#/#",
        "#####",
        "#/#/#/#/#",
        "##/##",
        "###/###/###",
        "###/###",
        "##/##/##",
        "##/#.",
        "##/.#",
        "#./##",
        ".#/##",
        "###/#..",
        "###/..#",
        "#../###",
        "..#/###",
        "#./#./##",
        ".#/.#/##",
        "##/#./#.",
        "##/.#/.#",
        "###/.#.",
        ".#./###",
        "#./##/#.",
        ".#/##/.#",
        "##./.##",
        ".##/##.",
        "#./##/.#",
        ".#/##/#.",
        "#../#../###",
        "..#/..#/###",
        "###/#../#..",
        "###/..#/..#"
    };
    public static final int COLORS = 7;
    private final int[][] board = new int[8][8];
    private final Piece[] tray = new Piece[3];
    private final Random random;
    private int score;
    private int streak;
    private int linesCleared;
    private int moves;
    private boolean over;
    private final List<Integer> lastRows = new ArrayList<>();
    private final List<Integer> lastCols = new ArrayList<>();
    private long lastClearAt;

    public BlockGame(long seed) {
        this.random = new Random(seed);
        this.deal();
    }

    public static Piece parse(String shape, int color) {
        List<int[]> cells = new ArrayList<>();
        String[] rows = shape.split("/");

        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                if (rows[y].charAt(x) == '#') {
                    cells.add(new int[]{x, y});
                }
            }
        }

        return new Piece(cells.toArray(new int[0][]), color);
    }

    private void deal() {
        for (int i = 0; i < 3; i++) {
            this.tray[i] = parse(SHAPES[this.random.nextInt(SHAPES.length)], 1 + this.random.nextInt(7));
        }
    }

    public int cell(int x, int y) {
        return this.board[y][x];
    }

    public Piece tray(int i) {
        return this.tray[i];
    }

    public int score() {
        return this.score;
    }

    public int streak() {
        return this.streak;
    }

    public int linesCleared() {
        return this.linesCleared;
    }

    public int moves() {
        return this.moves;
    }

    public boolean over() {
        return this.over;
    }

    public List<Integer> lastRows() {
        return this.lastRows;
    }

    public List<Integer> lastCols() {
        return this.lastCols;
    }

    public long lastClearAt() {
        return this.lastClearAt;
    }

    public boolean fits(Piece p, int x, int y) {
        for (int[] c : p.cells) {
            int cx = x + c[0];
            int cy = y + c[1];
            if (cx < 0 || cy < 0 || cx >= 8 || cy >= 8 || this.board[cy][cx] != 0) {
                return false;
            }
        }

        return true;
    }

    public boolean fitsAnywhere(Piece p) {
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                if (this.fits(p, x, y)) {
                    return true;
                }
            }
        }

        return false;
    }

    public boolean place(int i, int x, int y) {
        Piece p = this.tray[i];
        if (!this.over && p != null && this.fits(p, x, y)) {
            for (int[] c : p.cells) {
                this.board[y + c[1]][x + c[0]] = p.color;
            }

            this.tray[i] = null;
            this.moves++;
            this.score = this.score + p.cells.length;
            this.lastRows.clear();
            this.lastCols.clear();

            for (int r = 0; r < 8; r++) {
                boolean full = true;

                for (int c = 0; c < 8 && full; c++) {
                    full = this.board[r][c] != 0;
                }

                if (full) {
                    this.lastRows.add(r);
                }
            }

            for (int c = 0; c < 8; c++) {
                boolean full = true;

                for (int r = 0; r < 8 && full; r++) {
                    full = this.board[r][c] != 0;
                }

                if (full) {
                    this.lastCols.add(c);
                }
            }

            int lines = this.lastRows.size() + this.lastCols.size();

            for (int r : this.lastRows) {
                for (int c = 0; c < 8; c++) {
                    this.board[r][c] = 0;
                }
            }

            for (int c : this.lastCols) {
                for (int r = 0; r < 8; r++) {
                    this.board[r][c] = 0;
                }
            }

            if (lines > 0) {
                this.streak++;
                this.linesCleared += lines;
                this.score = this.score + 10 * lines * lines * this.streak;
                this.lastClearAt = System.currentTimeMillis();
            } else {
                this.streak = 0;
            }

            if (this.tray[0] == null && this.tray[1] == null && this.tray[2] == null) {
                this.deal();
            }

            this.over = true;

            for (Piece q : this.tray) {
                if (q != null && this.fitsAnywhere(q)) {
                    this.over = false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    public void debugSetTray(int i, String shape, int color) {
        this.tray[i] = parse(shape, color);
        this.over = false;
    }

    public void debugSet(int x, int y, int color) {
        this.board[y][x] = color;
    }

    public record Piece(int[][] cells, int color) {
        public int width() {
            int w = 0;

            for (int[] c : this.cells) {
                w = Math.max(w, c[0] + 1);
            }

            return w;
        }

        public int height() {
            int h = 0;

            for (int[] c : this.cells) {
                h = Math.max(h, c[1] + 1);
            }

            return h;
        }
    }
}
