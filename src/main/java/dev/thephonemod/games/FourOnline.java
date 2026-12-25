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

public final class FourOnline {
    public static final String GAME = "connect4";
    private static final int D_MOVE = 1;
    private static final int D_RESIGN = 2;
    private static final int D_REMATCH = 3;
    public static final List<Invite> invites = new ArrayList<>();
    public static long room;
    public static UUID host;
    public static UUID opponent;
    public static String opponentName = "";
    public static boolean started;
    public static int me;
    public static ConnectFour game;
    public static String endedBy;
    public static boolean rematchAsked;
    public static boolean rematchOffered;
    private static int firstOfLast = 1;

    private FourOnline() {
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
            ThePhoneMod.relay.send((byte)31, Proto.w().l(room).s("connect4").i(1).u(friend).done());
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
            if (playing()) {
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
        rematchOffered = false;
        rematchAsked = false;
    }

    public static boolean playing() {
        return started && game != null && game.winner == 0 && endedBy == null;
    }

    public static boolean myTurn() {
        return playing() && game.turn == me;
    }

    public static void drop(int col) {
        if (myTurn() && game.drop(col)) {
            send(Proto.w().i(1).i(col));
        }
    }

    public static void resign() {
        if (playing()) {
            send(Proto.w().i(2));
            endedBy = "You resigned";
        }
    }

    public static void rematch() {
        if (started && !playing()) {
            if (rematchOffered) {
                send(Proto.w().i(3));
                newGame(3 - firstOfLast());
            } else {
                rematchAsked = true;
                send(Proto.w().i(3));
            }
        }
    }

    private static int firstOfLast() {
        return firstOfLast;
    }

    private static void newGame(int whoFirstIsMe) {
        firstOfLast = whoFirstIsMe;
        me = whoFirstIsMe == 1 ? 1 : 2;
        game = new ConnectFour();
        endedBy = null;
        rematchOffered = false;
        rematchAsked = false;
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
                if (!"connect4".equals(gameName) || ThePhoneMod.data.blocked.containsKey(from)) {
                    return;
                }

                invites.removeIf(i -> i.room() == id || System.currentTimeMillis() - i.at() > 600000L);
                invites.add(new Invite(id, from, name, System.currentTimeMillis()));
                ThePhoneMod.ui()
                    .notifications
                    .post(Notifications.Kind.GAME, name + " wants to play Connect Four", "Open Connect Four in Games to play", "c4:" + id);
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

                if (!them && playing()) {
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

                boolean hostFirst = (seed & 1L) == 0L;
                started = true;
                newGame(hostFirst == host.equals(Compat.myId()) ? 1 : 2);
                ThePhoneMod.ui().onFourStarted();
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
                        int col = d.i();
                        if (playing() && game.turn != me && game.drop(col)) {
                            ThePhoneMod.playClick(0.9F);
                        }

                        return;
                    case 2:
                        if (playing()) {
                            endedBy = opponentName + " resigned, you win";
                        }

                        return;
                    case 3:
                        if (playing()) {
                            return;
                        }

                        if (rematchAsked) {
                            newGame(3 - firstOfLast());
                        } else {
                            rematchOffered = true;
                            ThePhoneMod.ui().toast(opponentName + " wants a rematch");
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

                if (playing()) {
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
        if (playing()) {
            endedBy = "Lost connection";
        }

        invites.clear();
    }

    public record Invite(long room, UUID from, String name, long at) {
    }
}
