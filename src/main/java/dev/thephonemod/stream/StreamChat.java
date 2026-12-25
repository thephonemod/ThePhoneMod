package dev.thephonemod.stream;

import dev.thephonemod.Config;
import dev.thephonemod.live.Mitch;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class StreamChat {
    public static final int MAX_LINES = 250;
    private static final Deque<Line> lines = new ArrayDeque<>();
    public static int version;
    private static final Map<Long, Line> mitchLines = new HashMap<>();

    private StreamChat() {
    }

    public static List<Line> lines() {
        return new ArrayList<>(lines);
    }

    public static void add(Line l) {
        lines.addLast(l);

        while (lines.size() > 250) {
            lines.removeFirst();
        }

        version++;
    }

    public static void note(String text) {
        add(new Line(Source.PHONE, "", 0, text, System.currentTimeMillis(), Kind.EVENT));
    }

    public static void addMitch(long id, Line l) {
        add(l);
        if (id != 0L) {
            mitchLines.put(id, l);
        }

        if (mitchLines.size() > 500) {
            mitchLines.keySet().removeIf(k -> !lines.contains(mitchLines.get(k)));
        }
    }

    public static void removeMitch(long id) {
        Line l = mitchLines.remove(id);
        if (l != null && lines.removeIf(x -> x == l)) {
            version++;
        }
    }

    public static void clear() {
        lines.clear();
        version++;
    }

    public static Target target() {
        Target[] all = Target.values();
        return all[Math.floorMod(Config.streamSendTo, all.length)];
    }

    public static void nextTarget() {
        Config.streamSendTo = (Config.streamSendTo + 1) % Target.values().length;
        if (target() == Target.MITCH && !Mitch.streaming()) {
            Config.streamSendTo = 0;
        }

        Config.save();
    }

    public static String send(String text) {
        Target t = target();
        boolean toTwitch = t == Target.ALL || t == Target.TWITCH;
        boolean toYouTube = t == Target.ALL || t == Target.YOUTUBE;
        boolean toMitch = t == Target.MITCH || t == Target.ALL && Mitch.streaming();
        List<String> why = new ArrayList<>();
        boolean sent = false;
        if (toTwitch) {
            String r = Twitch.send(text);
            if (r == null) {
                sent = true;
            } else {
                why.add(r);
            }
        }

        if (toYouTube) {
            String r = YouTubeChat.send(text);
            if (r == null) {
                sent = true;
            } else {
                why.add(r);
            }
        }

        if (toMitch) {
            if (!Mitch.streaming()) {
                why.add("You're not live on Mitch");
            } else {
                Mitch.sayOnMine(text);
                sent = true;
            }
        }

        return sent ? null : String.join("; ", why);
    }

    public static boolean anyConnected() {
        return Twitch.connected() || YouTubeChat.connected() || Mitch.streaming();
    }

    public static void tick() {
        YouTubeChat.tick();
        Twitch.tick();
    }

    public enum Kind {
        MESSAGE,
        MINE,
        EVENT;
    }

    public record Line(Source source, String author, int color, String text, long time, Kind kind) {
    }

    public enum Source {
        TWITCH,
        YOUTUBE,
        PHONE,
        MITCH;
    }

    public enum Target {
        ALL("All"),
        TWITCH("Twitch"),
        YOUTUBE("YouTube"),
        MITCH("Mitch");

        public final String label;

        Target(String label) {
            this.label = label;
        }
    }
}
