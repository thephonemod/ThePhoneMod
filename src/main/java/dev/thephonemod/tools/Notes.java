package dev.thephonemod.tools;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public final class Notes {
    public static final int MAX_LENGTH = 4000;
    private static List<Note> notes;

    private Notes() {
    }

    public static Path folder() {
        return Config.dataDir().resolve("notes");
    }

    public static List<Note> all() {
        if (notes == null) {
            load();
        }

        notes.sort(Comparator.<Note>comparingLong(n -> n.updated).reversed());
        return notes;
    }

    private static void load() {
        notes = new ArrayList<>();

        try {
            Files.createDirectories(folder());

            try (Stream<Path> s = Files.list(folder())) {
                for (Path p : s.toList()) {
                    String name = p.getFileName().toString();
                    if (name.endsWith(".txt")) {
                        try {
                            long id = Long.parseLong(name.substring(0, name.length() - 4));
                            String text = Files.readString(p, StandardCharsets.UTF_8);
                            if (text.length() > 4000) {
                                text = text.substring(0, 4000);
                            }

                            notes.add(new Note(id, text, Files.getLastModifiedTime(p).toMillis()));
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
            }
        } catch (IOException e) {
            ThePhoneMod.LOG.warn("The Phone Mod: couldn't read notes", e);
        }
    }

    public static void reload() {
        notes = null;
    }

    public static void debugReload() {
        reload();
    }

    public static Note create() {
        all();
        long id = System.currentTimeMillis();

        for (Note n : notes) {
            if (n.id >= id) {
                id = n.id + 1L;
            }
        }

        Note n = new Note(id, "", System.currentTimeMillis());
        notes.add(n);
        return n;
    }

    public static Note get(long id) {
        for (Note n : all()) {
            if (n.id == id) {
                return n;
            }
        }

        return null;
    }

    public static void save(Note n, String text) {
        if (!text.equals(n.text) || !Files.exists(file(n))) {
            n.text = text;
            n.updated = System.currentTimeMillis();
            if (text.isBlank()) {
                delete(n);
            } else {
                try {
                    Files.createDirectories(folder());
                    Files.writeString(file(n), text, StandardCharsets.UTF_8);
                } catch (IOException e) {
                    ThePhoneMod.LOG.warn("The Phone Mod: couldn't save a note", e);
                }
            }
        }
    }

    public static void delete(Note n) {
        all().remove(n);

        try {
            Files.deleteIfExists(file(n));
        } catch (IOException e) {
            ThePhoneMod.LOG.warn("The Phone Mod: couldn't delete a note", e);
        }
    }

    private static Path file(Note n) {
        return folder().resolve(n.id + ".txt");
    }

    public static final class Note {
        public final long id;
        public String text;
        public long updated;

        Note(long id, String text, long updated) {
            this.id = id;
            this.text = text;
            this.updated = updated;
        }

        public String title() {
            String t = this.text.strip();
            int nl = t.indexOf('\n');
            t = nl < 0 ? t : t.substring(0, nl).strip();
            return t.isEmpty() ? "New note" : t;
        }

        public String preview() {
            String t = this.text.strip();
            int nl = t.indexOf('\n');
            return nl < 0 ? "" : t.substring(nl + 1).strip().replace('\n', ' ');
        }
    }
}
