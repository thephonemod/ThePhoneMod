package dev.thephonemod.tools;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;

public final class Alarms {
    public static final int SNOOZE_MINUTES = 5;
    private static final long RING_FOR_MS = 600000L;
    public static final String[] DAY_LETTERS = new String[]{"M", "T", "W", "T", "F", "S", "S"};
    public static final String[] DAY_NAMES = new String[]{"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
    private static List<Alarm> alarms;
    private static Alarm ringing;
    private static long ringSince;
    private static Alarm snoozed;
    private static long snoozeUntil;
    private static long swStart;
    private static long swBanked;
    private static boolean swRunning;
    public static final List<Long> laps = new ArrayList<>();

    private Alarms() {
    }

    private static Path file() {
        return Config.dataDir().resolve("alarms.properties");
    }

    public static List<Alarm> all() {
        if (alarms == null) {
            load();
        }

        alarms.sort(Comparator.<Alarm>comparingInt(a -> a.hour * 60 + a.minute).thenComparingLong(a -> a.id));
        return alarms;
    }

    public static Alarm create(int hour, int minute) {
        Alarm a = new Alarm();
        a.id = System.currentTimeMillis();

        for (Alarm o : all()) {
            if (o.id >= a.id) {
                a.id = o.id + 1L;
            }
        }

        a.hour = hour;
        a.minute = minute;
        alarms.add(a);
        save();
        return a;
    }

    public static Alarm get(long id) {
        for (Alarm a : all()) {
            if (a.id == id) {
                return a;
            }
        }

        return null;
    }

    public static void delete(Alarm a) {
        all().remove(a);
        if (ringing == a) {
            stop();
        }

        if (snoozed == a) {
            snoozed = null;
        }

        save();
    }

    public static Alarm ringing() {
        return ringing;
    }

    public static Alarm snoozed() {
        return snoozed;
    }

    public static long snoozeUntil() {
        return snoozeUntil;
    }

    public static void stop() {
        ringing = null;
    }

    public static void snooze() {
        if (ringing != null) {
            snoozed = ringing;
            snoozeUntil = System.currentTimeMillis() + 300000L;
            ringing = null;
        }
    }

    public static void debugRing(Alarm a) {
        ring(a);
    }

    private static void ring(Alarm a) {
        ringing = a;
        ringSince = System.currentTimeMillis();
        if (snoozed == a) {
            snoozed = null;
        }

        ThePhoneMod.ui().onAlarm();
    }

    public static void tick() {
        long now = System.currentTimeMillis();
        if (ringing != null && now - ringSince > 600000L) {
            ringing = null;
        }

        if (snoozed != null && now >= snoozeUntil && ringing == null) {
            ring(snoozed);
        }

        if (alarms != null || Files.exists(file())) {
            LocalDateTime t = LocalDateTime.now();
            long minute = now / 60000L;
            int today = t.getDayOfWeek().getValue() - 1;
            boolean changed = false;

            for (Alarm a : all()) {
                if (a.on && a.hour == t.getHour() && a.minute == t.getMinute() && a.firedAt != minute && (a.days == 0 || (a.days & 1 << today) != 0)) {
                    a.firedAt = minute;
                    if (a.days == 0) {
                        a.on = false;
                    }

                    changed = true;
                    ring(a);
                }
            }

            if (changed) {
                save();
            }
        }
    }

    public static String nextText() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime best = null;

        for (Alarm a : all()) {
            LocalDateTime n = a.next(now);
            if (n != null && (best == null || n.isBefore(best))) {
                best = n;
            }
        }

        if (best == null) {
            return null;
        }

        long mins = (ChronoUnit.SECONDS.between(now, best) + 59L) / 60L;
        return "Next alarm in "
            + (mins >= 1440L ? mins / 1440L + " d " + mins % 1440L / 60L + " h" : (mins >= 60L ? mins / 60L + " h " + mins % 60L + " min" : mins + " min"));
    }

    private static void load() {
        alarms = read(file());
    }

    public static int bringIn(Path other) {
        int added = 0;

        for (Alarm a : read(other)) {
            if (all().stream().noneMatch(o -> o.hour == a.hour && o.minute == a.minute && o.days == a.days && o.label.equals(a.label))) {
                while (get(a.id) != null) {
                    a.id++;
                }

                alarms.add(a);
                added++;
            }
        }

        if (added > 0) {
            save();
        }

        return added;
    }

    public static List<Alarm> read(Path f) {
        List<Alarm> alarms = new ArrayList<>();
        if (Files.exists(f)) {
            Properties p = new Properties();

            try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                p.load(r);
            } catch (IOException e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't read alarms", e);
                return alarms;
            }

            int n = parse(p.getProperty("count"), 0);

            for (int i = 0; i < Math.min(n, 100); i++) {
                String k = "alarm." + i + ".";
                Alarm a = new Alarm();
                a.id = parseLong(p.getProperty(k + "id"), i + 1);
                a.hour = Math.floorMod(parse(p.getProperty(k + "hour"), 7), 24);
                a.minute = Math.floorMod(parse(p.getProperty(k + "minute"), 0), 60);
                a.days = parse(p.getProperty(k + "days"), 0) & 127;
                a.label = p.getProperty(k + "label", "");
                a.on = Boolean.parseBoolean(p.getProperty(k + "on", "true"));
                a.sound = p.getProperty(k + "sound", a.sound);
                alarms.add(a);
            }
        }

        return alarms;
    }

    public static void save() {
        if (alarms != null) {
            Properties p = new Properties();
            p.setProperty("count", String.valueOf(alarms.size()));

            for (int i = 0; i < alarms.size(); i++) {
                Alarm a = alarms.get(i);
                String k = "alarm." + i + ".";
                p.setProperty(k + "id", String.valueOf(a.id));
                p.setProperty(k + "hour", String.valueOf(a.hour));
                p.setProperty(k + "minute", String.valueOf(a.minute));
                p.setProperty(k + "days", String.valueOf(a.days));
                p.setProperty(k + "label", a.label);
                p.setProperty(k + "on", String.valueOf(a.on));
                p.setProperty(k + "sound", a.sound);
            }

            try {
                Files.createDirectories(file().getParent());

                try (Writer w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
                    p.store(w, "The Phone Mod alarms");
                }
            } catch (IOException e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't save alarms", e);
            }
        }
    }

    private static int parse(String s, int d) {
        try {
            return s == null ? d : Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return d;
        }
    }

    private static long parseLong(String s, long d) {
        try {
            return s == null ? d : Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return d;
        }
    }

    public static long stopwatchMs() {
        return swBanked + (swRunning ? System.currentTimeMillis() - swStart : 0L);
    }

    public static boolean stopwatchRunning() {
        return swRunning;
    }

    public static void stopwatchToggle() {
        if (swRunning) {
            swBanked = swBanked + (System.currentTimeMillis() - swStart);
        } else {
            swStart = System.currentTimeMillis();
        }

        swRunning = !swRunning;
    }

    public static void stopwatchLapOrReset() {
        if (swRunning) {
            laps.add(0, stopwatchMs());
        } else {
            swBanked = 0L;
            laps.clear();
        }
    }

    public static String stopwatchText(long ms) {
        long cs = ms / 10L;
        long h = cs / 360000L;
        long m = cs / 6000L % 60L;
        long s = cs / 100L % 60L;
        return h > 0L ? String.format("%d:%02d:%02d.%02d", h, m, s, cs % 100L) : String.format("%02d:%02d.%02d", m, s, cs % 100L);
    }

    public static final class Alarm {
        public long id;
        public int hour = 7;
        public int minute;
        public int days;
        public String label = "";
        public boolean on = true;
        public String sound = "builtin:chimes";
        long firedAt;

        public String time() {
            return String.format("%d:%02d", this.hour, this.minute);
        }

        public String repeatText() {
            if (this.days == 0) {
                return "Once";
            }

            if (this.days == 127) {
                return "Every day";
            }

            if (this.days == 31) {
                return "Weekdays";
            }

            if (this.days == 96) {
                return "Weekends";
            }

            StringBuilder b = new StringBuilder();

            for (int i = 0; i < 7; i++) {
                if ((this.days & 1 << i) != 0) {
                    b.append(b.isEmpty() ? "" : ", ").append(Alarms.DAY_NAMES[i]);
                }
            }

            return b.toString();
        }

        public LocalDateTime next(LocalDateTime now) {
            if (!this.on) {
                return null;
            }

            LocalDateTime t = now.truncatedTo(ChronoUnit.MINUTES).withHour(this.hour).withMinute(this.minute);
            if (!t.isAfter(now)) {
                t = t.plusDays(1L);
            }

            for (int i = 0; i < 8; t = t.plusDays(1L)) {
                if (this.days == 0 || (this.days & 1 << t.getDayOfWeek().getValue() - 1) != 0) {
                    return t;
                }

                i++;
            }

            return null;
        }
    }
}
