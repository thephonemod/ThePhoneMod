package dev.thephonemod.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.thephonemod.ThePhoneMod;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

public final class Tube {
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(8))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build();
    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36";
    private static final ExecutorService THREADS = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "The Phone Mod YouTube");
        t.setDaemon(true);
        return t;
    });
    private static final int MAX_VIDEOS = 40;
    private static final long FRESH = 600_000L;
    private static final Map<String, Feed> feeds = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Feed> e) {
            return this.size() > 24;
        }
    };

    private Tube() {
    }

    public record Channel(String id, String name, String handle, String subs, String avatar) {
    }

    public static final class Feed {
        public volatile List<BlockCast.Video> videos = List.of();
        public volatile List<Channel> channels = List.of();
        public volatile boolean loading = true;
        public volatile boolean failed;
        long at = System.currentTimeMillis();
    }

    // search:words, shorts:words, or ch:ID:videos / ch:ID:shorts / ch:ID:streams. Loads in the background
    public static Feed feed(String key) {
        Feed f = feeds.get(key);
        if (f == null || !f.loading && System.currentTimeMillis() - f.at > FRESH) {
            f = load(key);
        }

        return f;
    }

    public static Feed reload(String key) {
        return load(key);
    }

    private static Feed load(String key) {
        Feed f = new Feed();
        feeds.put(key, f);
        THREADS.execute(() -> {
            List<BlockCast.Video> videos = new ArrayList<>();
            List<Channel> channels = new ArrayList<>();
            boolean ok;
            try {
                ok = fetch(key, videos, channels);
            } catch (Exception e) {
                ThePhoneMod.LOG.info("The Phone Mod: YouTube didn't answer ({})", e.toString());
                ok = false;
            }

            boolean good = ok;
            Minecraft.getInstance().execute(() -> {
                f.videos = List.copyOf(videos);
                f.channels = List.copyOf(channels);
                f.failed = !good;
                f.loading = false;
                f.at = System.currentTimeMillis();
            });
        });
        return f;
    }

    private static boolean fetch(String key, List<BlockCast.Video> videos, List<Channel> channels) throws Exception {
        if (key.startsWith("ch:")) {
            String[] p = key.split(":", 3);
            return p.length == 3 && channelTab(p[1], p[2], videos);
        }

        boolean shorts = key.startsWith("shorts:");
        String q = key.substring(key.indexOf(':') + 1);
        JsonElement root = initialData(get("https://www.youtube.com/results?hl=en&search_query=" + enc(shorts ? q + " #shorts" : q)));
        if (root == null) {
            return false;
        }

        if (!shorts) {
            collect(root, videos, channels, "", "", null);
            return true;
        }

        List<BlockCast.Video> plain = new ArrayList<>();
        collect(root, plain, new ArrayList<>(), "", "", videos);
        for (BlockCast.Video v : plain) {
            if (videos.size() < MAX_VIDEOS && v.duration().matches("0:[0-5]\\d|1:00") && videos.stream().noneMatch(s -> s.id().equals(v.id()))) {
                videos.add(v);
            }
        }

        return true;
    }

    private static boolean channelTab(String id, String tab, List<BlockCast.Video> out) throws Exception {
        if (!id.matches("UC[A-Za-z0-9_-]{20,24}") || !tab.matches("videos|shorts|streams")) {
            return true;
        }

        String html = get("https://www.youtube.com/channel/" + id + "/" + tab + "?hl=en");
        JsonElement root = initialData(html);
        if (root == null) {
            return false;
        }

        String name = "";
        int t = html.indexOf("\"pageHeaderViewModel\"");
        if (t >= 0) {
            int c = html.indexOf("\"content\":\"", t);
            if (c > 0 && c - t < 400) {
                name = html.substring(c + 11, html.indexOf('"', c + 11));
            }
        }

        List<BlockCast.Video> shorts = new ArrayList<>();
        List<BlockCast.Video> videos = new ArrayList<>();
        collect(root, videos, new ArrayList<>(), name, id, shorts);
        out.addAll(tab.equals("shorts") ? shorts : videos);
        return true;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String get(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(12))
            .header("User-Agent", UA)
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Cookie", "CONSENT=YES+cb; SOCS=CAI")
            .build();
        return HTTP.send(req, HttpResponse.BodyHandlers.ofString()).body();
    }

    private static JsonElement initialData(String html) {
        int i = html.indexOf("ytInitialData");
        if (i < 0) {
            return null;
        }

        int start = html.indexOf('{', i);
        int end = matchingBrace(html, start);
        return start < 0 || end < 0 ? null : JsonParser.parseString(html.substring(start, end + 1));
    }

    private static int matchingBrace(String s, int start) {
        if (start < 0) {
            return -1;
        }

        int depth = 0;
        boolean str = false;
        for (int i = start; i < s.length(); i++) {
            char c = s.charAt(i);
            if (str) {
                if (c == '\\') {
                    i++;
                } else if (c == '"') {
                    str = false;
                }
            } else if (c == '"') {
                str = true;
            } else if (c == '{') {
                depth++;
            } else if (c == '}' && --depth == 0) {
                return i;
            }
        }

        return -1;
    }

    private static void collect(JsonElement e, List<BlockCast.Video> out, List<Channel> channels, String owner, String ownerId, List<BlockCast.Video> shorts) {
        boolean full = out.size() >= MAX_VIDEOS;
        if (e == null || full && (shorts == null || shorts.size() >= MAX_VIDEOS)) {
            return;
        }

        if (e.isJsonArray()) {
            for (JsonElement c : e.getAsJsonArray()) {
                collect(c, out, channels, owner, ownerId, shorts);
            }
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("shortsLockupViewModel") || o.has("reelItemRenderer")) {
                if (shorts != null && shorts.size() < MAX_VIDEOS) {
                    BlockCast.Video s = o.has("shortsLockupViewModel")
                        ? shortLockup(o.getAsJsonObject("shortsLockupViewModel"), owner, ownerId)
                        : reel(o.getAsJsonObject("reelItemRenderer"), owner, ownerId);
                    if (s != null && shorts.stream().noneMatch(x -> x.id().equals(s.id()))) {
                        shorts.add(s);
                    }
                }

                return;
            }

            BlockCast.Video v = null;
            if (o.has("videoRenderer")) {
                v = video(o.getAsJsonObject("videoRenderer"));
            } else if (o.has("lockupViewModel")) {
                v = lockup(o.getAsJsonObject("lockupViewModel"), owner, ownerId);
            } else if (o.has("channelRenderer")) {
                Channel c = channel(o.getAsJsonObject("channelRenderer"));
                if (c != null && channels.size() < 3) {
                    channels.add(c);
                }
            } else {
                for (Map.Entry<String, JsonElement> en : o.entrySet()) {
                    collect(en.getValue(), out, channels, owner, ownerId, shorts);
                }
            }

            BlockCast.Video found = v;
            if (found != null && !full && out.stream().noneMatch(x -> x.id().equals(found.id()))) {
                out.add(found);
            }
        }
    }

    private static BlockCast.Video make(String id, String title, String channel, String channelId, String views, String when, String length) {
        return new BlockCast.Video(
            id, title, channel, channelId, instant(when), "https://i.ytimg.com/vi/" + id + "/mqdefault.jpg", number(views), length, ""
        );
    }

    private static final Pattern COUNT = Pattern.compile("([\\d.,]+)\\s*([KMB]?)");
    private static final Pattern WHEN = Pattern.compile("(\\d+)\\s*(second|minute|hour|day|week|month|year)");

    static long number(String s) {
        Matcher m = COUNT.matcher(s.toUpperCase(Locale.ROOT));
        if (!m.find()) {
            return -1L;
        }

        try {
            double n = Double.parseDouble(m.group(1).replace(",", ""));
            return Math.round(n * switch (m.group(2)) {
                case "K" -> 1e3;
                case "M" -> 1e6;
                case "B" -> 1e9;
                default -> 1.0;
            });
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    static String instant(String s) {
        Matcher m = WHEN.matcher(s.toLowerCase(Locale.ROOT));
        if (!m.find()) {
            return "";
        }

        long unit = switch (m.group(2)) {
            case "second" -> 1L;
            case "minute" -> 60L;
            case "hour" -> 3600L;
            case "day" -> 86400L;
            case "week" -> 604800L;
            case "month" -> 2592000L;
            default -> 31536000L;
        };
        return Instant.now().minusSeconds(Math.min(100L, Long.parseLong(m.group(1))) * unit + 30L).toString();
    }

    private static BlockCast.Video shortLockup(JsonObject r, String owner, String ownerId) {
        JsonObject we = find(r, "reelWatchEndpoint");
        String id = str(we, "videoId");
        if (!id.matches("[A-Za-z0-9_-]{11}")) {
            return null;
        }

        JsonObject meta = find(r, "overlayMetadata");
        String title = str(find(meta, "primaryText"), "content");
        return make(id, title.isEmpty() ? "Short" : title, owner, ownerId, str(find(meta, "secondaryText"), "content"), "", "SHORT");
    }

    private static BlockCast.Video reel(JsonObject r, String owner, String ownerId) {
        String id = str(r, "videoId");
        if (!id.matches("[A-Za-z0-9_-]{11}")) {
            return null;
        }

        String title = text(r.get("headline"));
        return make(id, title.isEmpty() ? "Short" : title, owner, ownerId, text(r.get("viewCountText")), "", "SHORT");
    }

    private static BlockCast.Video video(JsonObject r) {
        String id = str(r, "videoId");
        String title = text(r.get("title"));
        if (id.isEmpty() || title.isEmpty()) {
            return null;
        }

        String length = text(r.get("lengthText"));
        if (length.isEmpty() && r.toString().contains("BADGE_STYLE_TYPE_LIVE_NOW")) {
            length = "LIVE";
        }

        return make(
            id, title, text(r.get("ownerText")), str(find(r.get("ownerText"), "browseEndpoint"), "browseId"), text(r.get("viewCountText")),
            text(r.get("publishedTimeText")), length
        );
    }

    private static BlockCast.Video lockup(JsonObject r, String owner, String ownerId) {
        if (!"LOCKUP_CONTENT_TYPE_VIDEO".equals(str(r, "contentType"))) {
            return null;
        }

        String id = str(r, "contentId");
        JsonObject meta = find(r, "lockupMetadataViewModel");
        String title = str(find(meta, "title"), "content");
        if (title.isEmpty() || !id.matches("[A-Za-z0-9_-]{11}")) {
            return null;
        }

        List<String> parts = new ArrayList<>();
        collectParts(meta, parts);
        String json = r.toString();
        String length = "";
        Matcher badge = Pattern.compile("\"text\":\"(\\d+(?::\\d\\d)+|LIVE)\"").matcher(json);
        if (badge.find()) {
            length = badge.group(1);
        }

        String views = "";
        String when = "";
        String channel = owner;
        for (String p : parts) {
            if (WHEN.matcher(p.toLowerCase(Locale.ROOT)).find() && p.contains("ago")) {
                when = p;
            } else if (p.matches("[\\d.,]+[KMB]?( views?| watching)?")) {
                views = p;
            } else if (channel.isEmpty()) {
                channel = p;
            }
        }

        String cid = ownerId;
        if (cid.isEmpty()) {
            Matcher m = Pattern.compile("\"browseId\":\"(UC[A-Za-z0-9_-]{20,24})\"").matcher(json);
            cid = m.find() ? m.group(1) : "";
        }

        return make(id, title, channel, cid, views, when, length);
    }

    private static void collectParts(JsonElement e, List<String> out) {
        if (e == null || out.size() >= 6) {
            return;
        }

        if (e.isJsonArray()) {
            for (JsonElement c : e.getAsJsonArray()) {
                collectParts(c, out);
            }
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("metadataParts") && o.get("metadataParts").isJsonArray()) {
                for (JsonElement p : o.getAsJsonArray("metadataParts")) {
                    String t = str(find(p, "text"), "content");
                    if (!t.isEmpty()) {
                        out.add(t);
                    }
                }

                return;
            }

            for (Map.Entry<String, JsonElement> en : o.entrySet()) {
                collectParts(en.getValue(), out);
            }
        }
    }

    private static Channel channel(JsonObject r) {
        String id = str(r, "channelId");
        String name = text(r.get("title"));
        if (id.isEmpty() || name.isEmpty()) {
            return null;
        }

        String a = text(r.get("videoCountText"));
        String b = text(r.get("subscriberCountText"));
        String subs = a.contains("subscriber") ? a : b.contains("subscriber") ? b : "";
        String handle = b.startsWith("@") ? b : a.startsWith("@") ? a : "";
        String avatar = "";
        JsonObject th = r.has("thumbnail") && r.get("thumbnail").isJsonObject() ? r.getAsJsonObject("thumbnail") : null;
        if (th != null && th.has("thumbnails")) {
            JsonArray arr = th.getAsJsonArray("thumbnails");
            if (!arr.isEmpty()) {
                avatar = str(arr.get(0).getAsJsonObject(), "url");
            }

            if (avatar.startsWith("//")) {
                avatar = "https:" + avatar;
            }
        }

        if (!avatar.matches("https://yt3\\.(ggpht|googleusercontent)\\.com/.*")) {
            avatar = "";
        }

        return new Channel(id, name, handle, subs, avatar);
    }

    private static JsonObject find(JsonElement e, String key) {
        if (e == null) {
            return null;
        }

        if (e.isJsonArray()) {
            for (JsonElement c : e.getAsJsonArray()) {
                JsonObject f = find(c, key);
                if (f != null) {
                    return f;
                }
            }
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has(key) && o.get(key).isJsonObject()) {
                return o.getAsJsonObject(key);
            }

            for (Map.Entry<String, JsonElement> en : o.entrySet()) {
                JsonObject f = find(en.getValue(), key);
                if (f != null) {
                    return f;
                }
            }
        }

        return null;
    }

    private static String str(JsonObject o, String k) {
        JsonElement e = o == null ? null : o.get(k);
        return e == null || !e.isJsonPrimitive() ? "" : e.getAsString();
    }

    private static String text(JsonElement e) {
        if (e == null || !e.isJsonObject()) {
            return "";
        }

        JsonObject o = e.getAsJsonObject();
        if (o.has("simpleText")) {
            return o.get("simpleText").getAsString();
        }

        StringBuilder b = new StringBuilder();
        if (o.has("runs")) {
            for (JsonElement r : o.getAsJsonArray("runs")) {
                if (r.isJsonObject()) {
                    b.append(str(r.getAsJsonObject(), "text"));
                }
            }
        }

        return b.toString();
    }
}
