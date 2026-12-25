package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.call.Ringtones;
import dev.thephonemod.chat.Rich;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.compat.PhoneFonts;
import dev.thephonemod.media.Avatars;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.Photos;
import dev.thephonemod.media.WebView;
import dev.thephonemod.net.Blog;
import dev.thephonemod.net.Share;
import dev.thephonemod.proto.ChatFilter;
import dev.thephonemod.video.Clip;
import java.net.URI;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

abstract class PhoneUiBase {
    static final int WHITE = -1;
    static final int MUTED = 0xFF9A9AA4;
    static final int DIM = 0xFF5E5E68;
    static final int BG = 0xFF0F0F13;
    static final int CARD = 0xFF1C1C22;
    static final int LINE = 0xFF2A2A32;
    static final int BLUE = 0xFF2F7CF6;
    static final int GREEN = 0xFF34C759;
    static final int RED = 0xFFFF3B30;
    static final int GRAY_BUBBLE = 0xFF2C2C33;
    static final HomeTheme[] HOME_THEMES = new HomeTheme[]{
        new HomeTheme("Dusk", 0xFF2B1B5A, 0xFF0B4F6C),
        new HomeTheme("Ocean", 0xFF0A2E5C, 0xFF0F8A8A),
        new HomeTheme("Forest", 0xFF123D22, 0xFF4E7A2A),
        new HomeTheme("Sunset", 0xFF6B1E3A, 0xFFE07A2E),
        new HomeTheme("Ember", 0xFF2A0A06, 0xFF8C2A12),
        new HomeTheme("Mint", 0xFF0F4D45, 0xFF6CC9A1),
        new HomeTheme("Night", 0xFF050509, 0xFF1C1C28)
    };
    int homePage;
    final List<Hit> hits = new ArrayList<>();
    SettingsScreens.SettingsPage settingsPage;
    boolean videoSideways;
    boolean videoFull;
    long welcomeAt;
    boolean settingsDirect;
    double clickX;
    double clickY;
    final Deque<App> back = new ArrayDeque<>();
    App app = App.HOME;
    int scroll;
    UUID chatPeer;
    String viewing;
    String photoToSend;
    boolean attachMode;
    boolean emojiPickMode;
    boolean blogPickMode;
    boolean cameraVideo;
    String blogPhoto;
    boolean confirmDelete;
    final Field relayField = new Field(128);
    final Field groupNameField = new Field(32);
    final Set<UUID> groupPicks = new LinkedHashSet<>();
    boolean confirmLeave;
    boolean volumePanel;
    boolean micPicker;
    Field focused;
    boolean confirmBlock;
    boolean photoFull;
    boolean closeFullReturns;
    String pickFor;
    int bindingAction = -1;
    String confirmBuy;
    String styleEditing;
    String toast;
    long toastUntil;
    int sx;
    int sy;
    int sw;
    int sh;
    final HoverTips tips = new HoverTips();
    String tipText;
    String popupTitle;
    List<PopItem> popup;
    int popupX;
    int popupY;
    List<String> popupReacts;
    Consumer<String> popupReact;
    String popupMine;
    int reportKind;
    long reportId;
    UUID reportAuthor;
    String reportName = "";
    String reportContent = "";
    public static volatile String lastToast = "";
    String pendingShare;
    String pendingShareLabel = "";
    String pendingSharePhoto;
    private static final int BLUE_LINK = 0xFF4D96FF;
    int captionMaxW = Integer.MAX_VALUE;
    boolean onPhone;
    boolean confirmDeletePost;
    UUID menuFor;
    private static final Map<String[], String[]> ROTATED = new IdentityHashMap<>();

    public abstract void openRingtones(UUID person);

    public boolean sidewaysVideo() {
        return this.videoSideways
            && (this.app == App.VIDEO || this.app == App.MITCH_WATCH)
            && (Compat.phoneOpen() || HandPhone.holdingOut());
    }

    public boolean fullScreenVideo() {
        return this.videoFull && (this.app == App.VIDEO || this.app == App.MITCH_WATCH) && Compat.phoneOpen();
    }

    void openPopup(String title, List<PopItem> items) {
        this.popupTitle = title;
        this.popup = items;
        this.popupReacts = null;
        this.popupReact = null;
        this.popupMine = null;
        this.popupX = (int)this.clickX;
        this.popupY = (int)this.clickY;
    }

    void openReport(int kind, long id, UUID author, String name, String content) {
        this.reportKind = kind;
        this.reportId = id;
        this.reportAuthor = author;
        this.reportName = name;
        this.reportContent = content == null ? "" : content;
        this.go(App.REPORT);
    }

    static String clean(String text) {
        List<String> f = Config.filterEntries();
        return f.isEmpty() ? text : ChatFilter.maskAny(text, f);
    }

    public void toast(String s) {
        this.toast = s;
        lastToast = s;
        this.toastUntil = System.currentTimeMillis() + 2600L;
    }

    void onLeave(App from) {
    }

    void openEditor(Clip c) {
    }

    boolean flatOverlay() {
        return false;
    }

    void drawFlatOverlay(Gfx g) {
    }

    void drawPopup(Gfx g) {
    }

    int adminRow(Gfx g, int y) {
        return y;
    }

    boolean submitExtra(Field f) {
        return false;
    }

    void openChannel(UUID id, String name) {
    }

    int feedTabs(Gfx g, int top, boolean following, int color, Runnable all, Runnable followed) {
        int w = (this.sw - 12) / 2;
        int y = top + 2;
        roundRect(g, this.sx + 5, y, this.sw - 10, 12, 6, 0xFF1C1C22);
        roundRect(g, this.sx + 6 + (following ? w : 0), y + 1, w, 10, 5, color);
        this.centeredScaled(g, "For you", this.sx + 6 + w / 2, y + 3, 0.65F, following ? 0xFF9A9AA4 : -1);
        this.centeredScaled(g, "Following", this.sx + 6 + w + w / 2, y + 3, 0.65F, following ? -1 : 0xFF9A9AA4);
        this.hit(this.sx + 5, y, this.sx + 6 + w, y + 12, all);
        this.hit(this.sx + 6 + w, y, this.sx + this.sw - 5, y + 12, followed);
        return y + 13;
    }

    public void onMinePosted(long id) {
    }

    void go(App next) {
        this.menuFor = null;
        if (next != this.app) {
            this.onLeave(this.app);
            if (next == App.CAMERA && !CallManager.inWorld()) {
                this.toast("The camera works once you're in a world");
            } else {
                this.volumePanel = false;
                this.micPicker = false;
                if (this.pendingShare != null
                    && next != App.MESSAGES
                    && next != App.CHAT
                    && next != App.CONTACTS
                    && next != App.NEW_GROUP) {
                    this.pendingShare = null;
                    this.pendingSharePhoto = null;
                }

                if (next == App.SETTINGS) {
                    this.settingsPage = null;
                    this.settingsDirect = false;
                }

                if (this.app != App.CALL) {
                    this.back.push(this.app);
                }

                if (this.app == App.VIDEO) {
                    WebView.stop();
                }

                if (this.app == App.RINGTONES) {
                    Ringtones.stop();
                }

                this.app = next;
                this.scroll = 0;
                this.focused = null;
                this.confirmDelete = false;
                this.confirmLeave = false;
                this.confirmBlock = false;
                this.confirmBuy = null;
                this.confirmDeletePost = false;
                if (next == App.BLOG) {
                    Blog.refresh();
                }

                this.bindingAction = -1;
                if (next == App.SETTINGS) {
                    this.relayField.set(Config.relay);
                }

                this.styleEditing = null;
                if (next == App.GALLERY) {
                    Photos.refresh();
                }

                if (next == App.NEW_GROUP) {
                    this.groupNameField.set("");
                    this.groupPicks.clear();
                }

                if (next == App.GROUP_INFO) {
                    PhoneData.Group g = ThePhoneMod.data.groups.get(this.chatPeer);
                    this.groupNameField.set(g == null ? "" : g.name);
                }
            }
        }
    }

    void openAccounts() {
        this.go(App.SETTINGS);
        if (this.app == App.SETTINGS) {
            this.settingsPage = SettingsScreens.SettingsPage.ACCOUNTS;
            this.settingsDirect = true;
        }
    }

    void goBack() {
        this.menuFor = null;
        if (this.app == App.SHOP && this.styleEditing != null) {
            this.styleEditing = null;
            this.scroll = 0;
            this.focused = null;
        } else if (this.app == App.SETTINGS && this.micPicker) {
            this.micPicker = false;
            this.scroll = 0;
        } else if (this.app == App.SETTINGS && this.settingsPage != null && !this.settingsDirect) {
            this.settingsPage = null;
            this.scroll = 0;
            this.focused = null;
        } else {
            this.focused = null;
            this.scroll = 0;
            this.onLeave(this.app);
            if (this.app == App.VIDEO) {
                WebView.stop();
            }

            if (this.app == App.RINGTONES) {
                Ringtones.stop();
            }

            this.bindingAction = -1;
            this.photoFull = false;
            if (this.app == App.GALLERY) {
                this.attachMode = false;
                this.emojiPickMode = false;
                this.blogPickMode = false;
            }

            if (this.app == App.PROFILE) {
                this.pickFor = null;
            }

            if (this.app == App.CONTACTS) {
                this.photoToSend = null;
            }

            this.app = this.back.isEmpty() ? App.HOME : this.back.pop();
        }
    }

    void goHome() {
        this.onLeave(this.app);
        this.back.clear();
        this.app = App.HOME;
        this.scroll = 0;
        this.focused = null;
        this.attachMode = false;
        this.photoToSend = null;
    }

    void openChat(UUID peer) {
        this.chatPeer = peer;
        ThePhoneMod.data.unread.remove(peer);
        ThePhoneMod.data.markDirty();
        String share = this.pendingShare;
        String photo = this.pendingSharePhoto;
        this.pendingShare = null;
        this.pendingSharePhoto = null;
        this.go(App.CHAT);
        if (share != null && this.app == App.CHAT) {
            ThePhoneMod.sendText(peer, share, photo != null && !photo.isEmpty() ? photo : null);
            if (ThePhoneMod.relay.online()) {
                this.toast("Sent");
            }
        }
    }

    void shareInMessage(String richText, String label) {
        this.pendingShare = richText;
        this.pendingSharePhoto = null;
        this.pendingShareLabel = label;
        this.go(App.MESSAGES);
    }

    void openShared(Rich.Shared s) {
    }

    void openLink(String url) {
        String host;
        try {
            host = URI.create(url).getHost();
        } catch (IllegalArgumentException e) {
            return;
        }

        this.openPopup(
            "Open " + host + "?",
            List.of(
                new PopItem("Open in Safari", 0xFF4D96FF, () -> this.openInPhoneBrowser(url)),
                new PopItem("Open in your browser", -1, () -> Compat.openUrl(url)),
                new PopItem("Copy link", -1, () -> {
                    Minecraft.getInstance().keyboardHandler.setClipboard(url);
                    this.toast("Link copied");
                })
            )
        );
    }

    void openInPhoneBrowser(String url) {
    }

    void openYouTubeChannel(String id, String title) {
    }

    Font font() {
        return PhoneFonts.get();
    }

    void hit(int x1, int y1, int x2, int y2, Runnable r) {
        this.hits.add(new Hit(x1, y1, x2, y2, -1, r));
    }

    public boolean debugTap(double x, double y) {
        this.clickX = x;
        this.clickY = y;

        for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit h = this.hits.get(i);
            if (x >= h.x1() && x < h.x2() && y >= h.y1() && y < h.y2() && h.button() <= 0) {
                h.action().run();
                return true;
            }
        }

        return false;
    }

    void clipHits(int from, int top, int bottom) {
        for (int i = this.hits.size() - 1; i >= from; i--) {
            Hit h = this.hits.get(i);
            int y1 = Math.max(h.y1(), top);
            int y2 = Math.min(h.y2(), bottom);
            if (y2 <= y1) {
                this.hits.remove(i);
            } else if (y1 != h.y1() || y2 != h.y2()) {
                this.hits.set(i, new Hit(h.x1(), y1, h.x2(), y2, h.button(), h.action()));
            }
        }
    }

    void hitButton(int x1, int y1, int x2, int y2, int button, Runnable r) {
        this.hits.add(new Hit(x1, y1, x2, y2, button, r));
    }

    static void roundRect(Gfx g, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            g.fill(x, y, x + w, y + h, color);
        } else {
            g.fill(x, y + r, x + w, y + h - r, color);

            for (int i = 0; i < r; i++) {
                double dy = r - i - 0.5;
                int inset = (int)Math.round(r - Math.sqrt(Math.max(0.0, r * r - dy * dy)));
                g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
                g.fill(x + inset, y + h - 1 - i, x + w - inset, y + h - i, color);
            }
        }
    }

    static void circle(Gfx g, int cx, int cy, int r, int color) {
        for (int i = -r; i < r; i++) {
            double dy = i + 0.5;
            int half = (int)Math.round(Math.sqrt(Math.max(0.0, r * r - dy * dy)));
            g.fill(cx - half, cy + i, cx + half, cy + i + 1, color);
        }
    }

    void centered(Gfx g, String s, int cx, int y, int color) {
        g.text(s, cx - this.font().width(s) / 2, y, color);
    }

    void centeredScaled(Gfx g, String s, int cx, int y, float scale, int color) {
        g.textScaled(s, cx - this.font().width(s) * scale / 2.0F, y, scale, color);
    }

    String ellipsize(String s, int maxW) {
        if (this.font().width(s) <= maxW) {
            return s;
        }

        String dots = "...";
        int w = maxW - this.font().width(dots);
        StringBuilder b = new StringBuilder();

        for (int i = 0; i < s.length() && this.font().width(b.toString() + s.charAt(i)) <= w; i++) {
            b.append(s.charAt(i));
        }

        String shortened = b + dots;
        this.tips.cut(shortened, s);
        return shortened;
    }

    List<String> wrapMax(String s, int maxW, int maxLines) {
        List<String> l = this.wrap(s, maxW);
        if (l.size() > maxLines && maxLines > 0) {
            List<String> out = new ArrayList<>(l.subList(0, maxLines));
            out.set(maxLines - 1, this.ellipsize(out.get(maxLines - 1) + "...", maxW));

            for (String x : out) {
                this.tips.cut(x, s);
            }

            return out;
        } else {
            return l;
        }
    }

    List<String> wrap(String s, int maxW) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();

        for (String word : s.split(" ")) {
            String trial = line.isEmpty() ? word : line + " " + word;
            if (this.font().width(trial) <= maxW) {
                line.setLength(0);
                line.append(trial);
            } else {
                if (!line.isEmpty()) {
                    lines.add(line.toString());
                }

                line.setLength(0);

                while (this.font().width(word) > maxW) {
                    int n = 1;

                    while (n < word.length() && this.font().width(word.substring(0, n + 1)) <= maxW) {
                        n++;
                    }

                    lines.add(word.substring(0, n));
                    word = word.substring(n);
                }

                line.append(word);
            }
        }

        if (!line.isEmpty() || lines.isEmpty()) {
            lines.add(line.toString());
        }

        return lines;
    }

    static int avatarColor(UUID id) {
        int[] colors = new int[]{0xFFE5484D, 0xFFF76B15, 0xFFFFB224, 0xFF30A46C, 0xFF12A594, 0xFF0090FF, 0xFF6E56CF, 0xFFD6409F};
        return colors[Math.floorMod(id.hashCode(), colors.length)];
    }

    void avatar(Gfx g, UUID id, String name, int cx, int cy, int r) {
        Images.LiveTexture pic = Avatars.texture(id);
        if (pic != null) {
            g.image(pic.id, cx - r, cy - r, r * 2, r * 2, 0, 0, pic.width, pic.height, pic.width, pic.height);
        } else {
            circle(g, cx, cy, r, avatarColor(id));
            String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
            float scale = r >= 14 ? r / 7.0F : 1.0F;
            this.centeredScaled(g, initial, cx, (int)(cy - 4.0F * scale), scale, -1);
        }
    }

    void threadAvatar(Gfx g, UUID id, int cx, int cy, int r) {
        if (PhoneData.ANNOUNCEMENTS.equals(id)) {
            circle(g, cx, cy, r, 0xFFFF9F0A);
            Icons.centered(g, Icons.MEGAPHONE, cx, cy, r * 1.25F, -1);
        } else if (ThePhoneMod.data.isGroup(id)) {
            circle(g, cx, cy, r, avatarColor(id));
            Icons.centered(g, Icons.GROUP, cx, cy, r * 1.25F, -1);
        } else {
            this.avatar(g, id, ThePhoneMod.data.nameOf(id), cx, cy, r);
        }
    }

    void fitScaled(Gfx g, String s, float x, float y, float maxW, float scale, int color) {
        float sc = Math.max(scale * 0.62F, Math.min(scale, maxW / Math.max(1, this.font().width(s))));
        g.textScaled(this.ellipsize(s, (int)(maxW / sc)), x, y + (scale - sc) * 4.0F, sc, color);
    }

    void fitText(Gfx g, String s, int x, int y, int maxW, int color) {
        int w = this.font().width(s);
        if (w <= maxW) {
            g.text(s, x, y, color);
        } else {
            float scale = Math.max(0.55F, (float)maxW / w);
            g.textScaled(this.ellipsize(s, (int)(maxW / scale)), x, y + (1.0F - scale) * 4.0F, scale, color);
        }
    }

    void button(Gfx g, int x, int y, int w, int h, String label, int bg, int fg, Runnable r) {
        roundRect(g, x, y, w, h, Math.min(6, h / 2), bg);
        int tw = this.font().width(label);
        if (tw <= w - 4) {
            this.centered(g, label, x + w / 2, y + (h - 8) / 2, fg);
        } else {
            float s = Math.max(0.6F, (float)(w - 6) / tw);
            this.centeredScaled(g, this.ellipsize(label, (int)((w - 6) / s)), x + w / 2, y + Math.round((h - 8.0F * s) / 2.0F), s, fg);
        }

        this.hit(x, y, x + w, y + h, r);
    }

    void roundButton(Gfx g, int cx, int cy, int r, String[] icon, int bg, int fg, Runnable action) {
        circle(g, cx, cy, r, bg);
        Icons.centered(g, icon, cx, cy, r * 1.15F, fg);
        this.hit(cx - r, cy - r, cx + r, cy + r, action);
    }

    void iconButton(Gfx g, String[] icon, int cx, int cy, int size, int color, Runnable action) {
        Icons.centered(g, icon, cx, cy, size, color);
        int pad = Math.max(size / 2 + 2, 7);
        this.hit(cx - pad, cy - pad, cx + pad, cy + pad, action);
    }

    void callButton(Gfx g, int cx, int cy, int r, String[] icon, int bg, int fg, String caption, Runnable action) {
        this.roundButton(g, cx, cy, r, icon, bg, fg, action);
        float scale = Math.min(0.75F, (float)this.captionMaxW / Math.max(1, this.font().width(caption)));
        this.centeredScaled(g, caption, cx, cy + r + 3, Math.max(0.5F, scale), -1);
    }

    void iconLabelButton(Gfx g, int x, int y, int w, int h, String[] icon, String label, int bg, Runnable r) {
        roundRect(g, x, y, w, h, Math.min(6, h / 2), bg);
        int iconSize = h - 6;
        int total = iconSize + 3 + this.font().width(label);
        int ix = x + (w - total) / 2;
        Icons.draw(g, icon, ix, y + 3, iconSize, -1);
        g.text(label, ix + iconSize + 3, y + (h - 8) / 2, -1);
        this.hit(x, y, x + w, y + h, r);
    }

    void field(Gfx g, Field f, int x, int y, int w, int h, String placeholder) {
        roundRect(g, x, y, w, h, Math.min(6, h / 2), this.focused == f ? 0xFF2A2A34 : 0xFF202027);
        String shown = f == this.relayField && Config.streamerMode && this.focused != f ? "Hidden (streamer mode)" : f.get();
        int maxW = w - 10;

        while (this.font().width(shown) > maxW && !shown.isEmpty()) {
            shown = shown.substring(1);
        }

        boolean blink = this.focused == f && System.currentTimeMillis() / 500L % 2L == 0L;
        if (f.text.isEmpty() && this.focused != f) {
            g.text(this.ellipsize(placeholder, maxW), x + 5, y + (h - 8) / 2, 0xFF5E5E68);
        } else {
            g.text(shown + (blink ? "_" : ""), x + 5, y + (h - 8) / 2, -1);
        }

        this.hit(x, y, x + w, y + h, () -> this.focused = f);
    }

    int header(Gfx g, String title, boolean showBack) {
        return this.header(g, title, showBack, 0);
    }

    int header(Gfx g, String title, boolean showBack, int right) {
        int y = this.sy + 15;
        if (showBack) {
            Icons.centered(g, Icons.BACK, this.sx + 8, y + 7, 9.0F, 0xFF2F7CF6);
            this.hit(this.sx, y - 1, this.sx + 20, y + 15, this::goBack);
        }

        int room = right > 0 ? this.sw - 20 - right : this.sw - 42;
        int middle = right > 0 ? this.sx + 18 + room / 2 : this.sx + this.sw / 2;
        float fit = Math.max(0.6F, Math.min(1.0F, (float)room / Math.max(1, this.font().width("§l" + title))));
        this.centeredScaled(g, "§l" + this.ellipsize(title, (int)(room / fit)), middle, Math.round(y + 3 + (1.0F - fit) * 4.0F), fit, -1);
        g.fill(this.sx, y + 15, this.sx + this.sw, y + 16, 0xFF2A2A32);
        return y + 16;
    }

    static String clock() {
        return LocalTime.now().format(DateTimeFormatter.ofPattern("H:mm"));
    }

    static String ago(long time) {
        long s = (System.currentTimeMillis() - time) / 1000L;
        if (s < 60L) {
            return "now";
        } else if (s < 3600L) {
            return s / 60L + "m";
        } else {
            return s < 86400L ? s / 3600L + "h" : s / 86400L + "d";
        }
    }

    static String duration(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    boolean fullPhoto() {
        return this.photoFull && this.app == App.PHOTO && this.viewing != null;
    }

    void drawToast(Gfx g) {
        if (!this.onPhone || Compat.phoneOpen()) {
            if (this.toast != null && System.currentTimeMillis() < this.toastUntil) {
                int tw = Math.min(this.sw - 12, this.font().width(this.toast) + 12);
                int ty = this.sy + this.sh - 34;
                roundRect(g, this.sx + (this.sw - tw) / 2, ty, tw, 14, 7, -299160781);
                this.centered(g, this.ellipsize(this.toast, tw - 8), this.sx + this.sw / 2, ty + 3, -1);
            }
        }
    }

    static int lighten(int c) {
        return lerpColor(c, -1, 0.35F);
    }

    static int lerpColor(int a, int b, float t) {
        int r = (int)((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t);
        int gg = (int)((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t);
        int bl = (int)((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return 0xFF000000 | r << 16 | gg << 8 | bl;
    }

    int infoRow(Gfx g, int y, String label, String value) {
        if (value != null && !value.isEmpty()) {
            g.textScaled(label, this.sx + 6, y + 1, 0.75F, 0xFF9A9AA4);
            this.fitText(g, value, this.sx + 42, y, this.sw - 48, -1);
            return y + 10;
        } else {
            return y;
        }
    }

    int slotRow(Gfx g, Share.Status st, int x, int y, int cell, int first, int count) {
        for (int i = 0; i < count; i++) {
            this.slot(g, st, x + i * cell, y, cell, first + i);
        }

        return y + cell;
    }

    void slot(Gfx g, Share.Status st, int x, int y, int cell, int index) {
        g.fill(x, y, x + cell - 1, y + cell - 1, 0xFF1C1C22);
        Share.Slot s = st.slots.get(index);
        if (s != null) {
            Object stack = Compat.itemStack(s.id(), s.count());
            g.push(x + 0.5F, y + 0.5F, (cell - 2) / 16.0F);
            g.item(stack, 0, 0);
            g.pop();
            this.hit(x, y, x + cell - 1, y + cell - 1, () -> this.toast(s.count() + " × " + Share.pretty(s.id())));
        }
    }

    int toggle(Gfx g, int y, String label, String value, Runnable onClick) {
        roundRect(g, this.sx + 5, y, this.sw - 10, 16, 5, 0xFF1C1C22);
        int valueW = this.font().width(value);
        this.fitText(g, label, this.sx + 10, y + 4, this.sw - 20 - valueW - 6, -1);
        g.text(value, this.sx + this.sw - 10 - valueW, y + 4, 0xFF2F7CF6);
        this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 16, () -> {
            onClick.run();
            Config.save();
        });
        return y + 19;
    }

    static void sprite(Gfx g, String[] rows, int x, int y, int px, boolean flip, IntUnaryOperator pal) {
        int w = 0;

        for (String row : rows) {
            w = Math.max(w, row.length());
        }

        StringBuilder key = new StringBuilder("s").append(System.identityHashCode(rows)).append((char)(flip ? 'f' : 'n'));
        Map<Character, Integer> colors = new HashMap<>();

        for (String row : rows) {
            for (int c = 0; c < row.length(); c++) {
                char ch = row.charAt(c);
                if (ch != '.' && ch != ' ' && !colors.containsKey(ch)) {
                    int col = pal.applyAsInt(ch);
                    colors.put(ch, col);
                    key.append(ch).append(Integer.toHexString(col));
                }
            }
        }

        int width = w;
        String k = key.toString();
        if (!SpriteCache.has(k) && !SpriteCache.worthCaching(System.identityHashCode(rows))
            || !SpriteCache.draw(g, k, w, rows.length, x, y, w * px, rows.length * px, 0L, (cxx, cy) -> {
                String rowx = rows[cy];
                int cx = flip ? width - 1 - cxx : cxx;
                if (cx >= 0 && cx < rowx.length()) {
                    Integer colx = colors.get(rowx.charAt(cx));
                    return colx == null ? 0 : colx;
                } else {
                    return 0;
                }
            })) {
            for (int r = 0; r < rows.length; r++) {
                String row = rows[r];

                for (int c = 0; c < row.length(); c++) {
                    char ch = row.charAt(flip ? row.length() - 1 - c : c);
                    if (ch != '.' && ch != ' ') {
                        int col = pal.applyAsInt(ch);
                        g.fill(x + c * px, y + r * px, x + (c + 1) * px, y + (r + 1) * px, col);
                    }
                }
            }
        }
    }

    void arrowButton(Gfx g, String[] icon, int cx, int cy, int size, int quarterTurns, Runnable r) {
        circle(g, cx, cy, size / 2, 0xFF2C2C33);
        String[] glyph = icon;

        for (int t = 0; t < quarterTurns; t++) {
            glyph = rotateGlyph(glyph);
        }

        Icons.centered(g, glyph, cx, cy, Math.max(5, size * 3 / 5), -1);
        this.hit(cx - size / 2 - 1, cy - size / 2 - 1, cx + size / 2 + 1, cy + size / 2 + 1, r);
    }

    static String[] rotateGlyph(String[] g) {
        return ROTATED.computeIfAbsent(g, k -> {
            int n = k.length;
            String[] out = new String[n];

            for (int y = 0; y < n; y++) {
                StringBuilder b = new StringBuilder();

                for (int x = 0; x < n; x++) {
                    b.append(k[n - 1 - x].charAt(y));
                }

                out[y] = b.toString();
            }

            return out;
        });
    }

    enum App {
        HOME,
        MESSAGES,
        CHAT,
        CONTACTS,
        PHONE,
        CAMERA,
        GALLERY,
        PHOTO,
        SETTINGS,
        CALL,
        NEW_GROUP,
        GROUP_INFO,
        SHARE,
        SHARE_FRIEND,
        BLOCKS,
        PERSON,
        PROFILE,
        STACKER,
        STACKER_PLAY,
        STACKER_KEYS,
        STACKER_BATTLE,
        SHOP,
        BLOG,
        BLOG_POST,
        BLOG_WRITE,
        SNAKE,
        GAMES,
        FLAP,
        RUN,
        SIEGE,
        STREAM,
        STREAM_SETUP,
        VIDEOS,
        VIDEO,
        VIDEO_CHANNEL,
        VIDEO_ACCOUNT,
        VIDEO_LIBRARY,
        VIDEO_SHORTS,
        YOUTUBE,
        FACETIME,
        YT_CHANNEL,
        YT_WATCH,
        YT_SHORTS,
        WEB,
        RINGTONES,
        CALC,
        NOTES,
        NOTE_EDIT,
        CLOCK,
        ALARM_EDIT,
        ALARM_RING,
        HOME_EDIT,
        CHESS,
        CHESS_PLAY,
        DIGGER,
        HOP,
        HOP_PLAY,
        MITCH,
        MITCH_GO,
        MITCH_WATCH,
        MITCH_RULES,
        REPORT,
        GIFS,
        EMOJI_ADD,
        MUSIC,
        MUSIC_NOW,
        WELCOME,
        MINE,
        MINE_EDIT,
        SWEEPER,
        CHANNEL,
        CHANNEL_EDIT,
        PIXEL,
        PIXEL_POST,
        PET,
        CONNECT4,
        CONNECT4_PLAY,
        SKETCH,
        SKETCH_PLAY,
        ADMIN,
        ADMIN_REPORTS,
        PURRZLE,
        RHYTHM,
        RHYTHM_PLAY,
        RHYTHM_BOARD,
        RHYTHM_KEYS,
        CARDS,
        CARDS_PLAY,
        CARDS_DECK,
        CARDS_FRIENDS,
        PLAYERS,
        GOALS;
    }

    static final class Field {
        final StringBuilder text = new StringBuilder();
        final int max;

        Field(int max) {
            this.max = max;
        }

        String get() {
            return this.text.toString();
        }

        void set(String s) {
            this.text.setLength(0);
            this.text.append(s);
        }
    }

    record Hit(int x1, int y1, int x2, int y2, int button, Runnable action) {
    }

    record HomeTheme(String name, int top, int bottom) {
    }

    record PopItem(String label, int color, Runnable action) {
    }
}
