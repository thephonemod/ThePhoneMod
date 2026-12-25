package dev.thephonemod.ui;

import dev.thephonemod.HandPhone;
import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.games.ConnectFour;
import dev.thephonemod.games.FourOnline;
import dev.thephonemod.games.Sketch;
import dev.thephonemod.media.Drops;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.Photos;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;

abstract class PartyScreens extends PetScreens {
    static final int C4_COLOR = 0xFF1E5FD8;
    static final int SKETCH_COLOR = 0xFF00A86B;
    static final int C4_RED = 0xFFE53935;
    static final int C4_YELLOW = 0xFFFFC928;
    FourMode fourMode = FourMode.BOT;
    ConnectFour four;
    int fourLevel = 1;
    private long botMoveAt;
    private final Random fourRandom = new Random();
    private final Set<UUID> sketchPicks = new LinkedHashSet<>();
    final PhoneUiBase.Field sketchGuessField = new PhoneUiBase.Field(32);
    private int sketchColor = 0xFF111111;
    private int sketchWidth = 4;
    private boolean sketchStroking;
    private final List<Integer> strokePts = new ArrayList<>();
    private long strokeSentAt;
    static final int[] SKETCH_PALETTE = new int[]{
        0xFF111111,
        0xFF555555,
        0xFF9E9E9E,
        -1,
        0xFF8B1A1A,
        0xFFE53935,
        0xFFF48FB1,
        0xFFD81B60,
        0xFF6D4C41,
        0xFFA1887F,
        0xFFFF9800,
        0xFFFFCC99,
        -5317,
        0xFFC0CA33,
        0xFF8BC34A,
        0xFF43A047,
        0xFF1B5E20,
        0xFF00897B,
        0xFF4DD0E1,
        0xFF81D4FA,
        0xFF1E88E5,
        0xFF1A237E,
        0xFF8E24AA,
        0xFFB39DDB
    };
    static final int[] SKETCH_SIZES = new int[]{2, 4, 6, 9, 13, 18, 26, 36};
    private SketchTool sketchTool = SketchTool.PEN;
    private boolean sketchFilled;
    private boolean sketchPaletteOpen;
    private boolean sketchDebugHold;
    private boolean strokeCarried;
    private int spraySeed;
    private long sprayAt;
    private int canvasSX;
    private int canvasSY;
    private int canvasSS;
    private final Images.LiveTexture sketchTex = new Images.LiveTexture("sketch/canvas", true);
    private int sketchDrawn = -1;
    private int[] sketchPixels;

    public void onFourStarted() {
        this.fourMode = FourMode.ONLINE;
        if (this.app != PhoneUiBase.App.CONNECT4 && this.app != PhoneUiBase.App.GAMES) {
            ThePhoneMod.ui().toast("Connect Four with " + FourOnline.opponentName + " has started");
        } else {
            this.go(PhoneUiBase.App.CONNECT4_PLAY);
        }
    }

    private ConnectFour fourGame() {
        return this.fourMode == FourMode.ONLINE ? FourOnline.game : this.four;
    }

    void drawConnect4Menu(Gfx g) {
        int top = this.header(g, "Connect Four", true);
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 6 - this.scroll;
        if (FourOnline.playing()) {
            this.button(g, this.sx + 5, y, this.sw - 10, 15, "Back to game vs " + FourOnline.opponentName, 0xFF1E5FD8, -1, () -> {
                this.fourMode = FourMode.ONLINE;
                this.go(PhoneUiBase.App.CONNECT4_PLAY);
            });
            y += 20;
        } else if (this.four != null && this.four.winner == 0 && this.four.moves > 0) {
            this.button(g, this.sx + 5, y, this.sw - 10, 15, "Resume game", 0xFF1E5FD8, -1, () -> {
                this.fourMode = this.fourMode == FourMode.ONLINE ? FourMode.BOT : this.fourMode;
                this.go(PhoneUiBase.App.CONNECT4_PLAY);
            });
            y += 20;
        }

        g.textScaled("PLAY THE BOT", this.sx + 7, y, 0.65F, 0xFF9A9AA4);
        y += 9;
        String[] lv = new String[]{"Easy", "Medium", "Hard"};
        int lw = (this.sw - 10) / 3;

        for (int i = 0; i < 3; i++) {
            int li = i;
            roundRect(g, this.sx + 6 + i * lw, y, lw - 2, 13, 4, this.fourLevel == i ? 0xFF1E5FD8 : 0xFF202027);
            this.centeredScaled(g, lv[i], this.sx + 6 + i * lw + lw / 2 - 1, y + 4, 0.7F, this.fourLevel == i ? -1 : 0xFF9A9AA4);
            this.hit(this.sx + 6 + i * lw, y, this.sx + 6 + (i + 1) * lw - 2, y + 13, () -> this.fourLevel = li);
        }

        y += 17;
        this.button(g, this.sx + 5, y, this.sw - 10, 15, "New game vs bot (you go first)", 0xFF2C2C33, -1, () -> {
            this.fourMode = FourMode.BOT;
            this.four = new ConnectFour();
            this.go(PhoneUiBase.App.CONNECT4_PLAY);
        });
        y += 22;
        g.textScaled("TWO PLAYERS", this.sx + 7, y, 0.65F, 0xFF9A9AA4);
        y += 9;
        this.button(g, this.sx + 5, y, this.sw - 10, 15, "Pass and play on this phone", 0xFF2C2C33, -1, () -> {
            this.fourMode = FourMode.LOCAL;
            this.four = new ConnectFour();
            this.go(PhoneUiBase.App.CONNECT4_PLAY);
        });
        y += 22;
        g.textScaled("PLAY A FRIEND", this.sx + 7, y, 0.65F, 0xFF9A9AA4);
        y += 9;

        for (FourOnline.Invite inv : List.copyOf(FourOnline.invites)) {
            roundRect(g, this.sx + 5, y, this.sw - 10, 18, 5, 0xFF1E2A1E);
            this.fitText(g, inv.name() + " invited you", this.sx + 9, y + 5, this.sw - 54, -1);
            this.button(g, this.sx + this.sw - 40, y + 3, 32, 12, "Play", 0xFF34C759, -1, () -> {
                FourOnline.join(inv);
                this.toast("Joining...");
            });
            y += 21;
        }

        if (FourOnline.inRoom() && !FourOnline.started) {
            g.textScaled(
                this.ellipsize("Waiting for " + FourOnline.opponentName + " to join...", (int)((this.sw - 14) / 0.7F)), this.sx + 7, y + 2, 0.7F, 0xFFFFD60A
            );
            y += 12;
        }

        y = this.friendList(g, y, (id, name) -> {
            FourOnline.invite(id, name);
            this.toast("Invited " + name);
        });
        g.endScissor();
        int content = y + this.scroll - top;
        this.scroll = Math.max(0, Math.min(this.scroll, content - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
    }

    int friendList(Gfx g, int y, BiConsumer<UUID, String> invite) {
        int shown = 0;

        for (PhoneData.Contact c : ThePhoneMod.data.sortedContacts()) {
            if (c.mutual() && c.online) {
                shown++;
                roundRect(g, this.sx + 5, y, this.sw - 10, 18, 5, 0xFF1C1C22);
                this.avatar(g, c.id, c.shown(), this.sx + 14, y + 9, 5);
                this.fitText(g, c.shown(), this.sx + 23, y + 5, this.sw - 66, -1);
                UUID id = c.id;
                String name = c.shown();
                this.button(g, this.sx + this.sw - 42, y + 3, 34, 12, "Invite", 0xFF2F7CF6, -1, () -> invite.accept(id, name));
                y += 21;
            }
        }

        if (shown == 0) {
            g.textScaled(ThePhoneMod.relay.online() ? "No friends online right now" : ThePhoneMod.noService(), this.sx + 7, y + 2, 0.65F, 0xFF5E5E68);
            y += 12;
        }

        return y;
    }

    void drawConnect4(Gfx g) {
        ConnectFour game = this.fourGame();
        String title = this.fourMode == FourMode.ONLINE
            ? "vs " + FourOnline.opponentName
            : (this.fourMode == FourMode.BOT ? "vs bot" : "Pass and play");
        int top = this.header(g, title, true);
        if (game == null) {
            this.centered(g, "No game", this.sx + this.sw / 2, top + 30, 0xFF9A9AA4);
        } else {
            long now = System.currentTimeMillis();
            if (this.fourMode == FourMode.BOT && game.winner == 0 && game.turn == 2) {
                if (this.botMoveAt == 0L) {
                    this.botMoveAt = now + 450L;
                } else if (now >= this.botMoveAt) {
                    this.botMoveAt = 0L;
                    int col = game.botMove(this.fourLevel == 0 ? 2 : (this.fourLevel == 1 ? 4 : 7), this.fourLevel == 2 ? null : this.fourRandom);
                    if (col >= 0) {
                        game.drop(col);
                        ThePhoneMod.playClick(0.9F);
                    }
                }
            }

            int cell = Math.min((this.sw - 10) / 7, (this.sh - 80) / 6);
            int bw = cell * 7;
            int bh = cell * 6;
            int bx = this.sx + (this.sw - bw) / 2;
            int by = top + 22;
            int myDisc = this.fourMode == FourMode.ONLINE ? FourOnline.me : (this.fourMode == FourMode.BOT ? 1 : game.turn);
            String status;
            if (this.fourMode == FourMode.ONLINE && FourOnline.endedBy != null) {
                status = FourOnline.endedBy;
            } else if (game.winner == 3) {
                status = "It's a draw";
            } else if (game.winner != 0) {
                status = this.fourMode == FourMode.LOCAL
                    ? (game.winner == 1 ? "Red" : "Yellow") + " wins!"
                    : (game.winner == myDisc ? "You win!" : (this.fourMode == FourMode.BOT ? "The bot wins" : FourOnline.opponentName + " wins"));
            } else if (this.fourMode == FourMode.LOCAL) {
                status = (game.turn == 1 ? "Red" : "Yellow") + "'s turn";
            } else {
                status = game.turn == myDisc
                    ? "Your turn"
                    : (this.fourMode == FourMode.BOT ? "Bot is thinking..." : FourOnline.opponentName + "'s turn");
            }

            this.centeredScaled(g, status, this.sx + this.sw / 2, top + 5, 0.8F, game.winner != 0 && game.winner == myDisc ? 0xFF34C759 : -1);
            if (game.winner == 0) {
                int dc = game.turn == 1 ? 0xFFE53935 : 0xFFFFC928;
                circle(g, this.sx + this.sw / 2 + Math.round(this.font().width(status) * 0.4F) + 8, top + 8, 3, dc);
            }

            roundRect(g, bx - 3, by - 3, bw + 6, bh + 6, 6, 0xFF1E5FD8);

            for (int r = 0; r < 6; r++) {
                for (int c = 0; c < 7; c++) {
                    int v = game.cells[r][c];
                    int cx = bx + c * cell + cell / 2;
                    int cy = by + r * cell + cell / 2;
                    circle(g, cx, cy, cell / 2 - 1, v == 0 ? 0xFF0B0F1E : (v == 1 ? 0xFFE53935 : 0xFFFFC928));
                    if (v != 0) {
                        circle(g, cx - cell / 8, cy - cell / 8, Math.max(1, cell / 6), v == 1 ? 1157627903 : 1442840575);
                    }
                }
            }

            if (game.line != null && now / 300L % 2L == 0L) {
                for (int[] p : game.line) {
                    circle(g, bx + p[1] * cell + cell / 2, by + p[0] * cell + cell / 2, Math.max(2, cell / 5), -1);
                }
            } else if (game.lastRow >= 0) {
                g.fill(
                    bx + game.lastCol * cell + cell / 2 - 1,
                    by + game.lastRow * cell + cell / 2 - 1,
                    bx + game.lastCol * cell + cell / 2 + 1,
                    by + game.lastRow * cell + cell / 2 + 1,
                    -1996488705
                );
            }

            boolean canPlay = game.winner == 0
                && (
                    this.fourMode == FourMode.LOCAL
                        || this.fourMode == FourMode.BOT && game.turn == 1
                        || this.fourMode == FourMode.ONLINE && FourOnline.myTurn()
                );

            for (int c = 0; c < 7; c++) {
                int col = c;
                this.hit(bx + c * cell, by - 3, bx + (c + 1) * cell, by + bh + 3, () -> {
                    if (canPlay) {
                        if (this.fourMode == FourMode.ONLINE) {
                            FourOnline.drop(col);
                        } else if (game.drop(col)) {
                            ThePhoneMod.playClick(1.1F);
                        }
                    }
                });
            }

            int y = by + bh + 8;
            if (this.fourMode == FourMode.ONLINE) {
                if (FourOnline.playing()) {
                    this.button(g, this.sx + 5, y, this.sw - 10, 14, "Resign", 0xFF3A2328, 0xFFFF6961, FourOnline::resign);
                } else if (FourOnline.started && FourOnline.endedBy == null
                    || FourOnline.endedBy != null
                        && !FourOnline.endedBy.contains("left")
                        && !FourOnline.endedBy.contains("closed")
                        && !FourOnline.endedBy.contains("connection")) {
                    this.button(
                        g,
                        this.sx + 5,
                        y,
                        this.sw - 10,
                        14,
                        FourOnline.rematchAsked ? "Waiting for " + FourOnline.opponentName + "..." : (FourOnline.rematchOffered ? "Accept rematch" : "Rematch"),
                        0xFF1E5FD8,
                        -1,
                        FourOnline::rematch
                    );
                }
            } else if (game.winner != 0 || this.fourMode == FourMode.LOCAL) {
                this.button(g, this.sx + 5, y, this.sw - 10, 14, "New game", 0xFF1E5FD8, -1, () -> this.four = new ConnectFour());
            }
        }
    }

    @Override
    void onLeave(PhoneUiBase.App from) {
        super.onLeave(from);
        if (from == PhoneUiBase.App.CONNECT4_PLAY) {
            this.botMoveAt = 0L;
        }
    }

    public void onSketchStarted() {
        if (this.app != PhoneUiBase.App.SKETCH && this.app != PhoneUiBase.App.GAMES) {
            ThePhoneMod.ui().toast("Guess the Drawing has started");
        } else {
            this.go(PhoneUiBase.App.SKETCH_PLAY);
        }
    }

    void drawSketchMenu(Gfx g) {
        int top = this.header(g, "Guess the Drawing", true);
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 6 - this.scroll;
        if (Sketch.started && !Sketch.gameOver) {
            this.button(g, this.sx + 5, y, this.sw - 10, 15, "Back to the game", 0xFF00A86B, -1, () -> this.go(PhoneUiBase.App.SKETCH_PLAY));
            y += 20;
        }

        if (Sketch.inRoom() && !Sketch.started) {
            g.textScaled("IN THE ROOM", this.sx + 7, y, 0.65F, 0xFF9A9AA4);
            y += 9;

            for (Entry<UUID, String> e : Sketch.players.entrySet()) {
                roundRect(g, this.sx + 5, y, this.sw - 10, 16, 5, 0xFF1C1C22);
                this.avatar(g, e.getKey(), e.getValue(), this.sx + 13, y + 8, 4);
                this.fitText(g, e.getValue() + (e.getKey().equals(Sketch.host) ? " (host)" : ""), this.sx + 21, y + 4, this.sw - 30, -1);
                y += 18;
            }

            if (Sketch.isHost()) {
                boolean ok = Sketch.players.size() >= 2;
                this.button(
                    g,
                    this.sx + 5,
                    y,
                    this.sw - 10,
                    15,
                    ok ? "Start (" + Sketch.players.size() + " players)" : "Waiting for friends to join...",
                    ok ? 0xFF00A86B : 0xFF2C2C33,
                    ok ? -1 : 0xFF9A9AA4,
                    Sketch::start
                );
            } else {
                g.textScaled("Waiting for the host to start...", this.sx + 7, y + 3, 0.7F, 0xFFFFD60A);
            }

            y += 19;
            this.button(g, this.sx + 5, y, this.sw - 10, 13, "Leave", 0xFF3A2328, 0xFFFF6961, Sketch::leave);
            y += 18;
        }

        for (Sketch.Invite inv : List.copyOf(Sketch.invites)) {
            roundRect(g, this.sx + 5, y, this.sw - 10, 18, 5, 0xFF1E2A1E);
            this.fitText(g, inv.name() + " invited you", this.sx + 9, y + 5, this.sw - 54, -1);
            this.button(g, this.sx + this.sw - 40, y + 3, 32, 12, "Join", 0xFF34C759, -1, () -> {
                Sketch.join(inv);
                this.toast("Joining...");
            });
            y += 21;
        }

        g.textScaled(Sketch.inRoom() && !Sketch.started ? "INVITE MORE" : "NEW GAME: PICK FRIENDS (UP TO 7)", this.sx + 7, y, 0.6F, 0xFF9A9AA4);
        y += 9;
        int shown = 0;

        for (PhoneData.Contact c : ThePhoneMod.data.sortedContacts()) {
            if (c.mutual() && c.online && (!Sketch.inRoom() || !Sketch.players.containsKey(c.id))) {
                shown++;
                boolean on = this.sketchPicks.contains(c.id);
                roundRect(g, this.sx + 5, y, this.sw - 10, 16, 5, on ? 0xFF1E3A2E : 0xFF1C1C22);
                this.avatar(g, c.id, c.shown(), this.sx + 13, y + 8, 4);
                this.fitText(g, c.shown(), this.sx + 21, y + 4, this.sw - 44, -1);
                if (on) {
                    Icons.centered(g, Icons.CHECK, this.sx + this.sw - 14, y + 8, 8.0F, 0xFF34C759);
                }

                UUID id = c.id;
                this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 16, () -> {
                    if (!this.sketchPicks.remove(id) && this.sketchPicks.size() < 7) {
                        this.sketchPicks.add(id);
                    }
                });
                y += 18;
            }
        }

        if (shown == 0) {
            g.textScaled(ThePhoneMod.relay.online() ? "No friends online right now" : ThePhoneMod.noService(), this.sx + 7, y + 2, 0.65F, 0xFF5E5E68);
            y += 12;
        } else {
            boolean any = !this.sketchPicks.isEmpty();
            this.button(
                g,
                this.sx + 5,
                y + 2,
                this.sw - 10,
                15,
                Sketch.inRoom() && !Sketch.started ? "Invite" : "Make a room and invite",
                any ? 0xFF00A86B : 0xFF2C2C33,
                any ? -1 : 0xFF9A9AA4,
                () -> {
                    if (!this.sketchPicks.isEmpty()) {
                        if (Sketch.inRoom() && !Sketch.started) {
                            Sketch.invite(new ArrayList<>(this.sketchPicks));
                        } else {
                            Sketch.create(new ArrayList<>(this.sketchPicks));
                        }

                        this.toast("Invited " + this.sketchPicks.size());
                        this.sketchPicks.clear();
                    }
                }
            );
            y += 22;
        }

        for (String l : this.wrap(
            "Take turns drawing a secret word while everyone else guesses. The closest guess wins the round; most rounds won wins.",
            (int)((this.sw - 14) / 0.55F)
        )) {
            g.textScaled(l, this.sx + 7, y, 0.55F, 0xFF5E5E68);
            y += 7;
        }

        g.endScissor();
        int content = y + this.scroll - top;
        this.scroll = Math.max(0, Math.min(this.scroll, content - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
    }

    private float[] cursor() {
        if (this.lastMouseX < 0) {
            return null;
        } else {
            return HandPhone.handMode() ? HandPhone.toPhone(this.lastMouseX, this.lastMouseY) : new float[]{this.lastMouseX, this.lastMouseY};
        }
    }

    void drawSketch(Gfx g) {
        long now = System.currentTimeMillis();
        int top = this.header(g, Sketch.gameOver ? "Game over" : "Round " + (Sketch.round + 1) + " of " + Sketch.rounds, true);
        if (!Sketch.started) {
            this.centered(g, "Not in a game", this.sx + this.sw / 2, top + 30, 0xFF9A9AA4);
        } else {
            boolean drawer = Sketch.drawing();
            int y = top + 2;
            int n = Sketch.players.size();
            int cw = Math.max(1, (this.sw - 8) / Math.max(1, n));
            int i = 0;

            for (Entry<UUID, String> e : Sketch.players.entrySet()) {
                int x = this.sx + 4 + i * cw;
                boolean draws = e.getKey().equals(Sketch.drawer()) && !Sketch.gameOver;
                roundRect(g, x, y, cw - 2, 12, 3, draws ? lerpColor(0xFF00A86B, 0xFF000000, 0.4F) : 0xFF1C1C22);
                String label = (draws ? "✎" : "") + e.getValue();
                float s = Math.min(0.55F, (float)(cw - 18) / Math.max(1, this.font().width(label)));
                g.textScaled(label, x + 2, y + 4, s, -1);
                String w = String.valueOf(Sketch.wins.getOrDefault(e.getKey(), 0));
                g.textScaled("§l" + w, x + cw - 4 - this.font().width(w) * 0.65F, y + 3, 0.65F, 0xFFFFD60A);
                i++;
            }

            y += 15;
            if (Sketch.gameOver) {
                List<UUID> lead = Sketch.leaders();
                String names = String.join(" & ", lead.stream().map(u -> Sketch.players.getOrDefault(u, "?")).toList());
                this.centeredScaled(
                    g,
                    lead.isEmpty() ? "Nobody won a round" : (lead.contains(Compat.myId()) ? "You win!" : names + " wins!"),
                    this.sx + this.sw / 2,
                    y + 20,
                    1.0F,
                    -1
                );
                this.button(g, this.sx + 10, y + 40, this.sw - 20, 15, "Back to the menu", 0xFF00A86B, -1, () -> {
                    Sketch.leave();
                    this.goBack();
                });
            } else {
                long left = Sketch.msLeft(now);
                String hint = Sketch.revealText != null ? "" : (drawer ? "Draw: §l" + Sketch.word() : Sketch.blanks());
                g.textScaled(hint, this.sx + 6, y, 0.7F, drawer ? 0xFFFFD60A : -1);
                String t = Sketch.revealText != null ? "" : left / 1000L + "s";
                g.textScaled(t, this.sx + this.sw - 6 - this.font().width(t) * 0.7F, y, 0.7F, left < 10000L ? 0xFFFF3B30 : 0xFF9A9AA4);
                y += 9;
                int size = Math.min(this.sw - 8, this.sh - (y - this.sy) - (drawer ? 56 : 52));
                int cx = this.sx + (this.sw - size) / 2;
                int cy = y;
                this.canvasSX = cx;
                this.canvasSY = cy;
                this.canvasSS = size;
                this.renderSketch();
                g.fill(cx - 1, cy - 1, cx + size + 1, cy + size + 1, 0xFF4A4A55);
                if (this.sketchTex.prepare()) {
                    g.image(this.sketchTex.id, cx, cy, size, size, 0, 0, 128, 128, 128, 128);
                }

                if (drawer) {
                    this.sketchInput(now);
                    if (!this.sketchPaletteOpen) {
                        this.hit(cx, cy, cx + size, cy + size, () -> {
                            int[] p = this.toCanvas((float)this.clickX, (float)this.clickY);
                            if (p != null) {
                                this.toolDown(p[0], p[1]);
                            }
                        });
                    }
                } else {
                    this.sketchPaletteOpen = false;
                }

                if (Sketch.revealText != null) {
                    int ry = cy + size / 2 - 14;
                    roundRect(g, cx + 4, ry, size - 8, 28, 6, -535818220);
                    List<String> lines = this.wrap(Sketch.revealText, (int)((size - 16) / 0.62F));
                    int ly = ry + 14 - lines.size() * 4;

                    for (String l : lines) {
                        this.centeredScaled(g, l, this.sx + this.sw / 2, ly, 0.62F, Sketch.roundWinners.contains(Compat.myId()) ? 0xFF34C759 : -1);
                        ly += 8;
                    }
                }

                y = cy + size + 3;
                if (drawer) {
                    y = this.drawSketchTools(g, y);
                    this.drawGuessFeed(g, y, this.sy + this.sh - 10, true);
                    if (this.sketchPaletteOpen) {
                        this.drawSketchPalette(g, cx, cy, size);
                    }
                } else {
                    this.field(g, this.sketchGuessField, this.sx + 5, y, this.sw - 26, 13, Sketch.revealText != null ? "Next round soon..." : "Your guess");
                    this.roundButton(g, this.sx + this.sw - 11, y + 6, 6, Icons.SEND, 0xFF00A86B, -1, this::sendGuess);
                    y += 16;
                    this.drawGuessFeed(g, y, this.sy + this.sh - 10, false);
                }
            }
        }
    }

    private int drawSketchTools(Gfx g, int y) {
        int h = 12;
        int off = 0xFF2C2C33;
        SketchTool[] tools = SketchTool.values();
        int cells = tools.length + 1;
        int cw = (this.sw - 10) / cells;
        int x = this.sx + 5;

        for (SketchTool t : tools) {
            boolean on = t == this.sketchTool;
            roundRect(g, x, y, cw - 1, 12, 3, on ? 0xFF00A86B : 0xFF2C2C33);
            Icons.centered(g, this.toolIcon(t), x + (cw - 1) / 2.0F, y + 6.0F, 8.0F, -1);
            this.hit(x, y, x + cw - 1, y + 12, () -> this.pickTool(t));
            x += cw;
        }

        int sw2 = this.sx + this.sw - 5 - x;
        roundRect(g, x, y, sw2, 12, 3, this.sketchPaletteOpen ? -1 : 0xFF6A6A75);
        g.fill(x + 2, y + 2, x + sw2 - 2, y + 12 - 2, this.sketchTool == SketchTool.ERASER ? -1 : this.sketchColor);
        this.hit(x, y, x + sw2, y + 12, () -> this.sketchPaletteOpen = !this.sketchPaletteOpen);
        y += 14;
        int notch = Math.max(5, Math.min(8, (this.sw - 10) * 2 / 5 / SKETCH_SIZES.length));
        x = this.sx + 5;
        roundRect(g, x, y, notch * SKETCH_SIZES.length, 12, 3, 0xFF2C2C33);

        for (int k = 0; k < SKETCH_SIZES.length; k++) {
            int w = SKETCH_SIZES[k];
            int nx = x + k * notch;
            boolean on = w == this.sketchWidth;
            if (on) {
                roundRect(g, nx, y, notch, 12, 2, 0xFF00A86B);
            }

            int side = 1 + Math.round((float)(k * (Math.min(notch, 12) - 3)) / (SKETCH_SIZES.length - 1));
            int dx = nx + (notch - side) / 2;
            int dy = y + (12 - side) / 2;
            g.fill(dx, dy, dx + side, dy + side, -1);
            this.hit(nx, y, nx + notch, y + 12, () -> this.sketchWidth = w);
        }

        x += notch * SKETCH_SIZES.length + 3;
        int rest = this.sx + this.sw - 5 - x;
        int ib = Math.min(14, rest / 5);
        boolean cu = Sketch.canUndo();
        boolean cr = Sketch.canRedo();
        roundRect(g, x, y, ib - 1, 12, 3, 0xFF2C2C33);
        Icons.centered(g, SketchIcons.UNDO, x + (ib - 1) / 2.0F, y + 6.0F, 9.0F, cu ? -1 : 0xFF5A5A62);
        this.hit(x, y, x + ib - 1, y + 12, Sketch::undo);
        x += ib;
        roundRect(g, x, y, ib - 1, 12, 3, 0xFF2C2C33);
        Icons.centered(g, SketchIcons.REDO, x + (ib - 1) / 2.0F, y + 6.0F, 9.0F, cr ? -1 : 0xFF5A5A62);
        this.hit(x, y, x + ib - 1, y + 12, Sketch::redo);
        x += ib;
        rest = this.sx + this.sw - 5 - x;
        this.smallButton(g, x, y, rest / 2 - 1, 12, "Clear", 0xFF3A2328, this::askSketchClear);
        this.smallButton(g, x + rest / 2, y, rest - rest / 2, 12, "Done", 0xFF00A86B, Sketch::endRound);
        return y + 12 + 3;
    }

    private String[] toolIcon(SketchTool t) {
        return switch (t) {
            case PEN -> SketchIcons.PEN;
            case ERASER -> SketchIcons.ERASER;
            case FILL -> SketchIcons.BUCKET;
            case LINE -> SketchIcons.LINE;
            case RECT -> this.sketchFilled ? SketchIcons.RECT_FILLED : SketchIcons.RECT;
            case ELLIPSE -> this.sketchFilled ? SketchIcons.ELLIPSE_FILLED : SketchIcons.ELLIPSE;
            case SPRAY -> SketchIcons.SPRAY;
        };
    }

    private void pickTool(SketchTool t) {
        if (t == this.sketchTool && (t == SketchTool.RECT || t == SketchTool.ELLIPSE)) {
            this.sketchFilled = !this.sketchFilled;
            this.toast(this.sketchFilled ? "Filled shapes" : "Outline shapes");
        }

        this.sketchTool = t;
    }

    private void smallButton(Gfx g, int x, int y, int w, int h, String label, int bg, Runnable r) {
        roundRect(g, x, y, w, h, Math.min(4, h / 2), bg);
        float sc = Math.max(0.4F, Math.min(0.7F, (float)(w - 3) / this.font().width(label)));
        this.centeredScaled(g, label, x + w / 2, y + Math.round((h - 8.0F * sc) / 2.0F), sc, -1);
        this.hit(x, y, x + w, y + h, r);
    }

    private void askSketchClear() {
        if (!Sketch.strokes.isEmpty()) {
            this.openPopup(
                "Clear the whole drawing?",
                List.of(new PhoneUiBase.PopItem("Clear for everyone", 0xFFFF3B30, Sketch::clearCanvas), new PhoneUiBase.PopItem("Cancel", -1, () -> {}))
            );
        }
    }

    private void drawSketchPalette(Gfx g, int cx, int cy, int size) {
        this.hit(-10000, -10000, 10000, 10000, () -> this.sketchPaletteOpen = false);
        int cols = 6;
        int rows = (SKETCH_PALETTE.length + cols - 1) / cols;
        int cell = Math.min(18, (size - 10) / cols);
        int w = cell * cols + 8;
        int ph = cell * rows + 16;
        int px = cx + (size - w) / 2;
        int py = cy + Math.max(2, (size - ph) / 2);
        roundRect(g, px - 1, py - 1, w + 2, ph + 2, 6, -2013265920);
        roundRect(g, px, py, w, ph, 5, -232644056);
        g.textScaled("§lColours", px + 5, py + 3, 0.6F, 0xFF9A9AA4);
        this.hit(px, py, px + w, py + ph, () -> {});

        for (int k = 0; k < SKETCH_PALETTE.length; k++) {
            int c = SKETCH_PALETTE[k];
            int bx = px + 4 + k % cols * cell;
            int by = py + 12 + k / cols * cell;
            if (c == this.sketchColor) {
                g.fill(bx, by, bx + cell - 1, by + cell - 1, -1);
            }

            g.fill(bx + 1, by + 1, bx + cell - 2, by + cell - 2, c == -1 ? 0xFF8A8A92 : 0xFF000000);
            g.fill(bx + 2, by + 2, bx + cell - 3, by + cell - 3, c);
            this.hit(bx, by, bx + cell, by + cell, () -> {
                this.sketchColor = c;
                if (this.sketchTool == SketchTool.ERASER) {
                    this.sketchTool = SketchTool.PEN;
                }

                this.sketchPaletteOpen = false;
            });
        }
    }

    private void drawGuessFeed(Gfx g, int y, int bottom, boolean drawer) {
        List<Sketch.Guess> gs = Sketch.guesses;

        for (int k = gs.size() - 1; k >= 0 && y + 7 <= bottom; k--) {
            Sketch.Guess gu = gs.get(k);
            boolean mine = gu.from().equals(Compat.myId());
            String heat = gu.closeness() >= 1.0F ? "got it!" : (gu.closeness() > 0.7F ? "very close" : (gu.closeness() > 0.45F ? "warm" : "cold"));
            String text = !mine && !drawer && Sketch.revealText == null ? "guessed, " + heat : "\"" + gu.text() + "\", " + heat;
            int col = gu.closeness() >= 1.0F ? 0xFF34C759 : (gu.closeness() > 0.7F ? 0xFFFF9F0A : (gu.closeness() > 0.45F ? 0xFFFFD60A : 0xFF9A9AA4));
            g.textScaled(this.ellipsize(gu.name() + ": " + text, (int)((this.sw - 12) / 0.58F)), this.sx + 6, y, 0.58F, col);
            y += 7;
        }
    }

    void sendGuess() {
        String t = this.sketchGuessField.get().strip();
        if (!t.isEmpty()) {
            Sketch.guess(t);
            this.sketchGuessField.set("");
        }
    }

    @Override
    boolean submitExtra(PhoneUiBase.Field f) {
        if (f == this.sketchGuessField) {
            this.sendGuess();
            return true;
        } else {
            return super.submitExtra(f);
        }
    }

    private void sketchInput(long now) {
        if (this.sketchStroking) {
            boolean down = this.leftHeld || this.sketchDebugHold;
            float[] c = this.sketchDebugHold ? null : this.cursor();
            if (down && c != null) {
                int[] p = this.toCanvas(c[0], c[1]);
                if (p != null) {
                    this.toolMove(p[0], p[1]);
                }
            }

            if (down
                && this.sketchTool == SketchTool.SPRAY
                && now - this.sprayAt > 45L
                && this.strokePts.size() >= 2
                && this.strokePts.size() < 1024) {
                this.strokePts.add(this.strokePts.get(this.strokePts.size() - 2));
                this.strokePts.add(this.strokePts.get(this.strokePts.size() - 2));
                this.strokeCarried = false;
                this.sprayAt = now;
            }

            if (down && !this.shapeTool() && (now - this.strokeSentAt > 120L || this.strokePts.size() >= 400)) {
                this.flushStroke(true);
                this.strokeSentAt = now;
            }

            if (!down) {
                this.toolUp();
            }
        }
    }

    void sketchDrag() {
        if (this.sketchStroking && this.app == PhoneUiBase.App.SKETCH_PLAY && Sketch.drawing()) {
            float[] c = this.cursor();
            if (c != null) {
                int[] p = this.toCanvas(c[0], c[1]);
                if (p != null) {
                    this.toolMove(p[0], p[1]);
                }
            }
        }
    }

    private int[] toCanvas(float px, float py) {
        if (this.canvasSS <= 0) {
            return null;
        }

        int x = Math.round((px - this.canvasSX) / this.canvasSS * 255.0F);
        int y = Math.round((py - this.canvasSY) / this.canvasSS * 255.0F);
        return new int[]{Math.max(0, Math.min(255, x)), Math.max(0, Math.min(255, y))};
    }

    private boolean shapeTool() {
        return this.sketchTool == SketchTool.LINE
            || this.sketchTool == SketchTool.RECT
            || this.sketchTool == SketchTool.ELLIPSE;
    }

    private int strokeColor() {
        return this.sketchTool == SketchTool.ERASER ? -1 : this.sketchColor;
    }

    private void toolDown(int x, int y) {
        if (Sketch.drawing()) {
            if (this.sketchTool == SketchTool.FILL) {
                Sketch.beginAction();
                Sketch.shape(1, this.sketchColor, 1, new int[]{x, y}, 0);
                Sketch.endAction();
            } else {
                this.sketchStroking = true;
                this.strokePts.clear();
                this.strokePts.add(x);
                this.strokePts.add(y);
                if (this.shapeTool()) {
                    this.strokePts.add(x);
                    this.strokePts.add(y);
                }

                this.strokeCarried = false;
                this.strokeSentAt = this.sprayAt = System.currentTimeMillis();
                this.spraySeed = ThreadLocalRandom.current().nextInt();
                Sketch.beginAction();
            }
        }
    }

    private void toolMove(int x, int y) {
        if (this.sketchStroking) {
            int n = this.strokePts.size();
            if (this.shapeTool()) {
                this.strokePts.set(2, x);
                this.strokePts.set(3, y);
            } else if (n < 2 || this.strokePts.get(n - 2) != x || this.strokePts.get(n - 1) != y) {
                if (n < 1024) {
                    this.strokePts.add(x);
                    this.strokePts.add(y);
                    this.strokeCarried = false;
                }
            }
        }
    }

    private void toolUp() {
        if (this.sketchStroking) {
            if (this.shapeTool()) {
                for (Sketch.Stroke st : this.shapeStrokes()) {
                    if (st.kind() == 0) {
                        Sketch.stroke(st.color(), st.width(), st.points());
                    } else {
                        Sketch.shape(st.kind(), st.color(), st.width(), st.points(), st.seed());
                    }
                }
            } else {
                this.flushStroke(false);
            }

            this.sketchStroking = false;
            this.strokePts.clear();
            Sketch.endAction();
        }
    }

    private void flushStroke(boolean more) {
        if (this.strokePts.size() >= 2 && !this.strokeCarried) {
            int[] pts = this.pointsNow();
            if (this.sketchTool == SketchTool.SPRAY) {
                Sketch.shape(4, this.sketchColor, this.sketchWidth, pts, this.spraySeed);
                this.spraySeed = ThreadLocalRandom.current().nextInt();
            } else {
                if (pts.length == 2) {
                    pts = new int[]{pts[0], pts[1], pts[0], pts[1]};
                }

                Sketch.stroke(this.strokeColor(), this.sketchWidth, pts);
            }

            int lx = this.strokePts.get(this.strokePts.size() - 2);
            int ly = this.strokePts.get(this.strokePts.size() - 1);
            this.strokePts.clear();
            if (more) {
                this.strokePts.add(lx);
                this.strokePts.add(ly);
                this.strokeCarried = true;
            }
        }
    }

    private int[] pointsNow() {
        int[] pts = new int[this.strokePts.size()];

        for (int k = 0; k < pts.length; k++) {
            pts[k] = this.strokePts.get(k);
        }

        return pts;
    }

    private List<Sketch.Stroke> shapeStrokes() {
        if (this.strokePts.size() < 4) {
            return List.of();
        }

        int x0 = this.strokePts.get(0);
        int y0 = this.strokePts.get(1);
        int x1 = this.strokePts.get(2);
        int y1 = this.strokePts.get(3);
        List<Sketch.Stroke> out = new ArrayList<>(2);
        switch (this.sketchTool) {
            case LINE:
                out.add(new Sketch.Stroke(this.sketchColor, this.sketchWidth, new int[]{x0, y0, x1, y1}));
                break;
            case RECT:
                if (this.sketchFilled) {
                    out.add(new Sketch.Stroke(2, this.sketchColor, this.sketchWidth, new int[]{x0, y0, x1, y1}, 0));
                }

                out.add(new Sketch.Stroke(this.sketchColor, this.sketchWidth, Sketch.rectPoints(x0, y0, x1, y1)));
                break;
            case ELLIPSE:
                if (this.sketchFilled) {
                    out.add(new Sketch.Stroke(3, this.sketchColor, this.sketchWidth, new int[]{x0, y0, x1, y1}, 0));
                }

                out.add(new Sketch.Stroke(this.sketchColor, this.sketchWidth, Sketch.ellipsePoints(x0, y0, x1, y1)));
        }

        return out;
    }

    private List<Sketch.Stroke> previewStrokes() {
        if (!this.sketchStroking || this.strokePts.isEmpty()) {
            return List.of();
        } else if (this.shapeTool()) {
            return this.shapeStrokes();
        } else if (this.strokeCarried && this.strokePts.size() == 2) {
            return List.of();
        } else {
            return this.sketchTool == SketchTool.SPRAY
                ? List.of(new Sketch.Stroke(4, this.sketchColor, this.sketchWidth, this.pointsNow(), this.spraySeed))
                : List.of(new Sketch.Stroke(this.strokeColor(), this.sketchWidth, this.pointsNow()));
        }
    }

    private void renderSketch() {
        List<Sketch.Stroke> preview = this.previewStrokes();
        int key = Objects.hash(
            Sketch.version,
            Sketch.round,
            this.strokePts,
            this.sketchStroking,
            this.sketchTool,
            this.sketchColor,
            this.sketchWidth,
            this.sketchFilled,
            this.spraySeed
        );
        if (key != this.sketchDrawn || this.sketchPixels == null) {
            this.sketchDrawn = key;
            int n = 128;
            List<Sketch.Stroke> all = new ArrayList<>(Sketch.strokes);
            all.addAll(preview);
            int[] px = Sketch.render(all, n);
            this.sketchPixels = px;
            this.sketchTex.setArgb(px, n, n);
        }
    }

    public void onFilesDropped(List<Path> files) {
        if (this.webFiles(files)) {
            return;
        }

        if (files.size() == 1 && java.nio.file.Files.isDirectory(files.get(0))) {
            if (dev.thephonemod.Transfer.add(files.get(0))) {
                this.openMove();
            } else {
                this.toast("No old phone in that folder");
            }
        } else if (!files.isEmpty()) {
            if (files.size() > 4) {
                this.toast("Drop up to 4 files at once");
                files = files.subList(0, 4);
            }

            List<Path> todo = List.copyOf(files);
            PhoneUiBase.App target = this.app;
            UUID peer = this.chatPeer;
            this.toast(
                todo.size() == 1 ? "Reading " + this.ellipsize(String.valueOf(todo.get(0).getFileName()), 120) + "..." : "Reading " + todo.size() + " files..."
            );
            Thread t = new Thread(() -> {
                for (Path p : todo) {
                    Drops.Result r = Drops.read(p);
                    String saved = null;
                    if (r instanceof Drops.Still st) {
                        try {
                            saved = Photos.saveImported(st.image(), st.png());
                        } catch (Exception e) {
                            ThePhoneMod.LOG.warn("The Phone Mod: couldn't save a dropped picture", e);
                            r = new Drops.Refused(st.name(), "couldn't save it");
                        }
                    }

                    Drops.Result res = r;
                    String rel = saved;
                    Minecraft.getInstance().execute(() -> this.placeDrop(res, rel, target, peer));
                }
            }, "The Phone Mod drop");
            t.setDaemon(true);
            t.start();
        }
    }

    void placeDrop(Drops.Result r, String savedPhoto, PhoneUiBase.App target, UUID peer) {
        if (r instanceof Drops.Refused ref) {
            this.toast("Can't use " + this.ellipsize(ref.name(), 90) + ": " + ref.why());
        } else if (r instanceof Drops.Moving mv) {
            this.openEditor(mv.clip());
            this.toast(mv.name().toLowerCase(Locale.ROOT).endsWith(".gif") ? "GIF ready to post on Mine" : "Video ready to post on Mine");
        } else if (savedPhoto != null) {
            if (target == PhoneUiBase.App.GALLERY && this.app == PhoneUiBase.App.GALLERY && this.galleryPicking()) {
                String why = this.blogPickMode ? "Picture added to your post" : (this.emojiPickMode ? "" : (this.pickFor != null ? "" : "Picture sent"));
                this.pickGalleryPhoto(savedPhoto);
                if (!why.isEmpty()) {
                    this.toast(why);
                }
            } else if (target == PhoneUiBase.App.CHAT && peer != null) {
                ThePhoneMod.sendText(peer, "", savedPhoto);
                this.toast("Picture sent");
            } else if (target == PhoneUiBase.App.EMOJI_ADD && this.app == PhoneUiBase.App.EMOJI_ADD) {
                this.emojiPhoto = savedPhoto;
                this.toast("Picture set for your emoji");
            } else if (target == PhoneUiBase.App.PROFILE && this.app == PhoneUiBase.App.PROFILE) {
                String photo = savedPhoto;
                this.openPopup(
                    "Use this picture as",
                    List.of(
                        new PhoneUiBase.PopItem("Profile picture", -1, () -> this.usePhoto(photo, "avatar")),
                        new PhoneUiBase.PopItem("Wallpaper", -1, () -> this.usePhoto(photo, "wallpaper"))
                    )
                );
            } else if (target == PhoneUiBase.App.BLOG_WRITE) {
                this.blogPhoto = savedPhoto;
                this.toast("Picture added to your post");
            } else if (target == PhoneUiBase.App.PIXEL) {
                this.importPixel(savedPhoto);
            } else {
                this.toast("Saved to Photos");
                if (this.app == target && target != PhoneUiBase.App.GALLERY) {
                    this.viewing = savedPhoto;
                    this.go(PhoneUiBase.App.PHOTO);
                }
            }
        }
    }

    public String debugDropState() {
        return "app="
            + this.app
            + " blogPhoto="
            + this.blogPhoto
            + " emojiPhoto="
            + this.emojiPhoto
            + " pickFor="
            + this.pickFor
            + " popup="
            + (this.popup != null)
            + " toast='"
            + lastToast
            + "'";
    }

    public void debugPickMode(String mode) {
        this.blogPickMode = mode.equals("blog");
        this.emojiPickMode = mode.equals("emoji");
        this.attachMode = false;
        this.pickFor = !mode.equals("avatar") && !mode.equals("wallpaper") ? null : mode;
        this.go(PhoneUiBase.App.GALLERY);
        Photos.refresh();
    }

    public void debugMineComments(boolean open) {
        this.mineCommentsOpen = open;
    }

    public void debugSketchGuess(String text) {
        this.sketchGuessField.set(text);
        this.sendGuess();
    }

    public boolean debugStreamCorner() {
        return this.streamCornerShown();
    }

    public Drops.Result debugDrop(Path p) {
        return Drops.read(p);
    }

    public void debugFour(String mode) {
        this.fourMode = FourMode.valueOf(mode);
        this.four = new ConnectFour();
        this.go(PhoneUiBase.App.CONNECT4_PLAY);
    }

    public ConnectFour debugFourGame() {
        return this.fourGame();
    }

    public int[] debugSketchCanvas() {
        return new int[]{this.canvasSX, this.canvasSY, this.canvasSS, this.sketchStroking ? 1 : 0, this.strokePts.size() / 2};
    }

    public void debugSketchStroke(int[] pts) {
        Sketch.stroke(this.sketchColor, this.sketchWidth, pts);
    }

    public void debugSketchOpen() {
        this.go(PhoneUiBase.App.SKETCH_PLAY);
    }

    public void debugSketchBrush(String tool, int color, int width, boolean filled) {
        this.sketchTool = SketchTool.valueOf(tool);
        this.sketchColor = color;
        this.sketchWidth = width;
        this.sketchFilled = filled;
    }

    public void debugSketchPress(int x, int y) {
        this.toolDown(x, y);
        this.sketchDebugHold = this.sketchStroking;
    }

    public void debugSketchMove(int... pts) {
        for (int k = 0; k + 1 < pts.length; k += 2) {
            this.toolMove(pts[k], pts[k + 1]);
        }
    }

    public void debugSketchRelease() {
        this.sketchDebugHold = false;
        this.toolUp();
    }

    public void debugSketchDrag(int... pts) {
        this.debugSketchPress(pts[0], pts[1]);
        this.debugSketchMove(pts);
        this.debugSketchRelease();
    }

    public void debugSketchPalette(boolean open) {
        this.sketchPaletteOpen = open;
    }

    public void debugSketchAskClear() {
        this.clickX = this.canvasSX + this.canvasSS / 2.0;
        this.clickY = this.canvasSY + this.canvasSS / 2.0;
        this.askSketchClear();
    }

    public int[] debugSketchPixels() {
        this.renderSketch();
        return this.sketchPixels == null ? new int[0] : (int[])this.sketchPixels.clone();
    }

    enum FourMode {
        BOT,
        LOCAL,
        ONLINE;
    }

    enum SketchTool {
        PEN,
        ERASER,
        FILL,
        LINE,
        RECT,
        ELLIPSE,
        SPRAY;
    }
}
