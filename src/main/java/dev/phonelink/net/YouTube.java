package dev.phonelink.net;

import dev.phonelink.Config;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.phonelink.PhoneLink;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;

public final class YouTube {
    private static final Map<String, Info> infos = new HashMap<>();
    private static final Map<String, Boolean> infoLoading = new HashMap<>();
    private static final Map<String, String> ratings = new HashMap<>();
    private static final Map<String, String> subs = new HashMap<>();
    private static final Map<String, Boolean> subsLoading = new HashMap<>();
    private static final Map<String, ChannelInfo> channels = new HashMap<>();
    private static final Map<String, Boolean> channelLoading = new HashMap<>();
    private static final Map<String, Comments> comments = new HashMap<>();
    private static List<Playlist> playlists;
    private static boolean playlistsLoading;
    public static String playlistsError = "";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Saved saved;

    private YouTube() {
    }

    public static Info info(String videoId) {
        Info i = infos.get(videoId);
        if (i == null && !infoLoading.containsKey(videoId) && !BlockCast.isTwitch(videoId)) {
            infoLoading.put(videoId, true);
            Google.api(
                "videos?part=statistics,snippet,liveStreamingDetails&id=" + Web.enc(videoId),
                false,
                r -> {
                    infoLoading.remove(videoId);
                    JsonArray items = Web.arr(r.json(), "items");
                    if (r.ok() && !items.isEmpty()) {
                        JsonObject o = items.get(0).getAsJsonObject();
                        JsonObject st = Web.obj(o, "statistics");
                        JsonObject live = Web.obj(o, "liveStreamingDetails");
                        boolean isLive = "live".equals(Web.str(Web.obj(o, "snippet"), "liveBroadcastContent", ""));
                        infos.put(
                            videoId,
                            new Info(
                                Web.num(st, "likeCount", -1L),
                                Web.num(st, "commentCount", -1L),
                                isLive,
                                Web.str(live, "activeLiveChatId", ""),
                                Web.num(live, "concurrentViewers", -1L)
                            )
                        );
                    } else {
                        infos.put(videoId, new Info(-1L, -1L, false, "", -1L));
                    }
                }
            );
            return null;
        } else {
            return i;
        }
    }

    public static String rating(String videoId) {
        if (Google.signedIn() && !BlockCast.isTwitch(videoId)) {
            String r = ratings.get(videoId);
            if (r != null) {
                return r.isEmpty() ? null : r;
            }

            ratings.put(videoId, "");
            Google.api("videos/getRating?id=" + Web.enc(videoId), true, reply -> {
                JsonArray items = Web.arr(reply.json(), "items");
                ratings.put(videoId, reply.ok() && !items.isEmpty() ? Web.str(items.get(0).getAsJsonObject(), "rating", "none") : "none");
            });
            return null;
        } else {
            return "none";
        }
    }

    public static void rate(String videoId, String rating, Consumer<String> done) {
        String before = ratings.getOrDefault(videoId, "none");
        ratings.put(videoId, rating);
        adjustLikes(videoId, before, rating);
        Google.request("POST", "videos/rate?id=" + Web.enc(videoId) + "&rating=" + rating, "", reply -> {
            if (reply.ok()) {
                done.accept(null);
            } else {
                ratings.put(videoId, before);
                adjustLikes(videoId, rating, before);
                done.accept(why(reply));
            }
        });
    }

    private static void adjustLikes(String videoId, String from, String to) {
        Info i = infos.get(videoId);
        if (i != null && i.likes() >= 0L) {
            long likes = i.likes() - (from.equals("like") ? 1 : 0) + (to.equals("like") ? 1 : 0);
            infos.put(videoId, new Info(likes, i.comments(), i.live(), i.liveChatId(), i.watching()));
        }
    }

    public static Boolean subscribed(String channelId) {
        if (Google.signedIn() && !channelId.isEmpty()) {
            String s = subs.get(channelId);
            if (s != null) {
                return !s.isEmpty();
            }

            if (subsLoading.containsKey(channelId)) {
                return null;
            }

            subsLoading.put(channelId, true);
            Google.api("subscriptions?part=id&mine=true&forChannelId=" + Web.enc(channelId), true, r -> {
                subsLoading.remove(channelId);
                JsonArray items = Web.arr(r.json(), "items");
                if (r.ok()) {
                    subs.put(channelId, items.isEmpty() ? "" : Web.str(items.get(0).getAsJsonObject(), "id", ""));
                }
            });
            return null;
        } else {
            return false;
        }
    }

    public static void subscribe(String channelId, Consumer<String> done) {
        JsonObject body = new JsonObject();
        JsonObject sn = new JsonObject();
        JsonObject res = new JsonObject();
        res.addProperty("kind", "youtube#channel");
        res.addProperty("channelId", channelId);
        sn.add("resourceId", res);
        body.add("snippet", sn);
        subs.put(channelId, "pending");
        Google.request("POST", "subscriptions?part=snippet", body.toString(), r -> {
            if (r.ok()) {
                subs.put(channelId, Web.str(r.json(), "id", "pending"));
                BlockCast.forget("subs");
                BlockCast.forget("subsfeed");
                done.accept(null);
            } else if (r.status() == 400 && r.body().contains("subscriptionDuplicate")) {
                subs.remove(channelId);
                done.accept(null);
            } else {
                subs.put(channelId, "");
                done.accept(why(r));
            }
        });
    }

    public static void unsubscribe(String channelId, Consumer<String> done) {
        String id = subs.getOrDefault(channelId, "");
        if (!id.isEmpty() && !id.equals("pending")) {
            subs.put(channelId, "");
            Google.request("DELETE", "subscriptions?id=" + Web.enc(id), "", r -> {
                if (r.ok()) {
                    BlockCast.forget("subs");
                    BlockCast.forget("subsfeed");
                    done.accept(null);
                } else {
                    subs.put(channelId, id);
                    done.accept(why(r));
                }
            });
        } else {
            subs.remove(channelId);
            done.accept("Still checking - try again in a moment");
        }
    }

    public static ChannelInfo channel(String id) {
        ChannelInfo c = channels.get(id);
        if (c == null && !channelLoading.containsKey(id) && !id.isEmpty()) {
            channelLoading.put(id, true);
            Google.api(
                "channels?part=snippet,statistics&id=" + Web.enc(id),
                false,
                r -> {
                    channelLoading.remove(id);
                    JsonArray items = Web.arr(r.json(), "items");
                    if (r.ok() && !items.isEmpty()) {
                        JsonObject o = items.get(0).getAsJsonObject();
                        JsonObject sn = Web.obj(o, "snippet");
                        JsonObject st = Web.obj(o, "statistics");
                        boolean hidden = st.has("hiddenSubscriberCount") && st.get("hiddenSubscriberCount").getAsBoolean();
                        channels.put(
                            id,
                            new ChannelInfo(
                                Web.str(sn, "title", ""),
                                BlockCast.thumbOf(sn),
                                hidden ? -1L : Web.num(st, "subscriberCount", -1L),
                                Web.num(st, "videoCount", -1L),
                                Web.str(sn, "description", "")
                            )
                        );
                    } else {
                        channels.put(id, new ChannelInfo("", "", -1L, -1L, ""));
                    }
                }
            );
            return null;
        } else {
            return c;
        }
    }

    public static String subscribers(long n) {
        return n < 0L ? "" : BlockCast.views(n).replace(n == 1L ? " view" : " views", n == 1L ? " subscriber" : " subscribers");
    }

    public static String count(long n) {
        if (n < 0L) {
            return "";
        }

        String v = BlockCast.views(n);
        return v.substring(0, v.indexOf(' '));
    }

    public static Comments comments(String key) {
        Comments c = comments.get(key);
        if (c == null) {
            c = new Comments();
            comments.put(key, c);
            loadComments(key, c);
        }

        return c;
    }

    public static void moreComments(String key) {
        Comments c = comments.get(key);
        if (c != null && !c.loading && c.more()) {
            loadComments(key, c);
        }
    }

    public static void reloadComments(String key) {
        comments.remove(key);
    }

    private static void loadComments(String key, Comments c) {
        c.loading = true;
        String page = c.next.isEmpty() ? "" : "&pageToken=" + Web.enc(c.next);
        boolean replies = key.startsWith("replies:");
        String path = replies
            ? "comments?part=snippet&maxResults=20&textFormat=plainText&parentId=" + Web.enc(key.substring(8))
            : "commentThreads?part=snippet&maxResults=20&order=relevance&textFormat=plainText&videoId=" + Web.enc(key.substring(6));
        Google.api(path + page, false, r -> {
            c.loading = false;
            if (!r.ok()) {
                if (r.body().contains("commentsDisabled")) {
                    c.disabled = true;
                } else {
                    c.error = r.error();
                }
            } else {
                for (JsonElement e : Web.arr(r.json(), "items")) {
                    JsonObject o = e.getAsJsonObject();
                    JsonObject top = replies ? o : Web.obj(Web.obj(o, "snippet"), "topLevelComment");
                    long count = replies ? 0L : Web.num(Web.obj(o, "snippet"), "totalReplyCount", 0L);
                    c.list.add(comment(top, count));
                }

                c.next = Web.str(r.json(), "nextPageToken", "");
                c.done = c.next.isEmpty();
            }
        });
    }

    private static Comment comment(JsonObject o, long replies) {
        JsonObject sn = Web.obj(o, "snippet");
        String text = Web.str(sn, "textOriginal", "");
        if (text.isEmpty()) {
            text = Web.str(sn, "textDisplay", "");
        }

        return new Comment(
            Web.str(o, "id", ""),
            Web.str(sn, "authorDisplayName", ""),
            Web.str(sn, "authorProfileImageUrl", ""),
            text,
            Web.num(sn, "likeCount", 0L),
            Web.str(sn, "publishedAt", ""),
            replies,
            Web.str(sn, "videoId", "")
        );
    }

    public static void comment(String videoId, String parentId, String text, Consumer<String> done) {
        JsonObject body = new JsonObject();
        JsonObject sn = new JsonObject();
        String path;
        if (parentId == null) {
            JsonObject top = new JsonObject();
            JsonObject topSn = new JsonObject();
            topSn.addProperty("textOriginal", text);
            top.add("snippet", topSn);
            sn.addProperty("videoId", videoId);
            sn.add("topLevelComment", top);
            path = "commentThreads?part=snippet";
        } else {
            sn.addProperty("parentId", parentId);
            sn.addProperty("textOriginal", text);
            path = "comments?part=snippet";
        }

        body.add("snippet", sn);
        Google.request("POST", path, body.toString(), r -> {
            if (!r.ok()) {
                done.accept(why(r));
            } else {
                JsonObject o = r.json();
                Comment mine = comment(parentId == null ? Web.obj(Web.obj(o, "snippet"), "topLevelComment") : o, 0L);
                if (mine.author().isEmpty()) {
                    mine = new Comment(mine.id(), Google.accountName(), "", text, 0L, Instant.now().toString(), 0L, videoId);
                }

                Comments list = comments.get(parentId == null ? "video:" + videoId : "replies:" + parentId);
                if (list != null) {
                    list.list.add(0, mine);
                }

                Info i = infos.get(videoId);
                if (i != null && i.comments() >= 0L && parentId == null) {
                    infos.put(videoId, new Info(i.likes(), i.comments() + 1L, i.live(), i.liveChatId(), i.watching()));
                }

                done.accept(null);
            }
        });
    }

    public static List<Playlist> playlists() {
        if (playlists == null && !playlistsLoading && Google.signedIn()) {
            playlistsLoading = true;
            playlistsError = "";
            Google.api(
                "playlists?part=snippet,contentDetails&mine=true&maxResults=50",
                true,
                r -> {
                    playlistsLoading = false;
                    if (!r.ok()) {
                        playlistsError = r.error();
                        playlists = List.of();
                    } else {
                        List<Playlist> out = new ArrayList<>();

                        for (JsonElement e : Web.arr(r.json(), "items")) {
                            JsonObject o = e.getAsJsonObject();
                            JsonObject sn = Web.obj(o, "snippet");
                            out.add(
                                new Playlist(
                                    Web.str(o, "id", ""),
                                    Web.str(sn, "title", ""),
                                    Web.num(Web.obj(o, "contentDetails"), "itemCount", 0L),
                                    BlockCast.thumbOf(sn)
                                )
                            );
                        }

                        playlists = out;
                    }
                }
            );
            return null;
        } else {
            return playlists;
        }
    }

    public static void forgetPlaylists() {
        playlists = null;
    }

    public static void addToPlaylist(String playlistId, String videoId, Consumer<String> done) {
        JsonObject body = new JsonObject();
        JsonObject sn = new JsonObject();
        JsonObject res = new JsonObject();
        res.addProperty("kind", "youtube#video");
        res.addProperty("videoId", videoId);
        sn.addProperty("playlistId", playlistId);
        sn.add("resourceId", res);
        body.add("snippet", sn);
        Google.request("POST", "playlistItems?part=snippet", body.toString(), r -> {
            if (r.ok()) {
                forgetPlaylists();
                BlockCast.forget("playlist:" + playlistId);
            }

            done.accept(r.ok() ? null : why(r));
        });
    }

    public static void newPlaylist(String title, String videoId, Consumer<String> done) {
        JsonObject body = new JsonObject();
        JsonObject sn = new JsonObject();
        JsonObject status = new JsonObject();
        sn.addProperty("title", title);
        status.addProperty("privacyStatus", "private");
        body.add("snippet", sn);
        body.add("status", status);
        Google.request("POST", "playlists?part=snippet,status", body.toString(), r -> {
            if (!r.ok()) {
                done.accept(why(r));
            } else {
                String id = Web.str(r.json(), "id", "");
                forgetPlaylists();
                if (videoId != null && !id.isEmpty()) {
                    addToPlaylist(id, videoId, done);
                } else {
                    done.accept(null);
                }
            }
        });
    }

    static String why(Web.Reply r) {
        String text = r.body();
        if (r.status() == 0) {
            return r.error();
        }

        if (!text.contains("insufficientPermissions") && !text.contains("ACCESS_TOKEN_SCOPE_INSUFFICIENT") && (r.status() != 403 || !text.contains("scope"))) {
            if (text.contains("commentsDisabled")) {
                return "Comments are turned off for this video";
            } else if (text.contains("quotaExceeded")) {
                return "YouTube's daily limit for this relay is used up - try tomorrow";
            } else {
                return r.status() == 401 ? "Sign in to Google again" : r.error();
            }
        } else {
            return "Google didn't give BlockCast permission for that";
        }
    }

    public static boolean needsCommentPermission(String why) {
        return why != null && why.startsWith("Google didn't give BlockCast permission");
    }

    private static Path file() {
        return Config.dataDir().resolve("blockcast.json");
    }

    private static Saved saved() {
        if (saved != null) {
            return saved;
        }

        saved = new Saved();

        try {
            Path f = file();
            if (Files.exists(f)) {
                Saved s = (Saved)GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Saved.class);
                if (s != null) {
                    if (s.history != null) {
                        saved.history = s.history;
                    }

                    if (s.later != null) {
                        saved.later = s.later;
                    }
                }
            }
        } catch (Exception e) {
            PhoneLink.LOG.warn("The Phone Mod: couldn't read blockcast.json", e);
        }

        saved.history.removeIf(v -> v == null || v.id() == null);
        saved.later.removeIf(v -> v == null || v.id() == null);
        return saved;
    }

    private static void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(saved()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            PhoneLink.LOG.warn("The Phone Mod: couldn't save blockcast.json", e);
        }
    }

    public static void bringIn(Path other) {
        try {
            Saved s = Files.isRegularFile(other) ? GSON.fromJson(Files.readString(other, StandardCharsets.UTF_8), Saved.class) : null;
            if (s != null) {
                addNew(saved().history, s.history, 200);
                addNew(saved().later, s.later, 500);
                save();
            }
        } catch (Exception e) {
            PhoneLink.LOG.warn("The Phone Mod: couldn't bring YouTube history over", e);
        }
    }

    private static void addNew(List<BlockCast.Video> to, List<BlockCast.Video> from, int most) {
        if (from != null) {
            for (BlockCast.Video v : from) {
                if (v != null && v.id() != null && to.size() < most && to.stream().noneMatch(o -> o.id().equals(v.id()))) {
                    to.add(v);
                }
            }
        }
    }

    public static List<BlockCast.Video> history() {
        return saved().history;
    }

    public static List<BlockCast.Video> later() {
        return saved().later;
    }

    public static void watched(BlockCast.Video v) {
        if (v != null && !v.id().isEmpty()) {
            List<BlockCast.Video> h = saved().history;
            h.removeIf(o -> o.id().equals(v.id()));
            h.add(0, v);

            while (h.size() > 200) {
                h.remove(h.size() - 1);
            }

            save();
        }
    }

    public static boolean inLater(String id) {
        for (BlockCast.Video v : saved().later) {
            if (v.id().equals(id)) {
                return true;
            }
        }

        return false;
    }

    public static boolean toggleLater(BlockCast.Video v) {
        List<BlockCast.Video> l = saved().later;
        boolean had = l.removeIf(o -> o.id().equals(v.id()));
        if (!had) {
            l.add(0, v);
        }

        save();
        return !had;
    }

    public static void clearHistory() {
        saved().history.clear();
        save();
    }

    public static void debugReset() {
        infos.clear();
        infoLoading.clear();
        ratings.clear();
        subs.clear();
        subsLoading.clear();
        channels.clear();
        channelLoading.clear();
        comments.clear();
        playlists = null;
        playlistsLoading = false;
        saved = new Saved();
    }

    public record ChannelInfo(String title, String thumb, long subscribers, long videos, String description) {
    }

    public record Comment(String id, String author, String authorThumb, String text, long likes, String published, long replies, String videoId) {
    }

    public static final class Comments {
        public final List<Comment> list = new ArrayList<>();
        public boolean loading;
        public boolean disabled;
        public String error = "";
        String next = "";
        boolean done;

        public boolean more() {
            return !this.done && !this.next.isEmpty();
        }
    }

    public record Info(long likes, long comments, boolean live, String liveChatId, long watching) {
    }

    public record Playlist(String id, String title, long count, String thumb) {
    }

    private static final class Saved {
        List<BlockCast.Video> history = new ArrayList<>();
        List<BlockCast.Video> later = new ArrayList<>();
    }
}
