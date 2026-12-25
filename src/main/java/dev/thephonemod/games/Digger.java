package dev.thephonemod.games;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Properties;
import java.util.Random;

public final class Digger {
    public static final Miner[] MINERS = new Miner[]{
        new Miner("Helper", "A villager with a shovel", 15.0, 0.1),
        new Miner("Mine cart", "Rolls ore up from below", 100.0, 1.0),
        new Miner("Drill", "Grinds through stone", 1100.0, 8.0),
        new Miner("Blast crew", "Careful with that TNT", 12000.0, 47.0),
        new Miner("Ore magnet", "Pulls gems out of the walls", 130000.0, 260.0),
        new Miner("Lava forge", "Melts rock, keeps the gems", 1400000.0, 1400.0),
        new Miner("Deep portal", "A mine in another world", 2.0E7, 7800.0),
        new Miner("Star quarry", "Gems from the night sky", 3.3E8, 44000.0),
        new Miner("Geode farm", "Grows gems like crops", 5.1E9, 320000.0),
        new Miner("Crystal reactor", "Splits crystals for more", 7.5E10, 2400000.0),
        new Miner("Void auger", "Drills where there's nothing", 1.0E12, 1.8E7),
        new Miner("Time drill", "Digs tomorrow's gems today", 1.4E13, 1.4E8),
        new Miner("Golem army", "Ten thousand stone hands", 1.7E14, 1.1E9),
        new Miner("Planet cracker", "Opens worlds like geodes", 2.1E15, 9.0E9),
        new Miner("Nebula siphon", "Sips gems from the stars", 2.6E16, 7.5E10),
        new Miner("World core", "The mine that mines mines", 3.1E17, 6.5E11)
    };
    public static final Pick[] PICKS = new Pick[]{
        new Pick("Wooden pick", 0.0, 0.0),
        new Pick("Stone pick", 100.0, 0.0),
        new Pick("Iron pick", 1000.0, 0.0),
        new Pick("Gold pick", 10000.0, 0.01),
        new Pick("Diamond pick", 100000.0, 0.02),
        new Pick("Netherite pick", 1000000.0, 0.03),
        new Pick("Starsteel pick", 5.0E7, 0.05),
        new Pick("Voidglass pick", 5.0E9, 0.07),
        new Pick("Comet pick", 5.0E11, 0.1),
        new Pick("Core pick", 5.0E13, 0.15)
    };
    public static final int[] MILESTONES = new int[]{25, 50, 100, 150, 200, 300, 400, 500, 600};
    public static final double HEART_COST = 1.0E23;
    public static final double DESCEND_AT = 1.0E9;
    public static final double RELIC_DIV = 1.0E7;
    public static final Perk[] PERKS = new Perk[]{
        new Perk(10, "2x as many lucky gems"),
        new Perk(25, "Away: dig for 16 hours"),
        new Perk(50, "Away: dig at 75%"),
        new Perk(100, "Descents start with gems"),
        new Perk(250, "Gem rushes are x10"),
        new Perk(500, "Away: 24 hours at 100%"),
        new Perk(1000, "Taps dig x10")
    };
    public static final long LUCKY_SHOWS_MS = 10000L;
    public static final long FRENZY_MS = 30000L;
    private static boolean loaded;
    public static double gems;
    public static double total;
    public static long taps;
    public static final int[] owned = new int[MINERS.length];
    public static int pick;
    public static long relics;
    public static int descents;
    public static double allTotal;
    public static boolean heart;
    private static long last;
    private static long savedAt;
    public static long luckyAt;
    public static long luckyUntil;
    public static long frenzyUntil;
    public static float luckyX;
    public static float luckyY;
    private static final Random random = new Random();
    public static String welcome;
    private static final String[] NAMES = new String[]{"", "K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc"};
    private static long lastBackupNudge;

    private Digger() {
    }

    private static Path file() {
        return Config.dataDir().resolve("digger.properties");
    }

    public static void open() {
        if (!loaded) {
            load();
        }
    }

    public static double cost(int i) {
        return Math.ceil(MINERS[i].cost() * Math.pow(1.15, owned[i]));
    }

    public static int doublings(int i) {
        int d = 0;

        for (int m : MILESTONES) {
            if (owned[i] >= m) {
                d++;
            }
        }

        return d;
    }

    public static double minerRate(int i) {
        return MINERS[i].rate() * (1 << doublings(i));
    }

    public static double relicBonus() {
        return 1.0 + 0.1 * Math.pow(relics, 0.75);
    }

    public static boolean perk(int need) {
        return relics >= need;
    }

    public static int frenzyMult() {
        return perk(250) ? 10 : 7;
    }

    public static double baseRate() {
        double r = 0.0;

        for (int i = 0; i < MINERS.length; i++) {
            r += owned[i] * minerRate(i);
        }

        return r * relicBonus();
    }

    public static double rate() {
        return baseRate() * (frenzy() ? frenzyMult() : 1);
    }

    public static long relicsToGain() {
        return total < 1.0E9 ? 0L : Math.max(0L, (long)Math.floor(Math.cbrt(allTotal / 1.0E7)) - relics);
    }

    public static double nextRelicAt() {
        double n = relics + relicsToGain() + 1L;
        return n * n * n * 1.0E7;
    }

    public static long descend() {
        open();
        long gain = relicsToGain();
        if (gain <= 0L) {
            return 0L;
        }

        relics += gain;
        descents++;
        total = 0.0;
        gems = 0.0;
        Arrays.fill(owned, 0);
        pick = 0;
        frenzyUntil = 0L;
        if (perk(100)) {
            gems = 10000.0 * relicBonus();
        }

        save();
        Rewards.reach("digger_descend");
        if (relics >= 1000L) {
            Rewards.reach("digger_relics");
        }

        return gain;
    }

    public static boolean buyHeart() {
        if (!heart && !(gems < 1.0E23)) {
            gems -= 1.0E23;
            heart = true;
            save();
            Rewards.reach("digger_heart");
            return true;
        } else {
            return false;
        }
    }

    public static boolean frenzy() {
        return System.currentTimeMillis() < frenzyUntil;
    }

    public static double tapValue() {
        double share = 0.0;

        for (int i = 1; i <= pick; i++) {
            share += PICKS[i].ofRate();
        }

        return ((1 << pick) * relicBonus() + rate() * share) * (perk(1000) ? 10 : 1);
    }

    public static void tap() {
        open();
        earn(tapValue());
        taps++;
    }

    public static boolean buy(int i) {
        double c = cost(i);
        if (gems < c) {
            return false;
        }

        gems -= c;
        owned[i]++;
        save();
        return true;
    }

    public static boolean buyPick() {
        if (pick + 1 < PICKS.length && !(gems < PICKS[pick + 1].cost())) {
            gems = gems - PICKS[pick + 1].cost();
            pick++;
            save();
            return true;
        } else {
            return false;
        }
    }

    public static String catchLucky() {
        if (luckyUntil == 0L) {
            return null;
        } else {
            luckyUntil = 0L;
            scheduleLucky();
            if (random.nextInt(3) == 0 && rate() > 0.0) {
                frenzyUntil = System.currentTimeMillis() + 30000L;
                return "Gem rush! x" + frenzyMult() + " for 30 seconds";
            } else {
                double bonus = Math.max(25.0 + tapValue() * 10.0, Math.min(gems * 0.15, rate() * 900.0));
                earn(bonus);
                return "Lucky gem! +" + format(bonus);
            }
        }
    }

    private static void scheduleLucky() {
        luckyAt = System.currentTimeMillis() + (60000 + random.nextInt(120000)) / (perk(10) ? 2 : 1);
    }

    private static void earn(double g) {
        double before = allTotal;
        gems += g;
        total += g;
        allTotal += g;

        for (int k = 3; k <= 30; k++) {
            double mark = Math.pow(10.0, k);
            if (before < mark && allTotal >= mark) {
                int coins = 5 * (k - 2);
                Config.coins += coins;
                Config.coinsEarned += coins;
                Config.save();
                ThePhoneMod.ui().toast(format(mark) + " gems dug! +" + coins + " coins");
            }
        }
    }

    public static void tick() {
        if (loaded) {
            long now = System.currentTimeMillis();
            double dt = Math.min(5.0, (now - last) / 1000.0);
            last = now;
            if (dt > 0.0) {
                earn(rate() * dt);
            }

            if (luckyUntil == 0L && now >= luckyAt) {
                luckyUntil = now + 10000L;
                luckyX = 0.15F + random.nextFloat() * 0.7F;
                luckyY = 0.15F + random.nextFloat() * 0.7F;
            } else if (luckyUntil != 0L && now > luckyUntil) {
                luckyUntil = 0L;
                scheduleLucky();
            }

            if (now - savedAt > 10000L) {
                save();
            }
        }
    }

    public static String format(double v) {
        if (v < 1000.0) {
            return v < 10.0 && v != Math.floor(v) ? String.format(Locale.ROOT, "%.1f", v) : String.format(Locale.ROOT, "%,d", (long)Math.floor(v));
        }

        int k;
        for (k = 0; v >= 1000.0 && k < NAMES.length - 1; k++) {
            v /= 1000.0;
        }

        return (
                v >= 100.0
                    ? String.format(Locale.ROOT, "%.0f", v)
                    : (v >= 10.0 ? String.format(Locale.ROOT, "%.1f", v) : String.format(Locale.ROOT, "%.2f", v))
            )
            + NAMES[k];
    }

    private static void load() {
        loaded = true;
        last = System.currentTimeMillis();
        scheduleLucky();
        if (Files.exists(file())) {
            Properties p = new Properties();

            try (Reader r = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
                p.load(r);
            } catch (IOException e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't read Gem Digger", e);
                return;
            }

            gems = num(p, "gems");
            total = num(p, "total");
            taps = (long)num(p, "taps");
            pick = (int)Math.max(0.0, Math.min(PICKS.length - 1, num(p, "pick")));

            for (int i = 0; i < MINERS.length; i++) {
                owned[i] = (int)Math.max(0.0, Math.min(10000.0, num(p, "miner." + i)));
            }

            relics = (long)num(p, "relics");
            descents = (int)num(p, "descents");
            allTotal = Math.max(total, num(p, "allTotal"));
            heart = num(p, "heart") > 0.0;
            long savedTime = (long)num(p, "saved");
            long away = Math.min((perk(500) ? 24 : (perk(25) ? 16 : 8)) * 3600000L, System.currentTimeMillis() - savedTime);
            if (savedTime > 0L && away > 60000L && baseRate() > 0.0) {
                double got = baseRate() * away / 1000.0 * (perk(500) ? 1.0 : (perk(50) ? 0.75 : 0.5));
                earn(got);
                welcome = "While you were away your miners dug " + format(got) + " gems";
            }
        }
    }

    private static double num(Properties p, String k) {
        try {
            double v = Double.parseDouble(p.getProperty(k, "0"));
            return Double.isFinite(v) && v >= 0.0 ? v : 0.0;
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    public static Properties backupProps() {
        Properties p = new Properties();
        if (!loaded) {
            if (!Files.exists(file())) {
                return p;
            }

            Properties f = new Properties();

            try (Reader r = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
                f.load(r);
            } catch (IOException e) {
                return p;
            }

            if (num(f, "allTotal") <= 0.0 && num(f, "taps") <= 0.0) {
                return p;
            }

            for (String k : f.stringPropertyNames()) {
                if (!k.equals("saved")) {
                    p.setProperty(k, f.getProperty(k));
                }
            }

            for (String k : new String[]{"gems", "total", "allTotal"}) {
                p.setProperty(k, String.valueOf(round3(num(f, k))));
            }

            p.setProperty("taps", String.valueOf((long)num(f, "taps") / 100L * 100L));
            return p;
        } else {
            if (allTotal <= 0.0 && taps == 0L) {
                return p;
            }

            p.setProperty("gems", String.valueOf(round3(gems)));
            p.setProperty("total", String.valueOf(round3(total)));
            p.setProperty("allTotal", String.valueOf(round3(allTotal)));
            p.setProperty("taps", String.valueOf(taps / 100L * 100L));
            p.setProperty("pick", String.valueOf(pick));

            for (int i = 0; i < MINERS.length; i++) {
                p.setProperty("miner." + i, String.valueOf(owned[i]));
            }

            p.setProperty("relics", String.valueOf(relics));
            p.setProperty("descents", String.valueOf(descents));
            p.setProperty("heart", heart ? "1" : "0");
            return p;
        }
    }

    private static double round3(double v) {
        if (v <= 0.0) {
            return 0.0;
        }

        double m = Math.pow(10.0, Math.floor(Math.log10(v)) - 2.0);
        return Math.floor(v / m) * m;
    }

    public static boolean restoreIfAhead(Properties p) {
        open();
        double theirs = num(p, "allTotal");
        if (theirs <= allTotal) {
            return false;
        }

        gems = num(p, "gems");
        total = num(p, "total");
        allTotal = theirs;
        taps = Math.max(taps, (long)num(p, "taps"));
        pick = (int)Math.max(0.0, Math.min(PICKS.length - 1, num(p, "pick")));

        for (int i = 0; i < MINERS.length; i++) {
            owned[i] = (int)Math.max(0.0, Math.min(10000.0, num(p, "miner." + i)));
        }

        relics = Math.max(relics, (long)num(p, "relics"));
        descents = Math.max(descents, (int)num(p, "descents"));
        heart = heart || num(p, "heart") > 0.0;
        save();
        ThePhoneMod.LOG.info("The Phone Mod: Gem Digger progress restored from the relay backup");
        return true;
    }

    public static void save() {
        if (loaded) {
            savedAt = System.currentTimeMillis();
            if (savedAt - lastBackupNudge > 300000L) {
                lastBackupNudge = savedAt;
                Config.save();
            }

            Properties p = new Properties();
            p.setProperty("gems", String.valueOf(gems));
            p.setProperty("total", String.valueOf(total));
            p.setProperty("taps", String.valueOf(taps));
            p.setProperty("pick", String.valueOf(pick));

            for (int i = 0; i < MINERS.length; i++) {
                p.setProperty("miner." + i, String.valueOf(owned[i]));
            }

            p.setProperty("relics", String.valueOf(relics));
            p.setProperty("descents", String.valueOf(descents));
            p.setProperty("allTotal", String.valueOf(allTotal));
            p.setProperty("heart", heart ? "1" : "0");
            p.setProperty("saved", String.valueOf(savedAt));

            try {
                Files.createDirectories(file().getParent());

                try (Writer w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
                    p.store(w, "The Phone Mod Gem Digger");
                }
            } catch (IOException e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't save Gem Digger", e);
            }
        }
    }

    public static void debugReset() {
        loaded = true;
        allTotal = 0.0;
        total = 0.0;
        gems = 0.0;
        taps = 0L;
        pick = 0;
        relics = 0L;
        descents = 0;
        heart = false;
        Arrays.fill(owned, 0);
        last = System.currentTimeMillis();
        scheduleLucky();
    }

    public static void debugGems(double g) {
        open();
        gems = g;
        total = Math.max(total, g);
        allTotal = Math.max(allTotal, g);
    }

    public static void debugLucky() {
        luckyAt = 0L;
        luckyUntil = 0L;
    }

    public record Miner(String name, String blurb, double cost, double rate) {
    }

    public record Perk(int relics, String text) {
    }

    public record Pick(String name, double cost, double ofRate) {
    }
}
