package dev.thephonemod.games;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.ui.Notifications;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;

public final class Sketch {
    public static final String GAME = "sketch";
    public static final int ROUND_MS = 75000;
    public static final int REVEAL_MS = 7000;
    public static final int MAX_GUESS = 32;
    public static final int CANVAS = 256;
    private static final int D_STROKE = 1;
    private static final int D_GUESS = 2;
    private static final int D_END = 3;
    private static final int D_CLEAR = 4;
    private static final int D_SHAPE = 5;
    private static final int D_UNDO = 6;
    private static final int D_REDO = 7;
    public static final int K_LINE = 0;
    public static final int K_FILL = 1;
    public static final int K_RECT = 2;
    public static final int K_ELLIPSE = 3;
    public static final int K_SPRAY = 4;
    public static final int MAX_POINTS = 512;
    public static final int MAX_STROKES = 2000;
    public static final int MAX_WIDTH = 40;
    public static final int PAPER = -1;
    public static final String[] WORDS = new String[]{
        "creeper",
        "pickaxe",
        "diamond",
        "sword",
        "shield",
        "bow",
        "arrow",
        "torch",
        "chest",
        "furnace",
        "bed",
        "door",
        "ladder",
        "boat",
        "minecart",
        "rail",
        "cake",
        "cookie",
        "apple",
        "bread",
        "carrot",
        "potato",
        "melon",
        "pumpkin",
        "fish",
        "egg",
        "chicken",
        "cow",
        "pig",
        "sheep",
        "horse",
        "wolf",
        "cat",
        "fox",
        "bee",
        "spider",
        "zombie",
        "skeleton",
        "slime",
        "ghast",
        "dragon",
        "villager",
        "golem",
        "bat",
        "squid",
        "turtle",
        "axolotl",
        "parrot",
        "panda",
        "frog",
        "tree",
        "flower",
        "cactus",
        "mushroom",
        "grass",
        "leaf",
        "rose",
        "sun",
        "moon",
        "star",
        "cloud",
        "rain",
        "snowman",
        "lightning",
        "rainbow",
        "volcano",
        "mountain",
        "island",
        "beach",
        "river",
        "waterfall",
        "cave",
        "castle",
        "house",
        "tower",
        "bridge",
        "well",
        "tent",
        "farm",
        "portal",
        "lava",
        "fire",
        "ice",
        "snow",
        "crown",
        "helmet",
        "boots",
        "map",
        "compass",
        "clock",
        "key",
        "bell",
        "book",
        "lantern",
        "candle",
        "bucket",
        "anvil",
        "cauldron",
        "trident",
        "elytra",
        "saddle",
        "fishing rod",
        "glasses",
        "hat",
        "guitar",
        "drum",
        "phone",
        "camera",
        "rocket",
        "robot",
        "car",
        "train",
        "plane",
        "balloon",
        "kite",
        "ghost",
        "pizza",
        "burger",
        "ice cream",
        "donut",
        "banana",
        "cherry",
        "snail",
        "octopus",
        "shark",
        "whale",
        "crab",
        "owl",
        "penguin",
        "heart",
        "smile",
        "eye",
        "hand",
        "tooth",
        "umbrella",
        "scissors",
        "pencil",
        "envelope",
        "gift",
        "treasure",
        "bomb"
    };
    public static final List<Invite> invites = new ArrayList<>();
    public static long room;
    public static UUID host;
    public static boolean started;
    public static final Map<UUID, String> players = new LinkedHashMap<>();
    public static final Map<UUID, Integer> wins = new LinkedHashMap<>();
    private static long seed;
    public static int round;
    public static int rounds;
    public static long roundStart;
    public static String revealText;
    public static List<UUID> roundWinners = List.of();
    public static final List<Stroke> strokes = new ArrayList<>();
    public static final List<Stroke> undone = new ArrayList<>();
    public static int version;
    private static final List<Integer> actions = new ArrayList<>();
    private static final List<Integer> redoActions = new ArrayList<>();
    private static boolean actionOpen;
    private static boolean actionCounted;
    public static List<byte[]> debugSent;
    public static final List<Guess> guesses = new ArrayList<>();
    public static boolean gameOver;
    private static boolean ended;

    private Sketch() {
    }

    public static boolean inRoom() {
        return room != 0L;
    }

    public static boolean isHost() {
        return host != null && host.equals(Compat.myId());
    }

    public static void create(List<UUID> friends) {
        if (!ThePhoneMod.relay.online()) {
            ThePhoneMod.ui().toast(ThePhoneMod.noService());
        } else {
            leave();
            long id = ThreadLocalRandom.current().nextLong();
            room = id == 0L ? 1L : id;
            host = Compat.myId();
            players.put(Compat.myId(), ThePhoneMod.relay.myName);
            invite(friends);
        }
    }

    public static void invite(List<UUID> friends) {
        Proto.Writer w = Proto.w().l(room).s("sketch").i(friends.size());

        for (UUID u : friends) {
            w.u(u);
        }

        ThePhoneMod.relay.send((byte)31, w.done());
    }

    public static void join(Invite inv) {
        if (!ThePhoneMod.relay.online()) {
            ThePhoneMod.ui().toast(ThePhoneMod.noService());
        } else {
            leave();
            invites.remove(inv);
            room = inv.room();
            host = inv.from();
            ThePhoneMod.relay.send((byte)32, Proto.w().l(room).done());
        }
    }

    public static void start() {
        if (isHost() && !started && players.size() >= 2) {
            ThePhoneMod.relay.send((byte)34, Proto.w().l(room).l(ThreadLocalRandom.current().nextLong()).done());
        }
    }

    public static void leave() {
        if (inRoom()) {
            ThePhoneMod.relay.send((byte)33, Proto.w().l(room).done());
            reset();
        }
    }

    private static void reset() {
        room = 0L;
        host = null;
        started = false;
        gameOver = false;
        players.clear();
        wins.clear();
        clearDrawing();
        guesses.clear();
        revealText = null;
        round = 0;
    }

    private static void clearDrawing() {
        strokes.clear();
        undone.clear();
        actions.clear();
        redoActions.clear();
        actionOpen = false;
        version++;
    }

    public static UUID drawer() {
        if (started && !players.isEmpty()) {
            List<UUID> order = new ArrayList<>(players.keySet());
            return order.get(round % order.size());
        } else {
            return null;
        }
    }

    public static boolean drawing() {
        return started && !gameOver && revealText == null && Compat.myId().equals(drawer());
    }

    public static String word(int r) {
        return wordFor(seed, r);
    }

    public static String wordFor(long seed, int r) {
        Random rnd = new Random(seed * 31L + r * 7919L);
        return WORDS[rnd.nextInt(WORDS.length)];
    }

    public static String word() {
        return word(round);
    }

    public static String blanks() {
        StringBuilder b = new StringBuilder();

        for (char c : word().toCharArray()) {
            b.append(c == ' ' ? "  " : "_ ");
        }

        return b.toString().strip();
    }

    public static long msLeft(long now) {
        return Math.max(0L, roundStart + 75000L - now);
    }

    private static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }

    public static float closeness(String guess, String word) {
        String a = norm(guess);
        String b = norm(word);
        if (a.isEmpty()) {
            return 0.0F;
        }

        if (!a.equals(b) && !a.equals(b + "s") && !a.equals(b + "es")) {
            int[] prev = new int[b.length() + 1];
            int[] cur = new int[b.length() + 1];
            int j = 0;

            while (j <= b.length()) {
                prev[j] = j++;
            }

            for (int i = 1; i <= a.length(); i++) {
                cur[0] = i;

                for (int jx = 1; jx <= b.length(); jx++) {
                    cur[jx] = Math.min(Math.min(cur[jx - 1] + 1, prev[jx] + 1), prev[jx - 1] + (a.charAt(i - 1) == b.charAt(jx - 1) ? 0 : 1));
                }

                int[] t = prev;
                prev = cur;
                cur = t;
            }

            float d = prev[b.length()];
            return Math.max(0.0F, Math.min(0.99F, 1.0F - d / Math.max(a.length(), b.length())));
        } else {
            return 1.0F;
        }
    }

    public static void guess(String text) {
        String t = text.strip();
        if (!t.isEmpty() && started && !gameOver && revealText == null && !Compat.myId().equals(drawer())) {
            if (t.length() > 32) {
                t = t.substring(0, 32);
            }

            addGuess(Compat.myId(), ThePhoneMod.relay.myName, t);
            send(Proto.w().i(2).s(t));
        }
    }

    private static void addGuess(UUID from, String name, String text) {
        float c = closeness(text, word());
        guesses.add(new Guess(from, name, text, c, System.currentTimeMillis()));
        if (Compat.myId().equals(drawer()) && c >= 1.0F) {
            Set<UUID> got = new HashSet<>();

            for (Guess g : guesses) {
                if (g.closeness() >= 1.0F) {
                    got.add(g.from());
                }
            }

            if (got.size() >= players.size() - 1) {
                endRound();
            }
        }
    }

    public static void beginAction() {
        actionOpen = true;
        actionCounted = false;
    }

    public static void endAction() {
        actionOpen = false;
    }

    public static void stroke(int color, int width, int[] points) {
        if (drawing() && points.length >= 2) {
            int n = Math.min(points.length / 2, 512);
            piece(Proto.w().i(1).i(color).i(width).i(n).b(pointBytes(points, n)));
        }
    }

    public static void shape(int kind, int color, int width, int[] points, int seed) {
        if (drawing() && points.length >= 2 && kind != 0) {
            int n = Math.min(points.length / 2, 512);
            piece(Proto.w().i(5).i(kind).i(color).i(width).i(seed).i(n).b(pointBytes(points, n)));
        }
    }

    private static byte[] pointBytes(int[] points, int n) {
        byte[] b = new byte[n * 2];

        for (int i = 0; i < b.length; i++) {
            b[i] = (byte)Math.max(0, Math.min(255, points[i]));
        }

        return b;
    }

    private static void piece(Proto.Writer w) {
        redoActions.clear();
        if (actionOpen && actionCounted && !actions.isEmpty()) {
            actions.set(actions.size() - 1, actions.get(actions.size() - 1) + 1);
        } else {
            actions.add(1);
            actionCounted = actionOpen;
            if (actions.size() > 2000) {
                actions.remove(0);
            }
        }

        emit(w);
    }

    private static void emit(Proto.Writer w) {
        byte[] data = w.done();
        send(data);
        if (debugSent != null) {
            debugSent.add(data);
        }

        try {
            Proto.Reader d = new Proto.Frame((byte)0, data).reader();
            applyDraw(d.i(), d);
        } catch (IOException e) {
            ThePhoneMod.LOG.warn("The Phone Mod: sketch message didn't read back", e);
        }
    }

    public static boolean canUndo() {
        return drawing() && !actions.isEmpty() && !strokes.isEmpty();
    }

    public static boolean canRedo() {
        return drawing() && !redoActions.isEmpty() && !undone.isEmpty();
    }

    public static void undo() {
        if (canUndo()) {
            int k = actions.remove(actions.size() - 1);
            redoActions.add(k);
            actionCounted = false;
            emit(Proto.w().i(6).i(k));
        }
    }

    public static void redo() {
        if (canRedo()) {
            int k = redoActions.remove(redoActions.size() - 1);
            actions.add(k);
            actionCounted = false;
            emit(Proto.w().i(7).i(k));
        }
    }

    public static void clearCanvas() {
        if (drawing()) {
            clearDrawing();
            emit(Proto.w().i(4));
        }
    }

    private static boolean applyDraw(int type, Proto.Reader d) throws IOException {
        switch (type) {
            case 1: {
                int color = 0xFF000000 | d.i() & 16777215;
                int width = Math.max(1, Math.min(40, d.i()));
                int n = d.i();
                byte[] b = d.b();
                if (n < 1 || n > 512 || b.length != n * 2) {
                    return true;
                }

                add(new Stroke(0, color, width, unpack(b), 0));
                break;
            }
            case 2:
            case 3:
            default: {
                return false;
            }
            case 4: {
                strokes.clear();
                undone.clear();
                break;
            }
            case 5: {
                int kind = d.i();
                int color = 0xFF000000 | d.i() & 16777215;
                int width = Math.max(1, Math.min(40, d.i()));
                int seed = d.i();
                int n = d.i();
                byte[] b = d.b();
                if (kind <= 0 || n < 1 || n > 512 || b.length != n * 2) {
                    return true;
                }

                add(new Stroke(kind, color, width, unpack(b), seed));
                break;
            }
            case 6: {
                int k = Math.max(0, Math.min(strokes.size(), d.i()));
                List<Stroke> tail = strokes.subList(strokes.size() - k, strokes.size());
                undone.addAll(tail);
                tail.clear();

                while (undone.size() > 2000) {
                    undone.remove(0);
                }
                break;
            }
            case 7: {
                int k = Math.max(0, Math.min(undone.size(), d.i()));
                List<Stroke> tail = undone.subList(undone.size() - k, undone.size());
                strokes.addAll(tail);
                tail.clear();
            }
        }

        version++;
        return true;
    }

    private static int[] unpack(byte[] b) {
        int[] pts = new int[b.length];

        for (int i = 0; i < b.length; i++) {
            pts[i] = b[i] & 255;
        }

        return pts;
    }

    private static void add(Stroke s) {
        strokes.add(s);
        undone.clear();
        if (strokes.size() > 2000) {
            strokes.remove(0);
        }
    }

    public static int[] rectPoints(int x0, int y0, int x1, int y1) {
        return new int[]{x0, y0, x1, y0, x1, y1, x0, y1, x0, y0};
    }

    public static int[] ellipsePoints(int x0, int y0, int x1, int y1) {
        double cx = (x0 + x1) / 2.0;
        double cy = (y0 + y1) / 2.0;
        double rx = Math.abs(x1 - x0) / 2.0;
        double ry = Math.abs(y1 - y0) / 2.0;
        int seg = Math.max(8, Math.min(48, (int)Math.ceil((rx + ry) / 2.0)));
        int[] p = new int[(seg + 1) * 2];

        for (int i = 0; i <= seg; i++) {
            double a = (Math.PI * 2) * (i % seg) / seg;
            p[i * 2] = (int)Math.round(cx + rx * Math.cos(a));
            p[i * 2 + 1] = (int)Math.round(cy + ry * Math.sin(a));
        }

        return p;
    }

    public static int[] render(List<Stroke> list, int n) {
        int[] px = new int[n * n];
        Arrays.fill(px, -1);

        for (Stroke s : list) {
            paint(px, n, s);
        }

        return px;
    }

    public static void paint(int[] px, int n, Stroke s) {
        int[] p = s.points();
        if (p.length >= 2) {
            float scale = n / 256.0F;
            switch (s.kind()) {
                case 0:
                    float r = Math.max(0.6F, s.width() * scale / 2.0F);

                    for (int k = 0; k + 3 < p.length || k == 0; k += 2) {
                        float x0 = p[k] * scale;
                        float y0 = p[k + 1] * scale;
                        float x1 = k + 3 < p.length ? p[k + 2] * scale : x0;
                        float y1 = k + 3 < p.length ? p[k + 3] * scale : y0;
                        float len = (float)StrictMath.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0));
                        int steps = Math.max(1, (int)Math.ceil(len / Math.max(0.5F, r * 0.5F)));

                        for (int st = 0; st <= steps; st++) {
                            disc(px, n, x0 + (x1 - x0) * st / steps, y0 + (y1 - y0) * st / steps, r, s.color());
                        }

                        if (p.length < 4) {
                            return;
                        }
                    }
                    break;
                case 1:
                    flood(px, n, Math.min(n - 1, p[0] * n / 256), Math.min(n - 1, p[1] * n / 256), s.color());
                    break;
                case 2:
                case 3:
                    if (p.length < 4) {
                        return;
                    }

                    int ax = Math.min(p[0], p[2]);
                    int bx = Math.max(p[0], p[2]);
                    int ay = Math.min(p[1], p[3]);
                    int by = Math.max(p[1], p[3]);
                    float cx = (ax + bx) / 2.0F;
                    float cy = (ay + by) / 2.0F;
                    float rx = Math.max(0.5F, (bx - ax) / 2.0F);
                    float ry = Math.max(0.5F, (by - ay) / 2.0F);

                    for (int gy = ay * n / 256; gy <= Math.min(n - 1, by * n / 256); gy++) {
                        for (int gx = ax * n / 256; gx <= Math.min(n - 1, bx * n / 256); gx++) {
                            if (s.kind() == 3) {
                                float dx = ((gx + 0.5F) / scale - cx) / rx;
                                float dy = ((gy + 0.5F) / scale - cy) / ry;
                                if (dx * dx + dy * dy > 1.0F) {
                                    continue;
                                }
                            }

                            px[gy * n + gx] = s.color();
                        }
                    }
                    break;
                case 4:
                    float rad = Math.max(3.0F, s.width() * 1.2F);
                    int dots = 3 + s.width() / 2;

                    for (int k = 0; k + 1 < p.length; k += 2) {
                        Random rnd = new Random(s.seed() * 1000003L + k);

                        for (int i = 0; i < dots; i++) {
                            float dx = (rnd.nextFloat() * 2.0F - 1.0F) * rad;
                            float dy = (rnd.nextFloat() * 2.0F - 1.0F) * rad;
                            if (!(dx * dx + dy * dy > rad * rad)) {
                                int gx = (int)Math.floor((p[k] + dx) * scale);
                                int gy = (int)Math.floor((p[k + 1] + dy) * scale);
                                if (gx >= 0 && gy >= 0 && gx < n && gy < n) {
                                    px[gy * n + gx] = s.color();
                                }
                            }
                        }
                    }
            }
        }
    }

    private static void disc(int[] px, int n, float x, float y, float r, int color) {
        for (int yy = (int)Math.floor(y - r); yy <= (int)Math.ceil(y + r); yy++) {
            for (int xx = (int)Math.floor(x - r); xx <= (int)Math.ceil(x + r); xx++) {
                if (xx >= 0 && yy >= 0 && xx < n && yy < n) {
                    float dx = xx + 0.5F - x;
                    float dy = yy + 0.5F - y;
                    if (dx * dx + dy * dy <= r * r) {
                        px[yy * n + xx] = color;
                    }
                }
            }
        }
    }

    private static void flood(int[] px, int n, int x, int y, int color) {
        int target = px[y * n + x];
        if (target != color) {
            int[] queue = new int[n * n];
            int head = 0;
            int tail = 0;
            queue[tail++] = y * n + x;
            px[y * n + x] = color;

            while (head < tail) {
                int i = queue[head++];
                int cx = i % n;
                int cy = i / n;
                if (cx > 0 && px[i - 1] == target) {
                    px[i - 1] = color;
                    queue[tail++] = i - 1;
                }

                if (cx < n - 1 && px[i + 1] == target) {
                    px[i + 1] = color;
                    queue[tail++] = i + 1;
                }

                if (cy > 0 && px[i - n] == target) {
                    px[i - n] = color;
                    queue[tail++] = i - n;
                }

                if (cy < n - 1 && px[i + n] == target) {
                    px[i + n] = color;
                    queue[tail++] = i + n;
                }
            }
        }
    }

    public static void endRound() {
        if (Compat.myId().equals(drawer()) && revealText == null) {
            send(Proto.w().i(3).i(round));
            finishRound();
        }
    }

    private static void finishRound() {
        if (revealText == null) {
            Map<UUID, Guess> best = new LinkedHashMap<>();

            for (Guess g : guesses) {
                Guess b = best.get(g.from());
                if (b == null || g.closeness() > b.closeness()) {
                    best.put(g.from(), g);
                }
            }

            float top = 0.0F;

            for (Guess g : best.values()) {
                top = Math.max(top, g.closeness());
            }

            List<UUID> winners = new ArrayList<>();
            if (top >= 0.34F) {
                for (Guess g : best.values()) {
                    if (g.closeness() == top) {
                        winners.add(g.from());
                    }
                }
            }

            for (UUID u : winners) {
                wins.merge(u, 1, Integer::sum);
            }

            roundWinners = winners;
            StringBuilder sb = new StringBuilder("It was \"" + word() + "\". ");
            if (winners.isEmpty()) {
                sb.append("Nobody came close.");
            } else {
                Guess g = best.get(winners.get(0));
                String names = String.join(" & ", winners.stream().map(u -> players.getOrDefault(u, "?")).toList());
                sb.append(names).append(top >= 1.0F ? " got it!" : " was closest with \"" + g.text() + "\"");
            }

            revealText = sb.toString();
            roundStart = System.currentTimeMillis() - 75000L;
        }
    }

    public static void tick() {
        if (started && !gameOver) {
            long now = System.currentTimeMillis();
            if (revealText == null && msLeft(now) == 0L && Compat.myId().equals(drawer())) {
                endRound();
            }

            if (revealText == null && now - roundStart > 79000L) {
                finishRound();
            }

            if (revealText != null && now - roundStart > 82000L) {
                nextRound();
            }
        }
    }

    private static void nextRound() {
        revealText = null;
        clearDrawing();
        guesses.clear();
        round++;
        if (round >= rounds) {
            gameOver = true;
        } else {
            roundStart = System.currentTimeMillis();
        }
    }

    public static List<UUID> leaders() {
        int top = 0;

        for (int w : wins.values()) {
            top = Math.max(top, w);
        }

        List<UUID> out = new ArrayList<>();
        if (top > 0) {
            for (Entry<UUID, Integer> e : wins.entrySet()) {
                if (e.getValue() == top) {
                    out.add(e.getKey());
                }
            }
        }

        return out;
    }

    private static void send(Proto.Writer data) {
        send(data.done());
    }

    private static void send(byte[] data) {
        ThePhoneMod.relay.send((byte)35, Proto.w().l(room).b(data).done());
    }

    public static void onFrame(Proto.Frame f) throws IOException {
        Proto.Reader r = f.reader();
        switch (f.type()) {
            case 94: {
                long id = r.l();
                String gameName = r.s();
                UUID from = r.u();
                String name = r.s();
                if (!"sketch".equals(gameName) || ThePhoneMod.data.blocked.containsKey(from)) {
                    return;
                }

                invites.removeIf(i -> i.room() == id || System.currentTimeMillis() - i.at() > 600000L);
                invites.add(new Invite(id, from, name, System.currentTimeMillis()));
                ThePhoneMod.ui()
                    .notifications
                    .post(Notifications.Kind.GAME, name + " invited you to Guess the Drawing", "Open Sketch in Games to join", "sketch:" + id);
                ThePhoneMod.playMessage();
                break;
            }
            case 95: {
                long id = r.l();
                r.s();
                UUID h = r.u();
                boolean st = r.z();
                if (id != room) {
                    return;
                }

                host = h;
                Map<UUID, String> now = new LinkedHashMap<>();

                for (int n = r.i(); n > 0; n--) {
                    now.put(r.u(), r.s());
                }

                if (!started) {
                    players.clear();
                    players.putAll(now);
                } else {
                    UUID drawerBefore = drawer();
                    players.keySet().retainAll(now.keySet());
                    if (players.size() < 2) {
                        gameOver = true;
                    } else if (drawerBefore != null && !players.containsKey(drawerBefore) && revealText == null) {
                        finishRound();
                    }
                }
                break;
            }
            case 96: {
                long id = r.l();
                long s = r.l();
                if (id != room) {
                    return;
                }

                Map<UUID, String> order = new LinkedHashMap<>();

                for (int n = r.i(); n > 0; n--) {
                    order.put(r.u(), r.s());
                }

                players.clear();
                players.putAll(order);
                wins.clear();

                for (UUID u : players.keySet()) {
                    wins.put(u, 0);
                }

                seed = s;
                round = 0;
                rounds = Math.min(8, players.size() * (players.size() <= 2 ? 3 : (players.size() <= 4 ? 2 : 1)));
                roundStart = System.currentTimeMillis();
                revealText = null;
                clearDrawing();
                guesses.clear();
                gameOver = false;
                started = true;
                ThePhoneMod.ui().onSketchStarted();
                break;
            }
            case 97: {
                long id = r.l();
                UUID from = r.u();
                byte[] data = r.b();
                if (id != room) {
                    return;
                }

                onData(from, data);
                break;
            }
            case 98: {
                long id = r.l();
                String reason = r.s();
                invites.removeIf(i -> i.room() == id);
                if (id != room) {
                    return;
                }

                if (started && !gameOver) {
                    gameOver = true;
                } else if (!started) {
                    if (!reason.isEmpty()) {
                        ThePhoneMod.ui().toast(reason);
                    }

                    reset();
                }
            }
        }
    }

    private static void onData(UUID from, byte[] data) throws IOException {
        if (started && players.containsKey(from)) {
            Proto.Reader d = new Proto.Frame((byte)0, data).reader();
            int type = d.i();
            switch (type) {
                case 1:
                case 5:
                case 6:
                case 7:
                    if (from.equals(drawer()) && revealText == null) {
                        applyDraw(type, d);
                    }
                    break;
                case 2:
                    String t = d.s();
                    if (from.equals(drawer()) || revealText != null || t.isBlank()) {
                        return;
                    }

                    addGuess(from, players.getOrDefault(from, "?"), t.length() > 32 ? t.substring(0, 32) : t);
                    break;
                case 3:
                    int rd = d.i();
                    if (from.equals(drawer()) && rd == round) {
                        finishRound();
                    }
                    break;
                case 4:
                    if (from.equals(drawer())) {
                        applyDraw(type, d);
                    }
            }
        }
    }

    public static void debugReceive(UUID from, byte[] data) {
        try {
            onData(from, data);
        } catch (IOException e) {
            ThePhoneMod.LOG.warn("The Phone Mod: sketch debugReceive", e);
        }
    }

    public static void onRelayLost() {
        if (started) {
            gameOver = true;
        }

        invites.clear();
    }

    public static void debugStart(long s, Map<UUID, String> order) {
        room = 42L;
        host = order.keySet().iterator().next();
        players.clear();
        players.putAll(order);
        wins.clear();

        for (UUID u : players.keySet()) {
            wins.put(u, 0);
        }

        seed = s;
        round = 0;
        rounds = 3;
        roundStart = System.currentTimeMillis();
        revealText = null;
        clearDrawing();
        guesses.clear();
        gameOver = false;
        started = true;
    }

    public static void debugGuess(UUID from, String name, String text) {
        addGuess(from, name, text);
    }

    public static void debugFinish() {
        finishRound();
    }

    public record Guess(UUID from, String name, String text, float closeness, long at) {
    }

    public record Invite(long room, UUID from, String name, long at) {
    }

    public record Stroke(int kind, int color, int width, int[] points, int seed) {
        public Stroke(int color, int width, int[] points) {
            this(0, color, width, points, 0);
        }
    }
}
