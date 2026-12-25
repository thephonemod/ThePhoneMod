package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.games.Sweeper;
import java.util.List;

abstract class SweeperScreens extends MineScreens {
    static final int SWEEPER_COLOR = 0xFF3E9B3A;
    private static final int[] NUMBER_COLORS = new int[]{0, 0xFF1E5BD8, 0xFF2E8B2E, 0xFFD32F2F, 0xFF283593, 0xFF8B1A1A, 0xFF00838F, 0xFF202020, 0xFF707070};
    public Sweeper sweeper;
    boolean sweeperFlagMode;
    private boolean sweeperRewarded;
    private int boardX;
    private int boardY;
    private int boardCell;

    private Sweeper sweeperGame() {
        if (this.sweeper == null) {
            this.newSweeper(Sweeper.Level.values()[Math.max(0, Math.min(2, Config.sweeperLevel))]);
        }

        return this.sweeper;
    }

    void newSweeper(Sweeper.Level level) {
        this.sweeper = new Sweeper(level, System.nanoTime());
        this.sweeperRewarded = false;
        this.sweeperFlagMode = false;
        if (Config.sweeperLevel != level.ordinal()) {
            Config.sweeperLevel = level.ordinal();
            Config.save();
        }
    }

    static int sweeperBest(Sweeper.Level l) {
        return switch (l) {
            case EASY -> Config.sweeperEasy;
            case MEDIUM -> Config.sweeperMedium;
            case HARD -> Config.sweeperHard;
        };
    }

    static String sweeperTime(int tenths) {
        return tenths <= 0 ? "-" : tenths / 10 + "." + tenths % 10 + "s";
    }

    void drawSweeper(Gfx g) {
        Sweeper s = this.sweeperGame();
        long now = System.currentTimeMillis();
        int top = this.header(g, "Sweeper", true);
        Sweeper.Level[] levels = Sweeper.Level.values();
        int lw = (this.sw - 12 - 4) / 3;

        for (int i = 0; i < levels.length; i++) {
            Sweeper.Level l = levels[i];
            this.button(g, this.sx + 6 + i * (lw + 2), top + 2, lw, 11, l.label, l == s.level ? 0xFF3E9B3A : 0xFF2A2A32, -1, () -> this.newSweeper(l));
        }

        int by = top + 16;
        g.textScaled(String.valueOf(s.creepersLeft()), this.sx + 8, by + 3, 0.8F, 0xFFFF6B6B);
        String t = String.valueOf((int)s.seconds(now));
        g.textScaled(t, this.sx + this.sw - 8 - this.font().width(t) * 0.8F, by + 3, 0.8F, 0xFFFFD54F);
        int fx = this.sx + this.sw / 2;
        creeperFace(g, fx - 6, by, 12, s.state == Sweeper.State.LOST ? 0xFFD84A4A : (s.state == Sweeper.State.WON ? 0xFFFFD54F : 0xFF5DBB4C));
        this.hit(fx - 8, by - 1, fx + 8, by + 13, () -> this.newSweeper(s.level));
        int boardTop = by + 16;
        int boardBottom = this.sy + this.sh - 24;
        int cell = Math.max(6, Math.min((this.sw - 8) / s.cols, (boardBottom - boardTop) / s.rows));
        int bw = cell * s.cols;
        int bh = cell * s.rows;
        int bx = this.sx + (this.sw - bw) / 2;
        int byy = boardTop;
        this.boardX = bx;
        this.boardY = byy;
        this.boardCell = cell;
        g.fill(bx - 1, byy - 1, bx + bw + 1, byy + bh + 1, 0xFF2B4A1E);
        float numScale = Math.min(1.0F, cell / 10.0F);

        for (int i = 0; i < s.cols * s.rows; i++) {
            int x = bx + i % s.cols * cell;
            int y = byy + i / s.cols * cell;
            boolean showCreeper = s.creeper(i) && (s.open(i) || s.state == Sweeper.State.LOST && !s.flagged(i));
            if (!s.open(i) && !showCreeper) {
                g.fill(x, y, x + cell, y + cell, 0xFF5DA03A);
                g.fill(x, y, x + cell, y + 1, 0xFF86C95A);
                g.fill(x, y, x + 1, y + cell, 0xFF86C95A);
                g.fill(x, y + cell - 1, x + cell, y + cell, 0xFF3E7526);
                g.fill(x + cell - 1, y, x + cell, y + cell, 0xFF3E7526);
                if (s.flagged(i)) {
                    flag(g, x, y, cell);
                    if (s.state == Sweeper.State.LOST && !s.creeper(i)) {
                        for (int k = 1; k < cell - 1; k++) {
                            g.fill(x + k, y + k, x + k + 1, y + k + 1, 0xFFFF1744);
                            g.fill(x + cell - 1 - k, y + k, x + cell - k, y + k + 1, 0xFFFF1744);
                        }
                    }
                }
            } else {
                g.fill(x, y, x + cell, y + cell, i == s.boom ? 0xFFE53935 : 0xFFD9C49B);
                g.fill(x, y, x + cell, y + 1, 0xFFC2AC82);
                g.fill(x, y, x + 1, y + cell, 0xFFC2AC82);
                if (showCreeper) {
                    creeperFace(g, x + 1, y + 1, cell - 2, 0xFF4CAF50);
                } else if (s.near(i) > 0) {
                    this.centeredScaled(
                        g, "§l" + s.near(i), x + cell / 2 + 1, y + (cell - Math.round(8.0F * numScale)) / 2 + 1, numScale, NUMBER_COLORS[s.near(i)]
                    );
                }
            }

            int at = i;
            this.hitButton(x, y, x + cell, y + cell, 0, () -> {
                if (this.sweeperFlagMode && !s.open(at) && s.state != Sweeper.State.READY) {
                    s.toggleFlag(at);
                } else {
                    s.dig(at, System.currentTimeMillis());
                }

                this.afterSweep(s);
            });
            this.hitButton(x, y, x + cell, y + cell, 1, () -> s.toggleFlag(at));
        }

        int fy = this.sy + this.sh - 20;
        if (s.over()) {
            boolean won = s.state == Sweeper.State.WON;
            String msg = won ? "Cleared in " + String.format("%.1f", s.seconds(now)) + "s!" : "Boom! Tap for a new field";
            this.button(g, this.sx + 6, fy, this.sw - 12, 13, msg, won ? 0xFFB8860B : 0xFF8B1A1A, -1, () -> this.newSweeper(s.level));
        } else {
            int half = (this.sw - 14) / 2;
            this.button(g, this.sx + 6, fy, half, 13, "Dig", this.sweeperFlagMode ? 0xFF2A2A32 : 0xFF3E9B3A, -1, () -> this.sweeperFlagMode = false);
            this.button(g, this.sx + 8 + half, fy, half, 13, "Flag", this.sweeperFlagMode ? 0xFFD32F2F : 0xFF2A2A32, -1, () -> this.sweeperFlagMode = true);
        }

        String best = "Best " + sweeperTime(sweeperBest(s.level));
        this.centeredScaled(g, best, this.sx + this.sw / 2, fy - 8, 0.6F, 0xFF9A9AA4);
    }

    private void afterSweep(Sweeper s) {
        if (s.state == Sweeper.State.WON && !this.sweeperRewarded) {
            this.sweeperRewarded = true;
            int tenths = Math.max(1, Math.round(s.seconds(System.currentTimeMillis()) * 10.0F));
            int best = sweeperBest(s.level);
            boolean record = best == 0 || tenths < best;
            if (record) {
                switch (s.level) {
                    case EASY:
                        Config.sweeperEasy = tenths;
                        break;
                    case MEDIUM:
                        Config.sweeperMedium = tenths;
                        break;
                    case HARD:
                        Config.sweeperHard = tenths;
                }
            }

            Config.coins = Config.coins + s.level.coins;
            Config.coinsEarned = Config.coinsEarned + s.level.coins;
            Config.save();
            this.toast((record ? "New best! " : "Cleared! ") + "+" + s.level.coins + " coins");
        }
    }

    static void creeperFace(Gfx g, int x, int y, int size, int skin) {
        g.fill(x, y, x + size, y + size, skin);
        float p = size / 8.0F;
        int dark = 0xFF102010;
        g.fill(x + Math.round(p), y + Math.round(2.0F * p), x + Math.round(3.0F * p), y + Math.round(4.0F * p), dark);
        g.fill(x + Math.round(5.0F * p), y + Math.round(2.0F * p), x + Math.round(7.0F * p), y + Math.round(4.0F * p), dark);
        g.fill(x + Math.round(3.0F * p), y + Math.round(4.0F * p), x + Math.round(5.0F * p), y + Math.round(7.0F * p), dark);
        g.fill(x + Math.round(2.0F * p), y + Math.round(5.0F * p), x + Math.round(3.0F * p), y + Math.round(8.0F * p), dark);
        g.fill(x + Math.round(5.0F * p), y + Math.round(5.0F * p), x + Math.round(6.0F * p), y + Math.round(8.0F * p), dark);
    }

    private static void flag(Gfx g, int x, int y, int cell) {
        float p = cell / 10.0F;
        g.fill(x + Math.round(4.0F * p), y + Math.round(2.0F * p), x + Math.round(5.0F * p) + 1, y + Math.round(8.0F * p), 0xFF5D4037);
        g.fill(x + Math.round(5.0F * p), y + Math.round(2.0F * p), x + Math.round(8.0F * p), y + Math.round(5.0F * p), 0xFFE53935);
        g.fill(x + Math.round(3.0F * p), y + Math.round(8.0F * p), x + Math.round(7.0F * p), y + Math.round(9.0F * p), 0xFF3E2723);
    }

    public double[] debugSweeperCell(int i) {
        Sweeper s = this.sweeper;
        return s == null
            ? null
            : new double[]{this.boardX + i % s.cols * this.boardCell + this.boardCell / 2.0, this.boardY + i / s.cols * this.boardCell + this.boardCell / 2.0};
    }

    public Sweeper debugSweeper(int level, long seed) {
        this.sweeper = new Sweeper(Sweeper.Level.values()[level], seed);
        this.sweeperRewarded = false;
        return this.sweeper;
    }

    public void debugSweepAfter() {
        this.afterSweep(this.sweeper);
    }

    public void debugSweeperFlagMode(boolean on) {
        this.sweeperFlagMode = on;
    }

    static List<String> sweeperHelp() {
        return List.of("Tap to dig. Numbers count the creepers next to a tile.", "Right-click or use Flag to mark a creeper.");
    }
}
