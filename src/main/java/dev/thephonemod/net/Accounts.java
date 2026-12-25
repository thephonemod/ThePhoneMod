package dev.thephonemod.net;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Properties;

public final class Accounts {
    private static Properties props;

    private Accounts() {
    }

    private static Path file() {
        return Config.dataDir().resolve("accounts.properties");
    }

    private static Properties props() {
        if (props == null) {
            props = new Properties();
            Path f = file();
            if (Files.exists(f)) {
                try (Reader in = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    props.load(in);
                } catch (IOException e) {
                    ThePhoneMod.LOG.warn("The Phone Mod: couldn't read the saved sign-ins", e);
                }
            }
        }

        return props;
    }

    public static String get(String key) {
        return props().getProperty(key, "");
    }

    public static void set(String key, String value) {
        if (value != null && !value.isEmpty()) {
            props().setProperty(key, value);
        } else {
            props().remove(key);
        }

        save();
    }

    private static void save() {
        Path f = file();

        try {
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling("accounts.properties.tmp");
            Files.deleteIfExists(tmp);
            if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
                Files.createFile(tmp);
            } else {
                Files.createFile(tmp, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            }

            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                props().store(w, "The Phone Mod sign-ins (private: don't share this file)");
            }

            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            ThePhoneMod.LOG.warn("The Phone Mod: couldn't save the sign-ins", e);
        }
    }
}
