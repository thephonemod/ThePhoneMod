package dev.thephonemod.web;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Downloads {
    public static final class Item {
        public final String name;
        public final Path path;
        final String url;
        int id = -1;
        public long done;
        public long size;
        // 0 busy, 1 done, 2 stopped
        public int state;
        public final long at = System.currentTimeMillis();

        Item(String name, Path path, String url, long size) {
            this.name = name;
            this.path = path;
            this.url = url;
            this.size = size;
        }
    }

    private static final List<Item> items = new ArrayList<>();
    private static final List<Tab> closing = new ArrayList<>();
    public static long changedAt;

    private Downloads() {
    }

    public static List<Item> items() {
        return items;
    }

    public static Path folder() {
        Path home = Path.of(System.getProperty("user.home", "."));
        Path d = home.resolve("Downloads");
        return Files.isDirectory(d) ? d : home;
    }

    static String clean(String name) {
        String n = name == null ? "" : name.replace('\\', '/');
        n = n.substring(n.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}:*?\"<>|]", "_").strip().replaceFirst("^\\.+", "").replaceFirst("[. ]+$", "");
        if (n.isEmpty() || n.matches("(?i)(con|prn|aux|nul|com\\d|lpt\\d)(\\..*)?")) {
            n = "download" + (n.isEmpty() ? "" : "_" + n);
        }

        return n.length() > 120 ? n.substring(0, 80) + n.substring(n.length() - 40) : n;
    }

    static String start(String url, String name, long size) {
        Path dir = folder();
        Path to = dir.resolve(name);
        int dot = name.lastIndexOf('.');
        String a = dot > 0 ? name.substring(0, dot) : name;
        String b = dot > 0 ? name.substring(dot) : "";

        for (int i = 1; Files.exists(to) && i < 1000; i++) {
            to = dir.resolve(a + " (" + i + ")" + b);
        }

        items.add(0, new Item(to.getFileName().toString(), to, url, size));
        changedAt = System.currentTimeMillis();
        return to.toAbsolutePath().toString();
    }

    static void progress(int id, String url, String path, long done, long size, int state) {
        for (Item i : items) {
            if (i.id == id || i.id < 0 && (path != null && !path.isEmpty() ? i.path.toString().equals(path) : i.url.equals(url))) {
                i.id = id;
                i.done = done;
                i.size = size > 0L ? size : i.size;
                if (i.state != state) {
                    changedAt = System.currentTimeMillis();
                }

                i.state = state;
                break;
            }
        }

        if (state != 0 && !closing.isEmpty() && items.stream().noneMatch(i -> i.state == 0)) {
            List<Tab> l = new ArrayList<>(closing);
            closing.clear();
            l.forEach(Safari::close);
        }
    }

    // CEF ties a download to its browser, so the tab stays alive until it finishes
    static void closeAfter(Tab t, boolean now) {
        if (now) {
            Safari.close(t);
        } else {
            closing.add(t);
        }
    }

    static boolean hides(Tab t) {
        return closing.contains(t);
    }

    public static boolean busy() {
        return items.stream().anyMatch(i -> i.state == 0);
    }

    public static float progress() {
        long d = 0L;
        long s = 0L;

        for (Item i : items) {
            if (i.state == 0) {
                d += i.done;
                s += Math.max(i.size, i.done);
            }
        }

        return s <= 0L ? 0.0F : (float)((double)d / s);
    }

    public static String size(long bytes) {
        if (bytes <= 0L) {
            return "";
        }

        double v = bytes;
        String[] units = {"bytes", "KB", "MB", "GB"};
        int u = 0;

        while (v >= 1000.0 && u < 3) {
            v /= 1000.0;
            u++;
        }

        return u == 0 ? bytes + " bytes" : String.format(Locale.ROOT, v < 10.0 ? "%.1f %s" : "%.0f %s", v, units[u]);
    }
}
