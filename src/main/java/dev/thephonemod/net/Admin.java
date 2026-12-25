package dev.thephonemod.net;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.proto.Proto;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;

public final class Admin {
    public static volatile boolean admin;
    public static final List<String[]> log = new ArrayList<>();
    public static int version;
    private static final int MAX_LOG = 400;
    public static volatile boolean moderator;
    public static final List<Report> reports = new ArrayList<>();
    public static boolean reportsLoaded;
    public static int reportsVersion;

    private Admin() {
    }

    public static void run(String command) {
        String c = command.strip();
        if (admin && !c.isEmpty() && ThePhoneMod.relay.online()) {
            if (c.length() > 300) {
                c = c.substring(0, 300);
            }

            ThePhoneMod.relay.send((byte)-9, Proto.w().s(c).done());
        }
    }

    public static String role() {
        return moderator ? "moderator" : "admin";
    }

    public static String panel() {
        return moderator ? "Moderator panel" : "Admin panel";
    }

    public static void onState(boolean on, boolean mod) {
        Minecraft.getInstance().execute(() -> {
            boolean was = admin;
            boolean wasMod = moderator;
            admin = on;
            moderator = on && mod;
            if (on && (!was || wasMod != moderator)) {
                ThePhoneMod.ui().toast("You're " + (moderator ? "a moderator" : "an admin") + " on this relay: Settings › " + panel());
            }

            if (!on && was) {
                log.clear();
                ThePhoneMod.ui().toast("You're no longer " + (wasMod ? "a moderator" : "an admin") + " on this relay");
            }
        });
    }

    public static void onOut(Proto.Reader r) throws IOException {
        String cmd = r.s();
        int n = Math.min(200, r.i());
        List<String> lines = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            lines.add(r.s());
        }

        Minecraft.getInstance().execute(() -> {
            if (cmd.toLowerCase(Locale.ROOT).startsWith("reports")) {
                reports.clear();

                for (String l : lines) {
                    Report rep = Report.parse(l);
                    if (rep != null) {
                        reports.add(rep);
                    }
                }

                Collections.reverse(reports);
                reportsLoaded = true;
                reportsVersion++;
            }

            log.add(new String[]{"cmd", cmd});

            for (String l : lines) {
                log.add(new String[]{"out", l});
            }

            if (lines.isEmpty()) {
                log.add(new String[]{"out", "(done)"});
            }

            while (log.size() > 400) {
                log.remove(0);
            }

            version++;
        });
    }

    public static void onRelayLost() {
        reports.clear();
        reportsLoaded = false;
        admin = false;
        moderator = false;
    }

    public record Report(String key, boolean handled, String time, String kind, long id, String reporter, String about, String reason, String content) {
        static Report parse(String line) {
            String[] f = line.strip().split(" \\| ");
            int i = 0;
            String key = "";
            boolean handled = false;
            if (f.length > 0 && f[0].startsWith("key ")) {
                String[] k = f[0].substring(4).strip().split("\\s+");
                key = k[0].matches("[0-9a-f]{12}") ? k[0] : "";
                handled = k.length > 1 && k[1].equals("handled");
                i = 1;
            }

            if (f.length - i >= 5 && f[i].matches("\\d{4}-.*")) {
                String time = f[i].replace('T', ' ');
                String kind = f[i + 1];
                long id = 0L;
                int hash = kind.lastIndexOf(" #");
                if (hash > 0) {
                    try {
                        id = Long.parseLong(kind.substring(hash + 2).strip());
                    } catch (NumberFormatException ignored) {
                    }

                    kind = kind.substring(0, hash);
                }

                String reporter = name(f[i + 2], "reported by ");
                String about = name(f[i + 3], "about ");
                String reason = f[i + 4].startsWith("reason: ") ? f[i + 4].substring(8) : f[i + 4];
                StringBuilder content = new StringBuilder();

                for (int j = i + 5; j < f.length; j++) {
                    content.append(j > i + 5 ? " / " : "").append(f[j]);
                }

                String c = content.toString();
                int colon = c.indexOf(": ");
                if (colon > 0 && colon < 40) {
                    c = c.substring(colon + 2);
                }

                return new Report(key, handled, time, kind, id, reporter, about, reason, c);
            } else {
                return null;
            }
        }

        private static String name(String field, String prefix) {
            String s = field.startsWith(prefix) ? field.substring(prefix.length()) : field;
            int p = s.indexOf(" (");
            return (p > 0 ? s.substring(0, p) : s).strip();
        }

        public boolean removable() {
            return this.id != 0L && (this.kind.equals("blog post") || this.kind.equals("Mine video"));
        }
    }
}
