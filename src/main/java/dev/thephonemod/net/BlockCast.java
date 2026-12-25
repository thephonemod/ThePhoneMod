package dev.thephonemod.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.thephonemod.media.Images;
import dev.thephonemod.stream.Twitch;
import java.awt.image.BufferedImage;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.Map.Entry;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

public final class BlockCast {
    private static final List<Tab> TABS = List.of(
        new Tab("subsfeed", "Subscriptions", "", true),
        new Tab("shorts", "Shorts", "", false),
        new Tab("live", "Live", "", false),
        new Tab("library", "Library", "", false),
        new Tab("trending", "Trending", "", false),
        new Tab("music", "Music", "10", false),
        new Tab("gaming", "Gaming", "20", false),
        new Tab("sports", "Sports", "17", false),
        new Tab("news", "News", "25", false),
        new Tab("movies", "Film", "1", false),
        new Tab("comedy", "Comedy", "23", false),
        new Tab("learning", "Learning", "27", false),
        new Tab("science", "Science & Tech", "28", false)
    );
    private static final List<Tab> TWITCH_TABS = List.of(
        new Tab("twitchfollow", "Following", "", true),
        new Tab("twitchtop", "Top live", "", false),
        new Tab("twitchgames", "Categories", "", false)
    );
    private static final Map<String, Feed> feeds = new LinkedHashMap<String, Feed>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Entry<String, Feed> e) {
            return this.size() > 24;
        }
    };
    private static final long STALE = 600000L;
    private static final String VIDEO_PARTS = "part=snippet,statistics,contentDetails";
    private static final String HELIX = "https://api.twitch.tv/helix/";
    private static String helixBase = "https://api.twitch.tv/helix/";
    private static final Map<String, Images.LiveTexture> thumbs = new LinkedHashMap<String, Images.LiveTexture>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Entry<String, Images.LiveTexture> e) {
            if (this.size() <= 60) {
                return false;
            }

            e.getValue().clear();
            return true;
        }
    };
    private static final Set<String> fetching = new HashSet<>();
    private static final Set<String> failed = new HashSet<>();
    private static int nextThumb;

    private BlockCast() {
    }

    public static List<Tab> tabs() {
        List<Tab> out = new ArrayList<>();

        for (Tab t : TABS) {
            if (!t.account() || Google.signedIn()) {
                out.add(t);
            }
        }

        return out;
    }

    public static List<Tab> twitchTabs() {
        List<Tab> out = new ArrayList<>();

        for (Tab t : TWITCH_TABS) {
            if (!t.account() || Twitch.signedIn()) {
                out.add(t);
            }
        }

        return out;
    }

    public static boolean isTwitchFeed(String key) {
        return key.startsWith("twitch");
    }

    private static String region() {
        String c = Locale.getDefault().getCountry();
        return c.matches("[A-Z]{2}") ? c : "US";
    }

    public static Feed feed(String key) {
        Feed f = feeds.get(key);
        if (f == null || !f.loading && System.currentTimeMillis() - f.loadedAt > 600000L && f.error.isEmpty()) {
            f = new Feed();
            feeds.put(key, f);
            load(key, f);
        }

        return f;
    }

    public static void debugFeed(String key, List<Video> videos) {
        Feed f = new Feed();
        f.videos.addAll(videos);
        f.loadedAt = System.currentTimeMillis();
        f.done = true;
        feeds.put(key, f);
    }

    public static void forget(String key) {
        feeds.remove(key);
    }

    public static void reload(String key) {
        feeds.remove(key);
        feed(key);
    }

    public static void loadMore(String key) {
        Feed f = feeds.get(key);
        if (f != null && !f.loading && f.more()) {
            load(key, f);
        }
    }

    private static void load(String key, Feed f) {
        f.loading = true;
        String page = f.next.isEmpty() ? "" : "&pageToken=" + Web.enc(f.next);
        if (isTwitchFeed(key)) {
            twitch(key, f);
        } else if (key.equals("history") || key.equals("later")) {
            f.videos.addAll(key.equals("history") ? YouTube.history() : YouTube.later());
            finish(f, "");
        } else if (key.equals("live")) {
            Google.api(
                "search?part=snippet&type=video&eventType=live&order=viewCount&safeSearch=moderate&maxResults=20&regionCode="
                    + region()
                    + "&relevanceLanguage="
                    + Locale.getDefault().getLanguage()
                    + page,
                false,
                r -> withIds(f, r)
            );
        } else if (!key.equals("shorts") && !key.startsWith("shorts:")) {
            if (key.startsWith("chsearch:")) {
                Google.api("search?part=snippet&type=channel&safeSearch=moderate&maxResults=20&q=" + Web.enc(key.substring(9)) + page, false, r -> {
                    if (!r.ok()) {
                        fail(f, r);
                    } else {
                        for (JsonElement e : Web.arr(r.json(), "items")) {
                            JsonObject sn = Web.obj(e.getAsJsonObject(), "snippet");
                            String id = Web.str(Web.obj(e.getAsJsonObject(), "id"), "channelId", Web.str(sn, "channelId", ""));
                            if (!id.isEmpty()) {
                                f.channels.add(new Channel(id, Web.str(sn, "title", ""), thumbUrl(sn)));
                            }
                        }

                        finish(f, Web.str(r.json(), "nextPageToken", ""));
                    }
                });
            } else if (key.startsWith("playlist:")) {
                String list = key.substring(9);
                Google.api(
                    "playlistItems?part=contentDetails&maxResults=20&playlistId=" + Web.enc(list) + page,
                    list.startsWith("LL") || !list.startsWith("PL"),
                    r -> {
                        if (!r.ok()) {
                            fail(f, r);
                        } else {
                            List<String> ids = new ArrayList<>();

                            for (JsonElement e : Web.arr(r.json(), "items")) {
                                ids.add(Web.str(Web.obj(e.getAsJsonObject(), "contentDetails"), "videoId", ""));
                            }

                            details(f, ids, Web.str(r.json(), "nextPageToken", ""));
                        }
                    }
                );
            } else if (key.equals("subsfeed")) {
                subsFeed(f);
            } else if (key.startsWith("search:")) {
                String q = key.substring(7);
                Google.api("search?part=snippet&type=video&safeSearch=moderate&maxResults=20&q=" + Web.enc(q) + page, false, r -> withIds(f, r));
            } else if (key.startsWith("channel:")) {
                String id = key.substring(8);
                if (f.next.isEmpty() && f.videos.isEmpty()) {
                    Google.api(
                        "channels?part=contentDetails&id=" + Web.enc(id),
                        false,
                        r -> {
                            if (!r.ok()) {
                                fail(f, r);
                            } else {
                                JsonArray items = Web.arr(r.json(), "items");
                                String uploads = items.isEmpty()
                                    ? ""
                                    : Web.str(Web.obj(Web.obj(items.get(0).getAsJsonObject(), "contentDetails"), "relatedPlaylists"), "uploads", "");
                                if (uploads.isEmpty()) {
                                    f.loading = false;
                                    f.error = "This channel has no videos";
                                } else {
                                    f.next = "uploads:" + uploads;
                                    f.loading = false;
                                    load(key, f);
                                }
                            }
                        }
                    );
                    return;
                }

                String uploads = f.next.startsWith("uploads:") ? f.next.substring(8) : f.next.substring(0, f.next.indexOf('|'));
                String token = f.next.startsWith("uploads:") ? "" : f.next.substring(f.next.indexOf('|') + 1);
                Google.api(
                    "playlistItems?part=contentDetails&maxResults=20&playlistId=" + Web.enc(uploads) + (token.isEmpty() ? "" : "&pageToken=" + Web.enc(token)),
                    false,
                    r -> {
                        if (!r.ok()) {
                            fail(f, r);
                        } else {
                            String nextToken = Web.str(r.json(), "nextPageToken", "");
                            List<String> ids = new ArrayList<>();

                            for (JsonElement e : Web.arr(r.json(), "items")) {
                                ids.add(Web.str(Web.obj(e.getAsJsonObject(), "contentDetails"), "videoId", ""));
                            }

                            details(f, ids, nextToken.isEmpty() ? "" : uploads + "|" + nextToken);
                        }
                    }
                );
            } else if (key.equals("subs")) {
                Google.api("subscriptions?part=snippet&mine=true&order=alphabetical&maxResults=50" + page, true, r -> {
                    if (!r.ok()) {
                        fail(f, r);
                    } else {
                        for (JsonElement e : Web.arr(r.json(), "items")) {
                            JsonObject sn = Web.obj(e.getAsJsonObject(), "snippet");
                            String id = Web.str(Web.obj(sn, "resourceId"), "channelId", "");
                            if (!id.isEmpty()) {
                                f.channels.add(new Channel(id, Web.str(sn, "title", ""), thumbUrl(sn)));
                            }
                        }

                        finish(f, Web.str(r.json(), "nextPageToken", ""));
                    }
                });
            } else if (key.equals("liked")) {
                Google.api("videos?part=snippet,statistics,contentDetails&myRating=like&maxResults=20" + page, true, r -> addVideos(f, r));
            } else {
                Tab tab = null;

                for (Tab t : TABS) {
                    if (t.key().equals(key)) {
                        tab = t;
                    }
                }

                String cat = tab != null && !tab.category().isEmpty() ? "&videoCategoryId=" + tab.category() : "";
                Google.api("videos?part=snippet,statistics,contentDetails&chart=mostPopular&maxResults=20&regionCode=" + region() + cat + page, false, r -> {
                    if (r.status() != 404 && (!r.ok() || !Web.arr(r.json(), "items").isEmpty() || !f.videos.isEmpty())) {
                        addVideos(f, r);
                    } else {
                        f.loading = false;
                        f.error = "Nothing popular here in your region right now";
                        f.done = true;
                    }
                });
            }
        } else {
            String channel = key.startsWith("shorts:") ? "&channelId=" + Web.enc(key.substring(7)) : "&regionCode=" + region();
            Google.api(
                "search?part=snippet&type=video&videoDuration=short&safeSearch=moderate&maxResults=20&order="
                    + (key.startsWith("shorts:") ? "date" : "viewCount")
                    + "&q="
                    + Web.enc("#shorts")
                    + channel
                    + (
                        key.startsWith("shorts:")
                            ? ""
                            : "&publishedAfter=" + Web.enc(Instant.now().minus(Duration.ofDays(14L)).toString().replaceAll("\\.\\d+Z$", "Z"))
                    )
                    + page,
                false,
                r -> withIds(f, r)
            );
        }
    }

    private static void subsFeed(Feed f) {
        Google.api("subscriptions?part=snippet&mine=true&order=relevance&maxResults=25", true, r -> {
            if (!r.ok()) {
                fail(f, r);
            } else {
                List<String> uploads = new ArrayList<>();

                for (JsonElement e : Web.arr(r.json(), "items")) {
                    JsonObject sn = Web.obj(e.getAsJsonObject(), "snippet");
                    String id = Web.str(Web.obj(sn, "resourceId"), "channelId", "");
                    if (id.startsWith("UC")) {
                        uploads.add("UU" + id.substring(2));
                        f.channels.add(new Channel(id, Web.str(sn, "title", ""), thumbUrl(sn)));
                    }
                }

                if (uploads.isEmpty()) {
                    finish(f, "");
                } else {
                    List<String> ids = new ArrayList<>();
                    int[] left = new int[]{uploads.size()};

                    for (String list : uploads) {
                        Google.api("playlistItems?part=contentDetails&maxResults=4&playlistId=" + Web.enc(list), false, pr -> {
                            if (pr.ok()) {
                                for (JsonElement e : Web.arr(pr.json(), "items")) {
                                    ids.add(Web.str(Web.obj(e.getAsJsonObject(), "contentDetails"), "videoId", ""));
                                }
                            }

                            if (--left[0] <= 0) {
                                ids.removeIf(String::isEmpty);
                                List<List<String>> chunks = new ArrayList<>();

                                for (int i = 0; i < ids.size(); i += 50) {
                                    chunks.add(new ArrayList<>(ids.subList(i, Math.min(ids.size(), i + 50))));
                                }

                                if (chunks.isEmpty()) {
                                    finish(f, "");
                                } else {
                                    int[] chunksLeft = new int[]{chunks.size()};
                                    List<Video> all = new ArrayList<>();

                                    for (List<String> chunk : chunks) {
                                        Google.api("videos?part=snippet,statistics,contentDetails&id=" + String.join(",", chunk), false, vr -> {
                                            if (vr.ok()) {
                                                for (JsonElement e : Web.arr(vr.json(), "items")) {
                                                    all.add(video(e.getAsJsonObject()));
                                                }
                                            }

                                            if (--chunksLeft[0] <= 0) {
                                                all.sort((a, b) -> b.published().compareTo(a.published()));
                                                f.videos.addAll(all);
                                                finish(f, "");
                                            }
                                        });
                                    }
                                }
                            }
                        });
                    }
                }
            }
        });
    }

    public static boolean isTwitch(String id) {
        return id.startsWith("twitch:");
    }

    public static void debugHelix(String base) {
        helixBase = base == null ? "https://api.twitch.tv/helix/" : base;
        feeds.keySet().removeIf(BlockCast::isTwitchFeed);
    }

    private static void helix(String path, Consumer<Web.Reply> done) {
        String token = Accounts.get("twitch.token");
        if (!token.isEmpty() && !Google.twitchClientId.isEmpty()) {
            Web.get(helixBase + path, Map.of("Client-Id", Google.twitchClientId, "Authorization", "Bearer " + token), done);
        } else {
            done.accept(new Web.Reply(0, Google.twitchClientId.isEmpty() ? "Twitch isn't set up on this relay" : "Connect Twitch to see who's live"));
        }
    }

    private static String cursor(Web.Reply r) {
        JsonObject p = r.json() != null && r.json().has("pagination") && r.json().get("pagination").isJsonObject()
            ? r.json().getAsJsonObject("pagination")
            : null;
        return p == null ? "" : Web.str(p, "cursor", "");
    }

    private static String boxArt(String url) {
        return url.replace("{width}", "144").replace("{height}", "192").replaceAll("-\\d+x\\d+\\.jpg$", "-144x192.jpg");
    }

    private static void twitch(String key, Feed f) {
        String after = f.next.isEmpty() ? "" : "&after=" + Web.enc(f.next);
        if (key.startsWith("twitchsearch:") || key.startsWith("twitchchsearch:")) {
            boolean live = key.startsWith("twitchsearch:");
            helix(
                "search/channels?live_only=" + live + "&first=20&query=" + Web.enc(key.substring(key.indexOf(':') + 1)) + after,
                r -> {
                    if (!r.ok()) {
                        fail(f, r);
                    } else {
                        for (JsonElement e : Web.arr(r.json(), "data")) {
                            JsonObject o = e.getAsJsonObject();
                            boolean on = !o.has("is_live") || o.get("is_live").getAsBoolean();
                            String thumb = Web.str(o, "thumbnail_url", "").replace("{width}", "320").replace("{height}", "180");
                            f.videos
                                .add(
                                    new Video(
                                        "twitch:" + Web.str(o, "broadcaster_login", ""),
                                        Web.str(o, "title", ""),
                                        Web.str(o, "display_name", ""),
                                        "",
                                        Web.str(o, "started_at", ""),
                                        thumb,
                                        -1L,
                                        on ? "LIVE" : "",
                                        Web.str(o, "game_name", "")
                                    )
                                );
                        }

                        finish(f, cursor(r));
                    }
                }
            );
        } else if (key.equals("twitchgames") || key.startsWith("twitchcatsearch:")) {
            String path = key.equals("twitchgames") ? "games/top?first=30" : "search/categories?first=30&query=" + Web.enc(key.substring(16));
            helix(path + after, r -> {
                if (!r.ok()) {
                    fail(f, r);
                } else {
                    for (JsonElement e : Web.arr(r.json(), "data")) {
                        JsonObject o = e.getAsJsonObject();
                        f.channels.add(new Channel(Web.str(o, "id", ""), Web.str(o, "name", ""), boxArt(Web.str(o, "box_art_url", ""))));
                    }

                    finish(f, cursor(r));
                }
            });
        } else if (!key.equals("twitchtop") && !key.startsWith("twitchgame:")) {
            String me = Accounts.get("twitch.userId");
            if (!key.equals("twitchfollow")) {
                Consumer<Boolean> top = followedOk -> helix("streams?first=20", r -> {
                    if (!r.ok()) {
                        if (f.videos.isEmpty()) {
                            fail(f, r);
                        } else {
                            finish(f, "");
                        }
                    } else {
                        addStreams(f, r);
                        finish(f, "");
                    }
                });
                if (me.isEmpty()) {
                    top.accept(false);
                } else {
                    helix("streams/followed?first=20&user_id=" + Web.enc(me), r -> {
                        if (r.ok()) {
                            addStreams(f, r);
                        }

                        top.accept(r.ok());
                    });
                }
            } else if (me.isEmpty()) {
                fail(f, new Web.Reply(0, "Connect Twitch to see the channels you follow"));
            } else {
                helix("streams/followed?first=20&user_id=" + Web.enc(me) + after, r -> {
                    if (!r.ok()) {
                        fail(f, r);
                    } else {
                        addStreams(f, r);
                        finish(f, cursor(r));
                    }
                });
            }
        } else {
            String game = key.startsWith("twitchgame:") ? "&game_id=" + Web.enc(key.substring(11).replaceFirst(":.*", "")) : "";
            helix("streams?first=20" + game + after, r -> {
                if (!r.ok()) {
                    fail(f, r);
                } else {
                    addStreams(f, r);
                    finish(f, cursor(r));
                }
            });
        }
    }

    private static void addStreams(Feed f, Web.Reply r) {
        for (JsonElement e : Web.arr(r.json(), "data")) {
            JsonObject o = e.getAsJsonObject();
            String id = "twitch:" + Web.str(o, "user_login", "");
            boolean dup = false;

            for (Video v : f.videos) {
                dup |= v.id().equals(id);
            }

            if (!dup) {
                String thumb = Web.str(o, "thumbnail_url", "").replace("{width}", "320").replace("{height}", "180");
                f.videos
                    .add(
                        new Video(
                            id,
                            Web.str(o, "title", ""),
                            Web.str(o, "user_name", ""),
                            "",
                            Web.str(o, "started_at", ""),
                            thumb,
                            Web.num(o, "viewer_count", -1L),
                            "LIVE",
                            Web.str(o, "game_name", "")
                        )
                    );
            }
        }
    }

    private static void fail(Feed f, Web.Reply r) {
        f.loading = false;
        f.error = r.error();
    }

    private static void finish(Feed f, String next) {
        f.next = next;
        f.done = next.isEmpty();
        f.loading = false;
        f.loadedAt = System.currentTimeMillis();
        f.error = "";
    }

    private static void addVideos(Feed f, Web.Reply r) {
        if (!r.ok()) {
            fail(f, r);
        } else {
            for (JsonElement e : Web.arr(r.json(), "items")) {
                f.videos.add(video(e.getAsJsonObject()));
            }

            finish(f, Web.str(r.json(), "nextPageToken", ""));
        }
    }

    private static void withIds(Feed f, Web.Reply r) {
        if (!r.ok()) {
            fail(f, r);
        } else {
            List<String> ids = new ArrayList<>();

            for (JsonElement e : Web.arr(r.json(), "items")) {
                String id = Web.str(Web.obj(e.getAsJsonObject(), "id"), "videoId", "");
                if (!id.isEmpty()) {
                    ids.add(id);
                }
            }

            details(f, ids, Web.str(r.json(), "nextPageToken", ""));
        }
    }

    private static void details(Feed f, List<String> ids, String next) {
        ids.removeIf(String::isEmpty);
        if (ids.isEmpty()) {
            finish(f, "");
        } else {
            StringJoiner j = new StringJoiner(",");
            ids.forEach(j::add);
            Google.api("videos?part=snippet,statistics,contentDetails&id=" + j, false, r -> {
                if (!r.ok()) {
                    fail(f, r);
                } else {
                    Map<String, Video> byId = new LinkedHashMap<>();

                    for (JsonElement e : Web.arr(r.json(), "items")) {
                        Video v = video(e.getAsJsonObject());
                        byId.put(v.id(), v);
                    }

                    for (String id : ids) {
                        if (byId.containsKey(id)) {
                            f.videos.add(byId.get(id));
                        }
                    }

                    finish(f, next);
                }
            });
        }
    }

    private static Video video(JsonObject o) {
        JsonObject sn = Web.obj(o, "snippet");
        String live = Web.str(sn, "liveBroadcastContent", "");
        String id = o.get("id") != null && o.get("id").isJsonPrimitive() ? o.get("id").getAsString() : "";
        return new Video(
            id,
            Web.str(sn, "title", ""),
            Web.str(sn, "channelTitle", ""),
            Web.str(sn, "channelId", ""),
            Web.str(sn, "publishedAt", ""),
            thumbUrl(sn),
            Web.num(Web.obj(o, "statistics"), "viewCount", -1L),
            live.equals("live") ? "LIVE" : (live.equals("upcoming") ? "SOON" : duration(Web.str(Web.obj(o, "contentDetails"), "duration", ""))),
            Web.str(sn, "description", "")
        );
    }

    public static String thumbOf(JsonObject snippet) {
        return thumbUrl(snippet);
    }

    private static String thumbUrl(JsonObject snippet) {
        JsonObject th = Web.obj(snippet, "thumbnails");

        for (String size : new String[]{"medium", "high", "default"}) {
            String u = Web.str(Web.obj(th, size), "url", "");
            if (!u.isEmpty()) {
                return u;
            }
        }

        return "";
    }

    static String duration(String iso) {
        try {
            if (!iso.isEmpty() && !iso.equals("P0D")) {
                long s = Duration.parse(iso).getSeconds();
                return s >= 3600L ? String.format("%d:%02d:%02d", s / 3600L, s / 60L % 60L, s % 60L) : String.format("%d:%02d", s / 60L, s % 60L);
            } else {
                return "";
            }
        } catch (RuntimeException e) {
            return "";
        }
    }

    public static String views(long n) {
        if (n < 0L) {
            return "";
        } else if (n < 1000L) {
            return n + (n == 1L ? " view" : " views");
        } else if (n < 1000000L) {
            return trim(n / 1000.0) + "K views";
        } else {
            return n < 1000000000L ? trim(n / 1000000.0) + "M views" : trim(n / 1.0E9) + "B views";
        }
    }

    private static String trim(double v) {
        return v >= 10.0 ? String.valueOf((long)v) : String.format(Locale.ROOT, "%.1f", v).replace(".0", "");
    }

    public static String age(String published) {
        try {
            long s = Math.max(0L, (System.currentTimeMillis() - Instant.parse(published).toEpochMilli()) / 1000L);
            if (s < 3600L) {
                return Math.max(1L, s / 60L) + " min ago";
            } else if (s < 86400L) {
                return s / 3600L + (s / 3600L == 1L ? " hour ago" : " hours ago");
            } else if (s < 2592000L) {
                return s / 86400L + (s / 86400L == 1L ? " day ago" : " days ago");
            } else {
                return s < 31536000L
                    ? s / 2592000L + (s / 2592000L == 1L ? " month ago" : " months ago")
                    : s / 31536000L + (s / 31536000L == 1L ? " year ago" : " years ago");
            }
        } catch (RuntimeException e) {
            return "";
        }
    }

    public static String watchUrl(String id) {
        return isTwitch(id) ? "https://www.twitch.tv/" + id.substring(7) : "https://www.youtube.com/watch?v=" + id;
    }

    public static Images.LiveTexture thumb(String url) {
        if (!url.isEmpty() && url.startsWith("https://")) {
            Images.LiveTexture t = thumbs.get(url);
            if (t != null) {
                return t.hasImage() ? t : null;
            } else if (!fetching.contains(url) && !failed.contains(url) && fetching.size() <= 6) {
                fetching.add(url);
                Images.LiveTexture tex = new Images.LiveTexture("thephonemod/thumb_" + nextThumb++, true);
                Web.bytes(url, 1048576, data -> {
                    BufferedImage img = null;

                    try {
                        if (data != null) {
                            img = Images.scaleToFit(Images.decode(data), 320, 180);
                        }
                    } catch (Exception ignored) {
                    }

                    BufferedImage done = img;
                    if (done != null) {
                        tex.set(done);
                    }

                    Minecraft.getInstance().execute(() -> {
                        fetching.remove(url);
                        if (done != null) {
                            thumbs.put(url, tex);
                        } else {
                            failed.add(url);
                        }
                    });
                });
                return null;
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    public record Channel(String id, String title, String thumb) {
    }

    public static final class Feed {
        public final List<Video> videos = new ArrayList<>();
        public final List<Channel> channels = new ArrayList<>();
        public boolean loading;
        public String error = "";
        String next = "";
        long loadedAt;
        boolean done;

        public boolean more() {
            return !this.done && !this.next.isEmpty();
        }
    }

    public record Tab(String key, String label, String category, boolean account) {
    }

    public record Video(
        String id, String title, String channel, String channelId, String published, String thumb, long views, String duration, String description
    ) {
    }
}
