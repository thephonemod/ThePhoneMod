package dev.thephonemod.music;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class MusicLibrary {
    public static final String YT = "yt";
    public static final String SC = "sc";
    public static final String SP = "sp";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_SEARCHES = 8;
    private static final int MAX_ITEMS = 500;
    private static Saved saved;
    private static boolean memoryOnly;

    private MusicLibrary() {
    }

    private static Path file() {
        return Config.dataDir().resolve("music.json");
    }

    private static Saved saved() {
        if (saved != null) {
            return saved;
        }

        saved = new Saved();
        if (memoryOnly) {
            return saved;
        }

        try {
            Path f = file();
            if (Files.exists(f)) {
                Saved s = (Saved)GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Saved.class);
                if (s != null) {
                    if (s.searchesYt != null) {
                        saved.searchesYt = s.searchesYt;
                    }

                    if (s.searchesSp != null) {
                        saved.searchesSp = s.searchesSp;
                    }

                    if (s.liked != null) {
                        saved.liked = s.liked;
                    }

                    if (s.playlists != null) {
                        saved.playlists = s.playlists;
                    }
                }
            }
        } catch (Exception e) {
            ThePhoneMod.LOG.warn("The Phone Mod: couldn't read music.json", e);
        }

        saved.searchesYt.removeIf(sx -> sx == null || sx.isBlank());
        saved.searchesSp.removeIf(sx -> sx == null || sx.isBlank());
        saved.liked.removeIf(i -> i == null || i.id() == null || i.kind() == null);
        saved.playlists.removeIf(px -> px == null || px.name == null);
        boolean spotify = saved.liked.removeIf(i -> "sp".equals(i.kind())) | saved.playlists.removeIf(px -> "sp".equals(px.kind));

        for (Playlist p : saved.playlists) {
            if (p.items == null) {
                p.items = new ArrayList<>();
            }

            if (p.kind == null) {
                p.kind = "yt";
            }

            p.items.removeIf(i -> i == null || i.id() == null);
        }

        if (spotify) {
            save();
        }

        return saved;
    }

    private static void save() {
        if (!memoryOnly) {
            try {
                Files.createDirectories(file().getParent());
                Files.writeString(file(), GSON.toJson(saved()), StandardCharsets.UTF_8);
            } catch (Exception e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't save music.json", e);
            }
        }
    }

    public static void bringIn(Path other) {
        try {
            Saved s = Files.isRegularFile(other) ? GSON.fromJson(Files.readString(other, StandardCharsets.UTF_8), Saved.class) : null;
            if (s != null) {
                if (s.liked != null) {
                    for (Item i : s.liked) {
                        if (i != null && i.id() != null && i.kind() != null && !isLiked(i.kind(), i.id()) && saved().liked.size() < 500) {
                            saved().liked.add(i);
                        }
                    }
                }

                if (s.playlists != null) {
                    for (Playlist p : s.playlists) {
                        if (p != null && p.name != null && p.items != null && saved().playlists.stream().noneMatch(o -> o.name.equals(p.name) && o.made == p.made)) {
                            p.items.removeIf(i -> i == null || i.id() == null);
                            p.kind = p.kind == null ? "yt" : p.kind;
                            saved().playlists.add(p);
                        }
                    }
                }

                save();
            }
        } catch (Exception e) {
            ThePhoneMod.LOG.warn("The Phone Mod: couldn't bring music over", e);
        }
    }

    private static List<String> searchList(String kind) {
        return kind.equals("sp") ? saved().searchesSp : saved().searchesYt;
    }

    public static List<String> searches(String kind) {
        return searchList(kind);
    }

    public static void searched(String kind, String q) {
        String s = q.strip();
        if (!s.isEmpty()) {
            List<String> l = searchList(kind);
            l.removeIf(o -> o.equalsIgnoreCase(s));
            l.add(0, s);

            while (l.size() > 8) {
                l.remove(l.size() - 1);
            }

            save();
        }
    }

    public static void clearSearches(String kind) {
        searchList(kind).clear();
        save();
    }

    public static List<Item> liked(String kind) {
        List<Item> out = new ArrayList<>();

        for (Item i : saved().liked) {
            if (i.kind().equals(kind)) {
                out.add(i);
            }
        }

        return out;
    }

    public static boolean isLiked(String kind, String id) {
        for (Item i : saved().liked) {
            if (i.kind().equals(kind) && i.id().equals(id)) {
                return true;
            }
        }

        return false;
    }

    public static boolean toggleLike(Item item) {
        List<Item> l = saved().liked;
        boolean had = l.removeIf(i -> i.kind().equals(item.kind()) && i.id().equals(item.id()));
        if (!had) {
            l.add(0, item);

            while (l.size() > 500) {
                l.remove(l.size() - 1);
            }
        }

        save();
        return !had;
    }

    public static List<Playlist> playlists(String kind) {
        List<Playlist> out = new ArrayList<>();

        for (Playlist p : saved().playlists) {
            if (p.kind.equals(kind)) {
                out.add(p);
            }
        }

        return out;
    }

    public static Playlist newPlaylist(String kind, String name) {
        Playlist p = new Playlist();
        p.kind = kind;
        p.name = name.strip().isEmpty() ? "My playlist" : name.strip();
        p.made = System.currentTimeMillis();
        saved().playlists.add(p);
        save();
        return p;
    }

    public static boolean add(Playlist p, Item item) {
        for (Item i : p.items) {
            if (i.id().equals(item.id())) {
                return false;
            }
        }

        if (p.items.size() >= 500) {
            return false;
        }

        p.items.add(item);
        save();
        return true;
    }

    public static void remove(Playlist p, int index) {
        if (index >= 0 && index < p.items.size()) {
            p.items.remove(index);
            save();
        }
    }

    public static void move(Playlist p, int index, int by) {
        int to = index + by;
        if (index >= 0 && index < p.items.size() && to >= 0 && to < p.items.size()) {
            p.items.add(to, p.items.remove(index));
            save();
        }
    }

    public static void rename(Playlist p, String name) {
        if (!name.strip().isEmpty()) {
            p.name = name.strip();
            save();
        }
    }

    public static void delete(Playlist p) {
        saved().playlists.remove(p);
        save();
    }

    public static void debugMemoryOnly() {
        if (System.getProperty("thephonemod.selftest") != null) {
            memoryOnly = true;
            saved = new Saved();
        }
    }

    public static void debugRestore() {
        memoryOnly = false;
        saved = null;
    }

    public record Item(String kind, String id, String title, String artist, String thumb) {
        public static Item of(Music.Track t) {
            return new Item("yt", t.id(), t.title(), t.artist(), t.thumb());
        }

        public Music.Track track() {
            return new Music.Track(this.id, this.title, this.artist, this.thumb);
        }
    }

    public static final class Playlist {
        public String kind = "yt";
        public String name = "";
        public List<Item> items = new ArrayList<>();
        public long made;
    }

    private static final class Saved {
        List<String> searchesYt = new ArrayList<>();
        List<String> searchesSp = new ArrayList<>();
        List<Item> liked = new ArrayList<>();
        List<Playlist> playlists = new ArrayList<>();
    }
}
