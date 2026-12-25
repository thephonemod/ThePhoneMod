package dev.thephonemod.stream;

import com.google.gson.JsonObject;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.net.Accounts;
import dev.thephonemod.net.Google;
import dev.thephonemod.net.Web;
import java.util.Map;

public final class Twitch {
    private static final String SCOPES = "chat:read chat:edit user:read:follows";
    public static final TwitchRoom stream = new TwitchRoom(StreamChat::add);
    public static final TwitchRoom watching = new TwitchRoom(null);
    static int myColor = 0xFFB9A3FF;
    public static String userCode = "";
    public static String verifyUrl = "";
    public static String error = "";
    private static String deviceCode = "";
    private static long pollAt;
    private static long codeExpires;
    private static int interval = 5;

    private Twitch() {
    }

    public static String login() {
        return Accounts.get("twitch.login");
    }

    public static boolean signedIn() {
        return !Accounts.get("twitch.token").isEmpty();
    }

    public static boolean signingIn() {
        return !deviceCode.isEmpty();
    }

    public static void signIn() {
        String client = Google.twitchClientId;
        if (client.isEmpty()) {
            error = "Twitch isn't set up on this relay";
        } else {
            error = "";
            Web.post(
                "https://id.twitch.tv/oauth2/device",
                "application/x-www-form-urlencoded",
                Web.form(Map.of("client_id", client, "scopes", "chat:read chat:edit user:read:follows")),
                Map.of(),
                r -> {
                    if (!r.ok()) {
                        error = r.error();
                    } else {
                        JsonObject j = r.json();
                        deviceCode = Web.str(j, "device_code", "");
                        userCode = Web.str(j, "user_code", "");
                        verifyUrl = Web.str(j, "verification_uri", "https://www.twitch.tv/activate");
                        interval = (int)Math.max(5L, Web.num(j, "interval", 5L));
                        codeExpires = System.currentTimeMillis() + Web.num(j, "expires_in", 1800L) * 1000L;
                        pollAt = System.currentTimeMillis() + interval * 1000L;
                    }
                }
            );
        }
    }

    public static void cancelSignIn() {
        deviceCode = "";
        userCode = "";
    }

    public static void signOut() {
        String token = Accounts.get("twitch.token");
        if (!token.isEmpty() && !Google.twitchClientId.isEmpty()) {
            Web.post(
                "https://id.twitch.tv/oauth2/revoke",
                "application/x-www-form-urlencoded",
                Web.form(Map.of("client_id", Google.twitchClientId, "token", token)),
                Map.of(),
                r -> {}
            );
        }

        Accounts.set("twitch.token", "");
        Accounts.set("twitch.refresh", "");
        Accounts.set("twitch.login", "");
        rejoin();
    }

    private static void pollSignIn() {
        if (!deviceCode.isEmpty() && System.currentTimeMillis() >= pollAt) {
            if (System.currentTimeMillis() > codeExpires) {
                cancelSignIn();
                error = "The code ran out - try again";
            } else {
                pollAt = Long.MAX_VALUE;
                String code = deviceCode;
                Web.post(
                    "https://id.twitch.tv/oauth2/token",
                    "application/x-www-form-urlencoded",
                    Web.form(
                        Map.of(
                            "client_id",
                            Google.twitchClientId,
                            "scopes",
                            "chat:read chat:edit user:read:follows",
                            "device_code",
                            code,
                            "grant_type",
                            "urn:ietf:params:oauth:grant-type:device_code"
                        )
                    ),
                    Map.of(),
                    r -> {
                        if (code.equals(deviceCode)) {
                            JsonObject j = r.json();
                            String msg = Web.str(j, "message", "");
                            if (r.ok() && j.has("access_token")) {
                                deviceCode = "";
                                userCode = "";
                                saveTokens(j);
                                validate(() -> {
                                    ThePhoneMod.ui().toast("Signed in to Twitch as " + login());
                                    rejoin();
                                });
                            } else if (!msg.contains("authorization_pending") && !msg.contains("slow_down") && r.status() != 0) {
                                cancelSignIn();
                                error = msg.contains("denied") ? "Sign-in was cancelled" : r.error();
                            } else {
                                pollAt = System.currentTimeMillis() + interval * 1000L;
                            }
                        }
                    }
                );
            }
        }
    }

    private static void saveTokens(JsonObject j) {
        Accounts.set("twitch.token", Web.str(j, "access_token", ""));
        Accounts.set("twitch.refresh", Web.str(j, "refresh_token", ""));
    }

    static void validate(Runnable then) {
        Web.get(
            "https://id.twitch.tv/oauth2/validate",
            Map.of("Authorization", "OAuth " + Accounts.get("twitch.token")),
            r -> {
                if (r.ok()) {
                    Accounts.set("twitch.login", Web.str(r.json(), "login", ""));
                    Accounts.set("twitch.userId", Web.str(r.json(), "user_id", ""));
                    then.run();
                } else if (r.status() == 401 && !Accounts.get("twitch.refresh").isEmpty()) {
                    Web.post(
                        "https://id.twitch.tv/oauth2/token",
                        "application/x-www-form-urlencoded",
                        Web.form(Map.of("client_id", Google.twitchClientId, "grant_type", "refresh_token", "refresh_token", Accounts.get("twitch.refresh"))),
                        Map.of(),
                        rr -> {
                            if (rr.ok()) {
                                saveTokens(rr.json());
                                validate(then);
                            } else {
                                Accounts.set("twitch.token", "");
                                Accounts.set("twitch.refresh", "");
                                error = "Your Twitch sign-in expired - sign in again";
                                then.run();
                            }
                        }
                    );
                } else {
                    then.run();
                }
            }
        );
    }

    public static boolean connected() {
        return stream.connected();
    }

    private static void rejoin() {
        for (TwitchRoom r : new TwitchRoom[]{stream, watching}) {
            if (r.state != State.OFF) {
                r.connect(r.channel);
            }
        }
    }

    public static void connect(String ch) {
        stream.connect(ch);
    }

    public static void disconnect() {
        stream.disconnect();
    }

    public static void tick() {
        pollSignIn();
        stream.tick();
        watching.tick();
    }

    public static void onLine(String line, boolean anonymous) {
        stream.onLine(line, anonymous);
    }

    static String send(String text) {
        return stream.send(text);
    }

    static String unescape(String v) {
        return v.replace("\\s", " ").replace("\\:", ";").replace("\\r", "").replace("\\n", "").replace("\\\\", "\\");
    }

    public static int colorFor(String name) {
        return color(null, name);
    }

    static int color(String hex, String name) {
        int c;
        if (hex != null && hex.matches("#[0-9A-Fa-f]{6}")) {
            c = Integer.parseInt(hex.substring(1), 16);
        } else {
            int[] defaults = new int[]{16729344, 2003199, 65407, 14329120, 10145074, 16738740, 9055202, 6266528, 13789470, 11674146};
            c = defaults[Math.floorMod(name.hashCode(), defaults.length)];
        }

        int r = c >> 16 & 0xFF;
        int g = c >> 8 & 0xFF;
        int b = c & 0xFF;
        int light = (r * 299 + g * 587 + b * 114) / 1000;
        if (light < 90) {
            r += (255 - r) / 2;
            g += (255 - g) / 2;
            b += (255 - b) / 2;
        }

        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    public enum State {
        OFF,
        CONNECTING,
        CONNECTED;
    }
}
