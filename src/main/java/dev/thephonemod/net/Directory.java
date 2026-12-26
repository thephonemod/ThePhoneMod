package dev.thephonemod.net;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.proto.Proto;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Directory {
    public static boolean supported;
    public static boolean listed = true;
    public static int registered;
    public static final List<Player> players = new ArrayList<>();
    public static int matching;
    public static String filter = "";
    public static boolean loading;
    private static long askedAt;

    private Directory() {
    }

    public static void onInfo(Proto.Reader r) throws IOException {
        registered = r.i();
        listed = r.z();
        supported = true;
    }

    public static void onPage(Proto.Reader r) throws IOException {
        String f = r.s();
        int total = r.i();
        int off = r.i();
        int n = r.i();
        List<Player> pg = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            pg.add(new Player(r.u(), r.s()));
        }

        if (f.equals(filter)) {
            if (off == 0) {
                players.clear();
            }

            if (off == players.size()) {
                players.addAll(pg);
            }

            matching = total;
            loading = false;
        }
    }

    public static void search(String f) {
        filter = f == null ? "" : f.strip();
        players.clear();
        matching = 0;
        ask(0);
    }

    public static void more() {
        if (!loading && players.size() < matching) {
            ask(players.size());
        }
    }

    private static void ask(int off) {
        if (supported && ThePhoneMod.relay.online()) {
            loading = true;
            askedAt = System.currentTimeMillis();
            ThePhoneMod.relay.send((byte)-14, Proto.w().i(off).s(filter).done());
        }
    }

    public static void tick() {
        if (loading && System.currentTimeMillis() - askedAt > 8000L) {
            loading = false;
        }
    }

    public static void setListed(boolean on) {
        if (supported && ThePhoneMod.relay.online()) {
            listed = on;
            ThePhoneMod.relay.send((byte)-15, Proto.w().z(on).done());
        }
    }

    public static void onRelayLost() {
        supported = false;
        loading = false;
    }

    public record Player(UUID id, String name) {
    }
}
