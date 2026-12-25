package dev.thephonemod.net;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.Updater;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.call.VideoPace;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.proto.Proto;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.util.ArrayDeque;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.world.entity.player.ProfileKeyPair;
import net.minecraft.world.entity.player.ProfilePublicKey.Data;

public final class RelayClient {
    private final Consumer<Proto.Frame> handler;
    private final Object writeLock = new Object();
    private final ArrayDeque<byte[]> mainQueue = new ArrayDeque<>();
    private final ArrayDeque<byte[]> videoQueue = new ArrayDeque<>();
    private volatile Socket socket;
    private volatile DataOutputStream out;
    private volatile Proto.Channel channel;
    public volatile String relayFingerprint = "";
    private volatile boolean loggedIn;
    private volatile long wakeAt;
    public volatile Status status = Status.CONNECTING;
    public volatile String statusText = "Connecting...";
    public volatile String myName = "";
    public static final long GRACE_MS = 60000L;
    public static final long RESTART_GRACE_MS = 90000L;
    private static final long[] FAST_RETRY_MS = new long[]{500L, 1000L, 1000L, 2000L, 2000L, 3000L, 3000L, 5000L};
    private static final int MAX_HELD = 300;
    public volatile boolean reconnecting;
    public volatile long droppedAt;
    public volatile long graceUntil;
    public volatile boolean restartAnnounced;
    public volatile String restartReason = "";
    public volatile boolean resumeSupported;
    public volatile int relayHoldSeconds;
    public volatile int graceExpired;
    public volatile int resumes;
    public volatile long lastReconnectMs = -1L;
    private volatile String lastError = "";
    private final ArrayDeque<byte[]> held = new ArrayDeque<>();
    public volatile String pendingKeyName = "";
    public volatile String pendingFingerprint = "";
    private volatile boolean reconnectNow;
    private volatile boolean turnedAway;
    private volatile boolean slowRetry;
    private volatile int refusedWait;
    private volatile long lastHeard;
    private volatile int late;
    private final LineDelay outgoing = new LineDelay();
    private final LineDelay incoming = new LineDelay();
    // Longest silence during a call before the connection counts as dead. An answer to a ping comes every few seconds
    private static final long CALL_SILENCE_MS = 18000L;

    public String reconnectingText() {
        return this.restartAnnounced ? "Relay restarting, reconnecting..." : "Reconnecting...";
    }

    public int heldCount() {
        synchronized (this.writeLock) {
            return this.held.size();
        }
    }

    public void releaseHeld(boolean send) {
        synchronized (this.writeLock) {
            if (send && this.out != null && this.loggedIn) {
                this.mainQueue.addAll(this.held);
                this.writeLock.notifyAll();
            }

            this.held.clear();
        }
    }

    public void trustPending() {
        if (!this.pendingKeyName.isEmpty() && !this.pendingFingerprint.isEmpty()) {
            Config.relayKeys.put(this.pendingKeyName, this.pendingFingerprint);
            Config.save();
            ThePhoneMod.LOG
                .info(
                    "The Phone Mod: trusting relay {} with key {} (checked by the player)",
                    this.pendingKeyName,
                    Proto.Secure.shortFingerprint(this.pendingFingerprint)
                );
            this.pendingKeyName = "";
            this.pendingFingerprint = "";
            this.reconnect();
        }
    }

    public RelayClient(Consumer<Proto.Frame> handler) {
        this.handler = handler;
    }

    public void start() {
        Thread t = new Thread(this::loop, "The Phone Mod relay");
        t.setDaemon(true);
        t.start();
        Thread ping = new Thread(() -> {
            int rounds = 0;
            int inCall = 0;
            while (true) {
                try {
                    Thread.sleep(1000L);
                } catch (InterruptedException e) {
                    return;
                }

                if (this.loggedIn) {
                    boolean busy = ThePhoneMod.calls.state() != CallManager.State.NONE;
                    long quiet = System.currentTimeMillis() - this.lastHeard;
                    if (inCall >= 20 && quiet > CALL_SILENCE_MS) {
                        ThePhoneMod.LOG.info("The Phone Mod: nothing from the relay for {} s during a call; connecting again", quiet / 1000L);
                        this.closeSocket();
                    } else if (busy || ++rounds % 25 == 0) {
                        this.send((byte)11, Proto.w().l(System.currentTimeMillis()).i(this.late).done());
                    }

                    inCall = busy ? inCall + 1 : 0;
                }
            }
        }, "The Phone Mod ping");
        ping.setDaemon(true);
        ping.start();
    }

    public boolean online() {
        return this.loggedIn;
    }

    public void reconnect() {
        this.reconnectNow = true;
        this.wakeAt = 0L;
        this.closeSocket();
    }

    public void send(byte type, byte[] payload) {
        boolean beforeLogin = type == 1 || type == 24 || type == 25;
        if (this.out == null || !this.loggedIn && !beforeLogin) {
            if (this.reconnecting && (type == 35 || type == 33 || type == 7 || type == 6)) {
                synchronized (this.writeLock) {
                    this.held.add(typed(type, payload));

                    while (this.held.size() > 300) {
                        this.held.poll();
                    }
                }
            }
        } else {
            synchronized (this.writeLock) {
                if (type != 8 && type != -8 || this.mainQueue.size() <= 25) {
                    this.mainQueue.add(typed(type, payload));
                    this.writeLock.notifyAll();
                }
            }
        }
    }

    public void sendVideo(byte[] payload) {
        this.sendVideo((byte)9, payload);
    }

    public void sendVideo(byte type, byte[] payload) {
        if (this.out != null && this.loggedIn) {
            boolean behind = false;
            synchronized (this.writeLock) {
                this.videoQueue.add(typed(type, payload));

                while (this.videoQueue.size() > 2) {
                    this.videoQueue.poll();
                    behind = true;
                }

                this.writeLock.notifyAll();
            }

            if (behind) {
                VideoPace.slow();
            }
        }
    }

    // Newer relays answer a ping with when it was sent and when it came in, which tells which way is slow
    private void onPong(Proto.Reader r) throws IOException {
        if (r.more()) {
            long sent = r.l();
            long there = r.l();
            long now = System.currentTimeMillis();
            this.late = this.incoming.over(now - there, now);
            int up = this.outgoing.over(there - sent, now);
            if (ThePhoneMod.calls.state() == CallManager.State.ACTIVE) {
                VideoPace.late(up);
            }
        }
    }

    private static byte[] typed(byte type, byte[] payload) {
        byte[] f = new byte[payload.length + 1];
        f[0] = type;
        System.arraycopy(payload, 0, f, 1, payload.length);
        return f;
    }

    private void writeLoop(Socket s, Proto.Channel ch) {
        try {
            while (this.socket == s && !s.isClosed()) {
                byte[] f;
                synchronized (this.writeLock) {
                    f = this.mainQueue.poll();
                    if (f == null) {
                        f = this.videoQueue.poll();
                    }

                    if (f == null) {
                        this.writeLock.wait(1000L);
                        continue;
                    }
                }

                ch.writeTyped(f);
                boolean idle;
                synchronized (this.writeLock) {
                    idle = this.mainQueue.isEmpty() && this.videoQueue.isEmpty();
                }

                if (idle) {
                    ch.flush();
                }
            }
        } catch (IOException e) {
            this.closeSocket();
        } catch (InterruptedException ignored) {
        }
    }

    private void closeSocket() {
        Socket s = this.socket;
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    private void loop() {
        int backoff = 2;
        int fast = 0;

        while (true) {
            String addr = Config.relay;
            Exception failure = null;

            boolean hadLogin;
            try {
                this.status = Status.CONNECTING;
                this.statusText = this.reconnecting ? this.reconnectingText() : "Connecting to " + addr + "...";
                this.connect(addr);
                backoff = 2;
            } catch (IdentityChanged e) {
                failure = e;
                this.status = Status.OFFLINE;
                this.statusText = e.getMessage();
            } catch (Refused e) {
                failure = e;
                this.refusedWait = this.refusedWait == 0 ? 120 : Math.min(this.refusedWait * 2, 300);
                this.status = Status.OFFLINE;
                this.statusText = e.getMessage() + " (trying again in " + this.refusedWait / 60 + " min)";
            } catch (Exception e) {
                failure = e;
                String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                this.lastError = msg;
                if (this.status != Status.OFFLINE || this.statusText.startsWith("Connecting") || this.reconnecting) {
                    this.status = Status.OFFLINE;
                    this.statusText = this.slowRetry ? msg : "No service (" + msg + ")";
                }
            } finally {
                hadLogin = this.loggedIn;
                this.loggedIn = false;
                this.out = null;
                this.channel = null;
                this.socket = null;
                this.relayFingerprint = "";
                Updater.onDisconnect();
            }

            long now = System.currentTimeMillis();
            boolean fatal = this.reconnectNow
                || failure instanceof IdentityChanged
                || failure instanceof Refused && !(this.reconnecting && now < this.graceUntil)
                || this.slowRetry
                || this.turnedAway;
            this.turnedAway = false;
            if (hadLogin && !fatal) {
                this.droppedAt = now;
                this.graceUntil = now + (this.restartAnnounced ? 90000L : 60000L);
                this.reconnecting = true;
                fast = 0;
                backoff = 2;
                ThePhoneMod.LOG
                    .info(
                        "The Phone Mod: lost the relay{}; reconnecting (everything stays up for {} s)",
                        this.restartAnnounced ? " (it's restarting)" : "",
                        (this.graceUntil - now) / 1000L
                    );
                Minecraft.getInstance().execute(ThePhoneMod::onRelayPaused);
            } else if (!this.reconnecting || fatal || now >= this.graceUntil) {
                if (this.reconnecting) {
                    this.endGrace(false);
                }

                Minecraft.getInstance().execute(ThePhoneMod::onRelayLost);
            }

            if (this.reconnecting) {
                this.status = Status.CONNECTING;
                this.statusText = this.reconnectingText();
            }

            if (this.reconnectNow) {
                this.reconnectNow = false;
                backoff = 2;
            } else {
                long delay = this.reconnecting
                    ? FAST_RETRY_MS[Math.min(fast++, FAST_RETRY_MS.length - 1)]
                    : (this.slowRetry ? 300000L : (this.refusedWait > 0 ? this.refusedWait * 1000L : backoff * 1000L));
                this.wakeAt = now + delay;
                this.slowRetry = false;
                if (!this.reconnecting) {
                    backoff = Math.min(backoff * 2, 30);
                }

                while (System.currentTimeMillis() < this.wakeAt) {
                    try {
                        Thread.sleep(100L);
                    } catch (InterruptedException e) {
                        return;
                    }

                    if (this.reconnecting && System.currentTimeMillis() >= this.graceUntil) {
                        this.endGrace(true);
                        Minecraft.getInstance().execute(ThePhoneMod::onRelayLost);
                    }
                }
            }
        }
    }

    private void endGrace(boolean expired) {
        this.reconnecting = false;
        this.restartAnnounced = false;
        this.graceExpired++;
        this.releaseHeld(false);
        ThePhoneMod.LOG.info("The Phone Mod: couldn't get back to the relay in time{}", expired ? "; ending calls and games" : "");
        if (expired) {
            this.status = Status.OFFLINE;
            this.statusText = "No service" + (this.lastError.isEmpty() ? "" : " (" + this.lastError + ")");
        }
    }

    private static byte[] keyAuth(String serverId, UUID me) throws Refused {
        Optional<ProfileKeyPair> pair;
        try {
            pair = Minecraft.getInstance().getProfileKeyPairManager().prepareKeyPair().get(20L, TimeUnit.SECONDS);
        } catch (Exception e) {
            pair = Optional.empty();
        }

        if (pair.isEmpty()) {
            throw new Refused(
                "Minecraft couldn't get your account's signing key from Mojang. Make sure you're playing on a signed-in Minecraft account, then try again"
            );
        }

        ProfileKeyPair kp = pair.get();
        Data data = kp.publicKey().data();

        try {
            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initSign(kp.privateKey());
            sig.update(Proto.loginKeyPayload(serverId, me));
            return Proto.w().b(data.key().getEncoded()).l(data.expiresAt().toEpochMilli()).b(data.keySignature()).b(sig.sign()).done();
        } catch (GeneralSecurityException e) {
            throw new Refused("Couldn't sign in with your Minecraft account: " + e.getMessage());
        }
    }

    static boolean localAddress(InetAddress a) {
        return a != null && (a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress());
    }

    private void connect(String addr) throws Exception {
        String host = addr;
        int port = 25590;
        int colon = addr.lastIndexOf(':');
        if (colon > 0 && addr.indexOf(':') == colon) {
            host = addr.substring(0, colon);
            port = Integer.parseInt(addr.substring(colon + 1));
        }

        Socket s = new Socket();
        this.socket = s;
        s.connect(new InetSocketAddress(host, port), 8000);
        s.setTcpNoDelay(true);
        s.setSoTimeout(90000);
        // Keep the send buffer small, voice gets stuck behind video otherwise
        s.setSendBufferSize(131072);
        this.outgoing.reset();
        this.incoming.reset();
        this.late = 0;
        DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
        DataOutputStream o = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
        synchronized (this.writeLock) {
            this.mainQueue.clear();
            this.videoQueue.clear();
        }

        this.resumeSupported = false;
        this.relayHoldSeconds = 0;
        String key = Config.relayKeyName(host, port);
        byte[] known = Relays.keyOf(key);
        String pinned = known == null ? null : Proto.Secure.fingerprint(known);
        Proto.Secure.Client hs = Proto.Secure.client(
            in,
            o,
            fp -> {
                if (pinned != null) {
                    if (!pinned.equals(fp)) {
                        ThePhoneMod.LOG
                            .warn(
                                "The Phone Mod: the default relay presented key {} instead of the one built in; refusing to connect",
                                Proto.Secure.shortFingerprint(fp)
                            );
                        throw new IdentityChanged();
                    }

                    if (!fp.equals(Config.relayKeys.get(key))) {
                        Config.relayKeys.put(key, fp);
                        Config.save();
                    }
                } else {
                    String trusted = Config.relayKeys.get(key);
                    if (trusted == null) {
                        if (localAddress(s.getInetAddress()) && System.getProperty("thephonemod.selftest") != null) {
                            Config.relayKeys.put(key, fp);
                            Config.save();
                        } else {
                            this.pendingKeyName = key;
                            this.pendingFingerprint = fp;
                            throw new NewRelay();
                        }
                    } else {
                        if (!trusted.equals(fp)) {
                            ThePhoneMod.LOG.warn("The Phone Mod: relay {} presented key {} but we trust {}; refusing to connect", new Object[]{key, fp, trusted});
                            throw new IdentityChanged();
                        }
                    }
                }
            },
            true
        );
        Proto.Channel ch = hs.channel();
        this.relayFingerprint = hs.fingerprint();
        this.channel = ch;
        this.out = o;
        Thread writer = new Thread(() -> this.writeLoop(s, ch), "The Phone Mod relay writer");
        writer.setDaemon(true);
        writer.start();
        if (hs.relayVersion() != 10) {
            this.updateOnly(ch, hs.relayVersion());
        } else {
            if (!hs.onlineMode() && !localAddress(s.getInetAddress())) {
                throw new Refused(
                    "this relay doesn't check who people are (offline mode); The Phone Mod only uses those on your own computer or network"
                );
            }

            User user = Minecraft.getInstance().getUser();
            byte[] keyAuth = new byte[0];
            if (hs.onlineMode()) {
                keyAuth = keyAuth(ch.authServerId(), Compat.myId());
            }

            this.send(
                (byte)1,
                Proto.w()
                    .i(10)
                    .s(user.getName())
                    .s(Compat.myId().toString())
                    .i(Presence.current())
                    .s(Updater.channel())
                    .s(Updater.modVersion())
                    .z(Config.countMe)
                    .b(keyAuth)
                    .done()
            );

            while (true) {
                Proto.Frame f = ch.readFrame();
                this.lastHeard = System.currentTimeMillis();
                if (f.type() == 76) {
                    this.onPong(f.reader());
                } else if (f.type() == -76) {
                    this.relayHoldSeconds = Math.max(0, f.reader().i());
                    this.resumeSupported = this.relayHoldSeconds > 0;
                } else {
                    if (f.type() == -77 && this.loggedIn) {
                        Proto.Reader rr = f.reader();
                        rr.i();
                        this.restartReason = rr.s();
                        this.restartAnnounced = true;
                        ThePhoneMod.LOG.info("The Phone Mod: the relay says it's restarting ({})", this.restartReason);
                    }

                    if (f.type() == 65) {
                        this.myName = f.reader().s();
                        this.loggedIn = true;
                        this.refusedWait = 0;
                        this.status = Status.ONLINE;
                        this.statusText = "Connected";
                        this.lastError = "";
                        boolean resumed = this.reconnecting;
                        if (resumed) {
                            this.lastReconnectMs = System.currentTimeMillis() - this.droppedAt;
                            this.resumes++;
                            ThePhoneMod.LOG
                                .info(
                                    "The Phone Mod: back on the relay after {} ms ({})",
                                    this.lastReconnectMs,
                                    this.resumeSupported ? "it kept our places for " + this.relayHoldSeconds + " s" : "an older relay: calls and games end"
                                );
                        }

                        this.reconnecting = false;
                        this.restartAnnounced = false;
                        Minecraft.getInstance().execute(resumed ? ThePhoneMod::onRelayResumed : ThePhoneMod::onRelayReady);
                    } else if (f.type() == 66 && this.loggedIn) {
                        String msg = f.reader().s();
                        if (msg.startsWith("Signed in from another client") || msg.startsWith("You can't use this relay")) {
                            this.turnedAway = true;
                        }
                    } else if (f.type() == 66 && !this.loggedIn) {
                        String msg = f.reader().s();
                        if (!msg.startsWith("You can't use this relay") && !msg.startsWith("Could not verify")) {
                            throw new IOException(msg);
                        }

                        throw new Refused(msg);
                    }

                    if (f.type() >= 88 && f.type() <= 90) {
                        Updater.onFrame(f);
                    } else {
                        this.handler.accept(f);
                    }
                }
            }
        }
    }

    private void updateOnly(Proto.Channel ch, int relayVersion) throws Exception {
        this.slowRetry = true;
        String why = relayVersion > 10 ? "This relay is too new for this version of The Phone Mod" : "The relay needs updating";
        if (relayVersion > 10) {
            Updater.answered = false;
            this.send((byte)24, Updater.checkFrame());
            long until = System.currentTimeMillis() + 120000L;

            while (System.currentTimeMillis() < until && (!Updater.answered || Updater.state == Updater.State.DOWNLOADING)) {
                Proto.Frame f = ch.readFrame();
                if (f.type() >= 88 && f.type() <= 90) {
                    Updater.onFrame(f);
                }
            }
            why = why + switch (Updater.state) {
                case READY -> ". The Phone Mod " + Updater.offered + " is downloaded: restart Minecraft to finish";
                case AVAILABLE -> ". The Phone Mod " + Updater.offered + " is ready to install in Settings, or download it yourself from there";
                case FAILED -> ". The update failed: " + Updater.error;
                default -> "";
            };
        }

        throw new IOException(why);
    }

    static class IdentityChanged extends IOException {
        IdentityChanged() {
            super("Relay identity changed! It could be an impostor. If its owner reset it, tap Save & reconnect.");
        }

        IdentityChanged(String msg) {
            super(msg);
        }
    }

    static final class NewRelay extends IdentityChanged {
        NewRelay() {
            super("New relay: check its key in Settings before connecting");
        }
    }

    static final class Refused extends IOException {
        Refused(String msg) {
            super(msg);
        }
    }

    public enum Status {
        CONNECTING,
        ONLINE,
        OFFLINE;
    }
}
