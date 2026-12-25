package dev.thephonemod;

import dev.thephonemod.games.Digger;
import dev.thephonemod.proto.Proto;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class Backup {
    private static final Set<String> KEYS = Set.of(
        "ringtone",
        "ringtoneSound",
        "steadyPhone",
        "sidewaysMiddle",
        "streamerMode",
        "myEmoji",
        "emojiNames",
        "recentEmoji",
        "myFilter",
        "filterPresets",
        "musicRecentSc",
        "presence",
        "countMe",
        "chessWins",
        "hopBest",
        "sweeperEasy",
        "sweeperMedium",
        "sweeperHard",
        "homeOrder",
        "homeHidden",
        "homeColumns",
        "homeLabels",
        "homeClock",
        "homeClockShade",
        "homeIconOpacity",
        "lightMode",
        "phoneFont",
        "homeTheme",
        "notifications",
        "onlineAlerts",
        "handPhone",
        "phoneSize",
        "phoneOffset",
        "phoneDistance",
        "phoneHeight",
        "headAvatars",
        "nearbyVoices",
        "videoFps",
        "videoQuality",
        "noiseSuppression",
        "callVolume",
        "mutedChats",
        "stackerKeys",
        "stackerKeyCodes",
        "stackerDas",
        "stackerArr",
        "stackerSdf",
        "equipped",
        "itemColors",
        "fadeDirection",
        "cardBio",
        "cardPronouns",
        "cardLink",
        "cardColor",
        "streamCorner",
        "mitchMic",
        "mitchGameSound",
        "petKind",
        "petName",
        "mediaVolume",
        "goalsDone",
        "owned",
        "blocksBest",
        "stackerMarathonBest",
        "stackerSprintBest",
        "stackerBlitzBest",
        "stackerWins",
        "snakeBest",
        "snakeApples",
        "stackerLines",
        "blocksLines",
        "gamesPlayed",
        "flapBest",
        "runBest",
        "runEmeralds",
        "siegeUnlocked",
        "siegeStars",
        "selfieDistance",
        "photoPortrait",
        "hideHandArm",
        "handArm",
        "selfieFromHand",
        "selfieRunFront",
        "selfieFov",
        "showPhoneToOthers",
        "keybeatKeys",
        "keybeatKeyCodes",
        "mineMuted",
        "mineSound",
        "sweeperLevel",
        "shareGameSound"
    );
    private static final String[] PREFIXES = new String[]{"nick.", "volume.", "game.", "ringtoneFor.", "fav.", "digger.", "px."};
    private static final String DIGGER = "digger.";
    private static final Set<String> UNION = Set.of("goalsDone", "owned");
    private static final Set<String> MAX = Set.of(
        "blocksBest",
        "stackerMarathonBest",
        "stackerBlitzBest",
        "stackerWins",
        "snakeBest",
        "snakeApples",
        "stackerLines",
        "blocksLines",
        "gamesPlayed",
        "flapBest",
        "runBest",
        "runEmeralds",
        "siegeUnlocked"
    );
    private static final Set<String> MIN = Set.of("stackerSprintBest", "sweeperEasy", "sweeperMedium", "sweeperHard");
    static final long SETTLE_MS = 4000L;
    static final long GAP_MS = 25000L;
    static final long RETRY_MS = 600000L;
    private static boolean supported;
    private static boolean waiting;
    private static long relayHas = -1L;
    private static long sending;
    private static long lastSend;
    private static long retryAt;
    private static long changedAt;
    private static long seenProfileTime;
    public static String status = "";
    public static long savedAt;

    private Backup() {
    }

    static boolean synced(String k) {
        if (KEYS.contains(k)) {
            return true;
        }

        if (k.startsWith("px.day.")) {
            return false;
        }

        for (String p : PREFIXES) {
            if (k.startsWith(p)) {
                return true;
            }
        }

        return false;
    }

    static Properties props() {
        Properties all = Config.write();
        Properties out = new Properties();

        for (String k : all.stringPropertyNames()) {
            if (synced(k)) {
                out.setProperty(k, all.getProperty(k));
            }
        }

        Properties dig = Digger.backupProps();

        for (String k : dig.stringPropertyNames()) {
            out.setProperty("digger." + k, dig.getProperty(k));
        }

        return out;
    }

    static String snapshot() {
        StringBuilder sb = new StringBuilder();
        new TreeMap<>(props()).forEach((k, v) -> sb.append(k).append('=').append(v).append('\n'));
        return sb.append("coins=").append(Config.coins).append('\n').toString();
    }

    private static byte[] encode(Properties p) {
        StringBuilder sb = new StringBuilder();
        new TreeMap<>(p).forEach((k, v) -> {
            Properties one = new Properties();
            one.setProperty((String)k, (String)v);
            StringWriter w = new StringWriter();

            try {
                one.store(w, null);
            } catch (IOException ignored) {
            }

            for (String line : w.toString().split("\n")) {
                if (!line.startsWith("#")) {
                    sb.append(line.strip()).append('\n');
                }
            }
        });
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static Properties decode(byte[] data) {
        Properties p = new Properties();

        try {
            p.load(new StringReader(new String(data, StandardCharsets.UTF_8)));
        } catch (IOException | IllegalArgumentException ignored) {
        }

        Properties out = new Properties();

        for (String k : p.stringPropertyNames()) {
            if (synced(k)) {
                out.setProperty(k, p.getProperty(k));
            }
        }

        return out;
    }

    static Properties merge(Properties newer, Properties older) {
        Properties m = new Properties();
        m.putAll(newer);

        for (String k : UNION) {
            TreeSet<String> set = new TreeSet<>();

            for (Properties p : new Properties[]{newer, older}) {
                for (String s : p.getProperty(k, "").split(",")) {
                    if (!s.isBlank()) {
                        set.add(s.strip());
                    }
                }
            }

            m.setProperty(k, String.join(",", set));
        }

        for (String k : MAX) {
            m.setProperty(k, String.valueOf(Math.max(num(newer, k), num(older, k))));
        }

        for (String k : older.stringPropertyNames()) {
            if (k.startsWith("px.stat.")) {
                m.setProperty(k, String.valueOf(Math.max(num(newer, k), num(older, k))));
            }
        }

        Properties dig = dnum(older, "digger.allTotal") > dnum(newer, "digger.allTotal") ? older : newer;

        for (String k : newer.stringPropertyNames()) {
            if (k.startsWith("digger.")) {
                m.remove(k);
            }
        }

        for (String k : dig.stringPropertyNames()) {
            if (k.startsWith("digger.")) {
                m.setProperty(k, dig.getProperty(k));
            }
        }

        for (String k : MIN) {
            long a = num(newer, k);
            long b = num(older, k);
            m.setProperty(k, String.valueOf(a == 0L ? b : (b == 0L ? a : Math.min(a, b))));
        }

        return m;
    }

    private static double dnum(Properties p, String k) {
        try {
            double v = Double.parseDouble(p.getProperty(k, "0").trim());
            return Double.isFinite(v) ? v : 0.0;
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private static long num(Properties p, String k) {
        try {
            return Math.max(0L, Long.parseLong(p.getProperty(k, "0").trim()));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    public static void apply(Properties synced, int coins, long earned) {
        Properties all = Config.write();

        for (String k : all.stringPropertyNames()) {
            if (synced(k)) {
                all.remove(k);
            }
        }

        all.putAll(synced);
        all.setProperty("coins", String.valueOf(coins));
        all.setProperty("coinsEarned", String.valueOf(earned));
        Config.read(all);
        Properties dig = new Properties();

        for (String k : synced.stringPropertyNames()) {
            if (k.startsWith("digger.")) {
                dig.setProperty(k.substring("digger.".length()), synced.getProperty(k));
            }
        }

        if (!dig.isEmpty()) {
            Digger.restoreIfAhead(dig);
        }
    }

    static void bringIn(Properties theirs, Properties theirDigger) {
        Properties older = new Properties();

        for (String k : theirs.stringPropertyNames()) {
            if (synced(k)) {
                older.setProperty(k, theirs.getProperty(k));
            }
        }

        for (String k : theirDigger.stringPropertyNames()) {
            if (!k.equals("saved")) {
                older.setProperty(DIGGER + k, theirDigger.getProperty(k));
            }
        }

        if (!older.isEmpty()) {
            Properties merged = merge(props(), older);

            for (String k : older.stringPropertyNames()) {
                if (!merged.containsKey(k) && (k.startsWith("nick.") || k.startsWith("fav.") || k.startsWith("ringtoneFor."))) {
                    merged.setProperty(k, older.getProperty(k));
                }
            }

            TreeSet<String> emoji = new TreeSet<>();

            for (Properties p : new Properties[]{merged, older}) {
                for (String s : p.getProperty("myEmoji", "").split(",")) {
                    if (!s.isBlank()) {
                        emoji.add(s.strip());
                    }
                }
            }

            merged.setProperty("myEmoji", String.join(",", emoji));
            int coins = (int)Math.min(Integer.MAX_VALUE, num(theirs, "coins"));
            long earned = Math.max(coins, num(theirs, "coinsEarned"));
            // Same player, so take the higher balance instead of adding them up
            boolean richer = earned > Config.coinsEarned;
            apply(merged, richer ? Math.max(coins, Config.coins) : Config.coins, Math.max(earned, Config.coinsEarned));
            Config.save();
        }
    }

    public static void onProfile(Proto.Reader r) throws IOException {
        boolean has = r.z();
        long time = r.l();
        int coins = r.i();
        long earned = r.l();
        byte[] data = r.b();
        supported = true;
        waiting = false;
        relayHas = has ? time : 0L;
        if (Config.backup) {
            if (!has) {
                if (Config.profileTime == 0L) {
                    Config.profileTime = 1L;
                }
            } else {
                Properties cloud = decode(data);
                Properties local = props();
                boolean cloudNewer = time > Config.profileTime;
                Properties merged = cloudNewer ? merge(cloud, local) : merge(local, cloud);
                int c = cloudNewer ? coins : Config.coins;
                long e = Math.max(earned, Config.coinsEarned);
                String was = snapshot();
                apply(merged, c, Math.max(e, c));
                if (!snapshot().equals(was)) {
                    Config.save();
                    ThePhoneMod.LOG
                        .info("The Phone Mod: combined this phone with its backup on the relay ({} copy was newer)", cloudNewer ? "the relay's" : "this phone's");
                }
            }
        }
    }

    public static void onSaved(Proto.Reader r) throws IOException {
        boolean ok = r.z();
        long time = r.l();
        String why = r.s();
        waiting = false;
        if (ok) {
            relayHas = time;
            savedAt = System.currentTimeMillis();
            status = "";
        } else {
            status = why;
            retryAt = System.currentTimeMillis() + (why.contains("often") ? 25000L : 600000L);
            ThePhoneMod.LOG.info("The Phone Mod: the relay didn't keep the backup: {}", why);
        }
    }

    static void onRelayLost() {
        supported = false;
        waiting = false;
        relayHas = -1L;
    }

    static void tick() {
        if (supported && !waiting && Config.backup && ThePhoneMod.relay.online()) {
            long now = System.currentTimeMillis();
            if (Config.profileTime != seenProfileTime) {
                seenProfileTime = Config.profileTime;
                changedAt = now;
            }

            if (Config.profileTime > relayHas || relayHas < 0L) {
                if (now - changedAt >= 4000L && now - lastSend >= 25000L && now >= retryAt) {
                    send();
                }
            }
        }
    }

    public static void send() {
        if (supported && ThePhoneMod.relay.online()) {
            if (Config.profileTime == 0L) {
                Config.profileTime = System.currentTimeMillis();
            }

            if (Config.coinsEarned < Config.coins) {
                Config.coinsEarned = Config.coins;
            }

            byte[] data = encode(props());
            sending = Config.profileTime;
            lastSend = System.currentTimeMillis();
            retryAt = 0L;
            waiting = true;
            ThePhoneMod.relay.send((byte)40, Proto.w().l(sending).i(Config.coins).l(Config.coinsEarned).b(data).done());
        } else {
            status = supported ? ThePhoneMod.noService() : "This relay doesn't keep backups";
        }
    }

    public static Properties debugSnapshot() {
        return props();
    }

    public static void debugReceive(Properties copy, long time) throws IOException {
        byte[] f = Proto.w().z(true).l(time).i(Config.coins).l(Config.coinsEarned).b(encode(copy)).done();
        onProfile(new Proto.Frame((byte)103, f).reader());
    }

    public static int debugSize() {
        return encode(props()).length;
    }

    public static boolean supported() {
        return supported;
    }

    public static boolean upToDate() {
        return supported && relayHas >= Config.profileTime && relayHas > 0L;
    }
}
