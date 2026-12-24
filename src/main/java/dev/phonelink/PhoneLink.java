package dev.phonelink;

import dev.phonelink.call.AudioIO;
import dev.phonelink.call.CallManager;
import dev.phonelink.call.NearbyPlaces;
import dev.phonelink.chat.ChatVideos;
import dev.phonelink.chat.CustomEmoji;
import dev.phonelink.chat.Rich;
import dev.phonelink.compat.Compat;
import dev.phonelink.compat.PhoneSounds;
import dev.phonelink.games.Battle;
import dev.phonelink.games.CardsOnline;
import dev.phonelink.games.ChessOnline;
import dev.phonelink.games.Digger;
import dev.phonelink.games.FourOnline;
import dev.phonelink.games.Sketch;
import dev.phonelink.live.LiveAudio;
import dev.phonelink.live.Mitch;
import dev.phonelink.media.Avatars;
import dev.phonelink.media.Photos;
import dev.phonelink.media.WebView;
import dev.phonelink.music.Spotify;
import dev.phonelink.net.Admin;
import dev.phonelink.net.Blog;
import dev.phonelink.net.CosmeticGrants;
import dev.phonelink.net.Directory;
import dev.phonelink.net.Google;
import dev.phonelink.net.Mine;
import dev.phonelink.net.Moving;
import dev.phonelink.net.PhoneLooks;
import dev.phonelink.net.Presence;
import dev.phonelink.net.RelayClient;
import dev.phonelink.net.RhythmBoard;
import dev.phonelink.net.Share;
import dev.phonelink.net.Social;
import dev.phonelink.proto.Proto;
import dev.phonelink.stream.StreamChat;
import dev.phonelink.tools.Alarms;
import dev.phonelink.ui.Notifications;
import dev.phonelink.ui.PhoneUi;
import dev.phonelink.video.GameSounds;
import dev.phonelink.video.Mp4;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PhoneLink implements ClientModInitializer {
    public static final String MOD_ID = "phonelink";
    public static final Logger LOG = LoggerFactory.getLogger("The Phone Mod");
    public static final PhoneData data = new PhoneData();
    public static final CallManager calls = new CallManager();
    public static RelayClient relay;
    public static KeyMapping openKey;
    public static volatile boolean voiceChatInstalled;
    private static PhoneUi ui;
    private static String lastStatus = null;
    private static long presenceQuietUntil;
    private static int ticks;
    private static boolean inWorld;
    private static boolean wasFocused = true;
    private static int historyAdded;
    public static volatile int lastHistoryAdded = -1;
    private static final int MAX_THREAD = 5000;
    public static volatile int lostCount;
    public static volatile int pausedCount;
    public static volatile int resumedCount;
    private static final Runnable selfTestTick = selfTestTick();
    private static final List<Waiting> waiting = new ArrayList<>();
    private static long lastWaitingSent;
    public static volatile int onlineCount = -1;
    public static volatile long onlineCountAt;

    public static PhoneUi ui() {
        return ui;
    }

    public void onInitializeClient() {
        Config.load();
        ui = new PhoneUi();
        data.load(Compat.myId());
        Photos.refresh();
        Updater.init();
        Google.startup();
        openKey = Compat.createKey("key.phonelink.open", 14);
        Compat.registerKey(openKey);
        Keys.register();
        Compat.registerHud();
        Compat.registerMenuHooks();
        relay = new RelayClient(PhoneLink::onFrame);
        relay.start();
        ClientTickEvents.END_CLIENT_TICK.register((EndTick)mc -> tick());
        // Runs on window close and again on JVM exit, some drivers crash in between
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            data.save();
            dev.phonelink.web.WebStore.flush();
            Updater.onStopping();
            dev.phonelink.media.Chromium.onStopping();
        });
        Runtime.getRuntime().addShutdownHook(new Thread(data::save, "The Phone Mod save"));
    }

    public static void onOpenKey() {
        if (!Compat.phoneOpen()) {
            if (HandPhone.takeOut()) {
                ui.onTakenOut();
            } else {
                Compat.openPhone();
            }
        }
    }

    private static void tick() {
        Backup.tick();
        Google.tick();
        WebView.tick();
        GameSounds.tick();
        Spotify.tick();
        StreamChat.tick();
        Presence.tick();
        Alarms.tick();
        Digger.tick();
        Sketch.tick();
        CardsOnline.update();
        LiveAudio.tick();
        Minecraft mc = Minecraft.getInstance();

        while (openKey.consumeClick()) {
            onOpenKey();
        }

        Keys.tick();
        if (mc.level == null) {
            HandPhone.putAway();
        } else if (!inWorld) {
            HandPhone.enteredWorld();
            Transfer.enteredWorld();
        }

        inWorld = mc.level != null;
        calls.tick();
        NearbyPlaces.tick();
        boolean focused = mc.isWindowActive();
        if (focused && !wasFocused) {
            AudioIO.onRefocus();
        }

        wasFocused = focused;
        AudioIO.watchdog();
        Share.tick();
        PhoneLooks.tick();
        data.tick();
        sendWaiting();
        ui.tick();
        if (selfTestTick != null) {
            selfTestTick.run();
        }

        if (ticks % 40 == 0) {
            countSongs();
        }

        if (++ticks % 40 == 0 && relay.online()) {
            String status = currentStatus(mc);
            if (!status.equals(lastStatus)) {
                lastStatus = status;
                relay.send((byte)10, Proto.w().s(status).done());
            }
        }
    }

    private static String songHeard = "";
    private static String songCounted = "";

    private static void countSongs() {
        String now = dev.phonelink.music.Music.nowPlaying();
        now = now == null ? "" : now.replaceFirst("  \\(\\+\\d+ more\\)$", "");
        if (!now.isEmpty() && now.equals(songHeard) && !now.equals(songCounted)) {
            songCounted = now;
            dev.phonelink.games.Rewards.count("songs");
        }

        songHeard = now;
    }

    private static String currentStatus(Minecraft mc) {
        if (mc.level == null) {
            return "In menus";
        }

        if (!Config.shareServer) {
            return "In game";
        }

        if (mc.hasSingleplayerServer()) {
            return "Singleplayer";
        }

        ServerData server = mc.getCurrentServer();
        return server == null ? "In game" : server.ip;
    }

    private static void onFrame(Proto.Frame f) {
        try {
            Proto.Reader r = f.reader();
            switch (f.type()) {
                case -80:
                    Mine.onVideoPart(r);
                    break;
                case -79:
                    Mine.onUploadAck(r.l(), r.i());
                    break;
                case -67:
                    LiveAudio.onAudio(r.u(), r.i(), r.b());
                    break;
                case 68: {
                    UUID from = r.u();
                    String name = r.s();
                    long msgId = r.l();
                    long time = r.l();
                    String text = r.s();
                    byte[] image = r.b();
                    if (data.blocked.containsKey(from)) {
                        return;
                    }

                    String photo = receivedPhoto(msgId, image, text);
                    Minecraft.getInstance().execute(() -> onText(from, from, name, msgId, time, text, photo));
                    break;
                }
                case 73:
                    AudioIO.onRemoteAudio(r.l(), r.u(), r.b());
                    break;
                case 74:
                    calls.onRemoteVideo(r.l(), r.u(), r.b());
                    break;
                case 79: {
                    UUID group = r.u();
                    UUID from = r.u();
                    String name = r.s();
                    long msgId = r.l();
                    long time = r.l();
                    String text = r.s();
                    byte[] image = r.b();
                    if (data.blocked.containsKey(from)) {
                        return;
                    }

                    String photo = receivedPhoto(msgId, image, text);
                    Minecraft.getInstance().execute(() -> onText(group, from, name, msgId, time, text, photo));
                    break;
                }
                case 85:
                    onHistory((byte)r.i(), new Proto.Frame((byte)0, r.b()).reader());
                    break;
                case 91: {
                    UUID from = r.u();
                    String name = r.s();
                    byte[] status = r.b();
                    Minecraft.getInstance().execute(() -> {
                        try {
                            Share.onShare(from, name, status);
                        } catch (IOException e) {
                            LOG.warn("Bad shared status from {}", name);
                        }
                    });
                    break;
                }
                case 93:
                    Avatars.onAvatar(r.u(), r.b());
                    break;
                case 123:
                    GameSounds.onCallSounds(r.l(), r.u(), r.b());
                    break;
                default:
                    Proto.Frame copy = f;
                    Minecraft.getInstance().execute(() -> onControl(copy));
            }
        } catch (Exception e) {
            LOG.warn("Bad frame {} from relay", f.type(), e);
        }
    }

    private static void onHistory(byte type, Proto.Reader r) throws IOException {
        PhoneData.Message m = new PhoneData.Message();
        UUID from = null;
        String name = "";
        UUID thread;
        byte[] image;
        switch (type) {
            case 68:
                from = thread = r.u();
                name = r.s();
                m.id = r.l();
                m.time = r.l();
                m.text = r.s();
                image = r.b();
                break;
            case 79:
                thread = r.u();
                from = r.u();
                name = r.s();
                m.id = r.l();
                m.time = r.l();
                m.text = r.s();
                image = r.b();
                break;
            case 84:
                long id = r.l();
                long time = r.l();
                String text = r.s();
                Minecraft.getInstance().execute(() -> {
                    if (onAnnouncement(id, time, text, true)) {
                        historyAdded++;
                    }
                });
                return;
            case 87:
                thread = r.u();
                m.id = r.l();
                m.time = r.l();
                m.text = r.s();
                image = r.b();
                m.outgoing = true;
                break;
            default:
                return;
        }

        if (from != null && from.equals(Compat.myId())) {
            m.outgoing = true;
            from = null;
        }

        if (from == null || !data.blocked.containsKey(from)) {
            m.from = m.outgoing ? null : from;
            m.fromName = m.outgoing ? "" : name;
            m.state = 1;
            UUID t = thread;
            UUID f = from;
            String n = name;
            Minecraft.getInstance().execute(() -> {
                if (!data.has(t, m) && (f == null || !data.blocked.containsKey(f))) {
                    if (f != null && !data.isGroup(t)) {
                        data.remember(f, n);
                    }

                    if (image.length == 0) {
                        if (data.add(t, m)) {
                            historyAdded++;
                        }
                    } else {
                        Photos.async(() -> {
                            if (f == null || !data.blocked.containsKey(f)) {
                                m.photo = receivedPhoto(m.id, image, m.text);
                                Minecraft.getInstance().execute(() -> {
                                    if (data.add(t, m)) {
                                        historyAdded++;
                                    }
                                });
                            }
                        });
                    }
                }
            });
        }
    }

    private static String receivedPhoto(long msgId, byte[] image, String text) {
        if (image.length == 0) {
            return "";
        }

        if (Rich.video(text) != null && Mp4.looksLikeMp4(image)) {
            return ChatVideos.saveReceived(image);
        }

        try {
            return Photos.saveReceived(msgId, image);
        } catch (Exception e) {
            LOG.warn("Ignored a received photo: {}", e.getMessage());
            return "";
        }
    }

    private static void onControl(Proto.Frame f) {
        try {
            Proto.Reader r = f.reader();
            switch (f.type()) {
                case -82: {
                    Moving.onFrame(r);
                    break;
                }
                case -81: {
                    calls.onLink(r.l(), r.i(), r.u(), r.i());
                    break;
                }
                case -78: {
                    Social.onMineReplied(r);
                    break;
                }
                case -77: {
                    ui.toast("The relay is restarting, your phone will reconnect");
                }
                case -76:
                case -67:
                case -63:
                case -62:
                case -61:
                case -60:
                case -59:
                case -58:
                case -57:
                case -56:
                case -55:
                case -54:
                case -53:
                case -52:
                case -51:
                case -50:
                case -49:
                case -48:
                case -47:
                case -46:
                case -45:
                case -44:
                case -43:
                case -42:
                case -41:
                case -40:
                case -39:
                case -38:
                case -37:
                case -36:
                case -35:
                case -34:
                case -33:
                case -32:
                case -31:
                case -30:
                case -29:
                case -28:
                case -27:
                case -26:
                case -25:
                case -24:
                case -23:
                case -22:
                case -21:
                case -20:
                case -19:
                case -18:
                case -17:
                case -16:
                case -15:
                case -14:
                case -13:
                case -12:
                case -11:
                case -10:
                case -9:
                case -8:
                case -7:
                case -6:
                case -5:
                case -4:
                case -3:
                case -2:
                case -1:
                case 0:
                case 1:
                case 2:
                case 3:
                case 4:
                case 5:
                case 6:
                case 7:
                case 8:
                case 9:
                case 10:
                case 11:
                case 12:
                case 13:
                case 14:
                case 15:
                case 16:
                case 17:
                case 18:
                case 19:
                case 20:
                case 21:
                case 22:
                case 23:
                case 24:
                case 25:
                case 26:
                case 27:
                case 28:
                case 29:
                case 30:
                case 31:
                case 32:
                case 33:
                case 34:
                case 35:
                case 36:
                case 37:
                case 38:
                case 39:
                case 40:
                case 41:
                case 42:
                case 43:
                case 44:
                case 45:
                case 46:
                case 47:
                case 48:
                case 49:
                case 50:
                case 51:
                case 52:
                case 53:
                case 54:
                case 55:
                case 56:
                case 57:
                case 58:
                case 59:
                case 60:
                case 61:
                case 62:
                case 63:
                case 64:
                case 65:
                case 68:
                case 73:
                case 74:
                case 76:
                case 79:
                case 85:
                case 87:
                case 88:
                case 89:
                case 90:
                case 91:
                case 93:
                default: {
                    break;
                }
                case -75: {
                    Directory.onPage(r);
                    break;
                }
                case -74: {
                    Directory.onInfo(r);
                    break;
                }
                case -73: {
                    PhoneLooks.onFrame(r);
                    break;
                }
                case -72: {
                    CosmeticGrants.onFrame(r);
                    break;
                }
                case -71: {
                    RhythmBoard.onTop(r);
                    break;
                }
                case -70: {
                    Admin.onOut(r);
                    break;
                }
                case -69: {
                    boolean on = r.z();
                    Admin.onState(on, r.more() && r.z());
                    break;
                }
                case -68: {
                    Social.onFollowed(r.u(), r.s());
                    break;
                }
                case -66: {
                    Social.onMineComments(r);
                    break;
                }
                case -65: {
                    Social.onCard(r);
                    break;
                }
                case -64: {
                    Social.onFollowing(r);
                    break;
                }
                case 66: {
                    String msg = r.s();
                    boolean aboutOldContact = Transfer.quiet() && msg.startsWith("That player isn't on");
                    if (!aboutOldContact && !Mine.onError(msg)) {
                        ui.toast(msg.replace("default PhoneLink", "default").replace("PhoneLink", "The Phone Mod"));
                    }
                    break;
                }
                case 67: {
                    String query = r.s();
                    if (!r.z()) {
                        ui.onLookup(query, null);
                        return;
                    }

                    UUID id = r.u();
                    String namex = r.s();
                    boolean onlinex = r.z();
                    String statusx = r.s();
                    data.remember(id, namex);
                    PhoneData.Contact found = data.person(id);
                    found.name = namex;
                    if (found.mutual()) {
                        found.online = onlinex;
                        found.status = statusx;
                    }

                    ui.onLookup(query, found);
                    break;
                }
                case 69: {
                    long id = r.l();
                    boolean now = r.z();
                    PhoneData.Message m = data.findOutgoing(id);
                    if (m != null) {
                        m.state = now ? 1 : 2;
                        data.markDirty();
                    }
                    break;
                }
                case 70: {
                    calls.onIncoming(r.l(), r.u(), r.s(), r.z(), null);
                    break;
                }
                case 71: {
                    long id = r.l();
                    Map<UUID, String> others = new LinkedHashMap<>();

                    for (int n = r.i(); n > 0; n--) {
                        others.put(r.u(), r.s());
                    }

                    calls.onParticipants(id, others);
                    break;
                }
                case 72: {
                    calls.onEnded(r.l(), r.s());
                    break;
                }
                case 75: {
                    UUID id = r.u();
                    String name = r.s();
                    boolean online = r.z();
                    String status = r.s();
                    int presence = r.more() ? r.i() : 0;
                    PhoneData.Contact cx = data.contacts.get(id);
                    if (cx != null) {
                        cx.presence = presence;
                        if (online && !cx.online && Config.onlineAlerts && System.currentTimeMillis() > presenceQuietUntil) {
                            ui.notifications
                                .post(
                                    Notifications.Kind.ONLINE,
                                    cx.shown() + " is online",
                                    status.isEmpty() ? "Tap Messages to say hi" : "Playing on " + status,
                                    "online:" + id
                                );
                        }

                        if (!name.isEmpty() && !name.equals(cx.name)) {
                            cx.name = name;
                            data.markDirty();
                        }

                        cx.online = online;
                        cx.status = status;
                    }
                    break;
                }
                case 77: {
                    PhoneData.Group gx = data.groups.computeIfAbsent(r.u(), idxx -> {
                        PhoneData.Group ng = new PhoneData.Group();
                        ng.id = idxx;
                        return ng;
                    });
                    gx.name = r.s();
                    gx.owner = r.u();
                    gx.members.clear();

                    for (int n = r.i(); n > 0; n--) {
                        gx.members.put(r.u(), r.s());
                    }

                    data.markDirty();
                    break;
                }
                case 78: {
                    data.groups.remove(r.u());
                    data.markDirty();
                    break;
                }
                case 80: {
                    long id = r.l();
                    UUID group = r.u();
                    calls.onIncoming(id, r.u(), r.s(), r.z(), group);
                    break;
                }
                case 81: {
                    PhoneData.Group g = data.groups.get(r.u());
                    long id = r.l();
                    boolean video = r.z();
                    if (g != null) {
                        g.activeCall = id;
                        g.activeCallVideo = video;
                    }
                    break;
                }
                case 82: {
                    UUID id = r.u();
                    onContact(id, r.s(), r.i(), r.z(), r.s());
                    PhoneData.Contact c = data.contacts.get(id);
                    if (c != null) {
                        c.presence = r.more() ? r.i() : 0;
                    }
                    break;
                }
                case 83: {
                    PhoneData.Message m = data.findOutgoing(r.l());
                    String reason = r.s();
                    if (m != null) {
                        m.state = 3;
                        data.markDirty();
                    }

                    ui.toast(reason);
                    break;
                }
                case 84: {
                    onAnnouncement(r.l(), r.l(), r.s(), false);
                    break;
                }
                case 86: {
                    long relayTime = r.l();
                    int count = r.i();
                    Photos.async(() -> Minecraft.getInstance().execute(() -> {
                        data.lastSync = relayTime;
                        data.markDirty();
                        LOG.info("The Phone Mod: history sync done: {} stored on the relay, {} new on this computer", count, historyAdded);
                        lastHistoryAdded = historyAdded;
                        if (historyAdded > 0) {
                            ui.toast("Loaded " + historyAdded + " message" + (historyAdded == 1 ? "" : "s") + " from your other devices");
                        }

                        historyAdded = 0;
                    }));
                    break;
                }
                case 92: {
                    data.blocked.clear();

                    for (int n = r.i(); n > 0; n--) {
                        UUID idx = r.u();
                        String namex = r.s();
                        data.blocked.put(idx, "?".equals(namex) ? data.names.getOrDefault(idx, namex) : namex);
                        data.contacts.remove(idx);
                    }

                    data.markDirty();
                    break;
                }
                case 94:
                case 95:
                case 96:
                case 97:
                case 98: {
                    Battle.onFrame(f);
                    ChessOnline.onFrame(f);
                    FourOnline.onFrame(f);
                    CardsOnline.onFrame(f);
                    Sketch.onFrame(f);
                    break;
                }
                case 99:
                case 100:
                case 101:
                case 102:
                case 105:
                case 106: {
                    Blog.onFrame(f);
                    break;
                }
                case 103: {
                    Backup.onProfile(r);
                    break;
                }
                case 104: {
                    Backup.onSaved(r);
                    break;
                }
                case 107: {
                    Google.onServices(r);
                    break;
                }
                case 108: {
                    Google.onReply(r);
                    break;
                }
                case 109: {
                    onlineCount = r.i();
                    onlineCountAt = System.currentTimeMillis();
                    break;
                }
                case 110: {
                    int n = r.i();
                    List<Mitch.Listing> l = new ArrayList<>();

                    for (int i = 0; i < n; i++) {
                        l.add(new Mitch.Listing(r.u(), r.s(), r.s(), r.i(), r.l()));
                    }

                    Minecraft.getInstance().execute(() -> Mitch.onList(l));
                    break;
                }
                case 111: {
                    UUID st = r.u();
                    String nm = r.s();
                    String ti = r.s();
                    int v = r.i();
                    boolean lv = r.z();
                    int ro = r.i();
                    Minecraft.getInstance().execute(() -> Mitch.onState(st, nm, ti, v, lv, ro));
                    break;
                }
                case 112: {
                    Mitch.onFrame(r.u(), r.b());
                    break;
                }
                case 113: {
                    UUID st = r.u();
                    long id = r.l();
                    UUID from = r.u();
                    String nm = r.s();
                    String tx = r.s();
                    int ro = r.i();
                    long time = r.l();
                    Minecraft.getInstance().execute(() -> Mitch.onChat(st, id, from, nm, tx, ro, time));
                    break;
                }
                case 114: {
                    UUID st = r.u();
                    int kind = r.i();
                    long id = r.l();
                    UUID target = r.u();
                    String tx = r.s();
                    Minecraft.getInstance().execute(() -> Mitch.onEvent(st, kind, id, target, tx));
                    break;
                }
                case 115: {
                    UUID st = r.u();
                    List<Mitch.Ban> mods = new ArrayList<>();
                    List<Mitch.Ban> bans = new ArrayList<>();
                    List<String> filters = new ArrayList<>();
                    int i = 0;

                    for (int n = r.i(); i < n; i++) {
                        mods.add(new Mitch.Ban(r.u(), r.s(), 0L));
                    }

                    i = 0;

                    for (int n = r.i(); i < n; i++) {
                        bans.add(new Mitch.Ban(r.u(), r.s(), r.l()));
                    }

                    i = 0;

                    for (int n = r.i(); i < n; i++) {
                        filters.add(r.s());
                    }

                    Minecraft.getInstance().execute(() -> Mitch.onRules(st, mods, bans, filters));
                    break;
                }
                case 116: {
                    String id = r.s();
                    String nm = r.s();
                    Minecraft.getInstance().execute(() -> CustomEmoji.onAdded(id, nm));
                    break;
                }
                case 117: {
                    CustomEmoji.onEmoji(r.s(), r.s(), r.b());
                    break;
                }
                case 118: {
                    Mine.onFeed(r);
                    break;
                }
                case 119: {
                    long id = r.l();
                    byte[] mp4 = r.b();
                    Mine.onVideo(id, mp4, r.more() ? r.b() : new byte[0]);
                    break;
                }
                case 120: {
                    Mine.onLikes(r.l(), r.i(), r.z());
                    break;
                }
                case 121: {
                    Mine.onDeleted(r.l());
                    break;
                }
                case 122: {
                    Mine.onPosted(r.l());
                }
            }
        } catch (Exception e) {
            LOG.warn("Bad frame {} from relay", f.type(), e);
        }
    }

    public static void debugTextWithAttachment(UUID thread, UUID from, String name, String text, byte[] attachment) {
        long id = System.nanoTime();
        long time = System.currentTimeMillis();
        Photos.async(() -> {
            String photo = receivedPhoto(id, attachment, text);
            Minecraft.getInstance().execute(() -> onText(thread, from, name, id, time, text, photo));
        });
    }

    public static void debugText(UUID thread, UUID from, String name, String text) {
        onText(thread, from, name, System.nanoTime(), System.currentTimeMillis(), text, "");
    }

    public static void debugPhotoText(UUID thread, UUID from, String name, String text, String photo) {
        onText(thread, from, name, System.nanoTime(), System.currentTimeMillis(), text, photo);
    }

    private static void onText(UUID thread, UUID from, String name, long msgId, long time, String text, String photo) {
        boolean group = !thread.equals(from);
        if (!data.blocked.containsKey(from)) {
            if (!group) {
                data.remember(from, name);
            }

            PhoneData.Message m = new PhoneData.Message();
            m.id = msgId;
            m.outgoing = false;
            m.from = from;
            m.fromName = name;
            m.time = time;
            m.text = text;
            m.photo = photo;
            m.state = 1;
            if (data.add(thread, m)) {
                List<PhoneData.Message> list = data.thread(thread);

                while (list.size() > 5000) {
                    list.remove(0);
                }

                boolean muted = Config.isMuted(thread);
                if (!ui.isViewingThread(thread)) {
                    data.unread.merge(thread, 1, Integer::sum);
                    if (muted) {
                        return;
                    }

                    boolean isPhoto = !photo.isEmpty();
                    String shown = Rich.preview(text);
                    String body = Rich.video(text) != null ? "Sent a video" : (isPhoto ? (shown.isEmpty() ? "Sent a photo" : "Photo: " + shown) : shown);
                    ui.notifications
                        .post(
                            isPhoto ? Notifications.Kind.PHOTO : Notifications.Kind.MESSAGE,
                            data.nameOf(thread),
                            group ? name + ": " + body : body,
                            "msg:" + thread
                        );
                }

                if (!muted && !Presence.dnd()) {
                    playMessage();
                }
            }
        }
    }

    public static void onRelayReady() {
        lastStatus = null;
        Moving.onRelayReady();
        PhoneLooks.onRelayReady();
        presenceQuietUntil = System.currentTimeMillis() + 5000L;
        sendPrivacy();
        historyAdded = 0;
        relay.send((byte)23, Proto.w().l(data.lastSync).done());
        Avatars.onRelayReady();
        Updater.check();

        for (PhoneData.Contact c : data.contacts.values()) {
            if (c.state == -1) {
                Transfer.quietFor(5000L);
                relay.send((byte)19, Proto.w().u(c.id).done());
            }
        }
    }

    private static void onContact(UUID id, String name, int state, boolean online, String status) {
        data.remember(id, name);
        PhoneData.Contact c = data.contacts.get(id);
        int before = c == null ? 0 : c.state;
        if (state == 0) {
            if (c != null) {
                data.contacts.remove(id);
                data.markDirty();
            }
        } else {
            if (c == null) {
                c = new PhoneData.Contact();
                c.id = id;
                data.contacts.put(id, c);
            }

            c.name = name;
            c.state = state;
            c.online = online;
            c.status = status;
            data.markDirty();
            if (state != before && !Moving.quiet()) {
                if (state == 2) {
                    ui.notifications.post(Notifications.Kind.REQUEST, name + " added you", "Add them back in Contacts", "contact:" + id);
                } else if (state == 3 && before == 1) {
                    ui.notifications.post(Notifications.Kind.REQUEST, name + " added you back", "You're now contacts", "contact:" + id);
                }
            }
        }
    }

    private static boolean onAnnouncement(long id, long time, String text, boolean quiet) {
        for (PhoneData.Message m : data.thread(PhoneData.ANNOUNCEMENTS)) {
            if (m.id == id) {
                return false;
            }
        }

        PhoneData.Message m = new PhoneData.Message();
        m.id = id;
        m.time = time;
        m.text = text;
        m.fromName = "Announcement";
        m.state = 1;
        data.add(PhoneData.ANNOUNCEMENTS, m);
        if (quiet) {
            return true;
        }

        if (!ui.isViewingThread(PhoneData.ANNOUNCEMENTS)) {
            data.unread.merge(PhoneData.ANNOUNCEMENTS, 1, Integer::sum);
        }

        ui.notifications.post(Notifications.Kind.ANNOUNCEMENT, "Announcement", text, "announce:" + id);
        playRing();
        return true;
    }

    public static void sendPrivacy() {
        if (relay != null && relay.online()) {
            relay.send((byte)21, Proto.w().i(Config.contactsOnly ? 1 : 0).done());
        }
    }

    public static void addContact(UUID id) {
        if (!relay.online()) {
            ui.toast(noService());
        } else {
            relay.send((byte)19, Proto.w().u(id).done());
        }
    }

    public static void block(UUID id) {
        if (!relay.online()) {
            ui.toast(noService());
        } else {
            relay.send((byte)27, Proto.w().u(id).done());
            data.blocked.put(id, data.realName(id));
            data.contacts.remove(id);
            Blog.hideAuthor(id);
            data.markDirty();
        }
    }

    public static void unblock(UUID id) {
        if (!relay.online()) {
            ui.toast(noService());
        } else {
            relay.send((byte)28, Proto.w().u(id).done());
            data.blocked.remove(id);
        }
    }

    public static void removeContact(UUID id) {
        if (relay.online()) {
            relay.send((byte)20, Proto.w().u(id).done());
        }

        data.contacts.remove(id);
        data.markDirty();
    }

    public static String noService() {
        return relay != null && relay.reconnecting ? relay.reconnectingText() : "No service";
    }

    public static void onRelayPaused() {
        pausedCount++;
        Google.onRelayLost();
        Blog.onRelayPaused();
        Directory.loading = false;
        Backup.onRelayLost();
    }

    public static void onRelayResumed() {
        resumedCount++;
        boolean kept = relay.resumeSupported;
        Admin.onRelayLost();
        Directory.onRelayLost();
        RhythmBoard.onRelayLost();
        Social.onRelayLost();
        Backup.onRelayLost();
        Google.onRelayLost();
        Blog.onRelayPaused();

        for (PhoneData.Group g : data.groups.values()) {
            g.activeCall = 0L;
        }

        if (!kept) {
            LOG.info("The Phone Mod: this relay doesn't keep places while reconnecting; ending calls and online games");
            calls.onRelayLost();
            Battle.onRelayLost();
            ChessOnline.onRelayLost();
            FourOnline.onRelayLost();
            CardsOnline.onRelayLost();
            Sketch.onRelayLost();
            Mitch.onRelayLost();
            relay.releaseHeld(false);
        }

        onRelayReady();
        if (kept) {
            calls.onRelayResumed();
            rejoin(Battle.room);
            rejoin(ChessOnline.room);
            rejoin(FourOnline.room);
            rejoin(CardsOnline.room);
            rejoin(Sketch.room);
            Mitch.onRelayResumed();
            relay.releaseHeld(true);
        }
    }

    private static void rejoin(long room) {
        if (room != 0L) {
            relay.send((byte)32, Proto.w().l(room).done());
        }
    }

    private static Runnable selfTestTick() {
        if (System.getProperty("phonelink.selftest") == null) {
            return null;
        }

        try {
            Method m = Class.forName("dev.phonelink.selftest.SelfTest").getMethod("tick");
            m.setAccessible(true);
            return () -> {
                try {
                    m.invoke(null);
                } catch (ReflectiveOperationException ex) {
                    LOG.warn("The Phone Mod self-test failed", ex);
                }
            };
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    public static void onRelayLost() {
        lostCount++;
        calls.onRelayLost();
        Battle.onRelayLost();
        ChessOnline.onRelayLost();
        FourOnline.onRelayLost();
        Minecraft.getInstance().execute(CardsOnline::onRelayLost);
        Sketch.onRelayLost();
        Admin.onRelayLost();
        Directory.onRelayLost();
        RhythmBoard.onRelayLost();
        Mitch.onRelayLost();
        Blog.onRelayLost();
        Social.onRelayLost();
        Backup.onRelayLost();
        Google.onRelayLost();

        for (PhoneData.Contact c : data.contacts.values()) {
            c.online = false;
        }

        for (PhoneData.Group g : data.groups.values()) {
            g.activeCall = 0L;
        }
    }

    public static void sendText(UUID to, String text, String photo) {
        PhoneData.Message m = new PhoneData.Message();
        m.id = ThreadLocalRandom.current().nextLong();
        m.outgoing = true;
        m.time = System.currentTimeMillis();
        m.text = text;
        m.photo = photo == null ? "" : photo;
        m.state = 0;
        boolean video = ChatVideos.isVideoFile(m.photo);
        boolean online = relay.online();
        if (!online) {
            String why = noService();
            ui.toast(why + (video ? " - the video will be sent when you're back online" : " - it will be sent when you're back online"));
        }

        boolean control = data.applyControl(to, Compat.myId(), text);
        if (!control) {
            data.thread(to).add(m);
            dev.phonelink.games.Rewards.count("texts");
            if (!m.photo.isEmpty() && !video) {
                dev.phonelink.games.Rewards.count("photo_texts");
            }
        }

        data.markDirty();
        if (online && waiting.isEmpty()) {
            transmit(to, m);
        } else {
            waiting.add(new Waiting(to, m, control));
        }
    }

    public static int waitingVideoCount() {
        int n = 0;

        for (Waiting w : waiting) {
            if (ChatVideos.isVideoFile(w.m().photo)) {
                n++;
            }
        }

        return n;
    }

    public static int waitingCount() {
        return waiting.size();
    }

    public static boolean isWaiting(PhoneData.Message m) {
        for (Waiting w : waiting) {
            if (w.m() == m) {
                return true;
            }
        }

        return false;
    }

    private static void sendWaiting() {
        if (!waiting.isEmpty() && relay.online()) {
            long now = System.currentTimeMillis();
            if (now - lastWaitingSent >= 400L) {
                lastWaitingSent = now;
                Waiting w = waiting.remove(0);
                if (w.control() || data.thread(w.to()).contains(w.m())) {
                    transmit(w.to(), w.m());
                }
            }
        }
    }

    private static void transmit(UUID to, PhoneData.Message m) {
        String text = m.text;
        boolean group = data.isGroup(to);
        byte type = (byte)(group ? 17 : 3);
        if (ChatVideos.isVideoFile(m.photo)) {
            Photos.async(() -> {
                try {
                    byte[] mp4 = ChatVideos.forSending(m.photo);
                    relay.send(type, Proto.w().u(to).l(m.id).s(text).b(mp4).done());
                } catch (Exception e) {
                    LOG.warn("Could not send video", e);
                    Minecraft.getInstance().execute(() -> {
                        m.state = 3;
                        ui.toast("Couldn't send the video");
                    });
                }
            });
        } else if (m.photo.isEmpty()) {
            relay.send(type, Proto.w().u(to).l(m.id).s(text).b(null).done());
        } else {
            Photos.async(() -> {
                try {
                    byte[] jpeg = Photos.forSending(m.photo);
                    relay.send(type, Proto.w().u(to).l(m.id).s(text).b(jpeg).done());
                } catch (Exception e) {
                    LOG.warn("Could not send photo", e);
                    Minecraft.getInstance().execute(() -> {
                        m.state = 3;
                        ui.toast("Couldn't send photo");
                    });
                }
            });
        }
    }

    public static void createGroup(String name, List<UUID> members) {
        if (!relay.online()) {
            ui.toast(noService());
        } else {
            Proto.Writer w = Proto.w().s(name).i(members.size());

            for (UUID m : members) {
                w.u(m);
            }

            relay.send((byte)13, w.done());
            dev.phonelink.games.Rewards.count("groups");
        }
    }

    public static void addToGroup(UUID group, UUID member) {
        if (relay.online()) {
            relay.send((byte)14, Proto.w().u(group).i(1).u(member).done());
        }
    }

    public static void leaveGroup(UUID group) {
        if (relay.online()) {
            relay.send((byte)15, Proto.w().u(group).done());
        }
    }

    public static void renameGroup(UUID group, String name) {
        if (relay.online()) {
            relay.send((byte)16, Proto.w().u(group).s(name).done());
        }
    }

    public static void lookup(String query) {
        if (!relay.online()) {
            ui.toast(noService());
        } else {
            relay.send((byte)2, Proto.w().s(query).done());
        }
    }

    public static void askOnlineCount() {
        onlineCountAt = System.currentTimeMillis();
        if (relay.online()) {
            relay.send((byte)45, new byte[0]);
        }
    }

    public static void sendCountMe() {
        if (relay.online()) {
            relay.send((byte)46, Proto.w().z(Config.countMe).done());
        }
    }

    public static void playClick(float pitch) {
        PhoneSounds.click(pitch);
    }

    public static void playRing() {
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2F, 0.8F));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.5F, 0.6F));
    }

    public static void playMessage() {
        PhoneSounds.play(PhoneSounds.Kind.NOTIFY);
    }

    public static boolean isOpenKey(int key) {
        return Compat.keyMatches(openKey, key, 0);
    }

    private record Waiting(UUID to, PhoneData.Message m, boolean control) {
    }
}
