package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.games.BeatHop;
import dev.thephonemod.games.Chess;
import dev.thephonemod.games.ChessOnline;
import dev.thephonemod.games.Digger;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvents;

abstract class ArcadeScreens extends ToolScreens {
    static final int CHESS_COLOR = 0xFF6B4A2B;
    private ChessMode chessMode = ChessMode.BOT;
    private Chess chess;
    private Chess.Level chessLevel = Chess.Level.MEDIUM;
    private boolean chessMeWhite = true;
    private int chessPick = -1;
    private int promoFrom = -1;
    private int promoTo = -1;
    private CompletableFuture<Chess.Move> botThinking;
    private String chessEnded;
    private boolean chessPaid;
    private int menuColour;
    private static final String[][] PIECES = new String[][]{
        null,
        {"..........", "....##....", "...####...", "...####...", "....##....", "...####...", "....##....", "...####...", "..######..", "..######.."},
        {"..........", "...#.##...", "...#####..", "..######..", ".###.###..", ".##..###..", ".....###..", "....####..", "..######..", "..######.."},
        {"....##....", "...####...", "...#.##...", "...##.#...", "...####...", "....##....", "....##....", "...####...", "..######..", "..######.."},
        {"..........", "..#.##.#..", "..######..", "...####...", "...####...", "...####...", "...####...", "..######..", "..######..", "..######.."},
        {".#..##..#.", ".#.####.#.", ".########.", "..######..", "...####...", "...####...", "....##....", "...####...", "..######..", "..######.."},
        {"....##....", "...####...", "....##....", "...####...", "..######..", "...####...", "...####...", "...####...", "..######..", "..######.."}
    };
    static final int DIGGER_COLOR = 0xFF1F8A8A;
    private static final String[] ORE = new String[]{
        "dsssssdssssssssd",
        "sssddsssssdsssss",
        "ssGgsssssssssdss",
        "sdggsssdsssGgsss",
        "ssssssssssssggss",
        "ssssdssGgsssssds",
        "dssssssggsdsssss",
        "sssssssssssssssd",
        "ssGgssdsssssGgss",
        "ssggssssssssggss",
        "sdsssssssdssssss",
        "ssssssGgsssssdss",
        "ssdsssggssssssss",
        "sssssssssssGgsss",
        "ssssdssssdssggsd",
        "dsssssssssssssss"
    };
    private static final String[] GEM = new String[]{"..wGGG..", ".wGGGGG.", "GGGGGGGG", ".GGGGGG.", "..GGGG..", "...GG...", "........", "........"};
    private int diggerTab;
    private long diggerPressed;
    private final List<Floater> floaters = new ArrayList<>();
    private boolean confirmDescend;
    private BeatHop hop;
    private int hopLevel;
    private boolean hopPractice;
    private int hopAttempt;
    private long hopLast;
    private float hopAcc;
    private float hopRot;
    private long hopDiedAt;
    private float hopDiedX;
    private float hopDiedY;
    private int hopBeat = -1;
    private float hopTime;

    void piece(Gfx g, int p, int x, int y, int px) {
        if (p != 0) {
            String[] s = PIECES[Math.abs(p)];
            int fill = p > 0 ? 0xFFF4EFE6 : 0xFF2A2A31;
            int edge = p > 0 ? 0xFF2A2A31 : 0xFFD8D2C6;

            for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                sprite(g, s, x + d[0], y + d[1], px, false, c -> edge);
            }

            sprite(g, s, x, y, px, false, c -> fill);
        }
    }

    private void loadChess() {
        if (this.chess == null && !Config.chessSave.isEmpty()) {
            String[] parts = Config.chessSave.split("\\|", -1);
            if (parts.length >= 3) {
                try {
                    this.chessLevel = Chess.Level.valueOf(parts[0]);
                    this.chessMeWhite = Boolean.parseBoolean(parts[1]);
                    Chess c = new Chess();

                    for (String u : parts[2].trim().split(" ")) {
                        if (u.length() >= 4) {
                            int from = u.charAt(0) - 'a' + (u.charAt(1) - '1') * 8;
                            int to = u.charAt(2) - 'a' + (u.charAt(3) - '1') * 8;
                            int promo = u.length() > 4 ? "..nbrq".indexOf(u.charAt(4)) : 0;
                            if (!c.play(new Chess.Move(from, to, Math.max(0, promo)))) {
                                break;
                            }
                        }
                    }

                    this.chess = c;
                    this.chessMode = ChessMode.BOT;
                    this.chessEnded = null;
                    this.chessPaid = c.result() != Chess.Result.PLAYING;
                } catch (IllegalArgumentException e) {
                    Config.chessSave = "";
                }
            }
        }
    }

    private void saveChess() {
        if (this.chessMode == ChessMode.BOT && this.chess != null && this.chess.result() == Chess.Result.PLAYING && this.chessEnded == null) {
            StringBuilder b = new StringBuilder();

            for (Chess.Move m : this.chess.history) {
                b.append(m.uci()).append(' ');
            }

            Config.chessSave = this.chessLevel.name() + "|" + this.chessMeWhite + "|" + b.toString().trim();
            Config.save();
        } else {
            if (this.chessMode == ChessMode.BOT && !Config.chessSave.isEmpty()) {
                Config.chessSave = "";
                Config.save();
            }
        }
    }

    private void newBotGame() {
        this.chessMode = ChessMode.BOT;
        this.chess = new Chess();
        this.chessMeWhite = this.menuColour == 2 ? new Random().nextBoolean() : this.menuColour == 0;
        this.chessEnded = null;
        this.chessPaid = false;
        this.chessPick = this.promoFrom = -1;
        this.botThinking = null;
        this.saveChess();
        if (this.app != PhoneUiBase.App.CHESS_PLAY) {
            this.go(PhoneUiBase.App.CHESS_PLAY);
        }
    }

    private void newLocalGame() {
        this.chessMode = ChessMode.LOCAL;
        this.chess = new Chess();
        this.chessMeWhite = true;
        this.chessEnded = null;
        this.chessPick = this.promoFrom = -1;
        this.botThinking = null;
        if (this.app != PhoneUiBase.App.CHESS_PLAY) {
            this.go(PhoneUiBase.App.CHESS_PLAY);
        }
    }

    public void onChessStarted() {
        this.chessMode = ChessMode.ONLINE;
        this.chessPick = this.promoFrom = -1;
        this.botThinking = null;
        if (this.app != PhoneUiBase.App.CHESS_PLAY) {
            this.go(PhoneUiBase.App.CHESS_PLAY);
        }

        this.toast(ChessOnline.meWhite ? "You're white, your move" : "You're black, " + ChessOnline.opponentName + " moves first");
    }

    private String localEnded() {
        return this.chessMode == ChessMode.ONLINE ? null : this.chessEnded;
    }

    private Chess board() {
        return this.chessMode == ChessMode.ONLINE ? ChessOnline.game : this.chess;
    }

    private boolean meWhite() {
        return this.chessMode == ChessMode.ONLINE
            ? ChessOnline.meWhite
            : (this.chessMode == ChessMode.LOCAL ? this.board() != null && this.board().white : this.chessMeWhite);
    }

    void drawChessMenu(Gfx g) {
        this.loadChess();
        int top = this.header(g, "Chess", true);
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 6 - this.scroll;
        if (this.chess != null && this.chessMode == ChessMode.BOT && this.chess.result() == Chess.Result.PLAYING && this.chessEnded == null) {
            this.button(
                g, this.sx + 5, y, this.sw - 10, 16, "Resume game (" + this.chessLevel.label + ")", 0xFF3A6B2B, -1, () -> this.go(PhoneUiBase.App.CHESS_PLAY)
            );
            y += 22;
        }

        if (ChessOnline.started && ChessOnline.endedBy == null && ChessOnline.game != null && ChessOnline.game.result() == Chess.Result.PLAYING) {
            this.button(g, this.sx + 5, y, this.sw - 10, 16, "Back to game vs " + ChessOnline.opponentName, 0xFF2B4A6B, -1, () -> {
                this.chessMode = ChessMode.ONLINE;
                this.go(PhoneUiBase.App.CHESS_PLAY);
            });
            y += 22;
        }

        g.textScaled("PLAY THE BOT", this.sx + 7, y, 0.65F, 0xFF9A9AA4);
        y += 9;
        Chess.Level[] levels = Chess.Level.values();

        for (int i = 0; i < levels.length; i++) {
            Chess.Level l = levels[i];
            boolean on = this.chessLevel == l;
            int perRow = i < 3 ? 3 : 2;
            int col = i < 3 ? i : i - 3;
            int cw = (this.sw - 10) / perRow;
            int x = this.sx + 5 + col * cw;
            int yy = y + (i < 3 ? 0 : 16);
            roundRect(g, x + 1, yy, cw - 2, 14, 4, on ? 0xFF6B4A2B : 0xFF202027);
            this.centeredScaled(g, l.label, x + cw / 2, yy + 4, 0.7F, on ? -1 : 0xFF9A9AA4);
            this.hit(x, yy, x + cw, yy + 14, () -> this.chessLevel = l);
        }

        y += 34;
        String[] colours = new String[]{"White", "Black", "Random"};
        int pw = (this.sw - 10) / 3;
        g.textScaled("You play", this.sx + 7, y, 0.6F, 0xFF5E5E68);
        y += 7;

        for (int i = 0; i < 3; i++) {
            int c = i;
            int x = this.sx + 5 + i * pw;
            roundRect(g, x + 1, y, pw - 2, 13, 4, this.menuColour == i ? 0xFF3A3A44 : 0xFF202027);
            this.centeredScaled(g, colours[i], x + pw / 2, y + 4, 0.7F, this.menuColour == i ? -1 : 0xFF9A9AA4);
            this.hit(x, y, x + pw, y + 13, () -> this.menuColour = c);
        }

        y += 17;
        this.button(g, this.sx + 5, y, this.sw - 10, 16, "New game vs bot", 0xFF6B4A2B, -1, this::newBotGame);
        y += 24;
        g.textScaled("TWO PLAYERS", this.sx + 7, y, 0.65F, 0xFF9A9AA4);
        y += 9;
        this.button(g, this.sx + 5, y, this.sw - 10, 16, "Pass and play on this phone", 0xFF2C2C33, -1, this::newLocalGame);
        y += 24;
        g.textScaled("PLAY A FRIEND", this.sx + 7, y, 0.65F, 0xFF9A9AA4);
        y += 9;

        for (ChessOnline.Invite inv : List.copyOf(ChessOnline.invites)) {
            roundRect(g, this.sx + 5, y, this.sw - 10, 18, 5, 0xFF1E2A1E);
            this.fitText(g, inv.name() + " invited you", this.sx + 9, y + 5, this.sw - 54, -1);
            this.button(g, this.sx + this.sw - 40, y + 3, 32, 12, "Play", 0xFF34C759, -1, () -> {
                this.chessMode = ChessMode.ONLINE;
                ChessOnline.join(inv);
                this.toast("Joining...");
            });
            y += 21;
        }

        if (ChessOnline.inRoom() && !ChessOnline.started) {
            g.textScaled(
                this.ellipsize("Waiting for " + ChessOnline.opponentName + " to join...", (int)((this.sw - 14) / 0.7F)), this.sx + 7, y + 2, 0.7F, 0xFFFFD60A
            );
            y += 12;
        }

        int shown = 0;

        for (PhoneData.Contact c : ThePhoneMod.data.sortedContacts()) {
            if (c.mutual() && c.online) {
                shown++;
                roundRect(g, this.sx + 5, y, this.sw - 10, 18, 5, 0xFF1C1C22);
                this.avatar(g, c.id, c.shown(), this.sx + 14, y + 9, 5);
                this.fitText(g, c.shown(), this.sx + 23, y + 5, this.sw - 66, -1);
                UUID id = c.id;
                String name = c.shown();
                this.button(g, this.sx + this.sw - 42, y + 3, 34, 12, "Invite", 0xFF2F7CF6, -1, () -> {
                    ChessOnline.invite(id, name);
                    this.toast("Invited " + name);
                });
                y += 21;
            }
        }

        if (shown == 0) {
            for (String l : this.wrap(
                ThePhoneMod.relay.online()
                    ? "No friends online right now. Contacts who are on show up here."
                    : ThePhoneMod.noService() + ", online games need the relay.",
                (int)((this.sw - 14) / 0.65F)
            )) {
                g.textScaled(l, this.sx + 7, y, 0.65F, 0xFF5E5E68);
                y += 8;
            }
        }

        y += 6;
        g.textScaled("Wins against the bot: " + Config.chessWins, this.sx + 7, y, 0.65F, 0xFFFFD54F);
        y += 10;
        g.endScissor();
        int content = y + this.scroll - top;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
    }

    void drawChessPlay(Gfx g) {
        Chess c = this.board();
        if (c == null) {
            this.goBack();
        } else {
            this.tickBot(c);

            String title = switch (this.chessMode) {
                case BOT -> "vs Bot (" + this.chessLevel.label + ")";
                case LOCAL -> "Pass and play";
                case ONLINE -> "vs " + ChessOnline.opponentName;
            };
            int top = this.header(g, title, true);
            int cell = Math.min((this.sw - 6) / 8, (this.sh - 120) / 8);
            int bs = cell * 8;
            int bx = this.sx + (this.sw - bs) / 2;
            int by = top + 16;
            boolean flip = this.chessMode == ChessMode.LOCAL ? false : !this.meWhite();
            int material = 0;
            int[] val = new int[]{0, 1, 3, 3, 5, 9, 0};

            for (int p : c.board) {
                material += p > 0 ? val[p] : -val[-p];
            }

            String topName = this.chessMode == ChessMode.BOT
                ? "Bot"
                : (this.chessMode == ChessMode.LOCAL ? "Black" : ChessOnline.opponentName);
            String bottomName = this.chessMode == ChessMode.LOCAL ? "White" : "You";
            int topAdv = flip ? material : -material;
            g.textScaled(this.ellipsize(topName, 90) + (topAdv > 0 ? "  +" + topAdv : ""), bx, top + 5, 0.75F, -1);
            g.textScaled(bottomName + (-topAdv > 0 ? "  +" + -topAdv : ""), bx, by + bs + 4, 0.75F, -1);
            int check = c.inCheck() ? c.kingSquare(c.white) : -1;
            List<Chess.Move> targets = this.chessPick >= 0 ? c.movesFrom(this.chessPick) : List.of();

            for (int i = 0; i < 64; i++) {
                int f = i % 8;
                int r = i / 8;
                int col = flip ? 7 - f : f;
                int row = flip ? r : 7 - r;
                int x = bx + col * cell;
                int y = by + row * cell;
                boolean light = (f + r) % 2 == 1;
                int color = light ? 0xFFEBD9B4 : 0xFFB07D4E;
                if (c.last != null && (c.last.from() == i || c.last.to() == i)) {
                    color = lerpColor(color, 0xFFD6D25A, 0.45F);
                }

                if (i == this.chessPick) {
                    color = lerpColor(color, 0xFF6FA8DC, 0.55F);
                }

                if (i == check) {
                    color = lerpColor(color, 0xFFE0352B, 0.6F);
                }

                g.fill(x, y, x + cell, y + cell, color);
                int px = Math.max(1, cell / 12);
                this.piece(g, c.board[i], x + (cell - 10 * px) / 2, y + (cell - 10 * px) / 2, px);
                for (Chess.Move m : targets) {
                    if (m.to() == i) {
                        if (c.board[i] != 0) {
                            g.fill(x, y, x + cell, y + 2, 1711276032);
                            g.fill(x, y + cell - 2, x + cell, y + cell, 1711276032);
                        } else {
                            circle(g, x + cell / 2, y + cell / 2, Math.max(2, cell / 6), 1426063360);
                        }
                        break;
                    }
                }

                if (col == 0) {
                    g.textScaled(String.valueOf((char)(49 + r)), x + 1, y + 1, 0.45F, light ? 0xFFB07D4E : 0xFFEBD9B4);
                }

                if (row == 7) {
                    g.textScaled(String.valueOf((char)(97 + f)), x + cell - 4, y + cell - 4, 0.45F, light ? 0xFFB07D4E : 0xFFEBD9B4);
                }

                int sq = i;
                this.hit(x, y, x + cell, y + cell, () -> this.chessTap(sq));
            }

            String status = this.chessStatus(c);
            int sy2 = by + bs + 14;
            this.centeredScaled(
                g,
                this.ellipsize(status, (int)((this.sw - 8) / 0.8F)),
                this.sx + this.sw / 2,
                sy2,
                0.8F,
                !status.contains("win") && (!status.startsWith("You") || !status.contains("won")) ? -1 : 0xFF34C759
            );
            boolean over = c.result() != Chess.Result.PLAYING
                || this.localEnded() != null
                || this.chessMode == ChessMode.ONLINE && ChessOnline.endedBy != null;
            int bw = (this.sw - 14) / 2;
            int yb = this.sy + this.sh - 28;
            if (over) {
                this.payChess(c);
                this.button(
                    g,
                    this.sx + 5,
                    yb,
                    this.sw - 10,
                    15,
                    this.chessMode == ChessMode.ONLINE ? "Back to Chess" : "New game",
                    0xFF2F7CF6,
                    -1,
                    () -> {
                        if (this.chessMode == ChessMode.ONLINE) {
                            ChessOnline.leave();
                            this.goBack();
                        } else if (this.chessMode == ChessMode.LOCAL) {
                            this.newLocalGame();
                        } else {
                            this.newBotGame();
                        }
                    }
                );
            } else if (this.chessMode == ChessMode.ONLINE) {
                this.button(
                    g,
                    this.sx + 5,
                    yb,
                    bw,
                    15,
                    ChessOnline.drawOfferedToMe ? "Accept draw" : "Offer draw",
                    0xFF2C2C33,
                    ChessOnline.drawOfferedToMe ? 0xFF34C759 : -1,
                    ChessOnline::offerDraw
                );
                this.button(g, this.sx + 9 + bw, yb, bw, 15, "Resign", 0xFF4A1A17, 0xFFFF6B60, ChessOnline::resign);
            } else {
                this.button(g, this.sx + 5, yb, bw, 15, "Undo", 0xFF2C2C33, -1, this::chessUndo);
                this.button(
                    g,
                    this.sx + 9 + bw,
                    yb,
                    bw,
                    15,
                    "Resign",
                    0xFF4A1A17,
                    0xFFFF6B60,
                    () -> {
                        this.chessEnded = this.chessMode == ChessMode.LOCAL
                            ? (c.white ? "White resigned, Black wins" : "Black resigned, White wins")
                            : "You resigned";
                        this.saveChess();
                    }
                );
            }

            if (this.promoFrom >= 0) {
                this.drawPromotion(g, c, bx, by, bs);
            }
        }
    }

    private void drawPromotion(Gfx g, Chess c, int bx, int by, int bs) {
        g.fill(bx, by, bx + bs, by + bs, -1442840576);
        int w = 104;
        int x0 = this.sx + (this.sw - w) / 2;
        int y0 = by + bs / 2 - 18;
        roundRect(g, x0 - 4, y0 - 12, w + 8, 44, 6, -266330073);
        this.centeredScaled(g, "Promote to", this.sx + this.sw / 2, y0 - 9, 0.7F, -1);
        int sign = c.white ? 1 : -1;
        int[] options = new int[]{5, 4, 3, 2};

        for (int i = 0; i < 4; i++) {
            int x = x0 + i * 26;
            roundRect(g, x, y0, 24, 24, 4, 0xFFEBD9B4);
            this.piece(g, sign * options[i], x + 2, y0 + 2, 2);
            int pr = options[i];
            this.hit(x, y0, x + 24, y0 + 24, () -> {
                Chess.Move m = new Chess.Move(this.promoFrom, this.promoTo, pr);
                this.promoFrom = -1;
                this.playMove(c, m);
            });
        }

        this.hit(bx, by, bx + bs, by + bs, () -> this.promoFrom = -1);
        List<PhoneUiBase.Hit> mine = new ArrayList<>(this.hits.subList(this.hits.size() - 5, this.hits.size() - 1));
        this.hits.subList(this.hits.size() - 5, this.hits.size() - 1).clear();
        this.hits.addAll(mine);
    }

    private boolean myMove(Chess c) {
        if (c.result() == Chess.Result.PLAYING && this.localEnded() == null) {
            return switch (this.chessMode) {
                case BOT -> c.white == this.chessMeWhite && this.botThinking == null;
                case LOCAL -> true;
                case ONLINE -> ChessOnline.myTurn();
            };
        } else {
            return false;
        }
    }

    private void chessTap(int sq) {
        Chess c = this.board();
        if (c != null && this.promoFrom < 0 && this.myMove(c)) {
            int sign = c.white ? 1 : -1;
            if (this.chessPick >= 0) {
                for (Chess.Move m : c.movesFrom(this.chessPick)) {
                    if (m.to() == sq) {
                        if (c.promotes(this.chessPick, sq)) {
                            this.promoFrom = this.chessPick;
                            this.promoTo = sq;
                        } else {
                            this.playMove(c, new Chess.Move(this.chessPick, sq, 0));
                        }

                        this.chessPick = -1;
                        return;
                    }
                }
            }

            this.chessPick = c.board[sq] * sign > 0 && sq != this.chessPick ? sq : -1;
        }
    }

    private void playMove(Chess c, Chess.Move m) {
        this.chessPick = -1;
        if (this.chessMode == ChessMode.ONLINE) {
            ChessOnline.move(m);
        } else if (c.play(m)) {
            ThePhoneMod.playClick(1.2F);
            this.saveChess();
        }
    }

    private void chessUndo() {
        Chess c = this.board();
        if (c != null && !c.history.isEmpty() && this.botThinking == null) {
            int back = this.chessMode == ChessMode.BOT ? (c.white == this.chessMeWhite ? 2 : 1) : 1;
            List<Chess.Move> keep = c.history.subList(0, Math.max(0, c.history.size() - back));
            Chess n = new Chess();

            for (Chess.Move m : List.copyOf(keep)) {
                n.play(m);
            }

            this.chess = n;
            this.chessPick = -1;
            this.saveChess();
        }
    }

    private void tickBot(Chess c) {
        if (this.chessMode == ChessMode.BOT && this.chessEnded == null && c.result() == Chess.Result.PLAYING) {
            if (this.botThinking != null) {
                if (this.botThinking.isDone()) {
                    Chess.Move m = this.botThinking.getNow(null);
                    this.botThinking = null;
                    if (m != null && c.white != this.chessMeWhite) {
                        c.play(m);
                        ThePhoneMod.playClick(0.9F);
                        this.saveChess();
                    }
                }
            } else if (c.white != this.chessMeWhite) {
                Chess copy = new Chess();

                for (Chess.Move m : c.history) {
                    copy.play(m);
                }

                Chess.Level level = this.chessLevel;
                long minDone = System.currentTimeMillis() + 350L;
                this.botThinking = CompletableFuture.supplyAsync(() -> {
                    Chess.Move m = copy.botMove(level, new Random());
                    long wait = minDone - System.currentTimeMillis();
                    if (wait > 0L) {
                        try {
                            Thread.sleep(wait);
                        } catch (InterruptedException ignored) {
                        }
                    }

                    return m;
                });
            }
        }
    }

    private String chessStatus(Chess c) {
        if (this.chessMode == ChessMode.ONLINE && ChessOnline.endedBy != null) {
            return ChessOnline.endedBy;
        }

        if (this.localEnded() != null) {
            return this.localEnded();
        }

        Chess.Result r = c.result();
        boolean meW = this.chessMode == ChessMode.LOCAL || this.meWhite();
        switch (r) {
            case WHITE_MATES:
            case BLACK_MATES:
                boolean whiteWon = r == Chess.Result.WHITE_MATES;
                if (this.chessMode == ChessMode.LOCAL) {
                    return "Checkmate, " + (whiteWon ? "White" : "Black") + " wins";
                }

                return whiteWon == meW ? "Checkmate, you win!" : "Checkmate, you lost";
            case STALEMATE:
                return "Stalemate, a draw";
            case FIFTY_MOVES:
                return "Draw (50 moves without a capture)";
            case REPETITION:
                return "Draw by repetition";
            case MATERIAL:
                return "Draw, nobody can checkmate";
            default:
                String check = c.inCheck() ? "Check! " : "";

                return switch (this.chessMode) {
                    case BOT -> this.botThinking == null && c.white == this.chessMeWhite ? check + "Your move" : check + "Bot is thinking...";
                    case LOCAL -> check + (c.white ? "White" : "Black") + " to move";
                    case ONLINE -> ChessOnline.myTurn() ? check + "Your move" : check + ChessOnline.opponentName + " is thinking...";
                };
        }
    }

    private void payChess(Chess c) {
        if (this.chessMode == ChessMode.BOT && !this.chessPaid) {
            this.chessPaid = true;
            this.saveChess();
            Chess.Result r = c.result();
            boolean won = this.chessEnded == null
                && r == Chess.Result.WHITE_MATES == this.chessMeWhite
                && (r == Chess.Result.WHITE_MATES || r == Chess.Result.BLACK_MATES);
            if (won) {
                int coins = switch (this.chessLevel) {
                    case BEGINNER -> 10;
                    case EASY -> 20;
                    case MEDIUM -> 40;
                    case HARD -> 80;
                    case EXPERT -> 150;
                };
                Config.coins += coins;
                Config.coinsEarned += coins;
                Config.chessWins++;
                Config.save();
                this.toast("You won! +" + coins + " coins");
            }
        }
    }

    void drawDigger(Gfx g) {
        Digger.open();
        if (Digger.welcome != null) {
            this.toast(Digger.welcome);
            Digger.welcome = null;
        }

        int top = this.header(g, "Gem Digger", true);
        long now = System.currentTimeMillis();
        String gems = Digger.format(Digger.gems);
        float gs = Math.min(1.6F, (float)(this.sw - 10) / Math.max(1, this.font().width(gems)));
        this.centeredScaled(g, gems, this.sx + this.sw / 2, top + 4, gs, 0xFF7DF9FF);
        String rate = Digger.frenzy()
            ? "GEM RUSH x" + Digger.frenzyMult() + " · " + (Digger.frenzyUntil - now) / 1000L + "s"
            : Digger.format(Digger.rate()) + " per second";
        this.centeredScaled(g, rate, this.sx + this.sw / 2, top + 6 + Math.round(8.0F * gs), 0.7F, Digger.frenzy() ? 0xFFFF9F0A : 0xFF9A9AA4);
        int size = Math.min(64, this.sw - 60);
        int ox = this.sx + (this.sw - size) / 2;
        int oy = top + 26;
        float squash = now - this.diggerPressed < 90L ? 0.92F : 1.0F;
        int px = size / 16;
        float cx = ox + size / 2.0F;
        float cy = oy + size / 2.0F;
        g.push(cx - size / 2.0F * squash, cy - size / 2.0F * squash, squash);
        sprite(g, ORE, 0, 0, px, false, cxx -> {
            return switch (cxx) {
                case 100 -> 0xFF6A6A70;
                case 103 -> 0xFF22C7D6;
                case 115 -> 0xFF8A8A8E;
                default -> 0xFF9FF6FF;
            };
        });
        g.pop();
        this.hit(ox, oy, ox + size, oy + size, () -> this.diggerTap(cx, cy));
        if (Digger.luckyUntil != 0L) {
            int lx = this.sx + 6 + Math.round(Digger.luckyX * (this.sw - 24));
            int ly = oy - 6 + Math.round(Digger.luckyY * (size + 4));
            float bob = (float)Math.sin(now / 150.0) * 1.5F;
            if (now / 120L % 4L != 0L) {
                circle(g, lx + 8, Math.round(ly + 8 + bob), 9, 872407142);
            }

            sprite(g, GEM, lx, Math.round(ly + bob), 2, false, cxx -> cxx == 119 ? -1 : 0xFFFFD43B);
            this.hit(lx - 3, ly - 3, lx + 19, ly + 19, () -> {
                String whatx = Digger.catchLucky();
                if (whatx != null) {
                    this.toast(whatx);
                    ThePhoneMod.playClick(1.8F);
                }
            });
        }

        this.floaters.removeIf(f -> now - f.at() > 700L);

        for (Floater f : this.floaters) {
            float t = (float)(now - f.at()) / 700.0F;
            int alpha = Math.max(0, Math.min(255, Math.round(255.0F * (1.0F - t))));
            this.centeredScaled(g, f.text(), Math.round(f.x()), Math.round(f.y() - t * 20.0F), 0.75F, alpha << 24 | 8255999);
        }

        int ty = oy + size + 6;
        String[] tabs = new String[]{"Miners", "Pickaxes", Digger.relicsToGain() > 0L ? "Relics •" : "Relics"};
        int tw = (this.sw - 12) / 3;
        roundRect(g, this.sx + 5, ty, this.sw - 10, 13, 6, 0xFF202027);

        for (int i = 0; i < 3; i++) {
            int x = this.sx + 6 + i * tw;
            if (this.diggerTab == i) {
                roundRect(g, x, ty + 1, tw, 11, 5, 0xFF3A3A44);
            }

            float tsc = Math.min(0.7F, (float)(tw - 6) / Math.max(1, this.font().width(tabs[i])));
            this.centeredScaled(g, tabs[i], x + tw / 2, ty + 4 + Math.round((0.7F - tsc) * 4.0F), tsc, this.diggerTab == i ? -1 : 0xFF9A9AA4);
            int t = i;
            this.hit(x, ty, x + tw, ty + 13, () -> {
                this.diggerTab = t;
                this.confirmDescend = false;
                this.scroll = 0;
            });
        }

        int listTop = ty + 16;
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, listTop, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = listTop - this.scroll;
        if (this.diggerTab == 0) {
            for (int i = 0; i < Digger.MINERS.length; i++) {
                Digger.Miner m = Digger.MINERS[i];
                double cost = Digger.cost(i);
                boolean can = Digger.gems >= cost;
                if (i > 0 && Digger.owned[i - 1] == 0 && Digger.owned[i] == 0) {
                    roundRect(g, this.sx + 4, y, this.sw - 8, 22, 5, 0xFF16161B);
                    g.textScaled("???", this.sx + 9, y + 7, 0.75F, 0xFF5E5E68);
                    y += 25;
                    break;
                }

                roundRect(g, this.sx + 4, y, this.sw - 8, 22, 5, can ? 0xFF1C1C22 : 0xFF16161B);
                int owned = Digger.owned[i];
                int costW = (int)(this.font().width(Digger.format(cost)) * 0.7F);
                this.fitText(g, m.name(), this.sx + 9, y + 3, this.sw - 24 - costW, 0.8F, can ? -1 : 0xFF9A9AA4);
                g.textScaled(
                    this.ellipsize(Digger.format(Digger.minerRate(i)) + "/s each · " + m.blurb(), (int)((this.sw - 50) / 0.55F)),
                    this.sx + 9,
                    y + 13,
                    0.55F,
                    0xFF5E5E68
                );
                String c = Digger.format(cost);
                g.textScaled(c, this.sx + this.sw - 9 - this.font().width(c) * 0.7F, y + 3, 0.7F, can ? 0xFF7DF9FF : 0xFF5E5E68);
                String o = String.valueOf(owned);
                g.textScaled(o, this.sx + this.sw - 9 - this.font().width(o) * 0.8F, y + 12, 0.8F, owned > 0 ? -1 : 0xFF5E5E68);
                int idx = i;
                this.hit(this.sx + 4, y, this.sx + this.sw - 4, y + 22, () -> {
                    if (Digger.buy(idx)) {
                        ThePhoneMod.playClick(1.4F);
                    } else {
                        this.toast("Not enough gems yet");
                    }
                });
                y += 25;
            }
        } else if (this.diggerTab == 2) {
            y = this.drawRelics(g, y);
        } else {
            for (int i = 1; i < Digger.PICKS.length; i++) {
                Digger.Pick p = Digger.PICKS[i];
                boolean have = Digger.pick >= i;
                boolean next = Digger.pick == i - 1;
                boolean can = next && Digger.gems >= p.cost();
                roundRect(g, this.sx + 4, y, this.sw - 8, 20, 5, !have && !can ? 0xFF16161B : 0xFF1C1C22);
                g.textScaled(p.name(), this.sx + 9, y + 3, 0.8F, have ? 0xFF34C759 : (can ? -1 : 0xFF9A9AA4));
                String what = "Taps x2" + (p.ofRate() > 0.0 ? " + " + Math.round(p.ofRate() * 100.0) + "% of gems/s" : "");
                g.textScaled(what, this.sx + 9, y + 12, 0.55F, 0xFF5E5E68);
                String c = have ? "Owned" : Digger.format(p.cost());
                g.textScaled(c, this.sx + this.sw - 9 - this.font().width(c) * 0.7F, y + 6, 0.7F, have ? 0xFF34C759 : (can ? 0xFF7DF9FF : 0xFF5E5E68));
                if (next) {
                    this.hit(this.sx + 4, y, this.sx + this.sw - 4, y + 20, () -> {
                        if (Digger.buyPick()) {
                            ThePhoneMod.playClick(1.6F);
                        } else {
                            this.toast("Not enough gems yet");
                        }
                    });
                }

                y += 23;
            }

            g.textScaled("Each tap: " + Digger.format(Digger.tapValue()) + " gems", this.sx + 9, y + 2, 0.65F, 0xFF9A9AA4);
            y += 10;
            g.textScaled("Dug this run: " + Digger.format(Digger.total), this.sx + 9, y + 2, 0.65F, 0xFF9A9AA4);
            y += 12;
        }

        g.endScissor();
        int content = y + this.scroll - listTop;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - listTop)));
        this.clipHits(firstHit, listTop, bottom);
    }

    private void fitText(Gfx g, String text, int x, int y, int maxW, float scale, int color) {
        float sc = Math.max(0.5F, Math.min(scale, (float)maxW / Math.max(1, this.font().width(text))));
        g.textScaled(this.ellipsize(text, (int)(maxW / sc)), x, y + Math.round((scale - sc) * 4.0F), sc, color);
    }

    public void debugDiggerTab(int tab) {
        this.diggerTab = tab;
        this.confirmDescend = false;
        this.scroll = 0;
    }

    private int drawRelics(Gfx g, int y) {
        long relics = Digger.relics;
        long gain = Digger.relicsToGain();
        int w = this.sw - 8;
        int x = this.sx + 4;
        roundRect(g, x, y, w, 24, 5, 0xFF231A33);
        this.fitText(g, String.format(Locale.ROOT, "%,d relics", relics), x + 5, y + 3, w - 10, 0.85F, 0xFFD9B8FF);
        this.fitText(g, "x" + Digger.format(Digger.relicBonus()) + " gems from miners and taps", x + 5, y + 14, w - 10, 0.55F, 0xFF9A9AA4);
        y += 27;
        boolean can = gain > 0L;
        String title = !can
            ? "Descend"
            : (
                this.confirmDescend
                    ? "Tap again to start over"
                    : "Descend: +" + (gain < 100000L ? String.format(Locale.ROOT, "%,d", gain) : Digger.format(gain)) + " relics"
            );
        String sub = can
            ? "Starts over; relics stay"
            : (
                Digger.total < 1.0E9
                    ? "Dig 1B this run (" + Digger.format(Digger.total) + " so far)"
                    : "Next relic at " + Digger.format(Digger.nextRelicAt()) + " dug in all"
            );
        roundRect(g, x, y, w, 24, 5, can ? (this.confirmDescend ? 0xFF8A3A1F : 0xFF5B3A8C) : 0xFF16161B);
        this.fitText(g, title, x + 5, y + 3, w - 10, 0.8F, can ? -1 : 0xFF9A9AA4);
        this.fitText(g, sub, x + 5, y + 14, w - 10, 0.55F, can ? 0xFFE6D6FF : 0xFF5E5E68);
        this.hit(x, y, x + w, y + 24, () -> {
            if (Digger.relicsToGain() <= 0L) {
                this.confirmDescend = false;
                this.toast(Digger.total < 1.0E9 ? "Dig deeper first" : "No new relics yet");
            } else if (!this.confirmDescend) {
                this.confirmDescend = true;
            } else {
                this.confirmDescend = false;
                long got = Digger.descend();
                if (got > 0L) {
                    this.toast("Descended! +" + String.format(Locale.ROOT, "%,d", got) + " relics");
                    ThePhoneMod.playClick(0.7F);
                    this.diggerTab = 0;
                    this.scroll = 0;
                }
            }
        });
        y += 27;
        g.textScaled("Perks", x + 2, y + 1, 0.65F, 0xFF9A9AA4);
        y += 9;

        for (Digger.Perk p : Digger.PERKS) {
            boolean on = relics >= p.relics();
            roundRect(g, x, y, w, 14, 4, on ? 0xFF1E2A1F : 0xFF16161B);
            String need = String.format(Locale.ROOT, "%,d", p.relics());
            g.textScaled(need, x + 4, y + 4, 0.55F, on ? 0xFF34C759 : 0xFFB4A9FF);
            this.fitText(g, p.text(), x + 24, y + 4, w - 28, 0.55F, on ? -1 : 0xFF5E5E68);
            y += 16;
        }

        y += 3;
        boolean have = Digger.heart;
        boolean afford = Digger.gems >= 1.0E23;
        roundRect(g, x, y, w, 30, 6, have ? 0xFF3A1420 : (afford ? 0xFF5A1E2E : 0xFF1C1418));
        roundRect(g, x, y, w, 2, 1, 0xFFFF3B6B);
        this.fitText(g, "Heart of the World", x + 5, y + 5, w - 10, 0.8F, have ? 0xFFFFB3C6 : (afford ? -1 : 0xFFCFA0AE));
        String hs = have ? "Reached! New charm in Style" : "The end: " + Digger.format(1.0E23) + " gems at once";
        this.fitText(g, hs, x + 5, y + 17, w - 10, 0.55F, have ? 0xFFFFD6E0 : 0xFF9A9AA4);
        if (!have) {
            this.hit(x, y, x + w, y + 30, () -> {
                if (Digger.buyHeart()) {
                    this.toast("You reached the Heart of the World!");
                    ThePhoneMod.playClick(2.0F);
                } else {
                    this.toast("You need " + Digger.format(1.0E23 - Digger.gems) + " more gems");
                }
            });
        }

        y += 33;
        this.fitText(g, "Dug in all: " + Digger.format(Digger.allTotal) + " · descents: " + Digger.descents, x + 2, y + 2, w - 4, 0.55F, 0xFF5E5E68);
        return y + 12;
    }

    private void diggerTap(float cx, float cy) {
        Digger.tap();
        this.diggerPressed = System.currentTimeMillis();
        if (this.floaters.size() < 20) {
            this.floaters
                .add(
                    new Floater(cx + (float)(Math.random() - 0.5) * 40.0F, cy - 10.0F, this.diggerPressed, "+" + Digger.format(Digger.tapValue()))
                );
        }

        ThePhoneMod.playClick(1.0F + (float)Math.random() * 0.3F);
    }

    boolean diggerKey(int key) {
        if (this.app == PhoneUiBase.App.DIGGER && this.focused == null && key == 44) {
            this.diggerTap(this.sx + this.sw / 2.0F, this.sy + 80);
            return true;
        } else {
            return false;
        }
    }

    @Override
    boolean arcadeActive() {
        return this.app == PhoneUiBase.App.HOP_PLAY && this.hop != null;
    }

    void drawHopMenu(Gfx g) {
        int top = this.header(g, "Beat Hop", true);
        int bottom = this.sy + this.sh - 26;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 4 - this.scroll;
        List<BeatHop.Level> levels = BeatHop.LEVELS;

        for (int i = 0; i < levels.size(); i++) {
            BeatHop.Level l = levels.get(i);
            int best = Config.hopBest[i];
            int h = 26;

            for (int k = 0; k < 6; k++) {
                g.fill(this.sx + 4, y + k * h / 6, this.sx + this.sw - 4, y + (k + 1) * h / 6, lerpColor(l.top(), l.bottom(), k / 5.0F));
            }

            g.fill(this.sx + 4, y, this.sx + this.sw - 4, y + h, 1426063360);
            g.textScaled("§l" + l.name(), this.sx + 9, y + 4, 0.8F, -1);
            g.textScaled(l.difficulty(), this.sx + 9, y + 15, 0.6F, difficultyColor(i));
            String b = best >= 100 ? "✔ Done" : best + "%";
            g.textScaled(b, this.sx + this.sw - 9 - this.font().width(b) * 0.7F, y + 5, 0.7F, best >= 100 ? 0xFF34C759 : -1);
            g.fill(this.sx + this.sw - 44, y + 17, this.sx + this.sw - 9, y + 19, 1442840575);
            g.fill(this.sx + this.sw - 44, y + 17, this.sx + this.sw - 44 + 35 * best / 100, y + 19, best >= 100 ? 0xFF34C759 : -1);
            int idx = i;
            this.hit(this.sx + 4, y, this.sx + this.sw - 4, y + h, () -> this.startHop(idx));
            y += h + 4;
        }

        g.endScissor();
        int content = y + this.scroll - top;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
        this.button(
            g,
            this.sx + 5,
            this.sy + this.sh - 22,
            this.sw - 10,
            13,
            this.hopPractice ? "Practice mode: ON (checkpoints)" : "Practice mode: off",
            this.hopPractice ? 0xFF1E5A2E : 0xFF2C2C33,
            this.hopPractice ? -1 : 0xFF9A9AA4,
            () -> this.hopPractice = !this.hopPractice
        );
    }

    private static int difficultyColor(int i) {
        return new int[]{0xFF7EE0FF, 0xFF7CFC9A, -8090, 0xFFFFA94D, 0xFFFF6B6B, 0xFFE05BFF, 0xFFB388FF, 0xFFFF3B6B}[i];
    }

    private void startHop(int level) {
        this.hopLevel = level;
        this.hop = new BeatHop(BeatHop.LEVELS.get(level), this.hopPractice);
        this.hopAttempt = 1;
        this.hopLast = System.nanoTime();
        this.hopAcc = 0.0F;
        this.hopRot = 0.0F;
        this.hopDiedAt = 0L;
        this.hopTime = 0.0F;
        this.hopBeat = -1;
        if (this.app != PhoneUiBase.App.HOP_PLAY) {
            this.go(PhoneUiBase.App.HOP_PLAY);
        }
    }

    private boolean hopHeld() {
        return Compat.keyDown(44) || Compat.keyDown(82) || Compat.keyDown(26) || Minecraft.getInstance().mouseHandler.isLeftPressed();
    }

    void drawHopPlay(Gfx g) {
        if (this.hop == null) {
            this.goBack();
        } else {
            BeatHop.Level l = this.hop.level;
            long now = System.nanoTime();
            float dt = Math.min(0.1F, (float)(now - this.hopLast) / 1.0E9F);
            this.hopLast = now;
            if (this.hopDiedAt == 0L && !this.hop.won) {
                this.hopAcc += dt;
                boolean held = this.hopHeld();

                while (this.hopAcc >= 0.004166667F && !this.hop.dead && !this.hop.won) {
                    this.hop.step(held);
                    this.hopAcc -= 0.004166667F;
                }

                this.hopTime += dt;
                this.hopMusic(l);
                if (this.hop.dead) {
                    this.hopDiedAt = System.currentTimeMillis();
                    this.hopDiedX = this.hop.x;
                    this.hopDiedY = this.hop.y;
                    int pct = Math.round(this.hop.progress() * 100.0F);
                    if (!this.hop.practice && pct > Config.hopBest[this.hopLevel]) {
                        Config.hopBest[this.hopLevel] = Math.min(99, pct);
                        Config.save();
                    }

                    ThePhoneMod.playClick(0.5F);
                }

                if (this.hop.won && !this.hop.practice && Config.hopBest[this.hopLevel] < 100) {
                    Config.hopBest[this.hopLevel] = 100;
                    int coins = BeatHop.reward(this.hopLevel);
                    Config.coins += coins;
                    Config.coinsEarned += coins;
                    Config.save();
                    this.toast("Level complete! +" + coins + " coins");
                }
            } else if (this.hopDiedAt != 0L && System.currentTimeMillis() - this.hopDiedAt > 650L) {
                this.hopDiedAt = 0L;
                this.hopAttempt++;
                if (this.hop.practice && this.hop.hasCheckpoint()) {
                    this.hop.respawn();
                } else {
                    this.hop = new BeatHop(l, this.hopPractice);
                    this.hopTime = 0.0F;
                    this.hopBeat = -1;
                }

                this.hopAcc = 0.0F;
            }

            float beatPhase = this.hopTime * l.bpm() / 60.0F % 1.0F;
            float pulse = Math.max(0.0F, 1.0F - beatPhase * 4.0F) * 0.12F;

            for (int i = 0; i < 16; i++) {
                int y1 = this.sy + this.sh * i / 16;
                int y2 = this.sy + this.sh * (i + 1) / 16;
                int c = lerpColor(l.top(), l.bottom(), i / 15.0F);
                g.fill(this.sx + (i != 0 && i != 15 ? 0 : 3), y1, this.sx + this.sw - (i != 0 && i != 15 ? 0 : 3), y2, lerpColor(c, -1, pulse));
            }

            int cell = Math.max(8, this.sw / 11);
            int ground = this.sy + this.sh / 2 + cell * 4;
            float camX = this.hop.x - 3.2F;

            for (int i = 0; i < 6; i++) {
                float px = ((i * 37 - camX * cell * 0.3F) % (this.sw + 40) + this.sw + 40.0F) % (this.sw + 40) - 20.0F;
                int size = 10 + i * 3;
                g.fill(this.sx + Math.round(px), ground - 60 - i * 9, this.sx + Math.round(px) + size, ground - 60 - i * 9 + size, 419430399);
            }

            g.scissor(this.sx, this.sy + 12, this.sx + this.sw, this.sy + this.sh);
            g.fill(this.sx, ground, this.sx + this.sw, this.sy + this.sh, lerpColor(l.bottom(), 0xFF000000, 0.55F));
            g.fill(this.sx, ground, this.sx + this.sw, ground + 1, -855638017);
            int c0 = (int)Math.floor(camX) - 1;
            int c1 = c0 + this.sw / cell + 3;

            for (int cx = Math.max(0, c0); cx <= Math.min(this.hop.length - 1, c1); cx++) {
                int x = this.sx + Math.round((cx - camX) * cell);

                for (int cy = 0; cy < 10; cy++) {
                    char ch = this.hop.cells[cx][cy];
                    int y = ground - (cy + 1) * cell;
                    switch (ch) {
                        case '#':
                            g.fill(x, y, x + cell, y + cell, 0xFF15151C);
                            g.fill(x, y, x + cell, y + 1, -855638017);
                            g.fill(x, y + cell - 1, x + cell, y + cell, 1728053247);
                            g.fill(x, y, x + 1, y + cell, -1711276033);
                            g.fill(x + cell - 1, y, x + cell, y + cell, -1711276033);
                            break;
                        case 'F':
                        case 'G':
                        case 'N':
                        case 'S':
                            int col = ch == 'G' ? 0xFF4FC3F7 : (ch == 'N' ? 0xFFFFD43B : (ch == 'F' ? 0xFFFF7A1A : 0xFF7CFC9A));
                            int ph = cell * 3;
                            int py = ground - cell * 5 - ph / 2 + cell * 2;
                            roundRect(g, x + cell / 4, py, cell / 2, ph, cell / 4, col);
                            roundRect(g, x + cell / 4 + 2, py + 2, cell / 2 - 4, ph - 4, cell / 4 - 1, -1442840576);
                            String sym = ch == 'G' ? "↑" : (ch == 'N' ? "↓" : (ch == 'F' ? ">>" : ">"));
                            this.centeredScaled(g, sym, x + cell / 2, py - 7, 0.6F, col);
                            break;
                        case '^':
                            this.triangle(g, x, y, cell, true, 0xFF15151C, -570425345);
                            break;
                        case 'o':
                            int r = cell / 2 - 1;
                            float spinOrb = (float)Math.sin(this.hopTime * 6.0F) * 0.15F + 1.0F;
                            circle(g, x + cell / 2, y + cell / 2, Math.round(r * spinOrb), this.hop.fresh(cx, cy) ? 0xFFFFD43B : 1442829371);
                            circle(g, x + cell / 2, y + cell / 2, Math.max(1, Math.round(r * spinOrb) - 2), 0xFF15151C);
                            break;
                        case 'p':
                            if (this.hop.fresh(cx, cy)) {
                                g.fill(x + 1, y + cell - 3, x + cell - 1, y + cell, 0xFFFFD43B);
                            } else {
                                g.fill(x + 1, y + cell - 2, x + cell - 1, y + cell, -1996499909);
                            }
                            break;
                        case 'v':
                            this.triangle(g, x, y, cell, false, 0xFF15151C, -570425345);
                    }
                }
            }

            float target = this.hop.spin * 90.0F * this.hop.gravity;
            this.hopRot = this.hopRot + (target - this.hopRot) * Math.min(1.0F, dt * 14.0F);
            int pxl = this.sx + Math.round((this.hop.x - camX) * cell);
            int pyl = ground - Math.round((this.hop.y + 1.0F) * cell);
            if (this.hopDiedAt == 0L) {
                this.cube(g, pxl + cell / 2.0F, pyl + cell / 2.0F, cell, this.hopRot, 0xFFFFD43B, 0xFF15151C);
            } else {
                float t = (float)(System.currentTimeMillis() - this.hopDiedAt) / 650.0F;
                int bx = this.sx + Math.round((this.hopDiedX - camX) * cell) + cell / 2;
                int by = ground - Math.round((this.hopDiedY + 0.5F) * cell);

                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6.0;
                    int d = Math.round(t * cell * 2.5F);
                    int s = Math.max(1, Math.round((1.0F - t) * cell / 3.0F));
                    int qx = bx + (int)(Math.cos(a) * d);
                    int qy = by + (int)(Math.sin(a) * d);
                    g.fill(qx, qy, qx + s, qy + s, 0xFFFFD43B);
                }
            }

            g.endScissor();
            int barY = this.sy + 16;
            g.fill(this.sx + 20, barY, this.sx + this.sw - 20, barY + 4, 1426063360);
            g.fill(this.sx + 20, barY, this.sx + 20 + Math.round((this.sw - 40) * this.hop.progress()), barY + 4, 0xFF7CFC9A);
            this.centeredScaled(g, Math.round(this.hop.progress() * 100.0F) + "%", this.sx + this.sw / 2, barY + 6, 0.7F, -1);
            g.textScaled("Attempt " + this.hopAttempt + (this.hop.practice ? " · practice" : ""), this.sx + 6, barY + 14, 0.6F, -855638017);
            Icons.centered(g, Icons.BACK, this.sx + 9, barY + 2, 8.0F, -1);
            this.hit(this.sx, this.sy + 10, this.sx + 18, this.sy + 26, this::goBack);
            this.hit(this.sx, this.sy + 28, this.sx + this.sw, this.sy + this.sh - 10, () -> {});
            if (this.hop.won) {
                int cw = this.sw - 20;
                int ch = 64;
                int cx0 = this.sx + 10;
                int cy0 = this.sy + this.sh / 2 - 50;
                roundRect(g, cx0, cy0, cw, ch, 8, -267053538);
                this.centeredScaled(g, "§lLevel complete!", this.sx + this.sw / 2, cy0 + 6, 0.9F, 0xFF7CFC9A);
                this.centeredScaled(
                    g, l.name() + " · " + this.hopAttempt + " attempt" + (this.hopAttempt == 1 ? "" : "s"), this.sx + this.sw / 2, cy0 + 20, 0.65F, 0xFF9A9AA4
                );
                int bw = (cw - 12) / 2;
                this.button(g, cx0 + 4, cy0 + ch - 20, bw, 14, "Again", 0xFF2C2C33, -1, () -> this.startHop(this.hopLevel));
                boolean more = this.hopLevel + 1 < BeatHop.LEVELS.size();
                this.button(g, cx0 + 8 + bw, cy0 + ch - 20, bw, 14, more ? "Next level" : "Levels", 0xFF2F7CF6, -1, () -> {
                    if (more) {
                        this.startHop(this.hopLevel + 1);
                    } else {
                        this.goBack();
                    }
                });
            } else if (this.hop.ticks == 0 && this.hopAttempt == 1) {
                this.centeredScaled(g, "Space, ↑ or click to hop", this.sx + this.sw / 2, this.sy + this.sh - 40, 0.7F, -1);
                this.centeredScaled(g, "Hold to keep hopping · tap in the air on orbs", this.sx + this.sw / 2, this.sy + this.sh - 31, 0.55F, -855638017);
            }
        }
    }

    private void hopMusic(BeatHop.Level l) {
        int eighth = (int)Math.floor(this.hopTime * l.bpm() / 30.0F);
        if (eighth != this.hopBeat) {
            this.hopBeat = eighth;
            SoundManager sm = Minecraft.getInstance().getSoundManager();
            int step = eighth % 16;
            if (step % 2 == 0) {
                sm.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1.0F, 0.6F));
            } else {
                sm.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), 1.4F, 0.25F));
            }

            int seed = l.name().hashCode() ^ eighth / 16 % 4 * 7919;
            int[] scale = new int[]{0, 2, 4, 7, 9, 12, 14};
            if ((seed >> step & 1) == 1 || step % 4 == 0) {
                int note = scale[Math.floorMod(seed * 31 + step * 17, scale.length)];
                sm.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), (float)Math.pow(2.0, (note - 6) / 12.0), 0.35F));
            }
        }
    }

    private void triangle(Gfx g, int x, int y, int size, boolean up, int fill, int edge) {
        for (int r = 0; r < size; r++) {
            float t = up ? (float)(r + 1) / size : (float)(size - r) / size;
            int half = Math.max(0, Math.round(t * size / 2.0F));
            int cx = x + size / 2;
            g.fill(cx - half, y + r, cx + half, y + r + 1, edge);
            if (half > 1) {
                g.fill(cx - half + 1, y + r, cx + half - 1, y + r + 1, fill);
            }
        }
    }

    private void cube(Gfx g, float cx, float cy, int size, float deg, int fill, int inner) {
        double a = Math.toRadians(deg);
        float h = size / 2.0F;
        float[][] pts = new float[4][2];

        for (int i = 0; i < 4; i++) {
            double px = i != 0 && i != 3 ? h : -h;
            double py = i < 2 ? -h : h;
            pts[i][0] = (float)(cx + px * Math.cos(a) - py * Math.sin(a));
            pts[i][1] = (float)(cy + px * Math.sin(a) + py * Math.cos(a));
        }

        fillPoly(g, pts, fill);
        float s = 0.55F;
        float[][] in = new float[4][2];

        for (int i = 0; i < 4; i++) {
            in[i][0] = cx + (pts[i][0] - cx) * s;
            in[i][1] = cy + (pts[i][1] - cy) * s;
        }

        fillPoly(g, in, inner);
    }

    private static void fillPoly(Gfx g, float[][] p, int color) {
        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;

        for (float[] q : p) {
            minY = Math.min(minY, q[1]);
            maxY = Math.max(maxY, q[1]);
        }

        for (int y = (int)Math.floor(minY); y <= (int)Math.ceil(maxY); y++) {
            float yc = y + 0.5F;
            float lo = Float.MAX_VALUE;
            float hi = -Float.MAX_VALUE;

            for (int i = 0; i < p.length; i++) {
                float[] a = p[i];
                float[] b = p[(i + 1) % p.length];
                if (a[1] <= yc && b[1] > yc || b[1] <= yc && a[1] > yc) {
                    float x = a[0] + (yc - a[1]) / (b[1] - a[1]) * (b[0] - a[0]);
                    lo = Math.min(lo, x);
                    hi = Math.max(hi, x);
                }
            }

            if (hi > lo) {
                g.fill(Math.round(lo), y, Math.round(hi), y + 1, color);
            }
        }
    }

    public void debugHop(int level, boolean practice) {
        this.hopPractice = practice;
        this.startHop(level);
    }

    public BeatHop debugHopGame() {
        return this.hop;
    }

    @Override
    void onLeave(PhoneUiBase.App from) {
        super.onLeave(from);
        if (from == PhoneUiBase.App.CHESS_PLAY) {
            this.chessPick = this.promoFrom = -1;
        }

        if (from == PhoneUiBase.App.DIGGER) {
            Digger.save();
        }
    }

    public Chess debugChess() {
        return this.board();
    }

    public void debugChessBot(String level, boolean white) {
        this.chessLevel = Chess.Level.valueOf(level);
        this.menuColour = white ? 0 : 1;
        this.newBotGame();
    }

    public void debugChessTap(int sq) {
        this.chessTap(sq);
    }

    public void debugChessResign() {
        this.chessEnded = "You resigned";
    }

    public String debugChessStatus() {
        Chess c = this.board();
        return c == null ? null : this.chessStatus(c);
    }

    public boolean debugChessOver() {
        Chess c = this.board();
        return c != null
            && (
                c.result() != Chess.Result.PLAYING
                    || this.localEnded() != null
                    || this.chessMode == ChessMode.ONLINE && ChessOnline.endedBy != null
            );
    }

    public boolean debugBotThinking() {
        return this.botThinking != null;
    }

    enum ChessMode {
        BOT,
        LOCAL,
        ONLINE;
    }

    private record Floater(float x, float y, long at, String text) {
    }
}
