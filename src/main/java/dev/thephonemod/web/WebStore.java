package dev.thephonemod.web;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class WebStore {
    private static final int MAX_VISITS = 1500;
    private static final List<Entry> STARTERS = List.of(
        new Entry("https://www.google.com/", "Google", 0L),
        new Entry("https://m.youtube.com/", "YouTube", 0L),
        new Entry("https://en.wikipedia.org/", "Wikipedia", 0L),
        new Entry("https://minecraft.wiki/", "Minecraft Wiki", 0L),
        new Entry("https://modrinth.com/mods", "Modrinth", 0L),
        new Entry("https://www.reddit.com/r/Minecraft/", "r/Minecraft", 0L),
        new Entry("https://www.curseforge.com/minecraft", "CurseForge", 0L),
        new Entry("https://www.planetminecraft.com/", "Planet MC", 0L)
    );
    private static final ScheduledExecutorService WRITER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod Safari files");
        t.setDaemon(true);
        return t;
    });
    private static final Map<String, Runnable> waiting = new HashMap<>();
    private static Saved saved;

    private WebStore() {
    }

    public record Entry(String url, String title, long at) {
        public String name() {
            return this.title == null || this.title.isBlank() ? Address.host(this.url) : this.title;
        }
    }

    private static final class Saved {
        List<Entry> bookmarks = new ArrayList<>();
        List<Entry> visits = new ArrayList<>();
        List<String> micAllowed = new ArrayList<>();
        List<String> micBlocked = new ArrayList<>();
        List<Entry> favorites;
        List<Entry> reading = new ArrayList<>();
        Map<String, Double> zoom = new HashMap<>();
        Set<String> desktop = new HashSet<>();
    }

    private static Path file(String name) {
        return Config.dataDir().resolve(name);
    }

    private static Saved all() {
        if (saved == null) {
            Path f = file("web.json");
            Saved s = null;
            if (Files.isRegularFile(f)) {
                try {
                    s = new Gson().fromJson(Files.readString(f, StandardCharsets.UTF_8), Saved.class);
                } catch (Exception e) {
                    ThePhoneMod.LOG.warn("The Phone Mod: couldn't read Safari's bookmarks and history", e);
                    try {
                        Files.copy(f, f.resolveSibling("web-unreadable.json"), StandardCopyOption.REPLACE_EXISTING);
                    } catch (Exception ignored) {
                    }
                }
            }

            boolean fresh = s == null;
            if (fresh) {
                s = new Saved();
            }

            s.bookmarks = clean(s.bookmarks);
            s.visits = clean(s.visits);
            s.reading = clean(s.reading);
            s.micAllowed = s.micAllowed == null ? new ArrayList<>() : s.micAllowed;
            s.micBlocked = s.micBlocked == null ? new ArrayList<>() : s.micBlocked;
            s.zoom = s.zoom == null ? new HashMap<>() : s.zoom;
            s.desktop = s.desktop == null ? new HashSet<>() : s.desktop;
            if (fresh) {
                s.favorites = new ArrayList<>(STARTERS);
            } else if (s.favorites == null) {
                s.favorites = s.bookmarks;
                s.bookmarks = new ArrayList<>();
            } else {
                s.favorites = clean(s.favorites);
            }

            saved = s;
        }

        return saved;
    }

    private static List<Entry> clean(List<Entry> l) {
        List<Entry> out = new ArrayList<>();
        if (l != null) {
            for (Entry e : l) {
                if (e != null && e.url() != null && Address.web(e.url())) {
                    out.add(e);
                }
            }
        }

        return out;
    }

    private static void changed() {
        write("web.json", () -> new GsonBuilder().setPrettyPrinting().create().toJson(all()));
    }

    static void write(String name, java.util.function.Supplier<String> make) {
        synchronized (waiting) {
            boolean planned = waiting.put(name, () -> {
                String text = make.get();
                WRITER.execute(() -> writeNow(name, text));
            }) != null;
            if (!planned) {
                WRITER.schedule(() -> net.minecraft.client.Minecraft.getInstance().execute(() -> flush(name)), 1500L, TimeUnit.MILLISECONDS);
            }
        }
    }

    private static void flush(String name) {
        Runnable r;
        synchronized (waiting) {
            r = waiting.remove(name);
        }

        if (r != null) {
            r.run();
        }
    }

    public static void flush() {
        List<String> nameList;
        synchronized (waiting) {
            nameList = new ArrayList<>(waiting.keySet());
        }

        nameList.forEach(WebStore::flush);
        try {
            WRITER.submit(() -> {
            }).get(3L, TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
    }

    private static void writeNow(String name, String str) {
        try {
            Path f = file(name);
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(name + ".tmp");
            Files.writeString(tmp, str, StandardCharsets.UTF_8);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            ThePhoneMod.LOG.warn("The Phone Mod: couldn't save Safari's {}", name, e);
        }
    }

    static String read(String name) {
        try {
            Path f = file(name);
            return Files.isRegularFile(f) ? Files.readString(f, StandardCharsets.UTF_8) : null;
        } catch (Exception e) {
            return null;
        }
    }

    public enum Shelf {
        FAVORITES,
        BOOKMARKS,
        READING
    }

    public static List<Entry> list(Shelf s) {
        return switch (s) {
            case FAVORITES -> all().favorites;
            case BOOKMARKS -> all().bookmarks;
            case READING -> all().reading;
        };
    }

    public static boolean has(Shelf s, String url) {
        return list(s).stream().anyMatch(e -> Address.same(e.url(), url));
    }

    public static boolean add(Shelf s, String url, String heading) {
        if (!Address.web(url) || has(s, url)) {
            return false;
        }

        Entry e = new Entry(url, heading == null || heading.isBlank() ? Address.host(url) : heading.strip(), System.currentTimeMillis());
        if (s == Shelf.READING) {
            list(s).add(0, e);
        } else {
            list(s).add(e);
        }

        changed();
        return true;
    }

    public static void remove(Shelf s, String url) {
        if (list(s).removeIf(e -> Address.same(e.url(), url))) {
            changed();
        }
    }

    public static void rename(Shelf s, Entry e, String name) {
        int i = list(s).indexOf(e);
        if (i >= 0 && !name.isBlank()) {
            list(s).set(i, new Entry(e.url(), name.strip(), e.at()));
            changed();
        }
    }

    public static void move(Shelf s, int from, int to) {
        List<Entry> l = list(s);
        if (from >= 0 && from < l.size() && to >= 0 && to < l.size() && from != to) {
            l.add(to, l.remove(from));
            changed();
        }
    }

    public static List<Entry> visits() {
        return all().visits;
    }

    public static void visit(String url, String title) {
        if (!Address.web(url)) {
            return;
        }

        List<Entry> v = all().visits;
        String t = title == null ? "" : title.strip();
        long now = System.currentTimeMillis();
        if (!v.isEmpty() && v.get(0).url().equals(url)) {
            if (t.isEmpty() || t.equals(v.get(0).title())) {
                return;
            }

            v.set(0, new Entry(url, t, v.get(0).at()));
        } else {
            v.add(0, new Entry(url, t, now));

            while (v.size() > MAX_VISITS) {
                v.remove(v.size() - 1);
            }
        }

        changed();
    }

    public static void titled(String url, String heading) {
        List<Entry> v = all().visits;

        for (int i = 0; i < Math.min(12, v.size()); i++) {
            Entry e = v.get(i);
            if (e.url().equals(url)) {
                if (!heading.isBlank() && !heading.strip().equals(e.title())) {
                    v.set(i, new Entry(url, heading.strip(), e.at()));
                    changed();
                }

                return;
            }
        }
    }

    public static void forget(Entry e) {
        if (all().visits.remove(e)) {
            changed();
        }
    }

    public static void forgetSince(long tm) {
        if (all().visits.removeIf(e -> e.at() >= tm)) {
            changed();
        }
    }

    public static List<Entry> frequent(int max) {
        long since = System.currentTimeMillis() - 30L * 86400000L;
        Map<String, int[]> cnt = new LinkedHashMap<>();
        Map<String, Entry> best = new HashMap<>();

        for (Entry e : all().visits) {
            if (e.at() < since) {
                break;
            }

            if (Address.search(e.url()) == null) {
                String k = Address.host(e.url());
                cnt.computeIfAbsent(k, q -> new int[1])[0]++;
                Entry b = best.get(k);
                if (b == null || e.url().length() < b.url().length()) {
                    best.put(k, e);
                }
            }
        }

        Set<String> known = new HashSet<>();
        all().favorites.forEach(f -> known.add(Address.host(f.url())));
        return cnt.entrySet()
            .stream()
            .filter(e -> e.getValue()[0] >= 2 && !known.contains(e.getKey()))
            .sorted((a, b) -> b.getValue()[0] - a.getValue()[0])
            .limit(max)
            .map(e -> best.get(e.getKey()))
            .toList();
    }

    public static double zoom(String host) {
        return Math.max(0.5, Math.min(3.0, all().zoom.getOrDefault(host, 1.0)));
    }

    public static void zoom(String host, double z) {
        if (Math.abs(z - 1.0) < 0.01) {
            all().zoom.remove(host);
        } else {
            all().zoom.put(host, z);
        }

        changed();
    }

    public static boolean desktop(String host) {
        return all().desktop.contains(host);
    }

    public static void desktop(String host, boolean on) {
        if (on ? all().desktop.add(host) : all().desktop.remove(host)) {
            changed();
        }
    }

    public static Boolean mic(String host) {
        return all().micAllowed.contains(host) ? Boolean.TRUE : all().micBlocked.contains(host) ? Boolean.FALSE : null;
    }

    public static void mic(String host, Boolean allowed) {
        all().micAllowed.remove(host);
        all().micBlocked.remove(host);
        if (allowed != null) {
            (allowed ? all().micAllowed : all().micBlocked).add(host);
        }

        changed();
    }
}
