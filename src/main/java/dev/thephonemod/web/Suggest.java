package dev.thephonemod.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.thephonemod.Config;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Suggest {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4L)).followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final Map<String, List<String>> known = new LinkedHashMap<>(32, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, List<String>> e) {
            return this.size() > 80;
        }
    };
    private static String asked = "";
    private static long askedAt;
    private static List<String> latest = List.of();

    private Suggest() {
    }

    public static boolean on() {
        return Config.flag("safari.suggest", true);
    }

    public static List<String> searches(String text) {
        String t = text.strip();
        if (t.isEmpty() || !on() || t.length() > 80 || Address.web(t)) {
            return List.of();
        }

        String key = Address.finder().key() + "|" + t.toLowerCase(Locale.ROOT);
        synchronized (known) {
            List<String> l = known.get(key);
            if (l != null) {
                latest = l;
                return l;
            }
        }

        long now = System.currentTimeMillis();
        if (!key.equals(asked) && now - askedAt > 90L) {
            asked = key;
            askedAt = now;
            ask(key, t);
        }

        String low = t.toLowerCase(Locale.ROOT);
        return latest.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(low)).toList();
    }

    private static void ask(String key, String t) {
        try {
            HttpRequest r = HttpRequest.newBuilder(URI.create(Address.finder().suggest() + URLEncoder.encode(t, StandardCharsets.UTF_8)))
                .timeout(Duration.ofSeconds(5L))
                .header("User-Agent", "Mozilla/5.0")
                .build();
            HTTP.sendAsync(r, BodyHandlers.ofByteArray()).thenAccept(res -> {
                List<String> out = new ArrayList<>();
                if (res.statusCode() == 200) {
                    String type = res.headers().firstValue("Content-Type").orElse("");
                    Charset c = type.toLowerCase(Locale.ROOT).contains("8859-1") ? StandardCharsets.ISO_8859_1 : StandardCharsets.UTF_8;
                    JsonElement e = JsonParser.parseString(new String(res.body(), c));
                    if (e.isJsonArray() && e.getAsJsonArray().size() > 1 && e.getAsJsonArray().get(1).isJsonArray()) {
                        JsonArray a = e.getAsJsonArray().get(1).getAsJsonArray();

                        for (int i = 0; i < Math.min(10, a.size()); i++) {
                            if (a.get(i).isJsonPrimitive()) {
                                out.add(a.get(i).getAsString());
                            }
                        }
                    }
                }

                synchronized (known) {
                    known.put(key, out);
                }
            }).exceptionally(e -> {
                synchronized (known) {
                    known.put(key, List.of());
                }

                return null;
            });
        } catch (RuntimeException ignored) {
        }
    }

    public record Page(WebStore.Entry entry, boolean kept) {
    }

    public static List<Page> pages(String text, int max) {
        String t = text.strip().toLowerCase(Locale.ROOT);
        if (t.isEmpty()) {
            return List.of();
        }

        String[] words = t.split("\\s+");
        Map<String, Object[]> found = new LinkedHashMap<>();

        for (WebStore.Shelf s : WebStore.Shelf.values()) {
            for (WebStore.Entry e : WebStore.list(s)) {
                score(found, e, words, t, 12.0, true);
            }
        }

        long now = System.currentTimeMillis();

        for (WebStore.Entry e : WebStore.visits()) {
            if (Address.search(e.url()) == null) {
                score(found, e, words, t, 3.0 / (1.0 + (now - e.at()) / 8.64E7), false);
            }
        }

        return found.values().stream().sorted((a, b) -> Double.compare((Double)b[1], (Double)a[1])).limit(max).map(a -> new Page((WebStore.Entry)a[0], (Boolean)a[2])).toList();
    }

    private static void score(Map<String, Object[]> found, WebStore.Entry e, String[] words, String typed, double worth, boolean kept) {
        String url = Address.plain(e.url()).toLowerCase(Locale.ROOT);
        String title = e.name().toLowerCase(Locale.ROOT);
        double s = 0.0;

        for (String w : words) {
            int i = title.indexOf(w);
            if (url.startsWith(w)) {
                s += 40.0;
            } else if (i == 0 || i > 0 && !Character.isLetterOrDigit(title.charAt(i - 1))) {
                s += 14.0;
            } else if (w.length() > 1 && (url.contains(w) || i > 0)) {
                s += 4.0;
            } else {
                return;
            }
        }

        s += worth - Math.min(8.0, url.chars().filter(c -> c == '/').count() * 2.0);
        double sum = s;
        found.merge(url, new Object[]{e, sum, kept}, (a, b) -> new Object[]{a[0], Math.max((Double)a[1], (Double)b[1]) + 1.5, (Boolean)a[2] || (Boolean)b[2]});
    }

    public static String finish(String text) {
        String t = text.strip().toLowerCase(Locale.ROOT);
        if (t.length() < 2 || t.contains(" ")) {
            return null;
        }

        for (Page p : pages(t, 3)) {
            String h = Address.host(p.entry().url());
            if (h.startsWith(t)) {
                return h;
            }
        }

        return null;
    }
}
