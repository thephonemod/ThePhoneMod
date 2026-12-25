package dev.thephonemod.net;

import dev.thephonemod.Config;
import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.ui.Notifications;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;

public final class Social {
    public static final Map<UUID, String> following = new LinkedHashMap<>();
    public static boolean followingKnown;
    private static final Map<UUID, Card> cards = new HashMap<>();
    private static final Map<UUID, Long> asked = new HashMap<>();
    public static final Map<Long, List<Comment>> mineComments = new HashMap<>();
    public static String lastReplyNotice = "";

    private Social() {
    }

    public static boolean available() {
        return ThePhoneMod.relay.online() && Google.socialOffered;
    }

    static void onConnected() {
        Minecraft.getInstance().execute(() -> {
            sendCard();
            ThePhoneMod.relay.send((byte)-2, new byte[0]);
        });
    }

    public static void sendCard() {
        if (available()) {
            ThePhoneMod.relay.send((byte)-3, Proto.w().s(Config.cardBio).s(Config.cardPronouns).i(Config.cardColor).s(Config.cardLink).done());
        }
    }

    public static boolean follows(UUID who) {
        return following.containsKey(who);
    }

    public static void follow(UUID who, String name, boolean on) {
        if (!available()) {
            ThePhoneMod.ui().toast(ThePhoneMod.relay.online() ? "This relay doesn't have follows yet" : ThePhoneMod.noService());
        } else {
            if (on) {
                following.put(who, name);
            } else {
                following.remove(who);
            }

            Card c = cards.get(who);
            if (c != null) {
                cards.put(who, withFollow(c, on));
            }

            ThePhoneMod.relay.send((byte)-1, Proto.w().u(who).z(on).done());
        }
    }

    private static Card withFollow(Card c, boolean on) {
        int f = c.followers() + (on == c.youFollow() ? 0 : (on ? 1 : -1));
        return new Card(
            c.id(),
            c.name(),
            c.bio(),
            c.pronouns(),
            c.color(),
            c.link(),
            Math.max(0, f),
            c.following(),
            on,
            c.live(),
            c.liveTitle(),
            c.mineVideos(),
            c.blogPosts(),
            c.firstSeen(),
            c.at()
        );
    }

    public static Card card(UUID who) {
        Card c = cards.get(who);
        long now = System.currentTimeMillis();
        if (available() && (c == null || now - c.at() > 20000L) && now - asked.getOrDefault(who, 0L) > 5000L) {
            asked.put(who, now);
            ThePhoneMod.relay.send((byte)-4, Proto.w().u(who).done());
        }

        return c;
    }

    public static void loadMineComments(long video) {
        if (available()) {
            ThePhoneMod.relay.send((byte)-5, Proto.w().l(video).done());
        }
    }

    public static void commentMine(long video, String text) {
        commentMine(video, text, 0L);
    }

    public static boolean repliesOffered() {
        return available() && Google.repliesOffered;
    }

    public static void commentMine(long video, String text, long parent) {
        if (available() && !text.isBlank()) {
            Proto.Writer w = Proto.w().l(video).s(text.strip());
            if (parent != 0L && Google.repliesOffered) {
                w.l(parent);
            }

            ThePhoneMod.relay.send((byte)-6, w.done());
        }
    }

    public static List<CommentThreads.Row<Comment>> mineRows(long video, Set<Long> expanded) {
        List<Comment> list = mineComments.get(video);
        return list == null ? List.of() : CommentThreads.rows(list, Comment::id, Comment::parent, expanded, 2);
    }

    public static void onMineReplied(Proto.Reader r) throws IOException {
        long video = r.l();
        UUID from = r.u();
        String name = r.s();
        String text = r.s();
        if (!ThePhoneMod.data.blocked.containsKey(from)) {
            String head = PhoneData.nick(from, name) + " replied to your comment";
            lastReplyNotice = head + ": " + text;
            ThePhoneMod.ui().notifications.post(Notifications.Kind.MINE, head, text, "minereply:" + video);
        }
    }

    public static void deleteMineComment(long video, long comment) {
        if (available()) {
            ThePhoneMod.relay.send((byte)-7, Proto.w().l(video).l(comment).done());
        }
    }

    public static void onFollowing(Proto.Reader r) throws IOException {
        Map<UUID, String> got = new LinkedHashMap<>();

        for (int n = r.i(); n > 0; n--) {
            got.put(r.u(), r.s());
        }

        following.clear();
        following.putAll(got);
        followingKnown = true;
    }

    public static void onCard(Proto.Reader r) throws IOException {
        UUID id = r.u();
        Card c = new Card(
            id, r.s(), r.s(), r.s(), r.i(), r.s(), r.i(), r.i(), r.z(), r.z(), r.s(), r.i(), r.i(), r.l(), System.currentTimeMillis()
        );
        cards.put(id, c);
    }

    public static void onMineComments(Proto.Reader r) throws IOException {
        long video = r.l();
        List<Comment> raw = new ArrayList<>();

        for (int n = r.i(); n > 0; n--) {
            raw.add(new Comment(r.l(), r.u(), r.s(), r.l(), r.s(), 0L));
        }

        Map<Long, Long> parents = CommentThreads.readParents(r);
        List<Comment> list = new ArrayList<>();

        for (Comment c : raw) {
            if (!ThePhoneMod.data.blocked.containsKey(c.author())) {
                list.add(new Comment(c.id(), c.author(), c.name(), c.time(), c.text(), parents.getOrDefault(c.id(), 0L)));
            }
        }

        mineComments.put(video, list);
    }

    public static void onFollowed(UUID from, String name) {
        if (!ThePhoneMod.data.blocked.containsKey(from)) {
            cards.remove(from);
            ThePhoneMod.ui()
                .notifications
                .post(Notifications.Kind.REQUEST, name + " followed you", "Tap their name on Mine, Mitch or the Blog to see their channel", "follow:" + from);
        }
    }

    public static void onRelayLost() {
        followingKnown = false;
        asked.clear();
    }

    public static void debugCard(Card c) {
        cards.put(c.id(), c);
    }

    public record Card(
        UUID id,
        String name,
        String bio,
        String pronouns,
        int color,
        String link,
        int followers,
        int following,
        boolean youFollow,
        boolean live,
        String liveTitle,
        int mineVideos,
        int blogPosts,
        long firstSeen,
        long at
    ) {
    }

    public record Comment(long id, UUID author, String name, long time, String text, long parent) {
    }
}
