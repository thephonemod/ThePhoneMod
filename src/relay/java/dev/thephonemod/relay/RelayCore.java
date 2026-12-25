package dev.thephonemod.relay;

import dev.thephonemod.proto.Proto;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

abstract class RelayCore {
    static final int RESTART_EXPECTED_SECONDS = 30;
    volatile boolean stopping;
    private final AtomicBoolean shutDown = new AtomicBoolean();
    private static final int MAX_QUEUED_PER_USER = 200;
    private static final int MAX_OUTBOX = 50;
    private static final int MAX_VIDEO_BACKLOG = 2;
    private static final int DATA_MAGIC_V2 = 1347158018;
    private static final int DATA_MAGIC_V3 = 1347158019;
    private static final int DATA_MAGIC_V4 = 1347158020;
    private static final int DATA_MAGIC_V5 = 1347158021;
    private static final int DATA_MAGIC_V6 = 1347158022;
    private static final int DATA_MAGIC_V7 = 1347158023;
    private static final int DATA_MAGIC_V8 = 1347158024;
    private static final int DATA_MAGIC = 1347158025;
    private static final int MAX_HISTORY = 3000;
    private static final long MAX_HISTORY_BYTES = 33554432L;
    private static final long HISTORY_REQUEST_GAP_MS = 20000L;
    private static final int PENDING_TIMES_MAGIC = 1347178836;
    static final long ANNOUNCEMENT_TTL_MS = 86400000L;
    private static final int MAX_CONNECTIONS = 1000;
    private static final int MAX_CONNECTIONS_PER_IP = 8;
    private static final int MAX_LOGINS_PER_IP_MINUTE = 20;
    private static final int HANDSHAKE_TIMEOUT_MS = 15000;
    private static final int MAX_OUTBOX_FRAMES = 3000;
    private static final long MAX_OUTBOX_BYTES = 25165824L;
    private static final long MAX_INBOX_BYTES = 16777216L;
    final int port;
    final boolean onlineMode;
    final Path dataFile;
    final Path keyFile;
    final int historyDays;
    final Path updatesDir;
    private final Map<UUID, Deque<Hist>> history = new HashMap<>();
    private KeyPair identity;
    private byte[] identityPublic;
    private final Map<InetAddress, Integer> perIp = new ConcurrentHashMap<>();
    private final Map<InetAddress, RateLimit> loginsPerIp = new ConcurrentHashMap<>();
    private final AtomicInteger connections = new AtomicInteger();
    final Map<UUID, Session> online = new ConcurrentHashMap<>();
    final Map<String, UUID> nameToId = new HashMap<>();
    final Map<UUID, String> idToName = new HashMap<>();
    final Map<UUID, Group> groups = new HashMap<>();
    final Map<UUID, Set<UUID>> added = new HashMap<>();
    final Map<UUID, Set<UUID>> blocked = new HashMap<>();
    final Map<UUID, byte[]> avatars = new HashMap<>();
    final List<BlogPost> blog = new ArrayList<>();
    final Map<Long, List<BlogComment>> comments = new HashMap<>();
    final Map<UUID, Profile> profiles = new HashMap<>();
    boolean backups = true;
    final Set<UUID> contactsOnly = new HashSet<>();
    final Deque<Announcement> announcements = new ArrayDeque<>();
    final Map<UUID, Deque<Queued>> pending = new HashMap<>();
    volatile boolean dirty;
    volatile long storeBudget = 536870912L;
    private final Map<UUID, RateLimit> inboxLimits = new ConcurrentHashMap<>();
    private static final double INBOX_BYTES_PER_MINUTE = 6000000.0;
    private static final Set<PosixFilePermission> OWNER_ONLY = PosixFilePermissions.fromString("rw-------");
    static final ThreadLocal<List<String>> capture = new ThreadLocal<>();
    private static final byte[] WAKE = new byte[0];
    private static final byte[] CLOSE = new byte[0];
    private static final MethodHandle VIRTUAL = virtualStarter();

    static volatile java.util.function.Consumer<String> sink;
    final Moving moving = new Moving(this);
    volatile boolean hosted;
    volatile boolean hostedDone;
    volatile ServerSocket listening;
    private volatile ScheduledExecutorService saver;

    abstract void consoleLoop();

    abstract void handle(Session s, Proto.Frame f) throws Exception;

    abstract void text(Session s, UUID to, long id, String text, byte[] extra);

    abstract List<Release> releases();

    abstract void watchUpdates();

    private void watchUpdatesSafely() {
        try {
            this.watchUpdates();
        } catch (RuntimeException e) {
            log("Couldn't check the updates folder: " + e);
        }
    }

    abstract void updateCheck(Session s, String have, String mc);

    abstract void updateGet(Session s, String version, String mc);

    abstract void onDisconnect(Session s);

    void restoreSessions() {
    }

    void saveSessions() {
    }

    void everySecond() {
    }

    private void everySecondSafely() {
        try {
            this.everySecond();
        } catch (RuntimeException e) {
            log("Housekeeping failed: " + e);
        }
    }

    int shutdownSessions(String reason) {
        if (!this.shutDown.compareAndSet(false, true)) {
            return 0;
        }

        this.stopping = true;

        try {
            this.saveSessions();
        } catch (RuntimeException e) {
            log("Couldn't save the calls and game rooms: " + e);
        }

        byte[] notice = Proto.w().i(30).s(reason).done();
        List<Session> all = new ArrayList<>(this.online.values());

        for (Session s : all) {
            s.send((byte)-77, notice);
        }

        long until = System.currentTimeMillis() + 1500L;

        while (System.currentTimeMillis() < until) {
            boolean idle = true;

            for (Session s : all) {
                if (!s.closed && !s.outbox.isEmpty()) {
                    idle = false;
                }
            }

            if (idle) {
                break;
            }

            try {
                Thread.sleep(20L);
            } catch (InterruptedException e) {
                break;
            }
        }

        try {
            Thread.sleep(100L);
        } catch (InterruptedException ignored) {
        }

        for (Session s : all) {
            s.close();
        }

        return all.size();
    }

    RelayCore(int port, boolean onlineMode, Path dataFile, Path keyFile, int historyDays, Path updatesDir) {
        this.port = port;
        this.onlineMode = onlineMode;
        this.dataFile = dataFile;
        this.keyFile = keyFile;
        this.historyDays = historyDays;
        this.updatesDir = updatesDir;
    }

    private static void ownerOnly(Path file) {
        try {
            Files.setPosixFilePermissions(file, OWNER_ONLY);
        } catch (UnsupportedOperationException | IOException ignored) {
        }
    }

    byte[] signCosmetics(byte[] grant) throws GeneralSecurityException {
        return Proto.Secure.signCosmetics(this.identity.getPrivate(), grant);
    }

    boolean isCosmeticsIssuer() {
        // Phones decide which relay's signature they believe, so any relay can sign
        return this.identityPublic != null;
    }

    private void loadIdentity() throws IOException {
        try {
            if (Files.exists(this.keyFile)) {
                this.identity = readKeyPair(this.keyFile);
            } else {
                this.identity = Proto.Secure.newIdentity();
                writeKeyPair(this.keyFile, this.identity);
                log("Created a new relay identity key in " + this.keyFile + " - keep it private and back it up");
            }

            this.identityPublic = this.identity.getPublic().getEncoded();
            String testNonce = "0000000000000000";
            byte[] sig = Proto.Secure.sign(this.identity.getPrivate(), new byte[]{1}, testNonce);
            if (!Proto.Secure.verifies(this.identityPublic, new byte[]{1}, testNonce, sig)) {
                throw new IOException("the key file is damaged");
            }
        } catch (GeneralSecurityException e) {
            throw new IOException("Could not load the relay key " + this.keyFile + ": " + e, e);
        }

        ownerOnly(this.keyFile);
    }

    static KeyPair readKeyPair(Path file) throws IOException {
        try (DataInputStream in = new DataInputStream(Files.newInputStream(file))) {
            if (in.readInt() != 1347177265) {
                throw new IOException(file + " is not a relay key");
            }

            byte[] priv = new byte[in.readUnsignedShort()];
            in.readFully(priv);
            byte[] pub = new byte[in.readUnsignedShort()];
            in.readFully(pub);
            KeyFactory kf = KeyFactory.getInstance("Ed25519");
            return new KeyPair(kf.generatePublic(new X509EncodedKeySpec(pub)), kf.generatePrivate(new PKCS8EncodedKeySpec(priv)));
        } catch (GeneralSecurityException e) {
            throw new IOException("Could not read the key " + file + ": " + e, e);
        }
    }

    static void writeKeyPair(Path file, KeyPair kp) throws IOException {
        Path tmp = file.toAbsolutePath().resolveSibling(file.getFileName() + ".tmp");
        Files.deleteIfExists(tmp);
        Files.createFile(tmp);
        ownerOnly(tmp);

        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(tmp))) {
            byte[] priv = kp.getPrivate().getEncoded();
            byte[] pub = kp.getPublic().getEncoded();
            out.writeInt(1347177265);
            out.writeShort(priv.length);
            out.write(priv);
            out.writeShort(pub.length);
            out.write(pub);
        }

        Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE);
    }

    abstract boolean blockedIp(InetAddress ip);

    abstract void hourlyStats();

    private void scheduleHourly(ScheduledExecutorService ex) {
        long now = System.currentTimeMillis();
        long next = (now / 3600000L + 1L) * 3600000L;
        ex.schedule(() -> {
            try {
                this.hourlyStats();
            } catch (Exception e) {
                log("Couldn't write the hourly stats: " + e);
            }

            this.scheduleHourly(ex);
        }, next - now + 50L, TimeUnit.MILLISECONDS);
    }

    public void run() throws IOException {
        this.loadIdentity();
        this.load();
        this.moving.load();
        this.restoreSessions();
        ScheduledExecutorService saver = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "relay-saver");
            t.setDaemon(true);
            return t;
        });
        this.saver = saver;
        saver.scheduleWithFixedDelay(this::saveIfDirty, 10L, 10L, TimeUnit.SECONDS);
        saver.scheduleWithFixedDelay(this::watchUpdatesSafely, 0L, 5L, TimeUnit.SECONDS);
        saver.scheduleAtFixedRate(this::everySecondSafely, 1L, 1L, TimeUnit.SECONDS);
        this.scheduleHourly(saver);
        if (!this.hosted) {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                this.shutdownSessions("The relay is restarting");
                this.saveIfDirty();
            }, "relay-shutdown"));
            Thread console = new Thread(this::consoleLoop, "relay-console");
            console.setDaemon(true);
            console.start();
        }

        try (ServerSocket server = new ServerSocket()) {
            server.setReuseAddress(true);
            server.bind(new java.net.InetSocketAddress(this.port));
            this.listening = server;
            log(
                "The Phone Mod relay (protocol v10) listening on port "
                    + this.port
                    + (this.onlineMode ? " (Mojang-authenticated)" : " (OFFLINE MODE: names are not verified - anyone can sign in as anyone)")
            );
            log(
                this.historyDays > 0
                    ? "Keeping " + this.historyDays + " days of message history so players can switch computers (--history-days 0 turns it off)"
                    : "Message history is off"
            );
            List<Release> offered = this.releases();
            log(
                offered.isEmpty()
                    ? "No mod updates to offer (put signed jars in " + this.updatesDir + " to turn that on)"
                    : "Offering mod updates from " + this.updatesDir + ": " + offered.stream().map(x -> x.version() + "+" + x.mc()).sorted().toList()
            );
            log(
                virtualThreads()
                    ? "Connections use virtual threads (Java " + Runtime.version().feature() + ")"
                    : "Connections use platform threads (Java " + Runtime.version().feature() + "); Java 24+ handles far more players per thread limit"
            );
            log(
                "Relay key fingerprint: "
                    + Proto.Secure.shortFingerprint(Proto.Secure.fingerprint(this.identityPublic))
                    + " (players see this in Settings and can check it matches)"
            );

            while (true) {
                Socket socket = server.accept();
                InetAddress ip = socket.getInetAddress();
                if (this.blockedIp(ip)) {
                    socket.close();
                } else if (this.connections.get() < 1000 && this.perIp.getOrDefault(ip, 0) < 8) {
                    this.connections.incrementAndGet();
                    this.perIp.merge(ip, 1, Integer::sum);

                    try {
                        socket.setTcpNoDelay(true);
                        // Keep the send buffer small, voice gets stuck behind video otherwise
                        socket.setSendBufferSize(131072);
                        Session s = new Session(socket);
                        spawn("relay-conn", s::readLoop);
                    } catch (Exception e) {
                        this.released(socket);
                        socket.close();
                    }
                } else {
                    socket.close();
                }
            }
        }
    }

    private void released(Socket socket) {
        this.connections.decrementAndGet();
        this.perIp.computeIfPresent(socket.getInetAddress(), (k, n) -> n <= 1 ? null : n - 1);
    }

    String publicKey() {
        return this.identityPublic == null ? "" : Proto.Secure.hex(this.identityPublic);
    }

    void endHosted() {
        this.hostedDone = true;
        ServerSocket s = this.listening;
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }

        this.shutdownSessions("The relay is restarting");
        ScheduledExecutorService x = this.saver;
        if (x != null) {
            x.shutdown();

            try {
                x.awaitTermination(3L, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        this.dirty = true;
        this.saveIfDirty();
        log("Saved. The relay is closed.");
    }

    static void log(String msg) {
        java.util.function.Consumer<String> to = sink;
        if (to != null) {
            to.accept(msg);
        } else {
            System.out.println("[" + LocalTime.now().withNano(0) + "] " + msg);
        }

        List<String> c = capture.get();
        if (c != null && c.size() < 200) {
            c.add(msg);
        }
    }

    Session shown(Session o) {
        return o != null && o.presence != 3 ? o : null;
    }

    private static MethodHandle virtualStarter() {
        if (Runtime.version().feature() >= 24 && !Boolean.getBoolean("thephonemod.platformThreads")) {
            try {
                return MethodHandles.publicLookup().findStatic(Thread.class, "startVirtualThread", MethodType.methodType(Thread.class, Runnable.class));
            } catch (ReflectiveOperationException e) {
                return null;
            }
        } else {
            return null;
        }
    }

    static void spawn(String name, Runnable task) {
        if (VIRTUAL != null) {
            try {
                Thread t = (Thread)VIRTUAL.invoke((Runnable)task);
                t.setName(name);
                return;
            } catch (Throwable ignored) {
            }
        }

        Thread t = new Thread(null, task, name, 262144L);
        t.setDaemon(true);
        t.start();
    }

    static boolean virtualThreads() {
        return VIRTUAL != null;
    }

    private static byte[] typed(byte type, byte[] payload) {
        byte[] f = new byte[payload.length + 1];
        f[0] = type;
        System.arraycopy(payload, 0, f, 1, payload.length);
        return f;
    }

    boolean deliver(UUID to, byte type, byte[] payload) {
        return this.deliver(to, type, payload, null);
    }

    boolean deliver(UUID to, byte type, byte[] payload, UUID from) {
        Session o = this.online.get(to);
        if (o != null) {
            o.send(type, payload);
            return true;
        }

        if (from != null && !this.inboxLimits.computeIfAbsent(from, k -> new RateLimit(100000.0, 6000000.0)).take(payload.length + 1)) {
            return false;
        }

        synchronized (this) {
            Deque<Queued> q = this.pending.computeIfAbsent(to, k -> new ArrayDeque<>());
            q.addLast(new Queued(System.currentTimeMillis(), typed(type, payload)));
            long bytes = 0L;

            for (Queued m : q) {
                bytes += m.frame().length;
            }

            while (q.size() > 200 || bytes > 16777216L && q.size() > 1) {
                bytes -= q.removeFirst().frame().length;
            }

            this.dirty = true;
            return false;
        }
    }

    long inboxTtlMs() {
        return Math.max(30, this.historyDays) * 24L * 60L * 60L * 1000L;
    }

    synchronized List<byte[]> takePending(UUID id) {
        Deque<Queued> q = this.pending.remove(id);
        if (q == null) {
            return List.of();
        }

        this.dirty = true;
        long cutoff = System.currentTimeMillis() - this.inboxTtlMs();
        List<byte[]> out = new ArrayList<>();

        for (Queued m : q) {
            if (m.time() >= cutoff) {
                out.add(m.frame());
            }
        }

        return out;
    }

    static UUID senderOf(byte type, byte[] payload, int at) {
        int off = type == 79 ? at + 16 : at;
        if ((type == 68 || type == 79) && payload.length >= off + 16) {
            long hi = 0L;
            long lo = 0L;

            for (int i = 0; i < 8; i++) {
                hi = hi << 8 | payload[off + i] & 0xFF;
            }

            for (int i = 8; i < 16; i++) {
                lo = lo << 8 | payload[off + i] & 0xFF;
            }

            return new UUID(hi, lo);
        } else {
            return null;
        }
    }

    boolean hiddenFrom(UUID viewer, UUID sender) {
        return false;
    }

    private void trimStore() {
        long cutoff = System.currentTimeMillis() - this.inboxTtlMs();
        long total = 0L;
        Iterator<Deque<Queued>> it = this.pending.values().iterator();

        while (it.hasNext()) {
            Deque<Queued> q = it.next();
            q.removeIf(m -> m.time() < cutoff);
            if (q.isEmpty()) {
                it.remove();
            }

            for (Queued m : q) {
                total += m.frame().length;
            }
        }

        for (Deque<Hist> q : this.history.values()) {
            for (Hist h : q) {
                total += h.payload().length;
            }
        }

        long budget = this.storeBudget;
        if (total > budget) {
            List<long[]> sizes = new ArrayList<>();

            for (Deque<Queued> q : this.pending.values()) {
                for (Queued m : q) {
                    sizes.add(new long[]{m.time(), m.frame().length});
                }
            }

            for (Deque<Hist> q : this.history.values()) {
                for (Hist h : q) {
                    sizes.add(new long[]{h.time(), h.payload().length});
                }
            }

            sizes.sort(Comparator.comparingLong(a -> a[0]));
            long drop = total - budget * 9L / 10L;
            long dropped = 0L;
            long until = Long.MIN_VALUE;

            for (long[] x : sizes) {
                if (dropped >= drop) {
                    break;
                }

                dropped += x[1];
                until = x[0];
            }

            long last = until;
            int removed = 0;
            Iterator<Deque<Queued>> itx = this.pending.values().iterator();

            while (itx.hasNext()) {
                Deque<Queued> q = itx.next();
                int before = q.size();
                q.removeIf(m -> m.time() <= last);
                removed += before - q.size();
                if (q.isEmpty()) {
                    itx.remove();
                }
            }

            Iterator<Deque<Hist>> old = this.history.values().iterator();

            while (old.hasNext()) {
                Deque<Hist> q = old.next();
                int before = q.size();
                q.removeIf(hx -> hx.time() <= last);
                removed += before - q.size();
                if (q.isEmpty()) {
                    old.remove();
                }
            }

            log("Stored messages passed " + (budget >> 20) + " MB; dropped the " + removed + " oldest offline and history entries");
        }
    }

    void sendTo(UUID to, byte type, byte[] payload) {
        Session o = this.online.get(to);
        if (o != null) {
            o.send(type, payload);
        }
    }

    void error(Session s, String msg) {
        s.send((byte)66, Proto.w().s(msg).done());
    }

    void refuse(Session s, String msg) {
        this.error(s, msg);
        s.closeAfterSend();
    }

    private long historyCutoff() {
        return System.currentTimeMillis() - this.historyDays * 24L * 60L * 60L * 1000L;
    }

    void remember(UUID who, Hist h) {
        if (this.historyDays > 0) {
            Deque<Hist> q = this.history.computeIfAbsent(who, k -> new ArrayDeque<>());
            q.addLast(h);
            long bytes = 0L;

            for (Hist x : q) {
                bytes += x.payload().length;
            }

            long cutoff = this.historyCutoff();

            while (!q.isEmpty() && (q.size() > 3000 || bytes > 33554432L || q.peekFirst().time() < cutoff)) {
                bytes -= q.removeFirst().payload().length;
            }

            this.dirty = true;
        }
    }

    private static UUID groupOf(Hist h) {
        byte[] p = h.payload();
        if (h.type() == 79 && p.length >= 16) {
            long hi = 0L;
            long lo = 0L;

            for (int i = 0; i < 8; i++) {
                hi = hi << 8 | p[i] & 0xFF;
            }

            for (int i = 8; i < 16; i++) {
                lo = lo << 8 | p[i] & 0xFF;
            }

            return new UUID(hi, lo);
        } else {
            return null;
        }
    }

    void forgetGroup(UUID who, UUID gid) {
        Deque<Hist> q = this.history.get(who);
        if (q != null && q.removeIf(h -> gid.equals(groupOf(h)))) {
            this.dirty = true;
        }
    }

    private void pruneHistory() {
        long cutoff = this.historyCutoff();
        Iterator<Deque<Hist>> it = this.history.values().iterator();

        while (it.hasNext()) {
            Deque<Hist> q;
            for (q = it.next(); !q.isEmpty() && (this.historyDays <= 0 || q.peekFirst().time() < cutoff); this.dirty = true) {
                q.removeFirst();
            }

            if (q.isEmpty()) {
                it.remove();
            }
        }
    }

    void sendHistory(Session s, long since) {
        long now = System.currentTimeMillis();
        if (!s.sendingHistory && now - s.lastHistoryRequest >= 20000L) {
            s.lastHistoryRequest = now;
            s.sendingHistory = true;
            List<Hist> items = new ArrayList<>();
            synchronized (this) {
                this.pruneHistory();

                for (Hist h : this.history.getOrDefault(s.id, new ArrayDeque<>())) {
                    if (h.time() > since) {
                        UUID from = senderOf(h.type(), h.payload(), 0);
                        if (from == null || from.equals(s.id) || !this.hiddenFrom(s.id, from)) {
                            items.add(h);
                        }
                    }
                }

                long cutoff = System.currentTimeMillis() - 2592000000L;

                for (Announcement a : this.announcements) {
                    if (a.time() > since && a.time() >= cutoff) {
                        items.add(new Hist(a.time(), (byte)84, a.frame()));
                    }
                }
            }

            items.sort(Comparator.comparingLong(Hist::time));
            spawn("relay-history", () -> {
                int sent = 0;

                try {
                    for (Hist hx : items) {
                        while (!s.closed && (s.outboxBytes.get() > 4194304L || s.outbox.size() > 200)) {
                            Thread.sleep(20L);
                        }

                        if (s.closed) {
                            return;
                        }

                        s.send((byte)85, Proto.w().i(hx.type()).b(hx.payload()).done());
                        sent++;
                    }

                    s.send((byte)86, Proto.w().l(now).i(sent).done());
                    if (sent > 0) {
                        log("Sent " + sent + " stored message" + (sent == 1 ? "" : "s") + " to " + s.name);
                    }
                } catch (InterruptedException ignored) {
                } finally {
                    s.sendingHistory = false;
                }
            });
        }
    }

    private static UUID readId(DataInputStream in) throws IOException {
        return new UUID(in.readLong(), in.readLong());
    }

    private static void writeId(DataOutputStream out, UUID id) throws IOException {
        out.writeLong(id.getMostSignificantBits());
        out.writeLong(id.getLeastSignificantBits());
    }

    private synchronized void load() {
        if (Files.exists(this.dataFile)) {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(this.dataFile)))) {
                int first = in.readInt();
                boolean v9 = first == 1347158025;
                boolean v8 = v9 || first == 1347158024;
                boolean v7 = v8 || first == 1347158023;
                boolean v6 = v7 || first == 1347158022;
                boolean v5 = v6 || first == 1347158021;
                boolean v4 = v5 || first == 1347158020;
                boolean v3 = v4 || first == 1347158019;
                boolean v2 = v3 || first == 1347158018;
                int users = v2 ? in.readInt() : first;

                for (int i = 0; i < users; i++) {
                    UUID id = readId(in);
                    String name = in.readUTF();
                    this.idToName.put(id, name);
                    this.nameToId.put(name.toLowerCase(), id);
                }

                if (v2) {
                    for (int n = in.readInt(); n > 0; n--) {
                        Group g = new Group(readId(in), in.readUTF(), readId(in));

                        for (int m = in.readInt(); m > 0; m--) {
                            g.members.add(readId(in));
                        }

                        this.groups.put(g.id, g);
                    }
                }

                if (v3) {
                    for (int n = in.readInt(); n > 0; n--) {
                        UUID who = readId(in);
                        Set<UUID> set = new HashSet<>();

                        for (int m = in.readInt(); m > 0; m--) {
                            set.add(readId(in));
                        }

                        this.added.put(who, set);
                    }

                    for (int n = in.readInt(); n > 0; n--) {
                        this.contactsOnly.add(readId(in));
                    }
                }

                if (v4) {
                    for (int n = in.readInt(); n > 0; n--) {
                        this.announcements.addLast(new Announcement(in.readLong(), in.readLong(), in.readUTF()));
                    }
                }

                int queues = in.readInt();
                long loadedAt = System.currentTimeMillis();

                for (int i = 0; i < queues; i++) {
                    UUID id = readId(in);
                    Deque<Queued> q = new ArrayDeque<>();

                    for (int n = in.readInt(); n > 0; n--) {
                        byte[] m = new byte[in.readInt()];
                        in.readFully(m);
                        q.add(new Queued(loadedAt, v2 ? m : typed((byte)68, m)));
                    }

                    this.pending.put(id, q);
                }

                if (v5) {
                    for (int n = in.readInt(); n > 0; n--) {
                        UUID who = readId(in);
                        Deque<Hist> q = new ArrayDeque<>();

                        for (int m = in.readInt(); m > 0; m--) {
                            long time = in.readLong();
                            byte type = in.readByte();
                            byte[] p = new byte[in.readInt()];
                            in.readFully(p);
                            q.add(new Hist(time, type, p));
                        }

                        this.history.put(who, q);
                    }
                }

                if (v6) {
                    for (int n = in.readInt(); n > 0; n--) {
                        UUID who = readId(in);
                        Set<UUID> set = new HashSet<>();

                        for (int m = in.readInt(); m > 0; m--) {
                            set.add(readId(in));
                        }

                        this.blocked.put(who, set);
                    }

                    for (int n = in.readInt(); n > 0; n--) {
                        UUID who = readId(in);
                        byte[] png = new byte[in.readInt()];
                        in.readFully(png);
                        this.avatars.put(who, png);
                    }
                }

                if (v7) {
                    for (int n = in.readInt(); n > 0; n--) {
                        long id = in.readLong();
                        UUID author = readId(in);
                        long time = in.readLong();
                        String title = in.readUTF();
                        byte[] body = new byte[in.readInt()];
                        in.readFully(body);
                        this.blog.add(new BlogPost(id, author, title, new String(body, StandardCharsets.UTF_8), time));
                    }
                }

                if (v8) {
                    for (int n = in.readInt(); n > 0; n--) {
                        UUID who = readId(in);
                        long time = in.readLong();
                        int coins = in.readInt();
                        long earned = in.readLong();
                        long savedAt = in.readLong();
                        byte[] d = new byte[in.readInt()];
                        in.readFully(d);
                        this.profiles.put(who, new Profile(time, coins, earned, savedAt, d));
                    }
                }

                if (v9) {
                    for (int n = in.readInt(); n > 0; n--) {
                        long post = in.readLong();
                        List<BlogComment> list = new ArrayList<>();

                        for (int m = in.readInt(); m > 0; m--) {
                            long id = in.readLong();
                            UUID author = readId(in);
                            long time = in.readLong();
                            list.add(new BlogComment(id, author, time, in.readUTF(), 0L));
                        }

                        this.comments.put(post, list);
                    }

                    try {
                        for (int n = in.readInt(); n > 0; n--) {
                            long post = in.readLong();
                            long id = in.readLong();
                            long parent = in.readLong();
                            List<BlogComment> list = this.comments.get(post);
                            if (list != null) {
                                for (int i = 0; i < list.size(); i++) {
                                    if (list.get(i).id() == id) {
                                        list.set(i, list.get(i).withParent(parent));
                                    }
                                }
                            }
                        }

                        if (in.readInt() == 1347178836) {
                            for (int n = in.readInt(); n > 0; n--) {
                                UUID who = readId(in);
                                int count = in.readInt();
                                Deque<Queued> q = this.pending.get(who);
                                List<Queued> l = q == null ? List.of() : new ArrayList<>(q);
                                Deque<Queued> fixed = new ArrayDeque<>();

                                for (int i = 0; i < count; i++) {
                                    long t = in.readLong();
                                    if (i < l.size()) {
                                        fixed.add(new Queued(t, l.get(i).frame()));
                                    }
                                }

                                for (int i = count; i < l.size(); i++) {
                                    fixed.add(l.get(i));
                                }

                                if (q != null) {
                                    this.pending.put(who, fixed);
                                }
                            }
                        }
                    } catch (EOFException ignored) {
                    }
                }

                log("Loaded " + users + " users, " + this.groups.size() + " groups, " + this.added.size() + " contact lists and " + queues + " offline inboxes");
            } catch (IOException e) {
                log("Could not read " + this.dataFile + ": " + e);
            }
        }
    }

    void saveIfDirty() {
        if (this.dirty) {
            synchronized (this) {
                this.dirty = false;
                this.pruneHistory();
                this.trimStore();
                Path tmp = this.dataFile.resolveSibling(this.dataFile.getFileName() + ".tmp");

                try {
                    Files.deleteIfExists(tmp);
                    Files.createFile(tmp);
                    ownerOnly(tmp);
                } catch (IOException e) {
                    log("Save failed: " + e);
                    this.dirty = true;
                    return;
                }

                try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
                    out.writeInt(1347158025);
                    out.writeInt(this.idToName.size());

                    for (Entry<UUID, String> e : this.idToName.entrySet()) {
                        writeId(out, e.getKey());
                        out.writeUTF(e.getValue());
                    }

                    out.writeInt(this.groups.size());

                    for (Group g : this.groups.values()) {
                        writeId(out, g.id);
                        out.writeUTF(g.name);
                        writeId(out, g.owner);
                        out.writeInt(g.members.size());

                        for (UUID m : g.members) {
                            writeId(out, m);
                        }
                    }

                    out.writeInt(this.added.size());

                    for (Entry<UUID, Set<UUID>> e : this.added.entrySet()) {
                        writeId(out, e.getKey());
                        out.writeInt(e.getValue().size());

                        for (UUID o : e.getValue()) {
                            writeId(out, o);
                        }
                    }

                    out.writeInt(this.contactsOnly.size());

                    for (UUID id : this.contactsOnly) {
                        writeId(out, id);
                    }

                    out.writeInt(this.announcements.size());

                    for (Announcement a : this.announcements) {
                        out.writeLong(a.id());
                        out.writeLong(a.time());
                        out.writeUTF(a.text());
                    }

                    List<UUID> nonEmpty = new ArrayList<>();

                    for (Entry<UUID, Deque<Queued>> e : this.pending.entrySet()) {
                        if (!e.getValue().isEmpty()) {
                            nonEmpty.add(e.getKey());
                        }
                    }

                    out.writeInt(nonEmpty.size());

                    for (UUID id : nonEmpty) {
                        writeId(out, id);
                        Deque<Queued> q = this.pending.get(id);
                        out.writeInt(q.size());

                        for (Queued m : q) {
                            out.writeInt(m.frame().length);
                            out.write(m.frame());
                        }
                    }

                    this.pruneHistory();
                    out.writeInt(this.history.size());

                    for (Entry<UUID, Deque<Hist>> e : this.history.entrySet()) {
                        writeId(out, e.getKey());
                        out.writeInt(e.getValue().size());

                        for (Hist h : e.getValue()) {
                            out.writeLong(h.time());
                            out.writeByte(h.type());
                            out.writeInt(h.payload().length);
                            out.write(h.payload());
                        }
                    }

                    out.writeInt(this.blocked.size());

                    for (Entry<UUID, Set<UUID>> e : this.blocked.entrySet()) {
                        writeId(out, e.getKey());
                        out.writeInt(e.getValue().size());

                        for (UUID o : e.getValue()) {
                            writeId(out, o);
                        }
                    }

                    out.writeInt(this.avatars.size());

                    for (Entry<UUID, byte[]> e : this.avatars.entrySet()) {
                        writeId(out, e.getKey());
                        out.writeInt(e.getValue().length);
                        out.write(e.getValue());
                    }

                    out.writeInt(this.blog.size());

                    for (BlogPost p : this.blog) {
                        out.writeLong(p.id());
                        writeId(out, p.author());
                        out.writeLong(p.time());
                        out.writeUTF(p.title());
                        byte[] body = p.body().getBytes(StandardCharsets.UTF_8);
                        out.writeInt(body.length);
                        out.write(body);
                    }

                    out.writeInt(this.profiles.size());

                    for (Entry<UUID, Profile> e : this.profiles.entrySet()) {
                        Profile pr = e.getValue();
                        writeId(out, e.getKey());
                        out.writeLong(pr.time());
                        out.writeInt(pr.coins());
                        out.writeLong(pr.earned());
                        out.writeLong(pr.savedAt());
                        out.writeInt(pr.data().length);
                        out.write(pr.data());
                    }

                    Set<Long> posts = new HashSet<>();

                    for (BlogPost p : this.blog) {
                        posts.add(p.id());
                    }

                    this.comments.keySet().retainAll(posts);
                    out.writeInt(this.comments.size());

                    for (Entry<Long, List<BlogComment>> e : this.comments.entrySet()) {
                        out.writeLong(e.getKey());
                        out.writeInt(e.getValue().size());

                        for (BlogComment c : e.getValue()) {
                            out.writeLong(c.id());
                            writeId(out, c.author());
                            out.writeLong(c.time());
                            out.writeUTF(c.text());
                        }
                    }

                    int replies = 0;

                    for (List<BlogComment> l : this.comments.values()) {
                        for (BlogComment c : l) {
                            if (c.parent() != 0L) {
                                replies++;
                            }
                        }
                    }

                    out.writeInt(replies);

                    for (Entry<Long, List<BlogComment>> e : this.comments.entrySet()) {
                        for (BlogComment c : e.getValue()) {
                            if (c.parent() != 0L) {
                                out.writeLong(e.getKey());
                                out.writeLong(c.id());
                                out.writeLong(c.parent());
                            }
                        }
                    }

                    out.writeInt(1347178836);
                    out.writeInt(nonEmpty.size());

                    for (UUID id : nonEmpty) {
                        writeId(out, id);
                        Deque<Queued> q = this.pending.get(id);
                        out.writeInt(q.size());

                        for (Queued m : q) {
                            out.writeLong(m.time());
                        }
                    }
                } catch (IOException e) {
                    log("Save failed: " + e);
                    this.dirty = true;
                    return;
                }

                try {
                    Files.move(tmp, this.dataFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException e) {
                    log("Save failed: " + e);
                    this.dirty = true;
                }
            }
        }
    }

    record Announcement(long id, long time, String text) {
        byte[] frame() {
            return Proto.w().l(this.id).l(this.time).s(this.text).done();
        }
    }

    record BlogComment(long id, UUID author, long time, String text, long parent) {
        BlogComment withParent(long p) {
            return new BlogComment(this.id, this.author, this.time, this.text, p);
        }
    }

    record BlogPost(long id, UUID author, String title, String body, long time) {
        String preview() {
            String p = this.body.replaceAll("\\s+", " ").strip();
            return p.length() <= 120 ? p : p.substring(0, 119).stripTrailing() + "…";
        }
    }

    static final class Group {
        final UUID id;
        String name;
        UUID owner;
        final LinkedHashSet<UUID> members = new LinkedHashSet<>();

        Group(UUID id, String name, UUID owner) {
            this.id = id;
            this.name = name;
            this.owner = owner;
        }
    }

    record Hist(long time, byte type, byte[] payload) {
    }

    record Profile(long time, int coins, long earned, long savedAt, byte[] data) {
    }

    record Queued(long time, byte[] frame) {
    }

    static final class RateLimit {
        private final double perSecond;
        private final double burst;
        private double tokens;
        private long last = System.nanoTime();

        RateLimit(double perSecond, double burst) {
            this.perSecond = perSecond;
            this.burst = burst;
            this.tokens = burst;
        }

        synchronized boolean take(double cost) {
            long now = System.nanoTime();
            this.tokens = Math.min(this.burst, this.tokens + (now - this.last) / 1.0E9 * this.perSecond);
            this.last = now;
            if (this.tokens < cost) {
                return false;
            }

            this.tokens -= cost;
            return true;
        }
    }

    record Release(String version, String mc, Path jar, long size, byte[] sha256, byte[] signature) {
    }

    final class Session {
        final Socket socket;
        final DataOutputStream out;
        final LinkedBlockingDeque<byte[]> outbox = new LinkedBlockingDeque<>();
        final ArrayDeque<byte[]> videoBox = new ArrayDeque<>();
        final AtomicLong outboxBytes = new AtomicLong();
        private int videoIn;
        private int videoLost;
        volatile float videoPart = 1.0F;
        volatile long pacedAt;
        // Delay reported by the client in ms, and when
        volatile int late;
        volatile long lateAt;
        private volatile long writingSince;
        boolean movingIn;
        volatile boolean brought;
        final String nonce;
        volatile Proto.Channel channel;
        private boolean released;
        volatile long lastHistoryRequest;
        volatile boolean sendingHistory;
        volatile boolean downloading;
        volatile byte[] worldKey;
        volatile byte[] look;
        final Set<UUID> lookSentTo = ConcurrentHashMap.newKeySet();
        final RateLimit looks = new RateLimit(2.0, 8.0);
        volatile String modVersion;
        volatile String mcVersion;
        final RateLimit texts = new RateLimit(3.0, 20.0);
        final RateLimit lookups = new RateLimit(2.0, 15.0);
        final RateLimit actions = new RateLimit(4.0, 40.0);
        final RateLimit audio = new RateLimit(120.0, 200.0);
        final RateLimit video = new RateLimit(40.0, 60.0);
        final RateLimit shares = new RateLimit(1.0, 4.0);
        final RateLimit mediaBytes = new RateLimit(3000000.0, 6000000.0);
        final RateLimit imageBytes = new RateLimit(100000.0, 3000000.0);
        final RateLimit groupAdds = new RateLimit(0.16666666666666666, 10.0);
        final RateLimit avatarSets = new RateLimit(0.1, 3.0);
        final RateLimit battle = new RateLimit(30.0, 60.0);
        final RateLimit blogPosts = new RateLimit(0.016666666666666666, 3.0);
        final RateLimit blogComments = new RateLimit(0.1, 4.0);
        final RateLimit google = new RateLimit(2.0, 12.0);
        final RateLimit admin = new RateLimit(1.0, 5.0);
        final RateLimit scores = new RateLimit(0.1, 4.0);
        final RateLimit searches = new RateLimit(0.05, 3.0);
        volatile long watchingMine;
        volatile boolean bigMine;
        volatile long mineSending;
        volatile long readingPost;
        final RateLimit backups = new RateLimit(0.05, 3.0);
        volatile UUID id;
        volatile String name;
        volatile String status = "";
        volatile int presence = 0;
        volatile boolean counted = true;
        volatile boolean closed;
        volatile boolean closing;

        Session(Socket socket) throws IOException {
            this.socket = socket;
            this.out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            this.nonce = Proto.Secure.newNonce();
        }

        void send(byte type, byte[] payload) {
            if (!this.closed) {
                byte[] frame = new byte[payload.length + 1];
                frame[0] = type;
                System.arraycopy(payload, 0, frame, 1, payload.length);
                if (type != 74 && type != 112) {
                    if (type != 73 || this.outbox.size() <= 50) {
                        this.sendRaw(frame);
                    }
                } else {
                    synchronized (this.videoBox) {
                        this.videoBox.add(frame);
                        this.videoIn++;

                        while (this.videoBox.size() > 2) {
                            this.videoBox.poll();
                            this.videoLost++;
                        }

                        // The writer picks it up itself when more than one is queued
                        if (this.videoBox.size() == 1) {
                            this.outbox.offer(RelayCore.WAKE);
                        }
                    }
                }
            }
        }

        void look() {
            synchronized (this.videoBox) {
                this.videoPart = this.videoIn < 5 ? 1.0F : 1.0F - (float)this.videoLost / this.videoIn;
                this.videoIn = 0;
                this.videoLost = 0;
            }

            long since = this.writingSince;
            if (since != 0L && System.currentTimeMillis() - since > 40000L) {
                RelayCore.log((this.name == null ? "A connection" : this.name) + " got stuck; closing it so the phone connects again");
                this.close();
            }
        }

        void sendRaw(byte[] typed) {
            if (!this.closed) {
                if (this.outbox.size() < 3000 && this.outboxBytes.addAndGet(typed.length) <= 25165824L) {
                    this.outbox.add(typed);
                } else {
                    RelayCore.log((this.name == null ? "A connection" : this.name) + " isn't reading what the relay sends; disconnecting it");
                    this.close();
                }
            }
        }

        void writeLoop() {
            try {
                while (!this.closed) {
                    byte[] f = this.outbox.poll();
                    boolean fromOutbox = f != null;
                    if (f == null) {
                        synchronized (this.videoBox) {
                            f = this.videoBox.poll();
                        }
                    }

                    if (f == null) {
                        this.writingSince = System.currentTimeMillis();
                        this.out.flush();
                        this.writingSince = 0L;
                        f = this.outbox.poll(30L, TimeUnit.SECONDS);
                        if (f == null) {
                            continue;
                        }

                        fromOutbox = true;
                    }

                    if (f != RelayCore.WAKE) {
                        if (f == RelayCore.CLOSE) {
                            this.out.flush();
                            this.close();
                            return;
                        }

                        if (fromOutbox) {
                            this.outboxBytes.addAndGet(-f.length);
                        }

                        this.writingSince = System.currentTimeMillis();
                        this.channel.writeTyped(f);
                        this.writingSince = 0L;
                    }
                }
            } catch (Exception e) {
                this.close();
            }
        }

        void closeAfterSend() {
            this.closing = true;
            this.outbox.offer(RelayCore.CLOSE);
            RelayCore.spawn("relay-close", () -> {
                try {
                    Thread.sleep(3000L);
                } catch (InterruptedException ignored) {
                }

                this.close();
            });
        }

        void close() {
            if (!this.closed) {
                this.closed = true;

                try {
                    this.socket.close();
                } catch (IOException ignored) {
                }
            }
        }

        private void handshake(DataInputStream in) throws Exception {
            this.socket.setSoTimeout(15000);
            KeyPair eph = Proto.Secure.newEphemeral();
            byte[] mine = eph.getPublic().getEncoded();
            byte[] sig = Proto.Secure.sign(RelayCore.this.identity.getPrivate(), mine, this.nonce);
            Proto.writeFrame(this.out, (byte)64, Proto.w().i(10).s(this.nonce).z(RelayCore.this.onlineMode).b(mine).b(RelayCore.this.identityPublic).b(sig).done());
            Proto.Frame hello = Proto.readFrame(in, 1024);
            if (hello.type() != 22) {
                throw new IOException("no handshake (old phone?)");
            }

            byte[] theirs = hello.reader().b();
            this.channel = Proto.Secure.channel(
                in, this.out, eph.getPrivate(), theirs, Proto.Secure.transcript(RelayCore.this.identityPublic, mine, theirs, this.nonce), true
            );
            RelayCore.spawn("relay-write", this::writeLoop);
        }

        private void updateOnly(Proto.Frame first) throws Exception {
            RateLimit ipLimit = RelayCore.this.loginsPerIp
                .computeIfAbsent(this.socket.getInetAddress(), k -> new RateLimit(0.3333333333333333, 20.0));
            if (ipLimit.take(1.0)) {
                this.socket.setSoTimeout(60000);
                long until = System.currentTimeMillis() + 300000L;
                Proto.Frame f = first;

                for (int frames = 0; !this.closed && System.currentTimeMillis() < until && frames++ < 6; f = this.channel.readFrame()) {
                    Proto.Reader r = f.reader();
                    if (f.type() == 24) {
                        RelayCore.this.updateCheck(this, r.s(), r.s());
                    } else {
                        if (f.type() != 25) {
                            return;
                        }

                        RelayCore.this.updateGet(this, r.s(), r.s());
                    }
                }
            }
        }

        void readLoop() {
            try {
                try (DataInputStream in = new DataInputStream(new BufferedInputStream(this.socket.getInputStream()))) {
                    this.handshake(in);
                    Proto.Frame first = this.channel.readFrame();
                    if (first.type() == 24) {
                        this.updateOnly(first);
                        return;
                    }

                    if (first.type() != 1) {
                        throw new IOException("not logged in");
                    }

                    RateLimit ipLimit = RelayCore.this.loginsPerIp
                        .computeIfAbsent(this.socket.getInetAddress(), k -> new RateLimit(0.3333333333333333, 20.0));
                    if (!ipLimit.take(1.0)) {
                        RelayCore.this.error(this, "Too many sign-ins from your address. Wait a minute.");
                        Thread.sleep(300L);
                        return;
                    }

                    RelayCore.this.handle(this, first);
                    if (this.id == null) {
                        for (int i = 0; i < 30 && !this.closed; i++) {
                            Thread.sleep(100L);
                        }

                        return;
                    }

                    this.socket.setSoTimeout(90000);

                    while (!this.closed) {
                        Proto.Frame f = this.channel.readFrame();
                        if (!this.closing && f.type() == 11 && f.reader().more()) {
                            Proto.Reader r = f.reader();
                            long sent = r.l();
                            this.late = r.i();
                            this.lateAt = System.currentTimeMillis();
                            this.send((byte)76, Proto.w().l(sent).l(this.lateAt).done());
                        } else if (!this.closing && f.type() == Moving.BRING) {
                            RelayCore.this.moving.bring(this, f.reader());
                        } else if (!this.closing) {
                            RelayCore.this.handle(this, f);
                        }
                    }
                } catch (Exception e) {
                    if (this.name != null && !(e instanceof EOFException) && !(e instanceof SocketException)) {
                        RelayCore.log(this.name + " dropped: " + e);
                        return;
                    }
                }
            } finally {
                this.close();
                RelayCore.this.onDisconnect(this);
                synchronized (this) {
                    if (!this.released) {
                        this.released = true;
                        RelayCore.this.released(this.socket);
                    }
                }
            }
        }
    }
}
