package dev.thephonemod.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.thephonemod.Config;
import dev.thephonemod.media.WebView;
import dev.thephonemod.net.Google;
import dev.thephonemod.net.Web;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class Music {
    public static final List<Track> results = new ArrayList<>();
    public static String resultsTitle = "";
    public static String status = "";
    public static boolean loading;
    private static long ask;
    public static List<Track> queue = List.of();
    public static int queueAt;
    public static Filter filter = Filter.SONGS;
    public static final List<Entry> entries = new ArrayList<>();
    public static String lastQuery = "";
    public static Page page;
    private static final ArrayDeque<Page> pages = new ArrayDeque<>();
    private static List<String> sentIds = List.of();
    private static boolean queueEdited;
    private static String lastVid = "";
    private static double lastTime;
    private static boolean debugQueue;
    private static List<String> scQueue = List.of();
    private static int scAt;
    private static double scLastTime;
    private static final Set<String> SC_PAGES = Set.of(
        "likes", "tracks", "sets", "reposts", "albums", "popular-tracks", "followers", "following", "comments", "spotlight"
    );
    private static final Map<String, ScInfo> scInfos = new HashMap<>();
    private static final Set<String> scAsked = new HashSet<>();
    private static String scOembed = "https://soundcloud.com/oembed";
    private static Track offQueue;

    private Music() {
    }

    public static void search(String q) {
        search(q, filter);
    }

    public static void search(String q, Filter f) {
        long id = ++ask;
        filter = f;
        lastQuery = q;
        closeAllPages();
        MusicLibrary.searched("yt", q);
        loading = true;
        status = "";
        results.clear();
        entries.clear();

        String what = switch (f) {
            case SONGS -> "Songs";
            case ALBUMS -> "Albums";
            case ARTISTS -> "Artists";
            case PLAYLISTS -> "Playlists";
        };
        resultsTitle = what + " for \"" + q + "\"";

        String call = switch (f) {
            case SONGS -> "search?part=snippet&type=video&videoCategoryId=10&safeSearch=moderate&maxResults=25&q=" + Web.enc(q);
            case ALBUMS -> "search?part=snippet&type=playlist&safeSearch=moderate&maxResults=25&q=" + Web.enc(q + " album");
            case ARTISTS -> "search?part=snippet&type=channel&safeSearch=moderate&maxResults=20&q=" + Web.enc(q);
            case PLAYLISTS -> "search?part=snippet&type=playlist&safeSearch=moderate&maxResults=25&q=" + Web.enc(q);
        };
        Google.api(
            call,
            false,
            r -> {
                if (id == ask) {
                    loading = false;
                    results.clear();
                    entries.clear();
                    if (!r.ok()) {
                        status = r.error();
                    } else {
                        List<Entry> albums = new ArrayList<>();
                        List<Entry> others = new ArrayList<>();

                        for (JsonElement e : Web.arr(r.json(), "items")) {
                            if (e.isJsonObject()) {
                                JsonObject o = e.getAsJsonObject();
                                JsonObject oid = Web.obj(o, "id");
                                JsonObject sn = Web.obj(o, "snippet");
                                switch (f) {
                                    case SONGS:
                                        String vid = Web.str(oid, "videoId", "");
                                        if (!vid.isEmpty()) {
                                            results.add(track(vid, sn));
                                        }
                                        break;
                                    case ARTISTS:
                                        String ch = Web.str(oid, "channelId", Web.str(sn, "channelId", ""));
                                        if (!ch.isEmpty()) {
                                            others.add(new Entry("artist", ch, artistName(Web.str(sn, "title", "")), "Artist", thumbOf(sn)));
                                        }
                                        break;
                                    default:
                                        String pl = Web.str(oid, "playlistId", "");
                                        if (!pl.isEmpty()) {
                                            boolean album = pl.startsWith("OLAK5uy_");
                                            String by = artistName(Web.str(sn, "channelTitle", ""));
                                            Entry en = new Entry(
                                                album ? "album" : "playlist",
                                                pl,
                                                unescape(Web.str(sn, "title", "")),
                                                (album ? "Album" : "Playlist") + (by.isEmpty() ? "" : " · " + by),
                                                thumbOf(sn)
                                            );
                                            (album ? albums : others).add(en);
                                        }
                                }
                            }
                        }

                        if (f == Filter.ALBUMS) {
                            entries.addAll(albums);
                        } else if (f == Filter.PLAYLISTS) {
                            others.addAll(0, albums);
                        }

                        entries.addAll(others);
                        if (results.isEmpty() && entries.isEmpty()) {
                            status = "Nothing found";
                        }
                    }
                }
            }
        );
    }

    public static void liked() {
        open(new Entry("ytliked", "LL", "Liked on YouTube", "Your liked music", ""));
    }

    public static void open(Entry e) {
        if (page != null) {
            pages.push(page);
        }

        Page p = new Page(e);
        page = p;
        p.loading = true;
        switch (e.kind()) {
            case "artist":
                Google.api(
                    "channels?part=snippet,contentDetails&id=" + Web.enc(e.id()),
                    false,
                    r -> {
                        if (!r.ok()) {
                            p.loading = false;
                            p.error = r.error();
                        } else {
                            JsonArray items = Web.arr(r.json(), "items");
                            String uploads = items.isEmpty()
                                ? ""
                                : Web.str(Web.obj(Web.obj(items.get(0).getAsJsonObject(), "contentDetails"), "relatedPlaylists"), "uploads", "");
                            if (uploads.isEmpty()) {
                                p.loading = false;
                                p.error = "No songs here";
                            } else {
                                p.playlist = uploads;
                                items(p);
                            }
                        }
                    }
                );
                Google.api(
                    "playlists?part=snippet,contentDetails&maxResults=25&channelId=" + Web.enc(e.id()),
                    false,
                    r -> {
                        if (r.ok()) {
                            List<Entry> albums = new ArrayList<>();
                            List<Entry> others = new ArrayList<>();

                            for (JsonElement el : Web.arr(r.json(), "items")) {
                                if (el.isJsonObject()) {
                                    JsonObject o = el.getAsJsonObject();
                                    JsonObject sn = Web.obj(o, "snippet");
                                    String id = Web.str(o, "id", "");
                                    if (!id.isEmpty()) {
                                        boolean album = id.startsWith("OLAK5uy_");
                                        long n = Web.num(Web.obj(o, "contentDetails"), "itemCount", -1L);
                                        (album ? albums : others)
                                            .add(
                                                new Entry(
                                                    album ? "album" : "playlist",
                                                    id,
                                                    unescape(Web.str(sn, "title", "")),
                                                    (album ? "Album" : "Playlist") + (n >= 0L ? " · " + n + " songs" : ""),
                                                    thumbOf(sn)
                                                )
                                            );
                                    }
                                }
                            }

                            p.lists.addAll(albums);
                            p.lists.addAll(others);
                        }
                    }
                );
                break;
            case "ytliked":
                liked(p);
                break;
            default:
                p.playlist = e.id();
                items(p);
        }
    }

    public static void closePage() {
        page = pages.isEmpty() ? null : pages.pop();
    }

    public static void closeAllPages() {
        pages.clear();
        page = null;
    }

    public static void loadMore() {
        Page p = page;
        if (p != null && !p.loading && p.more()) {
            p.loading = true;
            if (p.entry.kind().equals("ytliked")) {
                liked(p);
            } else {
                items(p);
            }
        }
    }

    private static void items(Page p) {
        String token = p.next.isEmpty() ? "" : "&pageToken=" + Web.enc(p.next);
        Google.api("playlistItems?part=snippet&maxResults=50&playlistId=" + Web.enc(p.playlist) + token, p.entry.kind().equals("mine"), r -> {
            p.loading = false;
            if (!r.ok()) {
                p.error = r.error();
                p.next = "";
            } else {
                for (JsonElement e : Web.arr(r.json(), "items")) {
                    if (e.isJsonObject()) {
                        JsonObject sn = Web.obj(e.getAsJsonObject(), "snippet");
                        String vid = Web.str(Web.obj(sn, "resourceId"), "videoId", "");
                        String title = Web.str(sn, "title", "");
                        if (!vid.isEmpty() && !title.equals("Deleted video") && !title.equals("Private video")) {
                            String by = artistName(Web.str(sn, "videoOwnerChannelTitle", Web.str(sn, "channelTitle", "")));
                            p.tracks.add(new Track(vid, unescape(title), by, thumbOf(sn)));
                        }
                    }
                }

                p.next = Web.str(r.json(), "nextPageToken", "");
                if (p.tracks.isEmpty() && p.next.isEmpty() && p.error.isEmpty()) {
                    p.error = "No songs here";
                }
            }
        });
    }

    private static void liked(Page p) {
        String token = p.next.isEmpty() ? "" : "&pageToken=" + Web.enc(p.next);
        Google.api("videos?part=snippet&myRating=like&maxResults=50" + token, true, r -> {
            p.loading = false;
            if (!r.ok()) {
                p.error = r.error();
                p.next = "";
            } else {
                for (JsonElement e : Web.arr(r.json(), "items")) {
                    JsonObject o = e.getAsJsonObject();
                    JsonObject sn = Web.obj(o, "snippet");
                    if ("10".equals(Web.str(sn, "categoryId", ""))) {
                        p.tracks.add(track(Web.str(o, "id", ""), sn));
                    }
                }

                p.next = Web.str(r.json(), "nextPageToken", "");
                if (p.tracks.isEmpty() && p.next.isEmpty()) {
                    p.error = "No liked music yet (like songs on YouTube to see them here)";
                }
            }
        });
    }

    private static String artistName(String channel) {
        return channel.replaceFirst(" - Topic$", "");
    }

    private static String thumbOf(JsonObject sn) {
        JsonObject th = Web.obj(sn, "thumbnails");
        return Web.str(Web.obj(th, "medium"), "url", Web.str(Web.obj(th, "high"), "url", Web.str(Web.obj(th, "default"), "url", "")));
    }

    private static Track track(String id, JsonObject sn) {
        JsonObject th = Web.obj(sn, "thumbnails");
        String thumb = Web.str(Web.obj(th, "medium"), "url", Web.str(Web.obj(th, "default"), "url", ""));
        String artist = Web.str(sn, "channelTitle", "").replaceFirst(" - Topic$", "");
        return new Track(id, unescape(Web.str(sn, "title", "")), artist, thumb);
    }

    private static String unescape(String s) {
        return s.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">");
    }

    public static void playYouTube(List<Track> list, int from) {
        if (!list.isEmpty()) {
            Spotify.pauseIfPlaying();
            queue = List.copyOf(list);
            offQueue = null;
            scQueue = List.of();
            queueAt = Math.max(0, Math.min(from, list.size() - 1));
            StringBuilder ids = new StringBuilder();
            List<String> sent = new ArrayList<>();

            for (int i = queueAt; i < list.size() && i < queueAt + 50; i++) {
                ids.append(i > queueAt ? "," : "").append(list.get(i).id());
                sent.add(list.get(i).id());
            }

            sentIds = sent;
            queueEdited = false;
            lastVid = "";
            lastTime = 0.0;
            WebView.play("music:" + ids);
        }
    }

    public static void shufflePlay(List<Track> list) {
        if (!list.isEmpty()) {
            List<Track> l = new ArrayList<>(list);
            Collections.shuffle(l);
            playYouTube(l, 0);
        }
    }

    private static void setQueue(List<Track> l) {
        queue = List.copyOf(l);
        queueEdited = true;
    }

    public static void playNext(Track t) {
        if (!queue.isEmpty() && (playingInBrowser() == Source.YOUTUBE || debugQueue)) {
            List<Track> l = new ArrayList<>(queue);
            l.add(Math.min(queueAt + 1, l.size()), t);
            setQueue(l);
        } else {
            playYouTube(List.of(t), 0);
        }
    }

    public static void addToQueue(List<Track> ts) {
        if (!ts.isEmpty()) {
            if (!queue.isEmpty() && (playingInBrowser() == Source.YOUTUBE || debugQueue)) {
                List<Track> l = new ArrayList<>(queue);
                l.addAll(ts);
                setQueue(l);
            } else {
                playYouTube(ts, 0);
            }
        }
    }

    public static void removeFromQueue(int i) {
        if (i > queueAt && i < queue.size()) {
            List<Track> l = new ArrayList<>(queue);
            l.remove(i);
            setQueue(l);
        }
    }

    public static void moveInQueue(int i, int by) {
        int to = i + by;
        if (i > queueAt && to > queueAt && i < queue.size() && to < queue.size()) {
            List<Track> l = new ArrayList<>(queue);
            l.add(to, l.remove(i));
            setQueue(l);
        }
    }

    public static void shuffleUpNext() {
        if (queueAt + 2 < queue.size()) {
            List<Track> l = new ArrayList<>(queue);
            List<Track> rest = new ArrayList<>(l.subList(queueAt + 1, l.size()));
            Collections.shuffle(rest);
            l = new ArrayList<>(l.subList(0, queueAt + 1));
            l.addAll(rest);
            setQueue(l);
        }
    }

    public static void clearUpNext() {
        if (queueAt + 1 < queue.size()) {
            setQueue(new ArrayList<>(queue.subList(0, queueAt + 1)));
        }
    }

    public static void debugSetQueue(List<Track> list, int at) {
        if (System.getProperty("thephonemod.selftest") != null) {
            debugQueue = list != null;
            queue = list == null ? List.of() : List.copyOf(list);
            queueAt = at;
            queueEdited = false;
            offQueue = null;
        }
    }

    static void tick() {
        scTick();
        if (playingInBrowser() == Source.YOUTUBE && !queue.isEmpty()) {
            WebView.Progress p = WebView.progress();
            if (p != null && !p.videoId().isEmpty()) {
                syncQueue();
                String vid = p.videoId();
                if (!vid.equals(lastVid)) {
                    String prev = lastVid;
                    lastVid = vid;
                    lastTime = p.time();
                    if (queueEdited && !prev.isEmpty() && !WebView.shuffle && sentIds.indexOf(vid) == sentIds.indexOf(prev) + 1) {
                        int pi = indexOf(prev);
                        if (pi >= 0 && pi + 1 < queue.size() && !queue.get(pi + 1).id().equals(vid)) {
                            playYouTube(queue, pi + 1);
                        }
                    }
                } else {
                    boolean lastSent = !sentIds.isEmpty() && sentIds.get(sentIds.size() - 1).equals(vid);
                    boolean ended = p.duration() > 0.0 && (p.paused() && p.time() >= p.duration() - 0.5 || lastTime > p.duration() - 2.0 && p.time() < 1.5);
                    lastTime = p.time();
                    if (lastSent && ended && WebView.repeat != 2) {
                        int at = indexOf(vid);
                        if (at >= 0 && at + 1 < queue.size()) {
                            playYouTube(queue, at + 1);
                        }
                    }
                }
            }
        }
    }

    private static int indexOf(String vid) {
        if (queueAt < queue.size() && queue.get(queueAt).id().equals(vid)) {
            return queueAt;
        }

        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i).id().equals(vid)) {
                return i;
            }
        }

        return -1;
    }

    public static String soundCloudUrl(String in) {
        String s = in.strip();
        if (s.matches("[A-Za-z0-9_-]{2,40}")) {
            return "https://soundcloud.com/" + s.toLowerCase(Locale.ROOT) + "/likes";
        }

        if (!s.startsWith("http")) {
            s = "https://" + s;
        }

        try {
            URI u = URI.create(s);
            String h = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            if (!h.equals("soundcloud.com") && !h.equals("www.soundcloud.com") && !h.equals("m.soundcloud.com") && !h.equals("on.soundcloud.com")) {
                return null;
            } else {
                return u.getPath() != null && u.getPath().length() >= 2 ? "https://soundcloud.com" + u.getPath() : null;
            }
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static void playSoundCloud(String url) {
        scQueue = List.of();
        playSoundCloudPage(url);
    }

    private static void playSoundCloudPage(String url) {
        Spotify.pauseIfPlaying();
        queue = List.of();
        debugQueue = false;
        WebView.play("sc:" + url);
        Config.musicRecentSc.remove(url);
        Config.musicRecentSc.add(0, url);

        while (Config.musicRecentSc.size() > 6) {
            Config.musicRecentSc.remove(Config.musicRecentSc.size() - 1);
        }

        Config.save();
    }

    public static void playSoundCloudList(List<String> urls, int from) {
        if (!urls.isEmpty()) {
            scQueue = List.copyOf(urls);
            scAt = Math.max(0, Math.min(from, urls.size() - 1));
            scLastTime = 0.0;
            playSoundCloudPage(scQueue.get(scAt));
        }
    }

    private static void scTick() {
        if (!scQueue.isEmpty() && playingInBrowser() == Source.SOUNDCLOUD) {
            String cur = WebView.current().substring(3);
            if (scAt < scQueue.size() && scQueue.get(scAt).equals(cur) && soundCloudSong(cur)) {
                WebView.Progress p = WebView.progress();
                if (p != null && !(p.duration() <= 0.0)) {
                    boolean ended = p.paused() && p.time() >= p.duration() - 0.6 || scLastTime > p.duration() - 2.0 && p.time() < 1.5;
                    scLastTime = p.time();
                    if (ended && scAt + 1 < scQueue.size()) {
                        scAt++;
                        scLastTime = 0.0;
                        playSoundCloudPage(scQueue.get(scAt));
                    }
                }
            }
        }
    }

    public static boolean soundCloudSong(String url) {
        String path = url.replaceFirst("^https://soundcloud.com/", "").replaceFirst("[?#].*$", "");
        String[] parts = path.split("/");
        return parts.length == 2 && !SC_PAGES.contains(parts[1]);
    }

    public static String soundCloudProfile(String url) {
        if (!url.startsWith("https://soundcloud.com/")) {
            return null;
        }

        String name = url.substring(23).split("[/?#]")[0];
        return !name.isEmpty() && !name.equals("discover") && !name.equals("search") ? "https://soundcloud.com/" + name : null;
    }

    public static boolean soundCloudIsProfile(String url) {
        String path = url.replaceFirst("^https://soundcloud.com/", "").replaceFirst("[?#].*$", "");
        String[] parts = path.split("/");
        return parts.length == 1 || parts.length == 2 && SC_PAGES.contains(parts[1]) && !parts[1].equals("sets");
    }

    public static String soundCloudSearchUrl(String q) {
        return "https://soundcloud.com/search?q=" + Web.enc(q.strip());
    }

    public static ScInfo soundCloudInfo(String url) {
        ScInfo i = scInfos.get(url);
        if (i == null && scAsked.add(url)) {
            Web.get(scOembed + "?format=json&url=" + Web.enc(url), Map.of("Accept", "application/json"), r -> {
                if (r.ok()) {
                    JsonObject j = r.json();
                    String author = Web.str(j, "author_name", "");
                    String title = Web.str(j, "title", "");
                    if (!author.isEmpty() && title.endsWith(" by " + author)) {
                        title = title.substring(0, title.length() - author.length() - 4);
                    }

                    scInfos.put(url, new ScInfo(title, author, Web.str(j, "thumbnail_url", "")));
                }
            });
            return null;
        } else {
            return i;
        }
    }

    public static void debugSoundCloudBase(String base) {
        if (System.getProperty("thephonemod.selftest") != null) {
            scOembed = base != null ? base : "https://soundcloud.com/oembed";
            scInfos.clear();
            scAsked.clear();
        }
    }

    public static Source playingInBrowser() {
        String c = WebView.current();
        if (c == null) {
            return null;
        } else if (c.startsWith("music:")) {
            return Source.YOUTUBE;
        } else {
            return c.startsWith("sc:") ? Source.SOUNDCLOUD : null;
        }
    }

    public static void syncQueue() {
        WebView.Progress p = WebView.progress();
        if (p != null && !p.videoId().isEmpty() && playingInBrowser() == Source.YOUTUBE) {
            if (queueAt < queue.size() && queue.get(queueAt).id().equals(p.videoId())) {
                offQueue = null;
            } else {
                for (int i = 0; i < queue.size(); i++) {
                    if (queue.get(i).id().equals(p.videoId())) {
                        queueAt = i;
                        offQueue = null;
                        return;
                    }
                }

                if (!p.title().isEmpty() && (offQueue == null || !offQueue.id().equals(p.videoId()))) {
                    offQueue = new Track(
                        p.videoId(), p.title(), p.author().replaceFirst(" - Topic$", ""), "https://i.ytimg.com/vi/" + p.videoId() + "/mqdefault.jpg"
                    );
                }
            }
        }
    }

    public static Track current() {
        syncQueue();
        if (playingInBrowser() != Source.YOUTUBE) {
            return null;
        } else if (offQueue != null) {
            return offQueue;
        } else {
            return queueAt < queue.size() ? queue.get(queueAt) : null;
        }
    }

    public static String nowPlaying() {
        syncQueue();
        Source s = playingInBrowser();
        if (s == Source.YOUTUBE && offQueue != null) {
            return offQueue.title();
        } else if (s == Source.YOUTUBE && queueAt < queue.size()) {
            Track t = queue.get(queueAt);
            return t.title() + (queue.size() - queueAt > 1 ? "  (+" + (queue.size() - queueAt - 1) + " more)" : "");
        } else if (s == Source.SOUNDCLOUD) {
            return "SoundCloud: " + WebView.current().substring(3).replaceFirst("^https://soundcloud.com/", "");
        } else {
            return Spotify.nowTitle != null ? Spotify.nowTitle + (Spotify.nowArtist.isEmpty() ? "" : " - " + Spotify.nowArtist) : null;
        }
    }

    public static void stop() {
        if (playingInBrowser() != null) {
            WebView.stop();
        }

        queue = List.of();
        scQueue = List.of();
        debugQueue = false;
    }

    public static void skip(int by) {
        if (playingInBrowser() == Source.YOUTUBE && !queue.isEmpty()) {
            if (!queueEdited && WebView.step(by)) {
                return;
            }

            int to = queueAt + by;
            if (to >= 0 && to < queue.size()) {
                playYouTube(queue, to);
            }
        } else if (playingInBrowser() == Source.SOUNDCLOUD && !scQueue.isEmpty()) {
            int to = scAt + by;
            if (to >= 0 && to < scQueue.size()) {
                scAt = to;
                scLastTime = 0.0;
                playSoundCloudPage(scQueue.get(to));
            }
        } else if (Spotify.active()) {
            Spotify.skip(by);
        }
    }

    public static boolean togglePause() {
        if (WebView.current() != null) {
            return WebView.togglePause();
        } else {
            return Spotify.active() ? Spotify.togglePause() : false;
        }
    }

    public static float changeVolume(float by) {
        if (WebView.current() != null) {
            return WebView.changeVolume(by);
        } else {
            return Spotify.active() ? Spotify.changeVolume(by) : -1.0F;
        }
    }

    public record Entry(String kind, String id, String title, String sub, String thumb) {
    }

    public enum Filter {
        SONGS,
        ALBUMS,
        ARTISTS,
        PLAYLISTS;
    }

    public static final class Page {
        public final Entry entry;
        public final List<Track> tracks = new ArrayList<>();
        public final List<Entry> lists = new ArrayList<>();
        public boolean loading;
        public String error = "";
        String next = "";
        String playlist = "";

        Page(Entry e) {
            this.entry = e;
        }

        public boolean more() {
            return !this.next.isEmpty();
        }
    }

    public record ScInfo(String title, String author, String thumb) {
    }

    public enum Source {
        YOUTUBE,
        SOUNDCLOUD,
        SPOTIFY;
    }

    public record Track(String id, String title, String artist, String thumb) {
    }
}
