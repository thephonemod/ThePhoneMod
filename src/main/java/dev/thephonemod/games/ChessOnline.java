package dev.thephonemod.games;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.ui.Notifications;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class ChessOnline {
    public static final String GAME = "chess";
    private static final int D_MOVE = 1;
    private static final int D_RESIGN = 2;
    private static final int D_DRAW_OFFER = 3;
    private static final int D_DRAW_ACCEPT = 4;
    public static final List<Invite> invites = new ArrayList<>();
    public static long room;
    public static UUID host;
    public static UUID opponent;
    public static String opponentName = "";
    public static boolean started;
    public static boolean meWhite;
    public static Chess game;
    public static String endedBy;
    public static boolean drawOffered;
    public static boolean drawOfferedToMe;

    private ChessOnline() {
    }

    public static boolean inRoom() {
        return room != 0L;
    }

    public static void invite(UUID friend, String name) {
        if (!ThePhoneMod.relay.online()) {
            ThePhoneMod.ui().toast(ThePhoneMod.noService());
        } else {
            leave();
            long id = ThreadLocalRandom.current().nextLong();
            room = id == 0L ? 1L : id;
            host = Compat.myId();
            opponent = friend;
            opponentName = name;
            ThePhoneMod.relay.send((byte)31, Proto.w().l(room).s("chess").i(1).u(friend).done());
        }
    }

    public static void join(Invite inv) {
        if (!ThePhoneMod.relay.online()) {
            ThePhoneMod.ui().toast(ThePhoneMod.noService());
        } else {
            leave();
            invites.remove(inv);
            room = inv.room();
            host = inv.from();
            opponent = inv.from();
            opponentName = inv.name();
            ThePhoneMod.relay.send((byte)32, Proto.w().l(room).done());
        }
    }

    public static void leave() {
        if (inRoom()) {
            if (started && game != null && game.result() == Chess.Result.PLAYING && endedBy == null) {
                send(Proto.w().i(2));
            }

            ThePhoneMod.relay.send((byte)33, Proto.w().l(room).done());
            reset();
        }
    }

    private static void reset() {
        room = 0L;
        opponent = null;
        host = null;
        started = false;
        game = null;
        endedBy = null;
        drawOfferedToMe = false;
        drawOffered = false;
    }

    public static boolean myTurn() {
        return started && game != null && endedBy == null && game.result() == Chess.Result.PLAYING && game.white == meWhite;
    }

    public static void move(Chess.Move m) {
        if (myTurn() && game.play(m)) {
            drawOfferedToMe = false;
            Chess.Move played = game.last;
            send(Proto.w().i(1).i(played.from()).i(played.to()).i(played.promo()));
        }
    }

    public static void resign() {
        if (started && endedBy == null) {
            send(Proto.w().i(2));
            endedBy = "You resigned";
        }
    }

    public static void offerDraw() {
        if (started && endedBy == null) {
            if (drawOfferedToMe) {
                send(Proto.w().i(4));
                endedBy = "Draw agreed";
            } else {
                drawOffered = true;
                send(Proto.w().i(3));
                ThePhoneMod.ui().toast("Draw offered");
            }
        }
    }

    private static void send(Proto.Writer data) {
        ThePhoneMod.relay.send((byte)35, Proto.w().l(room).b(data.done()).done());
    }

    public static void onFrame(Proto.Frame f) throws IOException {
        Proto.Reader r = f.reader();
        switch (f.type()) {
            case 94: {
                long id = r.l();
                String gameName = r.s();
                UUID from = r.u();
                String name = r.s();
                if (!"chess".equals(gameName) || ThePhoneMod.data.blocked.containsKey(from)) {
                    return;
                }

                invites.removeIf(i -> i.room() == id || System.currentTimeMillis() - i.at() > 600000L);
                invites.add(new Invite(id, from, name, System.currentTimeMillis()));
                ThePhoneMod.ui().notifications.post(Notifications.Kind.GAME, name + " wants to play chess", "Open Chess in Games to play", "chess:" + id);
                ThePhoneMod.playMessage();
                break;
            }
            case 95: {
                long id = r.l();
                r.s();
                UUID h = r.u();
                r.z();
                if (id != room) {
                    return;
                }

                host = h;
                boolean them = false;

                for (int n = r.i(); n > 0; n--) {
                    UUID u = r.u();
                    String name = r.s();
                    if (!u.equals(Compat.myId())) {
                        them = true;
                        opponent = u;
                        opponentName = name;
                    }
                }

                if (them && !started && host.equals(Compat.myId())) {
                    ThePhoneMod.relay.send((byte)34, Proto.w().l(room).l(ThreadLocalRandom.current().nextLong()).done());
                }

                if (!them && started && endedBy == null && game != null && game.result() == Chess.Result.PLAYING) {
                    endedBy = opponentName + " left, you win";
                }
                break;
            }
            case 96: {
                long id = r.l();
                long seed = r.l();
                if (id != room) {
                    return;
                }

                boolean hostWhite = (seed & 1L) == 0L;
                meWhite = hostWhite == host.equals(Compat.myId());
                game = new Chess();
                started = true;
                endedBy = null;
                ThePhoneMod.ui().onChessStarted();
                break;
            }
            case 97: {
                long id = r.l();
                UUID from = r.u();
                byte[] data = r.b();
                if (id != room || game == null || !from.equals(opponent)) {
                    return;
                }

                Proto.Reader d = new Proto.Frame((byte)0, data).reader();
                switch (d.i()) {
                    case 1:
                        Chess.Move m = new Chess.Move(d.i(), d.i(), d.i());
                        if (game.white != meWhite) {
                            game.play(m);
                            drawOffered = false;
                            ThePhoneMod.playClick(1.2F);
                        }

                        return;
                    case 2:
                        endedBy = opponentName + " resigned, you win";
                        return;
                    case 3:
                        drawOfferedToMe = true;
                        ThePhoneMod.ui().toast(opponentName + " offers a draw");
                        return;
                    case 4:
                        if (drawOffered) {
                            endedBy = "Draw agreed";
                        }

                        return;
                    default:
                        return;
                }
            }
            case 98: {
                long id = r.l();
                String reason = r.s();
                invites.removeIf(i -> i.room() == id);
                if (id != room) {
                    return;
                }

                if (started && endedBy == null && game != null && game.result() == Chess.Result.PLAYING) {
                    endedBy = "The game was closed";
                } else if (!started) {
                    if (!reason.isEmpty()) {
                        ThePhoneMod.ui().toast(reason);
                    }

                    reset();
                }
        }
        }
    }

    public static void onRelayLost() {
        if (started && endedBy == null) {
            endedBy = "Lost connection";
        }

        invites.clear();
    }

    public record Invite(long room, UUID from, String name, long at) {
    }
}
