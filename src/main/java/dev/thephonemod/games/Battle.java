package dev.thephonemod.games;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.ui.Notifications;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class Battle {
    public static final String GAME = "stacker";
    private static final byte D_BOARD = 1;
    private static final byte D_ATTACK = 2;
    private static final byte D_OUT = 3;
    public static long room;
    public static UUID host;
    public static boolean started;
    public static final Map<UUID, String> members = new LinkedHashMap<>();
    public static final Map<UUID, Opponent> opponents = new LinkedHashMap<>();
    public static final List<Invite> invites = new ArrayList<>();
    public static StackerGame game;
    public static int myPlace;
    public static int playersAtStart;
    private static boolean dirtyBoard;
    private static long lastBoardSent;

    private Battle() {
    }

    public static boolean inRoom() {
        return room != 0L;
    }

    public static boolean isHost() {
        return host != null && host.equals(Compat.myId());
    }

    public static void create(List<UUID> invitees) {
        if (!ThePhoneMod.relay.online()) {
            ThePhoneMod.ui().toast(ThePhoneMod.noService());
        } else {
            if (inRoom()) {
                leave();
            }

            long id = ThreadLocalRandom.current().nextLong();
            if (id == 0L) {
                id = 1L;
            }

            room = id;
            host = Compat.myId();
            started = false;
            members.clear();
            members.put(host, ThePhoneMod.relay.myName);
            invite(invitees);
        }
    }

    public static void invite(List<UUID> invitees) {
        if (inRoom() && !started) {
            Proto.Writer w = Proto.w().l(room).s("stacker").i(invitees.size());

            for (UUID u : invitees) {
                w.u(u);
            }

            ThePhoneMod.relay.send((byte)31, w.done());
        }
    }

    public static void join(Invite inv) {
        if (!ThePhoneMod.relay.online()) {
            ThePhoneMod.ui().toast(ThePhoneMod.noService());
        } else {
            if (inRoom()) {
                leave();
            }

            invites.remove(inv);
            room = inv.room();
            started = false;
            members.clear();
            ThePhoneMod.relay.send((byte)32, Proto.w().l(inv.room()).done());
        }
    }

    public static void decline(Invite inv) {
        invites.remove(inv);
    }

    public static void leave() {
        if (inRoom()) {
            if (started && game != null && !game.over()) {
                game.finish("Left the battle", false);
                sendOut();
            }

            ThePhoneMod.relay.send((byte)33, Proto.w().l(room).done());
            reset();
        }
    }

    private static void reset() {
        room = 0L;
        host = null;
        started = false;
        members.clear();
        opponents.clear();
        game = null;
        myPlace = 0;
    }

    public static void start() {
        if (isHost() && !started) {
            if (members.size() < 2) {
                ThePhoneMod.ui().toast("Wait for someone to join");
            } else {
                ThePhoneMod.relay.send((byte)34, Proto.w().l(room).l(ThreadLocalRandom.current().nextLong()).done());
            }
        }
    }

    public static void tick() {
        if (started && game != null) {
            int out = game.takeOutgoing();
            if (out > 0) {
                List<Opponent> alive = new ArrayList<>();

                for (Opponent o : opponents.values()) {
                    if (!o.out) {
                        alive.add(o);
                    }
                }

                if (!alive.isEmpty()) {
                    Opponent target = alive.get(ThreadLocalRandom.current().nextInt(alive.size()));
                    send(Proto.w().i(2).u(target.id).i(out).done());
                }
            }

            if (game.over() && myPlace == 0) {
                myPlace = 1 + aliveOpponents();
                sendOut();
                ThePhoneMod.ui().toast(myPlace == 1 ? "You win!" : "You're out - #" + myPlace);
                Rewards.battleOver(myPlace, playersAtStart);
            }

            long now = System.currentTimeMillis();
            if ((dirtyBoard || now - lastBoardSent > 2000L) && now - lastBoardSent > 150L) {
                sendBoard();
            }
        }
    }

    public static void boardChanged() {
        dirtyBoard = true;
    }

    private static void sendBoard() {
        dirtyBoard = false;
        lastBoardSent = System.currentTimeMillis();
        Proto.Writer w = Proto.w().i(1);

        for (short r : game.snapshot()) {
            w.i(r);
        }

        w.i(game.incomingLines());
        send(w.done());
    }

    private static void sendOut() {
        send(Proto.w().i(3).done());
    }

    private static void send(byte[] data) {
        if (inRoom() && ThePhoneMod.relay.online()) {
            ThePhoneMod.relay.send((byte)35, Proto.w().l(room).b(data).done());
        }
    }

    private static int aliveOpponents() {
        int n = 0;

        for (Opponent o : opponents.values()) {
            if (!o.out) {
                n++;
            }
        }

        return n;
    }

    private static void opponentOut(Opponent o) {
        if (!o.out) {
            o.out = true;
            o.place = 1 + aliveOpponents() + (game != null && !game.over() ? 1 : 0);
            if (game != null && !game.over() && aliveOpponents() == 0) {
                game.finish("Everyone else is out", true);
            }
        }
    }

    public static void onFrame(Proto.Frame f) throws IOException {
        Proto.Reader r = f.reader();
        switch (f.type()) {
            case 94: {
                long id = r.l();
                String gameName = r.s();
                UUID from = r.u();
                String name = r.s();
                if (!"stacker".equals(gameName) || ThePhoneMod.data.blocked.containsKey(from)) {
                    return;
                }

                invites.removeIf(i -> i.room() == id || System.currentTimeMillis() - i.at() > 600000L);
                invites.add(new Invite(id, from, name, System.currentTimeMillis()));
                ThePhoneMod.ui().notifications.post(Notifications.Kind.GAME, name + " wants to battle", "Open Stacker to join", "battle:" + id);
                ThePhoneMod.playMessage();
                break;
            }
            case 95: {
                long id = r.l();
                r.s();
                UUID h = r.u();
                boolean st = r.z();
                if (id != room) {
                    return;
                }

                host = h;
                Map<UUID, String> now = new LinkedHashMap<>();

                for (int n = r.i(); n > 0; n--) {
                    now.put(r.u(), r.s());
                }

                for (Opponent o : opponents.values()) {
                    if (!now.containsKey(o.id)) {
                        opponentOut(o);
                    }
                }

                members.clear();
                members.putAll(now);
                if (!st) {
                    started = false;
                }
                break;
            }
            case 96: {
                long id = r.l();
                long seed = r.l();
                if (id != room) {
                    return;
                }

                opponents.clear();
                members.clear();
                UUID me = Compat.myId();

                for (int n = r.i(); n > 0; n--) {
                    UUID u = r.u();
                    String name = r.s();
                    members.put(u, name);
                    if (!u.equals(me)) {
                        opponents.put(u, new Opponent(u, name));
                    }
                }

                playersAtStart = members.size();
                game = new StackerGame(StackerGame.Mode.BATTLE, seed);
                started = true;
                myPlace = 0;
                dirtyBoard = true;
                ThePhoneMod.ui().onBattleStarted();
                break;
            }
            case 97: {
                long id = r.l();
                UUID from = r.u();
                byte[] data = r.b();
                if (id != room || game == null) {
                    return;
                }

                Opponent o = opponents.get(from);
                if (o == null) {
                    return;
                }

                Proto.Reader d = new Proto.Frame((byte)0, data).reader();
                switch (d.i()) {
                    case 1:
                        for (int y = 0; y < 20; y++) {
                            o.rows[y] = (short)d.i();
                        }

                        o.incoming = d.i();
                        return;
                    case 2:
                        UUID target = d.u();
                        int lines = Math.max(0, Math.min(30, d.i()));
                        if (target.equals(Compat.myId())) {
                            game.receiveGarbage(lines);
                        }

                        return;
                    case 3:
                        opponentOut(o);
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

                if (!reason.isEmpty()) {
                    ThePhoneMod.ui().toast(reason);
                }

                reset();
        }
        }
    }

    public static void onRelayLost() {
        if (inRoom() && started && game != null && !game.over()) {
            game.finish("Lost connection", false);
        }

        reset();
        invites.clear();
    }

    public record Invite(long room, UUID from, String name, long at) {
    }

    public static final class Opponent {
        public final UUID id;
        public String name;
        public short[] rows = new short[20];
        public int incoming;
        public boolean out;
        public int place;

        Opponent(UUID id, String name) {
            this.id = id;
            this.name = name;
        }
    }
}
