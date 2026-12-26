package dev.thephonemod.net;

import com.google.gson.JsonObject;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.proto.Proto;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.function.Consumer;

public final class Google {
    private static final String REAL_API = "https://www.googleapis.com/youtube/v3/";
    private static final String API = "https://www.googleapis.com/youtube/v3/";
    private static final String AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String DEVICE_URL = "https://oauth2.googleapis.com/device/code";
    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final Properties CLIENT = loadClient();
    public static boolean signInOffered = !client("device.id").isEmpty();
    public static boolean keyOffered;
    public static boolean klipyOffered;
    public static String browserClientId = client("desktop.id");
    public static String twitchClientId = "";
    public static String spotifyClientId = "";
    public static boolean servicesKnown;
    public static State state = Accounts.get("google.refresh").isEmpty() ? State.SIGNED_OUT : State.SIGNED_IN;
    public static String userCode = "";
    public static String verifyUrl = "";
    public static String error = "";
    private static String deviceCode = "";
    private static long pollAt;
    private static long codeExpires;
    private static int interval = 5;
    private static String accessToken = "";
    private static long accessExpires;
    private static boolean refreshing;
    private static final List<Consumer<String>> waitingForToken = new ArrayList<>();
    private static long nextRequest = 1L;
    private static final Map<Long, Consumer<Web.Reply>> pending = new HashMap<>();
    public static volatile boolean soundsOffered;
    public static volatile boolean socialOffered;
    public static volatile boolean repliesOffered;
    public static final String BROWSER_SCOPES = "https://www.googleapis.com/auth/youtube https://www.googleapis.com/auth/youtube.force-ssl";
    public static volatile boolean browserWaiting;
    private static LoopbackSignIn loopback;

    private Google() {
    }

    private static Properties loadClient() {
        Properties p = new Properties();

        try (InputStream in = Google.class.getResourceAsStream("/thephonemod-google.properties")) {
            if (in != null) {
                p.load(in);
            }
        } catch (IOException ignored) {
        }

        return p;
    }

    private static String client(String key) {
        return CLIENT.getProperty(key, "").strip();
    }

    private static void google(String url, Map<String, String> form, Consumer<Web.Reply> done) {
        Web.post(url, "application/x-www-form-urlencoded", Web.form(form), Map.of("Accept", "application/json"), done);
    }

    public static boolean browserSignInOffered() {
        return !browserClientId.isEmpty();
    }

    public static boolean anySignInOffered() {
        return signInOffered || browserSignInOffered();
    }

    public static boolean signedInWithBrowser() {
        return Accounts.get("google.client").equals("browser");
    }

    public static void klipy(String q, Consumer<Web.Reply> done) {
        relay((byte)4, q, done);
    }

    public static String accountName() {
        String n = Accounts.get("google.name");
        return n.isEmpty() ? "your Google account" : n;
    }

    public static boolean signedIn() {
        return state == State.SIGNED_IN;
    }

    public static boolean canBrowse() {
        return signedIn() || keyOffered && ThePhoneMod.relay.online();
    }

    public static void onServices(Proto.Reader r) throws IOException {
        r.z();
        keyOffered = r.z();
        twitchClientId = r.s();
        klipyOffered = r.more() && r.z();
        spotifyClientId = r.more() ? r.s() : "";
        soundsOffered = r.more() && r.z();
        socialOffered = r.more() && r.z();
        RhythmBoard.offered = r.more() && r.z();
        if (r.more()) {
            r.s();
        }

        repliesOffered = r.more() && r.z();
        int mineBytes = r.more() ? r.i() : 0;
        int mineSeconds = r.more() ? r.i() : 0;
        Mine.onServices(mineBytes, mineSeconds);
        servicesKnown = true;
        if (socialOffered) {
            Social.onConnected();
        }
    }

    public static void onRelayLost() {
        Mine.onRelayLost();
        servicesKnown = false;
        socialOffered = false;
        repliesOffered = false;

        for (Consumer<Web.Reply> c : new ArrayList<>(pending.values())) {
            c.accept(new Web.Reply(0, ThePhoneMod.noService()));
        }

        pending.clear();
    }

    private static void relay(byte op, String arg, Consumer<Web.Reply> done) {
        if (ThePhoneMod.relay.online() && servicesKnown) {
            long id = nextRequest++;
            pending.put(id, done);
            ThePhoneMod.relay.send((byte)43, Proto.w().l(id).i(op).s(arg).done());
        } else {
            done.accept(new Web.Reply(0, ThePhoneMod.noService()));
        }
    }

    public static void onReply(Proto.Reader r) throws IOException {
        long id = r.l();
        int stat = r.i();
        String bdy = new String(r.b(), StandardCharsets.UTF_8);
        Consumer<Web.Reply> c = pending.remove(id);
        if (c != null) {
            c.accept(new Web.Reply(stat, bdy));
        }
    }

    public static void signIn() {
        if (!signInOffered) {
            error = "Google sign-in isn't set up in this copy of The Phone Mod";
        } else {
            error = "";
            state = State.WAITING;
            userCode = "";
            google(
                "https://oauth2.googleapis.com/device/code",
                Map.of("client_id", client("device.id"), "scope", "https://www.googleapis.com/auth/youtube"),
                reply -> {
                    if (state == State.WAITING) {
                        if (!reply.ok()) {
                            fail(reply.error());
                        } else {
                            JsonObject j = reply.json();
                            deviceCode = Web.str(j, "device_code", "");
                            userCode = Web.str(j, "user_code", "");
                            verifyUrl = Web.str(j, "verification_url", "https://www.google.com/device");
                            interval = (int)Math.max(5L, Web.num(j, "interval", 5L));
                            codeExpires = System.currentTimeMillis() + Web.num(j, "expires_in", 1800L) * 1000L;
                            pollAt = System.currentTimeMillis() + interval * 1000L;
                        }
                    }
                }
            );
        }
    }

    public static void cancelSignIn() {
        if (state == State.WAITING) {
            state = State.SIGNED_OUT;
        }

        deviceCode = "";
        userCode = "";
    }

    private static void fail(String why) {
        state = Accounts.get("google.refresh").isEmpty() ? State.SIGNED_OUT : State.SIGNED_IN;
        error = why;
        deviceCode = "";
        userCode = "";
    }

    public static void tick() {
        if (state == State.WAITING && !deviceCode.isEmpty() && System.currentTimeMillis() >= pollAt) {
            if (System.currentTimeMillis() > codeExpires) {
                fail("The code ran out - try again");
            } else {
                pollAt = Long.MAX_VALUE;
                String code = deviceCode;
                google(
                    TOKEN_URL,
                    Map.of(
                        "client_id",
                        client("device.id"),
                        "client_secret",
                        client("device.secret"),
                        "device_code",
                        code,
                        "grant_type",
                        "urn:ietf:params:oauth:grant-type:device_code"
                    ),
                    reply -> {
                        if (state == State.WAITING && code.equals(deviceCode)) {
                            JsonObject j = reply.json();
                            String err = Web.str(j, "error", "");
                            if (reply.ok() && j.has("access_token")) {
                                accessToken = Web.str(j, "access_token", "");
                                accessExpires = System.currentTimeMillis() + (Web.num(j, "expires_in", 3600L) - 60L) * 1000L;
                                Accounts.set("google.refresh", Web.str(j, "refresh_token", ""));
                                Accounts.set("google.client", "device");
                                state = State.SIGNED_IN;
                                deviceCode = "";
                                userCode = "";
                                ThePhoneMod.ui().toast("Signed in to Google");
                                fetchName();
                            } else if (!err.equals("authorization_pending") && !err.equals("slow_down")) {
                                if (err.equals("access_denied")) {
                                    fail("Sign-in was cancelled");
                                } else if (reply.status() == 0) {
                                    pollAt = System.currentTimeMillis() + interval * 1000L;
                                } else {
                                    fail(reply.error());
                                }
                            } else {
                                if (err.equals("slow_down")) {
                                    interval += 5;
                                }

                                pollAt = System.currentTimeMillis() + interval * 1000L;
                            }
                        }
                    }
                );
            }
        }
    }

    private static void fetchName() {
        api("channels?part=snippet&mine=true", true, me -> {
            JsonObject ch = Web.arr(me.json(), "items").isEmpty() ? null : Web.arr(me.json(), "items").get(0).getAsJsonObject();
            Accounts.set("google.name", ch == null ? "" : Web.str(Web.obj(ch, "snippet"), "title", ""));
        });
    }

    public static void signInWithBrowser() {
        if (!browserSignInOffered()) {
            error = "Signing in in your browser isn't set up in this copy of The Phone Mod";
        } else {
            cancelSignIn();
            cancelBrowserSignIn();
            error = "";

            try {
                loopback = new LoopbackSignIn(
                    AUTH_URL,
                    browserClientId,
                    "https://www.googleapis.com/auth/youtube https://www.googleapis.com/auth/youtube.force-ssl",
                    Google::onBrowserCode
                );
            } catch (IOException e) {
                error = "Couldn't get ready for Google's answer: " + e.getMessage();
                return;
            }

            browserWaiting = true;
            Compat.openUrl(loopback.pageUrl());
        }
    }

    public static String browserPage() {
        LoopbackSignIn l = loopback;
        return l == null ? "" : l.pageUrl();
    }

    public static void openBrowserPageAgain() {
        String pg = browserPage();
        if (!pg.isEmpty()) {
            Compat.openUrl(pg);
        }
    }

    public static void cancelBrowserSignIn() {
        LoopbackSignIn l = loopback;
        loopback = null;
        browserWaiting = false;
        if (l != null) {
            l.close();
        }
    }

    private static void onBrowserCode(LoopbackSignIn from, String code, String why) {
        if (from == loopback) {
            loopback = null;
            if (code == null) {
                browserWaiting = false;
                error = why;
            } else {
                google(
                    TOKEN_URL,
                    Map.of(
                        "client_id",
                        client("desktop.id"),
                        "client_secret",
                        client("desktop.secret"),
                        "code",
                        code,
                        "code_verifier",
                        from.verifier(),
                        "redirect_uri",
                        from.redirectUri(),
                        "grant_type",
                        "authorization_code"
                    ),
                    reply -> {
                        browserWaiting = false;
                        JsonObject j = reply.json();
                        if (reply.ok() && j.has("access_token") && !Web.str(j, "refresh_token", "").isEmpty()) {
                            String old = Accounts.get("google.refresh");
                            accessToken = Web.str(j, "access_token", "");
                            accessExpires = System.currentTimeMillis() + (Web.num(j, "expires_in", 3600L) - 60L) * 1000L;
                            Accounts.set("google.refresh", Web.str(j, "refresh_token", ""));
                            Accounts.set("google.client", "browser");
                            if (!old.isEmpty() && !old.equals(Accounts.get("google.refresh"))) {
                                Web.post(
                                    "https://oauth2.googleapis.com/revoke",
                                    "application/x-www-form-urlencoded",
                                    Web.form(Map.of("token", old)),
                                    Map.of(),
                                    r -> {}
                                );
                            }

                            state = State.SIGNED_IN;
                            error = "";
                            ThePhoneMod.ui().toast("Signed in to Google");
                            fetchName();
                        } else if (reply.ok() && j.has("access_token")) {
                            error = "Google didn't let BlockCast stay signed in - try again";
                        } else {
                            error = reply.status() == 0
                                ? reply.error()
                                : "Google said no: " + Web.str(j, "error_description", Web.str(j, "error", reply.error()));
                        }
                    }
                );
            }
        }
    }

    public static void startup() {
        if (Accounts.get("google.direct").isEmpty()) {
            Accounts.set("google.direct", "1");
            if (!Accounts.get("google.refresh").isEmpty()) {
                signOut();
                error = "Sign in to Google again: signing in now happens on your own computer";
            }
        }
    }

    public static void signOut() {
        String refresh = Accounts.get("google.refresh");
        if (!refresh.isEmpty()) {
            Web.post("https://oauth2.googleapis.com/revoke", "application/x-www-form-urlencoded", Web.form(Map.of("token", refresh)), Map.of(), r -> {});
        }

        Accounts.set("google.refresh", "");
        Accounts.set("google.name", "");
        Accounts.set("google.client", "");
        accessToken = "";
        accessExpires = 0L;
        state = State.SIGNED_OUT;
    }

    private static void token(Consumer<String> use) {
        if (!accessToken.isEmpty() && System.currentTimeMillis() < accessExpires) {
            use.accept(accessToken);
        } else {
            waitingForToken.add(use);
            if (!refreshing) {
                refreshing = true;
                String kind = signedInWithBrowser() ? "desktop" : "device";
                google(
                    TOKEN_URL,
                    Map.of(
                        "client_id",
                        client(kind + ".id"),
                        "client_secret",
                        client(kind + ".secret"),
                        "refresh_token",
                        Accounts.get("google.refresh"),
                        "grant_type",
                        "refresh_token"
                    ),
                    reply -> {
                        refreshing = false;
                        JsonObject j = reply.json();
                        if (reply.ok() && j.has("access_token")) {
                            accessToken = Web.str(j, "access_token", "");
                            accessExpires = System.currentTimeMillis() + (Web.num(j, "expires_in", 3600L) - 60L) * 1000L;
                        } else if (Web.str(j, "error", "").equals("invalid_grant")) {
                            signOut();
                            error = "Your Google sign-in expired - sign in again";
                        }

                        List<Consumer<String>> waiting = new ArrayList<>(waitingForToken);
                        waitingForToken.clear();

                        for (Consumer<String> c : waiting) {
                            c.accept(accessToken);
                        }
                    }
                );
            }
        }
    }

    public static void api(String pathAndQuery, boolean needAccount, Consumer<Web.Reply> done) {
        if (signedIn()) {
            token(t -> {
                if (t.isEmpty()) {
                    done.accept(new Web.Reply(0, "Couldn't renew your Google sign-in"));
                } else {
                    Web.get(API + pathAndQuery, Map.of("Authorization", "Bearer " + t, "Accept", "application/json"), done);
                }
            });
        } else if (needAccount) {
            done.accept(new Web.Reply(0, "Sign in to Google first"));
        } else if (!keyOffered) {
            done.accept(new Web.Reply(0, ThePhoneMod.relay.online() ? "YouTube isn't set up on this relay" : ThePhoneMod.noService()));
        } else {
            relay((byte)3, pathAndQuery, done);
        }
    }

    public static void request(String method, String pathAndQuery, String json, Consumer<Web.Reply> done) {
        if (!signedIn()) {
            done.accept(new Web.Reply(0, "Sign in to Google first"));
        } else {
            token(t -> {
                if (t.isEmpty()) {
                    done.accept(new Web.Reply(0, "Couldn't renew your Google sign-in"));
                } else {
                    Web.request(method, API + pathAndQuery, json, Map.of("Authorization", "Bearer " + t), done);
                }
            });
        }
    }

    public static void post(String pathAndQuery, String json, Consumer<Web.Reply> done) {
        if (!signedIn()) {
            done.accept(new Web.Reply(0, "Sign in to Google first"));
        } else {
            token(t -> {
                if (t.isEmpty()) {
                    done.accept(new Web.Reply(0, "Couldn't renew your Google sign-in"));
                } else {
                    Web.post(API + pathAndQuery, "application/json", json, Map.of("Authorization", "Bearer " + t), done);
                }
            });
        }
    }

    public enum State {
        SIGNED_OUT,
        WAITING,
        SIGNED_IN;
    }
}
