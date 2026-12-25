package dev.thephonemod.web;

import dev.thephonemod.Config;
import java.net.IDN;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

public final class Address {
    public record Finder(String key, String name, String query, String suggest) {
    }

    public static final List<Finder> FINDERS = List.of(
        new Finder("google", "Google", "https://www.google.com/search?q=", "https://suggestqueries.google.com/complete/search?client=firefox&hl=en&q="),
        new Finder("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=", "https://duckduckgo.com/ac/?type=list&q="),
        new Finder("bing", "Bing", "https://www.bing.com/search?q=", "https://api.bing.com/osjson.aspx?query="),
        new Finder("yahoo", "Yahoo", "https://search.yahoo.com/search?p=", "https://duckduckgo.com/ac/?type=list&q="),
        new Finder("ecosia", "Ecosia", "https://www.ecosia.org/search?q=", "https://ac.ecosia.org/autocomplete?type=list&q=")
    );

    private Address() {
    }

    public static Finder finder() {
        String k = Config.opt("safari.search", "google");
        return FINDERS.stream().filter(f -> f.key().equals(k)).findFirst().orElse(FINDERS.get(0));
    }

    public static boolean web(String url) {
        return url != null && (url.regionMatches(true, 0, "http://", 0, 7) || url.regionMatches(true, 0, "https://", 0, 8));
    }

    public static String searchFor(String what) {
        return finder().query() + URLEncoder.encode(what.strip(), StandardCharsets.UTF_8);
    }

    public static String typed(String text) {
        String s = text.strip();
        if (s.isEmpty() || s.contains(" ")) {
            return null;
        }

        if (web(s)) {
            return s;
        }

        if (s.matches("(?i)(localhost|\\[[0-9a-f:]+]|\\d{1,3}(\\.\\d{1,3}){3})(:\\d{1,5})?([/?#].*)?")) {
            return "http://" + s;
        }

        // A name with an ending of letters, like minecraft.wiki. Things like 3.14 and e.g. are not
        if (s.matches("(?iU)[\\w-]+(\\.[\\w-]+)*\\.[\\p{L}]{2,24}\\.?(:\\d{1,5})?([/?#].*)?") && !s.contains("@")) {
            return "https://" + s;
        }

        return null;
    }

    public static String host(String url) {
        String h = fullHost(url);
        return h.startsWith("www.") ? h.substring(4) : h;
    }

    public static String fullHost(String url) {
        if (url == null) {
            return "";
        }

        String h = null;
        try {
            h = URI.create(url).getHost();
        } catch (IllegalArgumentException ignored) {
        }

        if (h == null) {
            int a = url.indexOf("://");
            if (a < 0) {
                return url;
            }

            int end = a + 3;

            while (end < url.length() && "/?#".indexOf(url.charAt(end)) < 0) {
                end++;
            }

            h = url.substring(url.lastIndexOf('@', end) > a ? url.lastIndexOf('@', end) + 1 : a + 3, end).replaceFirst(":\\d+$", "");
        }

        return h.toLowerCase(Locale.ROOT);
    }

    // Host only. Punycode stays visible so lookalike domains stand out.
    public static String shown(String url) {
        if (url == null || url.isEmpty()) {
            return "";
        }

        if (!web(url)) {
            return url.length() > 60 ? url.substring(0, 60) : url;
        }

        String h = host(url);
        if (h.contains("xn--")) {
            String nice = IDN.toUnicode(h);
            if (nice.codePoints().allMatch(c -> c < 0x250)) {
                return nice;
            }
        }

        return h;
    }

    public static String search(String url) {
        if (!web(url)) {
            return null;
        }

        for (Finder f : FINDERS) {
            String start = f.query();
            int q = start.indexOf('?');
            String site = host(start);
            String path = start.substring(start.indexOf('/', 8), q);
            if (host(url).equals(site) && (path.equals("/") || url.contains(path))) {
                String name = start.substring(q + 1);
                int from = url.indexOf('?');

                while (from >= 0 && from < url.length()) {
                    if (url.startsWith(name, from + 1)) {
                        int end = from + 1 + name.length();
                        int stop = end;

                        while (stop < url.length() && url.charAt(stop) != '&' && url.charAt(stop) != '#') {
                            stop++;
                        }

                        try {
                            String s = URLDecoder.decode(url.substring(end, stop), StandardCharsets.UTF_8);
                            return s.isBlank() ? null : s;
                        } catch (IllegalArgumentException e) {
                            return null;
                        }
                    }

                    from = url.indexOf('&', from + 1);
                }
            }
        }

        return null;
    }

    public static boolean same(String a, String b) {
        return plain(a).equals(plain(b));
    }

    public static String plain(String u) {
        String s = u == null ? "" : u.replaceFirst("(?i)^https?://(www\\.)?", "");
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
