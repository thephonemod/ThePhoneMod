package dev.thephonemod.relay;

import dev.thephonemod.proto.Proto;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.jcodec.api.awt.AWTSequenceEncoder;

// Imports players from PixelPhone's relay (see OLD) and from phones that used another relay before
final class Moving {
    static final byte BRING = -21;
    // To a phone: 1 come in (with what PixelPhone kept for you), 2 what came along
    static final byte WELCOME = -82;
    static final String OLD = "old-phones.txt";
    private static final byte[] OLD_ISSUER = Proto.Secure.unhex(Proto.COSMETICS_KEY);
    private static final int MOST_CONTACTS = 1000;
    private static final int MOST_GROUPS = 100;
    private static final int MOST_MEMBERS = 16;
    private final RelayCore relay;
    private final Map<UUID, Map<UUID, String>> waiting = new HashMap<>();
    // Who each member listed for a moved group. Only listed players can rejoin.
    private final Map<UUID, Map<UUID, Set<UUID>>> claims = new HashMap<>();
    private final Map<UUID, String[]> phones = new HashMap<>();

    Moving(RelayCore relay) {
        this.relay = relay;
    }

    private Path file(String name) {
        return this.relay.dataFile.toAbsolutePath().resolveSibling(name);
    }

    private static String b64(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String text(String b64) {
        return new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
    }

    void load() {
        synchronized (this.relay) {
            Path f = this.file("phonelink-moving.txt");

            try {
                if (Files.exists(f)) {
                    for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                        this.read(line.split("\t", -1));
                    }
                }
            } catch (IOException e) {
                RelayCore.log("Couldn't read " + f.getFileName() + ": " + e);
            }

            Path old = this.file(OLD);
            if (Files.exists(old)) {
                try {
                    this.bringOld(Files.readAllLines(old, StandardCharsets.UTF_8));
                    this.save();
                    Files.move(old, this.file("old-phones-done.txt"), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException | RuntimeException e) {
                    RelayCore.log("Couldn't bring the old phones over from " + OLD + ": " + e);
                }
            }
        }
    }

    private void read(String[] p) {
        try {
            switch (p[0]) {
                case "wait" -> this.waiting.computeIfAbsent(UUID.fromString(p[1]), k -> new LinkedHashMap<>()).put(UUID.fromString(p[2]), p[3]);
                case "claim" -> this.claims.computeIfAbsent(UUID.fromString(p[1]), k -> new HashMap<>()).put(UUID.fromString(p[2]), ids(p[3]));
                case "phone" -> this.phones.put(UUID.fromString(p[1]), new String[]{p[2], p[3], p[4]});
                default -> {
                }
            }
        } catch (RuntimeException e) {
            RelayCore.log("Skipped a bad line about people moving in");
        }
    }

    private static Set<UUID> ids(String list) {
        Set<UUID> out = new LinkedHashSet<>();

        for (String s : list.split(",")) {
            if (!s.isBlank()) {
                out.add(UUID.fromString(s.strip()));
            }
        }

        return out;
    }

    private static String list(Set<UUID> ids) {
        StringBuilder b = new StringBuilder();

        for (UUID u : ids) {
            b.append(b.length() == 0 ? "" : ",").append(u);
        }

        return b.toString();
    }

    private void save() {
        StringBuilder b = new StringBuilder();
        this.waiting.forEach((who, others) -> others.forEach((o, n) -> b.append("wait\t").append(who).append('\t').append(o).append('\t').append(n).append('\n')));
        this.claims.forEach((g, by) -> by.forEach((who, m) -> b.append("claim\t").append(g).append('\t').append(who).append('\t').append(list(m)).append('\n')));
        this.phones.forEach((who, p) -> b.append("phone\t").append(who).append('\t').append(String.join("\t", p)).append('\n'));
        Path f = this.file("phonelink-moving.txt");
        Path tmp = this.file("phonelink-moving.txt.tmp");

        try {
            Files.writeString(tmp, b.toString(), StandardCharsets.UTF_8);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            RelayCore.log("Couldn't save " + f.getFileName() + ": " + e);
        }
    }

    private void bringOld(List<String> lines) {
        int people = 0;
        int contacts = 0;
        int blocks = 0;
        int groups = 0;
        Map<Long, List<String[]>> comments = new LinkedHashMap<>();
        List<String[]> posts = new ArrayList<>();

        for (String line : lines) {
            String[] p = line.split("\t", -1);

            try {
                switch (p[0]) {
                    case "name" -> {
                        UUID id = UUID.fromString(p[1]);
                        if (goodName(p[2]) && this.relay.idToName.putIfAbsent(id, p[2]) == null) {
                            this.relay.nameToId.putIfAbsent(p[2].toLowerCase(java.util.Locale.ROOT), id);
                            people++;
                        }
                    }
                    case "contact" -> {
                        UUID a = UUID.fromString(p[1]);
                        UUID b = UUID.fromString(p[2]);
                        if (!a.equals(b)) {
                            if (this.relay.idToName.containsKey(b)) {
                                contacts += this.relay.added.computeIfAbsent(a, k -> new HashSet<>()).add(b) ? 1 : 0;
                            } else if (goodName(p[3])) {
                                this.waiting.computeIfAbsent(a, k -> new LinkedHashMap<>()).put(b, p[3]);
                                contacts++;
                            }
                        }
                    }
                    case "block" -> {
                        UUID a = UUID.fromString(p[1]);
                        UUID b = UUID.fromString(p[2]);
                        if (!a.equals(b)) {
                            blocks += this.relay.blocked.computeIfAbsent(a, k -> new HashSet<>()).add(b) ? 1 : 0;
                        }
                    }
                    case "group" -> {
                        UUID id = UUID.fromString(p[1]);
                        UUID owner = UUID.fromString(p[2]);
                        RelayCore.Group g = this.relay.groups.get(id);
                        if (g == null) {
                            g = new RelayCore.Group(id, groupName(text(p[3])), owner);
                            this.relay.groups.put(id, g);
                            groups++;
                        }

                        for (UUID m : ids(p[4])) {
                            if (g.members.size() < MOST_MEMBERS && this.relay.idToName.containsKey(m)) {
                                g.members.add(m);
                            }
                        }
                    }
                    case "phone" -> this.phones.put(UUID.fromString(p[1]), new String[]{String.valueOf(Integer.parseInt(p[2])), p[3], p[4]});
                    case "post" -> posts.add(p);
                    case "comment" -> comments.computeIfAbsent(Long.parseLong(p[1]), k -> new ArrayList<>()).add(p);
                    default -> {
                    }
                }
            } catch (RuntimeException e) {
                RelayCore.log("Skipped a bad line in " + OLD);
            }
        }

        this.relay.groups.values().removeIf(g -> g.members.isEmpty());
        int videos = this.bringPosts(posts, comments);
        this.relay.dirty = true;
        RelayCore.log(
            "Brought over from PixelPhone's relay: "
                + people
                + " players, "
                + contacts
                + " contacts, "
                + blocks
                + " blocks, "
                + groups
                + " groups, "
                + this.phones.size()
                + " phones and "
                + videos
                + " posts"
        );
    }

    private static boolean goodName(String n) {
        return n.matches("[A-Za-z0-9_]{1,16}");
    }

    private static String groupName(String raw) {
        String n = raw.replaceAll("\\p{Cntrl}|§", "").strip();
        return n.isEmpty() ? "Group" : n.length() > 32 ? n.substring(0, 32) : n;
    }

    // PixelPhone posts are images and Mine only takes video, so they get encoded as short clips
    private int bringPosts(List<String[]> posts, Map<Long, List<String[]>> comments) {
        Path dir = this.file("phonelink-mine");
        Path index = dir.resolve("index.txt");
        Path social = this.file("phonelink-social.dat");
        StringBuilder b = new StringBuilder();
        Map<Long, List<String[]>> kept = new LinkedHashMap<>();
        int n = 0;

        for (String[] p : posts) {
            try {
                long id = Long.parseLong(p[3]);
                UUID author = UUID.fromString(p[2]);
                if (Files.exists(dir.resolve(id + ".mp4"))) {
                    continue;
                }

                BufferedImage picture = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(p[6])));
                if (picture == null) {
                    throw new IOException("not a picture");
                }

                Files.createDirectories(dir);
                this.video(picture, dir, id);
                String caption = this.relay instanceof RelaySocial s ? s.filtered(RelaySocial.clean(text(p[4]), 150, false)) : "";
                b.append(id).append('\t').append(author).append('\t').append(id).append("\t0\t").append(list(ids(p[5]))).append('\t').append(b64(caption)).append('\n');
                List<String[]> said = comments.get(Long.parseLong(p[1]));
                if (said != null) {
                    kept.put(id, said);
                }

                n++;
            } catch (Exception | LinkageError e) {
                RelayCore.log("Couldn't turn an old post into a video: " + e);
            }
        }

        try {
            if (n > 0) {
                String had = Files.exists(index) ? Files.readString(index, StandardCharsets.UTF_8) : "";
                Files.writeString(index, had + b, StandardCharsets.UTF_8);
            }

            if (!kept.isEmpty() && !Files.exists(social)) {
                this.writeComments(social, kept);
            }
        } catch (IOException e) {
            RelayCore.log("Couldn't save the old posts: " + e);
        }

        return n;
    }

    private void video(BufferedImage picture, Path dir, long id) throws IOException {
        int w = 288;
        int h = 512;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_3BYTE_BGR);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        double fill = Math.max((double)w / picture.getWidth(), (double)h / picture.getHeight());
        int fw = (int)Math.ceil(picture.getWidth() * fill);
        int fh = (int)Math.ceil(picture.getHeight() * fill);
        g.drawImage(picture, (w - fw) / 2, (h - fh) / 2, fw, fh, null);
        g.setColor(new Color(0, 0, 0, 170));
        g.fillRect(0, 0, w, h);
        double fit = Math.min((double)w / picture.getWidth(), (double)h / picture.getHeight());
        int pw = (int)Math.round(picture.getWidth() * fit);
        int ph = (int)Math.round(picture.getHeight() * fit);
        g.drawImage(picture, (w - pw) / 2, (h - ph) / 2, pw, ph, null);
        g.dispose();
        Path tmp = dir.resolve(id + ".tmp.mp4");

        try {
            AWTSequenceEncoder enc = AWTSequenceEncoder.createSequenceEncoder(tmp.toFile(), 6);

            for (int i = 0; i < 24; i++) {
                enc.encodeImage(img);
            }

            enc.finish();
            ImageIO.write(img, "jpg", dir.resolve(id + ".jpg").toFile());
            Files.move(tmp, dir.resolve(id + ".mp4"), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private void writeComments(Path f, Map<Long, List<String[]>> kept) throws IOException {
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(f))) {
            out.writeInt(1347179313);
            out.writeInt(0);
            out.writeInt(0);
            out.writeInt(kept.size());

            for (Map.Entry<Long, List<String[]>> e : kept.entrySet()) {
                out.writeLong(e.getKey());
                out.writeInt(e.getValue().size());
                long last = 0L;

                for (String[] c : e.getValue()) {
                    UUID who = UUID.fromString(c[2]);
                    long time = Long.parseLong(c[3]);
                    last = Math.max(last + 1L, time);
                    out.writeLong(last);
                    out.writeLong(who.getMostSignificantBits());
                    out.writeLong(who.getLeastSignificantBits());
                    out.writeLong(time);
                    out.writeUTF(this.relay instanceof RelaySocial s ? s.filtered(RelaySocial.clean(text(c[4]), 150, false)) : "");
                }
            }

            out.writeInt(0);
            out.writeInt(0);
        }
    }

    void arrived(RelayCore.Session s, boolean knows) {
        synchronized (this.relay) {
            if (s.movingIn) {
                return;
            }

            s.movingIn = true;
            if (!knows) {
                this.settle(s.id);
                return;
            }

            String[] p = this.phones.get(s.id);
            Proto.Writer w = Proto.w().i(1).z(p != null);
            if (p != null) {
                w.i(Integer.parseInt(p[0])).b(Base64.getDecoder().decode(p[1])).b(Base64.getDecoder().decode(p[2]));
            }

            s.send(WELCOME, w.done());
        }
    }

    void bring(RelayCore.Session s, Proto.Reader r) throws IOException {
        if (s.id == null || s.brought) {
            return;
        }

        s.brought = true;
        r.i();
        Map<UUID, String> contacts = people(r, MOST_CONTACTS);
        Map<UUID, String> blocks = people(r, MOST_CONTACTS);
        int n = count(r, MOST_GROUPS);
        List<Object[]> groups = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            groups.add(new Object[]{r.u(), r.s(), r.u(), new LinkedHashSet<>(people(r, 64).keySet())});
        }

        byte[] grant = r.b();
        byte[] sig = r.b();
        List<UUID> changed = new ArrayList<>();
        List<RelayCore.Group> joined = new ArrayList<>();
        int late = 0;
        synchronized (this.relay) {
            UUID me = s.id;
            Set<UUID> mine = this.relay.added.computeIfAbsent(me, k -> new HashSet<>());
            Set<UUID> no = this.relay.blocked.computeIfAbsent(me, k -> new HashSet<>());

            for (Map.Entry<UUID, String> e : blocks.entrySet()) {
                UUID o = e.getKey();
                if (!o.equals(me) && no.size() < MOST_CONTACTS && no.add(o)) {
                    mine.remove(o);
                    this.relay.dirty = true;
                }
            }

            if (no.isEmpty()) {
                this.relay.blocked.remove(me);
            }

            for (Map.Entry<UUID, String> e : contacts.entrySet()) {
                UUID o = e.getKey();
                if (o.equals(me) || no.contains(o) || mine.contains(o) || mine.size() >= MOST_CONTACTS) {
                    continue;
                }

                if (!this.relay.idToName.containsKey(o)) {
                    if (goodName(e.getValue())) {
                        Map<UUID, String> w = this.waiting.computeIfAbsent(me, k -> new LinkedHashMap<>());
                        if (w.size() < MOST_CONTACTS) {
                            w.put(o, e.getValue());
                            late++;
                        }
                    }
                } else if (!this.blocks(o, me)) {
                    mine.add(o);
                    changed.add(o);
                    this.relay.dirty = true;
                }
            }

            if (mine.isEmpty()) {
                this.relay.added.remove(me);
            }

            for (Object[] g : groups) {
                @SuppressWarnings("unchecked")
                Set<UUID> members = (Set<UUID>)g[3];
                RelayCore.Group here = this.group(me, (UUID)g[0], (String)g[1], (UUID)g[2], members);
                if (here != null) {
                    joined.add(here);
                }
            }

            this.settle(me);
            if (late > 0 || !groups.isEmpty()) {
                this.save();
            }
        }

        for (UUID o : changed) {
            this.tell(s.id, o);
        }

        if (!blocks.isEmpty() && this.relay instanceof RelaySocial social) {
            synchronized (this.relay) {
                s.send((byte)92, social.blocksFrame(s.id));
            }
        }

        for (RelayCore.Group g : joined) {
            this.tellGroup(g);
        }

        int items = this.items(s, grant, sig);
        if (!contacts.isEmpty() || !blocks.isEmpty() || !groups.isEmpty()) {
            RelayCore.log(
                s.name + " moved in with " + changed.size() + " contacts (" + late + " more when they get here), " + blocks.size() + " blocks, " + joined.size() + " groups"
                    + (items > 0 ? " and " + items + " special items" : "")
            );
        }

        s.send(WELCOME, Proto.w().i(2).i(changed.size()).i(late).i(joined.size()).i(blocks.size()).done());
    }

    private static int count(Proto.Reader r, int most) throws IOException {
        int n = r.i();
        if (n < 0 || n > most) {
            throw new IOException("bad count " + n);
        }

        return n;
    }

    private static Map<UUID, String> people(Proto.Reader r, int most) throws IOException {
        Map<UUID, String> out = new LinkedHashMap<>();

        for (int n = count(r, most); n > 0; n--) {
            out.put(r.u(), r.s());
        }

        return out;
    }

    private boolean blocks(UUID who, UUID whom) {
        Set<UUID> b = this.relay.blocked.get(who);
        return b != null && b.contains(whom);
    }

    // Someone already in the group must have listed them, the group id alone isn't enough
    private RelayCore.Group group(UUID me, UUID id, String name, UUID owner, Set<UUID> members) {
        if (!members.contains(me) || members.size() > 64) {
            return null;
        }

        int in = 0;

        for (RelayCore.Group g : this.relay.groups.values()) {
            in += g.members.contains(me) ? 1 : 0;
        }

        RelayCore.Group g = this.relay.groups.get(id);
        if (g != null && g.members.contains(me)) {
            this.claims.computeIfAbsent(id, k -> new HashMap<>()).put(me, members);
            return null;
        }

        if (in >= MOST_GROUPS) {
            return null;
        }

        if (g == null) {
            g = new RelayCore.Group(id, groupName(name), members.contains(owner) ? owner : me);
            this.relay.groups.put(id, g);
        } else {
            Map<UUID, Set<UUID>> by = this.claims.getOrDefault(id, Map.of());
            boolean known = false;

            for (UUID m : g.members) {
                known |= by.getOrDefault(m, Set.of()).contains(me);
                if (this.blocks(m, me) || this.blocks(me, m)) {
                    return null;
                }
            }

            if (!known || g.members.size() >= MOST_MEMBERS) {
                return null;
            }
        }

        g.members.add(me);
        this.claims.computeIfAbsent(id, k -> new HashMap<>()).put(me, members);
        this.relay.dirty = true;
        return g;
    }

    private void settle(UUID who) {
        List<UUID> by = new ArrayList<>();

        for (Map.Entry<UUID, Map<UUID, String>> e : this.waiting.entrySet()) {
            if (e.getValue().remove(who) != null) {
                by.add(e.getKey());
            }
        }

        if (by.isEmpty()) {
            return;
        }

        this.waiting.values().removeIf(Map::isEmpty);

        for (UUID o : by) {
            Set<UUID> theirs = this.relay.added.computeIfAbsent(o, k -> new HashSet<>());
            if (theirs.size() < MOST_CONTACTS && !this.blocks(o, who) && !this.blocks(who, o) && theirs.add(who)) {
                this.relay.dirty = true;
                this.tell(o, who);
            }
        }

        this.save();
    }

    private void tell(UUID a, UUID b) {
        if (this.relay instanceof RelaySocial social) {
            synchronized (this.relay) {
                this.relay.sendTo(a, (byte)82, social.contactFrame(a, b));
                this.relay.sendTo(b, (byte)82, social.contactFrame(b, a));
                byte[] pa = this.relay.avatars.get(a);
                byte[] pb = this.relay.avatars.get(b);
                if (pb != null) {
                    this.relay.sendTo(a, (byte)93, Proto.w().u(b).b(pb).done());
                }

                if (pa != null) {
                    this.relay.sendTo(b, (byte)93, Proto.w().u(a).b(pa).done());
                }
            }
        }
    }

    private void tellGroup(RelayCore.Group g) {
        if (this.relay instanceof RelaySocial social) {
            synchronized (this.relay) {
                byte[] frame = social.groupFrame(g);

                for (UUID m : g.members) {
                    this.relay.sendTo(m, (byte)77, frame);
                }
            }
        }
    }

    // Items given out by another relay, accepted if the old relay's signature matches
    private int items(RelayCore.Session s, byte[] grant, byte[] sig) {
        if (grant.length == 0 || grant.length > 4096 || !Proto.Secure.verifyCosmetics(OLD_ISSUER, grant, sig) || !(this.relay instanceof RelayServer server)) {
            return 0;
        }

        try {
            Proto.Reader r = new Proto.Frame((byte)0, grant).reader();
            if (!"phonelink-cosmetics".equals(r.s()) || !s.id.equals(r.u())) {
                return 0;
            }

            r.l();
            List<String> known = Proto.signatureItems();
            int n = 0;

            for (int left = count(r, 64); left > 0; left--) {
                String item = r.s();
                if (known.contains(item)) {
                    server.command("cosmetics give " + s.name + " " + item);
                    n++;
                }
            }

            return n;
        } catch (IOException | RuntimeException e) {
            return 0;
        }
    }
}
