package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.games.Rewards;
import dev.thephonemod.games.SiegeGame;

abstract class SiegeScreens extends StackerScreens {
    private SiegeGame siege;
    private SiegeGame siegePaid;
    private long siegeNanos;
    private int siegeCoins;
    private SiegeGame.TowerType siegePick = SiegeGame.TowerType.ARCHER;
    private SiegeGame.Tower siegeSelected;
    static final int[] TOWER_COLORS = new int[]{0xFF8A8A8E, 0xFFEFF6FA, 0xFFD93A2B, 0xFFC97B4A};
    private static final String[] HEART = new String[]{".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};
    private static final String[] GEM = new String[]{"..#..", ".###.", "#####", ".###.", "..#.."};
    private static final String[] STAR = new String[]{"....#....", "...###...", "#########", ".#######.", "..#####..", ".###.###.", ".##...##."};

    boolean siegeActive() {
        return this.app == PhoneUiBase.App.SIEGE && Compat.phoneOpen() && this.siege != null && !this.siege.over();
    }

    private void startSiege(int level) {
        this.siege = new SiegeGame(level);
        this.siegeNanos = 0L;
        this.siegeCoins = 0;
        this.siegeSelected = null;
        this.siegePick = SiegeGame.TowerType.ARCHER;
    }

    boolean siegeKey(int key) {
        if (this.app != PhoneUiBase.App.SIEGE || this.siege == null) {
            return false;
        }

        if (key >= 30 && key <= 33) {
            this.siegePick = SiegeGame.TowerType.values()[key - 30];
            this.siegeSelected = null;
            return true;
        }

        if (key == 44) {
            if (this.siege.over()) {
                this.siegeAfter();
            } else {
                this.siege.startWave();
            }

            return true;
        } else if (key == 9) {
            this.siege.toggleFast();
            return true;
        } else {
            return false;
        }
    }

    private void siegeAfter() {
        int next = this.siege.won() ? Math.min(SiegeGame.LEVELS.size() - 1, this.siege.levelIndex() + 1) : this.siege.levelIndex();
        this.startSiege(next);
    }

    void drawSiege(Gfx g) {
        if (this.siege == null) {
            this.drawSiegeLevels(g);
        } else {
            SiegeGame game = this.siege;
            long now = System.nanoTime();
            long dt = this.siegeNanos == 0L ? 0L : Math.min(100L, (now - this.siegeNanos) / 1000000L);
            this.siegeNanos = now;
            if (Compat.phoneOpen()) {
                game.update(dt);
            } else {
                this.siegeNanos = 0L;
            }

            if (game.over() && this.siegePaid != game) {
                this.siegePaid = game;
                this.siegeCoins = Rewards.siegeOver(game);
            }

            if (this.siegeSelected != null && !game.towers().contains(this.siegeSelected)) {
                this.siegeSelected = null;
            }

            int top = this.header(g, game.level().name(), false);
            Icons.centered(g, Icons.BACK, this.sx + 8, this.sy + 22, 9.0F, 0xFF2F7CF6);
            this.hit(this.sx, this.sy + 14, this.sx + 20, this.sy + 30, () -> this.siege = null);
            int y = top + 3;
            heart(g, this.sx + 5, y + 1, game.lives() * 4 > game.level().lives() ? 0xFFFF3B30 : 0xFF8B1A1A);
            g.textScaled(String.valueOf(game.lives()), this.sx + 14, y + 1, 0.7F, -1);
            emerald(g, this.sx + 28, y);
            g.textScaled(String.valueOf(game.emeralds()), this.sx + 36, y + 1, 0.7F, 0xFF7CFC9A);
            String w = game.wave() + "/" + game.waves();
            int wx = Math.round(this.sx + this.sw - 5 - this.font().width(w) * 0.7F);
            g.textScaled(w, wx, y + 1, 0.7F, 0xFF9A9AA4);
            this.badge(g, game.level().difficulty(), wx - 3, y);
            y += 11;
            int barH = 26;
            int actionH = 16;
            int avail = this.sy + this.sh - 12 - y - barH - actionH - 6;
            int tile = Math.max(6, Math.min((this.sw - 8) / 10, avail / 13));
            int bw = tile * 10;
            int bh = tile * 13;
            int bx = this.sx + (this.sw - bw) / 2;
            int by = y;
            g.scissor(bx, by, bx + bw, by + bh);
            this.drawSiegeField(g, game, bx, by, tile);
            g.endScissor();
            if (!game.over()) {
                for (int c = 0; c < 10; c++) {
                    for (int r = 0; r < 13; r++) {
                        int cc = c;
                        int rr = r;
                        this.hit(bx + c * tile, by + r * tile, bx + (c + 1) * tile, by + (r + 1) * tile, () -> this.tapTile(cc, rr));
                    }
                }
            }

            y = by + bh + 4;
            int n = SiegeGame.TowerType.values().length;
            int cellW = (this.sw - 8 - (n - 1) * 3) / n;

            for (int i = 0; i < n; i++) {
                SiegeGame.TowerType t = SiegeGame.TowerType.values()[i];
                int x = this.sx + 4 + i * (cellW + 3);
                boolean picked = this.siegePick == t && this.siegeSelected == null;
                boolean afford = game.emeralds() >= t.cost;
                roundRect(g, x, y, cellW, barH, 5, picked ? 0xFF2B3D5C : 0xFF1C1C22);
                if (picked) {
                    roundRect(g, x, y + barH - 2, cellW, 2, 1, 0xFF2F7CF6);
                }

                this.drawTower(g, t, 1, x + cellW / 2 - 6, y + 3, 12, 0.0F, 1.0F, 99.0F);
                emerald(g, x + cellW / 2 - 9, y + 17);
                g.textScaled(String.valueOf(t.cost), x + cellW / 2 - 1, y + 17, 0.6F, afford ? 0xFF7CFC9A : 0xFFB05050);
                this.hit(x, y, x + cellW, y + barH, () -> {
                    this.siegePick = t;
                    this.siegeSelected = null;
                });
            }

            y += barH + 4;
            if (this.siegeSelected != null) {
                SiegeGame.Tower t = this.siegeSelected;
                int half = (this.sw - 12) / 2;
                int cost = t.upgradeCost();
                String up = cost == 0 ? "Max level" : "Upgrade " + cost;
                this.smallButton(g, this.sx + 4, y, half, actionH, up, cost > 0 && game.emeralds() >= cost ? 0xFF1F6F3A : 0xFF3A3A42, () -> {
                    if (!this.siege.upgrade(t) && t.upgradeCost() > 0) {
                        this.toast("Not enough emeralds");
                    }
                });
                this.smallButton(g, this.sx + 8 + half, y, half, actionH, "Sell +" + t.sellValue(), 0xFF6B2B2B, () -> {
                    this.siege.sell(t);
                    this.siegeSelected = null;
                });
            } else if (!game.over()) {
                int speedW = 26;
                int mainW = this.sw - 12 - speedW;
                String label = game.waveRunning() ? "Wave " + game.wave() + " is on" : (game.wave() == 0 ? "Start wave 1" : "Send wave " + (game.wave() + 1));
                this.smallButton(g, this.sx + 4, y, mainW, actionH, label, game.waveRunning() ? 0xFF3A3A42 : 0xFF2F7CF6, () -> this.siege.startWave());
                this.smallButton(
                    g, this.sx + 8 + mainW, y, speedW, actionH, game.fast() ? "2x" : "1x", game.fast() ? 0xFFB8860B : 0xFF3A3A42, () -> this.siege.toggleFast()
                );
            }

            if (game.wave() == 0 && !game.waveRunning() && game.towers().isEmpty()) {
                roundRect(g, bx + 4, by + bh / 2 - 16, bw - 8, 30, 6, -804253678);
                this.centeredScaled(g, "Tap beside the path to build", this.sx + this.sw / 2, by + bh / 2 - 12, 0.62F, -1);
                this.centeredScaled(
                    g,
                    game.level().difficulty().label + " · " + game.waves() + " waves · " + game.level().lives() + " lives",
                    this.sx + this.sw / 2,
                    by + bh / 2 - 2,
                    0.6F,
                    0xFF9A9AA4
                );
            } else if (!game.over() && !Compat.phoneOpen()) {
                this.centeredScaled(g, "Paused", this.sx + this.sw / 2, by + bh / 2, 1.0F, -1);
            }

            if (game.over()) {
                this.drawSiegeOver(g, game, bx, by, bw, bh);
            }
        }
    }

    private void tapTile(int c, int r) {
        SiegeGame.Tower t = this.siege.towerAt(c, r);
        if (t != null) {
            this.siegeSelected = this.siegeSelected == t ? null : t;
        } else if (this.siegeSelected != null) {
            this.siegeSelected = null;
        } else if (this.siege.canBuild(c, r)) {
            if (!this.siege.build(this.siegePick, c, r)) {
                this.toast("Not enough emeralds");
            }
        }
    }

    private void drawSiegeOver(Gfx g, SiegeGame game, int bx, int by, int bw, int bh) {
        g.fill(bx, by, bx + bw, by + bh, -1879048192);
        int cw = this.sw - 20;
        int ch = 78;
        int cx0 = this.sx + 10;
        int cy0 = by + bh / 2 - ch / 2;
        roundRect(g, cx0, cy0, cw, ch, 8, -267053538);
        boolean won = game.won();
        this.centered(g, won ? "§lLevel cleared!" : "§lThe village fell", this.sx + this.sw / 2, cy0 + 6, won ? 0xFF7CFC9A : 0xFFFF6B5E);
        if (won) {
            for (int i = 0; i < 3; i++) {
                star(g, this.sx + this.sw / 2 - 17 + i * 12, cy0 + 19, i < game.stars() ? 0xFFFFD54F : 0xFF3A3A42);
            }
        } else {
            this.centeredScaled(g, "Wave " + game.wave() + " of " + game.waves(), this.sx + this.sw / 2, cy0 + 21, 0.8F, -1);
        }

        this.centeredScaled(g, game.kills() + " mobs stopped  +" + this.siegeCoins + " coins", this.sx + this.sw / 2, cy0 + 36, 0.6F, 0xFF9A9AA4);
        int half = (cw - 18) / 2;
        boolean last = game.levelIndex() == SiegeGame.LEVELS.size() - 1;
        String again = won ? (last ? "Play again" : "Next level") : "Retry";
        this.smallButton(g, cx0 + 6, cy0 + ch - 22, half, 15, again, 0xFF2F7CF6, () -> {
            if (won && last) {
                this.startSiege(game.levelIndex());
            } else {
                this.siegeAfter();
            }
        });
        this.smallButton(g, cx0 + 12 + half, cy0 + ch - 22, half, 15, "Levels", 0xFF3A3A42, () -> this.siege = null);
    }

    private void drawSiegeLevels(Gfx g) {
        int top = this.header(g, "Mob Siege", true);
        int y = top + 4;
        this.centeredScaled(g, "Defend your village from the mobs", this.sx + this.sw / 2, y, 0.55F, 0xFF9A9AA4);
        y += 10;
        int rowH = Math.min(34, (this.sy + this.sh - 30 - y) / SiegeGame.LEVELS.size());

        for (int i = 0; i < SiegeGame.LEVELS.size(); i++) {
            SiegeGame.Level lv = SiegeGame.LEVELS.get(i);
            boolean open = i < Config.siegeUnlocked;
            int x = this.sx + 4;
            int w = this.sw - 8;
            roundRect(g, x, y, w, rowH - 3, 6, open ? 0xFF1C1C22 : 0xFF17171C);
            int sw0 = rowH - 9;
            g.fill(x + 4, y + 3, x + 4 + sw0, y + 3 + sw0, lv.grass());
            g.fill(x + 4, y + 3 + sw0 / 2 - 2, x + 4 + sw0, y + 3 + sw0 / 2 + 2, lv.dirt());
            g.fill(x + 4 + sw0 / 2 - 2, y + 3 + sw0 / 2, x + 4 + sw0 / 2 + 2, y + 3 + sw0, lv.dirt());
            if (!open) {
                g.fill(x + 4, y + 3, x + 4 + sw0, y + 3 + sw0, -1441787884);
            }

            int tx = x + sw0 + 9;
            g.textScaled(this.ellipsize(i + 1 + ". " + lv.name(), (int)((x + w - 4 - tx) / 0.75F)), tx, y + 4, 0.75F, open ? -1 : 0xFF5E5E68);
            this.badgeAt(g, lv.difficulty(), tx, y + 14, open);
            if (!open) {
                g.textScaled("Locked", x + w - 4 - this.font().width("Locked") * 0.6F, y + 15, 0.6F, 0xFF5E5E68);
            } else {
                for (int s = 0; s < 3; s++) {
                    star(g, x + w - 32 + s * 10, y + 13, s < Config.siegeStars[i] ? 0xFFFFD54F : 0xFF3A3A42);
                }

                int level = i;
                this.hit(x, y, x + w, y + rowH - 3, () -> this.startSiege(level));
            }

            y += rowH;
        }
    }

    static String siegeProgress() {
        int beaten = 0;

        for (int s : Config.siegeStars) {
            if (s > 0) {
                beaten++;
            }
        }

        return beaten + "/" + SiegeGame.LEVELS.size() + " cleared";
    }

    private void smallButton(Gfx g, int x, int y, int w, int h, String label, int bg, Runnable r) {
        roundRect(g, x, y, w, h, Math.min(6, h / 2), bg);
        float scale = Math.max(0.5F, Math.min(0.7F, (float)(w - 6) / Math.max(1, this.font().width(label))));
        this.centeredScaled(g, this.ellipsize(label, (int)((w - 6) / scale)), x + w / 2, y + (h - 6) / 2, scale, -1);
        this.hit(x, y, x + w, y + h, r);
    }

    private void badge(Gfx g, SiegeGame.Difficulty d, int right, int y) {
        int w = Math.round(this.font().width(d.label) * 0.6F) + 6;
        this.badgeAt(g, d, right - w, y, true);
    }

    private void badgeAt(Gfx g, SiegeGame.Difficulty d, int x, int y, boolean bright) {
        int w = Math.round(this.font().width(d.label) * 0.6F) + 6;
        roundRect(g, x, y, w, 8, 3, bright ? d.color : lerpColor(d.color, 0xFF17171C, 0.6F));
        g.textScaled(d.label, x + 3, y + 1.5F, 0.6F, 0xFF101010);
    }

    private void drawSiegeField(Gfx g, SiegeGame game, int bx, int by, int tile) {
        SiegeGame.Level lv = game.level();

        for (int c = 0; c < 10; c++) {
            for (int r = 0; r < 13; r++) {
                int x = bx + c * tile;
                int y = by + r * tile;
                int h = (c * 73 + r * 151) % 7;
                if (game.isPath(c, r)) {
                    g.fill(x, y, x + tile, y + tile, h < 3 ? lv.dirt() : lerpColor(lv.dirt(), 0xFF000000, 0.08F));
                    g.fill(x + h * 3 % tile, y + h * 5 % tile, x + h * 3 % tile + 1, y + h * 5 % tile + 1, lerpColor(lv.dirt(), -1, 0.2F));
                } else {
                    g.fill(x, y, x + tile, y + tile, h < 3 ? lv.grass() : lerpColor(lv.grass(), 0xFF000000, 0.06F));
                    if (h == 5) {
                        g.fill(x + tile / 3, y + tile / 2, x + tile / 3 + 1, y + tile / 2 + 2, lerpColor(lv.grass(), -1, 0.25F));
                    }

                    if (game.isDeco(c, r)) {
                        this.drawDeco(g, lv.deco(), x, y, tile);
                    }
                }
            }
        }

        int[] s = game.start();
        int[] v = game.village();
        int cx = bx + s[0] * tile;
        int cy = by + s[1] * tile;
        g.fill(cx, cy, cx + tile, cy + tile, 0xFF5A5A5E);
        g.fill(cx + 2, cy + 2, cx + tile - 2, cy + tile, 0xFF141416);
        int vx = bx + v[0] * tile;
        int vy = by + v[1] * tile;
        g.fill(vx + 1, vy + tile / 2, vx + tile - 1, vy + tile, 0xFFB08A55);

        for (int i = 0; i < tile / 2; i++) {
            g.fill(vx + tile / 2 - i - 1, vy + i + 1, vx + tile / 2 + i + 1, vy + i + 2, 0xFF8B4A2B);
        }

        g.fill(vx + tile / 2 - 1, vy + tile - 4, vx + tile / 2 + 1, vy + tile, 0xFF5A3A1E);
        SiegeGame.Tower sel = this.siegeSelected;
        if (sel != null) {
            ring(g, bx + (sel.col + 0.5F) * tile, by + (sel.row + 0.5F) * tile, sel.range() * tile, 1728053247);
        }

        for (SiegeGame.Tower t : game.towers()) {
            int x = bx + t.col * tile;
            int y = by + t.row * tile;
            if (t == sel) {
                g.fill(x, y, x + tile, y + tile, 1442840575);
            }

            this.drawTower(g, t.type, t.level, x, y, tile, t.aimX - (t.col + 0.5F), t.sinceShot, game.time());
        }

        for (SiegeGame.Mob m : game.mobs()) {
            float[] p = game.at(m.dist);
            this.drawMob(g, m, bx + p[0] * tile, by + p[1] * tile, tile, game.time());
        }

        for (SiegeGame.Shot sh : game.shots()) {
            this.drawShot(g, sh, bx, by, tile, game.time());
        }

        for (SiegeGame.Blast b : game.blasts()) {
            float t = (game.time() - b.born()) / 0.4F;
            int a = Math.max(0, Math.round(200.0F * (1.0F - t)));
            disc(g, bx + b.x() * tile, by + b.y() * tile, b.radius() * tile * (0.5F + 0.5F * t), a << 24 | 16754470);
            disc(g, bx + b.x() * tile, by + b.y() * tile, b.radius() * tile * 0.4F * (1.0F - t), a << 24 | 16774557);
        }
    }

    private void drawDeco(Gfx g, SiegeGame.Deco d, int x, int y, int t) {
        switch (d) {
            case OAK:
            case BIRCH:
            case SPRUCE:
                int trunk = d == SiegeGame.Deco.BIRCH ? 0xFFE8E4D8 : 0xFF6B4F2A;
                g.fill(x + t / 2 - 1, y + t / 2, x + t / 2 + 1, y + t - 1, trunk);
                if (d == SiegeGame.Deco.SPRUCE) {
                    for (int i = 0; i < t * 2 / 3; i++) {
                        int half = i / 2 + 1;
                        g.fill(x + t / 2 - half, y + 1 + i, x + t / 2 + half, y + 2 + i, i % 3 == 0 ? -1 : 0xFF2E4A2E);
                    }
                } else {
                    int leaf = d == SiegeGame.Deco.BIRCH ? 0xFF8DBF4E : 0xFF3F7A2A;
                    roundRect(g, x + 1, y + 1, t - 2, t * 2 / 3, 3, leaf);
                    g.fill(x + 3, y + 2, x + 5, y + 4, lerpColor(leaf, -1, 0.2F));
                }
                break;
            case CACTUS:
                g.fill(x + t / 2 - 2, y + 2, x + t / 2 + 2, y + t, 0xFF3E8E3E);
                g.fill(x + t / 2 - 5, y + t / 3, x + t / 2 - 2, y + t / 3 + 2, 0xFF3E8E3E);
                g.fill(x + t / 2 - 5, y + t / 3 - 3, x + t / 2 - 3, y + t / 3, 0xFF3E8E3E);
                break;
            case LILY:
                g.fill(x, y, x + t, y + t, 0xFF35556B);
                circle(g, x + t / 2, y + t / 2, Math.max(2, t / 3), 0xFF4E8A3A);
                break;
            case NETHERRACK:
                g.fill(x + 1, y + 1, x + t - 1, y + t - 1, 0xFF5E1F1C);
                g.fill(x + 3, y + 3, x + 5, y + 5, 0xFFFF7A1A);
        }
    }

    private void drawTower(Gfx g, SiegeGame.TowerType type, int level, int x, int y, int t, float aim, float sinceShot, float time) {
        int u = Math.max(1, t / 12);
        switch (type) {
            case ARCHER:
                g.fill(x + u, y + u, x + t - u, y + t - u, 0xFF7A7A7E);
                g.fill(x + u, y + u, x + t - u, y + 2 * u, 0xFF9A9A9E);
                g.fill(x + t / 2 - 2 * u, y + t / 2 - 2 * u, x + t / 2 + 2 * u, y + t / 2 + 2 * u, 0xFF2A2A2C);
                int dx = aim < -0.1F ? -1 : (aim > 0.1F ? 1 : 0);
                g.fill(x + t / 2 - u + dx * u, y + t / 2 - u, x + t / 2 + u + dx * u, y + t / 2 + u, 0xFF101010);
                break;
            case FROST:
                g.fill(x + 3 * u, y + t / 2, x + t - 3 * u, y + t - u, 0xFFF4F8FA);
                g.fill(x + 4 * u, y + t / 4, x + t - 4 * u, y + t / 2, 0xFFE8F0F4);
                g.fill(x + 3 * u, y + u, x + t - 3 * u, y + t / 4 + u, 0xFFE38B1F);
                g.fill(x + 4 * u, y + 2 * u, x + 5 * u, y + 3 * u, 0xFF3A2A10);
                g.fill(x + t - 5 * u, y + 2 * u, x + t - 4 * u, y + 3 * u, 0xFF3A2A10);
                break;
            case TNT:
                g.fill(x + u, y + u, x + t - u, y + t - u, 0xFFD93A2B);
                g.fill(x + u, y + t / 2 - 2 * u, x + t - u, y + t / 2 + 2 * u, 0xFFF2F2F2);
                g.fill(x + t / 2 - u, y, x + t / 2 + u, y + u + 1, 0xFF4A4A4A);
                break;
            case LIGHTNING:
                g.fill(x + 2 * u, y + t - 3 * u, x + t - 2 * u, y + t - u, 0xFF6A6A6E);
                g.fill(x + t / 2 - u, y + u, x + t / 2 + u, y + t - 3 * u, sinceShot < 0.15F ? -2659 : 0xFFC97B4A);
                g.fill(x + t / 2 - 2 * u, y + u, x + t / 2 + 2 * u, y + 2 * u, 0xFFE09A6A);
        }

        for (int i = 1; i < level; i++) {
            g.fill(x + t - 2 * u * i - u, y + t - 2 * u, x + t - 2 * u * i, y + t - u, 0xFFFFD54F);
        }
    }

    private void drawMob(Gfx g, SiegeGame.Mob m, float px, float py, int t, float time) {
        float size = m.type == SiegeGame.MobType.RAVAGER ? t * 1.1F : (m.type == SiegeGame.MobType.SPIDER ? t * 0.75F : t * 0.62F);
        int x = Math.round(px - size / 2.0F);
        int y = Math.round(py - size / 2.0F);
        int s = Math.max(4, Math.round(size));
        int bob = (int)(time * 6.0F + m.maxHp) % 2;
        y -= bob;
        switch (m.type) {
            case ZOMBIE:
            case IRON_ZOMBIE:
                g.fill(x + s / 4, y, x + s - s / 4, y + s / 3, 0xFF5A8A3A);
                g.fill(x + s / 5, y + s / 3, x + s - s / 5, y + s * 2 / 3, m.type == SiegeGame.MobType.IRON_ZOMBIE ? 0xFFC8CCD0 : 0xFF2E8B8B);
                g.fill(x + s / 4, y + s * 2 / 3, x + s - s / 4, y + s, 0xFF3A3A8A);
                break;
            case SKELETON:
                g.fill(x + s / 4, y, x + s - s / 4, y + s / 3, 0xFFDADAD4);
                g.fill(x + s / 3, y + s / 3, x + s - s / 3, y + s, 0xFFBDBDB6);
                break;
            case CREEPER:
                g.fill(x + s / 5, y, x + s - s / 5, y + s, 0xFF4DAF4A);
                g.fill(x + s / 3, y + s / 5, x + s / 3 + Math.max(1, s / 6), y + s / 5 + Math.max(1, s / 6), 0xFF0E2A0E);
                g.fill(x + s - s / 3 - Math.max(1, s / 6), y + s / 5, x + s - s / 3, y + s / 5 + Math.max(1, s / 6), 0xFF0E2A0E);
                g.fill(x + s / 2 - 1, y + s / 2, x + s / 2 + 1, y + s * 3 / 4, 0xFF0E2A0E);
                break;
            case SPIDER:
                g.fill(x, y + s / 3, x + s, y + s - s / 4, 0xFF3A322C);

                for (int i = 0; i < 3; i++) {
                    g.fill(x - 1, y + s / 3 + i * 2, x, y + s / 3 + i * 2 + 1, 0xFF2A221C);
                    g.fill(x + s, y + s / 3 + i * 2, x + s + 1, y + s / 3 + i * 2 + 1, 0xFF2A221C);
                }

                g.fill(x + s / 3, y + s / 3 + 1, x + s / 3 + 1, y + s / 3 + 2, 0xFFE53935);
                g.fill(x + s - s / 3 - 1, y + s / 3 + 1, x + s - s / 3, y + s / 3 + 2, 0xFFE53935);
                break;
            case RAVAGER:
                g.fill(x, y + s / 4, x + s, y + s - s / 5, 0xFF5B5550);
                g.fill(x + s * 2 / 3, y + s / 6, x + s, y + s / 2, 0xFF4A4440);
                g.fill(x + s - 2, y + s / 4, x + s, y + s / 4 + 2, 0xFFE8E0C8);
                g.fill(x + s / 6, y + s - s / 5, x + s / 3, y + s, 0xFF3A3430);
                g.fill(x + s * 2 / 3, y + s - s / 5, x + s * 5 / 6, y + s, 0xFF3A3430);
        }

        if (m.slow < 1.0F) {
            g.fill(x, y, x + s, y + s, 1435552505);
        }

        if (m.sinceHit < 0.1F) {
            g.fill(x, y, x + s, y + s, 1728000048);
        }

        if (m.hp < m.maxHp) {
            int bw = Math.max(6, s);
            int bx = Math.round(px - bw / 2.0F);
            int by = y - 3;
            g.fill(bx, by, bx + bw, by + 2, -872415232);
            g.fill(bx, by, bx + Math.max(1, Math.round(bw * m.hp / m.maxHp)), by + 2, m.hp * 3.0F < m.maxHp ? 0xFFFF5252 : 0xFF69F0AE);
        }
    }

    private void drawShot(Gfx g, SiegeGame.Shot sh, int bx, int by, int tile, float time) {
        float age = (time - sh.born()) / 0.18F;
        float x1 = bx + sh.x1() * tile;
        float y1 = by + sh.y1() * tile;
        float x2 = bx + sh.x2() * tile;
        float y2 = by + sh.y2() * tile;
        switch (sh.type()) {
            case TNT: {
                float px = x1 + (x2 - x1) * age;
                float py = y1 + (y2 - y1) * age - (float)Math.sin(age * Math.PI) * tile;
                g.fill(Math.round(px) - 1, Math.round(py) - 1, Math.round(px) + 2, Math.round(py) + 2, 0xFFD93A2B);
                break;
            }
            case LIGHTNING:
                float sx0 = x2;
                float sy0 = by;
                int steps = 8;

                for (int i = 0; i < steps; i++) {
                    float t0 = (float)i / steps;
                    float t1 = (float)(i + 1) / steps;
                    float jx0 = i == 0 ? 0.0F : i * 37 % 5 - 2;
                    float jx1 = i + 1 == steps ? 0.0F : (i + 1) * 37 % 5 - 2;
                    line(g, sx0 + jx0, sy0 + (y2 - sy0) * t0, sx0 + jx1, sy0 + (y2 - sy0) * t1, -1596);
                }

                disc(g, x2, y2, tile * 0.45F, -1996491363);
                break;
            default: {
                float px = x1 + (x2 - x1) * age;
                float py = y1 + (y2 - y1) * age;
                int col = sh.type() == SiegeGame.TowerType.FROST ? -1 : 0xFF8B5A2B;
                float tx = px - (x2 - x1) * 0.12F;
                float ty = py - (y2 - y1) * 0.12F;
                line(g, tx, ty, px, py, col);
            }
        }
    }

    private static void line(Gfx g, float x1, float y1, float x2, float y2, int color) {
        int n = Math.max(1, Math.round(Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1))));

        for (int i = 0; i <= n; i++) {
            int x = Math.round(x1 + (x2 - x1) * i / n);
            int y = Math.round(y1 + (y2 - y1) * i / n);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static void disc(Gfx g, float cx, float cy, float r, int color) {
        int ri = Math.max(1, Math.round(r));
        circle(g, Math.round(cx), Math.round(cy), ri, color);
    }

    private static void ring(Gfx g, float cx, float cy, float r, int color) {
        int n = Math.max(24, Math.round(r * 4.0F));
        int lx = Integer.MIN_VALUE;
        int ly = Integer.MIN_VALUE;

        for (int i = 0; i < n; i++) {
            double a = i * 2 * Math.PI / n;
            int x = (int)Math.round(cx + Math.cos(a) * r);
            int y = (int)Math.round(cy + Math.sin(a) * r);
            if (x != lx || y != ly) {
                g.fill(x, y, x + 1, y + 1, color);
                lx = x;
                ly = y;
            }
        }
    }

    private static void pixels(Gfx g, String[] rows, int x, int y, int color) {
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];

            for (int c = 0; c < row.length(); c++) {
                if (row.charAt(c) == '#') {
                    g.fill(x + c, y + r, x + c + 1, y + r + 1, color);
                }
            }
        }
    }

    private static void heart(Gfx g, int x, int y, int color) {
        pixels(g, HEART, x, y, color);
    }

    private static void emerald(Gfx g, int x, int y) {
        pixels(g, GEM, x + 1, y + 1, 0xFF1E9E54);
        g.fill(x + 3, y + 2, x + 4, y + 3, 0xFF9CFFC4);
    }

    private static void star(Gfx g, int x, int y, int color) {
        pixels(g, STAR, x, y, color);
    }

    public void debugSiege(int level) {
        this.go(PhoneUiBase.App.SIEGE);
        if (level < 0) {
            this.siege = null;
        } else {
            this.startSiege(level);
        }
    }

    public SiegeGame debugSiegeGame() {
        return this.siege;
    }

    public void debugSiegeSelect(int col, int row) {
        this.siegeSelected = this.siege == null ? null : this.siege.towerAt(col, row);
    }
}
