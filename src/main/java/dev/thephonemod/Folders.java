package dev.thephonemod;

import dev.thephonemod.compat.Loader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Folders {
    private static final Logger LOG = LoggerFactory.getLogger("The Phone Mod");
    private static final String NAME = "the-phone-mod";
    private static final String OLD = "phonelink";
    public static final Path SETTINGS = copied(config(NAME + ".properties"), config(OLD + ".properties"));
    public static final Path DATA = copied(config(NAME), config(OLD));
    private static Path browser;

    private Folders() {
    }

    private static Path config(String name) {
        return Loader.config().resolve(name);
    }

    // The built-in browser. It is some 600 MB, so an old one is moved and not copied
    public static synchronized Path browser() {
        if (browser == null) {
            Path game = Loader.game();
            Path now = game.resolve(NAME + "-browser");
            Path old = game.resolve(OLD + "-browser");
            browser = now;
            if (!Files.exists(now) && Files.isDirectory(old)) {
                try {
                    Files.move(old, now);
                } catch (IOException e) {
                    LOG.info("The Phone Mod: still using the browser in {}: {}", old, e.toString());
                    browser = old;
                }
            }
        }

        return browser;
    }

    // Keys chosen before the rename are in options.txt under their old names
    public static void renameKeys() {
        Path file = Loader.game().resolve("options.txt");
        try {
            String all = Files.exists(file) ? Files.readString(file, StandardCharsets.ISO_8859_1) : "";
            if (all.contains("key_key." + OLD + ".") && !all.contains("key_key.thephonemod.")) {
                Path part = file.resolveSibling("options.txt.part");
                Files.writeString(part, all.replace("key_key." + OLD + ".", "key_key.thephonemod."), StandardCharsets.ISO_8859_1);
                Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LOG.warn("The Phone Mod: couldn't take over the old key settings", e);
        }
    }

    public static Path dataIn(Path game) {
        Path now = game.resolve("config").resolve(NAME);
        return Files.isDirectory(now) ? now : game.resolve("config").resolve(OLD);
    }

    public static Path settingsIn(Path game) {
        Path now = game.resolve("config").resolve(NAME + ".properties");
        return Files.exists(now) ? now : game.resolve("config").resolve(OLD + ".properties");
    }

    // The old folder stays in use unless everything was copied
    private static Path copied(Path now, Path old) {
        if (Files.exists(now) || !Files.exists(old)) {
            return now;
        }

        Path part = now.resolveSibling(now.getFileName() + ".part");

        try {
            delete(part);
            try (Stream<Path> all = Files.walk(old)) {
                for (Path from : (Iterable<Path>)all::iterator) {
                    Files.copy(from, part.resolve(old.relativize(from).toString()), StandardCopyOption.COPY_ATTRIBUTES);
                }
            }

            try {
                Files.move(part, now, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(part, now);
            }

            LOG.info("The Phone Mod: copied {} to {}", old.getFileName(), now.getFileName());
            return now;
        } catch (IOException | java.io.UncheckedIOException e) {
            LOG.warn("The Phone Mod: couldn't copy {}, so it stays in use", old, e);

            try {
                delete(part);
            } catch (IOException ignored) {
            }

            return old;
        }
    }

    private static void delete(Path what) throws IOException {
        if (Files.exists(what)) {
            try (Stream<Path> all = Files.walk(what)) {
                for (Path p : (Iterable<Path>)all.sorted(Comparator.reverseOrder())::iterator) {
                    Files.delete(p);
                }
            }
        }
    }
}
