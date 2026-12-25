package dev.thephonemod.games;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.ui.Notifications;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;

public final class CardsOnline {
    public static final String GAME = "cards";
    private static final int D_DECK = 1;
    private static final int D_GO = 2;
    private static final int D_TICK = 3;
    private static final int D_PLAY = 4;
    private static final int D_RESIGN = 5;
    private static final int D_REMATCH = 6;
    static final int RULES = 2;
    private static final int TICK_EVERY = 2;
    private static final int SUM_EVERY = 20;
    private static final long COUNTDOWN_MS = 2500L;
    public static final List<Invite> invites = new ArrayList<>();
    public static long room;
    public static UUID host;
    public static UUID opponent;
    public static String opponentName = "";
    public static boolean started;
    public static int me;
    public static CardBattle sim;
    public static int matchNo;
    public static String endedBy;
    public static int endedWinner = -1;
    public static boolean rematchAsked;
    public static boolean rematchOffered;
    public static long startsAt;
    private static int tick;
    private static int horizon;
    private static float acc;
    private static long lastNanos;
    private static long lastHeard;
    private static final List<Play> scheduled = new ArrayList<>();
    private static final List<Play> unsent = new ArrayList<>();
    private static final Map<Integer, Long> sums = new HashMap<>();
    public static String pendingCard;
    public static float pendingX;
    public static float pendingY;
    private static long pendingAt;
    private static List<String> guestDeck;
    private static Map<String, Integer> guestLevels;

    private CardsOnline() {
    }

    public static boolean inRoom() {
        return room != 0L;
    }

    public static boolean isHost() {
        return me == 0;
    }

    public static boolean playing() {
        return started && sim != null && sim.winner < 0 && endedBy == null;
    }

    public static int winner() {
        if (endedBy != null) {
            return endedWinner;
        } else {
            return sim == null ? -1 : sim.winner;
        }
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
            me = 0;
            ThePhoneMod.relay.send((byte)31, Proto.w().l(room).s("cards").i(1).u(friend).done());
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
            me = 1;
            ThePhoneMod.relay.send((byte)32, Proto.w().l(room).done());
        }
    }

    public static void leave() {
        if (inRoom()) {
            if (playing()) {
                send(Proto.w().i(5));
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
        sim = null;
        endedBy = null;
        endedWinner = -1;
        rematchOffered = false;
        rematchAsked = false;
        guestDeck = null;
        guestLevels = null;
        pendingCard = null;
        scheduled.clear();
        unsent.clear();
        sums.clear();
    }

    public static boolean play(String card, float x, float y) {
        if (playing() && System.currentTimeMillis() >= startsAt) {
            Cards.Card c = Cards.card(card);
            if (c != null && sim.hands.get(me).contains(card) && !(sim.mana[me] < c.cost()) && sim.canDeploy(me, c, x, y)) {
                if (isHost()) {
                    schedule(new Play(tick + 1, 0, card, x, y));
                } else {
                    if (pendingCard != null && System.currentTimeMillis() - pendingAt < 2000L) {
                        return false;
                    }

                    pendingCard = card;
                    pendingX = x;
                    pendingY = y;
                    pendingAt = System.currentTimeMillis();
                    send(Proto.w().i(4).s(card).f(x).f(y));
                }

                return true;
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    public static void resign() {
        if (playing()) {
            send(Proto.w().i(5));
            end("You resigned", 1 - me);
        }
    }

    public static void rematch() {
        if (started && !playing() && !rematchAsked) {
            if (endedBy == null || !endedBy.contains("left") && !endedBy.contains("connection") && !endedBy.contains("closed")) {
                rematchAsked = true;
                if (isHost()) {
                    send(Proto.w().i(6));
                    if (rematchOffered && guestDeck != null) {
                        go();
                    }
                } else {
                    Proto.Writer w = Proto.w().i(6);
                    writeDeck(w);
                    send(w);
                }
            }
        }
    }

    private static void end(String why, int winner) {
        if (endedBy == null && sim != null && sim.winner < 0) {
            endedBy = why;
            endedWinner = winner;
        }
    }

    public static void update() {
        if (started && sim != null) {
            if (!ThePhoneMod.relay.online() && playing()) {
                lastNanos = 0L;
                lastHeard = System.currentTimeMillis();
            } else {
                long now = System.nanoTime();
                float dt = lastNanos == 0L ? 0.0F : (float)(now - lastNanos) / 1.0E9F;
                lastNanos = now;
                if (pendingCard != null && System.currentTimeMillis() - pendingAt > 3000L) {
                    pendingCard = null;
                }

                if (sim.winner < 0 && endedBy == null) {
                    if (System.currentTimeMillis() >= startsAt) {
                        if (isHost()) {
                            acc = acc + Math.min(dt, 0.5F);

                            while (acc >= 0.05F && sim.winner < 0) {
                                acc -= 0.05F;
                                advance();
                                boolean sum = tick % 20 == 0;
                                if (tick % 2 == 0 || sim.winner >= 0) {
                                    flush(sum);
                                }
                            }
                        } else {
                            int behind = horizon - tick;
                            acc = acc + Math.min(dt, 0.5F) * (behind > 12 ? 2.0F : (behind > 6 ? 1.25F : 1.0F));
                            if (behind > 200) {
                                acc = behind * 0.05F;
                            }

                            while (acc >= 0.05F && tick < horizon && sim.winner < 0) {
                                acc -= 0.05F;
                                advance();
                                Long want = sums.remove(tick);
                                if (want != null && want != sim.checksum()) {
                                    ThePhoneMod.LOG.warn("The Phone Mod: Tower Tussle out of sync at step {}", tick);
                                    end("Out of sync, this match doesn't count", 2);
                                }
                            }

                            if (tick >= horizon) {
                                acc = Math.min(acc, 0.05F);
                            }

                            if (System.currentTimeMillis() - lastHeard > (ThePhoneMod.relay.resumeSupported ? 75000 : 10000)) {
                                end("Lost connection to " + opponentName, 2);
                            }
                        }
                    }
                } else {
                    if (isHost() && !unsent.isEmpty()) {
                        flush(true);
                    }
                }
            }
        }
    }

    private static void advance() {
        tick++;

        while (!scheduled.isEmpty() && scheduled.get(0).tick() <= tick) {
            Play p = scheduled.remove(0);
            boolean ok = sim.playCard(p.side(), p.card(), p.x(), p.y());
            if (p.side() == me && pendingCard != null && pendingCard.equals(p.card())) {
                pendingCard = null;
            }

            if (ok && p.side() != me) {
                ThePhoneMod.playClick(0.8F);
            }
        }

        sim.step();
    }

    private static void schedule(Play p) {
        scheduled.add(p);
        if (isHost()) {
            unsent.add(p);
        }
    }

    private static void flush(boolean withSum) {
        Proto.Writer w = Proto.w().i(3).i(tick).i(unsent.size());

        for (Play p : unsent) {
            w.i(p.tick()).i(p.side()).s(p.card()).f(p.x()).f(p.y());
        }

        unsent.clear();
        w.z(withSum);
        if (withSum) {
            w.l(sim.checksum());
        }

        send(w);
    }

    private static void writeDeck(Proto.Writer w) {
        List<String> deck = Cards.deck();
        w.i(deck.size());

        for (String id : deck) {
            w.s(id).i(Math.max(1, Cards.level(id)));
        }

        w.i(2);
    }

    private static boolean sameRules(Proto.Reader d) throws IOException {
        int theirs = d.more() ? d.i() : 1;
        if (theirs == 2) {
            return true;
        }

        ThePhoneMod.ui()
            .toast((opponentName == null ? "They have" : opponentName + " has") + " a different version of Tower Tussle: update The Phone Mod on both phones");
        leave();
        return false;
    }

    private static List<String> readDeck(Proto.Reader r, Map<String, Integer> levels) throws IOException {
        int n = r.i();
        if (n >= 0 && n <= 16) {
            List<String> deck = new ArrayList<>();

            for (int i = 0; i < n; i++) {
                String id = r.s();
                int lv = r.i();
                if (Cards.card(id) != null && !deck.contains(id)) {
                    deck.add(id);
                    levels.put(id, Math.max(1, Math.min(5, lv)));
                }
            }

            if (deck.size() != 8) {
                deck = new ArrayList<>(Cards.STARTERS);
                levels.clear();
            }

            return deck;
        } else {
            throw new IOException("bad deck");
        }
    }

    private static void go() {
        long seed = ThreadLocalRandom.current().nextLong();
        List<String> myDeck = Cards.deck();
        Map<String, Integer> myLevels = new HashMap<>();

        for (String id : myDeck) {
            myLevels.put(id, Math.max(1, Cards.level(id)));
        }

        Proto.Writer w = Proto.w().i(2).l(seed).i(myDeck.size());

        for (String id : myDeck) {
            w.s(id).i(myLevels.get(id));
        }

        w.i(guestDeck.size());

        for (String id : guestDeck) {
            w.s(id).i(guestLevels.getOrDefault(id, 1));
        }

        w.i(2);
        send(w);
        begin(CardBattle.versus(myDeck, myLevels, guestDeck, guestLevels, seed));
    }

    private static void begin(CardBattle b) {
        sim = b;
        matchNo++;
        horizon = 0;
        tick = 0;
        acc = 0.0F;
        lastNanos = 0L;
        lastHeard = System.currentTimeMillis();
        startsAt = System.currentTimeMillis() + (isHost() ? 2500L : 0L);
        scheduled.clear();
        unsent.clear();
        sums.clear();
        pendingCard = null;
        endedBy = null;
        endedWinner = -1;
        rematchOffered = false;
        rematchAsked = false;
        guestDeck = isHost() ? guestDeck : null;
        ThePhoneMod.ui().onCardsOnlineStarted();
    }

    private static void send(Proto.Writer data) {
        ThePhoneMod.relay.send((byte)35, Proto.w().l(room).b(data.done()).done());
    }

    public static void onFrame(Proto.Frame f) {
        Minecraft.getInstance().execute(() -> {
            try {
                handle(f);
            } catch (IOException e) {
                ThePhoneMod.LOG.warn("The Phone Mod: bad Tower Tussle message: {}", e.toString());
            }
        });
    }

    private static void handle(Proto.Frame f) throws IOException {
        Proto.Reader r = f.reader();
        switch (f.type()) {
            case 94: {
                long id = r.l();
                String gameName = r.s();
                UUID from = r.u();
                String name = r.s();
                if (!"cards".equals(gameName) || ThePhoneMod.data.blocked.containsKey(from)) {
                    return;
                }

                invites.removeIf(i -> i.room() == id || System.currentTimeMillis() - i.at() > 600000L);
                invites.add(new Invite(id, from, name, System.currentTimeMillis()));
                ThePhoneMod.ui()
                    .notifications
                    .post(Notifications.Kind.GAME, name + " wants to play Tower Tussle", "Open Tower Tussle in Games to play", "tt:" + id);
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

                if (them && !started && isHost()) {
                    ThePhoneMod.relay.send((byte)34, Proto.w().l(room).l(ThreadLocalRandom.current().nextLong()).done());
                }

                if (!them && started) {
                    if (playing()) {
                        end(opponentName + " left, you win", me);
                    } else if (endedBy == null) {
                        endedBy = opponentName + " left";
                    }
                }
                break;
            }
            case 96: {
                long id = r.l();
                r.l();
                if (id != room) {
                    return;
                }

                started = true;
                if (!isHost()) {
                    Proto.Writer w = Proto.w().i(1);
                    writeDeck(w);
                    send(w);
                }
                break;
            }
            case 97: {
                long id = r.l();
                UUID from = r.u();
                byte[] data = r.b();
                if (id != room || !started || !from.equals(opponent)) {
                    return;
                }

                lastHeard = System.currentTimeMillis();
                Proto.Reader d = new Proto.Frame((byte)0, data).reader();
                int kind = d.i();
                if (isHost()) {
                    onGuest(kind, d);
                } else {
                    onHost(kind, d);
                }
                break;
            }
            case 98: {
                long id = r.l();
                String reason = r.s();
                invites.removeIf(i -> i.room() == id);
                if (id != room) {
                    return;
                }

                if (playing()) {
                    end("The game was closed", 2);
                } else if (!started) {
                    if (!reason.isEmpty()) {
                        ThePhoneMod.ui().toast(reason);
                    }

                    reset();
                }
        }
        }
    }

    private static void onGuest(int kind, Proto.Reader d) throws IOException {
        switch (kind) {
            case 1:
                if (sim != null) {
                    return;
                }

                guestLevels = new HashMap<>();
                guestDeck = readDeck(d, guestLevels);
                if (!sameRules(d)) {
                    return;
                }

                go();
            case 2:
            case 3:
            default:
                break;
            case 4:
                String card = d.s();
                float x = d.f();
                float y = d.f();
                if (!playing() || !Float.isFinite(x) || !Float.isFinite(y)) {
                    return;
                }

                schedule(new Play(tick + 1, 1, card, x, y));
                break;
            case 5:
                if (playing()) {
                    end(opponentName + " resigned, you win", 0);
                }
                break;
            case 6:
                if (playing()) {
                    return;
                }

                guestLevels = new HashMap<>();
                guestDeck = readDeck(d, guestLevels);
                if (!sameRules(d)) {
                    return;
                }

                rematchOffered = true;
                if (rematchAsked) {
                    go();
                } else {
                    ThePhoneMod.ui().toast(opponentName + " wants a rematch");
                }
        }
    }

    private static void onHost(int kind, Proto.Reader d) throws IOException {
        switch (kind) {
            case 2:
                long seed = d.l();
                Map<String, Integer> l0 = new HashMap<>();
                Map<String, Integer> l1 = new HashMap<>();
                List<String> d0 = readDeck(d, l0);
                List<String> d1 = readDeck(d, l1);
                if (!sameRules(d)) {
                    return;
                }

                begin(CardBattle.versus(d0, l0, d1, l1, seed));
                break;
            case 3:
                if (sim == null) {
                    return;
                }

                int t = d.i();
                int n = d.i();
                if (n < 0 || n > 64) {
                    return;
                }

                for (int i = 0; i < n; i++) {
                    int at = d.i();
                    int side = d.i();
                    String card = d.s();
                    float x = d.f();
                    float y = d.f();
                    if (at > tick && (side == 0 || side == 1)) {
                        scheduled.add(new Play(at, side, card, x, y));
                    }
                }

                scheduled.sort((a, b) -> Integer.compare(a.tick(), b.tick()));
                if (d.z()) {
                    sums.put(t, d.l());
                }

                if (t > horizon) {
                    horizon = t;
                }

                if (startsAt > System.currentTimeMillis() || horizon > 0 && tick == 0) {
                    startsAt = 0L;
                }
            case 4:
            default:
                break;
            case 5:
                if (playing()) {
                    end(opponentName + " resigned, you win", 1);
                }
                break;
            case 6:
                if (playing()) {
                    return;
                }

                rematchOffered = true;
                if (!rematchAsked) {
                    ThePhoneMod.ui().toast(opponentName + " wants a rematch");
                }
        }
    }

    public static void onRelayLost() {
        if (playing()) {
            end("Lost connection", 2);
        }

        invites.clear();
    }

    public static int debugTick() {
        return tick;
    }

    public static int debugHorizon() {
        return horizon;
    }

    public record Invite(long room, UUID from, String name, long at) {
    }

    private record Play(int tick, int side, String card, float x, float y) {
    }
}
