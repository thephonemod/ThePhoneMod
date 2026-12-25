package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.games.Battle;
import dev.thephonemod.games.BeatHop;
import dev.thephonemod.games.BlockGame;
import dev.thephonemod.games.CardsOnline;
import dev.thephonemod.games.ChessOnline;
import dev.thephonemod.games.Digger;
import dev.thephonemod.games.FlapGame;
import dev.thephonemod.games.FourOnline;
import dev.thephonemod.games.Rewards;
import dev.thephonemod.games.RunGame;
import dev.thephonemod.games.Sketch;
import dev.thephonemod.games.SnakeGame;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

abstract class GameScreens extends SiegeScreens {
    private BlockGame blocks;
    private int blockPick = -1;
    private int blockX;
    private int blockY;
    private int blockCell;
    private int trayY;
    private int trayH;
    private BlockGame blocksPaid;
    private int blocksCoins;
    static final int HOME_TOP = 66;
    static final int HOME_ROW_GAP = 17;
    private static final int[] BLOCK_COLORS = new int[]{0, 0xFFFF5E57, 0xFFFFA62B, 0xFFFFD43B, 0xFF4CD97B, 0xFF2EC4F1, 0xFF5B7CFA, 0xFFC86BFA};
    private static final String[] GAME_NAMES = new String[]{
        "Blocks",
        "Stacker",
        "Snake",
        "Chicken Flap",
        "Mine Dash",
        "Mob Siege",
        "Chess",
        "Gem Digger",
        "Beat Hop",
        "Creeper Sweeper",
        "Connect Four",
        "Sketch",
        "Purrzle",
        "Keybeat",
        "Tower Tussle"
    };
    private static final PhoneUiBase.App[] GAME_APPS = new PhoneUiBase.App[]{
        PhoneUiBase.App.BLOCKS,
        PhoneUiBase.App.STACKER,
        PhoneUiBase.App.SNAKE,
        PhoneUiBase.App.FLAP,
        PhoneUiBase.App.RUN,
        PhoneUiBase.App.SIEGE,
        PhoneUiBase.App.CHESS,
        PhoneUiBase.App.DIGGER,
        PhoneUiBase.App.HOP,
        PhoneUiBase.App.SWEEPER,
        PhoneUiBase.App.CONNECT4,
        PhoneUiBase.App.SKETCH,
        PhoneUiBase.App.PURRZLE,
        PhoneUiBase.App.RHYTHM,
        PhoneUiBase.App.CARDS
    };
    static final int[] GAME_COLORS = new int[]{
        0xFFAF52DE,
        0xFFFF375F,
        0xFF2E9E4F,
        0xFF4FB3F0,
        0xFF8A5A2B,
        0xFF5C6B7A,
        0xFF6B4A2B,
        0xFF1F8A8A,
        0xFFE0457B,
        0xFF3E9B3A,
        0xFF1E5FD8,
        0xFF00A86B,
        0xFFE0913A,
        0xFF7B4FE0,
        0xFF2E7DA8
    };
    float iconFade = 1.0F;
    private FlapGame flap;
    private FlapGame flapPaid;
    private long flapNanos;
    private int flapCoins;
    private static final String[] CHICKEN = new String[]{
        "....RR....",
        "...WWWW...",
        "...WWKWOO.",
        "...WWWWOO.",
        "WW.WWWWR..",
        "WWWWWWWR..",
        "WWWWWWWW..",
        ".WWWWWWW..",
        "..WWWWW...",
        "...L..L...",
        "..LL.LL..."
    };
    private static final String[] WING_UP = new String[]{"GG..", "GGG.", ".GGG"};
    private static final String[] WING_DOWN = new String[]{".GGG", "GGG.", "GG.."};
    private RunGame run;
    private RunGame runPaid;
    private long runNanos;
    private int runCoins;
    private SnakeGame snake;
    private long snakeNanos;
    private SnakeGame snakePaid;
    private int snakeCoins;
    private static final int SNAKE_GREEN = 0xFF34C759;
    private static final int SNAKE_DARK = 0xFF1E8C3E;

    public void debugBlocks(long seed) {
        this.blocks = new BlockGame(seed);
        this.blockPick = -1;
        this.go(PhoneUiBase.App.BLOCKS);
    }

    public BlockGame debugBlockGame() {
        return this.blocks;
    }

    public float[] debugBlocksAt(int x, int y) {
        return y < 0
            ? new float[]{this.sx + this.sw * (x * 2 + 1) / 6.0F, this.trayY + this.trayH / 2.0F}
            : new float[]{this.blockX + (x + 0.5F) * this.blockCell, this.blockY + (y + 0.5F) * this.blockCell};
    }

    private float[] cursorOnPhone() {
        if (this.lastMouseX < 0) {
            return null;
        } else {
            return HandPhone.handMode() ? HandPhone.toPhone(this.lastMouseX, this.lastMouseY) : new float[]{this.lastMouseX, this.lastMouseY};
        }
    }

    private void blockSquare(Gfx g, int x, int y, int size, int color) {
        g.fill(x, y, x + size, y + size, color);
        if (size >= 5) {
            g.fill(x, y, x + size, y + 1, lerpColor(color, -1, 0.45F));
            g.fill(x, y + size - 1, x + size, y + size, lerpColor(color, 0xFF000000, 0.35F));
        }
    }

    private int[] blockCellAt(float px, float py) {
        int cx = (int)Math.floor((px - this.blockX) / this.blockCell);
        int cy = (int)Math.floor((py - this.blockY) / this.blockCell);
        return cx >= 0 && cy >= 0 && cx < 8 && cy < 8 ? new int[]{cx, cy} : null;
    }

    private static int[] anchor(BlockGame.Piece p, int cx, int cy) {
        return new int[]{cx - (p.width() - 1) / 2, cy - (p.height() - 1) / 2};
    }

    void drawBlocks(Gfx g) {
        if (this.blocks == null) {
            this.blocks = new BlockGame(System.nanoTime());
        }

        BlockGame game = this.blocks;
        int top = this.header(g, "Blocks", true);
        if (game.score() > Config.blocksBest) {
            Config.blocksBest = game.score();
            Config.save();
        }

        this.centeredScaled(g, String.valueOf(game.score()), this.sx + this.sw / 2, top + 5, 2.0F, -1);
        String sub = "Best " + Config.blocksBest + (game.streak() > 1 ? "   Streak x" + game.streak() : "");
        this.centeredScaled(g, sub, this.sx + this.sw / 2, top + 24, 0.75F, game.streak() > 1 ? 0xFFFFD43B : 0xFF9A9AA4);
        int n = 8;
        int cell = Math.max(4, Math.min((this.sw - 14) / n, (this.sh - 150) / n));
        this.blockCell = cell;
        this.blockX = this.sx + (this.sw - cell * n) / 2;
        this.blockY = top + 36;
        roundRect(g, this.blockX - 3, this.blockY - 3, cell * n + 6, cell * n + 6, 5, 0xFF1A1B26);

        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int px = this.blockX + x * cell;
                int py = this.blockY + y * cell;
                int c = game.cell(x, y);
                if (c == 0) {
                    g.fill(px + 1, py + 1, px + cell - 1, py + cell - 1, 0xFF252736);
                } else {
                    this.blockSquare(g, px + 1, py + 1, cell - 2, BLOCK_COLORS[c]);
                }
            }
        }

        BlockGame.Piece held = this.blockPick >= 0 ? game.tray(this.blockPick) : null;
        if (held == null) {
            this.blockPick = -1;
        }

        float[] cur = this.cursorOnPhone();
        int[] over = held != null && cur != null ? this.blockCellAt(cur[0], cur[1]) : null;
        if (held != null && over != null) {
            int[] a = anchor(held, over[0], over[1]);
            boolean ok = game.fits(held, a[0], a[1]);

            for (int[] c : held.cells()) {
                int x = a[0] + c[0];
                int y = a[1] + c[1];
                if (x >= 0 && y >= 0 && x < n && y < n) {
                    int px = this.blockX + x * cell;
                    int py = this.blockY + y * cell;
                    g.fill(px + 1, py + 1, px + cell - 1, py + cell - 1, ok ? BLOCK_COLORS[held.color()] & 16777215 | -1728053248 : -1996539088);
                }
            }
        }

        long since = System.currentTimeMillis() - game.lastClearAt();
        if (since < 350L) {
            int a = (int)(200.0F * (1.0F - (float)since / 350.0F));

            for (int r : game.lastRows()) {
                g.fill(this.blockX, this.blockY + r * cell, this.blockX + n * cell, this.blockY + (r + 1) * cell, a << 24 | 16777215);
            }

            for (int c : game.lastCols()) {
                g.fill(this.blockX + c * cell, this.blockY, this.blockX + (c + 1) * cell, this.blockY + n * cell, a << 24 | 16777215);
            }
        }

        this.hit(this.blockX, this.blockY, this.blockX + n * cell, this.blockY + n * cell, () -> {
            BlockGame.Piece p = this.blockPick >= 0 ? game.tray(this.blockPick) : null;
            int[] at = p == null ? null : this.blockCellAt((float)this.clickX, (float)this.clickY);
            if (at != null) {
                int[] a = anchor(p, at[0], at[1]);
                int linesBefore = game.linesCleared();
                if (game.place(this.blockPick, a[0], a[1])) {
                    this.blockPick = -1;
                    if (game.linesCleared() > linesBefore) {
                        Rewards.onBlocksLines(game.linesCleared() - linesBefore);
                    }
                } else {
                    this.toast("Doesn't fit there");
                }
            }
        });
        this.trayY = this.blockY + n * cell + 10;
        this.trayH = Math.max(24, this.sy + this.sh - 14 - this.trayY);
        int slotW = this.sw / 3;
        int mini = Math.max(3, Math.min(cell * 4 / 5, Math.min((slotW - 4) / 5, (this.trayH - 4) / 5)));

        for (int i = 0; i < 3; i++) {
            int slotX = this.sx + i * slotW;
            BlockGame.Piece p = game.tray(i);
            if (this.blockPick == i) {
                roundRect(g, slotX + 3, this.trayY, slotW - 6, this.trayH, 6, 0xFF2A3350);
            }

            if (p != null) {
                boolean usable = game.fitsAnywhere(p);
                int pw = p.width() * mini;
                int ph = p.height() * mini;
                int ox = slotX + (slotW - pw) / 2;
                int oy = this.trayY + (this.trayH - ph) / 2;

                for (int[] c : p.cells()) {
                    this.blockSquare(g, ox + c[0] * mini, oy + c[1] * mini, mini - 1, usable ? BLOCK_COLORS[p.color()] : 0xFF4A4A55);
                }

                int slot = i;
                this.hit(slotX, this.trayY, slotX + slotW, this.trayY + this.trayH, () -> this.blockPick = this.blockPick == slot ? -1 : slot);
            }
        }

        if (this.blockPick < 0 && !game.over()) {
            this.centeredScaled(g, "Tap a piece, then tap the board", this.sx + this.sw / 2, this.trayY - 8, 0.6F, 0xFF5E5E68);
        }

        if (game.over()) {
            this.blockPick = -1;
            if (this.blocksPaid != game) {
                this.blocksPaid = game;
                this.blocksCoins = Rewards.blocksOver(game.score());
            }

            int bw = this.sw - 30;
            int bh = 64;
            int bx = this.sx + 15;
            int by = this.blockY + (n * cell - bh) / 2;
            roundRect(g, bx, by, bw, bh, 8, -300607970);
            this.centered(g, "§lNo moves left", this.sx + this.sw / 2, by + 8, -1);
            this.centeredScaled(
                g,
                "Score " + game.score() + (game.score() >= Config.blocksBest && game.score() > 0 ? "  New best!" : "") + "  +" + this.blocksCoins + " coins",
                this.sx + this.sw / 2,
                by + 22,
                0.75F,
                0xFF9A9AA4
            );
            this.button(g, bx + 12, by + 38, bw - 24, 16, "Play again", 0xFF2F7CF6, -1, () -> {
                this.blocks = new BlockGame(System.nanoTime());
                this.blockPick = -1;
            });
        }
    }

    private static String[] gameGlyph(int i) {
        return switch (i) {
            case 0 -> Icons.BLOCKS;
            case 1 -> Icons.STACKER;
            case 2 -> Icons.SNAKE;
            case 3 -> Icons.CHICKEN;
            case 4 -> Icons.CART;
            default -> Icons.SIEGE;
            case 6 -> Icons.KNIGHT;
            case 7 -> Icons.GEM;
            case 8 -> Icons.HOP;
            case 9 -> Icons.CREEPER;
            case 10 -> Icons.GRID;
            case 11 -> Icons.NOTE;
            case 12 -> Icons.CAT;
            case 13 -> Icons.KEYS4;
            case 14 -> Icons.CARDS;
        };
    }

    int faded(int c) {
        return this.iconFade >= 1.0F ? c : Math.round((c >>> 24) * this.iconFade) << 24 | c & 16777215;
    }

    void appIcon(Gfx g, int x, int y, int size, int color) {
        roundRect(g, x, y + 1, size, size, 8, this.faded(lerpColor(color, 0xFF000000, 0.45F)));
        roundRect(g, x, y, size, size, 8, this.faded(color));
        roundRect(g, x + 2, y + 1, size - 4, size / 2 - 1, 6, this.faded(536870911));
        g.fill(x + 3, y + 1, x + size - 3, y + 2, this.faded(872415231));
    }

    void drawFolderIcon(Gfx g, int x, int y, int size) {
        roundRect(g, x, y, size, size, 8, this.faded(1442840575));
        roundRect(g, x + 1, y + 1, size - 2, size - 2, 7, this.faded(857743400));
        int m = Math.max(2, size / 10);
        int cell = (size - m * 3) / 2;

        for (int i = 0; i < 4; i++) {
            int cx = x + m + i % 2 * (cell + m);
            int cy = y + m + i / 2 * (cell + m);
            int k = i == 3 ? 4 : (i == 2 ? 3 : i);
            roundRect(g, cx, cy, cell, cell, 3, this.faded(GAME_COLORS[k]));
            Icons.centered(g, gameGlyph(k), cx + cell / 2.0F, cy + cell / 2.0F, Math.max(4, Math.round(cell * 0.7F)), this.faded(-1));
        }
    }

    void drawGames(Gfx g) {
        int top0 = this.header(g, "Games", true);
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top0, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int top = top0 - this.scroll;
        int icon = Math.min(30, (this.sw - 40) / 3);
        int gap = (this.sw - icon * 3) / 4;
        int gameRows = (GAME_NAMES.length + 2) / 3;
        roundRect(g, this.sx + 4, top + 2, this.sw - 8, gameRows * (icon + 17) + 14, 10, 587202559);

        for (int i = 0; i < GAME_NAMES.length; i++) {
            int col = i % 3;
            int row = i / 3;
            int x = this.sx + gap + col * (icon + gap);
            int y = top + 9 + row * (icon + 17);
            this.appIcon(g, x, y, icon, GAME_COLORS[i]);
            Icons.centered(g, gameGlyph(i), x + icon / 2.0F, y + icon / 2.0F, Math.round(icon * 0.6F), -1);
            String n = GAME_NAMES[i];
            this.centeredScaled(g, n, x + icon / 2, y + icon + 3, Math.min(0.75F, (float)(icon + gap - 2) / Math.max(1, this.font().width(n))), -1);
            PhoneUiBase.App target = GAME_APPS[i];
            this.hit(x - 2, y - 2, x + icon + 2, y + icon + 12, () -> this.go(target));
            if (target == PhoneUiBase.App.CHESS && !ChessOnline.invites.isEmpty()) {
                circle(g, x + icon - 2, y + 2, 6, 0xFFFF3B30);
                this.centeredScaled(g, String.valueOf(Math.min(9, ChessOnline.invites.size())), x + icon - 2, y - 1, 0.75F, -1);
            }

            int partyInvites = target == PhoneUiBase.App.CONNECT4
                ? FourOnline.invites.size()
                : (target == PhoneUiBase.App.SKETCH ? Sketch.invites.size() : (target == PhoneUiBase.App.CARDS ? CardsOnline.invites.size() : 0));
            if (partyInvites > 0) {
                circle(g, x + icon - 2, y + 2, 6, 0xFFFF3B30);
                this.centeredScaled(g, String.valueOf(Math.min(9, partyInvites)), x + icon - 2, y - 1, 0.75F, -1);
            }

            if (target == PhoneUiBase.App.STACKER && !Battle.invites.isEmpty()) {
                circle(g, x + icon - 2, y + 2, 6, 0xFFFF3B30);
                this.centeredScaled(g, String.valueOf(Math.min(9, Battle.invites.size())), x + icon - 2, y - 1, 0.75F, -1);
            }
        }

        int y = top + gameRows * (icon + 17) + 24;
        g.textScaled("§lBests", this.sx + 8, y, 0.8F, -1);
        y += 11;
        String[][] bests = new String[][]{
            {"Blocks", String.valueOf(Config.blocksBest)},
            {"Snake", String.valueOf(Config.snakeBest)},
            {"Chicken Flap", String.valueOf(Config.flapBest)},
            {"Mine Dash", String.valueOf(Config.runBest)},
            {"Mob Siege", siegeProgress()},
            {"Chess wins", String.valueOf(Config.chessWins)},
            {"Gems dug", Digger.format(Digger.total)},
            {"Beat Hop levels", Config.hopDone() + "/" + BeatHop.LEVELS.size()},
            {"Sweeper best (easy)", SweeperScreens.sweeperTime(Config.sweeperEasy)},
            {"Tower Tussle wins", String.valueOf(Config.gameInt("cards.wins", 0))}
        };

        for (String[] b : bests) {
            g.textScaled(b[0], this.sx + 10, y, 0.7F, 0xFF9A9AA4);
            g.textScaled(b[1], this.sx + this.sw - 10 - this.font().width(b[1]) * 0.7F, y, 0.7F, 0xFFFFD54F);
            y += 9;
        }

        g.textScaled("Coins: " + Config.coins, this.sx + 10, y + 3, 0.7F, 0xFFFFD54F);
        y += 16;
        g.endScissor();
        int content = y + this.scroll - top0;
        this.scroll = Math.max(0, Math.min(this.scroll, content - (bottom - top0)));
        this.clipHits(firstHit, top0, bottom);
        if (content > bottom - top0) {
            int track = bottom - top0;
            int bar = Math.max(12, track * track / content);
            int by = top0 + (track - bar) * this.scroll / Math.max(1, content - track);
            g.fill(this.sx + this.sw - 3, by, this.sx + this.sw - 1, by + bar, 1442840575);
        }
    }

    private void gameOverCard(Gfx g, int bx, int by, int bw, int bh, int score, boolean best, String detail, Runnable again) {
        g.fill(bx, by, bx + bw, by + bh, -1879048192);
        int cw = this.sw - 20;
        int ch = 70;
        int cx0 = this.sx + 10;
        int cy0 = by + bh / 2 - ch / 2;
        roundRect(g, cx0, cy0, cw, ch, 8, -267053538);
        this.centered(g, "§lGame over", this.sx + this.sw / 2, cy0 + 6, -1);
        this.centeredScaled(g, String.valueOf(score), this.sx + this.sw / 2, cy0 + 18, 1.4F, best ? 0xFFFFD54F : -1);
        this.centeredScaled(g, (best ? "New best!  " : "") + detail, this.sx + this.sw / 2, cy0 + 34, 0.6F, best ? 0xFFFFD54F : 0xFF9A9AA4);
        int half = (cw - 18) / 2;
        this.button(g, cx0 + 6, cy0 + ch - 20, half, 14, "Again", 0xFF2F7CF6, -1, again);
        this.button(g, cx0 + 12 + half, cy0 + ch - 20, half, 14, "Done", 0xFF3A3A42, -1, this::goBack);
    }

    private void startFlap() {
        this.flap = new FlapGame(System.nanoTime());
        this.flapNanos = 0L;
        this.flapCoins = 0;
    }

    private boolean flapActive() {
        return this.app == PhoneUiBase.App.FLAP && Compat.phoneOpen() && this.flap != null && !this.flap.over();
    }

    boolean flapKey(int key) {
        if (this.app != PhoneUiBase.App.FLAP || this.flap == null) {
            return false;
        }

        if (key != 44 && key != 82 && key != 26) {
            if (this.flap.over() && key == 21) {
                this.startFlap();
                return true;
            } else {
                return false;
            }
        } else {
            if (this.flap.over()) {
                if (key == 44) {
                    this.startFlap();
                }
            } else {
                this.flap.flap();
            }

            return true;
        }
    }

    void drawFlap(Gfx g) {
        if (this.flap == null) {
            this.startFlap();
        }

        FlapGame game = this.flap;
        long now = System.nanoTime();
        long dt = this.flapNanos == 0L ? 0L : Math.min(100L, (now - this.flapNanos) / 1000000L);
        this.flapNanos = now;
        if (Compat.phoneOpen()) {
            game.update(dt);
        } else {
            this.flapNanos = 0L;
        }

        if (game.over() && this.flapPaid != game) {
            this.flapPaid = game;
            this.flapCoins = Rewards.flapOver(game);
        }

        int top = this.header(g, "Chicken Flap", true);
        float W = 100.0F;
        float H = 160.0F;
        float k = Math.min((this.sw - 8) / W, (this.sy + this.sh - 14 - top - 12) / H);
        int bw = Math.round(W * k);
        int bh = Math.round(H * k);
        int bx = this.sx + (this.sw - bw) / 2;
        int by = top + 2;
        g.scissor(bx, by, bx + bw, by + bh);

        for (int i = 0; i < 8; i++) {
            g.fill(bx, by + bh * i / 8, bx + bw, by + bh * (i + 1) / 8, lerpColor(0xFF6FB6F0, 0xFFC4E6FA, i / 7.0F));
        }

        float scroll = game.scroll();

        for (int i = 0; i < 4; i++) {
            float cx = ((i * 41 - scroll * 0.25F) % (W + 30.0F) + W + 30.0F) % (W + 30.0F) - 15.0F;
            int x = bx + Math.round(cx * k);
            int y = by + Math.round((12 + i * 23 % 45) * k);
            int cw = Math.round(16.0F * k);
            int ch = Math.round(4.0F * k);
            g.fill(x, y, x + cw, y + ch, -285212673);
            g.fill(x + cw / 4, y - ch / 2, x + cw * 3 / 4, y, -285212673);
        }

        float G = 146.0F;

        for (int i = 0; i < bw; i += 2) {
            float wx = i / k + scroll * 0.4F;
            float hh = 10.0F + 6.0F * (float)Math.sin(wx / 13.0F) + 4.0F * (float)Math.sin(wx / 5.3);
            g.fill(bx + i, by + Math.round((G - hh) * k), bx + i + 2, by + Math.round(G * k), 0xFF7CBF6A);
        }

        for (FlapGame.Pillar p : game.pillars()) {
            int x1 = bx + Math.round(p.x * k);
            int x2 = bx + Math.round((p.x + 17.0F) * k);
            int gt = by + Math.round(p.gapTop * k);
            int gb = by + Math.round((p.gapTop + p.gap) * k);
            int gy = by + Math.round(G * k);
            this.logColumn(g, x1, by - 2, x2, gt, true);
            this.logColumn(g, x1, gb, x2, gy, false);
            if (p.egg) {
                int ex = (x1 + x2) / 2;
                int ey = by + Math.round((p.gapTop + p.gap / 2.0F) * k);
                int er = Math.max(2, Math.round(2.6F * k));
                circle(g, ex, ey, er, 0xFFFFD60A);
                g.fill(ex - er / 2, ey - er / 2, ex, ey, -2896);
            }
        }

        int gy = by + Math.round(G * k);
        g.fill(bx, gy, bx + bw, by + bh, 0xFF7A5534);
        g.fill(bx, gy, bx + bw, gy + Math.max(2, Math.round(3.0F * k)), 0xFF5DA03A);
        int tile = Math.max(3, Math.round(5.0F * k));
        int off = Math.round(scroll * k) % (tile * 2);

        for (int x = bx - off; x < bx + bw; x += tile * 2) {
            g.fill(x, gy + Math.max(2, Math.round(3.0F * k)), x + tile, gy + Math.max(3, Math.round(4.5F * k)), 0xFF4C8A2F);
            g.fill(x + tile, gy + tile + 2, x + tile + Math.max(1, tile / 2), gy + tile + 2 + Math.max(1, tile / 2), 0xFF5E4027);
        }

        int px = Math.max(1, Math.round(1.1F * k));
        int cxp = bx + Math.round(30.0F * k) - px * 5;
        int cyp = by + Math.round(game.birdY() * k) - px * 6;
        IntUnaryOperator pal = c -> {
            return switch (c) {
                case 71 -> 0xFFD7D7D7;
                default -> game.over() ? 0xFFDDDDDD : -1;
                case 75 -> 0xFF111111;
                case 76 -> 0xFFF08A24;
                case 79 -> 0xFFFFA726;
                case 82 -> 0xFFE53935;
            };
        };
        sprite(g, CHICKEN, cxp, cyp, px, false, pal);
        boolean up = game.sinceFlap() < 140L || !game.started() && System.currentTimeMillis() / 200L % 2L == 0L;
        sprite(g, up ? WING_UP : WING_DOWN, cxp + px, cyp + px * (up ? 3 : 5), px, false, pal);
        g.endScissor();
        g.fill(bx - 1, by - 1, bx + bw + 1, by, 1426063360);
        String sc = String.valueOf(game.score());
        this.centeredScaled(g, sc, this.sx + this.sw / 2 + 1, by + 9, 1.6F, -2013265920);
        this.centeredScaled(g, sc, this.sx + this.sw / 2, by + 8, 1.6F, -1);
        g.textScaled("Best " + Math.max(Config.flapBest, game.score()) + (game.eggs() > 0 ? "   Eggs " + game.eggs() : ""), bx, by + bh + 3, 0.6F, 0xFF9A9AA4);
        if (!game.over()) {
            this.hit(bx, by, bx + bw, by + bh, game::flap);
        }

        if (!game.started() && !game.over()) {
            roundRect(g, bx + 6, by + bh / 2 + 10, bw - 12, 26, 6, -804253678);
            this.centeredScaled(g, "Tap or Space to flap", this.sx + this.sw / 2, by + bh / 2 + 14, 0.75F, -1);
            this.centeredScaled(g, "Fly between the logs", this.sx + this.sw / 2, by + bh / 2 + 24, 0.65F, 0xFF9A9AA4);
        } else if (!game.over() && !Compat.phoneOpen()) {
            this.centeredScaled(g, "Paused", this.sx + this.sw / 2, by + bh / 2, 1.0F, -1);
        }

        if (game.over()) {
            boolean best = game.score() > 0 && game.score() >= Config.flapBest;
            this.gameOverCard(g, bx, by, bw, bh, game.score(), best, game.score() + " logs  +" + this.flapCoins + " coins", this::startFlap);
        }
    }

    private void logColumn(Gfx g, int x1, int y1, int x2, int y2, boolean endAtBottom) {
        if (y2 > y1) {
            int w = x2 - x1;
            g.fill(x1, y1, x2, y2, 0xFF6B4F2A);

            for (int i = 1; i < 4; i++) {
                int x = x1 + w * i / 4;
                g.fill(x, y1, x + 1, y2, 0xFF54391C);
            }

            g.fill(x1, y1, x1 + 1, y2, 0xFF3F2A12);
            g.fill(x2 - 1, y1, x2, y2, 0xFF3F2A12);
            int cap = Math.max(3, w / 3);
            int cy1 = endAtBottom ? y2 - cap : y1;
            int cy2 = endAtBottom ? y2 : y1 + cap;
            g.fill(x1 - 1, cy1, x2 + 1, cy2, 0xFF6B4F2A);
            g.fill(x1, cy1 + 1, x2, cy2 - 1, 0xFFB8945A);
            g.fill(x1 + w / 4, cy1 + 1, x2 - w / 4, cy2 - 1, 0xFF9C7A45);
            g.fill(x1 + w / 2 - 1, cy1 + 1, x1 + w / 2 + 1, cy2 - 1, 0xFFB8945A);
        }
    }

    private void startRun() {
        this.run = new RunGame(System.nanoTime());
        this.runNanos = 0L;
        this.runCoins = 0;
    }

    private boolean runActive() {
        return this.app == PhoneUiBase.App.RUN && Compat.phoneOpen() && this.run != null && !this.run.over();
    }

    boolean runKey(int key) {
        if (this.app != PhoneUiBase.App.RUN || this.run == null) {
            return false;
        }

        if (!this.run.over()) {
            switch (key) {
                case 4:
                case 80:
                    this.run.move(-1);
                    break;
                case 7:
                case 79:
                    this.run.move(1);
                    break;
                case 22:
                case 81:
                    this.run.slide();
                    break;
                case 26:
                case 44:
                case 82:
                    this.run.jump();
                    break;
                default:
                    return false;
            }

            return true;
        } else {
            if (key != 21 && key != 44) {
                return false;
            }

            this.startRun();
            return true;
        }
    }

    void drawRun(Gfx g) {
        if (this.run == null) {
            this.startRun();
        }

        RunGame game = this.run;
        long now = System.nanoTime();
        long dt = this.runNanos == 0L ? 0L : Math.min(100L, (now - this.runNanos) / 1000000L);
        this.runNanos = now;
        if (Compat.phoneOpen()) {
            game.update(dt);
        } else {
            this.runNanos = 0L;
        }

        if (game.over() && this.runPaid != game) {
            this.runPaid = game;
            this.runCoins = Rewards.runOver(game);
        }

        int top = this.header(g, "Mine Dash", true);
        int bx = this.sx + 4;
        int bw = this.sw - 8;
        int by = top + 2;
        int bh = Math.max(80, this.sy + this.sh - 14 - by - 46);
        g.scissor(bx, by, bx + bw, by + bh);
        g.fill(bx, by, bx + bw, by + bh, 0xFF2B2B2E);
        int horizon = by + Math.round(bh * 0.3F);
        int bottom = by + bh + Math.round(bh * 0.08F);
        int cx = bx + bw / 2;
        float laneW = bw * 0.27F;

        for (int y = by; y < horizon; y++) {
            float s = (float)(horizon - y) / Math.max(1, horizon - by);
            g.fill(bx, y, bx + bw, y + 1, lerpColor(0xFF141416, 0xFF3A3A3E, s));
        }

        for (int y = horizon; y < by + bh; y++) {
            float s = (float)(y - horizon) / (bottom - horizon);
            int half = Math.round(1.75F * laneW * s);
            int stone = lerpColor(0xFF141416, 0xFF55555A, s);
            g.fill(bx, y, cx - half, y + 1, stone);
            g.fill(cx + half, y, bx + bw, y + 1, stone);
            g.fill(cx - half, y, cx + half, y + 1, lerpColor(0xFF201E1C, 0xFF6E655B, s));
        }

        float d0 = game.exactDistance();

        for (int i = 0; i < 24; i++) {
            float z = i * 2.0F - d0 % 2.0F;
            float s = runScale(z);
            int y = runY(z, horizon, bottom);
            int half = Math.round(1.75F * laneW * s);
            int c = lerpColor(0xFF101012, 0xFF3C3C40, s);
            g.fill(bx, y, cx - half, y + 1, c);
            g.fill(cx + half, y, bx + bw, y + 1, c);
        }

        g.fill(cx - 3, horizon - 5, cx + 3, horizon, 0xFF0E0E10);
        float dist = game.exactDistance();

        for (int i = 0; i < 40; i++) {
            float z = i * 1.5F - dist % 1.5F;
            float s = runScale(z);
            int y = runY(z, horizon, bottom);
            if (y >= horizon) {
                int th = Math.max(1, Math.round(0.18F * laneW * s));

                for (int l = -1; l <= 1; l++) {
                    int lx = Math.round(cx + l * laneW * s);
                    int hw = Math.round(0.42F * laneW * s);
                    g.fill(lx - hw, y - th, lx + hw, y, lerpColor(0xFF2A1D10, 0xFF7A5530, s));
                }
            }
        }

        for (int y = horizon; y < by + bh; y++) {
            float s = (float)(y - horizon) / (bottom - horizon);
            int rw = Math.max(1, Math.round(0.06F * laneW * s));
            int col = lerpColor(0xFF3A3A3A, 0xFFB0B0B5, s);

            for (int l = -1; l <= 1; l++) {
                for (int side = -1; side <= 1; side += 2) {
                    int x = Math.round(cx + (l + side * 0.3F) * laneW * s);
                    g.fill(x - rw / 2, y, x - rw / 2 + rw, y + 1, col);
                }
            }
        }

        for (int i = 0; i < 10; i++) {
            float z = i * 8.0F - dist % 8.0F + 2.0F;
            if (!(z < -0.5F)) {
                float s = runScale(z);
                int y = runY(z, horizon, bottom);
                int u = Math.max(1, Math.round(laneW * s));
                int hx = Math.round(1.75F * laneW * s);
                int post = Math.max(1, u / 5);
                int tall = Math.round(2.9F * u);
                int wood = lerpColor(0xFF2A1D10, 0xFF8A6235, s);
                g.fill(cx - hx - post, y - tall, cx - hx, y, wood);
                g.fill(cx + hx, y - tall, cx + hx + post, y, wood);
                g.fill(cx - hx - post, y - tall - post, cx + hx + post, y - tall, wood);
                int tx = cx - hx - post * 2;
                int ty = y - Math.round(1.7F * u);
                g.fill(tx, ty, tx + Math.max(1, post / 2), ty + post * 2, wood);
                g.fill(tx - post / 2, ty - post, tx + post, ty, System.currentTimeMillis() / 120L % 3L == 0L ? -8062 : 0xFFFFB300);
            }
        }

        List<RunGame.Thing> list = new ArrayList<>(game.things());
        list.sort((a, b) -> Float.compare(b.z, a.z));
        boolean drewPlayer = false;

        for (RunGame.Thing t : list) {
            if (!drewPlayer && t.z < 0.0F) {
                this.drawRunner(g, game, cx, laneW, horizon, bottom);
                drewPlayer = true;
            }

            if (!t.gone && !(t.z > 60.0F)) {
                this.drawRunThing(g, t, cx, laneW, horizon, bottom);
            }
        }

        if (!drewPlayer) {
            this.drawRunner(g, game, cx, laneW, horizon, bottom);
        }

        for (int i = 0; i < 6; i++) {
            g.fill(bx, horizon - 6 + i * 3, bx + bw, horizon - 3 + i * 3, (5 - i) * 24 << 24);
        }

        g.endScissor();
        int y = by + bh + 3;
        g.textScaled(game.distance() + " m   Emeralds " + game.emeralds() + "   Best " + Math.max(Config.runBest, game.score()), bx, y, 0.6F, 0xFF9A9AA4);
        int pad = 14;
        int size = 13;
        int bcx = this.sx + this.sw / 2;
        int bcy = y + 24;
        this.arrowButton(g, Icons.BACK, bcx - pad, bcy, size, 0, () -> this.run.move(-1));
        this.arrowButton(g, Icons.BACK, bcx, bcy - pad + 3, size, 1, () -> this.run.jump());
        this.arrowButton(g, Icons.BACK, bcx + pad, bcy, size, 2, () -> this.run.move(1));
        this.arrowButton(g, Icons.BACK, bcx, bcy + pad - 3, size, 3, () -> this.run.slide());
        if (!game.started() && !game.over()) {
            roundRect(g, bx + 6, by + bh / 2 - 4, bw - 12, 36, 6, -804253678);
            this.centeredScaled(g, "A/D or arrows: change rails", this.sx + this.sw / 2, by + bh / 2, 0.65F, -1);
            this.centeredScaled(g, "W / Space: jump fences", this.sx + this.sw / 2, by + bh / 2 + 9, 0.65F, 0xFF9A9AA4);
            this.centeredScaled(g, "S: slide under beams", this.sx + this.sw / 2, by + bh / 2 + 18, 0.65F, 0xFF9A9AA4);
        } else if (!game.over() && !Compat.phoneOpen()) {
            this.centeredScaled(g, "Paused", this.sx + this.sw / 2, by + bh / 2, 1.0F, -1);
        }

        if (game.over()) {
            boolean best = game.score() > 0 && game.score() >= Config.runBest;

            String why = switch (game.hitBy()) {
                case FENCE -> "Tripped on a fence";
                case BEAM -> "Bonked a beam";
                case CART -> "Hit by a minecart";
                default -> "Crashed";
            };
            this.gameOverCard(g, bx, by, bw, bh, game.score(), best, why + "  +" + this.runCoins + " coins", this::startRun);
        }
    }

    private static float runScale(float z) {
        return 4.0F / (Math.max(-1.5F, z) + 1.5F + 4.0F);
    }

    private static int runY(float z, int horizon, int bottom) {
        return Math.round(horizon + (bottom - horizon) * runScale(z));
    }

    private void drawRunner(Gfx g, RunGame game, int cx, float laneW, int horizon, int bottom) {
        float s = runScale(0.0F);
        int u = Math.max(2, Math.round(laneW * s * 0.8F));
        int x = Math.round(cx + game.laneX() * laneW * s);
        int feet = runY(0.0F, horizon, bottom) - Math.round(game.height() * u);
        int sw0 = Math.round(0.5F * u);
        g.fill(x - sw0, runY(0.0F, horizon, bottom) - 1, x + sw0, runY(0.0F, horizon, bottom) + 1, 1711276032);
        int hw = Math.round(0.28F * u);
        boolean slide = game.sliding();
        int bodyH = slide ? Math.round(0.55F * u) : Math.round(1.25F * u);
        int headS = Math.round(0.5F * u);
        long t = game.elapsed() / 110L;
        boolean step = (t & 1L) == 0L && game.height() == 0.0F && !slide;
        int legH = slide ? 0 : Math.round(0.55F * u);
        if (legH > 0) {
            g.fill(x - hw, feet - legH - (step ? 1 : 0), x, feet - (step ? 1 : 0), 0xFF2F4B8A);
            g.fill(x, feet - legH - (step ? 0 : 1), x + hw, feet - (step ? 0 : 1), 0xFF283F75);
        }

        int top = feet - bodyH - (slide ? 0 : 0);
        g.fill(x - hw, top, x + hw, feet - legH, 0xFFE07B28);
        g.fill(x - hw - Math.max(1, u / 8), top + 1, x - hw, top + Math.round(0.6F * u), 0xFFC96A1F);
        g.fill(x + hw, top + 1, x + hw + Math.max(1, u / 8), top + Math.round(0.6F * u), 0xFFC96A1F);
        int hx = slide ? x + hw : x;
        int hy = slide ? feet - headS : top - headS;
        g.fill(hx - headS / 2, hy, hx + headS / 2, hy + headS, 0xFFD9A47A);
        g.fill(hx - headS / 2 - 1, hy - Math.max(1, headS / 4), hx + headS / 2 + 1, hy + Math.max(1, headS / 5), 0xFFF2C230);
        g.fill(hx - 1, hy - Math.max(1, headS / 4), hx + 1, hy, -2659);
    }

    private void drawRunThing(Gfx g, RunGame.Thing t, int cx, float laneW, int horizon, int bottom) {
        float s = runScale(t.z);
        int u = Math.max(1, Math.round(laneW * s));
        int x = Math.round(cx + t.lane * laneW * s);
        int y = runY(t.z, horizon, bottom);
        float fog = Math.min(1.0F, Math.max(0.0F, 1.0F - t.z / 60.0F));
        switch (t.kind) {
            case FENCE: {
                int hw = Math.round(0.45F * u);
                int h = Math.round(0.75F * u);
                int post = Math.max(1, u / 7);
                int wood = lerpColor(0xFF1E1610, 0xFFA0783F, fog);
                g.fill(x - hw, y - h, x - hw + post, y, wood);
                g.fill(x + hw - post, y - h, x + hw, y, wood);
                g.fill(x - post / 2, y - h, x + post / 2 + 1, y, wood);
                g.fill(x - hw, y - h * 3 / 4, x + hw, y - h * 3 / 4 + post, wood);
                g.fill(x - hw, y - h * 2 / 5, x + hw, y - h * 2 / 5 + post, wood);
                break;
            }
            case BEAM: {
                int hw = Math.round(0.5F * u);
                int y1 = y - Math.round(1.55F * u);
                int y2 = y - Math.round(1.05F * u);
                g.fill(x - hw, y1, x + hw, y2, lerpColor(0xFF1E1610, 0xFFB08850, fog));
                g.fill(x - hw, y2 - Math.max(1, u / 10), x + hw, y2, lerpColor(0xFF1E1610, 0xFF7A5A30, fog));
                int st = Math.max(1, u / 6);

                for (int i = -hw; i < hw; i += st * 2) {
                    g.fill(x + i, y1 + (y2 - y1) / 3, Math.min(x + hw, x + i + st), y1 + (y2 - y1) * 2 / 3, lerpColor(0xFF1E1610, 0xFFE0B020, fog));
                }

                g.fill(x - hw, y1 - Math.round(0.3F * u), x - hw + Math.max(1, u / 12), y1, -2007673515);
                g.fill(x + hw - Math.max(1, u / 12), y1 - Math.round(0.3F * u), x + hw, y1, -2007673515);
                break;
            }
            case CART: {
                int hw = Math.round(0.45F * u);
                int h = Math.round(0.6F * u);
                int wheel = Math.max(1, u / 6);
                int metal = lerpColor(0xFF161618, 0xFF8A8D93, fog);
                g.fill(x - hw, y - h - wheel, x + hw, y - wheel, metal);
                g.fill(
                    x - hw + Math.max(1, u / 12),
                    y - h - wheel,
                    x + hw - Math.max(1, u / 12),
                    y - h - wheel + Math.max(1, h / 3),
                    lerpColor(0xFF0A0A0A, 0xFF3A3B3F, fog)
                );
                g.fill(x - hw, y - h - wheel, x + hw, y - h - wheel + 1, lerpColor(0xFF161618, 0xFFB8BBC0, fog));
                g.fill(x - hw + wheel, y - wheel, x - hw + wheel * 2, y, 0xFF222222);
                g.fill(x + hw - wheel * 2, y - wheel, x + hw - wheel, y, 0xFF222222);
                break;
            }
            case EMERALD:
            case HIGH_EMERALD:
                int r = Math.max(1, Math.round(0.17F * u));
                float lift = t.kind == RunGame.Kind.HIGH_EMERALD ? 1.45F : 0.45F;
                int ey = y - Math.round(lift * u) + (int)Math.round(Math.sin(((float)System.currentTimeMillis() + t.z * 90.0F) / 180.0) * Math.max(1, u / 12));
                int col = lerpColor(0xFF0B2A16, 0xFF17DD62, fog);

                for (int i = -r; i <= r; i++) {
                    int w = r - Math.abs(i);
                    g.fill(x - w, ey + i, x + w + 1, ey + i + 1, col);
                }

                if (r >= 2) {
                    g.fill(x - r / 2, ey - r / 2, x, ey, lerpColor(0xFF0B2A16, 0xFFA8FFC8, fog));
                }
        }
    }

    private boolean snakeActive() {
        return this.app == PhoneUiBase.App.SNAKE && Compat.phoneOpen() && this.snake != null && !this.snake.over();
    }

    boolean gameActive() {
        return this.stackerActive() || this.snakeActive() || this.flapActive() || this.runActive() || this.siegeActive() || this.arcadeActive();
    }

    boolean arcadeActive() {
        return false;
    }

    private void startSnake() {
        this.snake = new SnakeGame(System.nanoTime());
        this.snakeNanos = 0L;
        this.snakeCoins = 0;
    }

    boolean snakeKey(int key) {
        if (this.app == PhoneUiBase.App.SNAKE && this.snake != null) {
            int d = switch (key) {
                case 4, 80 -> 3;
                case 7, 79 -> 1;
                case 22, 81 -> 2;
                case 26, 82 -> 0;
                default -> -1;
            };
            if (d >= 0 && !this.snake.over()) {
                this.snake.turn(d);
                return true;
            }

            if (!this.snake.over() || key != 21 && key != 44) {
                return false;
            }

            this.startSnake();
            return true;
        } else {
            return false;
        }
    }

    void drawSnake(Gfx g) {
        if (this.snake == null) {
            this.startSnake();
        }

        SnakeGame game = this.snake;
        long now = System.nanoTime();
        long dt = this.snakeNanos == 0L ? 0L : Math.min(100L, (now - this.snakeNanos) / 1000000L);
        this.snakeNanos = now;
        if (Compat.phoneOpen()) {
            game.update(dt);
        } else {
            this.snakeNanos = 0L;
        }

        if (game.over() && this.snakePaid != game) {
            this.snakePaid = game;
            this.snakeCoins = Rewards.snakeOver(game);
        }

        int top = this.header(g, "Snake", true);
        String score = String.valueOf(game.score());
        g.text("§l" + score, this.sx + this.sw - 6 - this.font().width("§l" + score), this.sy + 18, 0xFFFFD54F);
        int W = 15;
        int H = 21;
        int padH = 50;
        int cell = Math.max(3, Math.min((this.sw - 8) / W, (this.sh - (top - this.sy) - padH - 14) / H));
        int bw = cell * W;
        int bh = cell * H;
        int bx = this.sx + (this.sw - bw) / 2;
        int by = top + 4;
        g.fill(bx - 2, by - 2, bx + bw + 2, by + bh + 2, 0xFF2F5130);

        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                g.fill(bx + x * cell, by + y * cell, bx + (x + 1) * cell, by + (y + 1) * cell, (x + y) % 2 == 0 ? 0xFF1B2A1C : 0xFF1F301F);
            }
        }

        int a = game.apple();
        if (a >= 0) {
            int ax = bx + a % W * cell;
            int ay = by + a / W * cell;
            roundRect(g, ax + 1, ay + 1, cell - 2, cell - 2, Math.max(1, cell / 3), 0xFFFF3B30);
            g.fill(ax + cell / 2, ay, ax + cell / 2 + 1, ay + Math.max(1, cell / 4), 0xFF6B3E1E);
        }

        int gold = game.gold();
        if (gold >= 0 && (game.goldLeft() > 1500L || System.currentTimeMillis() / 150L % 2L == 0L)) {
            int ax = bx + gold % W * cell;
            int ay = by + gold / W * cell;
            roundRect(g, ax, ay, cell, cell, Math.max(1, cell / 3), 0xFFFFD60A);
            g.fill(ax + cell / 3, ay + cell / 4, ax + cell / 2, ay + cell / 2, -2896);
        }

        int i = 0;
        int n = game.length();

        for (int c : game.body()) {
            int x = bx + c % W * cell;
            int y = by + c / W * cell;
            int color = lerpColor(0xFF34C759, 0xFF1E8C3E, n <= 1 ? 0.0F : (float)i / (n - 1));
            if (game.over()) {
                color = lerpColor(color, 0xFF555555, 0.5F);
            }

            int in = i == 0 ? 0 : Math.max(0, cell / 8);
            g.fill(x + in, y + in, x + cell - in, y + cell - in, color);
            i++;
        }

        int h = game.head();
        int hx = bx + h % W * cell;
        int hy = by + h / W * cell;
        int e = Math.max(1, cell / 5);

        int[][] eyes = switch (game.direction()) {
            case 0 -> new int[][]{{cell / 4, cell / 4}, {cell * 3 / 4 - e, cell / 4}};
            default -> new int[][]{{cell * 3 / 4 - e, cell / 4}, {cell * 3 / 4 - e, cell * 3 / 4 - e}};
            case 2 -> new int[][]{{cell / 4, cell * 3 / 4 - e}, {cell * 3 / 4 - e, cell * 3 / 4 - e}};
            case 3 -> new int[][]{{cell / 4, cell / 4}, {cell / 4, cell * 3 / 4 - e}};
        };

        for (int[] eye : eyes) {
            g.fill(hx + eye[0], hy + eye[1], hx + eye[0] + e, hy + eye[1] + e, 0xFF0B0B0B);
        }

        int y = by + bh + 5;
        g.textScaled("Apples " + game.apples() + "   Best " + Math.max(Config.snakeBest, game.score()), bx, y, 0.6F, 0xFF9A9AA4);
        int pad = 14;
        int size = 13;
        int cx = this.sx + this.sw / 2;
        int cy = y + 24;
        this.arrowButton(g, Icons.BACK, cx - pad, cy, size, 0, () -> this.snake.turn(3));
        this.arrowButton(g, Icons.BACK, cx, cy - pad + 3, size, 1, () -> this.snake.turn(0));
        this.arrowButton(g, Icons.BACK, cx + pad, cy, size, 2, () -> this.snake.turn(1));
        this.arrowButton(g, Icons.BACK, cx, cy + pad - 3, size, 3, () -> this.snake.turn(2));
        if (!game.started() && !game.over()) {
            roundRect(g, bx + 6, by + bh / 2 - 14, bw - 12, 28, 6, -804253678);
            this.centeredScaled(g, "Arrow keys or WASD", this.sx + this.sw / 2, by + bh / 2 - 9, 0.75F, -1);
            this.centeredScaled(g, "to start", this.sx + this.sw / 2, by + bh / 2 + 1, 0.75F, 0xFF9A9AA4);
        } else if (!game.over() && !Compat.phoneOpen()) {
            this.centeredScaled(g, "Paused", this.sx + this.sw / 2, by + bh / 2, 1.0F, 0xFF9A9AA4);
        }

        if (game.over()) {
            g.fill(bx, by, bx + bw, by + bh, -1879048192);
            int cw = this.sw - 20;
            int ch = 70;
            int cx0 = this.sx + 10;
            int cy0 = by + bh / 2 - ch / 2;
            roundRect(g, cx0, cy0, cw, ch, 8, -267053538);
            boolean best = game.score() > 0 && game.score() >= Config.snakeBest;
            this.centered(g, "§lGame over", this.sx + this.sw / 2, cy0 + 6, -1);
            this.centeredScaled(g, String.valueOf(game.score()), this.sx + this.sw / 2, cy0 + 18, 1.4F, best ? 0xFFFFD54F : -1);
            this.centeredScaled(
                g,
                (best ? "New best!  " : "") + game.apples() + " apples  +" + this.snakeCoins + " coins",
                this.sx + this.sw / 2,
                cy0 + 34,
                0.6F,
                best ? 0xFFFFD54F : 0xFF9A9AA4
            );
            int half = (cw - 18) / 2;
            this.button(g, cx0 + 6, cy0 + ch - 20, half, 14, "Again", 0xFF2F7CF6, -1, this::startSnake);
            this.button(g, cx0 + 12 + half, cy0 + ch - 20, half, 14, "Done", 0xFF3A3A42, -1, this::goBack);
        }
    }

    public SnakeGame debugSnake() {
        return this.snake;
    }

    public void debugSnakeStart(long seed) {
        this.go(PhoneUiBase.App.SNAKE);
        this.snake = new SnakeGame(seed);
        this.snakeNanos = 0L;
    }

    public void debugSnakeKey(int key) {
        this.snakeKey(key);
    }

    public FlapGame debugFlap() {
        return this.flap;
    }

    public void debugFlapStart(long seed) {
        this.go(PhoneUiBase.App.FLAP);
        this.flap = new FlapGame(seed);
        this.flapNanos = 0L;
    }

    public RunGame debugRun() {
        return this.run;
    }

    public void debugRunStart(long seed) {
        this.go(PhoneUiBase.App.RUN);
        this.run = new RunGame(seed);
        this.runNanos = 0L;
    }
}
