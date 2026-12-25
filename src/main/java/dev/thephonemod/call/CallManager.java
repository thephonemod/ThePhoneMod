package dev.thephonemod.call;

import dev.thephonemod.Config;
import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.compat.PhoneSounds;
import dev.thephonemod.games.Rewards;
import dev.thephonemod.media.Capture;
import dev.thephonemod.media.Images;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.ui.Notifications;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;

public final class CallManager {
    private static final long RING_TIMEOUT_MS = 30000L;
    private static final long SPEAKER_HOLD_MS = 700L;
    private State state = State.NONE;
    private long callId;
    private UUID groupId;
    private UUID ringPeer;
    private String ringPeerName = "";
    private String title = "";
    private boolean video;
    private boolean cameraOn = true;
    private boolean outgoing;
    private long ringStarted;
    private long activeSince;
    private int ringTicks;
    private volatile Map<UUID, String> participants = Map.of();
    private final Map<UUID, Images.LiveTexture> views = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastSound = new ConcurrentHashMap<>();
    private final Map<UUID, Float> levels = new ConcurrentHashMap<>();
    private UUID speaker;
    private volatile UUID pinned;
    private boolean grid;
    private boolean sharing;
    private final Map<UUID, Long> lastFrame = new ConcurrentHashMap<>();
    private Ended ended;
    private final Set<UUID> away = ConcurrentHashMap.newKeySet();

    public record Ended(UUID who, String name, boolean group, String line, int seconds, long at) {
    }

    public Ended ended() {
        Ended e = this.ended;
        return e != null && this.state == State.NONE && System.currentTimeMillis() - e.at() < 2200L ? e : null;
    }

    public void dismissEnded() {
        this.ended = null;
    }

    public boolean sharing() {
        return this.sharing && this.video && this.state == State.ACTIVE;
    }

    public void toggleSharing() {
        this.sharing = !this.sharing;
        Capture.selfView.clear();
        if (this.sharing) {
            Rewards.count("screen_shares");
            ThePhoneMod.ui().toast("Sharing your screen: they see your whole game window");
        } else {
            ThePhoneMod.ui().toast("Stopped sharing your screen");
        }
    }

    public boolean seen(UUID id) {
        Long at = this.lastFrame.get(id);
        return at != null && System.currentTimeMillis() - at < 3000L;
    }

    public boolean showingMe() {
        return this.sharing() || this.cameraOn();
    }
    private static final ExecutorService decoder = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod video decode");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicInteger decodeBacklog = new AtomicInteger();

    public State state() {
        return this.state;
    }

    public long callId() {
        return this.callId;
    }

    public boolean video() {
        return this.video;
    }

    public boolean cameraOn() {
        return this.cameraOn && inWorld();
    }

    public static boolean inWorld() {
        return Minecraft.getInstance().level != null;
    }

    public boolean isGroup() {
        return this.groupId != null;
    }

    public UUID groupId() {
        return this.groupId;
    }

    public String title() {
        return this.title;
    }

    public UUID ringPeer() {
        return this.ringPeer;
    }

    public String ringPeerName() {
        return this.ringPeerName;
    }

    public Map<UUID, String> participants() {
        return this.participants;
    }

    public UUID pinned() {
        return this.pinned;
    }

    public boolean grid() {
        return this.grid;
    }

    public void setGrid(boolean on) {
        this.grid = on;
    }

    public void pin(UUID id) {
        this.pinned = id;
    }

    public UUID focus() {
        UUID p = this.pinned;
        return p == null || !this.participants.containsKey(p) && !p.equals(Compat.myId()) ? this.mainSpeaker() : p;
    }

    public UUID focusOther() {
        UUID p = this.pinned;
        return p != null && this.participants.containsKey(p) ? p : this.mainSpeaker();
    }

    public int seconds() {
        return this.state == State.ACTIVE ? (int)((System.currentTimeMillis() - this.activeSince) / 1000L) : 0;
    }

    public float level(UUID id) {
        return id == null ? 0.0F : this.levels.getOrDefault(id, 0.0F);
    }

    public UUID mainSpeaker() {
        Map<UUID, String> ps = this.participants;
        if (ps.isEmpty()) {
            return this.ringPeer;
        }

        long now = System.currentTimeMillis();
        UUID best = null;
        long bestT = -1L;

        for (UUID p : ps.keySet()) {
            long t = this.lastSound.getOrDefault(p, 0L);
            if (t > bestT) {
                best = p;
                bestT = t;
            }
        }

        if (this.speaker == null || !ps.containsKey(this.speaker)) {
            this.speaker = best;
        } else if (best != null && !best.equals(this.speaker)) {
            long curT = this.lastSound.getOrDefault(this.speaker, 0L);
            if (bestT > curT && now - curT > 700L) {
                this.speaker = best;
            }
        }

        return this.speaker;
    }

    public String nameOf(UUID id) {
        if (id == null) {
            return this.title;
        } else {
            String n = this.participants.get(id);
            if (n != null) {
                return PhoneData.nick(id, n);
            } else {
                return id.equals(this.ringPeer) ? this.ringPeerName : ThePhoneMod.data.nameOf(id);
            }
        }
    }

    public Images.LiveTexture view(UUID id) {
        return this.views
            .computeIfAbsent(id, k -> new Images.LiveTexture("remote/" + Long.toHexString(k.getMostSignificantBits() ^ k.getLeastSignificantBits()), true));
    }

    void noteSound(UUID from, float level) {
        this.levels.put(from, level);
        if (level > 0.05F) {
            this.lastSound.put(from, System.currentTimeMillis());
        }
    }

    public Config.VideoQuality effectiveQuality() {
        Config.VideoQuality q = Config.videoQuality;
        int people = this.participants.size() + 1;
        Config.VideoQuality cap = people >= 4 ? Config.VideoQuality.LOW : (people == 3 ? Config.VideoQuality.MEDIUM : Config.VideoQuality.ULTRA);
        return q.ordinal() > cap.ordinal() ? cap : q;
    }

    private boolean begin(String what) {
        if (this.state != State.NONE) {
            return false;
        } else if (!ThePhoneMod.relay.online()) {
            ThePhoneMod.ui().toast(ThePhoneMod.noService() + " - can't " + what);
            return false;
        } else {
            return true;
        }
    }

    private void reset(long id, UUID group, boolean withVideo) {
        this.callId = id;
        this.groupId = group;
        this.video = withVideo;
        this.cameraOn = true;
        this.participants = Map.of();
        this.views.clear();
        this.lastSound.clear();
        this.levels.clear();
        this.speaker = null;
        this.pinned = null;
        this.sharing = false;
        this.ended = null;
        this.lastFrame.clear();
        this.away.clear();
        this.grid = group != null && withVideo;
        this.ringStarted = System.currentTimeMillis();
        this.ringTicks = 0;
        AudioIO.muted = false;
        AudioIO.deafened = false;
    }

    public void call(PhoneData.Contact c, boolean withVideo) {
        if (this.begin("call")) {
            this.reset(ThreadLocalRandom.current().nextLong(), null, withVideo);
            this.ringPeer = c.id;
            this.ringPeerName = c.shown();
            this.title = c.shown();
            this.outgoing = true;
            this.state = State.OUTGOING;
            ThePhoneMod.relay.send((byte)4, Proto.w().l(this.callId).u(c.id).z(this.video).done());
        }
    }

    public void debugActive(PhoneData.Contact c, boolean withVideo) {
        this.reset(ThreadLocalRandom.current().nextLong(), null, withVideo);
        this.ringPeer = c.id;
        this.ringPeerName = c.shown();
        this.title = c.shown();
        this.outgoing = true;
        this.state = State.ACTIVE;
        this.activeSince = System.currentTimeMillis();
    }

    public void callGroup(PhoneData.Group g, boolean withVideo) {
        if (g.activeCall != 0L) {
            this.joinGroupCall(g);
        } else if (this.begin("call")) {
            this.reset(ThreadLocalRandom.current().nextLong(), g.id, withVideo);
            this.ringPeer = null;
            this.ringPeerName = "";
            this.title = g.name;
            this.outgoing = true;
            this.state = State.OUTGOING;
            ThePhoneMod.relay.send((byte)18, Proto.w().l(this.callId).u(g.id).z(this.video).done());
        }
    }

    public void joinGroupCall(PhoneData.Group g) {
        if (g.activeCall != 0L && this.begin("join")) {
            this.reset(g.activeCall, g.id, g.activeCallVideo);
            this.ringPeer = null;
            this.ringPeerName = "";
            this.title = g.name;
            this.outgoing = true;
            ThePhoneMod.relay.send((byte)5, Proto.w().l(this.callId).done());
            this.goActive();
        }
    }

    public void onIncoming(long id, UUID from, String name, boolean withVideo, UUID group) {
        if (ThePhoneMod.data.blocked.containsKey(from)) {
            ThePhoneMod.relay.send((byte)6, Proto.w().l(id).done());
        } else {
            PhoneData.Group g = group == null ? null : ThePhoneMod.data.groups.get(group);
            String label = g != null ? g.name : name;
            if (this.state != State.NONE) {
                ThePhoneMod.relay.send((byte)6, Proto.w().l(id).done());
                this.log(group != null ? group : from, label, false, withVideo, true, 0, group != null);
            } else {
                if (group == null) {
                    ThePhoneMod.data.remember(from, name);
                }

                this.reset(id, group, withVideo);
                this.ringPeer = from;
                this.ringPeerName = group == null ? ThePhoneMod.data.nameOf(from) : name;
                this.title = group == null ? this.ringPeerName : label;
                this.outgoing = false;
                this.state = State.INCOMING;
                ThePhoneMod.ui().onIncomingCall();
            }
        }
    }

    public void accept() {
        if (this.state == State.INCOMING) {
            ThePhoneMod.relay.send((byte)5, Proto.w().l(this.callId).done());
            this.goActive();
        }
    }

    public void onParticipants(long id, Map<UUID, String> others) {
        if (this.state != State.NONE && id == this.callId) {
            Map<UUID, String> copy = new LinkedHashMap<>(others);

            for (UUID gone : this.views.keySet()) {
                if (!copy.containsKey(gone)) {
                    Images.LiveTexture t = this.views.remove(gone);
                    if (t != null) {
                        t.clear();
                    }
                }
            }

            this.participants = copy;
            this.away.retainAll(copy.keySet());
            UUID p = this.pinned;
            if (p != null && !copy.containsKey(p) && !p.equals(Compat.myId())) {
                this.pinned = null;
            }

            if (this.state == State.OUTGOING && !copy.isEmpty()) {
                this.goActive();
            }
        }
    }

    private void goActive() {
        if (this.state != State.ACTIVE) {
            this.state = State.ACTIVE;
            this.activeSince = System.currentTimeMillis();
            VideoPace.begin();
            AudioIO.start(this.callId);
            PhoneSounds.play(PhoneSounds.Kind.CONNECTED);
            Rewards.count(this.video ? "facetimes" : "calls");
            if (this.groupId != null) {
                Rewards.count("group_calls");
            }
        }
    }

    public void hangUp() {
        if (this.state != State.NONE) {
            boolean declining = this.state == State.INCOMING;
            ThePhoneMod.relay.send((byte)(declining ? 6 : 7), Proto.w().l(this.callId).done());
            this.finish(declining, null);
        }
    }

    public void onEnded(long id, String reason) {
        if (this.state != State.NONE && id == this.callId) {
            this.finish(this.state == State.INCOMING, reason);
        }
    }

    public boolean away(UUID id) {
        return id != null && this.away.contains(id);
    }

    // type: 0 share of our video that arrives, 1 someone dropped, 2 they reconnected, 3 delay in ms
    public void onLink(long id, int kind, UUID who, int value) {
        if (this.state != State.ACTIVE || id != this.callId) {
            return;
        }

        switch (kind) {
            case 0 -> VideoPace.reaching(value / 100.0F);
            case 1 -> {
                if (this.participants.containsKey(who)) {
                    this.away.add(who);
                }
            }
            case 2 -> this.away.remove(who);
            case 3 -> VideoPace.late(value);
            default -> {
            }
        }
    }

    public void onRelayLost() {
        if (this.state != State.NONE) {
            this.finish(this.state == State.INCOMING, "dropped");
        }
    }

    public void onRelayResumed() {
        if (this.state == State.ACTIVE) {
            VideoPace.begin();
        }

        if (this.state == State.ACTIVE || this.state == State.OUTGOING) {
            ThePhoneMod.relay.send((byte)5, Proto.w().l(this.callId).done());
        }
    }

    public void onRemoteVideo(long id, UUID from, byte[] jpeg) {
        if (id == this.callId && this.video && this.participants.containsKey(from) && !ThePhoneMod.data.blocked.containsKey(from)) {
            if (decodeBacklog.get() <= 2) {
                decodeBacklog.incrementAndGet();
                decoder.execute(() -> {
                    try {
                        if (id == this.callId) {
                            this.view(from).set(Images.decodeVideoFrame(jpeg));
                            this.lastFrame.put(from, System.currentTimeMillis());
                        }
                    } catch (Exception ignored) {
                    } finally {
                        decodeBacklog.decrementAndGet();
                    }
                });
            }
        }
    }

    public void toggleCamera() {
        if (!inWorld()) {
            ThePhoneMod.ui().toast("Your camera works once you're in a world");
        } else {
            this.cameraOn = !this.cameraOn;
        }
    }

    public void flipCamera() {
        if (!inWorld()) {
            ThePhoneMod.ui().toast("Your camera works once you're in a world");
        } else {
            Capture.setSelfie(!Capture.selfie());
        }
    }

    private void finish(boolean missed, String reason) {
        ThePhoneMod.LOG.info("The Phone Mod: {} {} after {} s: {}", this.video ? "video call" : "call", this.state, this.seconds(), reason == null ? "ended here" : reason);
        this.log(this.groupId != null ? this.groupId : this.ringPeer, this.title, this.outgoing, this.video, missed, this.seconds(), this.groupId != null);
        int talked = this.seconds();
        boolean was = this.state == State.ACTIVE;
        String line = was
            ? (reason != null && (reason.equals("dropped") || reason.startsWith("lost")) ? "Connection lost" : "Call ended")
            : reason != null && this.state == State.INCOMING ? "Missed call" : reason != null && !reason.equals("ended") ? Character.toUpperCase(reason.charAt(0)) + reason.substring(1) : missed ? "Declined" : "Cancelled";
        this.ended = new Ended(this.groupId != null ? this.groupId : this.ringPeer, this.title, this.groupId != null, line, talked, System.currentTimeMillis());
        if (talked >= 30) {
            Rewards.count("call_minutes", Math.max(1, Math.round(talked / 60.0F)));
        }

        this.sharing = false;
        PhoneSounds.play(PhoneSounds.Kind.ENDED);
        AudioIO.stop();
        this.state = State.NONE;
        this.participants = Map.of();
        if (!ThePhoneMod.ui().inCameraApp()) {
            Capture.setSelfie(false);
        }

        for (Images.LiveTexture t : this.views.values()) {
            t.clear();
        }

        this.views.clear();
        Capture.selfView.clear();
        if (!ThePhoneMod.ui().onCallScreen()) {
            ThePhoneMod.ui().toast(reason != null && !reason.equals("ended") ? "Call " + reason : "Call ended");
        }
    }

    private void log(UUID who, String name, boolean out, boolean vid, boolean missed, int secs, boolean group) {
        if (who != null) {
            if (missed && !out) {
                ThePhoneMod.ui()
                    .notifications
                    .post(Notifications.Kind.MISSED_CALL, "Missed " + (group ? "group " : "") + (vid ? "video call" : "call"), name, "missed:" + who);
            }

            PhoneData.CallLog l = new PhoneData.CallLog();
            l.peer = who;
            l.name = name;
            l.outgoing = out;
            l.video = vid;
            l.missed = missed;
            l.group = group;
            l.time = System.currentTimeMillis();
            l.seconds = secs;
            ThePhoneMod.data.calls.add(l);
            ThePhoneMod.data.markDirty();
        }
    }

    public void tick() {
        Ringtones.tick(this.state == State.INCOMING, this.ringPeer);
        if (this.state == State.INCOMING || this.state == State.OUTGOING) {
            if (System.currentTimeMillis() - this.ringStarted > 30000L) {
                if (this.state == State.OUTGOING) {
                    ThePhoneMod.relay.send((byte)7, Proto.w().l(this.callId).done());
                    this.finish(false, "not answered");
                } else {
                    ThePhoneMod.relay.send((byte)6, Proto.w().l(this.callId).done());
                    this.finish(true, "missed");
                }

                return;
            }

            if (this.ringTicks++ % (this.state == State.INCOMING ? 30 : 60) == 0 && this.state == State.OUTGOING) {
                PhoneSounds.play(PhoneSounds.Kind.RINGBACK);
            }
        }
    }

    public enum State {
        NONE,
        OUTGOING,
        INCOMING,
        ACTIVE;
    }
}
