package dev.phonelink;

import dev.phonelink.chat.Rich;
import dev.phonelink.compat.Compat;
import dev.phonelink.net.Presence;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.fabricmc.loader.api.FabricLoader;

public final class PhoneData {
    public static final int SENDING = 0;
    public static final int SENT = 1;
    public static final int QUEUED = 2;
    public static final int FAILED = 3;
    public static final int LEGACY = -1;
    public static final UUID ANNOUNCEMENTS = UUID.nameUUIDFromBytes("phonelink:announcements".getBytes(StandardCharsets.UTF_8));
    public final Map<UUID, Contact> contacts = new LinkedHashMap<>();
    public final Map<UUID, String> blocked = new LinkedHashMap<>();
    public final Map<UUID, String> names = new HashMap<>();
    public final Map<UUID, Group> groups = new LinkedHashMap<>();
    public final Map<UUID, List<Message>> threads = new HashMap<>();
    public final Map<UUID, Integer> unread = new HashMap<>();
    public final Map<Long, Map<UUID, String>> reactions = new HashMap<>();
    public final Map<UUID, LinkedHashMap<Long, String>> pins = new HashMap<>();
    public static final int MAX_PINS = 5;
    public final List<CallLog> calls = new ArrayList<>();
    public long lastSync;
    private Path file;
    private boolean dirty;
    private long lastSave;

    public boolean applyControl(UUID thread, UUID who, String text) {
        Rich.Control c = Rich.control(text);
        if (c == null) {
            return false;
        }

        if (who == null) {
            return true;
        }

        if (c.kind() == 'x') {
            Map<UUID, String> r = this.reactions.computeIfAbsent(c.target(), k -> new LinkedHashMap<>());
            if (c.value().isEmpty()) {
                r.remove(who);
            } else if (r.size() < 64 || r.containsKey(who)) {
                r.put(who, c.value());
            }

            if (r.isEmpty()) {
                this.reactions.remove(c.target());
            }
        } else {
            LinkedHashMap<Long, String> p = this.pins.computeIfAbsent(thread, k -> new LinkedHashMap<>());
            if ("1".equals(c.value())) {
                p.remove(c.target());
                p.put(c.target(), c.snippet());

                while (p.size() > 5) {
                    p.remove(p.keySet().iterator().next());
                }
            } else {
                p.remove(c.target());
            }

            if (p.isEmpty()) {
                this.pins.remove(thread);
            }
        }

        this.dirty = true;
        return true;
    }

    public LinkedHashMap<Long, String> pinsOf(UUID thread) {
        return this.pins.getOrDefault(thread, new LinkedHashMap<>());
    }

    private Path extrasFile() {
        return this.file.resolveSibling(this.file.getFileName().toString().replace(".dat", "-extras.dat"));
    }

    private void loadExtras() {
        this.reactions.clear();
        this.pins.clear();
        Path f = this.extrasFile();
        if (Files.exists(f)) {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(f)))) {
                if (in.readInt() == 1) {
                    for (int n = in.readInt(); n > 0; n--) {
                        long id = in.readLong();
                        Map<UUID, String> r = new LinkedHashMap<>();

                        for (int k = in.readInt(); k > 0; k--) {
                            r.put(new UUID(in.readLong(), in.readLong()), in.readUTF());
                        }

                        this.reactions.put(id, r);
                    }

                    for (int n = in.readInt(); n > 0; n--) {
                        UUID t = new UUID(in.readLong(), in.readLong());
                        LinkedHashMap<Long, String> p = new LinkedHashMap<>();

                        for (int k = in.readInt(); k > 0; k--) {
                            p.put(in.readLong(), in.readUTF());
                        }

                        this.pins.put(t, p);
                    }
                }
            } catch (IOException e) {
                PhoneLink.LOG.warn("Could not read reactions and pins {}", f, e);
            }
        }
    }

    private void saveExtras() throws IOException {
        Set<Long> kept = new HashSet<>();

        for (List<Message> l : this.threads.values()) {
            for (Message m : l) {
                kept.add(m.id);
            }
        }

        this.reactions.keySet().retainAll(kept);
        Path f = this.extrasFile();
        Path tmp = f.resolveSibling(f.getFileName() + ".tmp");

        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
            out.writeInt(1);
            out.writeInt(this.reactions.size());

            for (Entry<Long, Map<UUID, String>> e : this.reactions.entrySet()) {
                out.writeLong(e.getKey());
                out.writeInt(e.getValue().size());

                for (Entry<UUID, String> r : e.getValue().entrySet()) {
                    writeId(out, r.getKey());
                    out.writeUTF(r.getValue());
                }
            }

            out.writeInt(this.pins.size());

            for (Entry<UUID, LinkedHashMap<Long, String>> e : this.pins.entrySet()) {
                writeId(out, e.getKey());
                out.writeInt(e.getValue().size());

                for (Entry<Long, String> p : e.getValue().entrySet()) {
                    out.writeLong(p.getKey());
                    out.writeUTF(p.getValue());
                }
            }
        }

        Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
    }

    public void load(UUID me) {
        this.load(Config.dataDir().resolve("phone-" + me + ".dat"));
    }

    void loadCopy(Path other) {
        this.load(other);
        this.file = null;
    }

    private void load(Path from) {
        this.contacts.clear();
        this.names.clear();
        this.threads.clear();
        this.unread.clear();
        this.calls.clear();
        this.groups.clear();
        this.lastSync = 0L;
        this.file = from;
        this.loadExtras();
        if (Files.exists(this.file)) {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(this.file)))) {
                int version = in.readInt();
                if (version >= 1 && version <= 4) {
                    for (int n = in.readInt(); n > 0; n--) {
                        Contact c = new Contact();
                        c.id = new UUID(in.readLong(), in.readLong());
                        c.name = in.readUTF();
                        if (version < 3) {
                            in.readUTF();
                        }

                        c.state = version >= 3 ? in.readInt() : -1;
                        this.contacts.put(c.id, c);
                    }

                    if (version >= 3) {
                        for (int n = in.readInt(); n > 0; n--) {
                            this.names.put(new UUID(in.readLong(), in.readLong()), in.readUTF());
                        }
                    }

                    if (version >= 2) {
                        for (int n = in.readInt(); n > 0; n--) {
                            Group g = new Group();
                            g.id = new UUID(in.readLong(), in.readLong());
                            g.name = in.readUTF();
                            g.owner = new UUID(in.readLong(), in.readLong());

                            for (int m = in.readInt(); m > 0; m--) {
                                g.members.put(new UUID(in.readLong(), in.readLong()), in.readUTF());
                            }

                            this.groups.put(g.id, g);
                        }
                    }

                    for (int n = in.readInt(); n > 0; n--) {
                        UUID peer = new UUID(in.readLong(), in.readLong());
                        this.unread.put(peer, in.readInt());
                        List<Message> list = new ArrayList<>();

                        for (int m = in.readInt(); m > 0; m--) {
                            Message msg = new Message();
                            msg.id = in.readLong();
                            msg.outgoing = in.readBoolean();
                            msg.time = in.readLong();
                            msg.text = in.readUTF();
                            msg.photo = in.readUTF();
                            msg.state = in.readInt();
                            if (version >= 2 && in.readBoolean()) {
                                msg.from = new UUID(in.readLong(), in.readLong());
                                msg.fromName = in.readUTF();
                            }

                            if (msg.state == 0) {
                                msg.state = 3;
                            }

                            list.add(msg);
                        }

                        this.threads.put(peer, list);
                    }

                    for (int n = in.readInt(); n > 0; n--) {
                        CallLog l = new CallLog();
                        l.peer = new UUID(in.readLong(), in.readLong());
                        l.name = in.readUTF();
                        l.outgoing = in.readBoolean();
                        l.video = in.readBoolean();
                        l.missed = in.readBoolean();
                        l.time = in.readLong();
                        l.seconds = in.readInt();
                        if (version >= 2) {
                            l.group = in.readBoolean();
                        }

                        this.calls.add(l);
                    }

                    if (version >= 4) {
                        this.lastSync = in.readLong();
                    }
                }
            } catch (IOException e) {
                PhoneLink.LOG.warn("Could not read phone data {}", this.file, e);
            }
        }
    }

    public void markDirty() {
        this.dirty = true;
    }

    public void tick() {
        if (this.dirty && System.currentTimeMillis() - this.lastSave > 3000L) {
            this.save();
        }
    }

    public void save() {
        if (this.file != null) {
            this.dirty = false;
            this.lastSave = System.currentTimeMillis();

            try {
                Files.createDirectories(this.file.getParent());
                Path tmp = this.file.resolveSibling(this.file.getFileName() + ".tmp");

                try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
                    out.writeInt(4);
                    out.writeInt(this.contacts.size());

                    for (Contact c : this.contacts.values()) {
                        writeId(out, c.id);
                        out.writeUTF(c.name);
                        out.writeInt(c.state);
                    }

                    out.writeInt(this.names.size());

                    for (Entry<UUID, String> e : this.names.entrySet()) {
                        writeId(out, e.getKey());
                        out.writeUTF(e.getValue());
                    }

                    out.writeInt(this.groups.size());

                    for (Group g : this.groups.values()) {
                        writeId(out, g.id);
                        out.writeUTF(g.name);
                        writeId(out, g.owner);
                        out.writeInt(g.members.size());

                        for (Entry<UUID, String> m : g.members.entrySet()) {
                            writeId(out, m.getKey());
                            out.writeUTF(m.getValue());
                        }
                    }

                    out.writeInt(this.threads.size());

                    for (Entry<UUID, List<Message>> e : this.threads.entrySet()) {
                        writeId(out, e.getKey());
                        out.writeInt(this.unread.getOrDefault(e.getKey(), 0));
                        List<Message> list = e.getValue();
                        int from = Math.max(0, list.size() - 500);
                        out.writeInt(list.size() - from);

                        for (Message m : list.subList(from, list.size())) {
                            out.writeLong(m.id);
                            out.writeBoolean(m.outgoing);
                            out.writeLong(m.time);
                            out.writeUTF(m.text);
                            out.writeUTF(m.photo);
                            out.writeInt(m.state);
                            out.writeBoolean(m.from != null);
                            if (m.from != null) {
                                writeId(out, m.from);
                                out.writeUTF(m.fromName);
                            }
                        }
                    }

                    int from = Math.max(0, this.calls.size() - 100);
                    out.writeInt(this.calls.size() - from);

                    for (CallLog l : this.calls.subList(from, this.calls.size())) {
                        writeId(out, l.peer);
                        out.writeUTF(l.name);
                        out.writeBoolean(l.outgoing);
                        out.writeBoolean(l.video);
                        out.writeBoolean(l.missed);
                        out.writeLong(l.time);
                        out.writeInt(l.seconds);
                        out.writeBoolean(l.group);
                    }

                    out.writeLong(this.lastSync);
                }

                Files.move(tmp, this.file, StandardCopyOption.REPLACE_EXISTING);
                this.saveExtras();
            } catch (IOException e) {
                PhoneLink.LOG.warn("Could not save phone data", e);
            }
        }
    }

    private static void writeId(DataOutputStream out, UUID id) throws IOException {
        out.writeLong(id.getMostSignificantBits());
        out.writeLong(id.getLeastSignificantBits());
    }

    public void remember(UUID id, String name) {
        if (name != null && !name.isEmpty() && !name.equals(this.names.get(id))) {
            this.names.put(id, name);
            this.dirty = true;
        }
    }

    public Contact person(UUID id) {
        Contact c = this.contacts.get(id);
        if (c != null) {
            return c;
        }

        Contact p = new Contact();
        p.id = id;
        p.name = this.names.getOrDefault(id, "Unknown");
        p.state = 0;
        return p;
    }

    public boolean isContact(UUID id) {
        Contact c = this.contacts.get(id);
        return c != null && c.mutual();
    }

    public String nameOf(UUID id) {
        if (ANNOUNCEMENTS.equals(id)) {
            return "Announcements";
        }

        Group g = this.groups.get(id);
        if (g != null) {
            return g.name;
        }

        String nick = Config.nickname(id);
        if (nick != null) {
            return nick;
        }

        Contact c = this.contacts.get(id);
        return c != null ? Config.hideName(c.name) : Config.hideName(this.names.getOrDefault(id, "Unknown"));
    }

    public String realName(UUID id) {
        Contact c = this.contacts.get(id);
        return c != null ? c.name : this.names.getOrDefault(id, "Unknown");
    }

    public static String nick(UUID id, String name) {
        String n = Config.nickname(id);
        return n != null ? n : Config.hideName(name);
    }

    public boolean isGroup(UUID id) {
        return this.groups.containsKey(id);
    }

    public List<Message> thread(UUID peer) {
        return this.threads.computeIfAbsent(peer, k -> new ArrayList<>());
    }

    public boolean has(UUID thread, Message m) {
        List<Message> list = this.threads.get(thread);
        if (list == null) {
            return false;
        }

        for (Message x : list) {
            if (x.id == m.id && x.outgoing == m.outgoing && (m.outgoing || Objects.equals(x.from, m.from))) {
                return true;
            }
        }

        return false;
    }

    public boolean add(UUID thread, Message m) {
        if (this.has(thread, m)) {
            return false;
        }

        if (this.applyControl(thread, m.outgoing ? Compat.myId() : (m.from != null ? m.from : thread), m.text)) {
            return false;
        }

        List<Message> list = this.thread(thread);
        int i = list.size();

        while (i > 0 && list.get(i - 1).time > m.time) {
            i--;
        }

        list.add(i, m);
        this.dirty = true;
        return true;
    }

    public Message findOutgoing(long msgId) {
        for (List<Message> list : this.threads.values()) {
            for (int i = list.size() - 1; i >= 0 && i >= list.size() - 50; i--) {
                if (list.get(i).id == msgId && list.get(i).outgoing) {
                    return list.get(i);
                }
            }
        }

        return null;
    }

    public List<UUID> threadOrder() {
        List<UUID> ids = new ArrayList<>();

        for (Entry<UUID, List<Message>> e : this.threads.entrySet()) {
            if (!e.getValue().isEmpty()) {
                ids.add(e.getKey());
            }
        }

        ids.sort(Comparator.<UUID>comparingLong(id -> {
            List<Message> l = this.threads.get(id);
            return l.get(l.size() - 1).time;
        }).reversed());
        ids.sort(Comparator.comparing(id -> !Config.isFavorite(id)));
        return ids;
    }

    public List<Contact> sortedContacts() {
        return this.withState(3);
    }

    public List<Contact> requests() {
        return this.withState(2);
    }

    public List<Contact> pending() {
        List<Contact> list = this.withState(1);
        list.addAll(this.withState(-1));
        return list;
    }

    private List<Contact> withState(int state) {
        List<Contact> list = new ArrayList<>();

        for (Contact c : this.contacts.values()) {
            if (c.state == state) {
                list.add(c);
            }
        }

        list.sort(
            Comparator.<Contact, Boolean>comparing(cx -> !Config.isFavorite(cx.id))
                .thenComparing(cx -> !cx.online)
                .thenComparing(cx -> cx.name.toLowerCase())
        );
        return list;
    }

    public int totalUnread() {
        int n = 0;

        for (Entry<UUID, Integer> e : this.unread.entrySet()) {
            if (!Config.isMuted(e.getKey())) {
                n += e.getValue();
            }
        }

        return n;
    }

    public static final class CallLog {
        public UUID peer;
        public String name;
        public boolean outgoing;
        public boolean video;
        public boolean missed;
        public boolean group;
        public long time;
        public int seconds;
    }

    public static final class Contact {
        public UUID id;
        public String name;
        public int state = 3;
        public boolean online;
        public String status = "";
        public int presence;

        public String presenceText() {
            if (!this.online) {
                return "Offline";
            } else if (this.presence != 1 && this.presence != 2) {
                return this.status.isEmpty() ? "Online" : this.status;
            } else {
                return Presence.label(this.presence) + (this.status.isEmpty() ? "" : " · " + this.status);
            }
        }

        public int presenceColor() {
            return this.online ? Presence.color(this.presence) : 0xFF9A9AA4;
        }

        public String shown() {
            String n = Config.nickname(this.id);
            return n != null ? n : Config.hideName(this.name);
        }

        public boolean mutual() {
            return this.state == 3;
        }

        public boolean addedByMe() {
            return this.state == 3 || this.state == 1 || this.state == -1;
        }
    }

    public static final class Group {
        public UUID id;
        public String name;
        public UUID owner;
        public final LinkedHashMap<UUID, String> members = new LinkedHashMap<>();
        public long activeCall;
        public boolean activeCallVideo;
    }

    public static final class Message {
        public long id;
        public boolean outgoing;
        public UUID from;
        public String fromName = "";
        public long time;
        public String text = "";
        public String photo = "";
        public int state;
    }
}
