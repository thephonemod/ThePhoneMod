package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.games.CatGrid;
import dev.thephonemod.games.Rewards;

abstract class CatScreens extends AdminScreens {
    static final int CAT_COLOR = 0xFFE0913A;
    public CatGrid catGrid;
    int catSel = -1;
    boolean catNotes;
    private boolean catRewarded;
    private long catWrongAt;
    private int catWrongCell = -1;
    private static final int[][] CAT_COLORS = new int[][]{
        {0xFFC8A06A, 0xFF7A5A32, 0xFF7CCB4A, 0xFFE9D3AE},
        {0xFF1E1E22, 0xFFF4F4F4, 0xFF9BD34A, 0xFFF4F4F4},
        {0xFFE8913A, 0xFFB45A1A, 0xFFE8C23A, 0xFFF6CB92},
        {0xFFEDE0C8, 0xFF4A3426, 0xFF4FA3FF, 0xFF4A3426},
        {0xFF8A95A3, 0xFF6E7886, 0xFFE89A3A, 0xFFA8B2BE},
        {0xFFF4F1EA, 0xFFE8913A, 0xFF7CCB4A, 0xFFF4F1EA},
        {0xFFE7C79A, 0xFFCDA673, 0xFFE8913A, 0xFFF4E2C4},
        {0xFFF2EADB, 0xFF8C6A4F, 0xFF4FA3FF, -1},
        {0xFFF7F7F7, 0xFFE3E3E3, 0xFF4FA3FF, -1},
        {0xFF9C9C9C, 0xFF3A3A3A, 0xFFE8C23A, 0xFFEDEDED},
        {0xFF141416, 0xFF141416, 0xFFFFD23F, 0xFF26262A}
    };
    private static final String[] CAT_FACE = new String[]{
        "a........a", "ap......pa", "aaaaaaaaaa", "aaaaaaaaaa", "aeeaaaaeea", "aaaaaaaaaa", "aaaannaaaa", ".aammmmaa.", "..aaaaaa.."
    };

    static int catPixel(int breed, int x, int y) {
        char c = CAT_FACE[y].charAt(x);
        if (c == '.') {
            return 0;
        }

        int[] k = CAT_COLORS[breed];
        int fur = k[0];
        int mark = k[1];
        switch (c) {
            case 'e':
                if (breed == 8 && x > 5) {
                    return 0xFFE8C23A;
                }

                return x != 2 && x != 8 ? k[2] : 0xFF101012;
            case 'm':
                return k[3];
            case 'n':
                return breed == 10 ? 0xFF3A2A30 : 0xFFE58FA0;
            case 'p':
                return breed != 10 && breed != 1 ? 0xFFF2A0B0 : 0xFF4A3A40;
            default:
                switch (breed) {
                    case 0:
                    case 2:
                        if (y == 2 && (x == 3 || x == 6) || y == 3 && (x == 4 || x == 5) || (x == 0 || x == 9) && (y == 5 || y == 7)) {
                            return mark;
                        }
                        break;
                    case 1:
                        if (y >= 5 && x >= 2 && x <= 7 || y >= 3 && (x == 4 || x == 5)) {
                            return mark;
                        }
                        break;
                    case 3:
                        if (y <= 1 || y >= 4 && x >= 2 && x <= 7 && y >= 5) {
                            return mark;
                        }
                        break;
                    case 4:
                        if (y >= 6) {
                            return k[3];
                        }
                        break;
                    case 5:
                        if (x <= 4 && y <= 4) {
                            return mark;
                        }

                        if (x >= 7 && y <= 3) {
                            return 0xFF1E1E22;
                        }
                        break;
                    case 6:
                        if (y >= 5 && (x <= 1 || x >= 8)) {
                            return mark;
                        }
                        break;
                    case 7:
                        if (y <= 1 || y == 2 && (x <= 2 || x >= 7) || y == 4 && (x <= 0 || x >= 9)) {
                            return mark;
                        }

                        if (y >= 5) {
                            return k[3];
                        }
                    case 8:
                    default:
                        break;
                    case 9:
                        if (x >= 6 && y >= 2 && y <= 5) {
                            return mark;
                        }

                        if (y >= 6 && x >= 2 && x <= 7) {
                            return k[3];
                        }
                }

                return fur;
        }
    }

    static void catFace(Gfx g, int breed, int x, int y, int size) {
        int w = 10;
        int h = 9;
        int dw = size;
        int dh = Math.round(size * 0.9F);
        int oy = y + (size - dh) / 2;
        if (!SpriteCache.draw(g, "catface" + breed, w, h, x, oy, dw, dh, 0L, (pxx, pyx) -> catPixel(breed, pxx, pyx))) {
            for (int py = 0; py < h; py++) {
                for (int px = 0; px < w; px++) {
                    int c = catPixel(breed, px, py);
                    if (c != 0) {
                        g.fill(x + px * dw / w, oy + py * dh / h, x + (px + 1) * dw / w, oy + (py + 1) * dh / h, c);
                    }
                }
            }
        }
    }

    private CatGrid catGame() {
        if (this.catGrid == null) {
            this.newCatGrid(CatGrid.Level.values()[Math.max(0, Math.min(3, Config.gameInt("purrzle.level", 1)))]);
        }

        return this.catGrid;
    }

    public void newCatGrid(CatGrid.Level level) {
        this.catGrid = new CatGrid(level, System.nanoTime());
        this.catSel = -1;
        this.catNotes = false;
        this.catRewarded = false;
        this.catWrongCell = -1;
        if (Config.gameInt("purrzle.level", 1) != level.ordinal()) {
            Config.setGameInt("purrzle.level", level.ordinal());
            Config.save();
        }
    }

    static int catBest(CatGrid.Level l) {
        return Config.gameInt("purrzle.best." + l.name(), 0);
    }

    void drawCatGrid(Gfx g) {
        CatGrid p = this.catGame();
        long now = System.currentTimeMillis();
        int top = this.header(g, "Purrzle", true);
        CatGrid.Level[] levels = CatGrid.Level.values();
        int lw = (this.sw - 12 - 6) / levels.length;
        float ls = 0.75F;

        for (CatGrid.Level l : levels) {
            ls = Math.min(ls, (float)(lw - 4) / this.font().width(l.label));
        }

        for (int i = 0; i < levels.length; i++) {
            CatGrid.Level l = levels[i];
            int x = this.sx + 6 + i * (lw + 2);
            roundRect(g, x, top + 2, lw, 11, 5, l == p.level ? 0xFFE0913A : 0xFF2A2A32);
            this.centeredScaled(g, l.label, x + lw / 2, top + 2 + Math.round((11.0F - 8.0F * ls) / 2.0F), ls, -1);
            this.hit(x, top + 2, x + lw, top + 13, () -> this.newCatGrid(l));
        }

        int iy = top + 16;
        String time = SweeperScreens.sweeperTime(Math.round(p.seconds(now) * 10.0F));
        g.textScaled(time, this.sx + 8, iy + 2, 0.7F, 0xFFFFD54F);
        String mis = p.mistakes == 0 ? "No mistakes" : p.mistakes + (p.mistakes == 1 ? " mistake" : " mistakes");
        this.centeredScaled(g, mis, this.sx + this.sw / 2, iy + 2, 0.6F, p.mistakes == 0 ? 0xFF9A9AA4 : 0xFFFF8A80);
        if (!p.solved()) {
            this.button(g, this.sx + this.sw - 34, iy, 28, 10, "Hint", 0xFF3A3A48, -1, () -> {
                int c = p.hint(this.catSel);
                if (c >= 0) {
                    this.catSel = c;
                }

                this.afterCat(p);
            });
        }

        int pickerH = p.n > 6 ? 40 : 24;
        int boardTop = iy + 13;
        int boardBottom = this.sy + this.sh - pickerH - 6;
        int cell = Math.max(8, Math.min((this.sw - 8) / p.n, (boardBottom - boardTop) / p.n));
        int bw = cell * p.n;
        int bx = this.sx + (this.sw - bw) / 2;
        int by = boardTop;
        g.fill(bx - 2, by - 2, bx + bw + 2, by + bw + 2, 0xFF5A3A1E);
        int selCat = this.catSel >= 0 && p.grid[this.catSel] >= 0 ? p.grid[this.catSel] : -1;

        for (int i = 0; i < p.n * p.n; i++) {
            int x = bx + i % p.n * cell;
            int y = by + i / p.n * cell;
            int r = i / p.n;
            int c = i % p.n;
            boolean shade = (r / p.level.boxR + c / p.level.boxC) % 2 == 0;
            int bg = shade ? 0xFFF3E6CF : 0xFFE6D3B3;
            if (this.catSel >= 0 && p.sees(i, this.catSel)) {
                bg = lerpColor(bg, 0xFF9EC9FF, 0.28F);
            }

            if (selCat >= 0 && p.grid[i] == selCat) {
                bg = lerpColor(bg, 0xFFFFC46B, 0.45F);
            }

            if (i == this.catSel) {
                bg = 0xFF8FC1FF;
            }

            if (p.wrong(i)) {
                bg = i == this.catWrongCell && now - this.catWrongAt < 400L && now / 80L % 2L == 0L ? 0xFFFF5252 : 0xFFFFB0A8;
            }

            g.fill(x, y, x + cell, y + cell, bg);
            if (p.grid[i] >= 0) {
                catFace(g, p.cats[p.grid[i]], x + 1, y + 1, cell - 2);
                if (!p.given[i]) {
                    g.fill(x + cell - 3, y + cell - 3, x + cell - 1, y + cell - 1, p.wrong(i) ? 0xFFD32F2F : 0xFF5AA9FF);
                }
            } else if (p.notes[i] != 0) {
                int per = p.n > 4 ? 3 : 2;
                int ns = Math.max(2, (cell - 2) / per);

                for (int v = 0; v < p.n; v++) {
                    if ((p.notes[i] >> v & 1) != 0) {
                        int nx = x + 1 + v % per * ns;
                        int ny = y + 1 + v / per % per * ns;
                        if (v / per < per) {
                            catFace(g, p.cats[v], nx, ny, ns);
                        }
                    }
                }
            }

            int at = i;
            this.hitButton(x, y, x + cell, y + cell, 0, () -> this.catSel = at);
            this.hitButton(x, y, x + cell, y + cell, 1, () -> {
                this.catSel = at;
                this.catNotes = !this.catNotes;
            });
        }

        for (int k = 1; k < p.n; k++) {
            boolean boxCol = k % p.level.boxC == 0;
            boolean boxRow = k % p.level.boxR == 0;
            g.fill(bx + k * cell - (boxCol ? 1 : 0), by, bx + k * cell + 1, by + bw, boxCol ? 0xFF5A3A1E : 1433422376);
            g.fill(bx, by + k * cell - (boxRow ? 1 : 0), bx + bw, by + k * cell + 1, boxRow ? 0xFF5A3A1E : 1433422376);
        }

        int py = by + bw + 5;
        if (p.solved()) {
            this.afterCat(p);
            String msg = "Solved in " + SweeperScreens.sweeperTime(Math.max(1, Math.round(p.seconds(now) * 10.0F))) + "! New puzzle";
            this.button(g, this.sx + 6, py, this.sw - 12, 13, msg, 0xFFB8860B, -1, () -> this.newCatGrid(p.level));
            String best = "Best " + SweeperScreens.sweeperTime(catBest(p.level));
            this.centeredScaled(g, best, this.sx + this.sw / 2, py + 16, 0.6F, 0xFF9A9AA4);
        } else {
            int perRow = p.n > 6 ? 5 : p.n;
            int toolsW = 30;
            int pw = Math.min(22, (this.sw - 14 - toolsW) / perRow - 2);

            for (int v = 0; v < p.n; v++) {
                int col = v % perRow;
                int row = v / perRow;
                int x = this.sx + 6 + col * (pw + 2);
                int y = py + row * (pw + 2);
                boolean done = p.placed(v) >= p.n;
                roundRect(g, x, y, pw, pw, 3, done ? 0xFF2A2A2E : (this.catNotes ? 0xFF2E3A52 : 0xFF3A3328));
                catFace(g, p.cats[v], x + 2, y + 2, pw - 4);
                if (done) {
                    g.fill(x, y, x + pw, y + pw, -1728053248);
                }

                int cat = v;
                this.hit(x, y, x + pw, y + pw, () -> this.catPick(p, cat));
            }

            int tx = this.sx + this.sw - 6 - toolsW;
            this.button(
                g, tx, py, toolsW, 12, this.catNotes ? "Notes ✔" : "Notes", this.catNotes ? 0xFF2E5AA8 : 0xFF2A2A32, -1, () -> this.catNotes = !this.catNotes
            );
            this.button(g, tx, py + 14, toolsW, 12, "Erase", 0xFF2A2A32, -1, () -> {
                if (this.catSel >= 0 && !p.given[this.catSel]) {
                    p.place(this.catSel, -1);
                    p.notes[this.catSel] = 0;
                }
            });
            if (this.catSel >= 0) {
                String name = p.grid[this.catSel] >= 0 ? CatGrid.BREEDS[p.cats[p.grid[this.catSel]]] : (this.catNotes ? "Pencil notes" : "Pick a cat");
                this.centeredScaled(g, name, this.sx + this.sw / 2, this.sy + this.sh - 9, 0.55F, 0xFF9A9AA4);
            } else {
                this.centeredScaled(g, "Each row, column and box has every cat once", this.sx + this.sw / 2, this.sy + this.sh - 9, 0.5F, 0xFF9A9AA4);
            }
        }
    }

    private void catPick(CatGrid p, int cat) {
        if (this.catSel >= 0 && !p.given[this.catSel]) {
            if (this.catNotes) {
                p.toggleNote(this.catSel, cat);
            } else if (p.grid[this.catSel] == cat) {
                p.place(this.catSel, -1);
            } else {
                if (!p.place(this.catSel, cat)) {
                    this.catWrongCell = this.catSel;
                    this.catWrongAt = System.currentTimeMillis();
                    ThePhoneMod.playClick(0.5F);
                } else {
                    ThePhoneMod.playClick(1.3F);
                }

                this.afterCat(p);
            }
        }
    }

    private void afterCat(CatGrid p) {
        if (p.solved() && !this.catRewarded) {
            this.catRewarded = true;
            int tenths = Math.max(1, Math.round(p.seconds(System.currentTimeMillis()) * 10.0F));
            int best = catBest(p.level);
            boolean record = p.hints == 0 && (best == 0 || tenths < best);
            if (record) {
                Config.setGameInt("purrzle.best." + p.level.name(), tenths);
            }

            Config.setGameInt("purrzle.solved", Config.gameInt("purrzle.solved", 0) + 1);
            int coins = p.coins();
            Rewards.earn(coins);
            Config.save();
            ThePhoneMod.playMessage();
            this.toast((record ? "New best! " : "Solved! ") + "+" + coins + " coins");
        }
    }

    boolean catKey(int key) {
        if (this.app == PhoneUiBase.App.PURRZLE && this.catGrid != null) {
            CatGrid p = this.catGrid;
            if (key >= 30 && key <= 38) {
                int v = key - 30;
                if (v < p.n) {
                    this.catPick(p, v);
                }

                return true;
            } else {
                switch (key) {
                    case 17:
                        this.catNotes = !this.catNotes;
                        return true;
                    case 39:
                    case 76:
                        if (this.catSel >= 0 && !p.given[this.catSel]) {
                            p.place(this.catSel, -1);
                        }

                        return true;
                    case 79:
                    case 80:
                    case 81:
                    case 82:
                        if (this.catSel < 0) {
                            this.catSel = 0;
                        } else {
                            int r = this.catSel / p.n;
                            int c = this.catSel % p.n;
                            if (key == 82) {
                                r = (r + p.n - 1) % p.n;
                            }

                            if (key == 81) {
                                r = (r + 1) % p.n;
                            }

                            if (key == 80) {
                                c = (c + p.n - 1) % p.n;
                            }

                            if (key == 79) {
                                c = (c + 1) % p.n;
                            }

                            this.catSel = r * p.n + c;
                        }

                        return true;
                    default:
                        return false;
                }
            }
        } else {
            return false;
        }
    }

    public String debugCatSolve(int level) {
        this.newCatGrid(CatGrid.Level.values()[level]);
        this.go(PhoneUiBase.App.PURRZLE);
        CatGrid p = this.catGrid;
        int last = -1;

        for (int i = 0; i < p.n * p.n; i++) {
            if (!p.given[i]) {
                if (last < 0) {
                    last = i;
                } else {
                    p.place(i, p.solution[i]);
                }
            }
        }

        this.catSel = last;
        int wrong = (p.solution[last] + 1) % p.n;
        this.catPick(p, wrong);
        boolean caught = p.wrong(last);
        this.catPick(p, p.solution[last]);
        return "solved=" + p.solved() + " caughtWrong=" + caught + " mistakes=" + p.mistakes + " best=" + catBest(p.level);
    }

    public void debugCatSelect(int cell, boolean notes) {
        this.catSel = cell;
        this.catNotes = notes;
    }
}
