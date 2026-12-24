package dev.phonelink.relay;

import dev.phonelink.proto.Proto;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

public final class Hosted {
    private static final Set<String> NOT_HERE = Set.of("stop", "exit", "quit");
    private final RelayServer relay;
    private volatile boolean ended;
    private volatile Throwable failure;

    private Hosted(RelayServer relay) {
        this.relay = relay;
    }

    public static Hosted start(int port, Path folder, int historyDays, int storeMb, boolean checkPlayers, Consumer<String> log) throws IOException {
        Files.createDirectories(folder);
        RelayCore.sink = line -> log.accept(line.replace("PhoneLink", "The Phone Mod"));
        RelayServer relay = new RelayServer(
            port, checkPlayers, folder.resolve("phonelink-relay.dat"), folder.resolve("phonelink-relay.key"), historyDays, folder.resolve("updates")
        );
        relay.hosted = true;
        relay.storeBudget = (long)Math.max(16, storeMb) << 20;
        Hosted h = new Hosted(relay);
        Thread t = new Thread(() -> {
            try {
                relay.run();
            } catch (Throwable e) {
                if (!relay.hostedDone) {
                    h.failure = e;
                }
            } finally {
                h.ended = true;
            }
        }, "phone-relay");
        t.setDaemon(true);
        t.start();
        return h;
    }

    public boolean running() {
        return !this.ended && this.relay.listening != null;
    }

    public Throwable failure() {
        return this.failure;
    }

    public boolean ended() {
        return this.ended;
    }

    public int online() {
        return this.relay.online.size();
    }

    public String key() {
        return this.relay.publicKey();
    }

    public List<String> command(String line) {
        String word = line.strip().split("\\s+")[0].toLowerCase(Locale.ROOT);
        if (NOT_HERE.contains(word)) {
            return List.of("The relay stops and starts with the server.");
        }

        List<String> said = new ArrayList<>();
        RelayCore.capture.set(said);

        try {
            this.relay.command(line.strip());
        } catch (Exception e) {
            said.add("That didn't work: " + e);
        } finally {
            RelayCore.capture.remove();
        }

        said.replaceAll(l -> l.replace("PhoneLink", "The Phone Mod"));
        return said;
    }

    public void stop() {
        this.relay.endHosted();
    }

    public static String shortKey(String hex) {
        return Proto.Secure.shortFingerprint(Proto.Secure.fingerprint(Proto.Secure.unhex(hex)));
    }
}
