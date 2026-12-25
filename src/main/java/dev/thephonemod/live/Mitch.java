package dev.thephonemod.live;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.media.Images;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.stream.StreamChat;
import dev.thephonemod.stream.Twitch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;

public final class Mitch {
    public static List<Listing> listing = List.of();
    public static long listedAt;
    public static boolean listing_wanted;
    public static UUID channel;
    public static String channelName = "";
    public static String title = "";
    public static int viewers;
    public static int role;
    public static boolean channelLive;
    public static final List<Line> chat = Collections.synchronizedList(new ArrayList<>());
    public static String removedWhy;
    public static boolean live;
    public static long liveSince;
    public static UUID rulesFor;
    public static List<Ban> mods = List.of();
    public static List<Ban> bans = List.of();
    public static List<String> filters = List.of();
    public static final Images.LiveTexture view = new Images.LiveTexture("mitch_view", true);
    private static final ExecutorService decoder = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod Mitch decoder");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicInteger backlog = new AtomicInteger();
    public static volatile long lastFrameAt;
    public static int framesShown;
    private static final int MAX_CHAT = 120;
    public static volatile byte[] debugLastSent;
    private static final Set<Long> seenInStreamApp = new HashSet<>();

    private Mitch() {
    }

    public static boolean online() {
        return ThePhoneMod.relay.online();
    }

    public static void refresh(String search) {
        listedAt = System.currentTimeMillis();
        if (online()) {
            ThePhoneMod.relay.send((byte)50, Proto.w().s(search).done());
        }
    }

    public static void goLive(String t) {
        if (online()) {
            ThePhoneMod.relay.send((byte)47, Proto.w().s(t).done());
            if (!live) {
                chat.clear();
                liveSince = System.currentTimeMillis();
                dev.thephonemod.games.Rewards.count("streams");
            }

            live = true;
            channel = Compat.myId();
            channelName = ThePhoneMod.relay.myName;
            title = t;
            role = 2;
            channelLive = true;
        }
    }

    public static void stop() {
        if (live && online()) {
            ThePhoneMod.relay.send((byte)48, new byte[0]);
        }

        live = false;
    }

    public static void watch(UUID streamer, String name) {
        leave();
        channel = streamer;
        channelName = name;
        title = "";
        viewers = 0;
        role = 0;
        channelLive = true;
        removedWhy = null;
        chat.clear();
        view.clear();
        lastFrameAt = 0L;
        if (online()) {
            ThePhoneMod.relay.send((byte)51, Proto.w().u(streamer).done());
        }
    }

    public static void leave() {
        if (channel != null && !live && online()) {
            ThePhoneMod.relay.send((byte)52, Proto.w().u(channel).done());
        }

        if (!live) {
            channel = null;
        }
    }

    public static void say(String text) {
        if (channel != null && online() && !text.isBlank()) {
            ThePhoneMod.relay.send((byte)53, Proto.w().u(channel).s(text.strip()).done());
        }
    }

    public static void sayOnMine(String text) {
        if (live && online() && !text.isBlank()) {
            ThePhoneMod.relay.send((byte)53, Proto.w().u(Compat.myId()).s(text.strip()).done());
        }
    }

    public static void mod(int op, UUID target, long message, String arg) {
        if (channel != null && online()) {
            ThePhoneMod.relay.send((byte)54, Proto.w().u(channel).i(op).u(target == null ? Proto.NO_ONE : target).l(message).s(arg == null ? "" : arg).done());
        }
    }

    public static void report(int kind, long id, UUID author, String authorName, String content, String reason) {
        if (online()) {
            ThePhoneMod.relay.send((byte)55, Proto.w().i(kind).l(id).u(author).s(authorName).s(content == null ? "" : content).s(reason).done());
        }
    }

    public static void sendFrame(byte[] jpeg) {
        debugLastSent = jpeg;
        if (live && online()) {
            ThePhoneMod.relay.sendVideo((byte)49, Proto.w().b(jpeg).done());
        }
    }

    public static boolean streaming() {
        return live && online();
    }

    public static void onFrame(UUID streamer, byte[] jpeg) {
        if (streamer.equals(channel) && !live) {
            if (backlog.get() <= 2) {
                backlog.incrementAndGet();
                decoder.execute(() -> {
                    try {
                        if (streamer.equals(channel)) {
                            view.set(Images.decodeVideoFrame(jpeg));
                            lastFrameAt = System.currentTimeMillis();
                            framesShown++;
                        }
                    } catch (Exception ignored) {
                    } finally {
                        backlog.decrementAndGet();
                    }
                });
            }
        }
    }

    public static void onList(List<Listing> l) {
        List<Listing> friends = new ArrayList<>();
        List<Listing> rest = new ArrayList<>();

        for (Listing x : l) {
            (ThePhoneMod.data.contacts.containsKey(x.streamer()) ? friends : rest).add(x);
        }

        friends.addAll(rest);
        listing = friends;
    }

    public static void onState(UUID streamer, String name, String t, int n, boolean isLive, int myRole) {
        if (live && streamer.equals(Compat.myId()) && !isLive) {
            live = false;
        }

        if (streamer.equals(channel)) {
            channelName = name;
            title = t;
            viewers = n;
            channelLive = isLive;
            role = myRole;
        }
    }

    public static void onChat(UUID streamer, long id, UUID from, String name, String text, int r, long time) {
        toStreamApp(streamer, id, from, name, text, false);
        if (streamer.equals(channel)) {
            for (Line l : chat) {
                if (!l.notice() && l.id() == id) {
                    return;
                }
            }

            add(new Line(id, from, name, text, r, time, false));
        }
    }

    public static void onEvent(UUID streamer, int kind, long id, UUID target, String text) {
        if (kind == 1 && isMine(streamer)) {
            Minecraft.getInstance().execute(() -> StreamChat.removeMitch(id));
        }

        if (kind == 2 || kind == 4) {
            toStreamApp(streamer, 0L, null, "", text, true);
        }

        if (streamer.equals(channel)) {
            switch (kind) {
                case 1:
                    chat.removeIf(l -> !l.notice() && l.id() == id);
                    break;
                case 2:
                    add(new Line(0L, null, "", text, 0, System.currentTimeMillis(), true));
                    break;
                case 3:
                    removedWhy = text;
                    channelLive = false;
                    break;
                case 4:
                    channelLive = false;
                    add(new Line(0L, null, "", text, 0, System.currentTimeMillis(), true));
            }
        }
    }

    public static void onRules(UUID streamer, List<Ban> m, List<Ban> b, List<String> f) {
        rulesFor = streamer;
        mods = m;
        bans = b;
        filters = f;
    }

    private static void add(Line l) {
        chat.add(l);

        while (chat.size() > 120) {
            chat.remove(0);
        }
    }

    private static boolean isMine(UUID streamer) {
        return live && streamer.equals(Compat.myId());
    }

    private static void toStreamApp(UUID streamer, long id, UUID from, String name, String text, boolean notice) {
        if (isMine(streamer)) {
            boolean me = from != null && from.equals(Compat.myId());
            Minecraft.getInstance()
                .execute(
                    () -> {
                        synchronized (seenInStreamApp) {
                            if (id != 0L && !seenInStreamApp.add(id)) {
                                return;
                            }

                            if (seenInStreamApp.size() > 1000) {
                                seenInStreamApp.clear();
                            }
                        }

                        StreamChat.addMitch(
                            id,
                            new StreamChat.Line(
                                StreamChat.Source.MITCH,
                                notice ? "" : name,
                                notice ? 0 : 0xFF000000 | Twitch.colorFor(name) & 16777215,
                                text,
                                System.currentTimeMillis(),
                                notice ? StreamChat.Kind.EVENT : (me ? StreamChat.Kind.MINE : StreamChat.Kind.MESSAGE)
                            )
                        );
                    }
                );
        }
    }

    public static void debugOwnLine(long id, String name, String text) {
        toStreamApp(Compat.myId(), id, UUID.randomUUID(), name, text, false);
    }

    public static void onRelayLost() {
        live = false;
        channelLive = false;
    }

    public static void onRelayResumed() {
        if (live) {
            ThePhoneMod.relay.send((byte)47, Proto.w().s(title).done());
        } else if (channel != null) {
            ThePhoneMod.relay.send((byte)51, Proto.w().u(channel).done());
        }
    }

    public static boolean amMod() {
        return role != 0;
    }

    public static void debugLine(long id, UUID from, String name, String text, int r) {
        add(new Line(id, from, name, text, r, System.currentTimeMillis(), false));
    }

    public record Ban(UUID id, String name, long until) {
    }

    public record Line(long id, UUID from, String name, String text, int role, long time, boolean notice) {
    }

    public record Listing(UUID streamer, String name, String title, int viewers, long since) {
    }
}
