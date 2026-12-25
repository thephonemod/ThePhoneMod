package dev.thephonemod.net;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.proto.Proto;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;

public final class RhythmBoard {
    public static volatile boolean offered;
    public static final Map<String, Board> boards = new ConcurrentHashMap<>();
    public static int version;

    private RhythmBoard() {
    }

    public static boolean available() {
        return offered && ThePhoneMod.relay.online();
    }

    public static void request(String song) {
        if (available() && Proto.RHYTHM_SONGS.contains(song)) {
            ThePhoneMod.relay.send((byte)-11, Proto.w().s(song).done());
        }
    }

    public static boolean submit(String song, int perfect, int great, int good, int miss, int maxCombo) {
        if (available() && Proto.RHYTHM_SONGS.contains(song)) {
            ThePhoneMod.relay
                .send((byte)-10, Proto.w().s(song).i(perfect).i(great).i(good).i(miss).i(maxCombo).i(Proto.rhythmScore(perfect, great, good, miss)).done());
            return true;
        } else {
            return false;
        }
    }

    private static Entry entry(Proto.Reader r) throws IOException {
        return new Entry(r.u(), r.s(), r.i(), r.i(), r.i(), r.i(), r.i(), r.i(), r.l());
    }

    public static void onTop(Proto.Reader r) throws IOException {
        String song = r.s();
        int n = Math.min(50, r.i());
        List<Entry> top = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            top.add(entry(r));
        }

        int rank = r.i();
        Entry you = rank > 0 ? entry(r) : null;
        Board b = new Board(top, rank, you, System.currentTimeMillis());
        Minecraft.getInstance().execute(() -> {
            boards.put(song, b);
            version++;
        });
    }

    public static void onRelayLost() {
        offered = false;
    }

    public record Board(List<Entry> top, int yourRank, Entry you, long at) {
    }

    public record Entry(UUID id, String name, int score, int perfect, int great, int good, int miss, int maxCombo, long time) {
    }
}
