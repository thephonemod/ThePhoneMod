package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.compat.PhoneSounds;
import dev.thephonemod.media.Chromium;
import dev.thephonemod.media.Images;
import dev.thephonemod.web.Address;
import dev.thephonemod.web.Downloads;
import dev.thephonemod.web.Safari;
import dev.thephonemod.web.SiteIcons;
import dev.thephonemod.web.Suggest;
import dev.thephonemod.web.Tab;
import dev.thephonemod.web.WebPage;
import dev.thephonemod.web.WebStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

abstract class SafariScreens extends SafariSheets {
    // Page width in CSS px, same as an iPhone
    private static final double WIDE = 393.0;
    private static final long HOLD_MS = 480L;

    private float px;
    private float py;
    private float pw;
    private float ph;
    // Units of the screen to one point of the page
    private float u = 0.25F;
    private float barTop;
    private final Spring bars = new Spring(1.0F, 240.0F, 1.0F);
    private boolean barsUp = true;
    private double barFrom;
    private Tab barTab;
    private String barUrl = "";
    private float progress;
    private float progressShown;
    private Press press = Press.NONE;
    private float downX;
    private float downY;
    private float lastX;
    private float lastY;
    private long downAt;
    private PhoneUiBase.Hit downHit;
    private Drag drag;
    private final float[] trackX = new float[12];
    private final float[] trackY = new float[12];
    private final long[] trackT = new long[12];
    private int tracked;
    private long tapAt;
    private float tapX;
    private float tapY;
    private float pull;
    private final Spring give = new Spring(0.0F, 170.0F, 1.0F);
    private boolean refreshing;
    private long refreshAt;
    private final Spring slide = new Spring(0.0F, 260.0F, 1.0F);
    private int slideTo;
    private boolean slideGo;
    private Images.LiveTexture slideShot;
    private long slidePaints;
    private long slideAt;
    private final Spring carry = new Spring(0.0F, 280.0F, 1.0F);
    private boolean carryHeld;
    private Tab carryTo;
    WebPage.Chosen chosen = WebPage.NOTHING;
    private int chosenStamp;
    private double chosenY;
    private long chosenAsked;
    private boolean chosenField;
    boolean chosenMenu;
    private float[] chosenSpot;
    private Tab chosenTab;
    private int chosenFrom;
    private Runnable downHold;
    private final Glide startGlide = new Glide();
    private Tab startTab;
    private boolean pageHadFocus;

    private enum Press {
        NONE,
        WAIT,
        DRAG,
        DEAD,
        PAGE,
        PULL,
        GIVE,
        EDGE,
        GRIP
    }

    @Override
    void openInPhoneBrowser(String url) {
        this.closePanels(true);
        Tab f = Safari.front();
        if (f.blank() && !f.secret) {
            f.go(url);
        } else {
            Safari.open(url, null, false, true);
        }

        this.go(PhoneUiBase.App.WEB);
    }

    @Override
    void go(PhoneUiBase.App next) {
        super.go(next);
        if (this.app == PhoneUiBase.App.WEB) {
            this.barsUp = true;
        }
    }

    boolean webWideShowing() {
        return this.app == PhoneUiBase.App.WEB && Compat.phoneOpen() && (this.webWide || Safari.front().full);
    }

    @Override
    boolean flatOverlay() {
        return super.flatOverlay() || this.webWideShowing();
    }

    @Override
    void drawFlatOverlay(Gfx g) {
        if (!this.webWideShowing()) {
            super.drawFlatOverlay(g);
            return;
        }

        boolean full = Safari.front().full;
        int m = full ? 0 : 8;
        g.fill(0, 0, g.width(), g.height(), full ? 0xFF000000 : 0xB0000000);
        this.sx = m;
        this.sy = m;
        this.sw = g.width() - m * 2;
        this.sh = g.height() - m * 2;
        this.drawWeb(g);
        this.drawToast(g);
    }

    int statusInk() {
        return this.app != PhoneUiBase.App.WEB ? -1 : bright(this.statusColor()) ? 0xFF000000 : 0xFFFFFFFF;
    }

    int homeInk() {
        return this.app != PhoneUiBase.App.WEB ? 0xCCFFFFFF : bright(this.barColor()) ? 0xCC000000 : 0xCCFFFFFF;
    }

    private int statusColor() {
        Tab t = Safari.front();
        if (this.overview.target() > 0.5F) {
            return this.overviewColor();
        }

        if (this.editing) {
            return this.startColor(t);
        }

        if (t.blank()) {
            return this.startColor(t);
        }

        if (t.page != null && t.page.topColor != -1 && t.page.error() == null && Config.flag("safari.tint", true)) {
            return t.page.topColor;
        }

        return this.dark() || t.secret ? 0xFF1B1B1D : 0xFFF7F7F9;
    }

    int startColor(Tab t) {
        return t.secret ? 0xFF1C1C1E : this.dark() ? 0xFF000000 : 0xFFF2F2F7;
    }

    int barColor() {
        return Safari.front().secret ? 0xFF2B2B2F : this.dark() ? 0xFF1B1B1D : 0xFFF7F7F9;
    }

    private int pillColor() {
        return Safari.front().secret ? 0xFF0F0F11 : this.dark() ? 0xFF3A3A3E : 0xFFFFFFFF;
    }

    @Override
    boolean dark() {
        return super.dark() || Safari.front().secret && this.app == PhoneUiBase.App.WEB;
    }

    private boolean topBar() {
        return this.webWide || Config.opt("safari.bar", "bottom").equals("top");
    }

    void drawWeb(Gfx g) {
        this.beginFrame();
        Tab t = Safari.front();
        boolean wide = this.webWideShowing();
        this.k = wide ? 1.2F : Mth.clamp(this.sw / 104.0F, 0.9F, 1.35F);
        this.followTab(t);
        Tab front = t;
        boolean full = t.full;
        float status = wide ? 0.0F : 12.0F;
        float home = wide ? 0.0F : 7.0F;
        this.bars.to(this.barsUp || this.editing || this.finding != null || t.blank() ? 1.0F : 0.0F);
        float up = this.bars.update(this.dt);
        boolean top = this.topBar();
        float headUp = full ? 0.0F : top ? 17.0F * this.k : 0.0F;
        float headDown = full ? 0.0F : top ? (wide ? headUp : 8.0F * this.k) : 0.0F;
        float footUp = full || wide ? 0.0F : (top ? 14.5F * this.k : 32.0F * this.k) + home;
        float footDown = full || wide ? 0.0F : top ? 0.0F : 8.0F * this.k + home;
        if (this.finding != null && !top) {
            footUp = 18.0F * this.k + home;
        }

        this.px = this.sx;
        this.pw = this.sw;
        this.py = this.sy + status + (this.bars.target() > 0.5F ? headUp : headDown);
        float bottom = this.sy + this.sh - (this.bars.target() > 0.5F ? footUp : footDown);
        this.ph = bottom - this.py;
        float head = Mth.lerp(up, headDown, headUp);
        float foot = Mth.lerp(up, footDown, footUp);
        this.barTop = this.sy + this.sh - foot;
        double sharp;
        if (wide) {
            sharp = Math.max(1.0, Math.round(Minecraft.getInstance().getWindow().getHeight() / 1100.0));
            this.u = (float)(sharp / Symbols.ps);
        } else {
            this.u = (float)(this.sw / WIDE);
            sharp = this.u * Symbols.ps;
        }

        Safari.shape(this.pw / this.u, this.ph / this.u, sharp);
        Safari.frame();
        this.fingerTick();
        this.followScroll(t);
        this.carry.update(this.carryHeld ? 0.0F : this.dt);
        float over = this.overview.update(this.dt);
        g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, mix(this.statusColor(), this.overviewColor(), over));
        if (over < 0.995F) {
            float pageTop = this.sy + status + head;
            if (over > 0.002F) {
                this.drawOverview(g, over, this.sx, pageTop, this.sw, this.barTop - pageTop);
            } else {
                this.drawPages(g, t, pageTop, full ? this.sy + this.sh - pageTop : this.sy + this.sh - pageTop, foot);
            }

            if (!wide && !full && over < 0.01F) {
                this.tap(this.sx, this.sy, this.sx + this.sw, this.sy + status, () -> {
                    this.barsUp = true;
                    if (front.blank()) {
                        this.startGlide.roll(-this.startGlide.at);
                    } else if (front.page != null) {
                        front.page.ask("P.top()", null);
                    }
                });
            }

            if (!full) {
                float gone = Math.min(1.0F, over * 1.6F);
                if (top) {
                    this.drawHead(g, t, this.sy + status, head, up, gone, wide);
                }

                if (foot > 0.0F) {
                    this.drawFoot(g, t, foot, up, gone, top);
                }
            }
        } else {
            this.drawOverview(g, 1.0F, this.sx, this.sy + status, this.sw, 0.0F);
        }

        if (over > 0.3F) {
            this.drawOverviewBar(g, Math.min(1.0F, (over - 0.3F) / 0.6F), wide);
        }

        if (this.editing) {
            this.drawEditing(g, t, status, top);
        }

        if (full && !this.editing) {
            this.drawFullEscape(g);
        }

        this.drawSheets(g, t);
        if (this.press == Press.NONE && !Compat.phoneOpen()) {
            this.typeIn(null);
        }
    }

    private long pointedAt;
    private int pointedX;
    private int pointedY;

    private void drawFullEscape(Gfx g) {
        long now = System.currentTimeMillis();
        if (this.lastMouseX != this.pointedX || this.lastMouseY != this.pointedY) {
            this.pointedX = this.lastMouseX;
            this.pointedY = this.lastMouseY;
            this.pointedAt = now;
        }

        float a = Math.max(0.0F, Math.min(1.0F, 2.6F - (now - this.pointedAt) / 1000.0F));
        if (a > 0.02F) {
            Symbols.circle(g, this.sx + 14.0F, this.sy + 14.0F, 8.0F, alpha(0xD02A2A2C, a));
            Symbols.icon(g, "x", this.sx + 14.0F, this.sy + 14.0F, 8.0F, alpha(-1, a));
            this.tap(this.sx + 4, this.sy + 4, this.sx + 24, this.sy + 24, this::leaveFull);
        }
    }

    void leaveFull() {
        Tab t = Safari.front();
        if (t.page != null) {
            t.page.script("document.exitFullscreen&&document.exitFullscreen()");
        }

        t.full = false;
    }

    private void drawPages(Gfx g, Tab t, float top, float h, float foot) {
        float x = this.sx;
        float shift = this.carry.value();
        if (!this.carryHeld && this.carryTo != null && this.carry.resting(0.6F)) {
            if (this.carry.target() != 0.0F) {
                Tab to = this.carryTo;
                this.carryTo = null;
                this.carry.snap(0.0F);
                shift = 0.0F;
                Safari.show(to);
                t = Safari.front();
            } else {
                this.carryTo = null;
                this.carry.snap(0.0F);
                shift = 0.0F;
            }
        }

        g.scissor(this.sx, Math.round(top), this.sx + this.sw, this.sy + this.sh);
        this.slide.update(this.press == Press.EDGE ? 0.0F : this.dt);
        if (this.slideTo != 0) {
            this.drawSlide(g, t, top, h, foot);
        } else {
            this.drawPage(g, t, x + shift, top, this.sw, h, foot, true);
            if (shift != 0.0F) {
                Tab o = this.carryTo;
                float ox = x + shift + (shift < 0.0F ? this.sw + 4 : -this.sw - 4);
                if (o != null) {
                    this.drawPage(g, o, ox, top, this.sw, h, foot, false);
                } else {
                    Symbols.rect(g, ox, top, this.sw, h, this.startColor(t));
                    Symbols.icon(g, "plus", ox + this.sw / 2.0F, top + h / 2.5F, 16.0F * this.k, this.faint());
                }
            }
        }

        g.endScissor();
        this.drawChosen(g, t, top);
    }

    private void drawPage(Gfx g, Tab t, float x, float y, float w, float h, float foot, boolean front) {
        WebPage p = t.page;
        String missing = Chromium.missing();
        if (t.blank()) {
            if (front && this.startTab != t) {
                this.startTab = t;
                this.startGlide.reset();
            }

            this.drawStart(g, t, x, y, w, h, foot, front ? this.startGlide : new Glide());
            return;
        }

        int paper = p != null && p.paper != -1 ? p.paper : this.dark() ? 0xFF000000 : 0xFFFFFFFF;
        Symbols.rect(g, x, y, w, h, paper);
        if (missing != null) {
            this.drawTrouble(g, x, y, w, h - foot, "Safari Isn’t Available", missing, "Open in Your Browser", () -> Compat.openUrl(t.url), front);
            return;
        }

        String busy = Chromium.engine() == null ? Chromium.preparing() : null;
        if (busy != null) {
            this.drawPreparing(g, x, y, w, h - foot, busy);
            return;
        }

        if (t.crashed) {
            this.drawTrouble(g, x, y, w, h - foot, "A Problem Repeatedly Occurred", "A problem repeatedly occurred on “" + Address.shown(t.url) + "”.", "Reload Page", t::reload, front);
            return;
        }

        String error = p == null ? null : p.error();
        if (error != null) {
            this.drawTrouble(g, x, y, w, h - foot, "Safari Can’t Open the Page", trouble(error, t.url), "Try Again", t::reload, front);
            return;
        }

        float offset = front ? this.pullNow(g, t, x, y, w, paper) : 0.0F;
        if (t.painted && t.picture.prepare()) {
            Images.LiveTexture pic = t.picture;
            float s = Math.abs(pic.width - w * Symbols.ps) <= 1.6F ? 1.0F / Symbols.ps : w / pic.width;
            g.push(Symbols.snap(x), Symbols.snap(y + offset), s);
            g.image(pic.id, 0, 0, pic.width, pic.height, 0, 0, pic.width, pic.height, pic.width, pic.height);
            g.pop();
        } else if (t.small.prepare()) {
            g.push(x, y, w / t.small.width);
            g.image(t.small.id, 0, 0, t.small.width, t.small.height, 0, 0, t.small.width, t.small.height, t.small.width, t.small.height);
            g.pop();
        } else if (p == null) {
            float z = 16.0F * this.k;
            Symbols.rect(g, x, y, w, h, this.startColor(t));
            this.siteIcon(g, t.url, t.name(), x + (w - z) / 2.0F, y + (h - foot - z) / 2.2F, z);
        }

        if (front && p != null && p.scrollMax > 40.0 && (p.rolling() || this.press == Press.PAGE && p.fingerMoved)) {
            this.scrolledAt = System.currentTimeMillis();
        }
    }

    private long scrolledAt;

    private static String trouble(String error, String url) {
        String e = error.toUpperCase(Locale.ROOT);
        String host = Address.shown(url);
        if (e.contains("INVALID_AUTH")) {
            return "“" + host + "” wants you to log in.";
        } else if (e.contains("INTERNET_DISCONNECTED") || e.contains("NETWORK_CHANGED") || e.contains("ADDRESS_UNREACHABLE")) {
            return "Safari can’t open the page because this computer isn’t connected to the internet.";
        } else if (e.contains("NAME_NOT_RESOLVED") || e.contains("NAME_RESOLUTION")) {
            return "Safari can’t open the page because the server can’t be found.";
        } else if (e.contains("CONNECTION_REFUSED")) {
            return "Safari can’t open the page because Safari can’t connect to the server.";
        } else if (e.contains("TIMED_OUT")) {
            return "Safari can’t open the page because the server stopped responding.";
        } else if (e.contains("CERT") || e.contains("SSL")) {
            return "This connection is not private. The site may be impersonating “" + host + "” to steal your information, so Safari didn’t open it.";
        } else if (e.contains("TOO_MANY_REDIRECTS")) {
            return "Safari can’t open the page because too many redirects occurred.";
        } else if (e.contains("BLOCKED")) {
            return "“" + host + "” doesn’t allow this page to be shown here.";
        } else {
            return "Safari can’t open the page because of an error. (" + error + ")";
        }
    }

    private void drawTrouble(Gfx g, float x, float y, float w, float h, String title, String text, String label, Runnable r, boolean front) {
        Symbols.rect(g, x, y, w, h + 60.0F, this.ground());
        float ts = even(0.85F * this.k);
        float s = even(0.62F * this.k);
        float room = Math.min(w - 18.0F, 190.0F);
        List<String> a = this.lines(title, room / ts, 3);
        List<String> b = this.lines(text, room / s, 7);
        float all = a.size() * 9.5F * ts + b.size() * 10.0F * s + 24.0F * this.k;
        float ty = y + (h - all) / 2.4F;

        for (String l : a) {
            this.middle(g, "§l" + l, x + w / 2.0F, ty, ts, this.ink());
            ty += 9.5F * ts;
        }

        ty += 4.0F * this.k;

        for (String l : b) {
            this.middle(g, l, x + w / 2.0F, ty, s, this.soft());
            ty += 10.0F * s;
        }

        ty += 7.0F * this.k;
        this.middle(g, label, x + w / 2.0F, ty, even(0.72F * this.k), this.accent());
        if (front) {
            float half = this.font().width(label) * 0.45F * this.k + 6.0F;
            this.tap(x + w / 2.0F - half, ty - 5.0F, x + w / 2.0F + half, ty + 11.0F * this.k, r);
        }
    }

    private void drawPreparing(Gfx g, float x, float y, float w, float h, String what) {
        Symbols.rect(g, x, y, w, h + 60.0F, this.ground());
        float cx = x + w / 2.0F;
        float cy = y + h * 0.36F;
        Symbols.compass(g, cx, cy, 34.0F * this.k, 255);
        float s = even(0.62F * this.k);
        float ty = cy + 26.0F * this.k;

        for (String l : this.lines(what, (w - 16.0F) / s, 6)) {
            this.middle(g, l, cx, ty, s, this.soft());
            ty += 10.0F * s;
        }

        int done = Chromium.downloaded();
        if (done >= 0) {
            float bw = Math.min(w - 30.0F, 130.0F);
            Symbols.round(g, cx - bw / 2.0F, ty + 4.0F, bw, 2.4F, 1.2F, this.hair());
            Symbols.round(g, cx - bw / 2.0F, ty + 4.0F, Math.max(2.4F, bw * done / 100.0F), 2.4F, 1.2F, this.accent());
            this.middle(g, done + "%", cx, ty + 10.0F, s, this.soft());
        }
    }

    private void drawStart(Gfx g, Tab t, float x, float y, float w, float h, float foot, Glide glide) {
        Symbols.rect(g, x, y, w, h, this.startColor(t));
        if (x != this.sx) {
            int from = this.hits.size();
            this.startRows(g, t, x, y, w);
            while (this.hits.size() > from) {
                this.hits.remove(this.hits.size() - 1);
            }

            return;
        }

        this.list(g, glide, x, y, w, h, top -> this.startRows(g, t, x, top, w) + foot + 6.0F);
    }

    float startRows(Gfx g, Tab t, float x, float y, float w) {
        float m = 7.0F * this.k;
        float s = even(0.6F * this.k);
        y += 7.0F * this.k;
        if (t.secret) {
            Symbols.round(g, x + m, y, w - m * 2.0F, 0.1F, 0.0F, 0);
            Symbols.icon(g, "hand", x + w / 2.0F, y + 14.0F * this.k, 15.0F * this.k, this.soft());
            y += 28.0F * this.k;
            this.middle(g, "§lPrivate Browsing", x + w / 2.0F, y, even(0.8F * this.k), this.ink());
            y += 11.0F * this.k;

            for (String l : this.lines("Safari won’t remember the pages you visit, your searches or what sites store once you close your private tabs.", (w - m * 2.0F) / s, 8)) {
                this.middle(g, l, x + w / 2.0F, y, s, this.soft());
                y += 10.0F * s;
            }

            return y + 6.0F;
        }

        y = this.iconGrid(g, "Favorites", WebStore.list(WebStore.Shelf.FAVORITES), x + m, y, w - m * 2.0F, WebStore.Shelf.FAVORITES);
        List<WebStore.Entry> often = WebStore.frequent(4);
        if (!often.isEmpty()) {
            y = this.iconGrid(g, "Frequently Visited", often, x + m, y, w - m * 2.0F, null);
        }

        List<WebStore.Entry> read = WebStore.list(WebStore.Shelf.READING);
        if (!read.isEmpty()) {
            y = this.heading(g, "Reading List", x + m, y);

            for (WebStore.Entry e : read.subList(0, Math.min(3, read.size()))) {
                y = this.siteRow(g, e, x + m, y, w - m * 2.0F, () -> this.visit(e.url()), () -> this.entryMenu(e, WebStore.Shelf.READING)) + 2.5F * this.k;
            }

            y += 4.0F * this.k;
        }

        return y;
    }

    float heading(Gfx g, String s, float x, float y) {
        this.text(g, "§l" + s, x, y, even(0.8F * this.k), this.ink());
        return y + 11.0F * this.k;
    }

    private float iconGrid(Gfx g, String title, List<WebStore.Entry> l, float x, float y, float w, WebStore.Shelf shelf) {
        if (l.isEmpty()) {
            return y;
        }

        y = this.heading(g, title, x, y);
        int cols = Math.max(4, (int)(w / (28.0F * this.k)));
        float cw = w / cols;
        float size = Math.min(cw * 0.76F, 21.0F * this.k);
        float row = size + 11.5F * this.k;

        for (int i = 0; i < l.size() && i < cols * 4; i++) {
            WebStore.Entry e = l.get(i);
            float cx = x + cw * (i % cols + 0.5F);
            float ty = y + i / cols * row;
            this.siteIcon(g, e.url(), e.name(), cx - size / 2.0F, ty, size);
            float s = even(0.5F * this.k);
            this.fit(g, e.name(), cx, ty + size + 4.4F * this.k, s, cw - 1.0F, this.ink());
            this.tap(cx - cw / 2.0F, ty - 1.0F, cx + cw / 2.0F, ty + row - 1.0F, () -> this.visit(e.url()));
            this.hold(cx - cw / 2.0F, ty - 1.0F, cx + cw / 2.0F, ty + row - 1.0F, () -> this.entryMenu(e, shelf));
        }

        return y + (Math.min(l.size(), cols * 4) + cols - 1) / cols * row + 4.0F * this.k;
    }

    @Override
    void visit(String url) {
        this.closePanels(true);
        this.barsUp = true;
        Safari.front().go(url);
    }

    private void followTab(Tab t) {
        if (t != this.barTab || !t.url.equals(this.barUrl)) {
            boolean other = t != this.barTab;
            this.barTab = t;
            this.barUrl = t.url;
            this.barsUp = true;
            this.barFrom = 0.0;
            this.stopFinding();
            if (other) {
                this.progress = this.progressShown = 0.0F;
                this.pull = 0.0F;
                this.refreshing = false;
                this.give.snap(0.0F);
                this.slideTo = 0;
                this.slide.snap(0.0F);
                if (this.line == null) {
                    this.focused = null;
                }
            }
        }

        if (t.shared != null) {
            String[] s = t.shared;
            t.shared = null;
            this.shareSheet(s[0].isEmpty() ? s[1] : s[0], s[2].isEmpty() ? t.name() : s[2]);
        }

        boolean wants = t.page != null && t.page.editing != 0 && this.line == null && !this.covered(t) && Compat.phoneOpen();
        if (wants && this.focused == null) {
            this.focused = this.webKeys;
        } else if (!wants && this.line == null && this.focused == this.webKeys && !this.webWide) {
            this.focused = null;
        } else if (this.webWide && this.focused == null && Compat.phoneOpen()) {
            this.focused = this.webKeys;
        }
    }

    boolean covered(Tab t) {
        return this.editing || this.overview.target() > 0.5F || this.panelOpen() || t.asking() != null || t.files != null;
    }

    private void followScroll(Tab t) {
        WebPage p = t.page;
        if (p == null || t.blank() || this.webWide) {
            this.barsUp = true;
            return;
        }

        double y = p.scrollY;
        if (p.scrollMax < 80.0 && y < 4.0 || y <= 1.0 || p.editing != 0 || p.error() != null) {
            this.barsUp = true;
            this.barFrom = y;
        } else if (this.barsUp) {
            this.barFrom = Math.min(this.barFrom, y);
            if (y - this.barFrom > 34.0) {
                this.barsUp = false;
                this.barFrom = y;
            }
        } else {
            this.barFrom = Math.max(this.barFrom, y);
            if (this.barFrom - y > 46.0) {
                this.barsUp = true;
                this.barFrom = y;
            }
        }

        if (p.chosenStamp != this.chosenStamp || t != this.chosenTab || y != this.chosenY && this.chosen.some()) {
            long now = System.currentTimeMillis();
            if (now - this.chosenAsked > 40L) {
                if (t != this.chosenTab) {
                    this.chosen = WebPage.NOTHING;
                    this.chosenMenu = false;
                }

                this.chosenAsked = now;
                this.chosenStamp = p.chosenStamp;
                this.chosenY = y;
                this.chosenTab = t;
                p.chosenNow(c -> Minecraft.getInstance().execute(() -> {
                    if (this.chosenTab == t) {
                        this.chosen = c;
                        if (!c.some()) {
                            this.chosenMenu &= this.chosenField;
                        }
                    }
                }));
            }
        }
    }

    boolean loading(Tab t) {
        return t.page != null && t.page.loading() && !t.page.stage.equals("complete") && t.page.error() == null;
    }

    private float progressNow(Tab t) {
        if (this.loading(t)) {
            float to = !t.page.started ? 0.3F : switch (t.page.stage) {
                case "interactive" -> 0.9F;
                case "loading" -> 0.6F;
                default -> 0.3F;
            };
            if (this.progressShown <= 0.0F) {
                this.progress = 0.06F;
            }

            this.progressShown = 1.0F;
            this.progress += (to - this.progress) * Math.min(1.0F, this.dt * 2.2F);
        } else if (this.progressShown > 0.0F) {
            this.progress += (1.0F - this.progress) * Math.min(1.0F, this.dt * 14.0F);
            if (this.progress > 0.985F) {
                this.progressShown = Math.max(0.0F, this.progressShown - this.dt * 5.0F);
            }
        }

        return this.progress;
    }

    private void drawFoot(Gfx g, Tab t, float foot, float up, float gone, boolean top) {
        float y = this.barTop + gone * foot;
        int c = this.barColor();
        Symbols.rect(g, this.sx, y, this.sw, this.sy + this.sh - y, alpha(c, 0.975F));
        Symbols.rect(g, this.sx, y, this.sw, 1.0F / Symbols.ps, this.hair());
        this.tap(this.sx, y, this.sx + this.sw, this.sy + this.sh, () -> this.barsUp = true);
        if (this.finding != null && !top) {
            this.drawFinding(g, y + 3.0F * this.k);
            return;
        }

        float pillH = 13.5F * this.k;
        if (!top) {
            this.drawPill(g, t, this.sx + 5.0F * this.k, y + 4.0F * this.k, this.sw - 10.0F * this.k, pillH, up);
            this.zone(this.sx, y, this.sx + this.sw, y + pillH + 6.0F * this.k, this.pillDrag);
        }

        if (up > 0.35F) {
            float ty = y + (top ? 7.4F : 25.0F) * this.k;
            this.drawTools(g, t, ty, this.sx, this.sw, Math.min(1.0F, (up - 0.35F) / 0.5F));
        }
    }

    private void drawTools(Gfx g, Tab t, float cy, float x, float w, float a) {
        float size = 9.6F * this.k;
        float step = w / 5.0F;
        boolean back = this.canBack(t);
        boolean forward = t.canGo(false);
        int on = alpha(this.accent(), a);
        int off = alpha(this.faint(), a);
        String[] icons = {"back", "forward", "share", "book", "tabs"};
        Runnable[] does = {
            () -> this.goBackIn(t), () -> t.go(false), () -> this.shareSheet(t.url, t.name()), () -> this.booksSheet(this.booksTab), () -> this.openOverview(true)
        };
        Runnable[] holds = {
            () -> this.pastMenu(t, true),
            () -> this.pastMenu(t, false),
            null,
            () -> this.booksMenu(t),
            () -> this.tabsMenu(t)
        };

        for (int i = 0; i < 5; i++) {
            float cx = x + step * (i + 0.5F);
            boolean can = i == 0 ? back : i == 1 ? forward : i != 2 || !t.blank();
            Symbols.icon(g, icons[i], cx, cy, size, can ? on : off);
            if (a > 0.6F) {
                Runnable r = does[i];
                this.tap(cx - step / 2.0F, cy - 7.0F * this.k, cx + step / 2.0F, cy + 7.5F * this.k, () -> {
                    if (can) {
                        r.run();
                    }
                });
                if (holds[i] != null && (can || i > 1)) {
                    this.hold(cx - step / 2.0F, cy - 7.0F * this.k, cx + step / 2.0F, cy + 7.5F * this.k, holds[i]);
                }
            }
        }
    }

    private void drawHead(Gfx g, Tab t, float y, float head, float up, float gone, boolean wide) {
        int c = this.statusColor();
        boolean plain = t.blank() || this.editing;
        Symbols.rect(g, this.sx, y - gone * head, this.sw, head, plain ? this.barColor() : wide ? this.barColor() : c);
        y -= gone * head;
        if (gone > 0.5F) {
            return;
        }

        this.tap(this.sx, y, this.sx + this.sw, y + head, () -> this.barsUp = true);
        if (this.finding != null) {
            this.drawFinding(g, y + 2.5F * this.k);
            return;
        }

        if (!wide) {
            this.drawPill(g, t, this.sx + 5.0F * this.k, y + 1.5F * this.k, this.sw - 10.0F * this.k, 13.5F * this.k, up);
            this.zone(this.sx, y, this.sx + this.sw, y + head, this.pillDrag);
            return;
        }

        Symbols.rect(g, this.sx, y + head - 1.0F / Symbols.ps, this.sw, 1.0F / Symbols.ps, this.hair());
        float cy = y + head / 2.0F;
        float size = 9.4F * this.k;
        float gap = 15.0F * this.k;
        float x = this.sx + 10.0F * this.k;
        int on = this.accent();
        this.tool(g, "book", x, cy, size, on, () -> this.booksSheet(this.booksTab), () -> this.booksMenu(t));
        this.tool(g, "back", x + gap, cy, size, this.canBack(t) ? on : this.faint(), () -> this.goBackIn(t), () -> this.pastMenu(t, true));
        boolean forward = t.canGo(false);
        this.tool(g, "forward", x + gap * 2.0F, cy, size, forward ? on : this.faint(), () -> {
            if (forward) {
                t.go(false);
            }
        }, () -> this.pastMenu(t, false));
        float r = this.sx + this.sw - 10.0F * this.k;
        this.tool(g, "shrink", r, cy, size, on, this::leaveWide, null);
        this.tool(g, "tabs", r - gap, cy, size, on, () -> this.openOverview(true), () -> this.tabsMenu(t));
        this.tool(g, "plus", r - gap * 2.0F, cy, size, on, () -> this.newTab(t.secret), null);
        this.tool(g, "share", r - gap * 3.0F, cy, size, t.blank() ? this.faint() : on, () -> {
            if (!t.blank()) {
                this.shareSheet(t.url, t.name());
            }
        }, null);
        float from = x + gap * 3.0F;
        float room = r - gap * 3.8F - from;
        float pill = Math.min(room, 260.0F);
        this.drawPill(g, t, from + (room - pill) / 2.0F, cy - 6.5F * this.k, pill, 13.0F * this.k, 1.0F);
    }

    private void tool(Gfx g, String icon, float cx, float cy, float size, int color, Runnable r, Runnable held) {
        Symbols.icon(g, icon, cx, cy, size, color);
        float p = 7.4F * this.k;
        this.tap(cx - p, cy - p, cx + p, cy + p, r);
        if (held != null) {
            this.hold(cx - p, cy - p, cx + p, cy + p, held);
        }
    }

    void leaveWide() {
        this.webWide = false;
        this.typeIn(null);
    }

    private boolean canBack(Tab t) {
        return t.canGo(true) || t.from != null && Safari.all().contains(t.from) && !t.blank();
    }

    void goBackIn(Tab t) {
        if (t.canGo(true)) {
            t.go(true);
        } else if (t.from != null && Safari.all().contains(t.from)) {
            Safari.close(t);
        }
    }

    private void drawPill(Gfx g, Tab t, float x, float y, float w, float h, float up) {
        float shift = this.carry.value();
        int bar = this.topBar() && !this.webWide ? this.statusColor() : this.barColor();
        boolean light = bright(bar);
        int ink = light ? 0xFF000000 : 0xFFFFFFFF;
        int soft = light ? 0xFF6E6E73 : 0xFFA0A0A6;
        float a = Math.max(0.0F, (up - 0.25F) / 0.75F);
        float px = x + shift;
        if (up > 0.02F) {
            int c = this.topBar() && !this.webWide && !t.blank() ? (light ? 0x16000000 : 0x2AFFFFFF) : this.pillColor();
            if (light && !this.topBar()) {
                Symbols.round(g, px - 0.3F, y - 0.1F, w + 0.6F, h + 0.9F, 4.6F * this.k, alpha(0x1E000000, a));
            }

            Symbols.round(g, px, y, w, h, 4.3F * this.k, alpha(c, a));
        }

        String host = Address.shown(t.url);
        String search = Address.search(t.url);
        boolean secure = t.url.startsWith("https://");
        String shown = t.blank() ? "Search or enter website" : search != null ? search : host;
        float s = Mth.lerp(up, even(0.56F * this.k), even(0.72F * this.k));
        float cy = Mth.lerp(up, y + 1.2F * this.k, y + h / 2.0F);
        float side = 12.0F * this.k;
        boolean fetched = Downloads.busy() || System.currentTimeMillis() - Downloads.changedAt < 6000L && !Downloads.items().isEmpty();
        boolean speaks = Safari.listening() == t || t.page != null && t.page.sound || t == this.mutedTab;
        float left = t.blank() ? (fetched ? side : 4.0F) : side + (fetched ? 10.0F * this.k : 0.0F);
        float right = t.blank() ? 4.0F : side + (speaks ? 9.0F * this.k : 0.0F);
        float room = w - left - right - 2.0F;
        String lead = t.blank() ? "" : search != null ? "search" : secure ? "lock" : "";
        String not = !t.blank() && !secure && Address.web(t.url) ? "Not Secure — " : "";
        float iconRoom = lead.isEmpty() ? 0.0F : 7.0F * s;
        if (this.font().width(not + shown) * s > room - iconRoom) {
            s = Math.max(s * 0.7F, (room - iconRoom) / this.font().width(not + shown));
        }

        String text = this.cut(not + shown, (room - iconRoom) / s + 0.5F);
        float tw = this.font().width(text) * s + iconRoom;
        float tx = px + Math.max(left + 1.0F, Math.min(w - right - 1.0F - tw, (w - tw) / 2.0F));
        if (!lead.isEmpty()) {
            Symbols.icon(g, lead, tx + 2.2F * s, cy, 7.4F * s, t.blank() ? soft : ink);
        }

        this.text(g, text, tx + iconRoom, cy - 3.6F * s, s, t.blank() ? soft : ink);
        if (up < 0.6F) {
            this.tap(this.sx, y - 4.0F, this.sx + this.sw, y + h, () -> this.barsUp = true);
            return;
        }

        if (this.progressShown > 0.0F || this.loading(t)) {
            float p = this.progressNow(t);
            float inset = 3.4F * this.k;
            Symbols.round(g, px + inset, y + h - 1.1F * this.k, Math.max(1.0F, (w - inset * 2.0F) * p), 1.0F * this.k, 0.5F * this.k, alpha(this.accent(), a * this.progressShown));
        }

        this.tap(x, y - 1.0F, x + w, y + h + 1.0F, () -> this.startEditing(t));
        this.hold(x, y - 1.0F, x + w, y + h + 1.0F, () -> this.addressMenu(t));
        if (!t.blank()) {
            float lx = px + 7.0F * this.k;
            boolean reader = t.page != null && t.page.reader > 0;
            Symbols.icon(g, reader ? "reader" : "menu", lx, cy, 7.6F * this.k, alpha(t.page != null && t.page.reader == 2 ? this.accent() : ink, a));
            this.tap(x, y - 1.0F, x + side + 1.0F, y + h + 1.0F, () -> this.pageMenu(t));
            float rx = px + w - 7.0F * this.k;
            boolean busy = this.loading(t);
            Symbols.icon(g, busy ? "x" : "reload", rx, cy, 7.6F * this.k, alpha(ink, a));
            this.tap(x + w - side - 1.0F, y - 1.0F, x + w, y + h + 1.0F, () -> {
                if (busy) {
                    t.page.stop();
                } else {
                    t.reload();
                }
            });
            rx -= 10.0F * this.k;
            if (Safari.listening() == t) {
                Symbols.icon(g, Safari.micMuted() ? "micoff" : "mic", rx, cy, 7.4F * this.k, this.red());
                this.tap(rx - 5.0F * this.k, y, rx + 5.0F * this.k, y + h, () -> {
                    Safari.micMuted(!Safari.micMuted());
                    this.toast(Safari.micMuted() ? "Microphone muted" : "Microphone on");
                });
                rx -= 9.0F * this.k;
            } else if (t.page != null && t.page.sound || t == this.mutedTab) {
                boolean muted = t == this.mutedTab;
                Symbols.icon(g, muted ? "muted" : "speaker", rx, cy, 7.6F * this.k, alpha(this.accent(), a));
                this.tap(rx - 5.0F * this.k, y, rx + 5.0F * this.k, y + h, () -> this.mute(t, !muted));
                rx -= 9.0F * this.k;
            }
        }

        if (fetched) {
            float dx = px + (t.blank() ? 7.0F : 17.0F) * this.k;
            Symbols.icon(g, "download", dx, cy, 7.6F * this.k, alpha(this.accent(), a));
            if (Downloads.busy()) {
                Symbols.ring(g, dx, cy, 4.8F * this.k, 1.0F, Math.max(0.05F, Downloads.progress()), this.accent());
            }

            this.tap(dx - 5.0F * this.k, y, dx + 5.0F * this.k, y + h, this::downloadsSheet);
        }
    }

    private Tab mutedTab;

    private void mute(Tab t, boolean on) {
        this.mutedTab = on ? t : null;
        if (t.page != null) {
            t.page.ask("P.mute(" + on + ")", null);
        }
    }

    private final Drag pillDrag = new Drag() {
        private boolean up;
        private boolean decided;

        @Override
        public boolean wants(float dx, float dy) {
            return true;
        }

        @Override
        public void start(float x, float y) {
            this.decided = false;
            this.up = false;
        }

        @Override
        public void move(float dx, float dy) {
            if (!this.decided && Math.abs(dx) + Math.abs(dy) > 0.4F) {
                this.decided = true;
                this.up = Math.abs(dy) > Math.abs(dx);
                if (this.up && !SafariScreens.this.topBar() && dy < 0.0F) {
                    SafariScreens.this.openOverview(true);
                }
            }

            if (this.decided && !this.up) {
                SafariScreens.this.carryHeld = true;
                List<Tab> l = Safari.of(Safari.front().secret);
                int i = l.indexOf(Safari.front()) + (dx < 0.0F ? 1 : -1);
                SafariScreens.this.carryTo = i >= 0 && i < l.size() ? l.get(i) : null;
                boolean nothing = SafariScreens.this.carryTo == null && (dx > 0.0F || Safari.front().blank());
                SafariScreens.this.carry.snap(nothing ? dx * 0.3F : dx);
            }
        }

        @Override
        public void end(float dx, float dy, float vx, float vy) {
            if (!SafariScreens.this.carryHeld) {
                return;
            }

            SafariScreens.this.carryHeld = false;
            boolean far = Math.abs(dx) > SafariScreens.this.sw * 0.4F || Math.abs(vx) > 160.0F && Math.signum(vx) == Math.signum(dx);
            if (far && SafariScreens.this.carryTo != null) {
                click();
                SafariScreens.this.carry.to(Math.signum(dx) * (SafariScreens.this.sw + 4));
            } else {
                if (far && dx < 0.0F && !Safari.front().blank()) {
                    Tab n = Safari.open("", Safari.front(), Safari.front().secret, false);
                    n.from = null;
                    SafariScreens.this.carryTo = n;
                    SafariScreens.this.carry.to(-(SafariScreens.this.sw + 4));
                } else {
                    SafariScreens.this.carry.to(0.0F);
                }
            }
        }
    };

    @Override
    void startFinding(String text) {
        Tab t = Safari.front();
        if (t.page == null) {
            return;
        }

        this.closePanels(true);
        this.barsUp = true;
        this.finding = new Line("Find on Page", text, false, () -> this.findStep(shiftHeld() ? -1 : 1));
        this.finding.changed = 0L;
        this.foundFor = null;
        this.typeIn(this.finding);
    }

    void stopFinding() {
        if (this.finding != null) {
            if (this.line == this.finding) {
                this.typeIn(null);
            }

            this.finding = null;
            Tab t = Safari.front();
            if (t.page != null) {
                t.page.ask("P.find('')", null);
            }
        }
    }

    private void findStep(int by) {
        Tab t = Safari.front();
        if (t.page != null) {
            t.page.ask("P.findMove(" + by + ")", this::foundThis);
        }
    }

    private void foundThis(String s) {
        if (s != null && s.matches("\\[\\d+,\\d+]")) {
            String[] n = s.substring(1, s.length() - 1).split(",");
            this.foundAt = Integer.parseInt(n[0]);
            this.foundOf = Integer.parseInt(n[1]);
        }
    }

    private void drawFinding(Gfx g, float y) {
        Tab t = Safari.front();
        String now = this.finding.get();
        if (!now.equals(this.foundFor) && t.page != null && System.currentTimeMillis() - this.finding.changed > 180L) {
            this.foundFor = now;
            t.page.ask("P.find(" + new com.google.gson.Gson().toJson(now) + ")", this::foundThis);
        }

        float h = 12.0F * this.k;
        float s = even(0.7F * this.k);
        float x = this.sx + 5.0F * this.k;
        boolean narrow = this.sw < 130;
        float done = narrow ? 11.0F * this.k : this.font().width("Done") * s + 4.0F * this.k;
        float arrows = (narrow ? 21.0F : 24.0F) * this.k;
        float w = this.sw - 10.0F * this.k - done - arrows;
        Symbols.round(g, x, y, w, h, 4.0F * this.k, this.pillColor());
        Symbols.icon(g, "search", x + 5.0F * this.k, y + h / 2.0F, 6.4F * this.k, this.soft());
        String n = now.isEmpty() ? "" : this.foundOf == 0 ? "0" : this.foundAt + (narrow ? "/" : " of ") + this.foundOf;
        float cs = even(0.55F * this.k);
        float nw = this.font().width(n) * cs;
        this.lineBox(g, this.finding, x + 10.0F * this.k, y, w - 13.0F * this.k - nw, h, s, this.ink());
        this.text(g, n, x + w - nw - 3.0F * this.k, y + h / 2.0F - 3.6F * cs, cs, this.soft());
        float ax = x + w + 7.0F * this.k;
        int c = this.foundOf > 0 ? this.accent() : this.faint();
        Symbols.icon(g, "up", ax, y + h / 2.0F, 7.6F * this.k, c);
        this.tap(ax - 5.5F * this.k, y - 2.0F, ax + 5.5F * this.k, y + h + 2.0F, () -> this.findStep(-1));
        Symbols.icon(g, "down", ax + (narrow ? 10.0F : 11.0F) * this.k, y + h / 2.0F, 7.6F * this.k, c);
        this.tap(ax + 5.5F * this.k, y - 2.0F, ax + (narrow ? 15.0F : 16.5F) * this.k, y + h + 2.0F, () -> this.findStep(1));
        float dx = this.sx + this.sw - 4.0F * this.k;
        if (narrow) {
            Symbols.circle(g, dx - 4.6F * this.k, y + h / 2.0F, 4.6F * this.k, this.pillColor());
            Symbols.icon(g, "x", dx - 4.6F * this.k, y + h / 2.0F, 6.4F * this.k, this.soft());
        } else {
            this.right(g, "§lDone", dx, y + h / 2.0F - 3.6F * s, s, this.accent());
        }

        this.tap(dx - done - (narrow ? 0.0F : 2.0F), y - 2.0F, dx + 4.0F, y + h + 2.0F, this::stopFinding);
    }

    private final Glide editGlide = new Glide();
    private int editPick = -1;
    private final List<Runnable> editRows = new ArrayList<>();
    private String editFor = "";
    private int editFound = -1;
    private long editFoundAt;

    @Override
    void startEditing(Tab t) {
        if (t.page != null) {
            t.page.stopRolling();
        }

        this.closePanels(false);
        String search = Address.search(t.url);
        this.address = new Line("Search or enter website name", t.blank() ? "" : search != null ? search : t.url, false, this::submitAddress);
        this.address.changed = 0L;
        this.editing = true;
        this.editPick = -1;
        this.editGlide.reset();
        this.editFor = this.address.get();
        this.editFound = -1;
        this.typeIn(this.address);
    }

    void stopEditing() {
        this.editing = false;
        this.address = null;
        this.typeIn(null);
    }

    private void submitAddress() {
        if (this.editPick >= 0 && this.editPick < this.editRows.size()) {
            Runnable r = this.editRows.get(this.editPick);
            r.run();
            return;
        }

        this.address.takeRest();
        this.goTo(this.address.get());
    }

    void goTo(String typed) {
        this.closePanels(true);
        this.barsUp = true;
        Safari.go(typed);
    }

    private void drawEditing(Gfx g, Tab t, float status, boolean top) {
        this.modal(() -> {
        });
        float home = this.webWideShowing() ? 0.0F : 7.0F;
        float x = this.sx;
        float w = this.sw;
        int paper = this.startColor(t);
        float barH = 21.5F * this.k + (top ? 0.0F : home);
        float barY = top ? this.sy + status : this.sy + this.sh - barH;
        g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, paper);
        float listY = top ? barY + barH : this.sy + status;
        float listH = this.sh - status - barH - (top ? 0.0F : 0.0F);
        String typed = this.address.get();
        boolean fresh = typed.isEmpty() || this.address.changed == 0L && typed.equals(this.editFor) && this.address.some();
        if (this.address.changed != 0L && this.address.caret == typed.length() && !typed.isEmpty()) {
            String all = Suggest.finish(typed);
            this.address.rest = all == null ? "" : all.substring(typed.strip().length());
        } else if (this.address.changed == 0L) {
            this.address.rest = "";
        }

        this.editRows.clear();
        float room = this.webWideShowing() ? Math.min(w, 300.0F) : w;
        float lx = x + (w - room) / 2.0F;
        if (fresh) {
            this.editPick = -1;
            this.list(g, this.editGlide, x, listY, w, listH, y -> this.startRows(g, t, lx, y, room) + 6.0F);
        } else {
            this.list(g, this.editGlide, x, listY, w, listH, y -> this.suggestionRows(g, t, lx, y, room, typed) + 6.0F);
        }

        Symbols.rect(g, x, barY, w, barH, this.barColor());
        Symbols.rect(g, x, top ? barY + barH : barY, w, 1.0F / Symbols.ps, this.hair());
        float h = 13.5F * this.k;
        float py = barY + 4.0F * this.k;
        float s = even(0.72F * this.k);
        float cancel = 14.0F * this.k;
        float bx = lx + 5.0F * this.k;
        float bw = room - 10.0F * this.k - cancel;
        Symbols.round(g, bx, py, bw, h, 4.3F * this.k, this.pillColor());
        this.lineBox(g, this.address, bx + 5.0F * this.k, py, bw - 17.0F * this.k, h, s, this.ink());
        if (!typed.isEmpty()) {
            float cx = bx + bw - 6.4F * this.k;
            Symbols.icon(g, "xdisc", cx, py + h / 2.0F, 7.2F * this.k, this.soft());
            this.tap(cx - 6.0F * this.k, py, cx + 6.4F * this.k, py + h, () -> {
                this.address.set("");
                this.typeIn(this.address);
            });
        }

        float cx = bx + bw + cancel / 2.0F + 1.5F * this.k;
        Symbols.circle(g, cx, py + h / 2.0F, 6.0F * this.k, this.pillColor());
        Symbols.icon(g, "x", cx, py + h / 2.0F, 6.2F * this.k, this.soft());
        this.tap(cx - 7.0F * this.k, py - 2.0F, cx + 8.0F * this.k, py + h + 2.0F, this::stopEditing);
    }

    private float suggestionRows(Gfx g, Tab t, float x, float y, float w, String typed) {
        float m = 6.0F * this.k;
        float cw = w - m * 2.0F;
        float cx = x + m;
        y += 5.0F * this.k;
        List<Suggest.Page> pages = Suggest.pages(typed, 7);
        String finish = Suggest.finish(typed);
        String url = Address.typed(typed);
        if (finish != null || url != null) {
            Suggest.Page hit = pages.stream().filter(p -> finish != null && Address.host(p.entry().url()).equals(finish)).findFirst().orElse(null);
            String to = finish != null ? finish : typed;
            y = this.smallHead(g, "Top Hit", cx, y);
            String name = hit == null ? to : hit.entry().name();
            float top = y;
            Runnable go = () -> {
                if (hit != null && finish != null) {
                    this.visit(hit.entry().url());
                } else {
                    this.goTo(to);
                }
            };
            y = this.suggestion(g, null, hit == null ? Address.web(to) ? to : "https://" + to : hit.entry().url(), hit == null ? Address.plain(to) : name, hit == null ? "Go to site" : Address.shown(hit.entry().url()), cx, y, cw, true, true, go, null);
            y += 5.0F * this.k;
        }

        List<String> say = new ArrayList<>();
        if (url == null) {
            say.add(typed.strip());
        }

        for (String s : Suggest.searches(typed)) {
            if (!say.contains(s) && say.size() < 6 && !s.equalsIgnoreCase(typed.strip())) {
                say.add(s);
            }
        }

        if (!say.isEmpty()) {
            y = this.smallHead(g, Address.finder().name() + " Search", cx, y);

            for (int i = 0; i < say.size(); i++) {
                String s = say.get(i);
                y = this.suggestion(g, "search", null, s, null, cx, y, cw, i == 0, i == say.size() - 1, () -> this.visit(Address.searchFor(s)), () -> {
                    this.address.set(s);
                    this.address.changed = 0L;
                    this.typeIn(this.address);
                });
            }

            y += 5.0F * this.k;
        }

        List<Suggest.Page> rest = pages.stream().filter(p -> finish == null || !Address.host(p.entry().url()).equals(finish) || Address.plain(p.entry().url()).contains("/")).limit(5L).toList();
        if (!rest.isEmpty()) {
            y = this.smallHead(g, "Bookmarks and History", cx, y);

            for (int i = 0; i < rest.size(); i++) {
                WebStore.Entry e = rest.get(i).entry();
                y = this.suggestion(g, null, e.url(), e.name(), Address.shown(e.url()), cx, y, cw, i == 0, i == rest.size() - 1, () -> this.visit(e.url()), null);
            }

            y += 5.0F * this.k;
        }

        if (!t.blank() && t.page != null && typed.strip().length() > 1) {
            this.countOnPage(t, typed.strip());
            if (this.editFound > 0) {
                y = this.smallHead(g, "On This Page (" + this.editFound + (this.editFound == 1 ? " match)" : " matches)"), cx, y);
                String what = typed.strip();
                y = this.suggestion(g, "find", null, "Find “" + what + "”", null, cx, y, cw, true, true, () -> {
                    this.stopEditing();
                    this.startFinding(what);
                }, null);
            }
        }

        return y;
    }

    private void countOnPage(Tab t, String what) {
        long now = System.currentTimeMillis();
        if (!what.equals(this.editFor) && now - this.editFoundAt > 250L) {
            this.editFor = what;
            this.editFoundAt = now;
            t.page.ask(
                "(()=>{const s=(document.body?document.body.innerText:'').toLowerCase(),w="
                    + new com.google.gson.Gson().toJson(what.toLowerCase(Locale.ROOT))
                    + ";let n=0;for(let i=s.indexOf(w);i>=0&&n<999;i=s.indexOf(w,i+w.length))n++;return String(n)})()",
                r -> this.editFound = r != null && r.matches("\\d+") ? Integer.parseInt(r) : 0
            );
        }
    }

    private float smallHead(Gfx g, String s, float x, float y) {
        float z = even(0.56F * this.k);
        this.text(g, s, x + 2.0F * this.k, y, z, this.soft());
        return y + 8.0F * this.k;
    }

    private float suggestion(
        Gfx g, String icon, String url, String title, String under, float x, float y, float w, boolean first, boolean last, Runnable go, Runnable fill
    ) {
        float h = (under == null ? 13.5F : 17.0F) * this.k;
        int n = this.editRows.size();
        this.editRows.add(go);
        boolean on = n == this.editPick;
        float r = 4.0F * this.k;
        Symbols.round(g, x, y, w, h, first ? r : 0.0F, last ? r : 0.0F, on ? this.accent() : this.cell());
        int ink = on ? -1 : this.ink();
        int soft = on ? 0xCCFFFFFF : this.soft();
        float ix = x + 8.0F * this.k;
        if (icon != null) {
            Symbols.icon(g, icon, ix, y + h / 2.0F, 6.8F * this.k, soft);
        } else {
            float z = 10.0F * this.k;
            this.siteIcon(g, url, title, ix - z / 2.0F, y + (h - z) / 2.0F, z);
        }

        float tx = x + 16.0F * this.k;
        float room = w - 18.0F * this.k - (fill != null ? 12.0F * this.k : 0.0F);
        float s = even(0.68F * this.k);
        float s2 = even(0.54F * this.k);
        if (under == null) {
            String typed = this.address == null ? "" : this.address.get().strip().toLowerCase(Locale.ROOT);
            int space = typed.lastIndexOf(' ') + 1;
            if (this.font().width(title) * s * 0.74F > room && space > 0 && title.toLowerCase(Locale.ROOT).startsWith(typed)) {
                title = "…" + title.substring(space);
            }

            this.fitFrom(g, title, tx, y + h / 2.0F, s, room, ink);
        } else {
            this.text(g, this.cut(title, room / s), tx, y + 3.0F * this.k, s, ink);
            this.text(g, this.cut(under, room / s2), tx, y + 10.2F * this.k, s2, soft);
        }

        if (!last) {
            Symbols.rect(g, tx, y + h - 1.0F / Symbols.ps, x + w - tx, 1.0F / Symbols.ps, this.hair());
        }

        this.tap(x, y, x + w, y + h, go);
        if (fill != null) {
            float fx = x + w - 7.0F * this.k;
            Symbols.icon(g, "fillup", fx, y + h / 2.0F, 6.2F * this.k, soft);
            this.tap(fx - 6.0F * this.k, y, x + w, y + h, fill);
        }

        return y + h;
    }

    private float pullNow(Gfx g, Tab t, float x, float y, float w, int paper) {
        float room = 15.0F * this.k;
        if (this.press != Press.PULL && this.press != Press.GIVE) {
            if (this.refreshing) {
                boolean over = System.currentTimeMillis() - this.refreshAt > 500L && !this.loading(t) || System.currentTimeMillis() - this.refreshAt > 12000L;
                if (over) {
                    this.refreshing = false;
                }

                this.give.to(over ? 0.0F : room);
            } else {
                this.give.to(0.0F);
            }

            this.pull = this.give.update(this.dt);
        } else {
            this.give.snap(this.pull);
        }

        if (this.pull > 1.0F) {
            int ink = bright(paper) ? 0xFF7A7A80 : 0xFFB8B8BE;
            float a = Math.min(1.0F, this.pull / room);
            if (this.refreshing) {
                Symbols.spinner(g, x + w / 2.0F, y + this.pull / 2.0F, 9.0F * this.k, ink);
            } else {
                Symbols.ring(g, x + w / 2.0F, y + this.pull / 2.0F, 3.6F * this.k, 0.9F, a, alpha(ink, a));
            }
        }

        return this.pull;
    }

    private void drawSlide(Gfx g, Tab t, float top, float h, float foot) {
        float v = this.slide.value();
        boolean back = this.slideTo < 0;
        if (this.press != Press.EDGE && this.slide.resting(0.8F)) {
            if (!this.slideGo) {
                this.slideTo = 0;
                this.slide.snap(0.0F);
                this.drawPage(g, t, this.sx, top, this.sw, h, foot, true);
                return;
            }

            if (t.paints > this.slidePaints + 2 && !(t.page != null && t.page.stage.equals("loading")) || System.currentTimeMillis() - this.slideAt > 1500L) {
                this.slideTo = 0;
                this.slide.snap(0.0F);
                this.drawPage(g, t, this.sx, top, this.sw, h, foot, true);
                return;
            }
        }

        int paper = t.page != null && t.page.paper != -1 ? t.page.paper : this.dark() ? 0xFF000000 : 0xFFFFFFFF;
        float under;
        float over;
        if (back) {
            under = this.sx - (this.sw - v) * 0.3F;
            over = this.sx + v;
        } else {
            under = this.sx + v * 0.3F;
            over = this.sx + this.sw + v;
        }

        Images.LiveTexture shot = this.slideShot;
        if (back) {
            this.slidePicture(g, shot, under, top, h, paper);
            Symbols.rect(g, this.sx, top, over - this.sx, h, alpha(0x55000000, 1.0F - v / this.sw));
            this.edgeShadow(g, over, top, h);
            this.drawPage(g, t, over, top, this.sw, h, foot, false);
        } else {
            this.drawPage(g, t, under, top, this.sw, h, foot, false);
            Symbols.rect(g, this.sx, top, over - this.sx, h, alpha(0x55000000, -v / this.sw));
            this.edgeShadow(g, over, top, h);
            this.slidePicture(g, shot, over, top, h, paper);
        }
    }

    private void edgeShadow(Gfx g, float x, float y, float h) {
        for (int i = 0; i < 5; i++) {
            Symbols.rect(g, x - i - 1.0F, y, 1.0F, h, 30 - i * 6 << 24);
        }
    }

    private void slidePicture(Gfx g, Images.LiveTexture shot, float x, float y, float h, int paper) {
        Symbols.rect(g, x, y, this.sw, h, paper);
        if (shot != null) {
            g.push(x, y, (float)this.sw / shot.width);
            g.image(shot.id, 0, 0, shot.width, shot.height, 0, 0, shot.width, shot.height, shot.width, shot.height);
            g.pop();
        }
    }

    private void drawChosen(Gfx g, Tab t, float top) {
        if (t != this.chosenTab || t.page == null || this.covered(t) || this.slideTo != 0) {
            return;
        }

        WebPage.Chosen c = this.chosen;
        if (c.some() && c.first() != null && this.chosenMenu) {
            int blue = 0xFF0A84FF;
            float[] a = this.toScreen(c.first());
            float[] b = this.toScreen(c.last());
            g.scissor(this.sx, Math.round(top), this.sx + this.sw, Math.round(this.barTop));
            Symbols.rect(g, a[0] - 0.5F, a[1], 0.6F, a[3] - a[1], blue);
            Symbols.circle(g, a[0] - 0.2F, a[1] - 1.0F, 1.5F * this.k, blue);
            Symbols.rect(g, b[2] - 0.1F, b[1], 0.6F, b[3] - b[1], blue);
            Symbols.circle(g, b[2] + 0.2F, b[3] + 1.0F, 1.5F * this.k, blue);
            g.endScissor();
        }

        if (!this.chosenMenu || this.press == Press.GRIP || this.press == Press.PAGE && t.page.fingerMoved || t.page.rolling()) {
            return;
        }

        boolean some = c.some();
        if (!some && !this.chosenField) {
            this.chosenMenu = false;
            return;
        }

        float[] at = some && c.box() != null ? this.toScreen(c.box()) : this.chosenSpot;
        if (at == null) {
            return;
        }

        List<Object[]> l = new ArrayList<>();
        if (some && this.chosenField) {
            l.add(new Object[]{"Cut", (Runnable)() -> {
                this.copy(c.text(), "Copied");
                t.page.key("Backspace", "Backspace", 8, 0, null, null);
                this.chosenMenu = false;
            }});
        }

        if (some) {
            l.add(new Object[]{"Copy", (Runnable)() -> {
                this.copy(c.text(), "Copied");
                this.unchoose(t);
            }});
        }

        if (this.chosenField && !clipboard().isEmpty()) {
            l.add(new Object[]{"Paste", (Runnable)() -> {
                t.page.type(clipboard());
                this.chosenMenu = false;
            }});
        }

        l.add(new Object[]{"Select All", (Runnable)() -> t.page.chooseAll(n -> Minecraft.getInstance().execute(() -> this.chosen = n))});
        if (some && !this.chosenField) {
            l.add(new Object[]{"Search Web", (Runnable)() -> {
                String q = c.text().strip().replaceAll("\\s+", " ");
                this.unchoose(t);
                Safari.open(Address.searchFor(q.length() > 200 ? q.substring(0, 200) : q), t, t.secret, true);
            }});
            l.add(new Object[]{"Share", (Runnable)() -> this.shareInMessage(c.text().length() > 400 ? c.text().substring(0, 400) : c.text(), "text from " + Address.shown(t.url))});
        }

        float s = even(0.58F * this.k);
        float pad = 3.6F * this.k;
        float w = 0.0F;
        float more = 9.0F * this.k;

        for (Object[] o : l) {
            w += this.font().width((String)o[0]) * s + pad * 2.0F;
        }

        if (w > this.sw - 4) {
            List<Object[]> page = new ArrayList<>();
            int from = this.chosenFrom < l.size() ? this.chosenFrom : 0;
            w = more;
            int i = from;

            for (; i < l.size(); i++) {
                float iw = this.font().width((String)l.get(i)[0]) * s + pad * 2.0F;
                if (w + iw > this.sw - 4 && !page.isEmpty()) {
                    break;
                }

                w += iw;
                page.add(l.get(i));
            }

            int next = i < l.size() ? i : 0;
            page.add(new Object[]{null, (Runnable)() -> this.chosenFrom = next});
            l = page;
        } else {
            this.chosenFrom = 0;
        }

        float h = 11.0F * this.k;
        float x = Mth.clamp((at[0] + at[2]) / 2.0F - w / 2.0F, this.sx + 2.0F, Math.max(this.sx + 2.0F, this.sx + this.sw - w - 2.0F));
        float y = at[1] - h - 4.0F * this.k;
        if (y < top + 2.0F) {
            y = Math.min(at[3] + 5.0F * this.k, this.barTop - h - 3.0F);
        }

        y = Mth.clamp(y, top + 2.0F, this.barTop - h - 2.0F);
        Symbols.shadow(g, x, y, w, h, 3.4F * this.k, 3.0F, 70);
        Symbols.round(g, x, y, w, h, 3.4F * this.k, this.dark() ? 0xFF3A3A3C : 0xFFFDFDFD);
        float ix = x;

        for (int i = 0; i < l.size(); i++) {
            Object[] o = l.get(i);
            float iw = o[0] == null ? more : this.font().width((String)o[0]) * s + pad * 2.0F;
            if (o[0] == null) {
                Symbols.icon(g, "forward", ix + iw / 2.0F, y + h / 2.0F, 5.6F * this.k, this.ink());
            } else {
                this.text(g, (String)o[0], ix + pad, y + h / 2.0F - 3.6F * s, s, this.ink());
            }

            if (i > 0) {
                Symbols.rect(g, ix, y + 2.0F, 1.0F / Symbols.ps, h - 4.0F, this.hair());
            }

            this.tap(ix, y - 1.0F, ix + iw, y + h + 1.0F, (Runnable)o[1]);
            ix += iw;
        }
    }

    private void unchoose(Tab t) {
        this.chosenMenu = false;
        this.chosen = WebPage.NOTHING;
        if (t.page != null) {
            t.page.ask("P.none()", null);
        }
    }

    @Override
    float[] pagePlace() {
        return new float[]{this.px, this.py, this.u};
    }

    private float[] toScreen(float[] b) {
        return new float[]{this.px + b[0] * this.u, this.py + b[1] * this.u, this.px + b[2] * this.u, this.py + b[3] * this.u};
    }

    private double pageX(double x) {
        return (x - this.px) / this.u;
    }

    private double pageY(double y) {
        return (y - this.py) / this.u;
    }

    private boolean pageAt(double x, double y) {
        Tab t = Safari.front();
        return t.page != null
            && !t.blank()
            && t.page.error() == null
            && !t.crashed
            && !this.covered(t)
            && this.slideTo == 0
            && x >= this.px
            && x < this.px + this.pw
            && y >= this.py
            && y < (t.full ? this.sy + this.sh : this.barTop);
    }

    private void track(float x, float y) {
        int i = this.tracked++ % this.trackT.length;
        this.trackX[i] = x;
        this.trackY[i] = y;
        this.trackT[i] = System.nanoTime();
        this.lastX = x;
        this.lastY = y;
    }

    private float[] speed() {
        long now = System.nanoTime();
        int n = Math.min(this.tracked, this.trackT.length);
        if (n < 2) {
            return new float[2];
        }

        int newest = (this.tracked - 1) % this.trackT.length;
        int oldest = newest;

        for (int j = 1; j < n; j++) {
            int i = (this.tracked - 1 - j) % this.trackT.length;
            if (now - this.trackT[i] > 90_000_000L) {
                break;
            }

            oldest = i;
        }

        float s = (this.trackT[newest] - this.trackT[oldest]) / 1.0E9F;
        if (s < 0.004F || now - this.trackT[newest] > 80_000_000L) {
            return new float[2];
        }

        return new float[]{(this.trackX[newest] - this.trackX[oldest]) / s, (this.trackY[newest] - this.trackY[oldest]) / s};
    }

    double webX() {
        return this.lastX;
    }

    double webY() {
        return this.lastY;
    }

    boolean webPressed() {
        return this.press != Press.NONE;
    }

    boolean webDown(double mx, double my, int button) {
        float x = (float)mx;
        float y = (float)my;
        this.clickX = mx;
        this.clickY = my;
        Tab t = Safari.front();
        if (button == 3) {
            this.goBack();
            return true;
        } else if (button == 4) {
            t.go(false);

            return true;
        } else if (button == 1) {
            Runnable r = this.holdAt(x, y);
            if (r != null) {
                click();
                r.run();
            } else if (this.topHit(x, y) == null && this.pageAt(x, y)) {
                this.lookUnder(t, x, y, true);
            }

            return true;
        } else if (button == 2) {
            if (this.topHit(x, y) == null && this.pageAt(x, y)) {
                t.page.under(this.pageX(x), this.pageY(y), o -> Minecraft.getInstance().execute(() -> {
                    if (o != null && Address.web(o.link())) {
                        Safari.open(o.link(), t, t.secret, false);
                        this.toast("Opened in a new tab");
                    }
                }));
            }

            return true;
        }

        this.downX = x;
        this.downY = y;
        this.downAt = System.currentTimeMillis();
        this.tracked = 0;
        this.track(x, y);
        this.drag = null;
        this.downHit = this.topHit(x, y);
        this.downHold = this.holdAt(x, y);
        t.touchedNow();
        if (this.downHit != null || this.zoneAt(x, y) != null) {
            this.press = Press.WAIT;
            Drag d = this.zoneAt(x, y);
            if (d instanceof Glide gl) {
                gl.stop();
            }

            return true;
        }

        if (!this.pageAt(x, y)) {
            this.press = Press.DEAD;
            return true;
        }

        if (this.line != null) {
            this.typeIn(null);
        }

        if (this.chosenMenu && this.chosen.some() && this.chosen.first() != null) {
            float[] a = this.toScreen(this.chosen.first());
            float[] b = this.toScreen(this.chosen.last());
            float near = 6.0F * this.k;
            boolean end = Math.hypot(x - b[2], y - b[3]) < near || Math.hypot(x - b[2], y - (b[1] + b[3]) / 2.0F) < near;
            boolean start = Math.hypot(x - a[0], y - a[1]) < near || Math.hypot(x - a[0], y - (a[1] + a[3]) / 2.0F) < near;
            if (end || start) {
                t.page.grip(end);
                this.press = Press.GRIP;
                return true;
            }
        }

        this.chosenMenu = false;
        this.chosenFrom = 0;
        float edge = 5.0F * this.k;
        if (!this.webWideShowing() && x < this.sx + edge && this.canBack(t) || !this.webWideShowing() && x > this.sx + this.sw - edge && t.canGo(false)) {
            this.press = Press.EDGE;
            this.slideTo = 0;
            return true;
        }

        this.press = Press.PAGE;
        t.page.press(this.pageX(x), this.pageY(y));
        return true;
    }

    void webMove(double mx, double my) {
        float x = (float)mx;
        float y = (float)my;
        if (this.press == Press.NONE || x == this.lastX && y == this.lastY) {
            return;
        }

        this.track(x, y);
        float dx = x - this.downX;
        float dy = y - this.downY;
        boolean moved = Math.hypot(dx, dy) > 2.6F * this.k;
        Tab t = Safari.front();
        switch (this.press) {
            case WAIT:
                if (moved) {
                    Drag d = this.zoneFor(this.downX, this.downY, dx, dy);
                    if (d != null) {
                        this.press = Press.DRAG;
                        this.drag = d;
                        this.downX = x;
                        this.downY = y;
                        d.start(x - dx, y - dy);
                        d.move(0.0F, 0.0F);
                    } else if (Math.hypot(dx, dy) > 7.0F * this.k) {
                        this.press = Press.DEAD;
                    }
                }
                break;
            case DRAG:
                this.drag.move(dx, dy);
                break;
            case EDGE:
                if (this.slideTo == 0) {
                    if (!moved) {
                        break;
                    }

                    boolean back = this.downX < this.sx + this.sw / 2.0F;
                    if (Math.abs(dy) > Math.abs(dx) || back != dx > 0.0F) {
                        this.press = Press.PAGE;
                        t.page.press(this.pageX(this.downX), this.pageY(this.downY));
                        t.page.move(this.pageX(x), this.pageY(y));
                        break;
                    }

                    this.slideTo = back ? -1 : 1;
                    this.slideGo = false;
                    this.slideShot = null;
                    this.askSlideShot(t, back);
                }

                this.slide.snap(this.slideTo < 0 ? Mth.clamp(dx, 0.0F, this.sw) : Mth.clamp(dx, -this.sw, 0.0F));
                break;
            case PAGE:
                if (t.page == null) {
                    this.press = Press.DEAD;
                    break;
                }

                if (moved && !t.page.fingerMoved && !t.page.fingerTaken && Math.abs(dy) > Math.abs(dx) * 1.2F && !t.full) {
                    boolean down = dy > 0.0F;
                    if (down ? t.page.fingerPulls && t.page.scrollY <= 0.5 : t.page.fingerPushes && t.page.scrollY >= t.page.scrollMax - 1.0) {
                        t.page.cancel();
                        this.press = down ? Press.PULL : Press.GIVE;
                        this.downY = y;
                        break;
                    }
                }

                t.page.move(this.pageX(x), this.pageY(y));
                break;
            case PULL:
                this.pull = Math.max(0.0F, rubber(dy, this.ph)) + (this.refreshing ? 15.0F * this.k : 0.0F);
                break;
            case GIVE:
                this.pull = Math.min(0.0F, -rubber(-dy, this.ph));
                break;
            case GRIP:
                if (t.page != null) {
                    t.page.stretch(this.pageX(x), this.pageY(y), c -> Minecraft.getInstance().execute(() -> {
                        if (c.some()) {
                            this.chosen = c;
                        }
                    }));
                }
                break;
            default:
        }
    }

    private static float rubber(float d, float room) {
        return d <= 0.0F ? 0.0F : (1.0F - 1.0F / (d * 0.55F / room + 1.0F)) * room;
    }

    private void askSlideShot(Tab t, boolean back) {
        if (back && !t.canGo(true)) {
            if (t.from != null && t.from.small.prepare()) {
                this.slideShot = t.from.small;
            }

            return;
        }

        Tab.Visit v = t.peek(back);
        this.slideShot = v == null ? null : t.shot(v.url);
    }

    void webUp(double mx, double my) {
        Press was = this.press;
        if (was == Press.NONE) {
            return;
        }

        this.webMove(mx, my);
        was = this.press;
        this.press = Press.NONE;
        float x = (float)mx;
        float y = (float)my;
        float dx = x - this.downX;
        float dy = y - this.downY;
        float[] v = this.speed();
        Tab t = Safari.front();
        switch (was) {
            case WAIT:
                if (this.downHit != null) {
                    this.clickX = this.downX;
                    this.clickY = this.downY;
                    long before = System.nanoTime();
                    this.downHit.action().run();
                    if (!PhoneSounds.since(before)) {
                        click();
                    }
                }
                break;
            case DRAG:
                this.drag.end(dx, dy, v[0], v[1]);
                break;
            case EDGE:
                if (this.slideTo == 0) {
                    if (t.page != null) {
                        t.page.tap(this.pageX(this.downX), this.pageY(this.downY));
                    }
                } else {
                    boolean far = Math.abs(this.slide.value()) > this.sw * 0.45F || v[0] * -this.slideTo > 120.0F;
                    this.slideGo = far;
                    this.slide.to(far ? -this.slideTo * this.sw : 0.0F);
                    if (far) {
                        this.slidePaints = t.paints;
                        this.slideAt = System.currentTimeMillis();
                        if (this.slideTo < 0) {
                            this.goBackIn(t);
                        } else t.go(false);
                    }
                }
                break;
            case PAGE:
                if (t.page != null) {
                    t.page.release(this.pageX(x), this.pageY(y));
                    long now = System.currentTimeMillis();
                    boolean still = Math.hypot(dx, dy) < 2.6F * this.k && now - this.downAt < 300L;
                    boolean zooms = t.page.pinch < 0.97 || t.page.pinch > 1.03 || t.page.desktop();
                    if (still && zooms && now - this.tapAt < 330L && Math.hypot(x - this.tapX, y - this.tapY) < 5.0F * this.k) {
                        t.page.doubleTap(this.pageX(x), this.pageY(y));
                        this.tapAt = 0L;
                    } else {
                        this.tapAt = still ? now : 0L;
                        this.tapX = x;
                        this.tapY = y;
                    }
                }
                break;
            case PULL:
                if (!this.refreshing && this.pull > 17.0F * this.k) {
                    this.refreshing = true;
                    this.refreshAt = System.currentTimeMillis();
                    PhoneSounds.play(PhoneSounds.Kind.TICK);
                    t.reload();
                }
                break;
            case GRIP:
                this.chosenMenu = true;
                break;
            default:
        }
    }

    private void fingerTick() {
        if (this.press == Press.NONE) {
            return;
        }

        if (!this.leftHeld) {
            this.webUp(this.lastX, this.lastY);
            return;
        }

        boolean still = Math.hypot(this.lastX - this.downX, this.lastY - this.downY) <= 2.6F * this.k;
        if (!still || System.currentTimeMillis() - this.downAt < HOLD_MS) {
            return;
        }

        if (this.press == Press.WAIT) {
            Runnable r = this.downHold;
            if (r != null) {
                this.press = Press.DEAD;
                this.clickX = this.downX;
                this.clickY = this.downY;
                PhoneSounds.play(PhoneSounds.Kind.GRAB);
                r.run();
            }
        } else if (this.press == Press.PAGE) {
            Tab t = Safari.front();
            if (t.page != null && !t.page.fingerTaken && !t.page.fingerMoved) {
                t.page.cancel();
                this.press = Press.DEAD;
                this.lookUnder(t, this.downX, this.downY, false);
            }
        }
    }

    private void lookUnder(Tab t, float x, float y, boolean mouse) {
        double ax = this.pageX(x);
        double ay = this.pageY(y);
        t.page.under(ax, ay, o -> Minecraft.getInstance().execute(() -> {
            if (o == null || t.page == null) {
                return;
            }

            if (!o.link().isEmpty() && !o.link().startsWith("javascript:") || !o.image().isEmpty()) {
                PhoneSounds.play(PhoneSounds.Kind.GRAB);
                this.linkMenu(t, o, x, y);
                return;
            }

            this.chosenField = o.field();
            this.chosenSpot = new float[]{x, y - 3.0F, x, y + 3.0F};
            t.page.word(ax, ay, c -> Minecraft.getInstance().execute(() -> {
                this.chosen = c;
                this.chosenTab = t;
                this.chosenY = t.page == null ? 0.0 : t.page.scrollY;
                this.chosenStamp = t.page == null ? 0 : t.page.chosenStamp;
                this.chosenMenu = c.some() || o.field();
                if (this.chosenMenu) {
                    PhoneSounds.play(PhoneSounds.Kind.TICK);
                    if (this.leftHeld && this.press == Press.DEAD && !o.field()) {
                        t.page.grip(true);
                        this.press = Press.GRIP;
                    }
                } else if (mouse) {
                    this.pageMenu(t);
                }
            }));
        }));
    }

    boolean webWheel(double right, double up, double mx, double my) {
        if (this.app != PhoneUiBase.App.WEB) {
            return false;
        }

        if (HandPhone.handMode() && !this.flatOverlay()) {
            float[] p = HandPhone.toPhone(mx, my);
            if (p == null) {
                return true;
            }

            mx = p[0];
            my = p[1];
        }

        Drag z = null;

        for (float dy : new float[]{1.0F}) {
            z = this.zoneFor(mx, my, 0.0F, dy);
        }

        Tab t = Safari.front();
        if (z instanceof Glide g) {
            g.roll((float)(-up * 26.0F * this.k));
            return true;
        }

        if (z == this.pillDrag || my >= this.barTop && z == null) {
            my = this.py + this.ph / 2.0F;
        }

        if (this.pageAt(mx, my)) {
            if (ctrlHeld()) {
                t.page.pinch(this.pageX(mx), this.pageY(my), Math.pow(1.22, up));
            } else {
                double step = 100.0;
                double dx = -right * step;
                double dy = -up * step;
                if (shiftHeld() && dx == 0.0) {
                    dx = dy;
                    dy = 0.0;
                }

                t.page.wheel(this.pageX(mx), this.pageY(my), dx, dy);
            }
        }

        return true;
    }

    boolean webKey(int key, int modifiers) {
        if (this.app != PhoneUiBase.App.WEB) {
            return false;
        }

        boolean ctrl = (modifiers & 3264) != 0;
        boolean shift = (modifiers & 3) != 0;
        Tab t = Safari.front();
        if (key == 41) {
            return this.webEscape(t);
        }

        if (ctrl) {
            switch (key) {
                case 15:
                    this.startEditing(t);
                    return true;
                case 23:
                    if (shift) {
                        if (!Safari.reopen()) {
                            this.toast("No recently closed tabs");
                        }
                    } else {
                        this.newTab(t.secret);
                    }

                    return true;
                case 26:
                    Safari.close(t);
                    return true;
                case 21:
                    t.reload();
                    return true;
                case 9:
                    if (!t.blank()) {
                        this.startFinding("");
                    }

                    return true;
                case 7:
                    if (!t.blank()) {
                        this.toast(WebStore.add(WebStore.Shelf.BOOKMARKS, t.url, t.name()) ? "Bookmark added" : "Already in your bookmarks");
                    }

                    return true;
                case 45:
                case 86:
                    this.textSize(t, -1);
                    return true;
                case 46:
                case 87:
                    this.textSize(t, 1);
                    return true;
                case 39:
                case 98:
                    this.textSize(t, 0);
                    return true;
                case 43:
                    List<Tab> l = Safari.of(t.secret);
                    Safari.show(l.get(Math.floorMod(l.indexOf(t) + (shift ? -1 : 1), l.size())));
                    return true;
                default:
            }
        }

        if (key == 62) {
            t.reload();
            return true;
        }

        if (this.line != null && this.focused == this.webKeys) {
            return this.webLineKey(key, modifiers);
        }

        if (key == 40 && t.asking() != null) {
            this.sayYes(t, t.asking());
            return true;
        }

        if (this.covered(t) || t.page == null) {
            return false;
        }

        if (this.focused == this.webKeys) {
            this.pageKey(t, key, modifiers);
            return true;
        }

        if ((modifiers & 768) != 0 && (key == 80 || key == 79)) {
            if (key == 80) {
                this.goBackIn(t);
            } else {
                t.go(false);
            }

            return true;
        }

        switch (key) {
            case 79, 80, 81, 82, 74, 77, 75, 78, 43, 40 -> {
                this.pageKey(t, key, modifiers);
                return true;
            }
            case 44 -> {
                t.page.ask("P.hop(" + (shift ? "-" : "") + "innerHeight*0.85)", null);
                return true;
            }
            case 6, 4 -> {
                if (ctrl) {
                    if (key == 6 && this.chosen.some()) {
                        this.copy(this.chosen.text(), "Copied");
                    } else if (key == 4) {
                        t.page.chooseAll(c -> Minecraft.getInstance().execute(() -> {
                            this.chosen = c;
                            this.chosenTab = t;
                            this.chosenMenu = true;
                            this.chosenField = false;
                        }));
                    }

                    return true;
                }

                return false;
            }
            default -> {
                return false;
            }
        }
    }

    private boolean webLineKey(int key, int modifiers) {
        if (this.line == this.address && this.editing) {
            if (key == 81 || key == 82) {
                int n = this.editRows.size();
                if (n > 0) {
                    this.editPick = key == 81 ? Math.min(n - 1, this.editPick + 1) : Math.max(-1, this.editPick - 1);
                }

                return true;
            }

            if (key != 40 && key != 88) {
                this.editPick = -1;
            }
        }

        if (key == 43) {
            this.nextLine();
            return true;
        }

        this.line.key(key, modifiers);
        return true;
    }

    private void pageKey(Tab t, int key, int modifiers) {
        boolean ctrl = (modifiers & 192) != 0;
        boolean command = (modifiers & 3072) != 0;
        boolean shift = (modifiers & 3) != 0;
        boolean alt = (modifiers & 768) != 0;
        int m = (alt ? 1 : 0) | (ctrl ? 2 : 0) | (command ? 4 : 0) | (shift ? 8 : 0);
        WebPage p = t.page;
        if (ctrl || command) {
            switch (key) {
                case 25 -> {
                    p.type(clipboard());
                    return;
                }
                case 6, 27 -> {
                    p.chosenNow(c -> Minecraft.getInstance().execute(() -> {
                        if (c.some()) {
                            Minecraft.getInstance().keyboardHandler.setClipboard(c.text());
                            if (key == 27) {
                                p.key("Backspace", "Backspace", 8, 0, null, null);
                            }
                        }
                    }));
                    return;
                }
                default -> {
                }
            }
        }

        switch (key) {
            case 40, 88 -> p.key("Enter", "Enter", 13, m, "\r", null);
            case 42 -> p.key("Backspace", "Backspace", 8, m, null, null);
            case 43 -> p.key("Tab", "Tab", 9, m, null, null);
            case 76 -> p.key("Delete", "Delete", 46, m, null, null);
            case 74 -> p.key("Home", "Home", 36, m, null, null);
            case 77 -> p.key("End", "End", 35, m, null, null);
            case 75 -> p.key("PageUp", "PageUp", 33, m, null, null);
            case 78 -> p.key("PageDown", "PageDown", 34, m, null, null);
            case 79 -> p.key("ArrowRight", "ArrowRight", 39, m, null, null);
            case 80 -> p.key("ArrowLeft", "ArrowLeft", 37, m, null, null);
            case 81 -> p.key("ArrowDown", "ArrowDown", 40, m, null, null);
            case 82 -> p.key("ArrowUp", "ArrowUp", 38, m, null, null);
            default -> {
                if ((ctrl || command) && key >= 4 && key <= 29) {
                    char c = (char)('a' + key - 4);
                    String edit = switch (c) {
                        case 'a' -> "selectAll";
                        case 'z' -> shift ? "redo" : "undo";
                        case 'y' -> "redo";
                        default -> null;
                    };
                    p.key(String.valueOf(c), "Key" + Character.toUpperCase(c), Character.toUpperCase(c), m, null, edit);
                }
            }
        }
    }

    boolean webType(String s) {
        if (this.app != PhoneUiBase.App.WEB || this.focused != this.webKeys) {
            return false;
        }

        if (this.line != null) {
            this.line.type(s);
            return true;
        }

        Tab t = Safari.front();
        if (t.page != null && !this.covered(t)) {
            if (t.page.editing != 0 && s.codePointCount(0, s.length()) > 0 && s.codePointAt(0) > 0x7E) {
                t.page.type(s);
            } else {
                s.codePoints().forEach(c -> this.pageLetter(t, c));
            }
        }

        return true;
    }

    private void pageLetter(Tab t, int c) {
        String s = Character.toString(c);
        if (c > 0x7E) {
            t.page.type(s);
            return;
        }

        String code = Character.isLetter(c) ? "Key" + Character.toUpperCase((char)c) : Character.isDigit(c) ? "Digit" + (char)c : c == ' ' ? "Space" : "";
        int number = Character.isLetterOrDigit(c) ? Character.toUpperCase(c) : c == ' ' ? 32 : 0;
        t.page.key(s, code, number, Character.isUpperCase(c) ? 8 : 0, s, null);
    }

    private boolean webEscape(Tab t) {
        if (t.asking() != null || t.files != null || this.panelOpen()) {
            this.closeTop(t);
            return true;
        }

        if (this.editing) {
            this.stopEditing();
            return true;
        }

        if (this.finding != null) {
            this.stopFinding();
            return true;
        }

        if (this.overview.target() > 0.5F) {
            this.openOverview(false);
            return true;
        }

        if (t.full) {
            this.leaveFull();
            return true;
        }

        if (t.page != null && t.page.editing != 0) {
            t.page.ask("document.activeElement&&document.activeElement.blur()", null);
            t.page.editing = 0;
            if (!this.webWide) {
                this.focused = null;
            }

            return true;
        }

        if (this.webWide) {
            this.leaveWide();
            return true;
        }

        return false;
    }

    @Override
    void goBack() {
        if (this.app != PhoneUiBase.App.WEB) {
            super.goBack();
            return;
        }

        Tab t = Safari.front();
        if (this.panelOpen() || this.editing || this.finding != null || this.overview.target() > 0.5F || t.full || t.asking() != null || t.files != null) {
            this.webEscape(t);
        } else if (this.canBack(t)) {
            this.goBackIn(t);
        } else {
            this.webWide = false;
            super.goBack();
        }
    }

    @Override
    void onLeave(PhoneUiBase.App from) {
        super.onLeave(from);
        if (from == PhoneUiBase.App.WEB) {
            this.webWide = false;
            this.closePanels(true);
            this.stopFinding();
            this.overview.snap(0.0F);
            this.press = Press.NONE;
            this.carryHeld = false;
            this.carryTo = null;
            this.carry.snap(0.0F);
            Tab t = Safari.front();
            if (t.full) {
                this.leaveFull();
            }
        }
    }

    public String debugWeb() {
        Tab t = Safari.front();
        WebPage p = t.page;
        return "tabs=" + Safari.all().size() + " url=" + t.url + " title=" + t.name() + " engine=" + (Chromium.engine() != null) + " missing=" + Chromium.missing()
            + (p == null ? " page=none" : " stage=" + p.stage + " y=" + Math.round(p.scrollY) + "/" + Math.round(p.scrollMax) + " pinch=" + p.pinch + " edit=" + p.editing + " err=" + p.error()
                + " view=" + Math.round(p.wide()) + "x" + Math.round(p.high()) + " reader=" + p.reader + " sound=" + p.sound)
            + " pic=" + t.picture.width + "x" + t.picture.height + " paints=" + t.paints + " bars=" + this.bars.value() + " press=" + this.press + " typing=" + (this.focused == this.webKeys)
            + " line=" + (this.line == null ? "none" : this.line.get()) + " full=" + t.full + " wide=" + this.webWide;
    }

    public void debugWebGo(String s) {
        this.goTo(s);
    }

    public String debugWebFind(String css) {
        Tab t = Safari.front();
        if (t.page == null) {
            return "no page";
        }

        java.util.concurrent.CompletableFuture<String> f = new java.util.concurrent.CompletableFuture<>();
        t.page.ask("(()=>{const e=document.querySelector(" + new com.google.gson.Gson().toJson(css) + ");if(!e)return 'none';const b=e.getClientRects()[0]||e.getBoundingClientRect();return (b.x+b.width/2)+' '+(b.y+b.height/2)})()", f::complete);

        try {
            String[] p = f.get(4L, java.util.concurrent.TimeUnit.SECONDS).split(" ");
            return p.length < 2 ? p[0] : (this.px + Float.parseFloat(p[0]) * this.u) + " " + (this.py + Float.parseFloat(p[1]) * this.u);
        } catch (Exception e) {
            return "none";
        }
    }

    public String debugWebAsk(String js) {
        Tab t = Safari.front();
        java.util.concurrent.CompletableFuture<String> f = new java.util.concurrent.CompletableFuture<>();
        if (t.page == null) {
            return "no page";
        }

        t.page.ask(js, f::complete);

        try {
            return String.valueOf(f.get(5L, java.util.concurrent.TimeUnit.SECONDS));
        } catch (Exception e) {
            return "no answer";
        }
    }
}
