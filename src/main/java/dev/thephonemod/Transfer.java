package dev.thephonemod;

import dev.thephonemod.chat.ChatVideos;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.compat.Loader;
import dev.thephonemod.media.Avatars;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.Photos;
import dev.thephonemod.media.Wallpaper;
import dev.thephonemod.music.MusicLibrary;
import dev.thephonemod.games.Rewards;
import dev.thephonemod.net.YouTube;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.tools.Alarms;
import dev.thephonemod.tools.Notes;
import dev.thephonemod.ui.Notifications;
import dev.thephonemod.video.Avi;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;

public final class Transfer {
    private static final int MOST_FOLDERS = 400;
    private static final long ADD_EVERY_MS = 400L;
    private static volatile List<Source> found = List.of();
    private static volatile boolean looking;
    private static volatile boolean looked;
    private static volatile boolean busy;
    private static volatile long quietUntil;

    private Transfer() {
    }

    public enum Step {
        READY,
        COPYING,
        DONE,
        FAILED;
    }

    public static final class Source {
        public final Path game;
        public final String place;
        public final boolean pixel;
        public int contacts;
        public int messages;
        public int photos;
        public int videos;
        public int extras;
        public volatile Step step = Step.READY;
        public volatile String note = "";
        public volatile int done;
        public volatile int of;

        Source(Path game, String place, boolean pixel) {
            this.game = game;
            this.place = place;
            this.pixel = pixel;
        }

        public boolean empty() {
            return this.contacts + this.messages + this.photos + this.videos + this.extras == 0;
        }

        public String kind() {
            return this.pixel ? "PixelPhone" : "The Phone Mod";
        }

        public String summary() {
            List<String> parts = new ArrayList<>();
            part(parts, this.contacts, "contact");
            part(parts, this.messages, "message");
            part(parts, this.photos, "photo");
            part(parts, this.videos, "video");
            part(parts, this.extras, "other thing");
            return parts.isEmpty() ? "Nothing new" : String.join(" · ", parts);
        }
    }

    private static void part(List<String> into, int n, String what) {
        if (n > 0) {
            into.add(n + " " + what + (n == 1 ? "" : "s"));
        }
    }

    public static List<Source> found() {
        return found;
    }

    public static boolean looking() {
        return looking;
    }

    public static boolean looked() {
        return looked;
    }

    public static boolean busy() {
        return busy;
    }

    public static boolean quiet() {
        return System.currentTimeMillis() < quietUntil;
    }

    public static void quietFor(long ms) {
        quietUntil = Math.max(quietUntil, System.currentTimeMillis() + ms);
    }

    private record Have(UUID me, Set<UUID> contacts, Set<String> messages, Set<String> notes, Set<String> alarms) {
        static Have now() {
            Set<String> messages = new HashSet<>();
            ThePhoneMod.data.threads.forEach((peer, list) -> list.forEach(m -> messages.add(key(peer, m))));
            Set<String> notes = new HashSet<>();
            Notes.all().forEach(n -> notes.add(n.text.strip()));
            Set<String> alarms = new HashSet<>();
            Alarms.all().forEach(a -> alarms.add(alarmKey(a)));
            Set<UUID> contacts = new HashSet<>(ThePhoneMod.data.contacts.keySet());
            contacts.addAll(ThePhoneMod.data.blocked.keySet());
            contacts.add(Compat.myId());
            return new Have(Compat.myId(), contacts, messages, notes, alarms);
        }
    }

    private static String key(UUID peer, PhoneData.Message m) {
        return peer + "/" + m.id + "/" + m.outgoing + (m.outgoing ? "" : "/" + m.from);
    }

    private static String alarmKey(Alarms.Alarm a) {
        return a.hour + ":" + a.minute + ":" + a.days + ":" + a.label;
    }

    public static void look() {
        if (!looking && !busy) {
            looking = true;
            Have have = Have.now();
            background("The Phone Mod look for old phones", () -> {
                List<Source> list = new ArrayList<>();

                try {
                    for (Path game : folders()) {
                        list.addAll(read(game, have));
                    }
                } finally {
                    list.sort(Comparator.comparing(Source::empty).thenComparing(s -> s.pixel).thenComparing(s -> -s.messages - s.photos));
                    found = List.copyOf(list);
                    looked = true;
                    looking = false;
                }
            });
        }
    }

    public static boolean add(Path dropped) {
        if (busy || !Files.isDirectory(dropped)) {
            return false;
        }

        Have have = Have.now();
        List<Path> tries = new ArrayList<>(List.of(dropped, dropped.resolve(".minecraft"), dropped.resolve("minecraft")));

        for (Path up = dropped.getParent(); up != null && tries.size() < 6; up = up.getParent()) {
            tries.add(up);
        }

        for (Path game : tries) {
            List<Source> here = read(game, have);
            if (!here.isEmpty()) {
                List<Source> next = new ArrayList<>(here);

                for (Source s : found) {
                    if (here.stream().noneMatch(h -> h.pixel == s.pixel && same(h.game, s.game))) {
                        next.add(s);
                    }
                }

                found = List.copyOf(next);
                looked = true;
                return true;
            }
        }

        return false;
    }

    public static void enteredWorld() {
        if (!looked && !looking) {
            look();
            background("The Phone Mod old phone notice", () -> {
                while (looking) {
                    Thread.sleep(200L);
                }

                Path seenFile = Config.dataDir().resolve("old-phones-seen.txt");
                Set<String> seen = new LinkedHashSet<>(Files.exists(seenFile) ? Files.readAllLines(seenFile, StandardCharsets.UTF_8) : List.of());
                Source first = null;

                for (Source s : found) {
                    if (!s.empty() && seen.add(s.game + "|" + s.kind()) && first == null) {
                        first = s;
                    }
                }

                if (first != null) {
                    Files.createDirectories(seenFile.getParent());
                    Files.write(seenFile, seen, StandardCharsets.UTF_8);
                    Source s = first;
                    Minecraft.getInstance()
                        .execute(
                            () -> ThePhoneMod.ui()
                                .notifications
                                .post(Notifications.Kind.SYSTEM, "Found your old phone", "Settings, then Bring over data, to copy it here", "transfer")
                        );
                }
            });
        }
    }

    private static Path here() {
        return Loader.game().toAbsolutePath().normalize();
    }

    private static boolean same(Path a, Path b) {
        try {
            return Files.isSameFile(a, b);
        } catch (IOException e) {
            return a.equals(b);
        }
    }

    private static Set<Path> folders() {
        Set<Path> out = new LinkedHashSet<>();
        Path here = here();
        out.add(here);
        Path home = Path.of(System.getProperty("user.home", "."));
        String roaming = System.getenv("APPDATA");
        List<Path> data = new ArrayList<>();
        if (roaming != null && !roaming.isBlank()) {
            data.add(Path.of(roaming));
        }

        data.add(home.resolve("Library").resolve("Application Support"));
        data.add(home.resolve(".local").resolve("share"));

        for (Path d : data) {
            out.add(d.resolve(".minecraft"));
            out.add(d.resolve("minecraft"));
        }

        out.add(home.resolve(".minecraft"));
        List<Path> many = new ArrayList<>();
        Path up = here.getParent();
        if (up != null && up.getFileName() != null) {
            many.add(up.getFileName().toString().matches("(?i)profiles|instances") ? up : null);
            Path upper = up.getParent();
            many.add(upper != null && upper.getFileName() != null && upper.getFileName().toString().equalsIgnoreCase("instances") ? upper : null);
            many.removeIf(p -> p == null);
        }

        for (Path d : data) {
            many.add(d.resolve("ModrinthApp").resolve("profiles"));
            many.add(d.resolve("com.modrinth.theseus").resolve("profiles"));
            many.add(d.resolve("PrismLauncher").resolve("instances"));
            many.add(d.resolve("ATLauncher").resolve("instances"));
        }

        many.add(home.resolve("curseforge").resolve("minecraft").resolve("Instances"));
        many.add(home.resolve("Documents").resolve("curseforge").resolve("minecraft").resolve("Instances"));

        for (Path root : many) {
            if (Files.isDirectory(root)) {
                try (Stream<Path> kids = Files.list(root)) {
                    kids.filter(Files::isDirectory).limit(MOST_FOLDERS).forEach(k -> {
                        out.add(k);
                        out.add(k.resolve(".minecraft"));
                        out.add(k.resolve("minecraft"));
                    });
                } catch (IOException e) {
                    ThePhoneMod.LOG.debug("The Phone Mod: couldn't look in {}", root);
                }
            }
        }

        out.removeIf(p -> !Files.isDirectory(p));
        return out;
    }

    private static String placeName(Path game) {
        if (same(game, here())) {
            return "This profile";
        }

        String n = game.getFileName() == null ? "Minecraft" : game.getFileName().toString();
        if (n.equalsIgnoreCase(".minecraft") || n.equalsIgnoreCase("minecraft")) {
            Path up = game.getParent();
            Path upper = up == null ? null : up.getParent();
            boolean instance = upper != null && upper.getFileName() != null && upper.getFileName().toString().equalsIgnoreCase("instances");
            return instance ? up.getFileName().toString() : "Minecraft";
        }

        return n;
    }

    private static List<Source> read(Path game, Have have) {
        List<Source> out = new ArrayList<>(2);

        try {
            if (!same(game, here())) {
                Source s = readPhone(game, have);
                if (s != null) {
                    out.add(s);
                }
            }

            Source s = readPixelPhone(game, have);
            if (s != null) {
                out.add(s);
            }
        } catch (Exception e) {
            ThePhoneMod.LOG.info("The Phone Mod: couldn't read an old phone in {}: {}", game, e.toString());
        }

        return out;
    }

    private static Path linkData(Path game) {
        return Folders.dataIn(game);
    }

    private static PhoneData linkPhone(Path game, UUID me) {
        PhoneData d = new PhoneData();
        d.loadCopy(linkData(game).resolve("phone-" + me + ".dat"));
        return d;
    }

    private static boolean wanted(PhoneData.Contact c, Have have) {
        return c.addedByMe() && !have.contacts.contains(c.id);
    }

    private static Source readPhone(Path game, Have have) {
        Path data = linkData(game);
        Path pictures = game.resolve("screenshots").resolve("phone");
        if (!Files.isDirectory(data) && !Files.isDirectory(pictures)) {
            return null;
        }

        Source s = new Source(game, placeName(game), false);
        PhoneData d = linkPhone(game, have.me);

        for (PhoneData.Contact c : d.contacts.values()) {
            s.contacts += wanted(c, have) ? 1 : 0;
        }

        d.threads.forEach((peer, list) -> list.forEach(m -> s.messages += have.messages.contains(key(peer, m)) ? 0 : 1));

        for (Path f : media(pictures)) {
            if (!Files.exists(Photos.dir().resolve(pictures.relativize(f).toString()))) {
                if (ChatVideos.isVideoFile(f.toString())) {
                    s.videos++;
                } else {
                    s.photos++;
                }
            }
        }

        for (String text : noteTexts(data.resolve("notes")).keySet()) {
            s.extras += have.notes.contains(text.strip()) ? 0 : 1;
        }

        for (Alarms.Alarm a : Alarms.read(data.resolve("alarms.properties"))) {
            s.extras += have.alarms.contains(alarmKey(a)) ? 0 : 1;
        }

        return s;
    }

    private static List<Path> media(Path dir) {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }

        try (Stream<Path> all = Files.walk(dir, 3)) {
            return all.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).matches(".*\\.(jpg|jpeg|png|mp4)"))
                .toList();
        } catch (IOException | java.io.UncheckedIOException e) {
            return List.of();
        }
    }

    private static Map<String, Path> noteTexts(Path dir) {
        Map<String, Path> out = new LinkedHashMap<>();
        if (Files.isDirectory(dir)) {
            try (Stream<Path> all = Files.list(dir)) {
                for (Path p : all.filter(f -> f.getFileName().toString().matches("\\d+\\.txt")).toList()) {
                    String text = Files.readString(p, StandardCharsets.UTF_8);
                    if (!text.isBlank()) {
                        out.putIfAbsent(text.length() > Notes.MAX_LENGTH ? text.substring(0, Notes.MAX_LENGTH) : text, p);
                    }
                }
            } catch (IOException e) {
                ThePhoneMod.LOG.info("The Phone Mod: couldn't read old notes: {}", e.toString());
            }
        }

        return out;
    }

    private static Properties pixelConfig(Path game) {
        return properties(game.resolve("config").resolve("pixelphone-client.properties"));
    }

    private static Properties properties(Path file) {
        Properties p = new Properties();
        if (Files.isRegularFile(file)) {
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                p.load(r);
            } catch (IOException | IllegalArgumentException e) {
                ThePhoneMod.LOG.info("The Phone Mod: couldn't read {}: {}", file, e.toString());
            }
        }

        return p;
    }

    // id,name,since;id,name,since;...
    private static Map<UUID, String> pixelContacts(Properties p) {
        Map<UUID, String> out = new LinkedHashMap<>();

        for (String part : (p.getProperty("contacts.list", "") + ";" + p.getProperty("contacts.sent", "")).split(";")) {
            String[] f = part.split(",");
            if (f.length >= 2) {
                try {
                    out.put(UUID.fromString(f[0].strip()), f[1].strip());
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        return out;
    }

    private static List<String> pixelNotes(Properties p) {
        List<String> out = new ArrayList<>();

        for (String n : p.getProperty("notes", "").split("\u001E")) {
            if (!n.isBlank()) {
                out.add(n.length() > Notes.MAX_LENGTH ? n.substring(0, Notes.MAX_LENGTH) : n);
            }
        }

        return out;
    }

    private static List<Path> pixelMedia(Path game) {
        Path dir = game.resolve("screenshots").resolve("pixelphone");
        if (!Files.isDirectory(dir)) {
            return List.of();
        }

        try (Stream<Path> all = Files.list(dir)) {
            return all.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).matches(".*\\.(jpg|jpeg|png|avi)"))
                .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private static boolean isAvi(Path f) {
        return f.toString().toLowerCase(Locale.ROOT).endsWith(".avi");
    }

    private static String pixelTarget(Path f) {
        String n = f.getFileName().toString();
        return isAvi(f) ? "videos/" + n.substring(0, n.length() - 4) + ".mp4" : n;
    }

    private static Source readPixelPhone(Path game, Have have) {
        Properties p = pixelConfig(game);
        List<Path> media = pixelMedia(game);
        if (p.isEmpty() && media.isEmpty()) {
            return null;
        }

        Source s = new Source(game, placeName(game), true);

        for (UUID id : pixelContacts(p).keySet()) {
            s.contacts += have.contacts.contains(id) ? 0 : 1;
        }

        for (Path f : media) {
            if (!Files.exists(Photos.dir().resolve(pixelTarget(f)))) {
                if (isAvi(f)) {
                    s.videos++;
                } else {
                    s.photos++;
                }
            }
        }

        for (String n : pixelNotes(p)) {
            s.extras += have.notes.contains(n.strip()) ? 0 : 1;
        }

        return s;
    }

    public static void bring(Source s) {
        if (!busy && s.step != Step.COPYING) {
            busy = true;
            s.step = Step.COPYING;
            s.done = 0;
            s.of = 0;
            Have have = Have.now();
            background("The Phone Mod bring over", () -> {
                try {
                    if (s.pixel) {
                        bringPixelPhone(s, have);
                    } else {
                        bringPhone(s, have);
                    }

                    s.step = Step.DONE;
                    ThePhoneMod.LOG.info("The Phone Mod: brought over from {} in {}: {}", s.kind(), s.game, s.note);
                } catch (Throwable e) {
                    ThePhoneMod.LOG.warn("The Phone Mod: couldn't bring everything over from {}", s.game, e);
                    s.note = e instanceof NoRoom ? "Not enough free space on this drive" : "Something went wrong. What was copied stays; try again for the rest";
                    s.step = Step.FAILED;
                } finally {
                    busy = false;
                    Photos.refresh();
                    onGame(() -> ThePhoneMod.ui().toast(s.step == Step.DONE ? "Brought over from " + s.kind() : "Couldn't bring everything over"));
                }
            });
        }
    }

    private static final class NoRoom extends IOException {
    }

    private static void room(List<Path> files) throws IOException {
        long need = 0L;

        for (Path f : files) {
            need += Files.size(f);
        }

        Files.createDirectories(Photos.dir());
        if (Files.getFileStore(Photos.dir()).getUsableSpace() < need + 200_000_000L) {
            throw new NoRoom();
        }
    }

    private static String copy(Path from, String rel) throws IOException {
        Path base = Photos.dir().normalize();
        Path to = base.resolve(rel).normalize();
        if (!to.startsWith(base)) {
            throw new IOException("name points outside the photos folder");
        }

        String name = to.getFileName().toString();
        int dot = name.lastIndexOf('.');

        for (int i = 2; Files.exists(to); i++) {
            if (Files.size(to) == Files.size(from) && Files.mismatch(to, from) < 0L) {
                return base.relativize(to).toString().replace('\\', '/');
            }

            to = to.resolveSibling((dot < 0 ? name : name.substring(0, dot)) + "_" + i + (dot < 0 ? "" : name.substring(dot)));
        }

        Files.createDirectories(to.getParent());
        Path tmp = to.resolveSibling(to.getFileName() + ".part");
        Files.copy(from, tmp, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
        Files.move(tmp, to);
        return base.relativize(to).toString().replace('\\', '/');
    }

    private static void bringPhone(Source s, Have have) throws Exception {
        Path data = linkData(s.game);
        Path shots = s.game.resolve("screenshots");
        Path pictures = shots.resolve("phone");
        PhoneData old = linkPhone(s.game, have.me);
        List<Path> files = media(pictures);
        room(files);
        s.of = files.size();
        int photos = 0;
        int videos = 0;
        Map<String, String> renamed = new HashMap<>();

        for (Path f : files) {
            String rel = pictures.relativize(f).toString().replace('\\', '/');
            boolean isNew = !Files.exists(Photos.dir().resolve(rel));
            renamed.put(rel, copy(f, rel));
            if (isNew) {
                if (ChatVideos.isVideoFile(rel)) {
                    videos++;
                } else {
                    photos++;
                }
            }

            s.done++;
        }

        for (List<PhoneData.Message> list : old.threads.values()) {
            for (PhoneData.Message m : list) {
                if (m.photo.startsWith("shot:") && !renamed.containsKey(m.photo)) {
                    Path f = shots.resolve(m.photo.substring(5)).normalize();
                    renamed.put(m.photo, f.startsWith(shots) && Files.isRegularFile(f) ? copy(f, f.getFileName().toString()) : "");
                }

                m.photo = m.photo.isEmpty() ? "" : renamed.getOrDefault(m.photo, m.photo);
            }
        }

        for (String dir : new String[]{"emoji", "ringtones"}) {
            copyMissing(data.resolve(dir), Config.dataDir().resolve(dir));
        }

        boolean picture = copyIfNone(data.resolve("my-avatar.png"), Config.dataDir().resolve("my-avatar.png"));
        boolean wallpaper = copyIfNone(data.resolve("wallpaper.png"), Config.dataDir().resolve("wallpaper.png"));
        boolean drawing = bringDrawing(data.resolve("pixel"));
        int notes = bringNotes(noteTexts(data.resolve("notes")), have);
        Properties settings = properties(Folders.settingsIn(s.game));
        Properties digger = properties(data.resolve("digger.properties"));
        int newPhotos = photos;
        int newVideos = videos;
        List<UUID> add = new ArrayList<>();
        onGameWait(() -> {
            int contacts = mergeContacts(old, add);
            int messages = mergeChats(old);
            int alarms = Alarms.bringIn(data.resolve("alarms.properties"));
            Notes.reload();
            Backup.bringIn(settings, digger);
            MusicLibrary.bringIn(data.resolve("music.json"));
            YouTube.bringIn(data.resolve("blockcast.json"));
            ThePhoneMod.data.markDirty();
            ThePhoneMod.data.save();
            if (picture) {
                Avatars.forget(have.me);
            }

            if (wallpaper) {
                Wallpaper.reload();
            }

            if (drawing) {
                ThePhoneMod.ui().reloadArt();
            }

            s.note = said(contacts, messages, newPhotos, newVideos, notes + alarms);
        });
        askFor(add);
    }

    private static String said(int contacts, int messages, int photos, int videos, int extras) {
        List<String> parts = new ArrayList<>();
        part(parts, contacts, "contact");
        part(parts, messages, "message");
        part(parts, photos, "photo");
        part(parts, videos, "video");
        part(parts, extras, "other thing");
        return parts.isEmpty() ? "It was all here already" : "Copied " + String.join(", ", parts);
    }

    private static int mergeContacts(PhoneData old, List<UUID> add) {
        PhoneData d = ThePhoneMod.data;
        old.names.forEach(d.names::putIfAbsent);
        int n = 0;

        for (PhoneData.Contact c : old.contacts.values()) {
            if (c.addedByMe() && !d.contacts.containsKey(c.id) && !d.blocked.containsKey(c.id) && !c.id.equals(Compat.myId())) {
                PhoneData.Contact mine = new PhoneData.Contact();
                mine.id = c.id;
                mine.name = c.name;
                // Shown as added by us until the relay confirms
                mine.state = PhoneData.LEGACY;
                d.contacts.put(c.id, mine);
                d.names.putIfAbsent(c.id, c.name);
                add.add(c.id);
                n++;
            }
        }

        return n;
    }

    private static int mergeChats(PhoneData old) {
        PhoneData d = ThePhoneMod.data;
        old.groups.forEach(d.groups::putIfAbsent);
        int n = 0;

        for (Map.Entry<UUID, List<PhoneData.Message>> e : old.threads.entrySet()) {
            for (PhoneData.Message m : e.getValue()) {
                n += d.add(e.getKey(), m) ? 1 : 0;
            }
        }

        old.reactions.forEach(d.reactions::putIfAbsent);
        old.pins.forEach(d.pins::putIfAbsent);
        Set<String> calls = new HashSet<>();
        d.calls.forEach(c -> calls.add(c.time + "/" + c.peer));

        for (PhoneData.CallLog c : old.calls) {
            if (calls.add(c.time + "/" + c.peer)) {
                d.calls.add(c);
            }
        }

        d.calls.sort(Comparator.comparingLong(c -> c.time));
        return n;
    }

    // The relay rate limits these
    private static void askFor(List<UUID> ids) throws InterruptedException {
        for (UUID id : ids) {
            if (ThePhoneMod.relay.online()) {
                quietFor(5000L);
                ThePhoneMod.relay.send((byte)19, Proto.w().u(id).done());
                Thread.sleep(ADD_EVERY_MS);
            }
        }
    }

    private static void copyMissing(Path from, Path to) throws IOException {
        if (Files.isDirectory(from)) {
            Files.createDirectories(to);

            try (Stream<Path> all = Files.list(from)) {
                for (Path f : all.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)).toList()) {
                    copyIfNone(f, to.resolve(f.getFileName().toString()));
                }
            }
        }
    }

    private static boolean copyIfNone(Path from, Path to) throws IOException {
        if (Files.isRegularFile(from) && !Files.exists(to)) {
            Files.createDirectories(to.getParent());
            Files.copy(from, to, StandardCopyOption.COPY_ATTRIBUTES);
            return true;
        } else {
            return false;
        }
    }

    private static boolean blank(Path dir) throws IOException {
        for (String name : List.of("current.png", "layers.png")) {
            Path p = dir.resolve(name);
            if (Files.isRegularFile(p)) {
                BufferedImage img = ImageIO.read(p.toFile());
                if (img == null) {
                    return false;
                }

                for (int c : img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0, img.getWidth())) {
                    if (c >>> 24 != 0) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    private static boolean bringDrawing(Path from) throws IOException {
        Path to = Config.dataDir().resolve("pixel");
        Path png = from.resolve("current.png");
        if (!Files.isRegularFile(png)) {
            return false;
        }

        if (blank(to) && Files.isRegularFile(from.resolve("current.txt"))) {
            for (String name : List.of("current.txt", "layers.png", "current.png")) {
                Files.createDirectories(to);
                Files.deleteIfExists(to.resolve(name));
                copyIfNone(from.resolve(name), to.resolve(name));
            }

            return true;
        }

        if (Files.mismatch(png, to.resolve("current.png")) >= 0L) {
            BufferedImage img = Images.read(png);
            int k = Math.max(1, 512 / Math.max(img.getWidth(), img.getHeight()));
            BufferedImage big = new BufferedImage(img.getWidth() * k, img.getHeight() * k, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = big.createGraphics();
            g.drawImage(img, 0, 0, big.getWidth(), big.getHeight(), null);
            g.dispose();
            Path out = Photos.dir().resolve("PL_drawing_" + Files.getLastModifiedTime(png).toMillis() + ".png");
            Files.createDirectories(out.getParent());
            ImageIO.write(big, "png", out.toFile());
        }

        return false;
    }

    private static int bringNotes(Map<String, Path> texts, Have have) throws IOException {
        Path dir = Notes.folder();
        Files.createDirectories(dir);
        int n = 0;

        for (Map.Entry<String, Path> e : texts.entrySet()) {
            if (have.notes.add(e.getKey().strip())) {
                long id = e.getValue() == null ? System.currentTimeMillis() : Long.parseLong(e.getValue().getFileName().toString().replace(".txt", ""));

                while (Files.exists(dir.resolve(id + ".txt"))) {
                    id++;
                }

                Path to = dir.resolve(id + ".txt");
                Files.writeString(to, e.getKey(), StandardCharsets.UTF_8);
                if (e.getValue() != null) {
                    Files.setLastModifiedTime(to, Files.getLastModifiedTime(e.getValue()));
                }

                n++;
            }
        }

        return n;
    }

    private static void bringPixelPhone(Source s, Have have) throws Exception {
        Properties p = pixelConfig(s.game);
        List<Path> files = pixelMedia(s.game);
        room(files);
        s.of = files.size();
        int photos = 0;
        int videos = 0;
        int broken = 0;

        for (Path f : files) {
            String rel = pixelTarget(f);
            Path to = Photos.dir().resolve(rel);
            if (!isAvi(f)) {
                photos += Files.exists(to) ? 0 : 1;
                copy(f, rel);
            } else if (!Files.exists(to)) {
                try {
                    byte[] mp4 = Avi.toMp4(f);
                    Files.createDirectories(to.getParent());
                    Files.write(to, mp4);
                    Files.setLastModifiedTime(to, Files.getLastModifiedTime(f));
                    videos++;
                } catch (Exception e) {
                    ThePhoneMod.LOG.info("The Phone Mod: couldn't convert {}: {}", f.getFileName(), e.toString());
                    broken++;
                }
            }

            s.done++;
        }

        Map<String, Path> texts = new LinkedHashMap<>();
        pixelNotes(p).forEach(n -> texts.put(n, null));
        String places = pixelPlaces(p.getProperty("waypoints", ""));
        if (!places.isEmpty()) {
            texts.put(places, null);
        }

        int notes = bringNotes(texts, have);
        int coins = pixelCoins(p);
        Map<UUID, String> people = pixelContacts(p);
        people.keySet().removeAll(have.contacts);
        boolean online = ThePhoneMod.relay.online();
        if (online) {
            askFor(new ArrayList<>(people.keySet()));
            Thread.sleep(1500L);
        }

        int newPhotos = photos;
        int newVideos = videos;
        int failed = broken;
        onGameWait(() -> {
            Notes.reload();
            boolean paid = payPixelCoins(coins);
            int contacts = 0;

            for (Map.Entry<UUID, String> e : people.entrySet()) {
                ThePhoneMod.data.names.putIfAbsent(e.getKey(), e.getValue());
                contacts += ThePhoneMod.data.contacts.containsKey(e.getKey()) ? 1 : 0;
            }

            ThePhoneMod.data.markDirty();
            String note = said(contacts, 0, newPhotos, newVideos, notes) + (paid ? ". +" + coins + " coins" : "");
            int missing = people.size() - contacts;
            if (missing > 0) {
                note += online ? ". " + missing + " of your contacts " + (missing == 1 ? "isn't" : "aren't") + " here yet" : ". Connect to bring contacts";
            }

            s.note = failed > 0 ? note + ". " + failed + " video" + (failed == 1 ? "" : "s") + " couldn't be converted" : note;
        });
    }

    // PixelPhone shop prices, refunded as coins
    private static final Map<String, Integer> PIXEL_PRICES = Map.ofEntries(
        Map.entry("case_mint", 150), Map.entry("case_bubblegum", 150), Map.entry("case_sunset", 200), Map.entry("case_ocean", 200),
        Map.entry("case_lavender", 250), Map.entry("case_obsidian", 400), Map.entry("case_lava", 450), Map.entry("case_gold", 800),
        Map.entry("case_galaxy", 900), Map.entry("case_holo", 700), Map.entry("case_aurora", 650), Map.entry("case_lavalamp", 600),
        Map.entry("case_neongrid", 550), Map.entry("theme_sakura", 250), Map.entry("theme_ocean", 250), Map.entry("theme_forest", 250),
        Map.entry("theme_nether", 350), Map.entry("theme_aurora", 500)
    );

    private static int pixelCoins(Properties p) {
        long coins = 0L;

        try {
            coins = Long.parseLong(p.getProperty("wallet.coins", "0").strip());
        } catch (NumberFormatException ignored) {
        }

        for (String o : new LinkedHashSet<>(List.of(p.getProperty("wallet.owned", "").split(",")))) {
            coins += PIXEL_PRICES.getOrDefault(o.strip(), 0);
        }

        return (int)Math.max(0L, Math.min(9_999_999L, coins));
    }

    private static boolean payPixelCoins(int coins) {
        if (Config.pixelCoins || coins <= 0) {
            return false;
        }

        Config.pixelCoins = true;
        Rewards.earn(coins);
        return true;
    }

    // name|x|z|dimension per line. There is no map app here, so they become a note
    private static String pixelPlaces(String waypoints) {
        StringBuilder b = new StringBuilder();

        for (String line : waypoints.split("\n")) {
            String[] p = line.strip().split("\\|");
            if (p.length >= 4) {
                String dim = p[3].substring(p[3].indexOf(':') + 1);
                String where = dim.equals("overworld") ? "" : dim.equals("the_nether") ? " (Nether)" : dim.equals("the_end") ? " (End)" : " (" + dim.replace('_', ' ') + ")";
                b.append('\n').append(p[0]).append(": ").append(p[1]).append(", ").append(p[2]).append(where);
            }
        }

        return b.isEmpty() ? "" : "My places" + b;
    }

    public static void oldPhone(int coins, String oldNotes, String waypoints) {
        Properties p = new Properties();
        p.setProperty("notes", oldNotes);
        Map<String, Path> texts = new LinkedHashMap<>();
        pixelNotes(p).forEach(n -> texts.put(n, null));
        String places = pixelPlaces(waypoints);
        if (!places.isEmpty()) {
            texts.put(places, null);
        }

        boolean paid = payPixelCoins(coins);
        Have have = Have.now();
        background("The Phone Mod old phone", () -> {
            int notes = Config.pixelNotes ? 0 : bringNotes(texts, have);
            onGame(() -> {
                if (!Config.pixelNotes) {
                    Config.pixelNotes = true;
                    Config.save();
                }

                if (notes > 0) {
                    Notes.reload();
                }

                if (paid || notes > 0) {
                    String what = (paid ? coins + " coins" : "") + (paid && notes > 0 ? " and " : "") + (notes > 0 ? notes + (notes == 1 ? " note" : " notes") : "");
                    ThePhoneMod.ui().notifications.post(Notifications.Kind.SYSTEM, "Your PixelPhone is here", what + " came along", "transfer");
                }
            });
        });
    }

    private interface Work {
        void run() throws Exception;
    }

    private static void background(String name, Work work) {
        Thread t = new Thread(() -> {
            try {
                work.run();
            } catch (Exception e) {
                ThePhoneMod.LOG.warn("The Phone Mod: {} stopped", name, e);
            }
        }, name);
        t.setDaemon(true);
        t.start();
    }

    private static void onGame(Runnable r) {
        Minecraft.getInstance().execute(r);
    }

    private static void onGameWait(Runnable r) throws Exception {
        java.util.concurrent.CompletableFuture<Void> done = new java.util.concurrent.CompletableFuture<>();
        Minecraft.getInstance().execute(() -> {
            try {
                r.run();
                done.complete(null);
            } catch (Throwable e) {
                done.completeExceptionally(e);
            }
        });
        done.get();
    }

    public static String debugFound() {
        StringBuilder b = new StringBuilder();

        for (Source s : found) {
            b.append(s.place).append(" [").append(s.kind()).append("] ").append(s.summary()).append(" ").append(s.step).append(" ").append(s.note).append("\n");
        }

        return b.toString();
    }

    public static boolean debugAdd(String folder) {
        return add(Path.of(folder));
    }

    public static void debugBring(int i) {
        bring(found.get(i));
    }

}
