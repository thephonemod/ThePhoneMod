package dev.thephonemod.relay;

import java.io.IOException;
import java.util.Locale;

public final class Start {
    private Start() {
    }

    public static void main(String[] args) throws IOException {
        if (System.getProperty("thephonemod.platformThreads") == null && System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            System.setProperty("thephonemod.platformThreads", "true");
        }

        RelayServer.main(args);
    }
}
