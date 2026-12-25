package dev.thephonemod.stream;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.thephonemod.net.Google;
import dev.thephonemod.net.Web;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class YouTubeChat {
    private static final Pattern VIDEO_ID = Pattern.compile("(?:v=|youtu\\.be/|/live/|/shorts/|/embed/)([A-Za-z0-9_-]{11})|^([A-Za-z0-9_-]{11})$");
    private static final long MIN_POLL = 5000L;
    private static final long WAIT_FOR_STREAM = 30000L;
    public static State state = State.OFF;
    public static String title = "";
    private static String wanted = "";
    private static String liveChatId = "";
    private static String pageToken = "";
    private static long pollAt;
    private static boolean polling;
    private static boolean first;
    private static int generation;
    private static String myChannelId = "";

    private YouTubeChat() {
    }

    public static boolean connected() {
        return state == State.CONNECTED;
    }

    public static void connect(String link) {
        disconnect();
        wanted = link.strip();
        if (wanted.isEmpty() && !Google.signedIn()) {
            StreamChat.note("Sign in to Google to follow your own YouTube stream, or paste a live video link");
        } else {
            state = State.FINDING;
            find(generation);
        }
    }

    public static void disconnect() {
        state = State.OFF;
        generation++;
        liveChatId = "";
        pageToken = "";
        title = "";
        polling = false;
    }

    static String videoId(String link) {
        Matcher m = VIDEO_ID.matcher(link);
        if (!m.find()) {
            return null;
        } else {
            return m.group(1) != null ? m.group(1) : m.group(2);
        }
    }

    private static void find(int gen) {
        if (wanted.isEmpty()) {
            Google.api("liveBroadcasts?part=snippet&broadcastStatus=active&broadcastType=all&maxResults=5", true, r -> {
                if (gen == generation) {
                    if (!r.ok()) {
                        fail("YouTube: " + r.error());
                    } else {
                        for (JsonElement e : Web.arr(r.json(), "items")) {
                            JsonObject sn = Web.obj(e.getAsJsonObject(), "snippet");
                            String idx = Web.str(sn, "liveChatId", "");
                            if (!idx.isEmpty()) {
                                start(idx, Web.str(sn, "title", "your stream"));
                                return;
                            }
                        }

                        waitForStream(gen, "You're not live on YouTube yet - chat appears when you go live");
                    }
                }
            });
        } else {
            String id = videoId(wanted);
            if (id == null) {
                fail("That isn't a YouTube video link");
            } else {
                Google.api("videos?part=snippet,liveStreamingDetails&id=" + id, false, r -> {
                    if (gen == generation) {
                        if (!r.ok()) {
                            fail("YouTube: " + r.error());
                        } else {
                            JsonArray items = Web.arr(r.json(), "items");
                            if (items.isEmpty()) {
                                fail("YouTube can't find that video");
                            } else {
                                JsonObject v = items.get(0).getAsJsonObject();
                                String chat = Web.str(Web.obj(v, "liveStreamingDetails"), "activeLiveChatId", "");
                                String t = Web.str(Web.obj(v, "snippet"), "title", "");
                                if (chat.isEmpty()) {
                                    waitForStream(gen, "\"" + t + "\" isn't live (or its chat is off) - waiting");
                                } else {
                                    start(chat, t);
                                }
                            }
                        }
                    }
                });
            }
        }
    }

    private static void waitForStream(int gen, String why) {
        if (state != State.WAITING_FOR_STREAM) {
            StreamChat.note(why);
        }

        state = State.WAITING_FOR_STREAM;
        pollAt = System.currentTimeMillis() + 30000L;
    }

    private static void start(String chatId, String t) {
        liveChatId = chatId;
        title = t;
        pageToken = "";
        first = true;
        state = State.CONNECTED;
        pollAt = 0L;
        StreamChat.note("Connected to YouTube chat: " + t + (Google.signedIn() ? "" : " (read only - sign in to Google to send)"));
    }

    private static void fail(String why) {
        state = State.OFF;
        StreamChat.note(why);
    }

    public static void tick() {
        if (!polling && System.currentTimeMillis() >= pollAt) {
            int gen = generation;
            if (state == State.WAITING_FOR_STREAM) {
                pollAt = Long.MAX_VALUE;
                find(gen);
            } else if (state == State.CONNECTED) {
                polling = true;
                String q = "liveChat/messages?part=snippet,authorDetails&maxResults=200&liveChatId="
                    + Web.enc(liveChatId)
                    + (pageToken.isEmpty() ? "" : "&pageToken=" + Web.enc(pageToken));
                Google.api(q, false, r -> {
                    if (gen == generation) {
                        polling = false;
                        if (!r.ok()) {
                            String err = r.error();
                            if (err.toLowerCase().contains("ended") || err.toLowerCase().contains("not found")) {
                                StreamChat.note("The YouTube stream has ended");
                                disconnect();
                            } else if (r.status() != 401 && r.status() != 403) {
                                pollAt = System.currentTimeMillis() + 15000L;
                            } else {
                                fail("YouTube: " + err + (Google.signedIn() ? "" : " - try signing in to Google"));
                            }
                        } else {
                            JsonObject j = r.json();
                            pageToken = Web.str(j, "nextPageToken", pageToken);
                            pollAt = System.currentTimeMillis() + Math.max(5000L, Web.num(j, "pollingIntervalMillis", 5000L));
                            JsonArray items = Web.arr(j, "items");
                            int skip = first ? Math.max(0, items.size() - 20) : 0;
                            first = false;

                            for (int i = skip; i < items.size(); i++) {
                                onMessage(items.get(i).getAsJsonObject());
                            }
                        }
                    }
                });
            }
        }
    }

    private static void onMessage(JsonObject m) {
        JsonObject sn = Web.obj(m, "snippet");
        JsonObject au = Web.obj(m, "authorDetails");
        String type = Web.str(sn, "type", "");
        String text = Web.str(sn, "displayMessage", "");
        String name = Web.str(au, "displayName", "");
        if (!text.isEmpty()) {
            if (type.equals("textMessageEvent")) {
                if (mine(au)) {
                    return;
                }

                int color = au.has("isChatOwner") && au.get("isChatOwner").getAsBoolean()
                    ? 0xFFFFD54F
                    : (
                        au.has("isChatModerator") && au.get("isChatModerator").getAsBoolean()
                            ? 0xFF7AA8FF
                            : (au.has("isChatSponsor") && au.get("isChatSponsor").getAsBoolean() ? 0xFF5BD68A : 0xFFB0B0B8)
                    );
                StreamChat.add(new StreamChat.Line(StreamChat.Source.YOUTUBE, name, color, text, System.currentTimeMillis(), StreamChat.Kind.MESSAGE));
            } else {
                String who = !type.equals("superChatEvent") && !type.equals("superStickerEvent") ? "" : name + ": ";
                StreamChat.add(new StreamChat.Line(StreamChat.Source.YOUTUBE, "", 0, who + text, System.currentTimeMillis(), StreamChat.Kind.EVENT));
            }
        }
    }

    private static boolean mine(JsonObject author) {
        return !myChannelId.isEmpty() && myChannelId.equals(Web.str(author, "channelId", ""));
    }

    public static String send(String text) {
        if (state != State.CONNECTED) {
            return "YouTube chat isn't connected";
        }

        if (!Google.signedIn()) {
            return "Sign in to Google to send on YouTube";
        }

        JsonObject snippet = new JsonObject();
        snippet.addProperty("liveChatId", liveChatId);
        snippet.addProperty("type", "textMessageEvent");
        JsonObject details = new JsonObject();
        details.addProperty("messageText", text.length() > 200 ? text.substring(0, 200) : text);
        snippet.add("textMessageDetails", details);
        JsonObject body = new JsonObject();
        body.add("snippet", snippet);
        String shown = Google.accountName();
        StreamChat.add(new StreamChat.Line(StreamChat.Source.YOUTUBE, shown, 0xFFFFD54F, text, System.currentTimeMillis(), StreamChat.Kind.MINE));
        Google.post("liveChat/messages?part=snippet", body.toString(), r -> {
            if (r.ok()) {
                myChannelId = Web.str(Web.obj(r.json(), "snippet"), "authorChannelId", myChannelId);
            } else {
                StreamChat.note("YouTube didn't send that: " + r.error());
            }
        });
        return null;
    }

    public enum State {
        OFF,
        FINDING,
        WAITING_FOR_STREAM,
        CONNECTED;
    }
}
