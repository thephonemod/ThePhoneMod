package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.compat.PhoneSounds;
import dev.thephonemod.games.Battle;
import dev.thephonemod.games.CardsOnline;
import dev.thephonemod.games.ChessOnline;
import dev.thephonemod.games.FourOnline;
import dev.thephonemod.games.Rewards;
import dev.thephonemod.games.Sketch;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.Photos;
import dev.thephonemod.media.Wallpaper;
import dev.thephonemod.net.RelayClient;
import dev.thephonemod.tools.Alarms;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

abstract class HomeScreens extends LockScreens {
    static final class Item {
        final String id;
        String name;
        final List<String> apps = new ArrayList<>();

        Item(String id, String name) {
            this.id = id;
            this.name = name;
        }

        boolean folder() {
            return this.name != null;
        }

        String key() {
            return this.folder() ? "=" + this.id : this.apps.get(0);
        }
    }

    private static final long HOLD_MS = 420L;
    private static final long MERGE_MS = 280L;
    private static final long EDGE_MS = 550L;
    private static final long SHUFFLE_MS = 190L;
    final PhoneUiBase.Field folderNameField = new PhoneUiBase.Field(14);
    private List<Item> layout;
    private String layoutText;
    private final Spring pageX = new Spring(0.0F, 260.0F, 0.85F);
    private final Map<String, float[]> spots = new HashMap<>();
    private final Map<String, Spring> squish = new HashMap<>();
    private long lastFrame;
    private float dt;
    private int lastWidth;
    private boolean down;
    private boolean paging;
    private boolean moved;
    private long downAt;
    private float downX;
    private float downY;
    private float pageFrom;
    private float lastDragX;
    private long lastDragAt;
    private float flick;
    boolean homeEditing;
    private String dragKey;
    private String dragFrom;
    private float dragX;
    private float dragY;
    private float grabX;
    private float grabY;
    private int dropAt = -1;
    private int wantDrop = -1;
    private long wantSince;
    private String mergeKey;
    private long mergeSince;
    private long edgeSince;
    private String openFolder;
    private final Spring folderT = new Spring(0.0F, 260.0F, 0.86F);
    private float[] folderFrom;
    private int[] folderRect;
    private int folderDropAt = -1;
    private final Spring zoom = new Spring(0.0F, 230.0F, 0.95F);
    private boolean opening;
    private boolean closing;
    private float[] zoomRect;
    private PhoneUi.HomeApp zoomApp;

    static PhoneUi.HomeApp appOf(String key) {
        for (PhoneUi.HomeApp a : PhoneUi.HOME_APPS) {
            if (a.key().equals(key)) {
                return a;
            }
        }

        return null;
    }

    private static boolean hidden(String key) {
        return Config.homeHidden.contains(key) && !key.equals("settings");
    }

    private static String cleanName(String s) {
        return s.replaceAll("[;:|=~]", "").strip();
    }

    private List<Item> layout() {
        String text = Config.opt("home.layout", "");
        if (this.layout != null && text.equals(this.layoutText)) {
            return this.layout;
        }

        List<Item> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        for (String part : text.isEmpty() ? Config.homeOrder.split(",") : text.split(";")) {
            part = part.strip();
            if (part.startsWith("=") && part.indexOf('~') > 0 && part.indexOf(':') > part.indexOf('~')) {
                int tilde = part.indexOf('~');
                int colon = part.indexOf(':');
                Item f = new Item(part.substring(1, tilde), part.substring(tilde + 1, colon));

                for (String k : part.substring(colon + 1).split("\\|")) {
                    if (appOf(k) != null && seen.add(k)) {
                        f.apps.add(k);
                    }
                }

                if (!f.apps.isEmpty()) {
                    out.add(f);
                }
            } else if (appOf(part) != null && seen.add(part)) {
                Item a = new Item(part, null);
                a.apps.add(part);
                out.add(a);
            }
        }

        boolean fresh = seen.isEmpty();

        for (PhoneUi.HomeApp a : PhoneUi.HOME_APPS) {
            if (seen.add(a.key())) {
                Item i = new Item(a.key(), null);
                i.apps.add(a.key());
                if (!fresh && a.near() != null) {
                    int at = -1;

                    for (int n = 0; n < out.size(); n++) {
                        if (out.get(n).apps.contains(a.near())) {
                            at = n;
                        }
                    }

                    out.add(at < 0 ? out.size() : at + 1, i);
                } else {
                    out.add(i);
                }
            }
        }

        this.layout = out;
        this.layoutText = text;
        return out;
    }

    private void saveLayout() {
        StringBuilder b = new StringBuilder();
        StringBuilder flat = new StringBuilder();

        for (Item i : this.layout) {
            b.append(b.isEmpty() ? "" : ";");
            b.append(i.folder() ? "=" + i.id + "~" + i.name + ":" + String.join("|", i.apps) : i.apps.get(0));

            for (String k : i.apps) {
                flat.append(flat.isEmpty() ? "" : ",").append(k);
            }
        }

        this.layoutText = b.toString();
        Config.homeOrder = flat.toString();
        Config.put("home.layout", this.layoutText);
    }

    void resetLayout() {
        Config.homeOrder = "";
        Config.homeHidden.clear();
        Config.drop("home.layout");
        Config.save();
        this.layout = null;
        this.homePage = 0;
        this.spots.clear();
    }

    private List<String> shown(Item f) {
        List<String> out = new ArrayList<>();

        for (String k : f.apps) {
            if (!hidden(k)) {
                out.add(k);
            }
        }

        return out;
    }

    private List<Item> visible() {
        List<Item> out = new ArrayList<>();

        for (Item i : this.layout()) {
            if (!this.shown(i).isEmpty()) {
                out.add(i);
            }
        }

        return out;
    }

    private Item find(String key) {
        for (Item i : this.layout()) {
            if (i.key().equals(key)) {
                return i;
            }
        }

        return null;
    }

    int homeAppCount() {
        return this.visible().size();
    }

    int[] homeGrid() {
        int cols = Config.homeColumns;
        int icon = cols == 4 ? Math.min(24, (this.sw - 34) / 4) : Math.min(30, (this.sw - 40) / 3);
        int gap = (this.sw - icon * cols) / (cols + 1);
        int top = this.sy + (Config.homeClock == 0 ? 66 : (Config.homeClock == 1 ? 34 : 18));
        int rowH = icon + (Config.homeLabels ? 17 : 7);
        int rows = Math.max(1, (this.sy + this.sh - 18 - top) / rowH);
        return new int[]{icon, gap, top, rowH, rows, cols};
    }

    int homePages() {
        int[] grid = this.homeGrid();
        int per = grid[4] * grid[5];
        return Math.max(1, (this.visible().size() + per - 1) / per);
    }

    void homeTurn(int by) {
        int to = Math.max(0, Math.min(this.homePages() - 1, this.homePage + by));
        if (to != this.homePage) {
            PhoneSounds.play(PhoneSounds.Kind.TICK);
        } else if (by != 0) {
            this.pageX.impulse(by * this.sw * 1.6F);
        }

        this.homePage = to;
        this.pageX.to(to * this.sw);
    }

    private static float[] slot(int n, int[] grid, int sw) {
        int per = grid[4] * grid[5];
        int page = n / per;
        int i = n % per;
        return new float[]{page * sw + grid[1] + i % grid[5] * (grid[0] + grid[1]), grid[2] + i / grid[5] * grid[3]};
    }

    float[] finger() {
        if (HandPhone.handMode()) {
            return PhoneUi.debugPhoneMouse != null ? PhoneUi.debugPhoneMouse : HandPhone.toPhone(this.lastMouseX, this.lastMouseY);
        } else {
            return new float[]{this.lastMouseX, this.lastMouseY};
        }
    }

    void homePress(double x, double y) {
        this.down = true;
        this.paging = false;
        this.moved = false;
        this.downAt = System.currentTimeMillis();
        this.downX = (float)x;
        this.downY = (float)y;
        this.pageFrom = this.pageX.value();
        this.lastDragX = (float)x;
        this.lastDragAt = System.nanoTime();
        this.flick = 0.0F;
        String k = this.keyAt(this.downX, this.downY);
        if (k != null) {
            this.squish.computeIfAbsent(k, q -> new Spring(1.0F, 400.0F, 0.45F)).to(0.84F);
        }

        if (this.homeEditing && k != null) {
            this.downAt -= HOLD_MS - 90L;
        }
    }

    private void homeFinger() {
        if (this.app != PhoneUiBase.App.HOME) {
            this.letGo();
            return;
        }

        if (!this.down) {
            return;
        }

        if (!this.leftHeld) {
            this.homeRelease();
            return;
        }

        float[] p = this.finger();
        if (p == null) {
            return;
        }

        float dx = p[0] - this.downX;
        float dy = p[1] - this.downY;
        if (Math.abs(dx) > 4.0F || Math.abs(dy) > 4.0F) {
            this.moved = true;
        }

        if (this.dragKey != null) {
            this.dragX = p[0];
            this.dragY = p[1];
            this.dragOver();
        } else if (!this.paging && System.currentTimeMillis() - this.downAt > HOLD_MS && (!this.moved || this.homeEditing)) {
            this.pickUp();
        } else if (!this.paging && this.moved && Math.abs(dx) > Math.abs(dy) && this.openFolder == null) {
            this.paging = true;
            this.unsquish();
        }

        if (this.paging) {
            long now = System.nanoTime();
            float secs = (now - this.lastDragAt) / 1.0E9F;
            if (secs > 0.004F) {
                this.flick = this.flick * 0.5F + (p[0] - this.lastDragX) / secs * 0.5F;
                this.lastDragX = p[0];
                this.lastDragAt = now;
            }

            float want = this.pageFrom - dx;
            float max = (this.homePages() - 1) * this.sw;
            if (want < 0.0F) {
                want *= 0.35F;
            } else if (want > max) {
                want = max + (want - max) * 0.35F;
            }

            this.pageX.snap(want);
        }
    }

    boolean homeRelease() {
        if (!this.down) {
            return false;
        }

        this.down = false;
        this.unsquish();
        if (this.dragKey != null) {
            this.dropIt();
            return true;
        }

        if (this.paging) {
            this.paging = false;
            float page = this.pageX.value() / Math.max(1, this.sw);
            int start = Math.round(this.pageFrom / Math.max(1, this.sw));
            int to = Math.round(page);
            if (Math.abs(this.flick) > 90.0F) {
                to = start + (this.flick < 0.0F ? 1 : -1);
            } else if (to == start && Math.abs(page - start) * this.sw >= PhoneUi.SWIPE) {
                to = start + (page > start ? 1 : -1);
            }

            to = Math.max(0, Math.min(this.homePages() - 1, to));
            if (to != this.homePage) {
                PhoneSounds.play(PhoneSounds.Kind.TICK);
            }

            this.homePage = to;
            this.pageX.to(to * this.sw);
            return true;
        }

        return false;
    }

    private void unsquish() {
        for (Spring s : this.squish.values()) {
            s.to(1.0F);
        }
    }

    private void letGo() {
        if (this.down || this.dragKey != null) {
            this.down = false;
            this.paging = false;
            this.dragKey = null;
            this.dropAt = -1;
            this.mergeKey = null;
            this.unsquish();
        }
    }

    private String keyAt(float x, float y) {
        int icon = this.homeGrid()[0];
        if (this.openFolder != null) {
            for (Map.Entry<String, float[]> e : this.folderSpots.entrySet()) {
                float[] s = e.getValue();
                if (x >= s[0] - 2 && x < s[0] + icon + 2 && y >= s[1] - 2 && y < s[1] + icon + 10) {
                    return e.getKey();
                }
            }

            return null;
        }

        for (Item i : this.visible()) {
            float[] s = this.spots.get(i.key());
            if (s != null) {
                float sx0 = this.sx + s[0] - this.pageX.value();
                if (x >= sx0 - 2 && x < sx0 + icon + 2 && y >= s[1] - 2 && y < s[1] + icon + 10) {
                    return i.key();
                }
            }
        }

        return null;
    }

    private void pickUp() {
        String k = this.keyAt(this.downX, this.downY);
        if (!this.homeEditing) {
            this.homeEditing = true;
            PhoneSounds.play(PhoneSounds.Kind.GRAB);
        }

        if (k == null) {
            this.down = false;
            return;
        }

        float[] s = this.openFolder != null ? this.folderSpots.get(k) : this.spots.get(k);
        float x = this.openFolder != null ? s[0] : this.sx + s[0] - this.pageX.value();
        this.dragKey = k;
        this.dragFrom = this.openFolder;
        this.grabX = this.downX - x;
        this.grabY = this.downY - s[1];
        this.dragX = this.downX;
        this.dragY = this.downY;
        this.edgeSince = 0L;
        this.mergeKey = null;
        this.dropAt = -1;
        this.wantDrop = -1;
        this.folderDropAt = -1;
        this.squish.computeIfAbsent(k, q -> new Spring(1.0F, 400.0F, 0.45F)).to(1.12F);
    }

    private void dragOver() {
        int[] grid = this.homeGrid();
        int icon = grid[0];
        float cx = this.dragX - this.grabX + icon / 2.0F;
        float cy = this.dragY - this.grabY + icon / 2.0F;
        if (this.dragFrom != null && this.openFolder != null) {
            int[] r = this.folderRect;
            if (r != null && (cx < r[0] - 4 || cx > r[0] + r[2] + 4 || cy < r[1] - 4 || cy > r[1] + r[3] + 4)) {
                Item f = this.find(this.dragFrom);
                if (f != null) {
                    f.apps.remove(this.dragKey);
                    Item a = new Item(this.dragKey, null);
                    a.apps.add(this.dragKey);
                    this.layout().add(this.layout().indexOf(f) + 1, a);
                    this.spots.put(this.dragKey, new float[]{this.dragX - this.grabX - this.sx + this.pageX.value(), this.dragY - this.grabY});
                    this.tidy(f);
                }

                this.dragFrom = null;
                this.shutFolder();
            } else if (r != null) {
                int cols = 3;
                int cell = (r[2] - 8) / cols;
                int col = Math.max(0, Math.min(cols - 1, (int)((cx - r[0] - 4) / cell)));
                int row = Math.max(0, (int)((cy - r[1] - 20) / (icon + 13)));
                Item f = this.find(this.dragFrom);
                this.folderDropAt = f == null ? -1 : Math.min(this.shown(f).size() - 1, row * cols + col);
            }

            return;
        }

        long now = System.currentTimeMillis();
        int edge = this.dragX < this.sx + 7 ? -1 : (this.dragX > this.sx + this.sw - 7 ? 1 : 0);
        if (edge != 0) {
            if (this.edgeSince == 0L) {
                this.edgeSince = now;
            } else if (now - this.edgeSince > EDGE_MS) {
                this.edgeSince = now + 250L;
                this.homeTurn(edge);
            }

            return;
        }

        this.edgeSince = 0L;
        List<Item> others = this.visible();
        others.removeIf(i -> i.key().equals(this.dragKey));
        int per = grid[4] * grid[5];
        int col = Math.max(0, Math.min(grid[5] - 1, (int)((cx - this.sx - grid[1] / 2.0F) / (icon + grid[1]))));
        int row = Math.max(0, Math.min(grid[4] - 1, (int)((cy - grid[2] + 4) / grid[3])));
        int at = this.homePage * per + row * grid[5] + col;
        float[] c = slot(at, grid, this.sw);
        float ox = cx - (this.sx + c[0] - this.homePage * this.sw + icon / 2.0F);
        float oy = cy - (c[1] + icon / 2.0F);
        int gapAt = this.dropAt < 0 ? others.size() : this.dropAt;
        int idx = at == gapAt ? -1 : (at > gapAt ? at - 1 : at);
        Item under = idx >= 0 && idx < others.size() ? others.get(idx) : null;
        boolean app = !this.dragKey.startsWith("=");
        if (under != null && app && Math.abs(ox) < icon * 0.42F && Math.abs(oy) < icon * 0.45F) {
            if (!under.key().equals(this.mergeKey)) {
                this.mergeKey = under.key();
                this.mergeSince = now;
            }
        } else {
            this.mergeKey = null;
            int want = Math.min(at, others.size());
            if (want != this.wantDrop) {
                this.wantDrop = want;
                this.wantSince = now;
            } else if (this.dropAt != want && (under == null || now - this.wantSince > SHUFFLE_MS)) {
                this.dropAt = want;
            }
        }
    }

    private boolean merging() {
        return this.mergeKey != null && System.currentTimeMillis() - this.mergeSince > MERGE_MS;
    }

    private void dropIt() {
        String k = this.dragKey;
        this.dragKey = null;
        PhoneSounds.play(PhoneSounds.Kind.DROP);
        Spring sq = this.squish.get(k);
        if (sq != null) {
            sq.to(1.0F);
        }

        int[] grid = this.homeGrid();
        List<Item> all = this.layout();
        if (this.dragFrom != null) {
            Item f = this.find(this.dragFrom);
            if (f != null && this.folderDropAt >= 0) {
                f.apps.remove(k);
                f.apps.add(Math.min(this.folderDropAt, f.apps.size()), k);
            }

            this.folderSpots.put(k, new float[]{this.dragX - this.grabX, this.dragY - this.grabY});
        } else {
            this.spots.put(k, new float[]{this.dragX - this.grabX - this.sx + this.pageX.value(), this.dragY - this.grabY});
            Item me = this.find(k);
            Item into = this.merging() ? this.find(this.mergeKey) : null;
            if (me != null && into != null) {
                all.remove(me);
                if (into.folder()) {
                    into.apps.addAll(me.apps);
                } else {
                    Item f = new Item(Long.toString(System.currentTimeMillis(), 36), folderName(into.apps.get(0), k));
                    f.apps.addAll(into.apps);
                    f.apps.addAll(me.apps);
                    all.set(all.indexOf(into), f);
                    this.spots.put(f.key(), this.spots.getOrDefault(into.key(), new float[]{0, 0}).clone());
                    Rewards.count("folders");
                    this.showFolder(f);
                    this.folderNameField.set(f.name);
                    this.focused = this.folderNameField;
                }
            } else if (me != null && this.dropAt >= 0) {
                List<Item> seen = this.visible();
                seen.remove(me);
                all.remove(me);
                if (this.dropAt >= seen.size()) {
                    all.add(me);
                } else {
                    all.add(all.indexOf(seen.get(this.dropAt)), me);
                }
            }
        }

        this.dropAt = -1;
        this.folderDropAt = -1;
        this.mergeKey = null;
        this.dragFrom = null;
        this.saveLayout();
        int pages = this.homePages();
        if (this.homePage >= pages) {
            this.homePage = pages - 1;
            this.pageX.to(this.homePage * this.sw);
        }
    }

    private void tidy(Item f) {
        if (f.folder() && f.apps.size() <= 1) {
            int at = this.layout().indexOf(f);
            this.layout().remove(f);
            if (!f.apps.isEmpty()) {
                Item a = new Item(f.apps.get(0), null);
                a.apps.addAll(f.apps);
                this.layout().add(Math.max(0, at), a);
                this.spots.put(a.key(), this.spots.getOrDefault(f.key(), new float[]{0, 0}).clone());
            }
        }
    }

    private static String folderName(String a, String b) {
        Set<String> tools = Set.of("calculator", "notes", "clock", "settings");
        Set<String> watch = Set.of("youtube", "blockcast", "mitch", "mine", "music", "stream");
        Set<String> talk = Set.of("messages", "phone", "contacts", "facetime", "snap", "share", "blog");
        Set<String> make = Set.of("camera", "photos", "pixel", "style");
        Set<String> play = Set.of("games", "pet", "goals");
        return tools.contains(a) && tools.contains(b)
            ? "Tools"
            : (watch.contains(a) && watch.contains(b)
                ? "Watch"
                : (talk.contains(a) && talk.contains(b) ? "Friends" : (make.contains(a) && make.contains(b) ? "Create" : (play.contains(a) && play.contains(b) ? "Play" : "Folder"))));
    }

    void doneEditing() {
        this.homeEditing = false;
        this.letGo();
        this.focused = null;
    }

    private void hideApp(String key) {
        Item f = this.find(key);
        if (f != null) {
            for (String k : f.apps) {
                if (!k.equals("settings")) {
                    Config.homeHidden.add(k);
                }
            }

            Config.save();
            this.toast("Hidden. Get it back in Arrange apps");
        }
    }

    private final Map<String, float[]> folderSpots = new HashMap<>();

    private void showFolder(Item f) {
        this.openFolder = f.key();
        this.folderSpots.clear();
        float[] s = this.spots.get(f.key());
        int icon = this.homeGrid()[0];
        this.folderFrom = s == null ? null : new float[]{this.sx + s[0] - this.homePage * this.sw + icon / 2.0F, s[1] + icon / 2.0F};
        this.folderT.snap(0.0F);
        this.folderT.to(1.0F);
        this.folderNameField.set(f.name);
        PhoneSounds.play(PhoneSounds.Kind.OPEN);
    }

    void shutFolder() {
        if (this.openFolder != null && this.folderT.target() > 0.0F) {
            Item f = this.find(this.openFolder);
            if (f != null && f.folder()) {
                String n = cleanName(this.folderNameField.get());
                if (!n.isEmpty() && !n.equals(f.name)) {
                    f.name = n;
                    this.saveLayout();
                }
            }

            this.folderT.to(0.0F);
            if (this.focused == this.folderNameField) {
                this.focused = null;
            }
        }
    }

    boolean homeBack() {
        if (this.openFolder != null) {
            this.shutFolder();
            return true;
        } else if (this.homeEditing) {
            this.doneEditing();
            return true;
        } else {
            return false;
        }
    }

    private void drawFolder(Gfx g) {
        if (this.openFolder != null) {
            Item f = this.find(this.openFolder);
            float t = this.folderT.update(this.dt);
            if (f == null || !f.folder() || this.folderT.target() == 0.0F && t < 0.03F) {
                this.openFolder = null;
                this.folderRect = null;
            } else {
                List<String> apps = this.shown(f);
                String held = this.dragFrom != null ? this.dragKey : null;
                if (held != null && this.folderDropAt >= 0) {
                    apps.remove(held);
                    apps.add(Math.min(this.folderDropAt, apps.size()), held);
                }

                int icon = this.homeGrid()[0];
                int cols = 3;
                int rows = Math.max(1, (apps.size() + cols - 1) / cols);
                int w = this.sw - 10;
                int cell = (w - 8) / cols;
                int rowH = icon + 13;
                int h = Math.min(this.sh - 40, 24 + rows * rowH);
                int x = this.sx + 5;
                int y = this.sy + Math.max(20, (this.sh - h) / 2 - 6);
                this.folderRect = new int[]{x, y, w, h};
                float a = Math.max(0.0F, Math.min(1.0F, t));
                g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, Math.round(a * 130.0F) << 24);
                this.hits.clear();
                this.hit(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, this::shutFolder);
                this.hit(x, y, x + w, y + h, () -> {});
                float s = 0.25F + 0.75F * t;
                float ox = this.folderFrom == null ? x + w / 2.0F : this.folderFrom[0];
                float oy = this.folderFrom == null ? y + h / 2.0F : this.folderFrom[1];
                float mx = ox + (x + w / 2.0F - ox) * t;
                float my = oy + (y + h / 2.0F - oy) * t;
                g.push(mx - (x + w / 2.0F) * s, my - (y + h / 2.0F) * s, s);
                roundRect(g, x, y + 1, w, h, 9, 0x66000000);
                roundRect(g, x, y, w, h, 9, 0xF02A2A33);
                if (this.homeEditing || this.focused == this.folderNameField) {
                    this.field(g, this.folderNameField, x + 6, y + 4, w - 12, 13, "Folder name");
                } else {
                    this.centered(g, "§l" + this.ellipsize(f.name, w - 12), x + w / 2, y + 7, -1);
                    this.hit(x + 6, y + 4, x + w - 6, y + 17, () -> this.focused = this.folderNameField);
                }

                for (int i = 0; i < apps.size(); i++) {
                    String k = apps.get(i);
                    float tx = x + 4 + i % cols * cell + (cell - icon) / 2.0F;
                    float ty = y + 21 + i / cols * rowH;
                    float[] at = this.glide(this.folderSpots, k, tx, ty);
                    PhoneUi.HomeApp app = appOf(k);
                    if (app != null && !k.equals(held)) {
                        this.drawItemIcon(g, null, k, at[0], at[1], icon, i);
                        if (Config.homeLabels) {
                            this.label(g, app.name(), at[0] + icon / 2.0F, at[1] + icon + 3, cell - 2);
                        }

                        int bx = Math.round(tx);
                        int by = Math.round(ty);
                        if (!this.homeEditing && t > 0.6F) {
                            this.hit(bx - 2, by - 2, bx + icon + 2, by + icon + 11, () -> this.launch(app, new float[]{bx, by, icon}));
                        }
                    }
                }

                g.pop();
                if (this.folderT.target() == 0.0F) {
                    this.hits.clear();
                }
            }
        }
    }

    private float[] glide(Map<String, float[]> where, String key, float tx, float ty) {
        float[] at = where.get(key);
        if (at == null) {
            at = new float[]{tx, ty};
            where.put(key, at);
        } else {
            float k = 1.0F - (float)Math.exp(-this.dt * 16.0F);
            at[0] += (tx - at[0]) * k;
            at[1] += (ty - at[1]) * k;
            if (Math.abs(tx - at[0]) < 0.05F && Math.abs(ty - at[1]) < 0.05F) {
                at[0] = tx;
                at[1] = ty;
            }
        }

        return at;
    }

    void homeFrame() {
        long now = System.nanoTime();
        this.dt = this.lastFrame == 0L ? 0.016F : Math.min(0.1F, (now - this.lastFrame) / 1.0E9F);
        this.lastFrame = now;
        if (this.lastWidth != this.sw * 31 + Config.homeColumns) {
            this.lastWidth = this.sw * 31 + Config.homeColumns;
            this.pageX.snap(this.homePage * this.sw);
            this.spots.clear();
        }

        this.homeFinger();
        if (!this.paging) {
            this.pageX.to(this.homePage * this.sw);
        }

        this.pageX.update(this.dt);
        for (Spring s : this.squish.values()) {
            s.update(this.dt);
        }

        this.squish.values().removeIf(s -> s.target() == 1.0F && s.resting(0.002F));
    }

    void drawWallpaper(Gfx g, boolean shade) {
        Images.LiveTexture wall = Wallpaper.texture();
        if (wall != null) {
            float s = Math.max((float)this.sw / wall.width, (float)this.sh / wall.height);
            int rw = Math.round(this.sw / s);
            int rh = Math.round(this.sh / s);
            g.image(wall.id, this.sx, this.sy, this.sw, this.sh, (wall.width - rw) / 2, (wall.height - rh) / 2, rw, rh, wall.width, wall.height);
            if (shade) {
                g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + 70, 855638016);
            }
        } else {
            PhoneUiBase.HomeTheme t = HOME_THEMES[Config.homeTheme % HOME_THEMES.length];
            LightGfx.raw(g, () -> {
                for (int i = 0; i < 16; i++) {
                    int inset = i != 0 && i != 15 ? 0 : 3;
                    g.fill(
                        this.sx + inset,
                        this.sy + this.sh * i / 16,
                        this.sx + this.sw - inset,
                        this.sy + this.sh * (i + 1) / 16,
                        lerpColor(t.top(), t.bottom(), i / 15.0F)
                    );
                }
            });
        }
    }

    private void label(Gfx g, String name, float cx, float y, int room) {
        float ts = Math.min(0.75F, (float)room / Math.max(1, this.font().width(name)));
        g.textScaled(name, cx - this.font().width(name) * ts / 2.0F, y, ts, -1);
    }

    private void drawAppFace(Gfx g, PhoneUi.HomeApp a, int icon) {
        if (a.app() == PhoneUiBase.App.GAMES) {
            this.drawFolderIcon(g, 0, 0, icon);
        } else if (a.app() == PhoneUiBase.App.WEB) {
            this.appIcon(g, 0, 0, icon, a.color());
            Symbols.ps = (float)Math.max(1.0, net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale());
            Symbols.compass(g, icon / 2.0F, icon / 2.0F, icon * 0.86F, Math.round(255.0F * this.iconFade));
        } else {
            this.appIcon(g, 0, 0, icon, a.color());
            Icons.centered(g, a.glyph(), icon / 2.0F, icon / 2.0F, Math.round(icon * 0.6F), this.faded(a.dark() ? 0xFF3A2A00 : -1));
        }
    }

    private void drawItemIcon(Gfx g, Item folder, String key, float x, float y, int icon, int n) {
        Spring q = this.squish.get(key);
        float s = q == null ? 1.0F : q.value();
        float wx = 0.0F;
        float wy = 0.0F;
        if (this.homeEditing && !key.equals(this.dragKey)) {
            double t = System.nanoTime() / 1.0E9;
            wx = (float)Math.sin(t * 15.0 + n * 1.9) * 0.55F;
            wy = (float)Math.cos(t * 13.0 + n * 2.7) * 0.4F;
        }

        boolean target = this.merging() && key.equals(this.mergeKey);
        if (target) {
            s *= 1.1F;
        }

        g.push(x + wx + icon * (1.0F - s) / 2.0F, y + wy + icon * (1.0F - s) / 2.0F, s);
        this.iconFade = Config.homeIconOpacity / 100.0F;
        int badge = 0;
        if (folder != null && folder.folder()) {
            roundRect(g, 0, 0, icon, icon, 8, this.faded(target ? 0xAAFFFFFF : 0x66FFFFFF));
            roundRect(g, 1, 1, icon - 2, icon - 2, 7, this.faded(0x44202028));
            List<String> apps = this.shown(folder);
            int m = Math.max(2, icon / 10);
            float cell = (icon - m * 3) / 2.0F;

            for (int i = 0; i < apps.size(); i++) {
                PhoneUi.HomeApp a = appOf(apps.get(i));
                if (a != null) {
                    badge += badgeOf(a.app());
                    if (i < 4) {
                        g.push(m + i % 2 * (cell + m), m + i / 2 * (cell + m), cell / icon);
                        this.drawAppFace(g, a, icon);
                        g.pop();
                    }
                }
            }
        } else {
            PhoneUi.HomeApp a = appOf(key);
            if (a != null) {
                if (target) {
                    roundRect(g, -3, -3, icon + 6, icon + 6, 9, 0x88FFFFFF);
                }

                this.drawAppFace(g, a, icon);
                badge = badgeOf(a.app());
            }
        }

        this.iconFade = 1.0F;
        if (badge > 0) {
            circle(g, icon - 2, 2, 6, 0xFFFF3B30);
            this.centeredScaled(g, badge > 9 ? "9+" : String.valueOf(badge), icon - 2, -1, 0.75F, -1);
        }

        g.pop();
        if (this.homeEditing && this.openFolder == null && !key.equals("settings") && !key.equals(this.dragKey) && !(folder != null && folder.folder())) {
            int cx = Math.round(x) + 2;
            int cy = Math.round(y) + 2;
            circle(g, cx, cy, 5, 0xFFD9D9E0);
            g.fill(cx - 2, cy, cx + 2, cy + 1, 0xFF303038);
        }
    }

    static int badgeOf(PhoneUiBase.App target) {
        return switch (target) {
            case CONTACTS -> ThePhoneMod.data.requests().size();
            case GAMES -> Battle.invites.size() + ChessOnline.invites.size() + FourOnline.invites.size() + CardsOnline.invites.size() + Sketch.invites.size();
            case MESSAGES -> ThePhoneMod.data.totalUnread();
            case CLOCK -> Alarms.ringing() != null ? 1 : 0;
            default -> 0;
        };
    }

    void drawHome(Gfx g) {
        this.drawWallpaper(g, Config.homeClock != 2 && Config.homeClockShade);
        if (Config.homeClock == 0 && this.homeEditing) {
            this.centeredScaled(g, "Edit home", this.sx + this.sw / 2, this.sy + 32, 1.2F, -1);
            this.centeredScaled(g, "Drag to move. Drop an app on", this.sx + this.sw / 2, this.sy + 46, 0.6F, 0xDDFFFFFF);
            this.centeredScaled(g, "another to make a folder.", this.sx + this.sw / 2, this.sy + 53, 0.6F, 0xDDFFFFFF);
        } else if (Config.homeClock == 0) {
            this.centeredScaled(g, clock(), this.sx + this.sw / 2, this.sy + 20, 3.0F, -1);
            this.centered(
                g, LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.ENGLISH)), this.sx + this.sw / 2, this.sy + 47, -570425345
            );
            RelayClient r = ThePhoneMod.relay;
            String line = r.status == RelayClient.Status.ONLINE ? "@" + r.myName : r.statusText;
            this.centeredScaled(g, this.ellipsize(line, (int)((this.sw - 10) / 0.65F)), this.sx + this.sw / 2, this.sy + 57, 0.65F, -1140850689);
        } else if (Config.homeClock == 1) {
            this.centeredScaled(
                g, LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)), this.sx + this.sw / 2, this.sy + 19, 0.8F, -570425345
            );
        }

        int[] grid = this.homeGrid();
        int icon = grid[0];
        int per = grid[4] * grid[5];
        List<Item> items = this.visible();
        boolean dragging = this.dragKey != null && this.dragFrom == null;
        Item held = null;
        if (dragging) {
            for (Item i : items) {
                if (i.key().equals(this.dragKey)) {
                    held = i;
                }
            }

            items.remove(held);
        }

        int pages = this.homePages();
        this.homePage = Math.max(0, Math.min(pages - 1, this.homePage));
        float view = this.pageX.value();
        boolean still = Math.abs(view - this.homePage * this.sw) < 1.0F;
        g.scissor(this.sx, this.sy + 12, this.sx + this.sw, this.sy + this.sh);

        for (int n = 0; n < items.size(); n++) {
            Item i = items.get(n);
            int at = dragging && this.dropAt >= 0 && n >= this.dropAt ? n + 1 : n;
            float[] want = slot(at, grid, this.sw);
            float[] pos = this.glide(this.spots, i.key(), want[0], want[1]);
            float x = this.sx + pos[0] - view;
            if (!(x < this.sx - icon - 4) && !(x > this.sx + this.sw + 4)) {
                this.drawItemIcon(g, i, i.key(), x, pos[1], icon, n);
                PhoneUi.HomeApp a = i.folder() ? null : appOf(i.apps.get(0));
                String name = i.folder() ? i.name : a.name();
                if (Config.homeLabels) {
                    this.label(g, name, x + icon / 2.0F, pos[1] + icon + 3, icon + grid[1] - 2);
                }

                if (still && at / per == this.homePage) {
                    int hx = Math.round(this.sx + want[0] - this.homePage * this.sw);
                    int hy = Math.round(want[1]);
                    if (!this.homeEditing || i.folder()) {
                        this.hit(hx - 2, hy - 2, hx + icon + 2, hy + icon + (Config.homeLabels ? 12 : 4), () -> {
                            if (i.folder()) {
                                this.showFolder(i);
                            } else {
                                this.launch(a, new float[]{hx, hy, icon});
                            }
                        });
                    } else if (!i.key().equals("settings")) {
                        this.hit(hx - 5, hy - 5, hx + 9, hy + 9, () -> this.hideApp(i.key()));
                    }
                }
            }
        }

        g.endScissor();
        this.drawHomePet(g, this.sy + this.sh - (pages > 1 ? 18 : 10));
        if (pages > 1) {
            int dy = this.sy + this.sh - 14;
            int dx = this.sx + this.sw / 2 - (pages - 1) * 4;

            for (int p = 0; p < pages; p++) {
                float near = Math.max(0.0F, 1.0F - Math.abs(view / this.sw - p));
                circle(g, dx + p * 8, dy, 2, Math.round(103.0F + 152.0F * near) << 24 | 0xFFFFFF);
                int page = p;
                this.hit(dx + p * 8 - 4, dy - 5, dx + p * 8 + 4, dy + 5, () -> this.homeTurn(page - this.homePage));
            }

            if (this.homePage > 0 && !this.homeEditing) {
                this.hit(this.sx, grid[2], this.sx + 5, this.sy + this.sh - 20, () -> this.homeTurn(-1));
            }

            if (this.homePage < pages - 1 && !this.homeEditing) {
                this.hit(this.sx + this.sw - 5, grid[2], this.sx + this.sw, this.sy + this.sh - 20, () -> this.homeTurn(1));
            }
        }

        if (this.homeEditing && this.openFolder == null) {
            int bx = this.sx + this.sw - 34;
            int by = this.sy + 14;
            roundRect(g, bx, by, 30, 11, 5, 0xFF2F7CF6);
            this.centeredScaled(g, "Done", bx + 15, by + 2, 0.8F, -1);
            this.hit(bx - 2, by - 2, bx + 32, by + 13, this::doneEditing);
            roundRect(g, this.sx + 4, by, 30, 11, 5, 0xAA303038);
            this.centeredScaled(g, "Apps", this.sx + 19, by + 2, 0.8F, -1);
            this.hit(this.sx + 2, by - 2, this.sx + 36, by + 13, () -> this.go(PhoneUiBase.App.HOME_EDIT));
        }

        this.drawFolder(g);
        if (this.dragKey != null) {
            this.drawItemIcon(g, held, this.dragKey, this.dragX - this.grabX, this.dragY - this.grabY, icon, 0);
        }
    }

    void launch(PhoneUi.HomeApp a, float[] from) {
        PhoneUiBase.App target = a.app();
        this.shutFolder();
        this.openFolder = null;
        this.go(target);
        if (this.app == target) {
            this.zoomRect = from;
            this.zoomApp = a;
            this.opening = true;
            this.closing = false;
            this.zoom.snap(0.0F);
            this.zoom.to(1.0F);
            PhoneSounds.play(PhoneSounds.Kind.OPEN);
        }

        this.launched(target);
    }

    void launched(PhoneUiBase.App target) {
        if (target == PhoneUiBase.App.GALLERY) {
            Photos.refresh();
        }

        if (target == PhoneUiBase.App.MINE) {
            this.openMine();
        }
    }

    @Override
    void goHome() {
        boolean away = this.app != PhoneUiBase.App.HOME;
        super.goHome();
        if (away) {
            this.shrinkToIcon();
        } else {
            this.homeBack();
            this.homeTurn(-this.homePage);
        }
    }

    @Override
    void goBack() {
        if (this.app == PhoneUiBase.App.HOME) {
            this.homeBack();
        } else {
            super.goBack();
            if (this.app == PhoneUiBase.App.HOME) {
                this.shrinkToIcon();
            }
        }
    }

    private void shrinkToIcon() {
        this.opening = false;
        if (this.zoomApp != null) {
            this.closing = true;
            this.zoom.snap(1.0F);
            this.zoom.to(0.0F);
            PhoneSounds.play(PhoneSounds.Kind.CLOSE);
        }
    }

    boolean zoomingIn() {
        if (this.opening) {
            float z = this.zoom.update(this.dt);
            if (z > 0.985F || this.app == PhoneUiBase.App.HOME) {
                this.opening = false;
            }
        }

        return this.opening;
    }

    void drawZoomIn(Gfx g, Runnable drawApp) {
        this.drawHome(g);
        this.hits.clear();
        float z = Math.min(1.0F, this.zoom.value());
        float[] r = this.zoomRect;
        float x = r[0] + (this.sx - r[0]) * z;
        float y = r[1] + (this.sy - r[1]) * z;
        float w = r[2] + (this.sw - r[2]) * z;
        float h = r[2] + (this.sh - r[2]) * z;
        float s = w / this.sw;
        g.scissor((int)Math.floor(x), (int)Math.floor(y), (int)Math.ceil(x + w), (int)Math.ceil(y + h));
        g.push(x - this.sx * s, y - this.sy * s, s);
        g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, 0xFF0F0F13);
        drawApp.run();
        g.pop();
        this.drawZoomCard(g, x, y, w, h, 1.0F - z * 2.2F);
        g.endScissor();
        this.hits.clear();
    }

    private static float icon(float w, float h) {
        return Math.max(8.0F, Math.round(Math.min(w, h) * 0.8F / 8.0F) * 8.0F);
    }

    private void drawZoomCard(Gfx g, float x, float y, float w, float h, float alpha) {
        if (alpha > 0.02F && this.zoomApp != null) {
            int a = Math.round(Math.min(1.0F, alpha) * 255.0F) << 24;
            int color = this.zoomApp.app() == PhoneUiBase.App.GAMES ? 0x55555F : this.zoomApp.color() & 0xFFFFFF;
            g.fill((int)x, (int)y, (int)Math.ceil(x + w), (int)Math.ceil(y + h), a | color);
            if (this.zoomApp.app() == PhoneUiBase.App.WEB) {
                Symbols.compass(g, x + w / 2.0F, y + h / 2.0F, icon(w, h), a >>> 24);
                return;
            }

            String[] glyph = this.zoomApp.glyph() == null ? Icons.GAMES : this.zoomApp.glyph();
            Icons.centered(g, glyph, x + w / 2.0F, y + h / 2.0F, Math.min(w, h) * 0.6F, a | 0xFFFFFF);
        }
    }

    void drawZoomOut(Gfx g) {
        if (this.closing) {
            float z = this.zoom.update(this.dt);
            if (z < 0.02F || this.app != PhoneUiBase.App.HOME) {
                this.closing = false;
            } else {
                int icon = this.homeGrid()[0];
                float[] to = null;

                for (Item i : this.visible()) {
                    float[] s = this.spots.get(i.key());
                    if (s != null && i.apps.contains(this.zoomApp.key())) {
                        to = new float[]{this.sx + s[0] - this.pageX.value(), s[1], icon};
                    }
                }

                if (to == null || to[0] < this.sx - icon || to[0] > this.sx + this.sw) {
                    to = new float[]{this.sx + this.sw / 2.0F - icon / 2.0F, this.sy + this.sh * 0.6F, icon};
                }

                float x = to[0] + (this.sx - to[0]) * z;
                float y = to[1] + (this.sy - to[1]) * z;
                float w = icon + (this.sw - icon) * z;
                float h = icon + (this.sh - icon) * z;
                this.drawZoomCard(g, x, y, w, h, Math.min(1.0F, z * 1.6F));
            }
        }
    }

    @Override
    boolean submitExtra(PhoneUiBase.Field f) {
        if (f == this.folderNameField) {
            this.focused = null;
            Item i = this.openFolder == null ? null : this.find(this.openFolder);
            String n = cleanName(f.get());
            if (i != null && !n.isEmpty()) {
                i.name = n;
                this.saveLayout();
            }

            return true;
        } else {
            return super.submitExtra(f);
        }
    }

    void drawHomeEdit(Gfx g) {
        int top = this.header(g, "Arrange apps", true);
        int bottom = this.sy + this.sh - 26;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 4 - this.scroll;
        this.button(g, this.sx + 5, y, this.sw - 10, 14, "Move apps and make folders", 0xFF2F7CF6, -1, () -> {
            super.goHome();
            this.homeEditing = true;
        });
        y += 18;

        for (String l : this.wrap("Or hold any icon on the home screen, then drag it. Drop one app on another to make a folder.", (int)((this.sw - 14) / 0.6F))) {
            g.textScaled(l, this.sx + 7, y, 0.6F, MUTED);
            y += 7;
        }

        y += 4;

        for (PhoneUi.HomeApp a : PhoneUi.HOME_APPS) {
            boolean off = hidden(a.key());
            int h = 18;
            roundRect(g, this.sx + 4, y, this.sw - 8, h, 5, CARD);
            g.push(this.sx + 7, y + 2, 14 / 30.0F);
            this.drawAppFace(g, a, 30);
            g.pop();
            g.textScaled(this.ellipsize(a.name(), (int)((this.sw - 58) / 0.75F)), this.sx + 26, y + 6, 0.75F, off ? DIM : -1);
            if (!a.key().equals("settings")) {
                int bx = this.sx + this.sw - 28;
                roundRect(g, bx, y + 4, 19, 10, 5, off ? 0xFF3A3A3C : GREEN);
                circle(g, off ? bx + 5 : bx + 14, y + 9, 4, -1);
                this.hit(this.sx + 4, y, this.sx + this.sw - 4, y + h, () -> {
                    if (!Config.homeHidden.remove(a.key())) {
                        Config.homeHidden.add(a.key());
                        PhoneSounds.play(PhoneSounds.Kind.OFF);
                    } else {
                        PhoneSounds.play(PhoneSounds.Kind.ON);
                    }

                    Config.save();
                });
            }

            y += h + 3;
        }

        g.endScissor();
        int content = y + this.scroll - top;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
        this.button(g, this.sx + 5, this.sy + this.sh - 22, this.sw - 10, 12, "Reset to the usual layout", 0xFF2C2C33, 0xFF9A9AA4, () -> {
            this.resetLayout();
            this.toast("Home screen reset");
        });
    }

    public String debugLayout() {
        this.layout();
        return this.layoutText + " | page " + this.homePage + "/" + this.homePages() + " editing " + this.homeEditing + " drag " + this.dragKey + " folder " + this.openFolder;
    }

    public float[] debugIconAt(String key) {
        float[] s = this.openFolder != null ? this.folderSpots.get(key) : this.spots.get(key);
        int icon = this.homeGrid()[0];
        return s == null ? null : new float[]{(this.openFolder != null ? s[0] - this.sx : s[0] - this.pageX.value()) + icon / 2.0F, s[1] - this.sy + icon / 2.0F};
    }

    static boolean inCall() {
        return ThePhoneMod.calls.state() != CallManager.State.NONE;
    }

    static boolean phoneOut() {
        return Compat.phoneOpen();
    }
}
