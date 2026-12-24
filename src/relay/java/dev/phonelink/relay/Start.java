package dev.phonelink.relay;

import java.io.IOException;
import java.io.PrintStream;
import java.util.Locale;

public final class Start {
    private Start() {
    }

    public static void main(String[] args) throws IOException {
        // On Windows virtual threads can miss a socket becoming writable again and hang on large sends
        if (System.getProperty("phonelink.platformThreads") == null && System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            System.setProperty("phonelink.platformThreads", "true");
        }

        // The original classes still print PhoneLink's name
        PrintStream console = System.out;
        System.setOut(new PrintStream(console, true) {
            @Override
            public void println(String line) {
                console.println(line == null ? null : line.replace("PhoneLink", "The Phone Mod"));
            }
        });
        RelayServer.main(args);
    }
}
