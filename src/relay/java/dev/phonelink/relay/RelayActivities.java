package dev.phonelink.relay;

import dev.phonelink.proto.Proto;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Arrays;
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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

abstract class RelayActivities extends RelaySocial {
    private static final int MAX_AUDIO_PACKET = 1500;
    private static final int MAX_DOWNLOADS = 8;
    private static final int UPDATE_CHUNK = 65536;
    private static final long MAX_UPDATE_BYTES = 67108864L;
    private final AtomicInteger downloads = new AtomicInteger();
    private final Map<Long, Room> rooms = new HashMap<>();
    static final long HOLD_MS = 75000L;
    static final long RESTORED_HOLD_MS = 100000L;
    static final long CLAIM_MS = 15000L;
    static final long SESSIONS_MAX_AGE_MS = 120000L;
    private static final int SESSIONS_MAGIC = 1347179265;
    private static final int MAX_MISSED = 300;
    private static final int MAX_MISSED_BYTES = 524288;
    private final Map<UUID, Away> away = new HashMap<>();
    private static final Pattern RELEASE_NAME = Pattern.compile("(?:phonelink|the-phone-mod)-([0-9.]+)\\+([0-9A-Za-z._-]+)\\.jar");
    private final Map<Path, RelayCore.Release> releaseCache = new ConcurrentHashMap<>();
    private final Map<Path, Long> releaseMtimes = new ConcurrentHashMap<>();
    private final Map<Path, Long> rejectedMtimes = new ConcurrentHashMap<>();
    private Set<String> knownReleases;

    RelayActivities(int port, boolean onlineMode, Path dataFile, Path keyFile, int historyDays, Path updatesDir) {
        super(port, onlineMode, dataFile, keyFile, historyDays, updatesDir);
    }

    // PhoneLink and The Phone Mod are separate update channels
    private static String channel(Matcher m) {
        String mc = m.group(2);
        return m.group().startsWith("the-phone-mod-") && !mc.endsWith("-thephonemod") ? mc + "-thephonemod" : mc;
    }

    private byte[] roomFrame(Room r) {
        Proto.Writer w = Proto.w().l(r.id).s(r.game).u(r.host).z(r.started).i(r.members.size());

        for (UUID m : r.members) {
            w.u(m).s(this.idToName.getOrDefault(m, "?"));
        }

        return w.done();
    }

    private void roomChanged(Room r) {
        byte[] f = this.roomFrame(r);

        for (UUID m : r.members) {
            this.sendTo(m, (byte)95, f);
        }
    }

    private void leaveOtherRooms(UUID who, long except) {
        for (Room r : List.copyOf(this.rooms.values())) {
            if (r.id != except && r.members.contains(who)) {
                this.battleLeave(who, r.id);
            }
        }
    }

    void battleInvite(RelayCore.Session s, long id, String rawGame, List<UUID> to) {
        String game = rawGame.replaceAll("[^A-Za-z0-9_]", "");
        if (!game.isEmpty() && game.length() <= 16) {
            synchronized (this) {
                Room r = this.rooms.get(id);
                if (r == null) {
                    if (id == 0L) {
                        return;
                    }

                    this.leaveOtherRooms(s.id, id);
                    r = new Room(id, game, s.id);
                    r.members.add(s.id);
                    this.rooms.put(id, r);
                } else if (!r.members.contains(s.id) || r.started) {
                    return;
                }

                byte[] invite = Proto.w().l(id).s(r.game).u(s.id).s(s.name).done();
                List<String> refused = new ArrayList<>();

                for (UUID t : to) {
                    if (!t.equals(s.id) && !r.members.contains(t) && r.invited.size() < 16) {
                        RelayCore.Session o = this.online.get(t);
                        boolean friends = this.mutual(s.id, t);
                        boolean hidden = !friends || o != null && o.presence == 3;
                        boolean reachable = o != null && (friends || o.presence != 3);
                        if (!this.allows(t, s.id) || this.blockedWithAny(t, r.members)) {
                            refused.add(this.idToName.getOrDefault(t, "?"));
                        } else if (!reachable) {
                            if (!hidden) {
                                refused.add(this.idToName.getOrDefault(t, "?"));
                            }
                        } else {
                            r.invited.add(t);
                            o.send((byte)94, invite);
                        }
                    }
                }

                if (!refused.isEmpty()) {
                    this.error(s, String.join(", ", refused) + " can't be invited right now.");
                }

                this.roomChanged(r);
            }
        }
    }

    void battleJoin(RelayCore.Session s, long id) {
        synchronized (this) {
            Room r = this.rooms.get(id);
            if (r == null) {
                s.send((byte)98, Proto.w().l(id).s("That battle is over.").done());
            } else if (r.members.contains(s.id)) {
                Away a = this.away.get(s.id);
                if (a != null) {
                    a.claimedRooms.add(id);
                }

                s.send((byte)95, this.roomFrame(r));
                this.sendMissed(s, a, id);
            } else if (!r.invited.contains(s.id) || r.started || r.members.size() >= 8) {
                s.send((byte)98, Proto.w().l(id).s(r.started ? "That battle already started." : "That battle is full.").done());
            } else if (this.blockedWithAny(s.id, r.members)) {
                r.invited.remove(s.id);
                s.send((byte)98, Proto.w().l(id).s("You can't join that battle.").done());
            } else {
                this.leaveOtherRooms(s.id, id);
                r.invited.remove(s.id);
                r.members.add(s.id);
                this.roomChanged(r);
            }
        }
    }

    void battleLeave(UUID who, long id) {
        synchronized (this) {
            Room r = this.rooms.get(id);
            if (r != null) {
                r.invited.remove(who);
                if (r.members.remove(who)) {
                    this.sendTo(who, (byte)98, Proto.w().l(id).s("").done());
                    if (!r.members.isEmpty() && (!r.started || r.members.size() >= 1)) {
                        if (who.equals(r.host)) {
                            r.host = r.members.iterator().next();
                        }

                        this.roomChanged(r);
                    } else {
                        this.rooms.remove(id);
                    }
                }
            }
        }
    }

    void battleStart(RelayCore.Session s, long id, long seed) {
        synchronized (this) {
            Room r = this.rooms.get(id);
            if (r != null && s.id.equals(r.host) && !r.started) {
                if (r.members.size() < 2) {
                    this.error(s, "Wait for someone to join first.");
                } else {
                    for (UUID m : r.members) {
                        if (!this.online.containsKey(m)) {
                            this.error(s, this.idToName.getOrDefault(m, "Someone") + " is reconnecting. Start again in a moment.");
                            return;
                        }
                    }

                    r.started = true;
                    r.invited.clear();
                    Proto.Writer w = Proto.w().l(id).l(seed).i(r.members.size());

                    for (UUID m : r.members) {
                        w.u(m).s(this.idToName.getOrDefault(m, "?"));
                    }

                    byte[] f = w.done();

                    for (UUID m : r.members) {
                        this.sendTo(m, (byte)96, f);
                    }

                    this.roomChanged(r);
                }
            }
        }
    }

    void battleData(RelayCore.Session s, long id, byte[] data) {
        if (data.length <= 2048) {
            List<UUID> to;
            synchronized (this) {
                Room r = this.rooms.get(id);
                if (r == null || !r.started || !r.members.contains(s.id)) {
                    return;
                }

                to = new ArrayList<>(r.members);
            }

            byte[] f = Proto.w().l(id).u(s.id).b(data).done();

            for (UUID m : to) {
                if (!m.equals(s.id) && !this.blockedEither(m, s.id) && !this.keepMissed(m, id, f)) {
                    RelayCore.Session o = this.online.get(m);
                    if (o != null) {
                        o.send((byte)97, f);
                    }
                }
            }
        }
    }

    synchronized Map<UUID, Long> held() {
        Map<UUID, Long> out = new HashMap<>();
        long now = System.currentTimeMillis();

        for (Entry<UUID, Away> e : this.away.entrySet()) {
            out.put(e.getKey(), Math.max(0L, (e.getValue().until - now) / 1000L));
        }

        return out;
    }

    private boolean hasPlaces(UUID id) {
        for (RelaySocial.Call c : this.calls.values()) {
            if (c.participants.contains(id) || c.invited.contains(id)) {
                return true;
            }
        }

        for (Room r : this.rooms.values()) {
            if (r.members.contains(id) || r.invited.contains(id)) {
                return true;
            }
        }

        return false;
    }

    private int letGo(UUID id, Away a) {
        boolean all = a == null || !this.online.containsKey(id);
        this.lettingGo = a != null;
        int n = 0;

        for (RelaySocial.Call c : List.copyOf(this.calls.values())) {
            if (c.participants.contains(id)) {
                if (all || !a.claimedCalls.contains(c.id)) {
                    this.leave(id, c.id);
                    n++;
                }
            } else if (all && c.invited.contains(id)) {
                this.decline(id, c.id);
            }
        }

        for (Room r : List.copyOf(this.rooms.values())) {
            if (r.members.contains(id)) {
                if (all || !a.claimedRooms.contains(r.id)) {
                    this.battleLeave(id, r.id);
                    n++;
                }
            } else if (all) {
                r.invited.remove(id);
            }
        }

        this.lettingGo = false;
        return n;
    }

    private synchronized boolean keepMissed(UUID who, long room, byte[] frame) {
        Away a = this.away.get(who);
        if (a != null && !a.claimedRooms.contains(room)) {
            if (a.missed.size() < 300 && a.missedBytes + frame.length <= 524288) {
                a.missed.add(new Missed(room, frame));
                a.missedBytes += frame.length;
            }

            return true;
        } else {
            return false;
        }
    }

    private void sendMissed(RelayCore.Session s, Away a, long room) {
        if (a != null) {
            Iterator<Missed> it = a.missed.iterator();

            while (it.hasNext()) {
                Missed m = it.next();
                if (m.room() == room) {
                    s.send((byte)97, m.frame());
                    a.missedBytes = a.missedBytes - m.frame().length;
                    it.remove();
                }
            }
        }
    }

    private void hold(UUID id, long until) {
        Away a = this.away.computeIfAbsent(id, k -> new Away());
        a.until = Math.max(a.until, until);
        a.claimedCalls.clear();
        a.claimedRooms.clear();
    }

    void resumeLogin(RelayCore.Session s) {
        synchronized (this) {
            Away a = this.away.get(s.id);
            if (a == null) {
                if (!this.hasPlaces(s.id)) {
                    return;
                }

                a = new Away();
                a.until = Long.MAX_VALUE;
                this.away.put(s.id, a);
            }

            a.until = Math.min(a.until, System.currentTimeMillis() + 15000L);
        }
    }

    @Override
    void everySecond() {
        if (!this.stopping) {
            long now = System.currentTimeMillis();

            for (RelayCore.Session s : this.online.values()) {
                s.look();
            }

            synchronized (this) {
                for (UUID id : List.copyOf(this.away.keySet())) {
                    Away a = this.away.get(id);
                    if (a != null && now >= a.until) {
                        this.away.remove(id);
                        boolean back = this.online.containsKey(id);
                        int n = this.letGo(id, a);
                        String name = this.idToName.getOrDefault(id, "?");
                        if (!back) {
                            log(name + " didn't reconnect in time; let go of their calls and game rooms");
                        } else if (n > 0) {
                            log(
                                name
                                    + " is back but didn't take back "
                                    + n
                                    + " call"
                                    + (n == 1 ? "" : "s")
                                    + "/game room"
                                    + (n == 1 ? "" : "s")
                                    + " (older phone mod?); let go of them"
                            );
                        }
                    }
                }
            }
        }
    }

    void heldCommand() {
        synchronized (this) {
            if (this.away.isEmpty()) {
                log(
                    "Nobody is reconnecting right now ("
                        + this.rooms.size()
                        + " game room"
                        + (this.rooms.size() == 1 ? "" : "s")
                        + ", "
                        + this.calls.size()
                        + " call"
                        + (this.calls.size() == 1 ? "" : "s")
                        + " running)"
                );
            } else {
                long now = System.currentTimeMillis();

                for (Entry<UUID, Away> e : this.away.entrySet()) {
                    UUID id = e.getKey();
                    int c = 0;
                    int r = 0;

                    for (RelaySocial.Call x : this.calls.values()) {
                        if (x.participants.contains(id)) {
                            c++;
                        }
                    }

                    for (Room x : this.rooms.values()) {
                        if (x.members.contains(id)) {
                            r++;
                        }
                    }

                    log(
                        "  "
                            + this.idToName.getOrDefault(id, id.toString())
                            + (this.online.containsKey(id) ? " (back, claiming)" : " (away)")
                            + ": "
                            + c
                            + " call(s), "
                            + r
                            + " game room(s), "
                            + e.getValue().missed.size()
                            + " move(s) waiting, "
                            + Math.max(0L, (e.getValue().until - now) / 1000L)
                            + " s left"
                    );
                }
            }
        }
    }

    private Path sessionsFile() {
        return this.dataFile.toAbsolutePath().resolveSibling("phonelink-sessions.dat");
    }

    private static void writeIds(DataOutputStream out, Set<UUID> ids) throws IOException {
        out.writeInt(ids.size());

        for (UUID u : ids) {
            out.writeLong(u.getMostSignificantBits());
            out.writeLong(u.getLeastSignificantBits());
        }
    }

    private static UUID readUuid(DataInputStream in) throws IOException {
        return new UUID(in.readLong(), in.readLong());
    }

    private static LinkedHashSet<UUID> readIds(DataInputStream in, int max) throws IOException {
        int n = in.readInt();
        if (n >= 0 && n <= max) {
            LinkedHashSet<UUID> out = new LinkedHashSet<>();

            for (int i = 0; i < n; i++) {
                out.add(readUuid(in));
            }

            return out;
        } else {
            throw new IOException("bad count " + n);
        }
    }

    @Override
    void saveSessions() {
        Path f = this.sessionsFile();
        synchronized (this) {
            try {
                if (this.rooms.isEmpty() && this.calls.isEmpty()) {
                    Files.deleteIfExists(f);
                    return;
                }

                Path tmp = f.resolveSibling(f.getFileName() + ".tmp");

                try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
                    out.writeInt(1347179265);
                    out.writeLong(System.currentTimeMillis());
                    out.writeInt(this.rooms.size());

                    for (Room r : this.rooms.values()) {
                        out.writeLong(r.id);
                        out.writeUTF(r.game);
                        out.writeLong(r.host.getMostSignificantBits());
                        out.writeLong(r.host.getLeastSignificantBits());
                        out.writeBoolean(r.started);
                        writeIds(out, r.members);
                        writeIds(out, r.invited);
                    }

                    out.writeInt(this.calls.size());

                    for (RelaySocial.Call c : this.calls.values()) {
                        out.writeLong(c.id);
                        out.writeBoolean(c.group != null);
                        if (c.group != null) {
                            out.writeLong(c.group.getMostSignificantBits());
                            out.writeLong(c.group.getLeastSignificantBits());
                        }

                        out.writeBoolean(c.video);
                        out.writeBoolean(c.everJoined);
                        writeIds(out, c.participants);
                        writeIds(out, c.invited);
                    }
                }

                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
                log(
                    "Kept "
                        + this.rooms.size()
                        + " game room"
                        + (this.rooms.size() == 1 ? "" : "s")
                        + " and "
                        + this.calls.size()
                        + " call"
                        + (this.calls.size() == 1 ? "" : "s")
                        + " in "
                        + f.getFileName()
                        + " for the restart"
                );
            } catch (IOException e) {
                log("Couldn't save " + f + ": " + e);
            }
        }
    }

    @Override
    void restoreSessions() {
        Path f = this.sessionsFile();
        if (Files.exists(f)) {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(f)))) {
                if (in.readInt() != 1347179265) {
                    throw new IOException("not a sessions file");
                }

                long age = System.currentTimeMillis() - in.readLong();
                if (age >= 0L && age <= 120000L) {
                    long until = System.currentTimeMillis() + 100000L;
                    int nr = 0;
                    int nc = 0;
                    synchronized (this) {
                        int n = in.readInt();
                        if (n < 0 || n > 100000) {
                            throw new IOException("bad room count " + n);
                        }

                        for (int i = 0; i < n; i++) {
                            long id = in.readLong();
                            String game = in.readUTF().replaceAll("[^A-Za-z0-9_]", "");
                            UUID host = readUuid(in);
                            boolean started = in.readBoolean();
                            LinkedHashSet<UUID> members = readIds(in, 8);
                            LinkedHashSet<UUID> invited = readIds(in, 16);
                            if (id != 0L && !game.isEmpty() && game.length() <= 16 && !members.isEmpty() && !this.rooms.containsKey(id)) {
                                Room r = new Room(id, game, members.contains(host) ? host : members.iterator().next());
                                r.started = started;
                                r.members.addAll(members);
                                r.invited.addAll(invited);
                                this.rooms.put(id, r);

                                for (UUID m : members) {
                                    this.hold(m, until);
                                }

                                nr++;
                            }
                        }

                        n = in.readInt();
                        if (n < 0 || n > 100000) {
                            throw new IOException("bad call count " + n);
                        }

                        for (int i = 0; i < n; i++) {
                            long id = in.readLong();
                            UUID group = in.readBoolean() ? readUuid(in) : null;
                            boolean video = in.readBoolean();
                            boolean everJoined = in.readBoolean();
                            LinkedHashSet<UUID> participants = readIds(in, 8);
                            LinkedHashSet<UUID> invited = readIds(in, 24);
                            RelayCore.Group g = group == null ? null : this.groups.get(group);
                            if (group == null || g != null) {
                                if (g != null) {
                                    participants.retainAll(g.members);
                                }

                                if (!participants.isEmpty() && !this.calls.containsKey(id) && (group != null || everJoined && participants.size() >= 2)) {
                                    RelaySocial.Call c = new RelaySocial.Call(id, group, video);
                                    c.participants.addAll(participants);
                                    c.everJoined = everJoined;
                                    this.calls.put(id, c);

                                    for (UUID p : participants) {
                                        this.hold(p, until);
                                    }

                                    nc++;
                                }
                            }
                        }
                    }

                    log(
                        "Brought back "
                            + nr
                            + " game room"
                            + (nr == 1 ? "" : "s")
                            + " and "
                            + nc
                            + " call"
                            + (nc == 1 ? "" : "s")
                            + " from before the restart; their players have 100 s to reconnect"
                    );
                    return;
                }

                log("Not bringing back the calls and game rooms in " + f.getFileName() + ": they're from " + Math.max(0L, age / 1000L) + " s ago");
            } catch (IOException e) {
                log("Couldn't read " + f + ": " + e);
                return;
            } finally {
                try {
                    Files.deleteIfExists(f);
                } catch (IOException ignored) {
                }
            }
        }
    }

    // PhoneLink's release key, or release-key.txt from the updates folder or this jar
    private boolean signed(String mc, String version, byte[] sha, byte[] signature) {
        if (Proto.Secure.verifyRelease(Proto.Secure.unhex(Proto.RELEASE_KEY), mc, version, sha, signature)) {
            return true;
        }

        String own = this.ownKey();
        return !own.isEmpty() && Proto.Secure.verifyRelease(Proto.Secure.unhex(own), mc, version, sha, signature);
    }

    private String ownKey() {
        String key = "";

        try {
            Path file = this.updatesDir.resolve("release-key.txt");
            if (Files.isRegularFile(file) && Files.size(file) < 1024L) {
                key = Files.readString(file).strip();
            } else {
                try (java.io.InputStream in = RelayActivities.class.getResourceAsStream("/the-phone-mod-release-key.txt")) {
                    key = in == null ? "" : new String(in.readNBytes(1024), java.nio.charset.StandardCharsets.UTF_8).strip();
                }
            }
        } catch (IOException e) {
            log("Couldn't read the release key: " + e);
        }

        return key.matches("[0-9a-f]{88}") ? key : "";
    }

    @Override
    List<RelayCore.Release> releases() {
        List<RelayCore.Release> out = new ArrayList<>();
        if (!Files.isDirectory(this.updatesDir)) {
            return out;
        }

        try (Stream<Path> files = Files.list(this.updatesDir)) {
            for (Path p : (Iterable<Path>)files::iterator) {
                Matcher m = RELEASE_NAME.matcher(p.getFileName().toString());
                if (m.matches() && Proto.validVersion(m.group(1))) {
                    Path sig = p.resolveSibling(p.getFileName() + ".sig");
                    if (Files.isRegularFile(sig)) {
                        try {
                            long size = Files.size(p);
                            long mtime = Files.getLastModifiedTime(p).toMillis() ^ Files.getLastModifiedTime(sig).toMillis();
                            if (size != 0L && size <= 67108864L) {
                                RelayCore.Release cached = this.releaseCache.get(p);
                                if (cached == null
                                    || cached.size() != size
                                    || cached.jar().toFile().lastModified() == 0L
                                    || !Long.valueOf(mtime).equals(this.releaseMtimes.get(p))) {
                                    if (Long.valueOf(mtime).equals(this.rejectedMtimes.get(p))) {
                                        continue;
                                    }

                                    byte[] signature = Files.readAllBytes(sig);
                                    byte[] sha = Proto.Secure.sha256(Files.readAllBytes(p));
                                    if (signature.length != 64
                                        || !this.signed(channel(m), m.group(1), sha, signature)) {
                                        this.rejectedMtimes.put(p, mtime);
                                        this.releaseCache.remove(p);
                                        log(
                                            "Not offering "
                                                + p.getFileName()
                                                + ": its .sig doesn't match (still copying, or signed with a key other than the release key)"
                                        );
                                        continue;
                                    }

                                    cached = new RelayCore.Release(m.group(1), channel(m), p, size, sha, signature);
                                    this.releaseCache.put(p, cached);
                                    this.releaseMtimes.put(p, mtime);
                                }

                                out.add(cached);
                            }
                        } catch (IOException ignored) {
                        }
                    }
                }
            }
        } catch (IOException ignored) {
        }

        return out;
    }

    @Override
    void watchUpdates() {
        List<RelayCore.Release> now = this.releases();
        Set<String> names = new HashSet<>();

        for (RelayCore.Release r : now) {
            names.add(r.version() + "+" + r.mc());
        }

        Set<String> before = this.knownReleases;
        this.knownReleases = names;
        if (before != null) {
            Set<String> mcs = new HashSet<>();

            for (RelayCore.Release r : now) {
                if (!before.contains(r.version() + "+" + r.mc())) {
                    log("New update in " + this.updatesDir.getFileName() + ": " + r.version() + "+" + r.mc() + " (signature checked)");
                    mcs.add(r.mc());
                }
            }

            if (!mcs.isEmpty()) {
                int told = 0;

                for (RelayCore.Session s : this.online.values()) {
                    String have = s.modVersion;
                    String mc = s.mcVersion;
                    if (have != null && mc != null && mcs.contains(mc)) {
                        RelayCore.Release r = this.newest(mc);
                        if (r != null && Proto.validVersion(have) && Proto.compareVersions(r.version(), have) > 0) {
                            this.updateCheck(s, have, mc);
                            told++;
                        }
                    }
                }

                if (told > 0) {
                    log("Offered it to " + told + " phone" + (told == 1 ? "" : "s") + " online now");
                }
            }
        }
    }

    private RelayCore.Release newest(String mc) {
        RelayCore.Release best = null;

        for (RelayCore.Release r : this.releases()) {
            if (r.mc().equals(mc) && (best == null || Proto.compareVersions(r.version(), best.version()) > 0)) {
                best = r;
            }
        }

        return best;
    }

    @Override
    void updateCheck(RelayCore.Session s, String have, String mc) {
        s.modVersion = have;
        s.mcVersion = mc;
        RelayCore.Release r = this.newest(mc);
        if (r != null && Proto.validVersion(have) && Proto.compareVersions(r.version(), have) > 0) {
            s.send((byte)88, Proto.w().s(r.version()).s(r.mc()).l(r.size()).b(r.sha256()).b(r.signature()).done());
        } else {
            s.send((byte)88, Proto.w().s("").s(mc).l(0L).b(new byte[0]).b(new byte[0]).done());
        }
    }

    @Override
    void updateGet(RelayCore.Session s, String version, String mc) {
        RelayCore.Release r = null;

        for (RelayCore.Release x : this.releases()) {
            if (x.version().equals(version) && x.mc().equals(mc)) {
                r = x;
            }
        }

        if (r == null) {
            s.send((byte)90, Proto.w().z(false).s("That update isn't offered any more").done());
        } else if (!s.downloading) {
            if (this.downloads.incrementAndGet() > 8) {
                this.downloads.decrementAndGet();
                s.send((byte)90, Proto.w().z(false).s("The relay is busy sending updates. It will try again later.").done());
            } else {
                s.downloading = true;
                RelayCore.Release rel = r;
                RelayCore.spawn("relay-update", () -> {
                    try {
                        byte[] jar = Files.readAllBytes(rel.jar());
                        if (!Arrays.equals(Proto.Secure.sha256(jar), rel.sha256())) {
                            s.send((byte)90, Proto.w().z(false).s("The update changed on the relay; try again").done());
                        } else {
                            for (int off = 0; off < jar.length; off += 65536) {
                                while (!s.closed && (s.outboxBytes.get() > 1048576L || s.outbox.size() > 100)) {
                                    Thread.sleep(20L);
                                }

                                if (s.closed) {
                                    return;
                                }

                                s.send((byte)89, Proto.w().b(Arrays.copyOfRange(jar, off, Math.min(jar.length, off + 65536))).done());
                            }

                            s.send((byte)90, Proto.w().z(true).s("").done());
                            log("Sent update " + rel.version() + "+" + rel.mc() + " to " + (s.name != null ? s.name : s.socket.getInetAddress().getHostAddress()));
                        }
                    } catch (Exception e) {
                        s.send((byte)90, Proto.w().z(false).s("The relay couldn't read the update").done());
                    } finally {
                        s.downloading = false;
                        this.downloads.decrementAndGet();
                    }
                });
            }
        }
    }

    static void newReleaseKey(Path file) throws IOException {
        if (Files.exists(file)) {
            System.err.println(file + " already exists; not overwriting it.");
            System.exit(1);
        }

        try {
            KeyPair kp = Proto.Secure.newIdentity();
            writeKeyPair(file, kp);
            System.out.println("Wrote " + file + ". Keep it secret and back it up.");
            System.out.println("Public key (put this in release-key.txt and build the mod again): " + Proto.Secure.hex(kp.getPublic().getEncoded()));
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    static void signReleases(Path keyFile, String[] jars) throws IOException {
        KeyPair kp = readKeyPair(keyFile);

        for (String j : jars) {
            Path jar = Path.of(j);
            Matcher m = RELEASE_NAME.matcher(jar.getFileName().toString());
            if (m.matches() && Proto.validVersion(m.group(1))) {
                try {
                    byte[] sig = Proto.Secure.signRelease(kp.getPrivate(), channel(m), m.group(1), Proto.Secure.sha256(Files.readAllBytes(jar)));
                    Files.write(jar.resolveSibling(jar.getFileName() + ".sig"), sig);
                    System.out.println("Signed " + jar.getFileName());
                } catch (GeneralSecurityException e) {
                    throw new IOException(e);
                }
            } else {
                System.err.println("Skipping " + jar + ": the name must look like the-phone-mod-1.0.1+26.3.jar");
            }
        }
    }

    private boolean busy(UUID id) {
        for (RelaySocial.Call c : this.calls.values()) {
            if (c.participants.contains(id)) {
                return true;
            }
        }

        return false;
    }

    private byte[] participantsFrame(RelaySocial.Call c, UUID exclude) {
        List<UUID> others = new ArrayList<>();

        for (UUID p : c.participants) {
            if (!p.equals(exclude)) {
                others.add(p);
            }
        }

        Proto.Writer w = Proto.w().l(c.id).i(others.size());

        for (UUID p : others) {
            w.u(p).s(this.idToName.getOrDefault(p, "?"));
        }

        return w.done();
    }

    private void broadcastParticipants(RelaySocial.Call c) {
        for (UUID p : c.participants) {
            this.sendTo(p, (byte)71, this.participantsFrame(c, p));
        }
    }

    private void broadcastGroupCallState(UUID gid, long callId, boolean video) {
        RelayCore.Group g = this.groups.get(gid);
        if (g != null) {
            byte[] f = Proto.w().u(gid).l(callId).z(video).done();

            for (UUID m : g.members) {
                this.sendTo(m, (byte)81, f);
            }
        }
    }

    void invite(RelayCore.Session s, long callId, UUID to, boolean video) {
        synchronized (this) {
            RelayCore.Session o = this.online.get(to);
            boolean friends = this.mutual(s.id, to);
            boolean hidden = !friends || o != null && o.presence == 3;
            boolean reachable = o != null && (friends || o.presence != 3) && !this.busy(to);
            String reason = null;
            if (to.equals(s.id)) {
                reason = "you can't call yourself";
            } else if (!this.idToName.containsKey(to) || this.blockedEither(to, s.id)) {
                reason = "unavailable";
            } else if (!this.allows(to, s.id)) {
                reason = "unavailable - they only take calls from their contacts";
            } else if (this.busy(s.id)) {
                reason = "busy";
            } else if (this.calls.containsKey(callId)) {
                reason = "failed";
            } else if (!reachable && !hidden) {
                reason = o == null ? "unavailable" : "busy";
            }

            if (reason != null) {
                s.send((byte)72, Proto.w().l(callId).s(reason).done());
            } else {
                RelaySocial.Call c = new RelaySocial.Call(callId, null, video);
                c.participants.add(s.id);
                this.calls.put(callId, c);
                if (reachable) {
                    c.invited.add(to);
                    o.send((byte)70, Proto.w().l(callId).u(s.id).s(s.name).z(video).done());
                }
            }
        }
    }

    void groupCall(RelayCore.Session s, long callId, UUID gid, boolean video) {
        synchronized (this) {
            RelayCore.Group g = this.groups.get(gid);
            if (g != null && g.members.contains(s.id)) {
                for (RelaySocial.Call existing : this.calls.values()) {
                    if (gid.equals(existing.group)) {
                        s.send((byte)72, Proto.w().l(callId).s("already running - tap Join").done());
                        s.send((byte)81, Proto.w().u(gid).l(existing.id).z(existing.video).done());
                        return;
                    }
                }

                if (!this.busy(s.id) && !this.calls.containsKey(callId)) {
                    RelaySocial.Call c = new RelaySocial.Call(callId, gid, video);
                    c.participants.add(s.id);
                    byte[] ring = Proto.w().l(callId).u(gid).u(s.id).s(s.name).z(video).done();

                    for (UUID m : g.members) {
                        if (!m.equals(s.id) && this.online.get(m) != null && !this.busy(m) && !this.blockedEither(m, s.id)) {
                            c.invited.add(m);
                            this.sendTo(m, (byte)80, ring);
                        }
                    }

                    if (c.invited.isEmpty()) {
                        s.send((byte)72, Proto.w().l(callId).s("nobody else in the group is online").done());
                    } else {
                        this.calls.put(callId, c);
                        this.broadcastGroupCallState(gid, callId, video);
                    }
                } else {
                    s.send((byte)72, Proto.w().l(callId).s("busy").done());
                }
            }
        }
    }

    void join(RelayCore.Session s, long callId) {
        synchronized (this) {
            RelaySocial.Call c = this.calls.get(callId);
            if (c == null) {
                s.send((byte)72, Proto.w().l(callId).s("is over").done());
            } else if (c.participants.contains(s.id)) {
                Away a = this.away.get(s.id);
                if (a != null) {
                    a.claimedCalls.add(callId);
                }

                this.tellOthers(c, s.id, 2);

                s.send((byte)71, this.participantsFrame(c, s.id));
            } else {
                RelayCore.Group g = c.group == null ? null : this.groups.get(c.group);
                boolean allowed = c.invited.contains(s.id) || g != null && g.members.contains(s.id);
                if (allowed && !this.busy(s.id)) {
                    if (c.participants.size() >= 8) {
                        s.send((byte)72, Proto.w().l(callId).s("is full").done());
                    } else if (this.blockedWithAny(s.id, c.participants)) {
                        c.invited.remove(s.id);
                        s.send((byte)72, Proto.w().l(callId).s("can't be joined: you've blocked someone in it, or they've blocked you").done());
                    } else {
                        c.invited.remove(s.id);
                        c.participants.add(s.id);
                        if (c.participants.size() >= 2) {
                            c.everJoined = true;
                        }

                        this.broadcastParticipants(c);
                    }
                }
            }
        }
    }

    void decline(UUID who, long callId) {
        synchronized (this) {
            RelaySocial.Call c = this.calls.get(callId);
            if (c != null && c.invited.remove(who)) {
                if (c.group == null && !c.everJoined && !c.participants.isEmpty()) {
                    UUID caller = c.participants.iterator().next();
                    RelayCore.Session me = this.online.get(who);
                    if (!this.mutual(caller, who) || me != null && me.presence == 3) {
                        return;
                    }
                }

                this.checkCall(c);
            }
        }
    }

    @Override
    void dropFromCall(UUID who, long callId) {
        synchronized (this) {
            RelaySocial.Call c = this.calls.get(callId);
            if (c != null && (c.participants.contains(who) || c.invited.contains(who))) {
                this.sendTo(who, (byte)72, Proto.w().l(callId).s("ended").done());
                if (c.participants.contains(who)) {
                    this.leave(who, callId);
                } else if (c.invited.remove(who)) {
                    this.checkCall(c);
                }
            }
        }
    }

    @Override
    void leave(UUID who, long callId) {
        synchronized (this) {
            RelaySocial.Call c = this.calls.get(callId);
            if (c != null) {
                c.invited.remove(who);
                if (c.participants.remove(who)) {
                    this.broadcastParticipants(c);
                    this.checkCall(c);
                }
            }
        }
    }

    private void checkCall(RelaySocial.Call c) {
        String reason = null;
        if (c.participants.isEmpty()) {
            reason = "ended";
        } else if (c.participants.size() == 1) {
            if (c.everJoined) {
                reason = c.group == null ? (this.lettingGo ? "lost the connection" : "ended") : "everyone left";
            } else if (c.invited.isEmpty()) {
                reason = c.group == null ? "declined" : "nobody answered";
            }
        }

        if (reason != null) {
            this.calls.remove(c.id);
            byte[] ended = Proto.w().l(c.id).s(reason).done();

            for (UUID p : c.participants) {
                this.sendTo(p, (byte)72, ended);
            }

            for (UUID p : c.invited) {
                this.sendTo(p, (byte)72, ended);
            }

            if (c.group != null) {
                this.broadcastGroupCallState(c.group, 0L, false);
            }
        }
    }

    void media(RelayCore.Session s, byte type, long callId, byte[] data) {
        if (data.length <= (type == 8 ? 1500 : (type == 63 ? 8000 : 524288))) {
            if (s.mediaBytes.take(data.length)) {
                List<UUID> targets;
                synchronized (this) {
                    RelaySocial.Call c = this.calls.get(callId);
                    if (c == null || !c.participants.contains(s.id) || c.participants.size() < 2) {
                        return;
                    }

                    if (type == 9 && !c.video) {
                        return;
                    }

                    targets = new ArrayList<>();

                    for (UUID t : c.participants) {
                        if (!t.equals(s.id) && !this.blockedEither(t, s.id)) {
                            targets.add(t);
                        }
                    }
                }

                byte[] out = Proto.w().l(callId).u(s.id).b(data).done();
                byte outType = (byte)(type == 8 ? 73 : (type == 63 ? 123 : 74));

                for (UUID t : targets) {
                    this.sendTo(t, outType, out);
                }

                if (type == 9) {
                    this.pace(s, callId, targets);
                }
            }
        }
    }

    // type: 0 share of your video that arrives, 1 someone dropped, 2 they reconnected, 3 delay in ms
    private static final byte CALL_LINK = -81;
    private boolean lettingGo;

    private static boolean knowsLink(RelayCore.Session s) {
        return s != null && s.mcVersion != null && s.mcVersion.contains("thephonemod") && s.modVersion != null && Proto.compareVersions(s.modVersion, "1.1.1") >= 0;
    }

    private void tellOthers(RelaySocial.Call c, UUID who, int kind) {
        byte[] f = Proto.w().l(c.id).i(kind).u(who).i(0).done();

        for (UUID p : c.participants) {
            RelayCore.Session o = p.equals(who) ? null : this.online.get(p);
            if (knowsLink(o)) {
                o.send(CALL_LINK, f);
            }
        }
    }

    private void pace(RelayCore.Session s, long callId, List<UUID> targets) {
        long now = System.currentTimeMillis();
        if (now - s.pacedAt >= 1000L && knowsLink(s)) {
            s.pacedAt = now;
            float worst = 1.0F;
            UUID who = null;
            int late = 0;
            UUID slow = null;

            for (UUID t : targets) {
                RelayCore.Session o = this.online.get(t);
                if (o != null && o.videoPart < worst) {
                    worst = o.videoPart;
                    who = t;
                }

                if (o != null && now - o.lateAt < 3000L && o.late > late) {
                    late = o.late;
                    slow = t;
                }
            }

            if (who != null && worst < 0.9F) {
                s.send(CALL_LINK, Proto.w().l(callId).i(0).u(who).i(Math.round(worst * 100.0F)).done());
            }

            if (slow != null && late > 100) {
                s.send(CALL_LINK, Proto.w().l(callId).i(3).u(slow).i(late).done());
            }
        }
    }

    @Override
    void onDisconnect(RelayCore.Session s) {
        if (s.id != null) {
            if (this.online.remove(s.id, s)) {
                if (!this.stopping) {
                    boolean kept;
                    synchronized (this) {
                        kept = !s.closing && this.hasPlaces(s.id);
                        if (kept) {
                            this.hold(s.id, System.currentTimeMillis() + 75000L);

                            for (RelaySocial.Call c : this.calls.values()) {
                                if (c.participants.contains(s.id)) {
                                    this.tellOthers(c, s.id, 1);
                                }
                            }
                        } else {
                            this.away.remove(s.id);
                            this.letGo(s.id, null);
                        }
                    }

                    s.worldKey = null;
                    this.lookGone(s);
                    this.forgetLooksTo(s.id);
                    log(s.name + " disconnected" + (kept ? " (keeping their calls and game rooms for 75 s)" : ""));
                    this.broadcastPresence(s.id, s.name, false, "", 0);
                }
            }
        }
    }

    private List<RelayCore.Session> sameWorld(RelayCore.Session s, byte[] key) {
        List<RelayCore.Session> out = new ArrayList<>();
        if (key != null && s.id != null) {
            for (RelayCore.Session o : this.online.values()) {
                if (o != s && o.id != null && !o.id.equals(s.id) && Arrays.equals(key, o.worldKey) && !this.hasBlocked(s.id, o.id) && !this.hasBlocked(o.id, s.id)) {
                    out.add(o);
                }
            }

            return out;
        } else {
            return out;
        }
    }

    void setWorld(RelayCore.Session s, byte[] key) {
        byte[] old = s.worldKey;
        if (!Arrays.equals(old, key)) {
            this.lookGone(s);
            if (old != null) {
                this.forgetLooksTo(s.id);
            }

            s.worldKey = key;
            if (key != null) {
                for (RelayCore.Session o : this.sameWorld(s, key)) {
                    byte[] l = o.look;
                    if (l != null) {
                        o.lookSentTo.add(s.id);
                        s.send((byte)-73, Proto.w().u(o.id).b(l).done());
                    }
                }

                this.sendLook(s, key);
            }
        }
    }

    void sendLook(RelayCore.Session s, byte[] key) {
        if (key != null && s.id != null) {
            byte[] l = s.look;
            if (l == null) {
                this.lookGone(s);
            } else {
                byte[] out = Proto.w().u(s.id).b(l).done();

                for (RelayCore.Session o : this.sameWorld(s, key)) {
                    s.lookSentTo.add(o.id);
                    o.send((byte)-73, out);
                }
            }
        }
    }

    private void lookGone(RelayCore.Session s) {
        if (s.id != null && !s.lookSentTo.isEmpty()) {
            byte[] out = Proto.w().u(s.id).b(new byte[0]).done();

            for (UUID o : List.copyOf(s.lookSentTo)) {
                s.lookSentTo.remove(o);
                this.sendTo(o, (byte)-73, out);
            }
        }
    }

    private void forgetLooksTo(UUID who) {
        for (RelayCore.Session o : this.online.values()) {
            o.lookSentTo.remove(who);
        }
    }

    @Override
    void onBlocked(UUID a, UUID b) {
        super.onBlocked(a, b);
        RelayCore.Session sa = this.online.get(a);
        RelayCore.Session sb = this.online.get(b);
        if (sa != null && sa.lookSentTo.remove(b)) {
            this.sendTo(b, (byte)-73, Proto.w().u(a).b(new byte[0]).done());
        }

        if (sb != null && sb.lookSentTo.remove(a)) {
            this.sendTo(a, (byte)-73, Proto.w().u(b).b(new byte[0]).done());
        }

        for (Room r : List.copyOf(this.rooms.values())) {
            boolean aIn = r.members.contains(a);
            boolean bIn = r.members.contains(b);
            if (aIn && bIn) {
                this.battleLeave(b, r.id);
            } else if (aIn) {
                r.invited.remove(b);
            } else if (bIn) {
                r.invited.remove(a);
            }
        }
    }

    void announcePresence(RelayCore.Session s) {
        this.moving.arrived(s, knowsLink(s));
        boolean visible = s.presence != 3;
        this.broadcastPresence(s.id, s.name, visible, visible ? s.status : "", visible ? s.presence : 0);
    }

    void broadcastPresence(UUID id, String name, boolean isOnline, String status, int presence) {
        byte[] p = Proto.w().u(id).s(name).z(isOnline).s(status).i(presence).done();
        List<UUID> friends = new ArrayList<>();
        synchronized (this) {
            for (UUID other : this.added.getOrDefault(id, Set.of())) {
                if (this.hasAdded(other, id)) {
                    friends.add(other);
                }
            }
        }

        for (UUID f : friends) {
            this.sendTo(f, (byte)75, p);
        }
    }

    private static final class Away {
        long until;
        final Set<Long> claimedCalls = new HashSet<>();
        final Set<Long> claimedRooms = new HashSet<>();
        final List<Missed> missed = new ArrayList<>();
        int missedBytes;
    }

    private record Missed(long room, byte[] frame) {
    }

    static final class Room {
        final long id;
        final String game;
        UUID host;
        boolean started;
        final LinkedHashSet<UUID> members = new LinkedHashSet<>();
        final Set<UUID> invited = new HashSet<>();

        Room(long id, String game, UUID host) {
            this.id = id;
            this.game = game;
            this.host = host;
        }
    }
}
