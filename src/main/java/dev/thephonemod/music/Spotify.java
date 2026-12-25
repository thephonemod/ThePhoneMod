package dev.thephonemod.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.net.Accounts;
import dev.thephonemod.net.Google;
import dev.thephonemod.net.Web;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

public final class Spotify {
    static final int PORT = 43819;
    static final String REDIRECT = "http://127.0.0.1:43819/callback";
    private static final String SCOPES = "playlist-read-private playlist-read-collaborative user-read-playback-state user-modify-playback-state user-library-read user-library-modify playlist-modify-private playlist-modify-public";
    private static final String REAL_API = "https://api.spotify.com/v1/";
    private static String API = "https://api.spotify.com/v1/";
    private static boolean fake;
    public static final int MAX_SET = 20;
    public static String nowUri = "";
    public static String nowImage = "";
    public static String myId = "";
    public static boolean nowExplicit;
    public static final Set<String> disallows = new HashSet<>();
    public static final Set<String> likedIds = Collections.synchronizedSet(new HashSet<>());
    public static final Set<String> explicitIds = Collections.synchronizedSet(new HashSet<>());
    private static final Set<String> likeChecked = Collections.synchronizedSet(new HashSet<>());
    private static boolean hadDevice;
    public static volatile boolean waiting;
    public static String error = "";
    public static final List<Playlist> playlists = new ArrayList<>();
    public static boolean loadingPlaylists;
    public static String nowTitle;
    public static String nowArtist = "";
    public static String device = "";
    public static boolean nowPlaying;
    public static int volume = -1;
    private static long nextPoll;
    private static ServerSocket server;
    public static long progressMs;
    public static long durationMs;
    public static long progressAt;
    public static boolean shuffle;
    public static int repeat;
    public static final String[] TYPES = new String[]{"track", "album", "artist", "playlist"};
    public static final List<Item> results = new ArrayList<>();
    public static boolean searching;
    public static String searchError = "";
    public static String lastQuery = "";
    public static int searchType;
    private static long ask;
    public static Page page;
    private static final ArrayDeque<Page> pages = new ArrayDeque<>();

    private Spotify() {
    }

    public static boolean allowed(String action) {
        return !disallows.contains(action);
    }

    public static boolean canEdit() {
        String scope = Accounts.get("spotify.scope");
        return scope.isEmpty() || scope.contains("user-library-modify");
    }

    public static boolean explicit(String uri) {
        return explicitIds.contains(uri);
    }

    public static boolean liked(String uri) {
        if (uri != null && !uri.isEmpty() && uri.startsWith("spotify:track:")) {
            if (likeChecked.add(uri)) {
                checkLiked(uri);
            }

            return likedIds.contains(uri);
        } else {
            return false;
        }
    }

    private static String idOf(String uri) {
        return uri.substring(uri.lastIndexOf(':') + 1);
    }

    private static void checkLiked(String uri) {
        api("GET", "me/library/contains?uris=" + Web.enc(uri), "", r -> {
            if (r.status() == 404) {
                api("GET", "me/tracks/contains?ids=" + Web.enc(idOf(uri)), "", rr -> markLiked(uri, rr));
            } else {
                markLiked(uri, r);
            }
        });
    }

    private static void markLiked(String uri, Web.Reply r) {
        if (!r.ok()) {
            likeChecked.remove(uri);
        } else {
            String b = r.body().strip();
            if (b.startsWith("[true")) {
                likedIds.add(uri);
            } else {
                likedIds.remove(uri);
            }
        }
    }

    public static void setLiked(String uri, boolean like, Consumer<String> done) {
        if (!canEdit()) {
            done.accept("Sign in to Spotify again (Account) to let The Phone Mod add to your Liked Songs");
        } else {
            String method = like ? "PUT" : "DELETE";
            api(method, "me/library?uris=" + Web.enc(uri), "", r -> {
                if (r.status() == 404) {
                    api(method, "me/tracks?ids=" + Web.enc(idOf(uri)), "", rr -> likeDone(uri, like, rr, done));
                } else {
                    likeDone(uri, like, r, done);
                }
            });
        }
    }

    private static void likeDone(String uri, boolean like, Web.Reply r, Consumer<String> done) {
        if (r.ok()) {
            if (like) {
                likedIds.add(uri);
            } else {
                likedIds.remove(uri);
            }

            done.accept(null);
        } else {
            done.accept(r.status() != 403 && r.status() != 401 ? r.error() : "Sign in to Spotify again (Account) to let The Phone Mod add to your Liked Songs");
        }
    }

    public static List<Playlist> editablePlaylists() {
        List<Playlist> out = new ArrayList<>();

        for (Playlist p : List.copyOf(playlists)) {
            if (!p.uri().equals("liked") && (myId.isEmpty() || p.ownerId().isEmpty() || p.ownerId().equals(myId))) {
                out.add(p);
            }
        }

        return out;
    }

    public static void addToPlaylist(Playlist p, String uri, Consumer<String> done) {
        if (!canEdit()) {
            done.accept("Sign in to Spotify again (Account) to let The Phone Mod add to your playlists");
        } else {
            String body = "{\"uris\":[\"" + uri.replace("\"", "") + "\"]}";
            String id = Web.enc(idOf(p.uri()));
            api(
                "POST",
                "playlists/" + id + "/items",
                body,
                r -> {
                    if (r.status() == 404) {
                        api(
                            "POST",
                            "playlists/" + id + "/tracks",
                            body,
                            rr -> done.accept(rr.ok() ? null : (rr.status() == 403 ? "Spotify won't let you add to " + p.name() : rr.error()))
                        );
                    } else {
                        done.accept(r.ok() ? null : (r.status() == 403 ? "Spotify won't let you add to " + p.name() : r.error()));
                    }
                }
            );
        }
    }

    public static String webLink(String uri) {
        if (uri == null || !uri.startsWith("spotify:")) {
            return "https://open.spotify.com/";
        }

        if (uri.equals("spotify:collection") || uri.equals("liked")) {
            return "https://open.spotify.com/collection/tracks";
        }

        if (uri.startsWith("spotify:search:")) {
            return "https://open.spotify.com/search/" + Web.enc(uri.substring(15)).replace("+", "%20");
        }

        String[] parts = uri.split(":");
        return parts.length < 3 ? "https://open.spotify.com/" : "https://open.spotify.com/" + parts[1] + "/" + Web.enc(parts[parts.length - 1]);
    }

    public static boolean hasApp() {
        return !device.isEmpty() || hadDevice;
    }

    public static void openInSpotify(String uri) {
        Compat.openUrl(hasApp() ? webLink(uri) : "https://www.spotify.com/download/");
    }

    public static boolean offered() {
        return fake || !Google.spotifyClientId.isEmpty();
    }

    public static boolean signedIn() {
        return fake || !Accounts.get("spotify.refresh").isEmpty();
    }

    public static boolean active() {
        return signedIn() && nowTitle != null;
    }

    public static void signIn() {
        if (!offered()) {
            error = "Spotify isn't set up on this relay";
        } else {
            cancelSignIn();
            error = "";
            byte[] raw = new byte[48];
            new SecureRandom().nextBytes(raw);
            String verifier = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
            byte[] st = new byte[12];
            new SecureRandom().nextBytes(st);
            String state = Base64.getUrlEncoder().withoutPadding().encodeToString(st);

            String challenge;
            try {
                challenge = Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
                server = new ServerSocket(43819, 4, InetAddress.getLoopbackAddress());
                server.setSoTimeout(300000);
            } catch (Exception e) {
                error = "Couldn't get ready for Spotify's sign-in (port 43819 busy?)";
                return;
            }

            waiting = true;
            String client = Google.spotifyClientId;
            ServerSocket srv = server;
            Thread t = new Thread(() -> listen(srv, state, verifier, client), "The Phone Mod Spotify sign-in");
            t.setDaemon(true);
            t.start();
            Compat.openUrl(
                "https://accounts.spotify.com/authorize?response_type=code&client_id="
                    + Web.enc(client)
                    + "&scope="
                    + Web.enc(
                        "playlist-read-private playlist-read-collaborative user-read-playback-state user-modify-playback-state user-library-read user-library-modify playlist-modify-private playlist-modify-public"
                    )
                    + "&redirect_uri="
                    + Web.enc("http://127.0.0.1:43819/callback")
                    + "&code_challenge_method=S256&code_challenge="
                    + challenge
                    + "&state="
                    + state
            );
        }
    }

    public static void cancelSignIn() {
        waiting = false;

        try {
            if (server != null) {
                server.close();
            }
        } catch (Exception ignored) {
        }

        server = null;
    }

    private static void listen(ServerSocket srv, String state, String verifier, String client) {
        try {
            while (!srv.isClosed()) {
                try (Socket s = srv.accept()) {
                    s.setSoTimeout(5000);
                    InputStream in = s.getInputStream();
                    StringBuilder line = new StringBuilder();

                    int c;
                    while ((c = in.read()) != -1 && c != 10 && line.length() < 4000) {
                        line.append((char)c);
                    }

                    String[] parts = line.toString().split(" ");
                    String path = parts.length > 1 ? parts[1] : "";
                    if (!path.startsWith("/callback")) {
                        reply(s.getOutputStream(), 404, "Not here.");
                        continue;
                    }

                    Map<String, String> q = query(path);
                    boolean ok = state.equals(q.get("state")) && q.containsKey("code");
                    reply(
                        s.getOutputStream(),
                        200,
                        ok
                            ? "Spotify is connected. You can close this tab and go back to Minecraft."
                            : "Spotify sign-in didn't finish" + (q.containsKey("error") ? " (" + q.get("error") + ")" : "") + ". Try again from the phone."
                    );
                    String code = q.get("code");
                    String err = q.get("error");
                    Minecraft.getInstance().execute(() -> {
                        cancelSignIn();
                        if (ok) {
                            exchange(code, verifier, client);
                        } else {
                            error = err != null && err.contains("denied") ? "Sign-in was cancelled" : "Spotify sign-in didn't finish";
                        }
                    });
                }

                return;
            }
        } catch (Exception e) {
            Minecraft.getInstance().execute(() -> {
                if (waiting) {
                    error = "Spotify sign-in timed out";
                }

                waiting = false;
            });
        }
    }

    private static Map<String, String> query(String path) {
        Map<String, String> m = new LinkedHashMap<>();
        int i = path.indexOf('?');
        if (i < 0) {
            return m;
        }

        for (String kv : path.substring(i + 1).split("&")) {
            int e = kv.indexOf('=');
            if (e > 0) {
                m.put(kv.substring(0, e), URLDecoder.decode(kv.substring(e + 1), StandardCharsets.UTF_8));
            }
        }

        return m;
    }

    private static void reply(OutputStream out, int code, String text) throws Exception {
        String html = "<!doctype html><meta charset=utf-8><title>The Phone Mod</title><body style=\"font-family:sans-serif;background:#111;color:#eee;padding:40px\"><h2>The Phone Mod</h2><p>"
            + text.replace("<", "&lt;")
            + "</p>";
        byte[] b = html.getBytes(StandardCharsets.UTF_8);
        out.write(
            ("HTTP/1.1 " + code + " OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n")
                .getBytes(StandardCharsets.US_ASCII)
        );
        out.write(b);
        out.flush();
    }

    private static void exchange(String code, String verifier, String client) {
        Web.post(
            "https://accounts.spotify.com/api/token",
            "application/x-www-form-urlencoded",
            Web.form(
                Map.of(
                    "grant_type",
                    "authorization_code",
                    "code",
                    code,
                    "redirect_uri",
                    "http://127.0.0.1:43819/callback",
                    "client_id",
                    client,
                    "code_verifier",
                    verifier
                )
            ),
            Map.of(),
            r -> {
                if (!r.ok()) {
                    error = r.error();
                } else {
                    save(r.json());
                    ThePhoneMod.ui().toast("Spotify connected");
                    loadPlaylists();
                    nextPoll = 0L;
                }
            }
        );
    }

    private static void save(JsonObject j) {
        Accounts.set("spotify.token", Web.str(j, "access_token", ""));
        String scope = Web.str(j, "scope", "");
        if (!scope.isEmpty()) {
            Accounts.set("spotify.scope", scope);
        }

        String refresh = Web.str(j, "refresh_token", "");
        if (!refresh.isEmpty()) {
            Accounts.set("spotify.refresh", refresh);
        }

        Accounts.set("spotify.expires", String.valueOf(System.currentTimeMillis() + Web.num(j, "expires_in", 3600L) * 1000L - 60000L));
    }

    public static void signOut() {
        Accounts.set("spotify.token", "");
        Accounts.set("spotify.refresh", "");
        Accounts.set("spotify.expires", "");
        Accounts.set("spotify.scope", "");
        likedIds.clear();
        myId = "";
        playlists.clear();
        nowTitle = null;
    }

    private static void token(Consumer<String> then) {
        if (fake) {
            then.accept("test-token");
        } else {
            String t = Accounts.get("spotify.token");

            long exp;
            try {
                exp = Long.parseLong(Accounts.get("spotify.expires"));
            } catch (NumberFormatException e) {
                exp = 0L;
            }

            if (!t.isEmpty() && System.currentTimeMillis() < exp) {
                then.accept(t);
            } else if (signedIn() && offered()) {
                Web.post(
                    "https://accounts.spotify.com/api/token",
                    "application/x-www-form-urlencoded",
                    Web.form(Map.of("grant_type", "refresh_token", "refresh_token", Accounts.get("spotify.refresh"), "client_id", Google.spotifyClientId)),
                    Map.of(),
                    r -> {
                        if (r.ok()) {
                            save(r.json());
                            then.accept(Accounts.get("spotify.token"));
                        } else {
                            if (r.status() == 400) {
                                signOut();
                                error = "Your Spotify sign-in expired - connect again";
                            }

                            then.accept("");
                        }
                    }
                );
            } else {
                then.accept("");
            }
        }
    }

    private static void api(String method, String path, String json, Consumer<Web.Reply> done) {
        token(t -> {
            if (t.isEmpty()) {
                done.accept(new Web.Reply(0, "Not connected to Spotify"));
            } else {
                Web.request(method, API + path, json, Map.of("Authorization", "Bearer " + t), done);
            }
        });
    }

    public static void loadPlaylists() {
        if (signedIn()) {
            loadingPlaylists = true;
            api(
                "GET",
                "me/playlists?limit=50",
                "",
                r -> {
                    loadingPlaylists = false;
                    if (!r.ok()) {
                        error = r.error();
                    } else {
                        playlists.clear();
                        playlists.add(new Playlist("liked", "Liked Songs", "You", "", -1));
                        if (myId.isEmpty()) {
                            api("GET", "me", "", me -> {
                                if (me.ok()) {
                                    myId = Web.str(me.json(), "id", "");
                                }
                            });
                        }

                        for (JsonElement e : Web.arr(r.json(), "items")) {
                            if (e.isJsonObject()) {
                                JsonObject o = e.getAsJsonObject();
                                JsonArray imgs = Web.arr(o, "images");
                                String img = !imgs.isEmpty() && imgs.get(0).isJsonObject() ? Web.str(imgs.get(0).getAsJsonObject(), "url", "") : "";
                                playlists.add(
                                    new Playlist(
                                        Web.str(o, "uri", ""),
                                        Web.str(o, "name", ""),
                                        Web.str(Web.obj(o, "owner"), "display_name", ""),
                                        img,
                                        (int)Web.num(Web.obj(o, o.has("items") ? "items" : "tracks"), "total", -1L),
                                        Web.str(Web.obj(o, "owner"), "id", "")
                                    )
                                );
                            }
                        }
                    }
                }
            );
        }
    }

    public static void play(Playlist p) {
        Music.stop();
        if (p.uri().equals("liked")) {
            api("GET", "me/tracks?limit=50", "", r -> {
                if (!r.ok()) {
                    error = r.error();
                } else {
                    StringBuilder uris = new StringBuilder("[");

                    for (JsonElement e : Web.arr(r.json(), "items")) {
                        String u = Web.str(Web.obj(e.getAsJsonObject(), "track"), "uri", "");
                        if (!u.isEmpty()) {
                            uris.append(uris.length() > 1 ? "," : "").append('"').append(u).append('"');
                        }
                    }

                    startPlayback("{\"uris\":" + uris + "]}");
                }
            });
        } else {
            startPlayback("{\"context_uri\":\"" + p.uri().replace("\"", "") + "\"}");
        }
    }

    private static void startPlayback(String body) {
        api("PUT", "me/player/play", body, r -> {
            if (r.status() == 404) {
                api("GET", "me/player/devices", "", d -> {
                    JsonArray list = d.ok() ? Web.arr(d.json(), "devices") : new JsonArray();
                    if (!list.isEmpty()) {
                        hadDevice = true;
                    }

                    if (list.isEmpty()) {
                        error = "Open the Spotify app on this computer (or your phone) first, then try again";
                    } else {
                        String id = Web.str(list.get(0).getAsJsonObject(), "id", "");
                        api("PUT", "me/player/play?device_id=" + Web.enc(id), body, rr -> after(rr));
                    }
                });
            } else {
                after(r);
            }
        });
    }

    private static void after(Web.Reply r) {
        if (r.status() == 403) {
            error = "Spotify only lets apps control playback with Spotify Premium";
        } else if (!r.ok()) {
            error = r.error();
        } else {
            error = "";
        }

        nextPoll = System.currentTimeMillis() + 800L;
    }

    public static boolean togglePause() {
        boolean pause = nowPlaying;
        api("PUT", pause ? "me/player/pause" : "me/player/play", "", Spotify::after);
        nowPlaying = !pause;
        return pause;
    }

    public static void pauseIfPlaying() {
        if (active() && nowPlaying) {
            togglePause();
        }
    }

    public static void skip(int by) {
        api("POST", by > 0 ? "me/player/next" : "me/player/previous", "", Spotify::after);
    }

    public static long positionMs() {
        long p = progressMs + (nowPlaying ? System.currentTimeMillis() - progressAt : 0L);
        return durationMs > 0L ? Math.min(p, durationMs) : p;
    }

    public static void seek(long ms) {
        progressMs = Math.max(0L, ms);
        progressAt = System.currentTimeMillis();
        api("PUT", "me/player/seek?position_ms=" + progressMs, "", Spotify::after);
    }

    public static void setShuffle(boolean on) {
        shuffle = on;
        api("PUT", "me/player/shuffle?state=" + on, "", Spotify::after);
    }

    public static void setRepeat(int mode) {
        repeat = mode;
        api("PUT", "me/player/repeat?state=" + (mode == 1 ? "context" : (mode == 2 ? "track" : "off")), "", Spotify::after);
    }

    public static int changeVolumeTo(int v) {
        volume = Math.max(0, Math.min(100, v));
        api("PUT", "me/player/volume?volume_percent=" + volume, "", Spotify::after);
        return volume;
    }

    public static float changeVolume(float by) {
        return changeVolumeTo((volume < 0 ? 50 : volume) + Math.round(by * 100.0F)) / 100.0F;
    }

    public static void tick() {
        Music.tick();
        if (signedIn() && System.currentTimeMillis() >= nextPoll) {
            boolean phoneUp = Compat.phoneOpen();
            nextPoll = System.currentTimeMillis() + (phoneUp ? 5000 : 20000);
            api("GET", "me/player", "", r -> {
                if (r.status() != 204 && r.ok()) {
                    JsonObject j = r.json();
                    JsonObject item = Web.obj(j, "item");
                    nowTitle = Web.str(item, "name", null);
                    nowUri = Web.str(item, "uri", "");
                    nowImage = image(item);
                    if (nowImage.isEmpty()) {
                        nowImage = image(Web.obj(item, "show"));
                    }

                    nowExplicit = item.has("explicit") && item.get("explicit").isJsonPrimitive() && item.get("explicit").getAsBoolean();
                    if (nowExplicit && !nowUri.isEmpty()) {
                        explicitIds.add(nowUri);
                    }

                    disallows.clear();
                    JsonObject dis = Web.obj(Web.obj(j, "actions"), "disallows");

                    for (Entry<String, JsonElement> e : dis.entrySet()) {
                        if (e.getValue().isJsonPrimitive() && e.getValue().getAsBoolean()) {
                            disallows.add(e.getKey());
                        }
                    }

                    List<String> artists = new ArrayList<>();

                    for (JsonElement e : Web.arr(item, "artists")) {
                        artists.add(Web.str(e.getAsJsonObject(), "name", ""));
                    }

                    nowArtist = String.join(", ", artists);
                    nowPlaying = j.has("is_playing") && j.get("is_playing").getAsBoolean();
                    JsonObject dev = Web.obj(j, "device");
                    device = Web.str(dev, "name", "");
                    if (!device.isEmpty()) {
                        hadDevice = true;
                    }

                    volume = (int)Web.num(dev, "volume_percent", volume);
                    progressMs = Web.num(j, "progress_ms", 0L);
                    durationMs = Web.num(item, "duration_ms", 0L);
                    progressAt = System.currentTimeMillis();
                    shuffle = j.has("shuffle_state") && j.get("shuffle_state").getAsBoolean();
                    String rep = Web.str(j, "repeat_state", "off");
                    repeat = rep.equals("context") ? 1 : (rep.equals("track") ? 2 : 0);
                } else {
                    if (r.status() == 204) {
                        nowTitle = null;
                        nowUri = "";
                        nowImage = "";
                        disallows.clear();
                    }
                }
            });
        }
    }

    public static void search(String q, int type) {
        long id = ++ask;
        searchType = Math.max(0, Math.min(3, type));
        lastQuery = q;
        closeAllPages();
        MusicLibrary.searched("sp", q);
        searching = true;
        searchError = "";
        results.clear();
        String t = TYPES[searchType];
        api("GET", "search?type=" + t + "&limit=20&q=" + Web.enc(q), "", r -> {
            if (id == ask) {
                searching = false;
                results.clear();
                if (!r.ok()) {
                    searchError = r.error();
                } else {
                    for (JsonElement e : Web.arr(Web.obj(r.json(), t + "s"), "items")) {
                        if (e.isJsonObject()) {
                            Item it = item(e.getAsJsonObject(), t, "");
                            if (it != null && results.size() < 20) {
                                results.add(it);
                            }
                        }
                    }

                    if (results.isEmpty()) {
                        searchError = "Nothing found";
                    }
                }
            }
        });
    }

    private static String image(JsonObject o) {
        JsonArray imgs = Web.arr(o, "images");
        if (imgs.isEmpty()) {
            imgs = Web.arr(Web.obj(o, "album"), "images");
        }

        if (imgs.isEmpty()) {
            return "";
        }

        JsonElement pick = imgs.get(Math.min(1, imgs.size() - 1));
        return pick.isJsonObject() ? Web.str(pick.getAsJsonObject(), "url", "") : "";
    }

    private static String artists(JsonObject o) {
        List<String> names = new ArrayList<>();

        for (JsonElement e : Web.arr(o, "artists")) {
            if (e.isJsonObject()) {
                names.add(Web.str(e.getAsJsonObject(), "name", ""));
            }
        }

        return String.join(", ", names);
    }

    private static Item item(JsonObject o, String type, String fallbackImage) {
        String uri = Web.str(o, "uri", "");
        if (uri.isEmpty()) {
            return null;
        }

        if (o.has("explicit") && o.get("explicit").isJsonPrimitive() && o.get("explicit").getAsBoolean()) {
            explicitIds.add(uri);
        }

        String img = image(o);
        if (img.isEmpty()) {
            img = fallbackImage;
        }
        String sub = switch (type) {
            case "track" -> artists(o);
            case "album" -> "Album · " + artists(o);
            case "artist" -> "Artist";
            default -> "Playlist · " + Web.str(Web.obj(o, "owner"), "display_name", "");
        };
        return new Item(type, uri, Web.str(o, "name", ""), sub, img);
    }

    public static void open(Item it) {
        if (page != null) {
            pages.push(page);
        }

        Page p = new Page(it);
        page = p;
        p.loading = true;
        String id = it.uri().substring(it.uri().lastIndexOf(':') + 1);
        switch (it.type()) {
            case "album":
                tracks(p, "albums/" + Web.enc(id) + "/tracks?limit=50");
                break;
            case "liked":
                tracks(p, "me/tracks?limit=50");
                break;
            case "playlist":
                api("GET", "playlists/" + Web.enc(id) + "/items?limit=50", "", r -> {
                    if (r.status() == 404) {
                        api("GET", "playlists/" + Web.enc(id) + "/tracks?limit=50", "", rr -> addTracks(p, rr));
                    } else {
                        addTracks(p, r);
                    }
                });
                break;
            case "artist":
                api("GET", "artists/" + Web.enc(id) + "/top-tracks", "", r -> addTracks(p, r));
                api("GET", "artists/" + Web.enc(id) + "/albums?include_groups=album,single&limit=10", "", r -> {
                    if (r.ok()) {
                        for (JsonElement e : Web.arr(r.json(), "items")) {
                            if (e.isJsonObject()) {
                                Item a = item(e.getAsJsonObject(), "album", "");
                                if (a != null) {
                                    p.albums.add(a);
                                }
                            }
                        }
                    }
                });
                break;
            default:
                p.loading = false;
                p.error = "Nothing to show";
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
            String path = p.next.startsWith(API) ? p.next.substring(API.length()) : p.next;
            p.next = "";
            tracks(p, path);
        }
    }

    private static void tracks(Page p, String path) {
        api("GET", path, "", r -> addTracks(p, r));
    }

    private static void addTracks(Page p, Web.Reply r) {
        p.loading = false;
        if (!r.ok()) {
            p.error = r.status() == 403 ? "Spotify doesn't let this app see that list" : r.error();
        } else {
            JsonObject j = r.json();
            JsonArray list = j.has("tracks") && j.get("tracks").isJsonArray() ? Web.arr(j, "tracks") : Web.arr(j, "items");
            String fallback = p.item.type().equals("album") ? p.item.image() : "";

            for (JsonElement e : list) {
                if (e.isJsonObject()) {
                    JsonObject o = e.getAsJsonObject();
                    if (o.has("item") && o.get("item").isJsonObject()) {
                        o = o.getAsJsonObject("item");
                    } else if (o.has("track") && o.get("track").isJsonObject()) {
                        o = o.getAsJsonObject("track");
                    }

                    if ("track".equals(Web.str(o, "type", "track"))) {
                        Item t = item(o, "track", fallback);
                        if (t != null) {
                            p.tracks.add(t);
                        }
                    }
                }
            }

            p.next = Web.str(j, "next", "");
            if (p.tracks.isEmpty() && p.error.isEmpty() && p.next.isEmpty()) {
                p.error = "No songs here";
            }
        }
    }

    public static void playContext(Item it) {
        Music.stop();
        if (it.type().equals("liked")) {
            play(new Playlist("liked", it.name(), "", "", -1));
        } else {
            startPlayback("{\"context_uri\":\"" + it.uri().replace("\"", "") + "\"}");
        }
    }

    public static void playTrack(List<Item> list, int idx, Item context) {
        if (idx >= 0 && idx < list.size()) {
            Music.stop();
            String song = list.get(idx).uri().replace("\"", "");
            if (context == null || !context.type().equals("album") && !context.type().equals("playlist")) {
                List<String> uris = new ArrayList<>();

                for (int i = idx; i < list.size() && uris.size() < 50; i++) {
                    uris.add(list.get(i).uri());
                }

                playUris(uris);
            } else {
                startPlayback("{\"context_uri\":\"" + context.uri().replace("\"", "") + "\",\"offset\":{\"uri\":\"" + song + "\"}}");
            }
        }
    }

    public static void playUris(List<String> uris) {
        if (!uris.isEmpty()) {
            Music.stop();
            StringBuilder b = new StringBuilder("{\"uris\":[");

            for (int i = 0; i < uris.size() && i < 50; i++) {
                b.append(i > 0 ? "," : "").append('"').append(uris.get(i).replace("\"", "")).append('"');
            }

            startPlayback(b + "]}");
        }
    }

    public static void addToQueue(String uri, Consumer<String> done) {
        api("POST", "me/player/queue?uri=" + Web.enc(uri), "", r -> {
            after(r);
            if (r.status() == 404) {
                done.accept("Start something on Spotify first");
            } else if (r.status() == 403) {
                done.accept("Spotify only lets apps add to the queue with Spotify Premium");
            } else {
                done.accept(r.ok() ? null : r.error());
            }
        });
    }

    public static void debugFake(String base) {
        if (System.getProperty("thephonemod.selftest") != null) {
            fake = base != null;
            API = fake ? base : "https://api.spotify.com/v1/";
            error = "";
            if (!fake) {
                playlists.clear();
                results.clear();
                closeAllPages();
                nowTitle = null;
            }
        }
    }

    public record Item(String type, String uri, String name, String sub, String image) {
    }

    public static final class Page {
        public final Item item;
        public final List<Item> tracks = new ArrayList<>();
        public final List<Item> albums = new ArrayList<>();
        public boolean loading;
        public String error = "";
        String next = "";

        Page(Item i) {
            this.item = i;
        }

        public boolean more() {
            return !this.next.isEmpty();
        }
    }

    public record Playlist(String uri, String name, String owner, String image, int tracks, String ownerId) {
        public Playlist(String uri, String name, String owner, String image, int tracks) {
            this(uri, name, owner, image, tracks, "");
        }
    }
}
