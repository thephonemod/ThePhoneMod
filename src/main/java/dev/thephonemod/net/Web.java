package dev.thephonemod.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpRequest.Builder;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

public final class Web {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).followRedirects(Redirect.NORMAL).build();
    private static final int MAX_BODY = 2097152;

    private Web() {
    }

    public static void get(String url, Map<String, String> headers, Consumer<Reply> done) {
        Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15L)).GET();
        headers.forEach(b::header);
        send(b.build(), done);
    }

    public static void post(String url, String contentType, String body, Map<String, String> headers, Consumer<Reply> done) {
        Builder b = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(15L))
            .header("Content-Type", contentType)
            .POST(BodyPublishers.ofString(body));
        headers.forEach(b::header);
        send(b.build(), done);
    }

    public static void request(String method, String url, String json, Map<String, String> headers, Consumer<Reply> done) {
        Builder b = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(15L))
            .method(method, json.isEmpty() ? BodyPublishers.noBody() : BodyPublishers.ofString(json));
        if (!json.isEmpty()) {
            b.header("Content-Type", "application/json");
        }

        headers.forEach(b::header);
        send(b.build(), done);
    }

    private static void send(HttpRequest req, Consumer<Reply> done) {
        HTTP.sendAsync(req, BodyHandlers.ofByteArray()).whenComplete((res, err) -> {
            Reply r;
            if (err != null) {
                r = new Reply(0, "No connection");
            } else {
                byte[] b = res.body();
                r = new Reply(res.statusCode(), new String(b, 0, Math.min(b.length, 2097152), StandardCharsets.UTF_8));
            }

            Minecraft.getInstance().execute(() -> done.accept(r));
        });
    }

    public static void bytes(String url, int max, Consumer<byte[]> done) {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15L)).GET().build();
        HTTP.sendAsync(req, BodyHandlers.ofByteArray())
            .whenComplete((res, err) -> done.accept(err == null && res.statusCode() == 200 && ((byte[])res.body()).length <= max ? res.body() : null));
    }

    public static String form(Map<String, String> fields) {
        StringJoiner j = new StringJoiner("&");
        fields.forEach((k, v) -> j.add(enc(k) + "=" + enc(v)));
        return j.toString();
    }

    public static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    public static JsonObject json(String text) {
        try {
            JsonElement e = JsonParser.parseString(text);
            return e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
        } catch (RuntimeException e) {
            return new JsonObject();
        }
    }

    public static String str(JsonObject o, String key, String fallback) {
        JsonElement e = o == null ? null : o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : fallback;
    }

    public static long num(JsonObject o, String key, long fallback) {
        try {
            JsonElement e = o == null ? null : o.get(key);
            return e != null && e.isJsonPrimitive() ? e.getAsLong() : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static JsonObject obj(JsonObject o, String key) {
        JsonElement e = o == null ? null : o.get(key);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
    }

    public static JsonArray arr(JsonObject o, String key) {
        JsonElement e = o == null ? null : o.get(key);
        return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
    }

    public record Reply(int status, String body) {
        public boolean ok() {
            return this.status >= 200 && this.status < 300;
        }

        public JsonObject json() {
            return Web.json(this.body);
        }

        public String error() {
            if (this.status == 0) {
                return this.body;
            } else {
                JsonObject j = this.json();
                JsonElement e = j.get("error");
                if (e != null && e.isJsonObject()) {
                    return Web.str(e.getAsJsonObject(), "message", "error " + this.status);
                } else {
                    String desc = Web.str(j, "error_description", Web.str(j, "message", ""));
                    if (!desc.isEmpty()) {
                        return desc;
                    } else {
                        return e != null && e.isJsonPrimitive() ? e.getAsString() : "error " + this.status;
                    }
                }
            }
        }
    }
}
