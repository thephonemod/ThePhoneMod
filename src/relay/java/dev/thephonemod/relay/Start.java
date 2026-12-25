package dev.thephonemod.relay;

import java.io.IOException;
import java.util.Locale;

public final class Start {
    private Start() {
    }

    public static void main(String[] args) throws IOException {
        // On Windows virtual threads can miss a socket becoming writable again and hang on large sends
        if (System.getProperty("thephonemod.platformThreads") == null && System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            System.setProperty("thephonemod.platformThreads", "true");
        }

        RelayServer.main(args);
    }
}
