package dev.thephonemod.net;

import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.Photos;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.ui.Notifications;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;

public final class Blog {
    public static final int PAGE = 20;
    private static final Map<Long, Images.LiveTexture> pictures = new HashMap<>();
    private static final Map<Long, List<Comment>> comments = new HashMap<>();
    public static boolean commentsSupported;
    public static final List<Summary> posts = new ArrayList<>();
    public static boolean more;
    public static boolean loading;
    public static boolean loaded;
    private static final Map<Long, Post> full = new LinkedHashMap<Long, Post>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Entry<Long, Post> e) {
            return this.size() > 40;
        }
    };
    private static boolean openNextOwn;
    private static long lastRefresh;
    public static UUID filter = Proto.NO_ONE;
    private static final Set<Long> requested = new HashSet<>();
    public static String lastReplyNotice = "";

    private Blog() {
    }

    public static Images.LiveTexture picture(Post p) {
        if (p.image().length == 0) {
            return null;
        }

        Images.LiveTexture t = pictures.get(p.id());
        if (t == null) {
            Images.LiveTexture nt = new Images.LiveTexture("blog/" + p.id(), true);
            pictures.put(p.id(), nt);
            Photos.async(() -> {
                try {
                    nt.set(Images.decode(p.image()));
                } catch (Exception ignored) {
                }
            });
            t = nt;
        }

        return t.hasImage() ? t : null;
    }

    public static void setFilter(UUID f) {
        if (!Social.available()) {
            f = Proto.NO_ONE;
        }

        if (!f.equals(filter)) {
            filter = f;
            posts.clear();
            loaded = false;
            loading = false;
            more = false;
            refresh();
        }
    }

    private static Proto.Writer listAsk(long before) {
        Proto.Writer w = Proto.w().l(before).i(20);
        return !filter.equals(Proto.NO_ONE) && Social.available() ? w.u(filter) : w;
    }

    public static void refresh() {
        if (ThePhoneMod.relay.online()) {
            if (!loading || System.currentTimeMillis() - lastRefresh >= 5000L) {
                loading = true;
                lastRefresh = System.currentTimeMillis();
                ThePhoneMod.relay.send((byte)36, listAsk(0L).done());
            }
        }
    }

    public static void loadOlder() {
        if (!loading && more && !posts.isEmpty() && ThePhoneMod.relay.online()) {
            loading = true;
            ThePhoneMod.relay.send((byte)36, listAsk(posts.get(posts.size() - 1).id()).done());
        }
    }

    public static Post post(long id) {
        Post p = full.get(id);
        if (p == null && !requested.contains(id) && ThePhoneMod.relay.online()) {
            requested.add(id);
            ThePhoneMod.relay.send((byte)37, Proto.w().l(id).done());
        }

        return p;
    }

    public static boolean publish(String title, String body) {
        return publish(title, body, null);
    }

    public static boolean publish(String title, String body, String photo) {
        if (!ThePhoneMod.relay.online()) {
            ThePhoneMod.ui().toast(ThePhoneMod.noService());
            return false;
        }

        byte[] img = new byte[0];
        if (photo != null) {
            try {
                img = Photos.forSending(photo);
            } catch (Exception e) {
                ThePhoneMod.ui().toast("Couldn't read that photo");
                return false;
            }
        }

        ThePhoneMod.relay.send((byte)38, Proto.w().s(title).s(body).b(img).done());
        openNextOwn = true;
        return true;
    }

    public static void delete(long id) {
        if (!ThePhoneMod.relay.online()) {
            ThePhoneMod.ui().toast(ThePhoneMod.noService());
        } else {
            ThePhoneMod.relay.send((byte)39, Proto.w().l(id).done());
        }
    }

    public static List<Comment> comments(long post) {
        return comments.get(post);
    }

    public static boolean comment(long post, String text) {
        return comment(post, text, 0L);
    }

    public static boolean repliesOffered() {
        return ThePhoneMod.relay.online() && commentsSupported && Google.repliesOffered;
    }

    public static boolean comment(long post, String text, long parent) {
        if (ThePhoneMod.relay.online() && commentsSupported) {
            Proto.Writer w = Proto.w().l(post).s(text);
            if (parent != 0L && Google.repliesOffered) {
                w.l(parent);
            }

            ThePhoneMod.relay.send((byte)41, w.done());
            return true;
        } else {
            ThePhoneMod.ui().toast(ThePhoneMod.noService());
            return false;
        }
    }

    public static List<CommentThreads.Row<Comment>> rows(long post, Set<Long> expanded) {
        List<Comment> list = comments.get(post);
        return list == null ? List.of() : CommentThreads.rows(list, Comment::id, Comment::parent, expanded, 2);
    }

    public static void deleteComment(long post, long comment) {
        if (ThePhoneMod.relay.online() && commentsSupported) {
            ThePhoneMod.relay.send((byte)42, Proto.w().l(post).l(comment).done());
        } else {
            ThePhoneMod.ui().toast(ThePhoneMod.noService());
        }
    }

    private static Summary readSummary(Proto.Reader r) throws IOException {
        return new Summary(r.l(), r.u(), r.s(), r.s(), r.l(), r.s());
    }

    public static void onFrame(Proto.Frame f) throws IOException {
        Proto.Reader r = f.reader();
        switch (f.type()) {
            case 99: {
                long before = r.l();
                boolean hasMore = r.z();
                List<Summary> page = new ArrayList<>();

                for (int n = r.i(); n > 0; n--) {
                    page.add(readSummary(r));
                }

                if (before == 0L) {
                    posts.clear();
                }

                for (Summary s : page) {
                    if (!contains(s.id())) {
                        posts.add(s);
                    }
                }

                posts.sort((a, b) -> Long.compare(b.id(), a.id()));
                more = hasMore;
                loading = false;
                loaded = true;
                break;
            }
            case 100: {
                Post p = new Post(r.l(), r.u(), r.s(), r.s(), r.l(), r.s(), r.more() ? r.b() : new byte[0]);
                full.put(p.id(), p);
                requested.remove(p.id());
                break;
            }
            case 101: {
                Summary s = readSummary(r);
                if (ThePhoneMod.data.blocked.containsKey(s.author()) || contains(s.id())) {
                    return;
                }

                if (filter.equals(Proto.FOLLOWING) ? !Social.follows(s.author()) : !filter.equals(Proto.NO_ONE) && !filter.equals(s.author())) {
                    return;
                }

                posts.add(0, s);
                posts.sort((a, b) -> Long.compare(b.id(), a.id()));
                boolean mine = s.author().equals(Compat.myId());
                if (mine && openNextOwn) {
                    openNextOwn = false;
                    ThePhoneMod.ui().onOwnPostPublished(s.id());
                } else if (!mine) {
                    PhoneData.Contact c = ThePhoneMod.data.contacts.get(s.author());
                    if (c != null && c.mutual()) {
                        ThePhoneMod.ui().notifications.post(Notifications.Kind.BLOG, s.name() + " posted", s.title(), "blog:" + s.id());
                    }
                }
                break;
            }
            case 102: {
                long id = r.l();
                posts.removeIf(s -> s.id() == id);
                full.remove(id);
                comments.remove(id);
                ThePhoneMod.ui().onPostDeleted(id);
            }
            case 103:
            case 104:
            default: {
                break;
            }
            case 105: {
                commentsSupported = true;
                long post = r.l();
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

                comments.put(post, list);
                break;
            }
            case 106: {
                long post = r.l();
                String title = r.s();
                UUID from = r.u();
                String name = r.s();
                String text = r.s();
                boolean reply = r.more() && r.z();
                if (ThePhoneMod.data.blocked.containsKey(from)) {
                    return;
                }

                full.remove(post);
                String head = PhoneData.nick(from, name) + (reply ? " replied to your comment" : " commented on \"" + title + "\"");
                if (reply) {
                    lastReplyNotice = head + ": " + text;
                }

                ThePhoneMod.ui().notifications.post(Notifications.Kind.BLOG, head, text, (reply ? "blogreply:" : "blog:") + post);
        }
        }
    }

    private static boolean contains(long id) {
        for (Summary s : posts) {
            if (s.id() == id) {
                return true;
            }
        }

        return false;
    }

    public static Summary summary(long id) {
        for (Summary s : posts) {
            if (s.id() == id) {
                return s;
            }
        }

        return null;
    }

    public static void hideAuthor(UUID id) {
        posts.removeIf(s -> s.author().equals(id));
        full.values().removeIf(p -> p.author().equals(id));

        for (List<Comment> list : comments.values()) {
            list.removeIf(c -> c.author().equals(id));
        }
    }

    public static void onRelayPaused() {
        loading = false;
        requested.clear();
    }

    public static void onRelayLost() {
        loading = false;
        loaded = false;
        requested.clear();
        openNextOwn = false;
        commentsSupported = false;
        full.clear();
    }

    public record Comment(long id, UUID author, String name, long time, String text, long parent) {
    }

    public record Post(long id, UUID author, String name, String title, long time, String body, byte[] image) {
    }

    public record Summary(long id, UUID author, String name, String title, long time, String preview) {
    }
}
