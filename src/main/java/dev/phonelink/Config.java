package dev.phonelink;

import dev.phonelink.call.NoiseGate;
import dev.phonelink.games.Cosmetics;
import dev.phonelink.proto.ChatFilter;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListSet;
import dev.phonelink.net.Relays;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
    private static final Path FILE = Folders.SETTINGS;
    public static final String DEFAULT_RELAY = Relays.DEFAULT;
    public static String relay = Relays.DEFAULT;
    public static final Set<String> movedTo = new ConcurrentSkipListSet<>();
    public static boolean pixelCoins;
    public static boolean pixelNotes;
    public static boolean ringtone = true;
    public static int presence = 0;
    public static boolean steadyPhone = true;
    // How the hand holding the phone looks: 0 fades when the phone is open, 1 always see-through, 2 always solid, 3 no hand
    public static int handArm;
    public static int screenFlip;
    public static boolean sidewaysMiddle;
    public static boolean welcomeSeen;
    public static boolean macVideoPlayer;
    public static boolean streamerMode;
    public static final List<String> myEmoji = new ArrayList<>();
    public static final Map<String, String> emojiNames = new LinkedHashMap<>();
    public static final List<String> recentEmoji = new ArrayList<>();
    public static final List<String> myFilter = new ArrayList<>();
    public static final Set<String> filterPresets = new LinkedHashSet<>();
    public static final List<String> musicRecentSc = new ArrayList<>();
    private static List<String> filterCache;
    public static String homeOrder = "";
    public static Set<String> homeHidden = new LinkedHashSet<>();
    public static int homeColumns = 3;
    public static boolean homeLabels = true;
    public static int homeClock = 0;
    public static boolean homeClockShade = true;
    public static boolean lightMode;
    public static int homeIconOpacity = 100;
    public static int phoneFont;
    public static int homeTheme = 0;
    public static String chessSave = "";
    public static int chessWins;
    public static int sweeperEasy;
    public static int sweeperMedium;
    public static int sweeperHard;
    public static int sweeperLevel;
    public static boolean shareGameSound;
    public static int mineSound = 1;
    public static boolean mineMuted;
    public static boolean countMe = true;
    public static int[] hopBest = new int[8];
    public static String ringtoneSound = "builtin:classic";
    public static final Map<UUID, String> ringtoneFor = new ConcurrentHashMap<>();
    public static boolean shareServer = true;
    public static boolean showPhoneToOthers = true;
    public static boolean notifications = true;
    public static boolean onlineAlerts = true;
    public static boolean contactsOnly = false;
    public static boolean autoUpdate = false;
    public static String streamTwitch = "";
    public static String streamYouTube = "";
    public static int streamSendTo = 0;
    public static HandPhone handPhone = HandPhone.WHEN_OPEN;
    public static PhoneSize phoneSize = PhoneSize.SMALL;
    public static float phoneOffset = 0.6F;
    public static PhoneDistance phoneDistance = PhoneDistance.NORMAL;
    public static PhoneHeight phoneHeight = PhoneHeight.MIDDLE;
    public static float selfieDistance = 0.9F;
    public static boolean selfieFromHand = true;
    public static boolean selfieRunFront = true;
    public static int selfieFov;
    public static final float SELFIE_MIN = 0.7F;
    public static final float SELFIE_MAX = 2.0F;
    public static boolean photoPortrait = false;
    public static int blocksBest;
    public static boolean headAvatars = true;
    public static int stackerMarathonBest;
    public static int stackerSprintBest;
    public static int stackerBlitzBest;
    public static int stackerWins;
    public static int snakeBest;
    public static int snakeApples;
    public static int flapBest;
    public static int runBest;
    public static int runEmeralds;
    public static int siegeUnlocked = 1;
    public static final int[] siegeStars = new int[6];
    public static final String[] STACKER_ACTIONS = new String[]{
        "Move left", "Move right", "Soft drop", "Hard drop", "Rotate right", "Rotate left", "Rotate 180", "Hold", "Restart"
    };
    public static final int[] STACKER_DEFAULT_KEYS = new int[]{80, 0, 79, 0, 81, 0, 44, 0, 27, 82, 29, 224, 4, 0, 6, 225, 21, 0};
    public static final int[] STACKER_WASD_KEYS = new int[]{4, 80, 7, 79, 22, 81, 26, 44, 14, 82, 13, 224, 15, 0, 225, 6, 21, 0};
    private static final String KEY_CODES = "sdl";
    public static final int[] stackerKeys = (int[])STACKER_DEFAULT_KEYS.clone();
    public static final int[] KEYBEAT_DEFAULT_KEYS = new int[]{7, 9, 13, 14};
    public static final int[] keybeatKeys = (int[])KEYBEAT_DEFAULT_KEYS.clone();
    public static int stackerDas = 167;
    public static int stackerArr = 33;
    public static int stackerSdf = 20;
    public static int coins;
    public static long coinsEarned;
    public static long profileTime;
    public static boolean backup = true;
    public static String lastSnapshot;
    public static final Map<UUID, String> nicknames = new ConcurrentHashMap<>();
    public static final Map<String, String> games = new ConcurrentHashMap<>();
    public static final Set<UUID> favorites = ConcurrentHashMap.newKeySet();
    public static final Set<UUID> mutedChats = ConcurrentHashMap.newKeySet();
    public static final int MAX_MUTED = 300;
    public static final int MAX_NICKNAME = 24;
    public static final int MAX_NICKNAMES = 150;
    public static final Set<String> goalsDone = new ConcurrentSkipListSet<>();
    public static final Set<String> owned = new ConcurrentSkipListSet<>();
    public static final Map<String, String> equipped = new ConcurrentHashMap<>();
    public static final Map<String, int[]> itemColors = new ConcurrentHashMap<>();
    public static int fadeDirection;
    public static long stackerLines;
    public static long blocksLines;
    public static long gamesPlayed;
    private static final Map<String, Set<UUID>> shareTrust = new ConcurrentHashMap<>();
    public static NoiseGate.Mode noiseSuppression = NoiseGate.Mode.LOW;
    public static boolean nearbyVoices = true;
    public static int videoFps = 15;
    public static VideoQuality videoQuality = VideoQuality.HIGH;
    public static float callVolume = 1.0F;
    public static String cardBio = "";
    public static String cardPronouns = "";
    public static String cardLink = "";
    public static int cardColor = 0xFF5E5CE6;
    public static int streamCorner = 2;
    public static boolean mitchMic = true;
    public static boolean mitchGameSound = true;
    public static String petKind = "";
    public static String petName = "";
    public static long petFed;
    public static long petPetted;
    public static float mediaVolume = 1.0F;
    public static String micDevice = "";
    private static final Map<UUID, Float> playerVolumes = new ConcurrentHashMap<>();
    public static final float MAX_PLAYER_VOLUME = 2.0F;
    public static final Map<String, String> relayKeys = new ConcurrentHashMap<>();

    private static final Map<String, String> extra = new ConcurrentHashMap<>();

    public static String opt(String key, String def) {
        return extra.getOrDefault(key, def);
    }

    public static boolean flag(String key, boolean def) {
        String v = extra.get(key);
        return v == null ? def : v.equals("true");
    }

    public static int num(String key, int def) {
        String v = extra.get(key);
        return v == null ? def : parseIntSafe(v, def);
    }

    public static void hold(String key, Object value) {
        extra.put(key, String.valueOf(value));
    }

    public static void put(String key, Object value) {
        extra.put(key, String.valueOf(value));
        save();
    }

    public static void drop(String prefix) {
        extra.keySet().removeIf(k -> k.startsWith(prefix));
    }

    public static List<String> filterEntries() {
        List<String> c = filterCache;
        if (c == null) {
            c = new ArrayList<>(myFilter);

            for (String p : filterPresets) {
                c.addAll(ChatFilter.PRESETS.getOrDefault(p, Set.of()));
            }

            filterCache = c;
        }

        return c;
    }

    public static void filterChanged() {
        filterCache = null;
    }

    public static String hideName(String name) {
        return streamerMode && name != null && !name.isEmpty() ? "Player " + (Math.floorMod(name.toLowerCase(Locale.ROOT).hashCode(), 900) + 100) : name;
    }

    public static int hopDone() {
        int n = 0;

        for (int b : hopBest) {
            if (b >= 100) {
                n++;
            }
        }

        return n;
    }

    private static void readKeybeatKeys(String saved, String codes) {
        System.arraycopy(KEYBEAT_DEFAULT_KEYS, 0, keybeatKeys, 0, keybeatKeys.length);
        String[] ks = saved.split(",");
        if (ks.length == keybeatKeys.length && "sdl".equals(codes)) {
            int[] read = new int[ks.length];

            try {
                for (int i = 0; i < ks.length; i++) {
                    read[i] = Integer.parseInt(ks[i].trim());
                }
            } catch (NumberFormatException e) {
                return;
            }

            for (int i = 0; i < read.length; i++) {
                if (read[i] <= 0) {
                    return;
                }

                for (int j = 0; j < i; j++) {
                    if (read[j] == read[i]) {
                        return;
                    }
                }
            }

            System.arraycopy(read, 0, keybeatKeys, 0, read.length);
        }
    }

    public static int gameInt(String key, int def) {
        try {
            return Integer.parseInt(games.getOrDefault(key, String.valueOf(def)).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static void setGameInt(String key, int v) {
        games.put(key, String.valueOf(v));
    }

    public static boolean isFavorite(UUID id) {
        return id != null && favorites.contains(id);
    }

    public static boolean toggleFavorite(UUID id) {
        boolean now = !favorites.remove(id) && favorites.size() < 50 && favorites.add(id);
        save();
        return now;
    }

    public static boolean isMuted(UUID chat) {
        return chat != null && mutedChats.contains(chat);
    }

    public static boolean setMuted(UUID chat, boolean on) {
        if (!on) {
            if (!mutedChats.remove(chat)) {
            }

            return true;
        } else {
            if (!mutedChats.contains(chat) && mutedChats.size() >= 300) {
                return false;
            }

            mutedChats.add(chat);
            return true;
        }
    }

    public static String nickname(UUID id) {
        return id == null ? null : nicknames.get(id);
    }

    public static boolean setNickname(UUID id, String name) {
        String n = name == null ? "" : name.replaceAll("[\\p{Cntrl}§]", "").strip();
        if (n.length() > 24) {
            n = n.substring(0, 24).strip();
        }

        if (n.isEmpty()) {
            nicknames.remove(id);
            return true;
        }

        if (!nicknames.containsKey(id) && nicknames.size() >= 150) {
            return false;
        }

        nicknames.put(id, n);
        return true;
    }

    public static Path dataDir() {
        return Folders.DATA;
    }

    public static Set<UUID> shareTrust(String server) {
        return shareTrust.getOrDefault(server, Set.of());
    }

    public static void setShareTrust(String server, Set<UUID> ids) {
        if (ids.isEmpty()) {
            shareTrust.remove(server);
        } else {
            shareTrust.put(server, Collections.unmodifiableSet(new LinkedHashSet<>(ids)));
        }
    }

    public static Set<String> sharingServers() {
        return shareTrust.keySet();
    }

    public static String relayKeyName(String host, int port) {
        return host.trim().toLowerCase(Locale.ROOT) + ":" + port;
    }

    public static float playerVolume(UUID id) {
        return id == null ? 1.0F : playerVolumes.getOrDefault(id, 1.0F);
    }

    public static void setPlayerVolume(UUID id, float v) {
        v = Math.round(clamp(v, 0.0F, 2.0F) * 20.0F) / 20.0F;
        if (Math.abs(v - 1.0F) < 0.001F) {
            playerVolumes.remove(id);
        } else {
            playerVolumes.put(id, v);
        }
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private Config() {
    }

    public static void load() {
        if (!Files.exists(FILE)) {
            save();
        } else {
            Properties p = new Properties();

            try (Reader r = Files.newBufferedReader(FILE)) {
                p.load(r);
            } catch (IOException e) {
                PhoneLink.LOG.warn("Could not read {}", FILE, e);
            }

            read(p);
            if (p.getProperty("coinsEarned") == null) {
                long spent = 0L;

                for (String id : owned) {
                    Cosmetics.Item i = Cosmetics.item(id);
                    if (i != null) {
                        spent += i.price();
                    }
                }

                coinsEarned = coins + spent;
            }

            lastSnapshot = Backup.snapshot();
        }
    }

    static void read(Properties p) {
        relay = p.getProperty("relay", relay).trim();
        if (relay.equals(Relays.BEFORE)) {
            // The relay everyone used until 1.1.0 has moved
            relay = Relays.DEFAULT;
        }

        pixelNotes = Boolean.parseBoolean(p.getProperty("pixelNotes", String.valueOf(pixelNotes)));
        pixelCoins = Boolean.parseBoolean(p.getProperty("pixelCoins", String.valueOf(pixelCoins)));
        for (String fp : p.getProperty("movedTo", "").split(",")) {
            if (fp.matches("[0-9a-f]{64}")) {
                movedTo.add(fp);
            }
        }

        micDevice = p.getProperty("micDevice", micDevice);
        ringtone = Boolean.parseBoolean(p.getProperty("ringtone", String.valueOf(ringtone)));
        ringtoneSound = p.getProperty("ringtoneSound", ringtoneSound);
        steadyPhone = Boolean.parseBoolean(p.getProperty("steadyPhone", String.valueOf(steadyPhone)));
        try {
            handArm = Math.max(0, Math.min(3, Integer.parseInt(p.getProperty("handArm", Boolean.parseBoolean(p.getProperty("hideHandArm")) ? "3" : "0").trim())));
        } catch (NumberFormatException e) {
            handArm = 0;
        }

        try {
            screenFlip = Math.max(0, Math.min(2, Integer.parseInt(p.getProperty("screenFlip", "0").strip())));
        } catch (NumberFormatException e) {
            screenFlip = 0;
        }

        sidewaysMiddle = Boolean.parseBoolean(p.getProperty("sidewaysMiddle", String.valueOf(sidewaysMiddle)));
        welcomeSeen = Boolean.parseBoolean(p.getProperty("welcomeSeen", String.valueOf(welcomeSeen)));
        macVideoPlayer = Boolean.parseBoolean(p.getProperty("macVideoPlayer", "false"));
        streamerMode = Boolean.parseBoolean(p.getProperty("streamerMode", "false"));
        myEmoji.clear();

        for (String w : p.getProperty("myEmoji", "").split(",")) {
            if (w.matches("[0-9a-f]{12}")) {
                myEmoji.add(w);
            }
        }

        recentEmoji.clear();

        for (String w : p.getProperty("recentEmoji", "").split(",")) {
            if (!w.isBlank()) {
                recentEmoji.add(w);
            }
        }

        emojiNames.clear();

        for (String w : p.getProperty("emojiNames", "").split(",")) {
            int eq = w.indexOf('=');
            if (eq == 12) {
                emojiNames.put(w.substring(0, 12), w.substring(13));
            }
        }

        myFilter.clear();

        for (String w : p.getProperty("myFilter", "").split("\n")) {
            if (!w.isBlank()) {
                myFilter.add(w);
            }
        }

        musicRecentSc.clear();

        for (String w : p.getProperty("musicRecentSc", "").split(" ")) {
            if (w.startsWith("https://soundcloud.com/")) {
                musicRecentSc.add(w);
            }
        }

        filterPresets.clear();

        for (String w : p.getProperty("filterPresets", "").split(",")) {
            if (!w.isBlank()) {
                filterPresets.add(w);
            }
        }

        filterChanged();
        homeOrder = p.getProperty("homeOrder", homeOrder);
        homeHidden = new LinkedHashSet<>();

        for (String k : p.getProperty("homeHidden", "").split(",")) {
            if (!k.isBlank()) {
                homeHidden.add(k.strip());
            }
        }

        try {
            homeColumns = Integer.parseInt(p.getProperty("homeColumns", "3")) == 4 ? 4 : 3;
            homeClock = Math.max(0, Math.min(2, Integer.parseInt(p.getProperty("homeClock", "0"))));
            homeClockShade = !"false".equals(p.getProperty("homeClockShade"));
            phoneFont = Math.max(0, Math.min(5, Integer.parseInt(p.getProperty("phoneFont", "0"))));
            homeTheme = Math.max(0, Math.min(9, Integer.parseInt(p.getProperty("homeTheme", "0"))));
        } catch (NumberFormatException ignored) {
        }

        homeLabels = Boolean.parseBoolean(p.getProperty("homeLabels", "true"));
        lightMode = Boolean.parseBoolean(p.getProperty("lightMode", "false"));

        try {
            homeIconOpacity = Math.max(20, Math.min(100, Integer.parseInt(p.getProperty("homeIconOpacity", "100"))));
        } catch (NumberFormatException e) {
            homeIconOpacity = 100;
        }

        chessSave = p.getProperty("chessSave", "");
        countMe = Boolean.parseBoolean(p.getProperty("countMe", "true"));
        String[] hb = p.getProperty("hopBest", "").split(",");

        for (int i = 0; i < hopBest.length && i < hb.length; i++) {
            try {
                hopBest[i] = Math.max(0, Math.min(100, Integer.parseInt(hb[i].trim())));
            } catch (NumberFormatException ignored) {
            }
        }

        try {
            chessWins = Integer.parseInt(p.getProperty("chessWins", "0"));
        } catch (NumberFormatException ignored) {
        }

        sweeperEasy = Math.max(0, intProp(p, "sweeperEasy"));
        sweeperMedium = Math.max(0, intProp(p, "sweeperMedium"));
        sweeperHard = Math.max(0, intProp(p, "sweeperHard"));
        sweeperLevel = Math.max(0, Math.min(2, intProp(p, "sweeperLevel")));
        shareGameSound = Boolean.parseBoolean(p.getProperty("shareGameSound", "false"));
        mineSound = Math.max(0, Math.min(2, p.containsKey("mineSound") ? intProp(p, "mineSound") : 1));
        mineMuted = Boolean.parseBoolean(p.getProperty("mineMuted", "false"));

        try {
            presence = Math.max(0, Math.min(3, Integer.parseInt(p.getProperty("presence", String.valueOf(presence)))));
        } catch (NumberFormatException ignored) {
        }

        shareServer = Boolean.parseBoolean(p.getProperty("shareServer", String.valueOf(shareServer)));
        showPhoneToOthers = Boolean.parseBoolean(p.getProperty("showPhoneToOthers", "true"));
        notifications = Boolean.parseBoolean(p.getProperty("notifications", String.valueOf(notifications)));
        onlineAlerts = Boolean.parseBoolean(p.getProperty("onlineAlerts", String.valueOf(onlineAlerts)));
        nearbyVoices = Boolean.parseBoolean(p.getProperty("nearbyVoices", String.valueOf(nearbyVoices)));
        contactsOnly = Boolean.parseBoolean(p.getProperty("contactsOnly", String.valueOf(contactsOnly)));
        autoUpdate = Boolean.parseBoolean(p.getProperty("autoUpdate", String.valueOf(autoUpdate)));
        streamTwitch = p.getProperty("streamTwitch", streamTwitch);
        streamYouTube = p.getProperty("streamYouTube", streamYouTube);

        try {
            streamSendTo = Math.floorMod(Integer.parseInt(p.getProperty("streamSendTo", "0").trim()), 3);
        } catch (NumberFormatException e) {
            streamSendTo = 0;
        }

        try {
            videoFps = Math.max(2, Math.min(30, Integer.parseInt(p.getProperty("videoFps", String.valueOf(videoFps)).trim())));
            noiseSuppression = NoiseGate.Mode.valueOf(p.getProperty("noiseSuppression", noiseSuppression.name()).trim().toUpperCase(Locale.ROOT));
            videoQuality = VideoQuality.valueOf(p.getProperty("videoQuality", videoQuality.name()).trim().toUpperCase(Locale.ROOT));
            handPhone = HandPhone.valueOf(p.getProperty("handPhone", handPhone.name()).trim().toUpperCase(Locale.ROOT));
            callVolume = clamp(Float.parseFloat(p.getProperty("callVolume", String.valueOf(callVolume)).trim()), 0.0F, 2.0F);
            cardBio = p.getProperty("cardBio", "");
            cardPronouns = p.getProperty("cardPronouns", "");
            cardLink = p.getProperty("cardLink", "");
            cardColor = parseIntSafe(p.getProperty("cardColor", ""), cardColor);
            streamCorner = Math.max(0, Math.min(3, parseIntSafe(p.getProperty("streamCorner", ""), 2)));
            mitchMic = !"false".equals(p.getProperty("mitchMic"));
            mitchGameSound = !"false".equals(p.getProperty("mitchGameSound"));
            petKind = p.getProperty("petKind", "");
            petName = p.getProperty("petName", "");
            petFed = parseLongSafe(p.getProperty("petFed", ""), 0L);
            petPetted = parseLongSafe(p.getProperty("petPetted", ""), 0L);
            mediaVolume = clamp(Float.parseFloat(p.getProperty("mediaVolume", String.valueOf(mediaVolume)).trim()), 0.0F, 1.0F);
        } catch (IllegalArgumentException ignored) {
        }

        try {
            phoneOffset = clamp(Float.parseFloat(p.getProperty("phoneOffset", String.valueOf(phoneOffset)).trim()), 0.0F, 1.0F);
            phoneSize = PhoneSize.valueOf(p.getProperty("phoneSize", phoneSize.name()).trim().toUpperCase(Locale.ROOT));
            phoneDistance = PhoneDistance.valueOf(p.getProperty("phoneDistance", phoneDistance.name()).trim().toUpperCase(Locale.ROOT));
            phoneHeight = PhoneHeight.valueOf(p.getProperty("phoneHeight", phoneHeight.name()).trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
        }

        boolean fromPhone = Boolean.parseBoolean(p.getProperty("selfieFromPhone", "true"));

        try {
            selfieDistance = clamp(Float.parseFloat(p.getProperty("selfieDistance", fromPhone ? "0.9" : "1.2").trim()), 0.7F, 2.0F);
        } catch (NumberFormatException ignored) {
        }

        selfieFromHand = Boolean.parseBoolean(p.getProperty("selfieFromHand", String.valueOf(selfieFromHand)));
        selfieRunFront = Boolean.parseBoolean(p.getProperty("selfieRunFront", String.valueOf(selfieRunFront)));

        try {
            int f = Integer.parseInt(p.getProperty("selfieFov", "0").strip());
            selfieFov = f == 0 ? 0 : Math.max(30, Math.min(110, f));
        } catch (NumberFormatException e) {
            selfieFov = 0;
        }

        photoPortrait = Boolean.parseBoolean(p.getProperty("photoPortrait", String.valueOf(photoPortrait)));

        try {
            blocksBest = Math.max(0, Integer.parseInt(p.getProperty("blocksBest", "0").trim()));
            headAvatars = Boolean.parseBoolean(p.getProperty("headAvatars", "true"));
            stackerMarathonBest = intProp(p, "stackerMarathonBest");
            stackerSprintBest = intProp(p, "stackerSprintBest");
            stackerBlitzBest = intProp(p, "stackerBlitzBest");
            stackerWins = intProp(p, "stackerWins");
            snakeBest = intProp(p, "snakeBest");
            snakeApples = intProp(p, "snakeApples");
            flapBest = intProp(p, "flapBest");
            runBest = intProp(p, "runBest");
            runEmeralds = intProp(p, "runEmeralds");
            siegeUnlocked = Math.max(1, Math.min(siegeStars.length, intProp(p, "siegeUnlocked")));
            String[] stars = p.getProperty("siegeStars", "").split(",");

            for (int i = 0; i < siegeStars.length; i++) {
                try {
                    siegeStars[i] = i < stars.length ? Math.max(0, Math.min(3, Integer.parseInt(stars[i].trim()))) : 0;
                } catch (NumberFormatException e) {
                    siegeStars[i] = 0;
                }
            }

            coins = intProp(p, "coins");
            coinsEarned = Math.max(coins, longProp(p, "coinsEarned"));
            profileTime = longProp(p, "profileTime");
            backup = Boolean.parseBoolean(p.getProperty("backup", "true"));
            stackerLines = intProp(p, "stackerLines");
            blocksLines = intProp(p, "blocksLines");
            gamesPlayed = intProp(p, "gamesPlayed");
            String keys = p.getProperty("stackerKeys", "");
            String[] ks = keys.split(",");
            if (ks.length == stackerKeys.length && "sdl".equals(p.getProperty("stackerKeyCodes", "glfw"))) {
                for (int i = 0; i < ks.length; i++) {
                    try {
                        stackerKeys[i] = Math.max(0, Integer.parseInt(ks[i].trim()));
                    } catch (NumberFormatException ignored) {
                        stackerKeys[i] = STACKER_DEFAULT_KEYS[i];
                    }
                }
            }

            readKeybeatKeys(p.getProperty("keybeatKeys", ""), p.getProperty("keybeatKeyCodes", "glfw"));
            stackerDas = Math.max(0, Math.min(500, Integer.parseInt(p.getProperty("stackerDas", "167").trim())));
            stackerArr = Math.max(0, Math.min(200, Integer.parseInt(p.getProperty("stackerArr", "33").trim())));
            stackerSdf = Math.max(1, Math.min(41, Integer.parseInt(p.getProperty("stackerSdf", "20").trim())));
            goalsDone.clear();
            owned.clear();
            equipped.clear();

            for (String g : p.getProperty("goalsDone", "").split(",")) {
                if (!g.isBlank()) {
                    goalsDone.add(g.strip());
                }
            }

            for (String o : p.getProperty("owned", "").split(",")) {
                if (!o.isBlank()) {
                    owned.add(o.strip());
                }
            }

            for (String e : p.getProperty("equipped", "").split(",")) {
                int eq = e.indexOf('=');
                if (eq > 0) {
                    equipped.put(e.substring(0, eq).strip(), e.substring(eq + 1).strip());
                }
            }

            itemColors.clear();

            for (String e : p.getProperty("itemColors", "").split(",")) {
                int eq = e.indexOf('=');
                int colon = e.indexOf(':', eq + 1);
                if (eq > 0 && colon >= 0) {
                    try {
                        itemColors.put(
                            e.substring(0, eq).strip(),
                            new int[]{
                                0xFF000000 | Integer.parseInt(e.substring(eq + 1, colon).strip(), 16),
                                0xFF000000 | Integer.parseInt(e.substring(colon + 1).strip(), 16)
                            }
                        );
                    } catch (NumberFormatException ignored) {
                    }
                }
            }

            fadeDirection = Math.floorMod(Integer.parseInt(p.getProperty("fadeDirection", "0").trim()), 3);
        } catch (NumberFormatException ignored) {
        }

        relayKeys.clear();

        for (String k : p.stringPropertyNames()) {
            String v = p.getProperty(k).trim();
            if (k.startsWith("relayKey.") && v.matches("[0-9a-f]{64}")) {
                relayKeys.put(k.substring(9), v);
            }
        }

        shareTrust.clear();

        for (String k : p.stringPropertyNames()) {
            if (k.startsWith("share.")) {
                Set<UUID> ids = new LinkedHashSet<>();

                for (String part : p.getProperty(k).split(",")) {
                    try {
                        if (!part.isBlank()) {
                            ids.add(UUID.fromString(part.trim()));
                        }
                    } catch (IllegalArgumentException ignored) {
                    }
                }

                setShareTrust(k.substring(6), ids);
            }
        }

        playerVolumes.clear();

        for (String k : p.stringPropertyNames()) {
            if (k.startsWith("volume.")) {
                try {
                    setPlayerVolume(UUID.fromString(k.substring(7)), Float.parseFloat(p.getProperty(k).trim()));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        mutedChats.clear();

        for (String part : p.getProperty("mutedChats", "").split(",")) {
            if (!part.isBlank()) {
                try {
                    setMuted(UUID.fromString(part.trim()), true);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        nicknames.clear();
        favorites.clear();

        for (String k : p.stringPropertyNames()) {
            if (k.startsWith("fav.")) {
                try {
                    favorites.add(UUID.fromString(k.substring(4)));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        ringtoneFor.clear();

        for (String k : p.stringPropertyNames()) {
            if (k.startsWith("ringtoneFor.")) {
                try {
                    ringtoneFor.put(UUID.fromString(k.substring("ringtoneFor.".length())), p.getProperty(k));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        extra.clear();

        for (String k : p.stringPropertyNames()) {
            if (k.startsWith("px.") && k.length() < 90) {
                String v = p.getProperty(k);
                if (v != null && v.length() <= 8192) {
                    extra.put(k.substring(3), v);
                }
            }
        }

        games.clear();

        for (String k : p.stringPropertyNames()) {
            if (k.startsWith("game.") && k.length() > 5 && k.length() < 80) {
                String v = p.getProperty(k);
                if (v != null && v.length() <= 8192) {
                    games.put(k.substring(5), v);
                }
            }
        }

        for (String k : p.stringPropertyNames()) {
            if (k.startsWith("nick.")) {
                try {
                    setNickname(UUID.fromString(k.substring(5)), p.getProperty(k));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    private static int parseIntSafe(String s, int def) {
        try {
            return s != null && !s.isBlank() ? Integer.parseInt(s.trim()) : def;
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static long parseLongSafe(String s, long def) {
        try {
            return s != null && !s.isBlank() ? Long.parseLong(s.trim()) : def;
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static void save() {
        String snap = Backup.snapshot();
        if (lastSnapshot != null && !snap.equals(lastSnapshot)) {
            profileTime = System.currentTimeMillis();
        }

        lastSnapshot = snap;
        Properties p = write();

        try {
            Files.createDirectories(FILE.getParent());

            try (Writer w = Files.newBufferedWriter(FILE)) {
                p.store(w, "The Phone Mod - set 'relay' to the address of your group's relay (host:port)");
            }
        } catch (IOException e) {
            PhoneLink.LOG.warn("Could not write {}", FILE, e);
        }
    }

    static Properties write() {
        Properties p = new Properties();
        p.setProperty("relay", relay);
        p.setProperty("pixelCoins", String.valueOf(pixelCoins));
        p.setProperty("pixelNotes", String.valueOf(pixelNotes));
        p.setProperty("movedTo", String.join(",", movedTo));
        p.setProperty("ringtone", String.valueOf(ringtone));
        p.setProperty("shareServer", String.valueOf(shareServer));
        p.setProperty("showPhoneToOthers", String.valueOf(showPhoneToOthers));
        p.setProperty("notifications", String.valueOf(notifications));
        p.setProperty("onlineAlerts", String.valueOf(onlineAlerts));
        p.setProperty("contactsOnly", String.valueOf(contactsOnly));
        p.setProperty("autoUpdate", String.valueOf(autoUpdate));
        p.setProperty("streamTwitch", streamTwitch);
        p.setProperty("streamYouTube", streamYouTube);
        p.setProperty("streamSendTo", String.valueOf(streamSendTo));
        p.setProperty("handPhone", handPhone.name());
        p.setProperty("phoneSize", phoneSize.name());
        p.setProperty("phoneOffset", String.valueOf(phoneOffset));
        p.setProperty("phoneDistance", phoneDistance.name());
        p.setProperty("phoneHeight", phoneHeight.name());
        p.setProperty("selfieDistance", String.valueOf(selfieDistance));
        p.setProperty("selfieFromHand", String.valueOf(selfieFromHand));
        p.setProperty("selfieRunFront", String.valueOf(selfieRunFront));
        p.setProperty("selfieFov", String.valueOf(selfieFov));
        p.setProperty("photoPortrait", String.valueOf(photoPortrait));
        p.setProperty("blocksBest", String.valueOf(blocksBest));
        p.setProperty("headAvatars", String.valueOf(headAvatars));
        p.setProperty("stackerMarathonBest", String.valueOf(stackerMarathonBest));
        p.setProperty("stackerSprintBest", String.valueOf(stackerSprintBest));
        p.setProperty("stackerBlitzBest", String.valueOf(stackerBlitzBest));
        p.setProperty("stackerWins", String.valueOf(stackerWins));
        p.setProperty("snakeBest", String.valueOf(snakeBest));
        p.setProperty("snakeApples", String.valueOf(snakeApples));
        p.setProperty("flapBest", String.valueOf(flapBest));
        p.setProperty("runBest", String.valueOf(runBest));
        p.setProperty("runEmeralds", String.valueOf(runEmeralds));
        p.setProperty("siegeUnlocked", String.valueOf(siegeUnlocked));
        p.setProperty("siegeStars", String.join(",", Arrays.stream(siegeStars).mapToObj(String::valueOf).toList()));
        p.setProperty("coins", String.valueOf(coins));
        p.setProperty("stackerLines", String.valueOf(stackerLines));
        p.setProperty("blocksLines", String.valueOf(blocksLines));
        p.setProperty("gamesPlayed", String.valueOf(gamesPlayed));
        p.setProperty("goalsDone", String.join(",", goalsDone));
        StringBuilder ks = new StringBuilder();

        for (int k : stackerKeys) {
            ks.append(ks.isEmpty() ? "" : ",").append(k);
        }

        p.setProperty("stackerKeys", ks.toString());
        p.setProperty("stackerKeyCodes", "sdl");
        StringBuilder kb = new StringBuilder();

        for (int k : keybeatKeys) {
            kb.append(kb.isEmpty() ? "" : ",").append(k);
        }

        p.setProperty("keybeatKeys", kb.toString());
        p.setProperty("keybeatKeyCodes", "sdl");
        p.setProperty("stackerDas", String.valueOf(stackerDas));
        p.setProperty("stackerArr", String.valueOf(stackerArr));
        p.setProperty("stackerSdf", String.valueOf(stackerSdf));
        p.setProperty("owned", String.join(",", owned));
        StringBuilder eq = new StringBuilder();

        for (Entry<String, String> e : equipped.entrySet()) {
            eq.append(eq.isEmpty() ? "" : ",").append(e.getKey()).append('=').append(e.getValue());
        }

        p.setProperty("equipped", eq.toString());
        StringBuilder ic = new StringBuilder();

        for (Entry<String, int[]> e : itemColors.entrySet()) {
            ic.append(ic.isEmpty() ? "" : ",")
                .append(e.getKey())
                .append('=')
                .append(String.format("%06X:%06X", e.getValue()[0] & 16777215, e.getValue()[1] & 16777215));
        }

        p.setProperty("itemColors", ic.toString());
        p.setProperty("fadeDirection", String.valueOf(fadeDirection));

        for (Entry<String, Set<UUID>> e : shareTrust.entrySet()) {
            StringBuilder sb = new StringBuilder();

            for (UUID id : e.getValue()) {
                sb.append(sb.length() == 0 ? "" : ",").append(id);
            }

            p.setProperty("share." + e.getKey(), sb.toString());
        }

        p.setProperty("nearbyVoices", String.valueOf(nearbyVoices));
        p.setProperty("videoFps", String.valueOf(videoFps));
        p.setProperty("videoQuality", videoQuality.name());
        p.setProperty("noiseSuppression", noiseSuppression.name());
        p.setProperty("callVolume", String.valueOf(callVolume));
        p.setProperty("mediaVolume", String.valueOf(mediaVolume));
        p.setProperty("cardBio", cardBio);
        p.setProperty("cardPronouns", cardPronouns);
        p.setProperty("cardLink", cardLink);
        p.setProperty("cardColor", String.valueOf(cardColor));
        p.setProperty("streamCorner", String.valueOf(streamCorner));
        p.setProperty("mitchMic", String.valueOf(mitchMic));
        p.setProperty("mitchGameSound", String.valueOf(mitchGameSound));
        p.setProperty("petKind", petKind);
        p.setProperty("petName", petName);
        p.setProperty("petFed", String.valueOf(petFed));
        p.setProperty("petPetted", String.valueOf(petPetted));
        p.setProperty("micDevice", micDevice);
        playerVolumes.forEach((idx, v) -> p.setProperty("volume." + idx, String.valueOf(v)));
        relayKeys.forEach((addr, fp) -> p.setProperty("relayKey." + addr, fp));
        nicknames.forEach((idx, n) -> p.setProperty("nick." + idx, n));
        games.forEach((k, v) -> p.setProperty("game." + k, v));
        favorites.forEach(idx -> p.setProperty("fav." + idx, "true"));
        p.setProperty("ringtoneSound", ringtoneSound);
        p.setProperty("steadyPhone", String.valueOf(steadyPhone));
        p.setProperty("handArm", String.valueOf(handArm));
        p.setProperty("hideHandArm", String.valueOf(handArm == 3));
        p.setProperty("screenFlip", String.valueOf(screenFlip));
        p.setProperty("sidewaysMiddle", String.valueOf(sidewaysMiddle));
        p.setProperty("welcomeSeen", String.valueOf(welcomeSeen));
        p.setProperty("macVideoPlayer", String.valueOf(macVideoPlayer));
        p.setProperty("streamerMode", String.valueOf(streamerMode));
        p.setProperty("myEmoji", String.join(",", myEmoji));
        p.setProperty("recentEmoji", String.join(",", recentEmoji));
        StringBuilder en = new StringBuilder();

        for (Entry<String, String> e : emojiNames.entrySet()) {
            en.append(en.isEmpty() ? "" : ",").append(e.getKey()).append('=').append(e.getValue());
        }

        p.setProperty("emojiNames", en.toString());
        p.setProperty("myFilter", String.join("\n", myFilter));
        p.setProperty("filterPresets", String.join(",", filterPresets));
        p.setProperty("musicRecentSc", String.join(" ", musicRecentSc));
        p.setProperty("homeOrder", homeOrder);
        p.setProperty("homeHidden", String.join(",", homeHidden));
        p.setProperty("homeColumns", String.valueOf(homeColumns));
        p.setProperty("homeLabels", String.valueOf(homeLabels));
        p.setProperty("homeClock", String.valueOf(homeClock));
        p.setProperty("homeClockShade", String.valueOf(homeClockShade));
        p.setProperty("lightMode", String.valueOf(lightMode));
        p.setProperty("homeIconOpacity", String.valueOf(homeIconOpacity));
        p.setProperty("phoneFont", String.valueOf(phoneFont));
        p.setProperty("homeTheme", String.valueOf(homeTheme));
        p.setProperty("chessSave", chessSave);
        p.setProperty("countMe", String.valueOf(countMe));
        StringBuilder hb = new StringBuilder();

        for (int b : hopBest) {
            hb.append(hb.isEmpty() ? "" : ",").append(b);
        }

        p.setProperty("hopBest", hb.toString());
        p.setProperty("chessWins", String.valueOf(chessWins));
        p.setProperty("sweeperEasy", String.valueOf(sweeperEasy));
        p.setProperty("sweeperMedium", String.valueOf(sweeperMedium));
        p.setProperty("sweeperHard", String.valueOf(sweeperHard));
        p.setProperty("sweeperLevel", String.valueOf(sweeperLevel));
        p.setProperty("shareGameSound", String.valueOf(shareGameSound));
        p.setProperty("mineSound", String.valueOf(mineSound));
        p.setProperty("mineMuted", String.valueOf(mineMuted));
        p.setProperty("presence", String.valueOf(presence));
        ringtoneFor.forEach((idx, r) -> p.setProperty("ringtoneFor." + idx, r));
        extra.forEach((k, v) -> p.setProperty("px." + k, v));
        p.setProperty("mutedChats", String.join(",", mutedChats.stream().map(UUID::toString).sorted().toList()));
        p.setProperty("coinsEarned", String.valueOf(coinsEarned));
        p.setProperty("profileTime", String.valueOf(profileTime));
        p.setProperty("backup", String.valueOf(backup));
        return p;
    }

    private static long longProp(Properties p, String key) {
        try {
            return Math.max(0L, Long.parseLong(p.getProperty(key, "0").trim()));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static int intProp(Properties p, String key) {
        try {
            return (int)Math.max(0L, Math.min(2147483647L, Long.parseLong(p.getProperty(key, "0").trim())));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public enum HandPhone {
        OFF,
        WHEN_OPEN,
        ALWAYS;

        public HandPhone next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }

    public enum PhoneDistance {
        CLOSE,
        NORMAL,
        FAR;

        public PhoneDistance next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }

    public enum PhoneHeight {
        LOW,
        MIDDLE,
        HIGH;

        public PhoneHeight next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }

    public enum PhoneSize {
        SMALL,
        LARGE;

        public PhoneSize next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }

    public enum VideoQuality {
        LOW(216, 384, 0.55F),
        MEDIUM(270, 480, 0.65F),
        HIGH(360, 640, 0.75F),
        ULTRA(540, 960, 0.82F);

        public final int width;
        public final int height;
        public final float jpegQuality;

        VideoQuality(int width, int height, float jpegQuality) {
            this.width = width;
            this.height = height;
            this.jpegQuality = jpegQuality;
        }

        public VideoQuality next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }
}
