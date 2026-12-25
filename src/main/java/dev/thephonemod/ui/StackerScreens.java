package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.games.Battle;
import dev.thephonemod.games.Rewards;
import dev.thephonemod.games.StackerGame;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;

abstract class StackerScreens extends SafariScreens {
    private StackerGame stacker;
    private StackerGame.Mode stackerMode = StackerGame.Mode.SPRINT;
    long stackerNanos;
    private long stackerCountdown;
    private final boolean[] stackerHeld = new boolean[Config.STACKER_ACTIONS.length];
    private int stackerDir;
    private long stackerDasTime;
    private long stackerArrTime;
    private float stackerSoftAcc;
    private int stackerClearsSeen;
    private int stackerPiecesSeen;
    private StackerGame stackerPaid;
    private int stackerCoins;
    private final Set<UUID> battlePicks = new LinkedHashSet<>();
    private static final int[] STACKER_COLORS = new int[]{0xFF31C7EF, 0xFFF7D308, 0xFFAD4D9C, 0xFF42B642, 0xFFEF2029, 0xFF5A65AD, 0xFFEF7921, 0xFF6B6B73};

    private StackerGame currentStacker() {
        return Battle.started && Battle.game != null ? Battle.game : this.stacker;
    }

    boolean stackerActive() {
        if (this.app == PhoneUiBase.App.STACKER_PLAY && Compat.phoneOpen()) {
            StackerGame g = this.currentStacker();
            return g != null && !g.over();
        } else {
            return false;
        }
    }

    public void onBattleStarted() {
        this.stackerCountdown = 2000L;
        this.stackerNanos = 0L;
        this.stackerClearsSeen = 0;
        this.stackerPiecesSeen = 0;
        Arrays.fill(this.stackerHeld, true);
        if (Compat.phoneOpen() && this.app != PhoneUiBase.App.STACKER_PLAY) {
            this.go(PhoneUiBase.App.STACKER_PLAY);
        }

        ThePhoneMod.playClick(1.2F);
    }

    private void startSolo(StackerGame.Mode mode) {
        this.stackerMode = mode;
        this.stacker = new StackerGame(mode, System.nanoTime());
        this.stackerCountdown = 1500L;
        this.stackerNanos = 0L;
        this.stackerClearsSeen = 0;
        this.stackerPiecesSeen = 0;
        Arrays.fill(this.stackerHeld, true);
        if (this.app != PhoneUiBase.App.STACKER_PLAY) {
            this.go(PhoneUiBase.App.STACKER_PLAY);
        }
    }

    void drawStacker(Gfx g) {
        int top = this.header(g, "Stacker", true);
        int y = top + 6;
        int bx = this.sx + 6;
        int bw = this.sw - 12;
        if (Battle.inRoom()) {
            this.button(
                g,
                bx,
                y,
                bw,
                18,
                Battle.started ? "Back to the battle" : "Battle lobby",
                0xFFFF375F,
                -1,
                () -> this.go(Battle.started ? PhoneUiBase.App.STACKER_PLAY : PhoneUiBase.App.STACKER_BATTLE)
            );
            y += 24;
        }

        for (StackerGame.Mode m : new StackerGame.Mode[]{StackerGame.Mode.SPRINT, StackerGame.Mode.BLITZ, StackerGame.Mode.MARATHON}) {
            roundRect(g, bx, y, bw, 32, 7, 0xFF1C1C22);
            g.text("§l" + m.title, bx + 6, y + 5, -1);
            g.textScaled(m.blurb, bx + 6, y + 17, 0.65F, 0xFF9A9AA4);

            String best = switch (m) {
                case SPRINT -> Config.stackerSprintBest == 0 ? "" : fmtTime(Config.stackerSprintBest);
                case BLITZ -> Config.stackerBlitzBest == 0 ? "" : String.format("%,d", Config.stackerBlitzBest);
                case MARATHON -> Config.stackerMarathonBest == 0 ? "" : String.format("%,d", Config.stackerMarathonBest);
                default -> "";
            };
            if (!best.isEmpty()) {
                g.textScaled("BEST", bx + bw - 6 - this.font().width("BEST") * 0.6F, y + 6, 0.6F, 0xFF5E5E68);
                g.textScaled(best, bx + bw - 6 - this.font().width(best) * 0.75F, y + 15, 0.75F, 0xFFFFD54F);
            }

            this.hit(bx, y, bx + bw, y + 32, () -> this.startSolo(m));
            y += 36;
        }

        int invites = Battle.invites.size();
        this.button(
            g,
            bx,
            y,
            bw,
            18,
            invites > 0 ? "Battle (" + invites + " invite" + (invites == 1 ? "" : "s") + ")" : "Battle friends",
            0xFFFF375F,
            -1,
            () -> this.go(PhoneUiBase.App.STACKER_BATTLE)
        );
        y += 22;
        this.button(g, bx, y, bw, 16, "Controls", 0xFF3A3A42, -1, () -> this.go(PhoneUiBase.App.STACKER_KEYS));
        y += 22;
        g.textScaled("Wins: " + Config.stackerWins + "   Lines: " + String.format("%,d", Config.stackerLines), bx, y, 0.65F, 0xFF5E5E68);
        g.textScaled("Coins: " + Config.coins + " - spend them in Style", bx, y + 8, 0.65F, 0xFF5E5E68);
    }

    private static String fmtTime(long ms) {
        return String.format("%d:%02d.%03d", ms / 60000L, ms / 1000L % 60L, ms % 1000L);
    }

    void drawStackerKeys(Gfx g) {
        int top = this.header(g, "Controls", true);
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 4 - this.scroll;
        String hint = this.bindingAction >= 0 ? "Press a key - Backspace clears, Esc cancels" : "Tap a key to change it";
        this.centeredScaled(
            g, hint, this.sx + this.sw / 2, y, Math.min(0.6F, (float)(this.sw - 6) / this.font().width(hint)), this.bindingAction >= 0 ? 0xFFFFD54F : 0xFF5E5E68
        );
        y += 10;
        int kw = (this.sw - 70) / 2;

        for (int a = 0; a < Config.STACKER_ACTIONS.length; a++) {
            g.textScaled(Config.STACKER_ACTIONS[a], this.sx + 6, y + 4, 0.7F, -1);

            for (int k = 0; k < 2; k++) {
                int slot = a * 2 + k;
                int x = this.sx + this.sw - 4 - (2 - k) * (kw + 3);
                boolean waiting = this.bindingAction == slot;
                int key = Config.stackerKeys[slot];
                roundRect(g, x, y, kw, 13, 5, waiting ? 0xFF4A3F10 : 0xFF26262C);
                String name = waiting ? "..." : (key == 0 ? "-" : shortKeyName(key));
                float ks = Math.min(0.7F, (float)(kw - 3) / Math.max(1, this.font().width(name)));
                this.centeredScaled(
                    g,
                    ks < 0.45F ? this.ellipsize(name, (int)((kw - 3) / 0.45F)) : name,
                    x + kw / 2,
                    y + 3 + (ks < 0.7F ? 1 : 0),
                    Math.max(0.45F, ks),
                    key == 0 && !waiting ? 0xFF5E5E68 : -1
                );
                this.hit(x, y, x + kw, y + 13, () -> this.bindingAction = slot);
            }

            y += 16;
        }

        y += 4;
        y = this.toggle(g, y, "Repeat delay (DAS)", Config.stackerDas + " ms", () -> {
            int[] steps = new int[]{50, 83, 117, 133, 167, 200, 250, 300};
            Config.stackerDas = nextStep(steps, Config.stackerDas);
        });
        y = this.toggle(g, y, "Repeat speed (ARR)", Config.stackerArr == 0 ? "Instant" : Config.stackerArr + " ms", () -> {
            int[] steps = new int[]{0, 17, 33, 50, 83};
            Config.stackerArr = nextStep(steps, Config.stackerArr);
        });
        y = this.toggle(g, y, "Soft drop speed", Config.stackerSdf >= 41 ? "Instant" : Config.stackerSdf + "x", () -> {
            int[] steps = new int[]{5, 10, 20, 40, 41};
            Config.stackerSdf = nextStep(steps, Config.stackerSdf);
        });
        this.button(g, this.sx + 6, y + 4, this.sw - 12, 14, "Use WASD layout", 0xFF3A3A42, -1, () -> {
            System.arraycopy(Config.STACKER_WASD_KEYS, 0, Config.stackerKeys, 0, Config.stackerKeys.length);
            Config.save();
            this.toast("WASD controls");
        });
        y += 18;
        this.button(g, this.sx + 6, y + 4, this.sw - 12, 14, "Reset to defaults", 0xFF3A3A42, -1, () -> {
            System.arraycopy(Config.STACKER_DEFAULT_KEYS, 0, Config.stackerKeys, 0, Config.stackerKeys.length);
            Config.stackerDas = 167;
            Config.stackerArr = 33;
            Config.stackerSdf = 20;
            Config.save();
            this.toast("Default controls");
        });
        y += 22;
        g.endScissor();
        int content = y + this.scroll - top;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
        int bt = top;
        this.clipHits(firstHit, bt, bottom);
    }

    static String shortKeyName(int key) {
        String n = Compat.keyName(key);
        n = n.replace(" Arrow", "").replace("Arrow ", "");
        n = n.replace("Left ", "L ").replace("Right ", "R ");
        return n.replace("Control", "Ctrl").replace("Backspace", "Bksp").replace("Keypad ", "Num ");
    }

    private static int nextStep(int[] steps, int now) {
        for (int s : steps) {
            if (s > now) {
                return s;
            }
        }

        return steps[0];
    }

    void drawStackerBattle(Gfx g) {
        int top = this.header(g, "Battle", true);
        int bottom = this.sy + this.sh - 10;
        int y = top + 5;
        int bx = this.sx + 6;
        int bw = this.sw - 12;
        if (Battle.started) {
            this.go(PhoneUiBase.App.STACKER_PLAY);
        } else if (Battle.inRoom()) {
            boolean host = Battle.isHost();
            g.textScaled("IN THIS BATTLE (" + Battle.members.size() + "/8)", bx, y, 0.7F, 0xFF9A9AA4);
            y += 10;

            for (Entry<UUID, String> e : Battle.members.entrySet()) {
                this.avatar(g, e.getKey(), e.getValue(), bx + 8, y + 8, 7);
                this.fitText(g, e.getValue() + (e.getKey().equals(Battle.host) ? "  (host)" : ""), bx + 20, y + 4, bw - 22, -1);
                y += 18;
            }

            y += 4;
            if (host) {
                this.button(
                    g,
                    bx,
                    y,
                    bw,
                    18,
                    Battle.members.size() >= 2 ? "Start!" : "Waiting for players...",
                    Battle.members.size() >= 2 ? 0xFF34C759 : 0xFF2C2C33,
                    -1,
                    Battle::start
                );
                y += 22;
                g.textScaled("INVITE MORE", bx, y, 0.7F, 0xFF9A9AA4);
                y += 10;

                for (PhoneData.Contact c : ThePhoneMod.data.sortedContacts()) {
                    if (c.online && !Battle.members.containsKey(c.id) && y <= bottom - 18) {
                        this.avatar(g, c.id, c.shown(), bx + 8, y + 8, 7);
                        this.fitText(g, c.shown(), bx + 20, y + 4, bw - 62, 0xFFCFCFD6);
                        this.button(g, bx + bw - 38, y + 1, 38, 14, "Invite", 0xFF2F7CF6, -1, () -> {
                            Battle.invite(List.of(c.id));
                            this.toast("Invited " + c.shown());
                        });
                        y += 18;
                    }
                }
            } else {
                this.centeredScaled(g, "Waiting for the host to start...", this.sx + this.sw / 2, y + 2, 0.75F, 0xFF9A9AA4);
                y += 14;
            }

            this.button(g, bx, Math.min(y + 4, bottom - 18), bw, 14, "Leave", 0xFF3A3A42, 0xFFFF6961, () -> {
                Battle.leave();
                this.goBack();
            });
        } else {
            List<Battle.Invite> inv = List.copyOf(Battle.invites);
            if (!inv.isEmpty()) {
                g.textScaled("INVITES", bx, y, 0.7F, 0xFFFF6B8A);
                y += 10;

                for (Battle.Invite i : inv) {
                    this.avatar(g, i.from(), i.name(), bx + 8, y + 9, 8);
                    this.fitText(g, i.name(), bx + 20, y + 5, bw - 80, -1);
                    this.button(g, bx + bw - 58, y + 2, 34, 14, "Join", 0xFF34C759, -1, () -> Battle.join(i));
                    this.iconButton(g, Icons.CLOSE, bx + bw - 9, y + 9, 8, 0xFF9A9AA4, () -> Battle.decline(i));
                    y += 20;
                }

                y += 4;
            }

            g.textScaled("PICK FRIENDS TO BATTLE (ONLINE)", bx, y, 0.7F, 0xFF9A9AA4);
            y += 10;
            int shown = 0;

            for (PhoneData.Contact c : ThePhoneMod.data.sortedContacts()) {
                if (c.online) {
                    if (y > bottom - 40) {
                        break;
                    }

                    boolean on = this.battlePicks.contains(c.id);
                    roundRect(g, bx, y, bw, 18, 6, on ? 0xFF1F2B40 : 0xFF1C1C22);
                    this.avatar(g, c.id, c.shown(), bx + 9, y + 9, 7);
                    this.fitText(g, c.shown(), bx + 20, y + 5, bw - 36, -1);
                    circle(g, bx + bw - 9, y + 9, 5, on ? 0xFF2F7CF6 : 0xFF3A3A42);
                    this.hit(bx, y, bx + bw, y + 18, () -> {
                        if (!this.battlePicks.remove(c.id) && this.battlePicks.size() < 7) {
                            this.battlePicks.add(c.id);
                        }
                    });
                    y += 21;
                    shown++;
                }
            }

            if (shown == 0) {
                for (String l : this.wrap("None of your contacts are online right now. Battles are with your contacts on The Phone Mod.", (int)(bw / 0.7F))) {
                    g.textScaled(l, bx, y, 0.7F, 0xFF5E5E68);
                    y += 8;
                }
            }

            this.battlePicks.removeIf(id -> {
                PhoneData.Contact c = ThePhoneMod.data.contacts.get(id);
                return c == null || !c.online;
            });
            if (!this.battlePicks.isEmpty()) {
                this.button(g, bx, bottom - 18, bw, 16, "Invite " + this.battlePicks.size() + " to battle", 0xFFFF375F, -1, () -> {
                    Battle.create(new ArrayList<>(this.battlePicks));
                    this.battlePicks.clear();
                });
            }
        }
    }

    private void stackerInput(StackerGame game, long dt) {
        boolean[] down = new boolean[this.stackerHeld.length];
        boolean[] pressed = new boolean[this.stackerHeld.length];

        for (int a = 0; a < down.length; a++) {
            down[a] = Compat.keyDown(Config.stackerKeys[a * 2]) || Compat.keyDown(Config.stackerKeys[a * 2 + 1]);
            pressed[a] = down[a] && !this.stackerHeld[a];
            this.stackerHeld[a] = down[a];
        }

        if (pressed[8] && !Battle.started) {
            this.startSolo(this.stackerMode);
        } else if (this.stackerCountdown <= 0L && !game.over()) {
            if (pressed[0]) {
                this.stackerDir = -1;
                game.move(-1);
                this.stackerDasTime = 0L;
                this.stackerArrTime = 0L;
            } else if (pressed[1]) {
                this.stackerDir = 1;
                game.move(1);
                this.stackerDasTime = 0L;
                this.stackerArrTime = 0L;
            }

            if (this.stackerDir == -1 && !down[0]) {
                this.stackerDir = down[1] ? 1 : 0;
            }

            if (this.stackerDir == 1 && !down[1]) {
                this.stackerDir = down[0] ? -1 : 0;
            }

            if (this.stackerDir != 0 && !pressed[0] && !pressed[1]) {
                this.stackerDasTime += dt;
                if (this.stackerDasTime >= Config.stackerDas) {
                    if (Config.stackerArr == 0) {
                        while (game.move(this.stackerDir)) {
                        }
                    } else {
                        this.stackerArrTime += dt;

                        while (this.stackerArrTime >= Config.stackerArr) {
                            this.stackerArrTime = this.stackerArrTime - Config.stackerArr;
                            game.move(this.stackerDir);
                        }
                    }
                }
            }

            if (pressed[4]) {
                game.rotate(1);
            }

            if (pressed[5]) {
                game.rotate(-1);
            }

            if (pressed[6]) {
                game.rotate(2);
            }

            if (pressed[7]) {
                game.holdPiece();
            }

            if (down[2]) {
                if (Config.stackerSdf >= 41) {
                    game.softDrop(40);
                } else {
                    this.stackerSoftAcc = this.stackerSoftAcc + (float)(dt * Config.stackerSdf) / (float)Math.max(1L, game.gravityMs());
                    int rows = (int)this.stackerSoftAcc;
                    if (rows > 0) {
                        this.stackerSoftAcc -= rows;
                        game.softDrop(rows);
                    }
                }
            } else {
                this.stackerSoftAcc = 0.0F;
            }

            if (pressed[3]) {
                game.hardDrop();
            }
        }
    }

    void afterStackerUpdate(StackerGame game) {
        List<StackerGame.Clear> clears = game.clears();

        while (this.stackerClearsSeen < clears.size()) {
            StackerGame.Clear c = clears.get(this.stackerClearsSeen++);
            Rewards.onClear(c, game);
            if (c.lines() > 0) {
                ThePhoneMod.playClick(c.lines() < 4 && !c.tspin() ? 1.5F : 1.9F);
            }
        }

        if (game.pieces() != this.stackerPiecesSeen) {
            this.stackerPiecesSeen = game.pieces();
            Battle.boardChanged();
        }

        if (game == Battle.game) {
            Battle.tick();
        } else if (game.over() && this.stackerPaid != game) {
            this.stackerPaid = game;
            this.stackerCoins = Rewards.stackerOver(game);
        }
    }

    void drawStackerPlay(Gfx g) {
        StackerGame game = this.currentStacker();
        boolean battle = game != null && game == Battle.game;
        if (game == null) {
            this.goBack();
        } else {
            long now = System.nanoTime();
            long dt = this.stackerNanos == 0L ? 0L : Math.min(100L, (now - this.stackerNanos) / 1000000L);
            this.stackerNanos = now;
            if (Compat.phoneOpen()) {
                this.stackerInput(game, dt);
                game = this.currentStacker();
                if (this.stackerCountdown > 0L) {
                    this.stackerCountdown -= dt;
                } else {
                    game.update(dt);
                }

                this.afterStackerUpdate(game);
            } else {
                this.stackerNanos = 0L;
            }

            int y = this.sy + 15;
            Icons.centered(g, Icons.BACK, this.sx + 7, y + 6, 9.0F, 0xFF2F7CF6);
            this.hit(this.sx, y - 2, this.sx + 16, y + 14, this::goBack);
            String title = battle ? "Battle" : game.mode.title;
            g.text("§l" + title, this.sx + 16, y + 2, -1);

            String right = switch (game.mode) {
                case SPRINT -> fmtTime(game.elapsed());
                case BLITZ -> fmtTime(Math.max(0L, 120000L - game.elapsed()));
                default -> String.format("%,d", game.score());
            };
            g.textScaled(right, this.sx + this.sw - 5 - this.font().width(right) * 0.85F, y + 3, 0.85F, 0xFFFFD54F);
            int side = 22;
            int top = y + 16;
            int oppH = battle ? 48 : 0;
            int cell = Math.max(3, Math.min((this.sw - 2 * side - 6) / 10, (this.sh - (top - this.sy) - 40 - oppH) / 20));
            int bw = cell * 10;
            int bh = cell * 20;
            int bx = this.sx + (this.sw - bw) / 2;
            int by = top;
            g.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0xFF3A3A44);
            g.fill(bx, by, bx + bw, by + bh, 0xFF0A0A0E);

            for (int i = 1; i < 10; i++) {
                g.fill(bx + i * cell, by, bx + i * cell + 1, by + bh, 0xFF14141A);
            }

            for (int i = 1; i < 20; i++) {
                g.fill(bx, by + i * cell, bx + bw, by + i * cell + 1, 0xFF14141A);
            }

            for (int yy = 0; yy < 20; yy++) {
                for (int xx = 0; xx < 10; xx++) {
                    int v = game.cell(xx, yy);
                    if (v != 0) {
                        this.stackerSquare(g, bx + xx * cell, by + (19 - yy) * cell, cell, STACKER_COLORS[v - 1]);
                    }
                }
            }

            if (!game.over() && this.stackerCountdown <= 0L) {
                int k = game.kind();
                int[][] cs = StackerGame.cells(k, game.rot());
                int gy = game.ghostY();

                for (int[] c : cs) {
                    int cx = game.px() + c[0];
                    int cy = gy + c[1];
                    if (cy < 20) {
                        int px = bx + cx * cell;
                        int py = by + (19 - cy) * cell;
                        g.fill(px, py, px + cell, py + cell, STACKER_COLORS[k] & 16777215 | 1073741824);
                    }
                }

                float lock = game.lockProgress();
                int color = lock > 0.0F ? lerpColor(STACKER_COLORS[k], -1, lock * 0.5F) : STACKER_COLORS[k];

                for (int[] c : cs) {
                    int cx = game.px() + c[0];
                    int cy = game.py() + c[1];
                    if (cy < 20) {
                        this.stackerSquare(g, bx + cx * cell, by + (19 - cy) * cell, cell, color);
                    }
                }
            }

            int inc = Math.min(20, game.incomingLines());
            if (inc > 0) {
                g.fill(bx - 4, by + bh - inc * cell, bx - 2, by + bh, 0xFFFF3B30);
            }

            int mini = Math.max(2, Math.min(cell * 3 / 5, (side - 4) / 4));
            g.textScaled("HOLD", bx - side, by, 0.55F, 0xFF5E5E68);
            if (game.hold() >= 0) {
                this.miniPiece(g, game.hold(), bx - side + 1, by + 7, mini, game.holdUsed() ? 0xFF4A4A55 : STACKER_COLORS[game.hold()]);
            }

            g.textScaled("NEXT", bx + bw + 4, by, 0.55F, 0xFF5E5E68);
            int ny = by + 7;

            for (int k : game.preview()) {
                this.miniPiece(g, k, bx + bw + 4, ny, mini, STACKER_COLORS[k]);
                ny += mini * 2 + 5;
            }

            int ly = by + 34;
            int lx = bx - side;
            g.textScaled("LINES", lx, ly, 0.5F, 0xFF5E5E68);
            g.textScaled(game.mode == StackerGame.Mode.SPRINT ? game.lines() + "/40" : String.valueOf(game.lines()), lx, ly + 5, 0.7F, -1);
            ly += 16;
            if (game.mode == StackerGame.Mode.MARATHON || game.mode == StackerGame.Mode.BLITZ) {
                g.textScaled("LEVEL", lx, ly, 0.5F, 0xFF5E5E68);
                g.textScaled(String.valueOf(game.level()), lx, ly + 5, 0.7F, -1);
                ly += 16;
            }

            g.textScaled("PPS", lx, ly, 0.5F, 0xFF5E5E68);
            g.textScaled(String.format("%.2f", game.pps()), lx, ly + 5, 0.7F, -1);
            ly += 16;
            if (battle) {
                g.textScaled("SENT", lx, ly, 0.5F, 0xFF5E5E68);
                g.textScaled(String.valueOf(game.attackSent()), lx, ly + 5, 0.7F, -1);
            }

            StackerGame.Clear lc = game.lastClear();
            if (lc != null && game.elapsed() - lc.at() < 1500L) {
                int a = (int)(255.0F * (1.0F - (float)(game.elapsed() - lc.at()) / 1500.0F));
                if (a > 8) {
                    String what = lc.tspin()
                        ? (lc.mini() ? "T-SPIN MINI" : "T-SPIN")
                            + (lc.lines() > 0 ? " " + new String[]{"", "SINGLE", "DOUBLE", "TRIPLE"}[Math.min(3, lc.lines())] : "")
                        : (lc.lines() == 4 ? "QUAD" : (lc.lines() == 3 ? "TRIPLE" : (lc.lines() == 2 ? "DOUBLE" : "")));
                    int ty = by + bh + 3;
                    if (lc.perfect()) {
                        this.centeredScaled(g, "PERFECT CLEAR", this.sx + this.sw / 2, ty, 0.75F, a << 24 | 16766287);
                    } else if (!what.isEmpty()) {
                        this.centeredScaled(g, (lc.b2b() ? "B2B " : "") + what, this.sx + this.sw / 2, ty, 0.75F, a << 24 | (lc.tspin() ? 13667583 : 16777215));
                    }

                    if (lc.combo() >= 1) {
                        this.centeredScaled(g, lc.combo() + " COMBO", this.sx + this.sw / 2, ty + 8, 0.65F, a << 24 | 7259903);
                    }
                }
            }

            if (battle) {
                int oy = by + bh + 20;
                List<Battle.Opponent> opps = new ArrayList<>(Battle.opponents.values());
                int n = Math.max(1, opps.size());
                int oc = Math.max(1, Math.min(2, (this.sw - 8) / (n * 12)));
                int ow = oc * 10;
                int gap = Math.max(3, (this.sw - n * ow) / (n + 1));

                for (int i = 0; i < opps.size(); i++) {
                    Battle.Opponent o = opps.get(i);
                    int ox = this.sx + gap + i * (ow + gap);
                    g.fill(ox - 1, oy - 1, ox + ow + 1, oy + oc * 20 + 1, o.out ? 0xFF552222 : 0xFF3A3A44);
                    g.fill(ox, oy, ox + ow, oy + oc * 20, 0xFF0A0A0E);

                    for (int yy = 0; yy < 20; yy++) {
                        for (int xx = 0; xx < 10; xx++) {
                            if ((o.rows[yy] >> xx & 1) != 0) {
                                g.fill(ox + xx * oc, oy + (19 - yy) * oc, ox + (xx + 1) * oc, oy + (20 - yy) * oc, o.out ? 0xFF553333 : 0xFF8A8A96);
                            }
                        }
                    }

                    if (o.incoming > 0) {
                        g.fill(ox - 3, oy + oc * 20 - Math.min(20, o.incoming) * oc, ox - 2, oy + oc * 20, 0xFFFF3B30);
                    }

                    this.centeredScaled(g, this.ellipsize(o.name, (int)((ow + gap - 2) / 0.5F)), ox + ow / 2, oy + oc * 20 + 2, 0.5F, o.out ? 0xFF5E5E68 : -1);
                }
            }

            if (this.stackerCountdown > 0L && !game.over()) {
                String c = this.stackerCountdown > 1000L ? "READY" : "GO!";
                this.centeredScaled(g, c, this.sx + this.sw / 2, by + bh / 2 - 8, 2.0F, -1);
            }

            if (game.over()) {
                this.drawStackerResults(g, game, battle, bx, by, bw, bh);
            } else if (!Compat.phoneOpen()) {
                this.centeredScaled(g, "Paused", this.sx + this.sw / 2, by + bh / 2, 1.0F, 0xFF9A9AA4);
            }
        }
    }

    private void drawStackerResults(Gfx g, StackerGame game, boolean battle, int bx, int by, int bw, int bh) {
        int cw = this.sw - 16;
        int ch = battle ? 96 : 84;
        int cx = this.sx + 8;
        int cy = by + bh / 2 - ch / 2;
        g.fill(this.sx, by - 2, this.sx + this.sw, by + bh + 2, -1342177280);
        roundRect(g, cx, cy, cw, ch, 8, -267053538);
        int y = cy + 7;
        if (battle) {
            int place = Battle.myPlace;
            boolean allDone = true;

            for (Battle.Opponent o : Battle.opponents.values()) {
                if (!o.out) {
                    allDone = false;
                }
            }

            this.centeredScaled(
                g,
                place == 1 ? "§lYOU WIN!" : (place > 0 ? "§l#" + place + " of " + Battle.playersAtStart : "§lOut"),
                this.sx + this.sw / 2,
                y,
                1.2F,
                place == 1 ? 0xFFFFD54F : -1
            );
            y += 16;
            this.centeredScaled(
                g,
                game.lines() + " lines  " + game.attackSent() + " sent  " + String.format("%.2f", game.pps()) + " PPS",
                this.sx + this.sw / 2,
                y,
                0.65F,
                0xFF9A9AA4
            );
            y += 10;
            if (!allDone) {
                this.centeredScaled(g, "Others are still playing...", this.sx + this.sw / 2, y, 0.65F, 0xFF5E5E68);
            } else {
                Battle.Opponent best = null;

                for (Battle.Opponent o : Battle.opponents.values()) {
                    if (o.place == 1) {
                        best = o;
                    }
                }

                if (best != null) {
                    this.centeredScaled(g, this.ellipsize(best.name, (int)((cw - 30) / 0.7F)) + " won", this.sx + this.sw / 2, y, 0.7F, 0xFFFFD54F);
                }
            }

            y += 14;
            this.button(g, cx + 8, cy + ch - 22, cw - 16, 15, "Leave battle", 0xFF2F7CF6, -1, () -> {
                Battle.leave();
                this.back.clear();
                this.back.push(PhoneUiBase.App.HOME);
                this.app = PhoneUiBase.App.STACKER;
            });
        } else {
            this.centeredScaled(g, "§l" + (game.won() ? game.endReason() : game.endReason()), this.sx + this.sw / 2, y, 1.0F, game.won() ? 0xFFFFD54F : -1);
            y += 13;

            String big = switch (game.mode) {
                case SPRINT -> game.won() ? fmtTime(game.elapsed()) : game.lines() + " / 40 lines";
                default -> String.format("%,d", game.score());
            };
            this.centeredScaled(g, big, this.sx + this.sw / 2, y, 1.4F, -1);
            y += 15;

            boolean best = switch (game.mode) {
                case SPRINT -> game.won() && Config.stackerSprintBest == game.elapsed();
                case BLITZ -> Config.stackerBlitzBest == game.score() && game.score() > 0L;
                case MARATHON -> Config.stackerMarathonBest == game.score() && game.score() > 0L;
                default -> false;
            };
            this.centeredScaled(
                g,
                (best ? "New best!  " : "") + game.lines() + " lines  " + String.format("%.2f", game.pps()) + " PPS  +" + this.stackerCoins + " coins",
                this.sx + this.sw / 2,
                y,
                0.6F,
                best ? 0xFFFFD54F : 0xFF9A9AA4
            );
            int half = (cw - 20) / 2;
            this.button(g, cx + 6, cy + ch - 22, half, 15, "Retry", 0xFF2F7CF6, -1, () -> this.startSolo(game.mode));
            this.button(g, cx + 14 + half, cy + ch - 22, half, 15, "Menu", 0xFF3A3A42, -1, this::goBack);
        }
    }

    private void stackerSquare(Gfx g, int x, int y, int s, int color) {
        g.fill(x, y, x + s, y + s, color);
        if (s >= 5) {
            g.fill(x, y, x + s, y + 1, lerpColor(color, -1, 0.35F));
            g.fill(x, y + s - 1, x + s, y + s, lerpColor(color, 0xFF000000, 0.35F));
        }
    }

    private void miniPiece(Gfx g, int kind, int x, int y, int s, int color) {
        int[][] cs = StackerGame.cells(kind, 0);
        int minX = 9;
        int maxY = -9;

        for (int[] c : cs) {
            minX = Math.min(minX, c[0]);
            maxY = Math.max(maxY, c[1]);
        }

        for (int[] c : cs) {
            int px = x + (c[0] - minX) * s;
            int py = y + (maxY - c[1]) * s;
            g.fill(px, py, px + s - (s > 2 ? 1 : 0), py + s - (s > 2 ? 1 : 0), color);
        }
    }

    public StackerGame debugStacker() {
        return this.currentStacker();
    }

    public void debugStackerStart(String mode, long seed) {
        this.startSolo(StackerGame.Mode.valueOf(mode));
        this.stacker = new StackerGame(this.stackerMode, seed);
        this.stackerCountdown = 0L;
    }

    public void debugBind(int slot) {
        this.bindingAction = slot;
    }
}
