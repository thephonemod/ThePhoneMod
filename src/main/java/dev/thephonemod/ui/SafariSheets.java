package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.compat.PhoneSounds;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.Photos;
import dev.thephonemod.web.Address;
import dev.thephonemod.web.Downloads;
import dev.thephonemod.web.Safari;
import dev.thephonemod.web.SiteIcons;
import dev.thephonemod.web.Suggest;
import dev.thephonemod.web.Tab;
import dev.thephonemod.web.WebPage;
import dev.thephonemod.web.WebStore;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

abstract class SafariSheets extends SafariBase {
    private static final int[] SIZES = {50, 75, 85, 100, 115, 125, 150, 175, 200, 250, 300};
    private static final int[] TILES = {0xFF5E8BFF, 0xFFFF7A59, 0xFF34C759, 0xFFAF52DE, 0xFFFF9500, 0xFF00A7C4, 0xFFFF4F79, 0xFF8E8E93};

    boolean webWide;
    boolean editing;
    Line address;
    Line finding;
    String foundFor;
    int foundAt;
    int foundOf;
    int booksTab;
    final Spring overview = new Spring(0.0F, 250.0F, 1.0F);
    private final Glide tabsGlide = new Glide();
    private Line tabFind;
    private Sheet sheet;
    private Sheet leaving;
    private final Spring sheetUp = new Spring(0.0F, 260.0F, 1.0F);
    private float sheetPull;
    private Menu menu;
    private final Spring menuIn = new Spring(0.0F, 520.0F, 0.86F);
    private WebPage.Pick picking;
    private final Glide pickGlide = new Glide();
    private Tab.Ask askFor;
    private final Spring askIn = new Spring(0.0F, 480.0F, 0.9F);
    private Line askLine;
    private Line askLine2;
    private Object filesFor;
    private final Glide filesGlide = new Glide();
    private final Set<String> filesChosen = new LinkedHashSet<>();
    private boolean clearTabs;
    private Object swipeOf;
    private float swipeBy;
    private boolean swipeHeld;
    private Object swipeGone;

    abstract void visit(String url);

    abstract void startFinding(String text);

    abstract void startEditing(Tab t);

    abstract void leaveWide();

    boolean panelOpen() {
        return this.sheet != null || this.menu != null || Safari.front().pick != null;
    }

    void closePanels(boolean all) {
        this.closeSheet();
        this.menu = null;
        Safari.front().pick = null;
        if (all) {
            this.editing = false;
            this.address = null;
            this.tabFind = null;
            this.overview.to(0.0F);
            this.typeIn(this.finding);
        }
    }

    void closeTop(Tab t) {
        if (t.asking() != null) {
            this.typeIn(null);
            t.answer(null);
        } else if (this.menu != null) {
            this.menu = null;
        } else if (t.pick != null) {
            t.pick = null;
        } else if (t.files != null) {
            this.handFiles(t, null);
        } else if (this.sheet != null) {
            if (this.sheet.back != null) {
                this.sheet.back.run();
            } else {
                this.closeSheet();
            }
        }
    }

    void nextLine() {
        if (this.askLine != null && this.askLine2 != null) {
            Line l = this.line == this.askLine ? this.askLine2 : this.askLine;
            this.typeIn(l);
            l.all();
        }
    }

    void siteIcon(Gfx g, String url, String name, float x, float y, float size) {
        Images.LiveTexture t = SiteIcons.of(url);
        float s = Symbols.snap(size);
        x = Symbols.snap(x);
        y = Symbols.snap(y);
        if (t != null) {
            g.stamp(t.id, x, y, s, s, 0, 0, t.width, t.height, t.width, t.height, -1);
            return;
        }

        String host = Address.host(url);
        Symbols.round(g, x, y, s, s, s * 0.22F, TILES[Math.floorMod(host.hashCode(), TILES.length)]);
        String n = host.isEmpty() ? name : host;
        String l = n.isEmpty() ? "?" : n.substring(0, Character.charCount(n.codePointAt(0))).toUpperCase(Locale.ROOT);
        float z = even(s / 12.0F);
        this.text(g, "§l" + l, x + (s - this.font().width("§l" + l) * z) / 2.0F + z * 0.5F, y + (s - 7.0F * z) / 2.0F, z, -1);
    }

    float siteRow(Gfx g, WebStore.Entry e, float x, float y, float w, Runnable go, Runnable held) {
        float h = 17.0F * this.k;
        Symbols.round(g, x, y, w, h, 4.0F * this.k, this.cell());
        this.siteLine(g, e, x, y, w, h);
        this.tap(x, y, x + w, y + h, go);
        if (held != null) {
            this.hold(x, y, x + w, y + h, held);
        }

        return y + h;
    }

    private void siteLine(Gfx g, WebStore.Entry e, float x, float y, float w, float h) {
        float z = 11.0F * this.k;
        this.siteIcon(g, e.url(), e.name(), x + 3.5F * this.k, y + (h - z) / 2.0F, z);
        float tx = x + 17.5F * this.k;
        float s = even(0.68F * this.k);
        float s2 = even(0.54F * this.k);
        float room = x + w - tx - 3.0F * this.k;
        this.text(g, this.cut(e.name(), room / s), tx, y + 3.0F * this.k, s, this.ink());
        this.text(g, this.cut(Address.shown(e.url()), room / s2), tx, y + 10.2F * this.k, s2, this.soft());
    }

    static final class Item {
        final String label;
        final String icon;
        final Runnable run;
        boolean red;
        boolean off;
        boolean on;
        boolean gap;

        Item(String label, String icon, Runnable run) {
            this.label = label;
            this.icon = icon;
            this.run = run;
        }

        Item red() {
            this.red = true;
            return this;
        }

        Item off(boolean v) {
            this.off = v;
            return this;
        }

        Item on(boolean v) {
            this.on = v;
            return this;
        }

        Item gap() {
            this.gap = true;
            return this;
        }
    }

    final class Menu {
        String title;
        String under;
        String url;
        final List<Item> items = new ArrayList<>();
        final float x;
        final float y;
        final Glide glide = new Glide();
        Tab sizes;

        Menu(float x, float y) {
            this.x = x;
            this.y = y;
        }

        Item add(String label, String icon, Runnable run) {
            Item i = new Item(label, icon, run);
            this.items.add(i);
            return i;
        }
    }

    Menu newMenu(float x, float y) {
        return new Menu(x, y);
    }

    void open(Menu m) {
        if (!m.items.isEmpty()) {
            this.menu = m;
            this.menuIn.snap(0.0F);
            this.menuIn.to(1.0F);
        }
    }

    private static String icon(Item i) {
        return i.on ? "check" : i.icon;
    }

    private void drawTheMenu(Gfx g) {
        Menu m = this.menu;
        float in = this.menuIn.update(this.dt);
        this.modal(() -> this.menu = null);
        Symbols.rect(g, this.sx, this.sy, this.sw, this.sh, alpha(0x40000000, in));
        float row = 13.0F * this.k;
        float gap = 3.0F * this.k;
        float s = even(0.68F * this.k);
        float want = 78.0F * this.k;

        for (Item i : m.items) {
            want = Math.max(want, this.font().width(i.label) * s + 23.0F * this.k);
        }

        float w = Math.min(want, this.sw - 8.0F);
        float head = m.title == null ? 0.0F : 19.0F * this.k;
        float sizes = m.sizes == null ? 0.0F : 15.0F * this.k;
        float all = head + sizes;

        for (int n = 0; n < m.items.size(); n++) {
            all += row + (m.items.get(n).gap && n > 0 ? gap : 0.0F);
        }

        float top = this.sy + (this.webWide ? 4.0F : 14.0F);
        float bottom = this.sy + this.sh - (this.webWide ? 4.0F : 9.0F);
        float h = Math.min(all, bottom - top);
        float x = Mth.clamp(m.x - w * 0.3F, this.sx + 4.0F, this.sx + this.sw - w - 4.0F);
        float y = m.y + h + 4.0F <= bottom ? m.y + 4.0F : m.y - h - 4.0F >= top ? m.y - h - 4.0F : bottom - h;
        float grow = 0.72F + 0.28F * in;
        float ax = Mth.clamp(m.x, x, x + w);
        float ay = Mth.clamp(m.y, y, y + h);
        boolean moving = in < 0.98F || in > 1.02F;
        if (moving) {
            float dx = ax * (1.0F - grow);
            float dy = ay * (1.0F - grow);
            g.push(dx, dy, grow);
        }

        float r = 5.5F * this.k;
        Symbols.shadow(g, x, y, w, h, r, 5.0F, 110);
        Symbols.round(g, x, y, w, h, r, this.dark() ? 0xFF2A2A2D : 0xFFFAFAFB);
        float yy = y;
        if (m.title != null) {
            float z = 11.0F * this.k;
            float tx = x + 5.0F * this.k;
            if (m.url != null) {
                this.siteIcon(g, m.url, m.title, tx, y + 4.0F * this.k, z);
                tx += z + 4.0F * this.k;
            }

            float room = x + w - tx - 4.0F * this.k;
            float s2 = even(0.54F * this.k);
            this.text(g, this.cut(m.title, room / s), tx, y + (m.under == null ? 6.6F : 4.0F) * this.k, s, this.ink());
            if (m.under != null) {
                this.text(g, this.cut(m.under, room / s2), tx, y + 11.2F * this.k, s2, this.soft());
            }

            yy += head;
            Symbols.rect(g, x, yy, w, 1.0F / Symbols.ps, this.hair());
        }

        if (m.sizes != null) {
            this.drawSizes(g, m.sizes, x, yy, w, sizes);
            yy += sizes;
            Symbols.rect(g, x, yy, w, 1.0F / Symbols.ps, this.hair());
        }

        float bx = x;
        this.list(g, m.glide, x, yy, w, y + h - yy, t -> {
            float iy = t;

            for (int n = 0; n < m.items.size(); n++) {
                Item i = m.items.get(n);
                if (n > 0) {
                    if (i.gap) {
                        Symbols.rect(g, bx, iy, w, gap, this.dark() ? 0xFF1A1A1C : 0xFFE9E9EC);
                        iy += gap;
                    } else {
                        Symbols.rect(g, bx, iy, w, 1.0F / Symbols.ps, this.hair());
                    }
                }

                int c = i.off ? this.faint() : i.red ? this.red() : this.ink();
                float room = w - (icon(i) == null ? 9.0F : 18.0F) * this.k;
                float z = Math.max(s * 0.72F, Math.min(s, room / Math.max(1, this.font().width(i.label))));
                this.text(g, this.cut(i.label, room / z + 0.5F), bx + 5.0F * this.k, iy + row / 2.0F - 3.6F * z, z, c);
                String icon = i.on ? "check" : i.icon;
                if (icon != null) {
                    Symbols.icon(g, icon, bx + w - 8.0F * this.k, iy + row / 2.0F, 7.6F * this.k, i.on ? this.accent() : c);
                }

                if (!i.off) {
                    this.tap(bx, iy, bx + w, iy + row, () -> {
                        if (this.menu == m) {
                            this.menu = null;
                        }

                        i.run.run();
                    });
                }

                iy += row;
            }

            return iy;
        });
        if (moving) {
            g.pop();
        }
    }

    private void drawSizes(Gfx g, Tab t, float x, float y, float w, float h) {
        boolean reading = t.page != null && t.page.reader == 2;
        String now = reading ? Config.num("safari.reader.size", 19) + " pt" : Math.round(WebStore.zoom(Address.host(t.url)) * 100.0) + "%";
        float third = w / 3.0F;
        float s = even(0.68F * this.k);
        this.middle(g, "A", x + third / 2.0F, y + h / 2.0F - 3.0F * this.k, even(0.62F * this.k), this.ink());
        this.middle(g, now, x + w / 2.0F, y + h / 2.0F - 3.6F * s, s, this.ink());
        this.middle(g, "A", x + w - third / 2.0F, y + h / 2.0F - 4.6F * this.k, even(1.15F * this.k), this.ink());
        Symbols.rect(g, x + third, y + 3.0F, 1.0F / Symbols.ps, h - 6.0F, this.hair());
        Symbols.rect(g, x + third * 2.0F, y + 3.0F, 1.0F / Symbols.ps, h - 6.0F, this.hair());
        this.tap(x, y, x + third, y + h, () -> this.textSize(t, -1));
        this.tap(x + third, y, x + third * 2.0F, y + h, () -> this.textSize(t, 0));
        this.tap(x + third * 2.0F, y, x + w, y + h, () -> this.textSize(t, 1));
    }

    void textSize(Tab t, int by) {
        if (t.blank() || t.page == null) {
            return;
        }

        if (t.page.reader == 2) {
            int n = by == 0 ? 19 : Mth.clamp((int)Config.num("safari.reader.size", 19) + by * 2, 13, 35);
            Config.put("safari.reader.size", String.valueOf(n));
            this.readNow(t);
            return;
        }

        String host = Address.host(t.url);
        int now = (int)Math.round(WebStore.zoom(host) * 100.0);
        int i = 0;

        for (int j = 0; j < SIZES.length; j++) {
            if (Math.abs(SIZES[j] - now) < Math.abs(SIZES[i] - now)) {
                i = j;
            }
        }

        int next = by == 0 ? 100 : SIZES[Mth.clamp(i + by, 0, SIZES.length - 1)];
        WebStore.zoom(host, next / 100.0);
        t.page.zoom(next / 100.0);
        if (this.menu == null) {
            this.toast(next + "%");
        }
    }

    private void readNow(Tab t) {
        if (t.page != null) {
            int paper = (int)Config.num("safari.reader.paper", this.dark() ? 3 : 0);
            t.page.ask("P.read(" + paper + "," + (int)Config.num("safari.reader.size", 19) + "," + Config.flag("safari.reader.serif", false) + ")", null);
        }
    }

    private float menuY() {
        return Config.opt("safari.bar", "bottom").equals("top") || this.webWide ? (float)this.clickY + 6.0F : (float)this.clickY - 6.0F;
    }

    void pageMenu(Tab t) {
        if (t.blank()) {
            this.settingsSheet();
            return;
        }

        Menu m = this.newMenu((float)this.clickX, this.menuY());
        WebPage p = t.page;
        if (p != null && p.error() == null) {
            m.sizes = t;
            if (p.reader == 2) {
                m.add("Hide Reader", "reader", () -> p.ask("P.unread()", null));
                String[] names = {"White", "Sepia", "Gray", "Black"};
                int now = (int)Config.num("safari.reader.paper", this.dark() ? 3 : 0);

                for (int i = 0; i < 4; i++) {
                    int n = i;
                    Item it = m.add(names[i] + " Background", null, () -> {
                        Config.put("safari.reader.paper", String.valueOf(n));
                        this.readNow(t);
                    }).on(now == i);
                    if (i == 0) {
                        it.gap();
                    }
                }

                boolean serif = Config.flag("safari.reader.serif", false);
                m.add(serif ? "Plain Letters" : "Book Letters", "pencil", () -> {
                    Config.put("safari.reader.serif", String.valueOf(!serif));
                    this.readNow(t);
                });
            } else {
                if (p.reader == 1) {
                    m.add("Show Reader", "reader", () -> this.readNow(t));
                }

                m.add("Find on Page", "find", () -> this.startFinding(""));
                boolean desktop = p.desktop();
                m.add(desktop ? "Request Mobile Website" : "Request Desktop Website", desktop ? "phone" : "computer", () -> {
                    WebStore.desktop(Address.host(t.url), !desktop);
                    p.desktop(!desktop);
                    t.reload();
                });
            }
        }

        m.add(this.webWide ? "Back to the Phone" : "Full Screen", this.webWide ? "shrink" : "expand", () -> {
            if (this.webWide) {
                this.leaveWide();
            } else {
                this.webWide = true;
            }
        }).gap();
        boolean marked = WebStore.has(WebStore.Shelf.BOOKMARKS, t.url);
        m.add(marked ? "Remove Bookmark" : "Add Bookmark", "book", () -> {
            if (marked) {
                WebStore.remove(WebStore.Shelf.BOOKMARKS, t.url);
                this.toast("Bookmark removed");
            } else {
                this.keep(WebStore.Shelf.BOOKMARKS, t.url, t.name());
            }
        });
        boolean liked = WebStore.has(WebStore.Shelf.FAVORITES, t.url);
        m.add(liked ? "Remove from Favorites" : "Add to Favorites", liked ? "starfull" : "star", () -> {
            if (liked) {
                WebStore.remove(WebStore.Shelf.FAVORITES, t.url);
                this.toast("Removed from Favorites");
            } else {
                this.keep(WebStore.Shelf.FAVORITES, t.url, t.name());
            }
        });
        if (!Downloads.items().isEmpty()) {
            m.add("Downloads", "download", this::downloadsSheet).gap();
        }

        Item set = m.add("Safari Settings", "gear", this::settingsSheet);
        if (Downloads.items().isEmpty()) {
            set.gap();
        }

        this.open(m);
    }

    void keep(WebStore.Shelf shelf, String url, String name) {
        boolean fresh = WebStore.add(shelf, url, name);
        String where = switch (shelf) {
            case FAVORITES -> "Favorites";
            case BOOKMARKS -> "Bookmarks";
            case READING -> "Reading List";
        };
        this.toast(fresh ? "Added to " + where : "Already in " + where);
    }

    void linkMenu(Tab t, WebPage.Under o, float x, float y) {
        Menu m = this.newMenu(x, y);
        boolean link = Address.web(o.link());
        String label = o.text() == null || o.text().isBlank() ? "" : o.text().strip().replaceAll("\\s+", " ");
        if (link) {
            m.title = label.isEmpty() ? Address.shown(o.link()) : label;
            m.under = o.link().replaceFirst("^https?://(www\\.)?", "");
            m.url = o.link();
            m.add("Open", "external", () -> t.go(o.link()));
            m.add("Open in New Tab", "plus", () -> Safari.open(o.link(), t, t.secret, true));
            m.add("Open in Background", "tabs", () -> {
                Safari.open(o.link(), t, t.secret, false);
                this.toast("Opened in a new tab");
            });
            if (!t.secret) {
                m.add("Open in Private Tab", "hand", () -> Safari.open(o.link(), null, true, true));
            }

            m.add("Add to Reading List", "glasses", () -> this.keep(WebStore.Shelf.READING, o.link(), label)).gap();
            m.add("Copy Link", "copy", () -> this.copy(o.link(), "Link copied"));
            m.add("Share…", "share", () -> this.shareSheet(o.link(), label.isEmpty() ? o.link() : label));
        } else if (!o.link().isEmpty()) {
            String plain = o.link().replaceFirst("^(mailto|tel|sms):", "");
            m.title = plain;
            m.add("Copy", "copy", () -> this.copy(plain, "Copied"));
        }

        if (!o.image().isEmpty()) {
            if (m.title == null) {
                m.title = o.alt() == null || o.alt().isBlank() ? "Image" : o.alt().strip();
                m.under = o.image().startsWith("data:") ? null : Address.shown(o.image());
            }

            m.add("Save to Photos", "photo", () -> this.savePicture(t, o.image())).gap();
            if (Address.web(o.image())) {
                m.add("Open Image in New Tab", "external", () -> Safari.open(o.image(), t, t.secret, true));
                m.add("Copy Image Address", "link", () -> this.copy(o.image(), "Address copied"));
            }
        }

        this.open(m);
    }

    private void savePicture(Tab t, String url) {
        if (t.page == null) {
            return;
        }

        t.page.image(url, data -> {
            Thread th = new Thread(() -> {
                String say = "Couldn't save that picture";
                if (data != null) {
                    try {
                        java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(data));
                        if (img != null) {
                            Photos.saveImported(img, data[0] == (byte)0x89);
                            say = "Saved to Photos";
                        }
                    } catch (java.io.IOException | RuntimeException e) {
                        dev.thephonemod.ThePhoneMod.LOG.debug("The Phone Mod: couldn't save a picture from the web", e);
                    }
                }

                String s = say;
                Minecraft.getInstance().execute(() -> this.toast(s));
            }, "The Phone Mod picture");
            th.setDaemon(true);
            th.start();
        });
    }

    void addressMenu(Tab t) {
        Menu m = this.newMenu((float)this.clickX, this.menuY());
        if (!t.blank()) {
            m.add("Copy", "copy", () -> this.copy(t.url, "Link copied"));
        }

        String c = clipboard().strip();
        if (!c.isEmpty()) {
            boolean url = Address.typed(c) != null;
            m.add(url ? "Paste and Go" : "Paste and Search", url ? "external" : "search", () -> {
                this.closePanels(true);
                Safari.go(c.length() > 2000 ? c.substring(0, 2000) : c.replaceAll("\\s+", " "));
            });
        }

        if (!t.blank()) {
            m.add("Share…", "share", () -> this.shareSheet(t.url, t.name()));
        }

        m.add(Config.opt("safari.bar", "bottom").equals("top") ? "Show Bottom Address Bar" : "Show Top Address Bar", "menu", this::swapBar).gap();
        this.open(m);
    }

    private void swapBar() {
        Config.put("safari.bar", Config.opt("safari.bar", "bottom").equals("top") ? "bottom" : "top");
    }

    void booksMenu(Tab t) {
        Menu m = this.newMenu((float)this.clickX, this.menuY());
        if (!t.blank()) {
            m.add("Add Bookmark", "book", () -> this.keep(WebStore.Shelf.BOOKMARKS, t.url, t.name()));
            m.add("Add to Reading List", "glasses", () -> this.keep(WebStore.Shelf.READING, t.url, t.name()));
            m.add("Add to Favorites", "star", () -> this.keep(WebStore.Shelf.FAVORITES, t.url, t.name()));
        }

        m.add("Bookmarks", "book", () -> this.booksSheet(0)).gap();
        m.add("Reading List", "glasses", () -> this.booksSheet(1));
        m.add("History", "clock", () -> this.booksSheet(2));
        this.open(m);
    }

    void newTab(boolean secret) {
        this.closePanels(true);
        Safari.open("", null, secret, true);
    }

    void tabsMenu(Tab t) {
        Menu m = this.newMenu((float)this.clickX, this.menuY());
        int n = Safari.of(t.secret).size();
        m.add("New Tab", "plus", () -> this.newTab(false));
        m.add("New Private Tab", "hand", () -> this.newTab(true));
        if (!Safari.recentlyClosed().isEmpty()) {
            m.add("Recently Closed Tabs", "clock", () -> this.closedMenu(m.x, m.y));
        }

        m.add("Close This Tab", "x", () -> Safari.close(t)).red().gap();
        if (n > 1) {
            m.add("Close All " + n + " Tabs", "trash", () -> Safari.closeAll(t.secret)).red();
        }

        this.open(m);
    }

    private void closedMenu(float x, float y) {
        Menu m = this.newMenu(x, y);
        m.title = "Recently Closed Tabs";

        for (String[] c : Safari.recentlyClosed()) {
            m.add(c[1] == null || c[1].isBlank() ? Address.shown(c[0]) : c[1], null, () -> {
                this.closePanels(true);
                Safari.open(c[0], null, false, true);
            });
            if (m.items.size() >= 12) {
                break;
            }
        }

        this.open(m);
    }

    void pastMenu(Tab t, boolean back) {
        Menu m = this.newMenu((float)this.clickX, this.menuY());

        for (Tab.Visit v : t.visits(back)) {
            if (m.items.size() < 14) {
                m.add(v.title.isBlank() ? Address.shown(v.url) : v.title, null, () -> t.goTo(v));
            }
        }

        this.open(m);
    }

    void entryMenu(WebStore.Entry e, WebStore.Shelf shelf) {
        Menu m = this.newMenu((float)this.clickX, (float)this.clickY);
        m.title = e.name();
        m.under = Address.shown(e.url());
        m.url = e.url();
        m.add("Open in New Tab", "plus", () -> {
            Tab f = Safari.front();
            this.closePanels(true);
            Safari.open(e.url(), null, f.secret, true);
        });
        m.add("Copy Link", "copy", () -> this.copy(e.url(), "Link copied"));
        m.add("Share…", "share", () -> this.shareSheet(e.url(), e.name()));
        if (shelf != null) {
            if (shelf != WebStore.Shelf.READING) {
                m.add("Edit Name", "pencil", () -> this.renameSheet(e, shelf)).gap();
                int i = WebStore.list(shelf).indexOf(e);
                if (i > 0) {
                    m.add("Move to the Front", "up", () -> WebStore.move(shelf, i, 0));
                }
            }

            m.add("Delete", "trash", () -> WebStore.remove(shelf, e.url())).red();
        } else {
            m.add("Add to Favorites", "star", () -> this.keep(WebStore.Shelf.FAVORITES, e.url(), e.name())).gap();
            m.add("Remove from History", "trash", () -> {
                String host = Address.host(e.url());
                new ArrayList<>(WebStore.visits()).stream().filter(v -> Address.host(v.url()).equals(host)).forEach(WebStore::forget);
            }).red();
        }

        this.open(m);
    }

    interface Rows {
        float draw(Gfx g, float x, float y, float w);
    }

    final class Sheet {
        final String title;
        final Rows rows;
        final Glide glide = new Glide();
        Rows head;
        Runnable back;
        String done = "Done";
        Runnable onDone;
        float tall = 0.9F;
        float need = 60.0F;

        Sheet(String title, Rows rows) {
            this.title = title;
            this.rows = rows;
        }
    }

    Sheet sheet(String title, Rows rows) {
        return new Sheet(title, rows);
    }

    void open(Sheet s) {
        boolean first = this.sheet == null;
        this.sheet = s;
        this.menu = null;
        this.typeIn(null);
        if (first) {
            this.sheetPull = 0.0F;
            this.sheetUp.snap(this.leaving == null ? 0.0F : this.sheetUp.value());
        }

        this.leaving = null;
        this.sheetUp.to(1.0F);
    }

    void closeSheet() {
        if (this.sheet != null) {
            this.leaving = this.sheet;
            this.sheet = null;
            this.sheetUp.to(0.0F);
            if (this.line != null && this.line != this.address && this.line != this.finding) {
                this.typeIn(null);
            }
        }
    }

    private void drawSheet(Gfx g, Sheet s, boolean live) {
        float up = Math.max(0.0F, this.sheetUp.update(this.dt));
        if (!live && up < 0.004F) {
            this.leaving = null;
            this.sheetPull = 0.0F;
            return;
        }

        Symbols.rect(g, this.sx, this.sy, this.sw, this.sh, alpha(0x70000000, up));
        if (live) {
            this.modal(this::closeSheet);
        }

        int from = this.hits.size();
        float w = this.webWide ? Math.min(this.sw, 230.0F) : this.sw;
        float x = this.sx + (this.sw - w) / 2.0F;
        float headH = 15.0F * this.k;
        float most = this.sh - (this.webWide ? 6.0F : 15.0F);
        float h = s.tall > 0.0F ? most * s.tall : Math.min(most, s.need + headH + 12.0F);
        float y = this.sy + this.sh - (h - this.sheetPull) * up;
        g.scissor(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh);
        Symbols.round(g, x, y, w, h + 20.0F, 7.0F * this.k, 0.0F, this.ground());
        Symbols.round(g, x + w / 2.0F - 6.0F * this.k, y + 1.8F * this.k, 12.0F * this.k, 1.3F * this.k, 0.7F * this.k, this.faint());
        float cy = y + 9.0F * this.k;
        float ts = even(0.74F * this.k);
        float side = this.font().width("§l" + s.done) * ts;
        String title = "§l" + s.title;
        float lead = s.back != null ? 15.0F * this.k : 6.0F * this.k;
        if (this.font().width(title) * ts <= w - side * 2.0F - 16.0F * this.k) {
            this.middle(g, title, x + w / 2.0F, cy - 3.6F * ts, ts, this.ink());
        } else {
            this.fitFrom(g, title, x + lead, cy, ts, w - side - lead - 9.0F * this.k, this.ink());
        }

        if (live) {
            this.tap(x, y, x + w, this.sy + this.sh, () -> {
            });
            this.zone(x, y, x + w, y + headH, this.sheetDrag);
        }

        if (s.back != null) {
            Symbols.icon(g, "back", x + 7.0F * this.k, cy, 8.4F * this.k, this.accent());
            this.tap(x, y + 3.0F, x + 17.0F * this.k, y + headH, s.back);
        }

        this.right(g, "§l" + s.done, x + w - 6.0F * this.k, cy - 3.6F * ts, ts, this.accent());
        this.tap(x + w - side - 11.0F * this.k, y + 3.0F, x + w, y + headH, s.onDone != null ? s.onDone : this::closeSheet);
        float top = y + headH;
        if (s.head != null) {
            top = s.head.draw(g, x, top, w);
        }

        float bottom = this.sy + this.sh;
        float listTop = top;
        if (bottom - top > 4.0F) {
            this.list(g, s.glide, x, top, w, bottom - top, t -> {
                float end = s.rows.draw(g, x, t, w) + 11.0F;
                s.need = end - t + (listTop - y - headH);
                return end;
            });
        }

        g.endScissor();
        if (!live) {
            while (this.hits.size() > from) {
                this.hits.remove(this.hits.size() - 1);
            }
        }
    }

    private final Drag sheetDrag = new Drag() {
        @Override
        public boolean wants(float dx, float dy) {
            return Math.abs(dy) > Math.abs(dx);
        }

        @Override
        public void start(float x, float y) {
        }

        @Override
        public void move(float dx, float dy) {
            SafariSheets.this.sheetPull = Math.max(0.0F, dy);
        }

        @Override
        public void end(float dx, float dy, float vx, float vy) {
            if (dy > SafariSheets.this.sh * 0.25F || vy > 140.0F) {
                float up = SafariSheets.this.sheetUp.value();
                SafariSheets.this.closeSheet();
                SafariSheets.this.sheetUp.impulse(-vy / SafariSheets.this.sh * up);
            } else {
                SafariSheets.this.sheetBack = true;
            }
        }
    };
    private boolean sheetBack;

    float cells(Gfx g, List<Item> l, float x, float y, float w) {
        float row = 14.0F * this.k;
        float s = even(0.7F * this.k);
        float r = 4.4F * this.k;

        for (int n = 0; n < l.size(); n++) {
            Item i = l.get(n);
            boolean first = n == 0;
            boolean last = n == l.size() - 1;
            Symbols.round(g, x, y, w, row, first ? r : 0.0F, last ? r : 0.0F, this.cell());
            int c = i.off ? this.faint() : i.red ? this.red() : this.ink();
            String icon = i.on ? "check" : i.icon;
            this.fitFrom(g, i.label, x + 5.0F * this.k, y + row / 2.0F, s, w - (icon == null ? 10.0F : 20.0F) * this.k, c);
            if (icon != null) {
                Symbols.icon(g, icon, x + w - 8.0F * this.k, y + row / 2.0F, 7.8F * this.k, i.on ? this.accent() : c);
            }

            if (!last) {
                Symbols.rect(g, x + 5.0F * this.k, y + row - 1.0F / Symbols.ps, w - 5.0F * this.k, 1.0F / Symbols.ps, this.hair());
            }

            if (!i.off) {
                this.tap(x, y, x + w, y + row, i.run);
            }

            y += row;
        }

        return y + 5.0F * this.k;
    }

    float groupHead(Gfx g, String s, float x, float y) {
        float z = even(0.54F * this.k);
        this.fitFrom(g, s, x + 4.0F * this.k, y + 3.6F * z, z, this.sw - 20.0F * this.k, this.soft());
        return y + 7.6F * this.k;
    }

    float note(Gfx g, String s, float x, float y, float w) {
        float z = even(0.54F * this.k);

        for (String l : this.lines(s, (w - 8.0F * this.k) / z, 9)) {
            this.text(g, l, x + 4.0F * this.k, y - 2.0F * this.k, z, this.soft());
            y += 9.6F * z;
        }

        return y + 3.0F * this.k;
    }

    void shareSheet(String url, String title) {
        boolean web = Address.web(url);
        Sheet s = this.sheet("Share", (g, x, y, w) -> {
            float m = 6.0F * this.k;
            float cw = w - m * 2.0F;
            float cx = x + m;
            y += 1.0F * this.k;
            WebStore.Entry e = new WebStore.Entry(url, title, 0L);
            float h = 17.0F * this.k;
            Symbols.round(g, cx, y, cw, h, 4.4F * this.k, this.cell());
            if (web) {
                this.siteLine(g, e, cx, y, cw, h);
            } else {
                float z = even(0.62F * this.k);
                float ty = y + 3.6F * this.k;

                for (String l : this.lines(url, (cw - 9.0F * this.k) / z, 2)) {
                    this.text(g, l, cx + 4.5F * this.k, ty, z, this.ink());
                    ty += 9.0F * z;
                }
            }

            y += h + 6.0F * this.k;
            String[][] apps = {{"message", "Message"}, {"copy", "Copy"}, {"glasses", "Read Later"}, {"globe", "Browser"}};
            int[] colors = {0xFF34C759, 0xFF8E8E93, 0xFFFF9500, 0xFF0A84FF};
            Runnable[] runs = {() -> {
                this.closePanels(true);
                this.shareInMessage(url, title.isBlank() ? url : title);
            }, () -> {
                this.copy(url, web ? "Link copied" : "Copied");
                this.closeSheet();
            }, () -> {
                this.keep(WebStore.Shelf.READING, url, title);
                this.closeSheet();
            }, () -> {
                this.closeSheet();
                Compat.openUrl(url);
            }};
            int n = web ? 4 : 2;
            float step = cw / 4.0F;
            float z = 16.0F * this.k;

            for (int i = 0; i < n; i++) {
                float ax = cx + step * (i + 0.5F);
                Symbols.round(g, ax - z / 2.0F, y, z, z, z * 0.24F, colors[i]);
                Symbols.icon(g, apps[i][0], ax, y + z / 2.0F, z * 0.62F, -1);
                float t = even(0.5F * this.k);
                this.fit(g, apps[i][1], ax, y + z + 5.0F * this.k, t, step - 1.0F, this.ink());
                this.tap(ax - step / 2.0F, y - 1.0F, ax + step / 2.0F, y + z + 8.0F * this.k, runs[i]);
            }

            y += z + 12.0F * this.k;
            if (web) {
                Tab t = Safari.front();
                boolean here = url.equals(t.url);
                List<Item> a = new ArrayList<>();
                a.add(new Item("Add Bookmark", "book", () -> {
                    this.closeSheet();
                    this.keep(WebStore.Shelf.BOOKMARKS, url, title);
                }));
                a.add(new Item("Add to Favorites", "star", () -> {
                    this.closeSheet();
                    this.keep(WebStore.Shelf.FAVORITES, url, title);
                }));
                if (here) {
                    a.add(new Item("Find on Page", "find", () -> {
                        this.closeSheet();
                        this.startFinding("");
                    }));
                }

                y = this.cells(g, a, cx, y, cw);
            }

            return y;
        });
        s.tall = 0.0F;
        s.need = 90.0F * this.k;
        this.open(s);
    }

    private Line bookFind;

    void booksSheet(int tab) {
        this.booksTab = tab;
        this.bookFind = new Line("Search", "", false, () -> this.typeIn(null));
        String[] names = {"Bookmarks", "Reading List", "History"};
        Sheet s = this.sheet(names[tab], (g, x, y, w) -> this.bookRows(g, x, y, w));
        s.head = (g, x, y, w) -> {
            float m = 6.0F * this.k;
            float h = 12.0F * this.k;
            float cw = (w - m * 2.0F) / 3.0F;
            Symbols.round(g, x + m, y, w - m * 2.0F, h, 4.0F * this.k, this.dark() ? 0xFF2C2C2E : 0xFFE3E3E8);
            String[] icons = {"book", "glasses", "clock"};

            for (int i = 0; i < 3; i++) {
                float cx = x + m + cw * i;
                if (i == tab) {
                    Symbols.round(g, cx + 0.8F, y + 0.8F, cw - 1.6F, h - 1.6F, 3.4F * this.k, this.dark() ? 0xFF636366 : -1);
                }

                Symbols.icon(g, icons[i], cx + cw / 2.0F, y + h / 2.0F, 8.0F * this.k, i == tab ? this.accent() : this.soft());
                int n = i;
                this.tap(cx, y - 1.0F, cx + cw, y + h + 1.0F, () -> {
                    if (n != tab) {
                        this.booksSheet(n);
                    }
                });
            }

            y += h + 4.0F * this.k;
            float fh = 11.5F * this.k;
            Symbols.round(g, x + m, y, w - m * 2.0F, fh, 3.8F * this.k, this.dark() ? 0xFF2C2C2E : 0xFFE3E3E8);
            Symbols.icon(g, "search", x + m + 5.5F * this.k, y + fh / 2.0F, 6.4F * this.k, this.soft());
            this.lineBox(g, this.bookFind, x + m + 11.0F * this.k, y, w - m * 2.0F - 14.0F * this.k, fh, even(0.66F * this.k), this.ink());
            return y + fh + 4.0F * this.k;
        };
        this.open(s);
    }

    private static boolean fits(WebStore.Entry e, String words) {
        String all = (e.name() + " " + e.url()).toLowerCase(Locale.ROOT);

        for (String w : words.toLowerCase(Locale.ROOT).strip().split("\\s+")) {
            if (!all.contains(w)) {
                return false;
            }
        }

        return true;
    }

    private float bookRows(Gfx g, float x, float y, float w) {
        float m = 6.0F * this.k;
        float cx = x + m;
        float cw = w - m * 2.0F;
        String q = this.bookFind.get();
        if (this.booksTab == 2) {
            return this.pastRows(g, cx, y, cw, q);
        }

        if (this.booksTab == 0) {
            y = this.shelfRows(g, "Favorites", WebStore.Shelf.FAVORITES, cx, y, cw, q);
            y = this.shelfRows(g, "Bookmarks", WebStore.Shelf.BOOKMARKS, cx, y, cw, q);
        } else {
            y = this.shelfRows(g, null, WebStore.Shelf.READING, cx, y, cw, q);
        }

        return y;
    }

    private void nothing(Gfx g, String s, float x, float y, float w) {
        float z = even(0.66F * this.k);

        for (String l : this.lines(s, (w - 10.0F) / z, 4)) {
            this.middle(g, l, x + w / 2.0F, y, z, this.soft());
            y += 10.0F * z;
        }
    }

    private float shelfRows(Gfx g, String title, WebStore.Shelf shelf, float x, float y, float w, String q) {
        List<WebStore.Entry> l = new ArrayList<>(WebStore.list(shelf));
        if (!q.isBlank()) {
            l.removeIf(e -> !fits(e, q));
        }

        if (l.isEmpty()) {
            if (shelf == WebStore.Shelf.FAVORITES) {
                return y;
            }

            this.nothing(g, !q.isBlank() ? "No results" : shelf == WebStore.Shelf.READING ? "Hold a link or press Share to save pages for later" : "Pages you bookmark show up here", x, y + 12.0F * this.k, w);
            return y + 34.0F * this.k;
        }

        if (title != null) {
            y = this.groupHead(g, title, x, y);
        }

        return this.entryRows(g, l, x, y, w, e -> WebStore.remove(shelf, e.url()), shelf, false) + 6.0F * this.k;
    }

    private float entryRows(Gfx g, List<WebStore.Entry> l, float x, float y, float w, java.util.function.Consumer<WebStore.Entry> gone, WebStore.Shelf shelf, boolean past) {
        float h = 17.0F * this.k;
        float r = 4.4F * this.k;

        for (int i = 0; i < l.size(); i++) {
            WebStore.Entry e = l.get(i);
            if (y + h < this.sy || y > this.sy + this.sh) {
                y += h;
                continue;
            }

            float by = this.swiped(e, () -> gone.accept(e), w);
            float a = i == 0 ? r : 0.0F;
            float b = i == l.size() - 1 ? r : 0.0F;
            if (by < 0.0F) {
                Symbols.round(g, x, y, w, h, a, b, this.red());
                Symbols.icon(g, "trash", x + w - Math.max(8.0F * this.k, -by / 2.0F), y + h / 2.0F, 8.4F * this.k, -1);
            }

            g.scissor((int)Math.floor(x), this.sy, (int)Math.ceil(x + w), this.sy + this.sh);
            Symbols.round(g, x + by, y, w, h, a, b, this.cell());
            this.siteLine(g, e, x + by, y, w, h);
            if (i < l.size() - 1) {
                Symbols.rect(g, x + by + 17.5F * this.k, y + h - 1.0F / Symbols.ps, w - 17.5F * this.k, 1.0F / Symbols.ps, this.hair());
            }

            g.endScissor();
            this.tap(x, y, x + w, y + h, () -> this.visit(e.url()));
            this.hold(x, y, x + w, y + h, () -> this.entryMenu(e, past ? null : shelf));
            this.zone(x, y, x + w, y + h, this.swipe(e, w, false));
            y += h;
        }

        return y;
    }

    private float pastRows(Gfx g, float x, float y, float w, String q) {
        List<WebStore.Entry> all = WebStore.visits();
        if (all.isEmpty()) {
            this.nothing(g, "Pages you visit show up here", x, y + 12.0F * this.k, w);
            return y + 34.0F * this.k;
        }

        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now();
        List<WebStore.Entry> day = new ArrayList<>();
        LocalDate of = null;
        int shown = 0;

        for (int i = 0; i <= all.size(); i++) {
            WebStore.Entry e = i < all.size() ? all.get(i) : null;
            if (e != null && !q.isBlank() && !fits(e, q)) {
                continue;
            }

            LocalDate d = e == null ? null : Instant.ofEpochMilli(e.at()).atZone(zone).toLocalDate();
            if (of != null && !of.equals(d) || e == null || shown > 400) {
                if (!day.isEmpty()) {
                    long ago = of.until(today, java.time.temporal.ChronoUnit.DAYS);
                    String name = ago == 0L ? "Today" : ago == 1L ? "Yesterday" : ago < 7L ? of.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                        : of.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + of.getDayOfMonth();
                    y = this.groupHead(g, name, x, y);
                    y = this.entryRows(g, day, x, y, w, WebStore::forget, null, true) + 5.0F * this.k;
                    day = new ArrayList<>();
                }
            }

            if (e == null || shown > 400) {
                break;
            }

            of = d;
            if (day.isEmpty() || !Address.same(day.get(day.size() - 1).url(), e.url())) {
                day.add(e);
                shown++;
            }
        }

        if (shown == 0) {
            this.nothing(g, "No results", x, y + 12.0F * this.k, w);
            y += 30.0F * this.k;
        }

        return this.cells(g, List.of(new Item("Clear History…", "trash", () -> this.clearSheet(() -> this.booksSheet(2))).red()), x, y, w);
    }

    void renameSheet(WebStore.Entry e, WebStore.Shelf shelf) {
        boolean books = this.sheet != null;
        Runnable back = () -> {
            this.typeIn(null);
            if (books) {
                this.booksSheet(0);
            } else {
                this.closeSheet();
            }
        };
        Line[] l = new Line[1];
        Runnable save = () -> {
            WebStore.rename(shelf, e, l[0].get());
            back.run();
        };
        l[0] = new Line("Name", e.name(), false, save);
        Sheet s = this.sheet("Edit", (g, x, y, w) -> {
            float m = 6.0F * this.k;
            float h = 14.0F * this.k;
            Symbols.round(g, x + m, y, w - m * 2.0F, h, 4.4F * this.k, this.cell());
            this.lineBox(g, l[0], x + m + 5.0F * this.k, y, w - m * 2.0F - 10.0F * this.k, h, even(0.7F * this.k), this.ink());
            return this.note(g, e.url(), x + m, y + h + 5.0F * this.k, w - m * 2.0F);
        });
        s.done = "Save";
        s.onDone = save;
        s.back = back;
        s.tall = 0.55F;
        this.open(s);
        this.typeIn(l[0]);
    }

    void downloadsSheet() {
        Sheet s = this.sheet("Downloads", (g, x, y, w) -> {
            float m = 6.0F * this.k;
            float cx = x + m;
            float cw = w - m * 2.0F;
            float h = 17.0F * this.k;
            List<Downloads.Item> l = Downloads.items();
            if (l.isEmpty()) {
                this.nothing(g, "Nothing downloaded yet", cx, y + 8.0F * this.k, cw);
                return y + 26.0F * this.k;
            }

            for (int i = 0; i < l.size(); i++) {
                Downloads.Item d = l.get(i);
                float r = 4.4F * this.k;
                Symbols.round(g, cx, y, cw, h, i == 0 ? r : 0.0F, i == l.size() - 1 ? r : 0.0F, this.cell());
                Symbols.icon(g, d.state == 1 ? "check" : d.state == 2 ? "warning" : "download", cx + 8.0F * this.k, y + h / 2.0F, 8.4F * this.k, d.state == 2 ? this.red() : this.accent());
                float z = even(0.68F * this.k);
                float z2 = even(0.54F * this.k);
                float room = cw - 21.0F * this.k;
                this.text(g, this.cut(d.name, room / z), cx + 17.5F * this.k, y + 3.0F * this.k, z, this.ink());
                String u = d.state == 1 ? Downloads.size(Math.max(d.size, d.done)) : d.state == 2 ? "Stopped" : Downloads.size(d.done) + (d.size > 0L ? " of " + Downloads.size(d.size) : "");
                this.text(g, this.cut(u, room / z2), cx + 17.5F * this.k, y + 10.2F * this.k, z2, this.soft());
                if (d.state == 0 && d.size > 0L) {
                    Symbols.rect(g, cx + 17.5F * this.k, y + h - 1.4F * this.k, room * Math.min(1.0F, (float)d.done / d.size), 0.8F * this.k, this.accent());
                }

                y += h;
            }

            y += 6.0F * this.k;
            return this.cells(g, List.of(new Item("Open Downloads Folder", "folder", () -> Compat.openUrl(Downloads.folder().toUri().toString()))), cx, y, cw);
        });
        s.tall = 0.0F;
        this.open(s);
    }

    private void toggle(Gfx g, String label, boolean on, float x, float y, float w, boolean first, boolean last, Runnable r) {
        float row = 14.0F * this.k;
        float c = 4.4F * this.k;
        float s = even(0.7F * this.k);
        Symbols.round(g, x, y, w, row, first ? c : 0.0F, last ? c : 0.0F, this.cell());
        this.text(g, this.cut(label, (w - 26.0F * this.k) / s), x + 5.0F * this.k, y + row / 2.0F - 3.6F * s, s, this.ink());
        float tw = 14.0F * this.k;
        float th = 8.4F * this.k;
        float tx = x + w - tw - 4.0F * this.k;
        float ty = y + (row - th) / 2.0F;
        Symbols.round(g, tx, ty, tw, th, th / 2.0F, on ? 0xFF34C759 : this.dark() ? 0xFF48484A : 0xFFE3E3E8);
        float d = th - 1.4F * this.k;
        Symbols.circle(g, on ? tx + tw - th / 2.0F : tx + th / 2.0F, ty + th / 2.0F, d / 2.0F, -1);
        if (!last) {
            Symbols.rect(g, x + 5.0F * this.k, y + row - 1.0F / Symbols.ps, w - 5.0F * this.k, 1.0F / Symbols.ps, this.hair());
        }

        this.tap(x, y, x + w, y + row, r);
    }

    private void choice(Gfx g, String label, String now, float x, float y, float w, boolean first, boolean last, Runnable r) {
        float row = 14.0F * this.k;
        float c = 4.4F * this.k;
        float s = even(0.7F * this.k);
        Symbols.round(g, x, y, w, row, first ? c : 0.0F, last ? c : 0.0F, this.cell());
        float room = w - 18.0F * this.k;
        float all = (this.font().width(label) + this.font().width(now)) * s;
        if (all > room) {
            s = Math.max(s * 0.74F, s * room / all);
        }

        this.text(g, label, x + 5.0F * this.k, y + row / 2.0F - 3.6F * s, s, this.ink());
        this.right(g, this.cut(now, room / s - this.font().width(label) + 0.5F), x + w - 10.0F * this.k, y + row / 2.0F - 3.6F * s, s, this.soft());
        Symbols.icon(g, "forward", x + w - 6.0F * this.k, y + row / 2.0F, 5.6F * this.k, this.faint());
        if (!last) {
            Symbols.rect(g, x + 5.0F * this.k, y + row - 1.0F / Symbols.ps, w - 5.0F * this.k, 1.0F / Symbols.ps, this.hair());
        }

        this.tap(x, y, x + w, y + row, r);
    }

    private void flip(String key, boolean def) {
        Config.put(key, String.valueOf(!Config.flag(key, def)));
    }

    void settingsSheet() {
        Sheet s = this.sheet("Safari Settings", (g, x, y, w) -> {
            float m = 6.0F * this.k;
            float cx = x + m;
            float cw = w - m * 2.0F;
            float row = 14.0F * this.k;
            y = this.groupHead(g, "Search", cx, y);
            this.choice(g, "Search Engine", Address.finder().name(), cx, y, cw, true, false, () -> {
                Menu q = this.newMenu((float)this.clickX, (float)this.clickY);

                for (Address.Finder f : Address.FINDERS) {
                    q.add(f.name(), null, () -> Config.put("safari.search", f.key())).on(f == Address.finder());
                }

                this.open(q);
            });
            y += row;
            this.toggle(g, "Suggestions", Suggest.on(), cx, y, cw, false, true, () -> this.flip("safari.suggest", true));
            y = this.note(g, "What you type goes to the search engine to get suggestions, except in private tabs.", cx, y + row + 5.0F * this.k, cw);
            y = this.groupHead(g, "Tabs", cx, y + 1.0F * this.k);
            boolean top = Config.opt("safari.bar", "bottom").equals("top");
            this.choice(g, "Address Bar", top ? "Top" : "Bottom", cx, y, cw, true, false, this::swapBar);
            y += row;
            this.toggle(g, "Website Tinting", Config.flag("safari.tint", true), cx, y, cw, false, true, () -> this.flip("safari.tint", true));
            y += row + 5.0F * this.k;
            y = this.groupHead(g, "General", cx, y);
            this.toggle(g, "Block Pop-ups", Safari.blockPopups(), cx, y, cw, true, true, () -> this.flip("safari.popups", true));
            y += row + 5.0F * this.k;
            return this.cells(g, List.of(new Item("Clear History and Data", null, () -> this.clearSheet(this::settingsSheet)).red()), cx, y, cw);
        });
        this.open(s);
    }

    private long clearing;

    private void clearSheet(Runnable back) {
        this.clearTabs = false;
        long now = System.currentTimeMillis();
        ZoneId zone = ZoneId.systemDefault();
        long today = LocalDate.now().atTime(LocalTime.MIN).atZone(zone).toInstant().toEpochMilli();
        String[] names = {"Last hour", "Today", "Today and yesterday", "All history"};
        long[] since = {now - 3600000L, today, today - 86400000L, 0L};
        int[] at = {3};
        Sheet s = this.sheet("Clear History", (g, x, y, w) -> {
            float m = 6.0F * this.k;
            float cx = x + m;
            float cw = w - m * 2.0F;
            y = this.groupHead(g, "Timeframe", cx, y);
            List<Item> l = new ArrayList<>();

            for (int i = 0; i < 4; i++) {
                int n = i;
                l.add(new Item(names[i], null, () -> at[0] = n).on(at[0] == i));
            }

            y = this.cells(g, l, cx, y, cw);
            this.toggle(g, "Close All Tabs", this.clearTabs, cx, y, cw, true, true, () -> this.clearTabs = !this.clearTabs);
            y += 19.0F * this.k;
            y = this.note(g, "Clears the pages you visited, and signs you out of websites: their cookies and other data go too, whatever the timeframe.", cx, y, cw);
            boolean busy = System.currentTimeMillis() - this.clearing < 8000L;
            return this.cells(g, List.of(new Item(busy ? "Clearing…" : "Clear History", null, () -> {
                this.clearing = System.currentTimeMillis();
                Safari.forget(since[at[0]], this.clearTabs, () -> Minecraft.getInstance().execute(() -> {
                    this.clearing = 0L;
                    this.closePanels(true);
                    this.toast("Cleared");
                }));
            }).red().off(busy)), cx, y, cw);
        });
        s.back = back;
        this.open(s);
    }

    private void handFiles(Tab t, List<String> l) {
        java.util.function.Consumer<List<String>> f = t.files;
        t.files = null;
        this.filesChosen.clear();
        if (f != null) {
            f.accept(l);
        }
    }

    boolean webFiles(List<Path> l) {
        Tab t = Safari.front();
        if (this.app != PhoneUiBase.App.WEB || t.files == null || l.isEmpty()) {
            return false;
        }

        this.handFiles(t, l.stream().limit(t.manyFiles ? 50 : 1).map(p -> p.toAbsolutePath().toString()).toList());
        return true;
    }

    private void drawFiles(Gfx g, Tab t) {
        if (this.filesFor != t.files) {
            this.filesFor = t.files;
            this.filesGlide.reset();
            this.filesChosen.clear();
            Photos.refresh();
        }

        this.modal(() -> this.handFiles(t, null));
        Symbols.rect(g, this.sx, this.sy, this.sw, this.sh, 0x70000000);
        float w = this.webWide ? Math.min(this.sw, 230.0F) : this.sw;
        float x = this.sx + (this.sw - w) / 2.0F;
        float y = this.sy + this.sh * 0.14F;
        float bottom = this.sy + this.sh;
        Symbols.round(g, x, y, w, bottom - y, 7.0F * this.k, 0.0F, this.ground());
        this.tap(x, y, x + w, bottom, () -> {
        });
        float s = even(0.74F * this.k);
        float cy = y + 9.0F * this.k;
        this.text(g, "Cancel", x + 6.0F * this.k, cy - 3.6F * s, s, this.accent());
        this.tap(x, y, x + 32.0F * this.k, y + 16.0F * this.k, () -> this.handFiles(t, null));
        this.middle(g, "§lPhotos", x + w / 2.0F, cy - 3.6F * s, s, this.ink());
        if (t.manyFiles) {
            boolean some = !this.filesChosen.isEmpty();
            this.right(g, "§lAdd", x + w - 6.0F * this.k, cy - 3.6F * s, s, some ? this.accent() : this.faint());
            this.tap(x + w - 24.0F * this.k, y, x + w, y + 16.0F * this.k, () -> {
                if (!this.filesChosen.isEmpty()) {
                    this.handFiles(t, this.filesChosen.stream().map(r -> Photos.resolve(r).toAbsolutePath().toString()).toList());
                }
            });
        }

        float m = 6.0F * this.k;
        float top = this.cells(g, List.of(new Item("Choose File…", "folder", () -> this.chooseFile(t))), x + m, y + 17.0F * this.k, w - m * 2.0F);
        List<String> kinds = t.fileKinds == null ? List.of() : t.fileKinds;
        boolean pictures = kinds.isEmpty() || kinds.stream().anyMatch(q -> q.contains("image") || q.contains("*/*") || q.matches("(?i)\\.(png|jpe?g|gif|webp)"));
        List<String> roll = pictures ? Photos.roll() : List.of();
        if (roll.isEmpty()) {
            this.nothing(g, pictures ? "No photos on this phone yet" : "This site wants another kind of file", x, top + 12.0F * this.k, w);
            this.note(g, "You can also drop a file on the phone.", x + m, bottom - 22.0F * this.k, w - m * 2.0F);
            return;
        }

        int cols = this.webWide ? 5 : 3;
        float gap = 1.2F;
        float z = (w - gap * (cols - 1)) / cols;
        this.list(g, this.filesGlide, x, top, w, bottom - top, ly -> {
            for (int i = 0; i < roll.size() && i < 600; i++) {
                float px = x + i % cols * (z + gap);
                float py = ly + i / cols * (z + gap);
                if (py + z < top || py > bottom) {
                    continue;
                }

                String rel = roll.get(i);
                Images.LiveTexture p = Photos.texture(rel, 96);
                Symbols.rect(g, px, py, z, z, this.cell());
                if (p != null) {
                    int q = Math.min(p.width, p.height);
                    g.stamp(p.id, Symbols.snap(px), Symbols.snap(py), Symbols.snap(z), Symbols.snap(z), (p.width - q) / 2, (p.height - q) / 2, q, q, p.width, p.height, -1);
                }

                if (this.filesChosen.contains(rel)) {
                    Symbols.rect(g, px, py, z, z, 0x55FFFFFF);
                    Symbols.circle(g, px + z - 5.0F * this.k, py + z - 5.0F * this.k, 3.6F * this.k, this.accent());
                    Symbols.icon(g, "check", px + z - 5.0F * this.k, py + z - 5.0F * this.k, 5.0F * this.k, -1);
                }

                this.tap(px, py, px + z, py + z, () -> {
                    if (!t.manyFiles) {
                        this.handFiles(t, List.of(Photos.resolve(rel).toAbsolutePath().toString()));
                    } else if (!this.filesChosen.remove(rel)) {
                        this.filesChosen.add(rel);
                    }
                });
            }

            return ly + (Math.min(600, roll.size()) + cols - 1) / cols * (z + gap) + 8.0F;
        });
    }

    private void chooseFile(Tab t) {
        Object f = t.files;
        Compat.openFileDialog("Choose a file", path -> Minecraft.getInstance().execute(() -> {
            if (t.files == null || t.files != f) {
                return;
            }

            if (path != null && !path.isEmpty()) {
                this.handFiles(t, List.of(path));
            } else if (path != null) {
                this.toast("Drop the file on the phone instead");
            }
        }));
    }

    private void drawPick(Gfx g, Tab t, float px, float py, float u) {
        WebPage.Pick p = t.pick;
        if (this.picking != p) {
            this.picking = p;
            this.pickGlide.reset();
            this.menuIn.snap(0.0F);
            this.menuIn.to(1.0F);
        }

        float in = Math.min(1.0F, this.menuIn.update(this.dt));
        this.modal(() -> t.pick = null);
        Symbols.rect(g, this.sx, this.sy, this.sw, this.sh, alpha(0x26000000, in));
        float row = 12.5F * this.k;
        float s = even(0.66F * this.k);
        float want = Math.max(50.0F * this.k, p.w() * u);
        int n = 0;
        String group = "";
        float all = 0.0F;
        float at = 0.0F;

        for (int i = 0; i < p.choices().size(); i++) {
            WebPage.Choice c = p.choices().get(i);
            if (!c.hidden()) {
                if (!c.group().equals(group)) {
                    group = c.group();
                    all += group.isEmpty() ? 0.0F : 9.0F * this.k;
                }

                if (i == p.at()) {
                    at = all;
                }

                all += row;
                want = Math.max(want, this.font().width(c.text()) * s + 18.0F * this.k);
                n++;
            }
        }

        float w = Math.min(want, this.sw - 8.0F);
        float top = this.sy + (this.webWide ? 4.0F : 14.0F);
        float bottom = this.sy + this.sh - 9.0F;
        float h = Math.min(all, Math.min(bottom - top, 11.5F * row));
        float ax = p.main() ? px + p.x() * u : this.sx + (this.sw - w) / 2.0F;
        float ay = p.main() ? py + (p.y() + p.h()) * u + 2.0F : this.sy + (this.sh - h) / 2.0F;
        float x = Mth.clamp(ax, this.sx + 4.0F, this.sx + this.sw - w - 4.0F);
        float y = ay + h <= bottom ? ay : p.main() && py + p.y() * u - h - 2.0F >= top ? py + p.y() * u - h - 2.0F : bottom - h;
        if (this.pickGlide.max == 0.0F && all > h) {
            this.pickGlide.size(all, h);
            this.pickGlide.at = Mth.clamp(at - h / 2.0F + row / 2.0F, 0.0F, all - h);
        }

        Symbols.shadow(g, x, y, w, h, 5.0F * this.k, 5.0F, Math.round(110.0F * in));
        Symbols.round(g, x, y, w, h, 5.0F * this.k, this.dark() ? 0xFF2A2A2D : 0xFFFAFAFB);
        this.list(g, this.pickGlide, x, y, w, h, ly -> {
            float yy = ly;
            String in2 = "";
            boolean first = true;

            for (int i = 0; i < p.choices().size(); i++) {
                WebPage.Choice c = p.choices().get(i);
                if (c.hidden()) {
                    continue;
                }

                if (!c.group().equals(in2)) {
                    in2 = c.group();
                    if (!in2.isEmpty()) {
                        this.text(g, this.cut(in2, (w - 8.0F * this.k) / even(0.54F * this.k)), x + 4.0F * this.k, yy + 3.0F * this.k, even(0.54F * this.k), this.soft());
                        yy += 9.0F * this.k;
                    }
                } else if (!first) {
                    Symbols.rect(g, x, yy, w, 1.0F / Symbols.ps, this.hair());
                }

                first = false;
                if (i == p.at()) {
                    Symbols.icon(g, "check", x + 6.0F * this.k, yy + row / 2.0F, 6.8F * this.k, this.ink());
                }

                this.text(g, this.cut(c.text(), (w - 15.0F * this.k) / s), x + 12.0F * this.k, yy + row / 2.0F - 3.6F * s, s, c.off() ? this.faint() : this.ink());
                if (!c.off()) {
                    int q = i;
                    this.tap(x, yy, x + w, yy + row, () -> {
                        t.pick = null;
                        if (t.page != null) {
                            t.page.choose(p, q);
                        }
                    });
                }

                yy += row;
            }

            return yy;
        });
    }

    private void drawAsk(Gfx g, Tab t, Tab.Ask a) {
        if (this.askFor != a) {
            this.askFor = a;
            this.askIn.snap(0.0F);
            this.askIn.to(1.0F);
            this.askLine = this.askLine2 = null;
            this.menu = null;
            if (a.kind == Tab.Kind.PROMPT) {
                this.askLine = new Line("", a.preset, false, () -> this.sayYes(t, a));
            } else if (a.kind == Tab.Kind.SIGN_IN) {
                this.askLine2 = new Line("Password", "", true, () -> this.sayYes(t, a));
                this.askLine = new Line("User Name", "", false, this::nextLine);
            }

            this.typeIn(this.askLine);
        }

        float in = this.askIn.update(this.dt);
        this.modal(() -> {
        });
        Symbols.rect(g, this.sx, this.sy, this.sw, this.sh, alpha(0x66000000, in));
        float w = Math.min(this.sw - 12.0F, 100.0F * this.k);
        float x = this.sx + (this.sw - w) / 2.0F;
        float s = even(0.74F * this.k);
        float s2 = even(0.62F * this.k);
        float pad = 6.0F * this.k;
        List<String> title = this.lines(a.title, (w - pad * 2.0F) / s / 1.1F, 6);
        List<String> message = a.message == null || a.message.isBlank() ? List.of() : this.lines(a.message, (w - pad * 2.0F) / s2, 12);
        int fields = this.askLine2 != null ? 2 : this.askLine != null ? 1 : 0;
        float fh = 12.0F * this.k;
        float bh = 14.5F * this.k;
        float h = 7.0F * this.k + title.size() * 9.4F * s + (message.isEmpty() ? 0.0F : 2.0F * this.k + message.size() * 9.8F * s2) + fields * (fh + 1.0F) + (fields > 0 ? 4.0F * this.k : 0.0F) + 5.0F * this.k + bh;
        float y = this.sy + (this.sh - h) / 2.0F - (fields > 0 ? this.sh * 0.06F : 0.0F);
        float grow = 1.12F - 0.12F * in;
        boolean moving = Math.abs(grow - 1.0F) > 0.004F;
        if (moving) {
            g.push((this.sx + this.sw / 2.0F) * (1.0F - grow), (y + h / 2.0F) * (1.0F - grow), grow);
        }

        Symbols.round(g, x, y, w, h, 7.0F * this.k, this.dark() ? 0xFF2A2A2D : 0xFFF6F6F8);
        float ty = y + 7.0F * this.k;

        for (String l : title) {
            this.middle(g, "§l" + l, x + w / 2.0F, ty, s, this.ink());
            ty += 9.4F * s;
        }

        if (!message.isEmpty()) {
            ty += 2.0F * this.k;

            for (String l : message) {
                this.middle(g, l, x + w / 2.0F, ty, s2, this.ink());
                ty += 9.8F * s2;
            }
        }

        if (fields > 0) {
            ty += 3.0F * this.k;

            for (Line l : fields == 1 ? new Line[]{this.askLine} : new Line[]{this.askLine, this.askLine2}) {
                Symbols.round(g, x + pad - 0.4F, ty - 0.4F, w - pad * 2.0F + 0.8F, fh + 0.8F, 2.6F * this.k, this.hair());
                Symbols.round(g, x + pad, ty, w - pad * 2.0F, fh, 2.4F * this.k, this.dark() ? 0xFF1C1C1E : -1);
                this.lineBox(g, l, x + pad + 3.0F * this.k, ty, w - pad * 2.0F - 6.0F * this.k, fh, s2, this.ink());
                ty += fh + 1.0F;
            }
        }

        float by = y + h - bh;
        Symbols.rect(g, x, by, w, 1.0F / Symbols.ps, this.hair());
        String no = switch (a.kind) {
            case ALERT -> null;
            case POPUP -> "Block";
            case MIC -> "Don’t Allow";
            default -> "Cancel";
        };
        String yes = switch (a.kind) {
            case ALERT -> "Close";
            case SIGN_IN -> "Log In";
            case DOWNLOAD -> "Download";
            case POPUP, MIC -> "Allow";
            default -> "OK";
        };
        float half = no == null ? w : w / 2.0F;
        if (no != null) {
            this.fit(g, no, x + half / 2.0F, by + bh / 2.0F, s, half - 5.0F, this.accent());
            Symbols.rect(g, x + half, by, 1.0F / Symbols.ps, bh, this.hair());
            this.tap(x, by, x + half, by + bh, () -> {
                this.typeIn(null);
                t.answer(null);
            });
        }

        this.fit(g, "§l" + yes, x + w - half / 2.0F, by + bh / 2.0F, s, half - 5.0F, this.accent());
        this.tap(x + w - half, by, x + w, by + bh, () -> this.sayYes(t, a));
        if (moving) {
            g.pop();
        }
    }

    void sayYes(Tab t, Tab.Ask a) {
        String[] with = this.askLine2 != null ? new String[]{this.askLine.get(), this.askLine2.get()} : this.askLine != null ? new String[]{this.askLine.get()} : new String[0];
        this.askLine = this.askLine2 = null;
        this.typeIn(null);
        if (t.asking() == a) {
            t.answer(with);
        }
    }

    abstract float[] pagePlace();

    void drawSheets(Gfx g, Tab t) {
        if (this.sheetBack) {
            this.sheetPull *= (float)Math.exp(-16.0 * this.dt);
            if (this.sheetPull < 0.3F) {
                this.sheetPull = 0.0F;
                this.sheetBack = false;
            }
        }

        if (!this.swipeHeld && this.swipeOf != null) {
            float to = this.swipeGone == this.swipeOf ? Math.signum(this.swipeBy) * (this.sw + 20.0F) : 0.0F;
            this.swipeBy += (to - this.swipeBy) * (1.0F - (float)Math.exp(-16.0 * this.dt));
            if (Math.abs(this.swipeBy - to) < 2.0F && to == 0.0F) {
                this.swipeOf = null;
                this.swipeBy = 0.0F;
            }
        }

        if (this.leaving != null) {
            this.drawSheet(g, this.leaving, false);
        } else if (this.sheet != null) {
            this.drawSheet(g, this.sheet, true);
        }

        if (t.files != null) {
            this.drawFiles(g, t);
        }

        if (t.pick != null) {
            float[] p = this.pagePlace();
            this.drawPick(g, t, p[0], p[1], p[2]);
        }

        if (this.menu != null) {
            this.drawTheMenu(g);
        }

        Tab.Ask a = t.asking();
        if (a != null) {
            this.drawAsk(g, t, a);
        } else if (this.askFor != null) {
            this.askFor = null;
            this.askLine = this.askLine2 = null;
        }
    }

    private float swiped(Object of, Runnable gone, float w) {
        if (this.swipeOf != of && (this.swipeOf == null || !this.swipeOf.equals(of))) {
            return 0.0F;
        }

        if (this.swipeGone != null && this.swipeGone.equals(of) && Math.abs(this.swipeBy) > w) {
            this.swipeOf = this.swipeGone = null;
            this.swipeBy = 0.0F;
            gone.run();
        }

        return this.swipeBy;
    }

    private Drag swipe(Object of, float w, boolean both) {
        return new Drag() {
            @Override
            public boolean wants(float dx, float dy) {
                return Math.abs(dx) > Math.abs(dy) && (both || dx < 0.0F);
            }

            @Override
            public void start(float x, float y) {
                SafariSheets.this.swipeOf = of;
                SafariSheets.this.swipeGone = null;
                SafariSheets.this.swipeHeld = true;
                SafariSheets.this.swipeBy = 0.0F;
            }

            @Override
            public void move(float dx, float dy) {
                SafariSheets.this.swipeBy = both ? dx : Math.min(0.0F, dx);
            }

            @Override
            public void end(float dx, float dy, float vx, float vy) {
                SafariSheets.this.swipeHeld = false;
                float by = SafariSheets.this.swipeBy;
                if (Math.abs(by) > w * 0.42F || Math.abs(vx) > 170.0F && Math.signum(vx) == Math.signum(by) && Math.abs(by) > 6.0F) {
                    SafariSheets.this.swipeGone = of;
                    PhoneSounds.play(PhoneSounds.Kind.TICK);
                }
            }
        };
    }

    int overviewColor() {
        return Safari.front().secret ? 0xFF26262A : this.dark() ? 0xFF161618 : 0xFFE4E4E9;
    }

    void openOverview(boolean on) {
        if (on) {
            this.closePanels(false);
            this.editing = false;
            this.address = null;
            this.typeIn(null);
            Safari.front().snap();
            this.tabFind = null;
            this.showFront = true;
        } else {
            this.tabFind = null;
            this.typeIn(null);
        }

        this.overview.to(on ? 1.0F : 0.0F);
    }

    private boolean showFront;

    // over: 0 the page at the front fills the screen, 1 it's one card among the others
    void drawOverview(Gfx g, float over, float px, float py, float pw, float ph) {
        Tab front = Safari.front();
        List<Tab> l = new ArrayList<>(Safari.of(front.secret));
        float top = this.sy + (this.webWide ? 6.0F : 13.0F);
        float barH = 17.0F * this.k + (this.webWide ? 0.0F : 7.0F);
        float bottom = this.sy + this.sh - barH;
        int cols = this.webWide ? Math.max(3, (int)(this.sw / 105.0F)) : 2;
        float gap = 5.0F * this.k;
        float cw = (this.sw - gap * (cols + 1)) / cols;
        float ch = this.webWide ? cw * 0.66F : cw * 1.42F;
        float row = ch + 11.0F * this.k;
        boolean search = l.size() > 4 || this.tabFind != null;
        float headH = search ? 16.0F * this.k : 2.0F * this.k;
        if (search && this.tabFind == null) {
            this.tabFind = new Line("Search Tabs", "", false, () -> this.typeIn(null));
        }

        if (this.tabFind != null && !this.tabFind.get().isBlank()) {
            String q = this.tabFind.get();
            l.removeIf(t -> !fits(new WebStore.Entry(t.url, t.name(), 0L), q));
        }

        int at = l.indexOf(front);
        if (this.showFront) {
            this.showFront = false;
            float all = headH + (l.size() + cols - 1) / cols * row + 4.0F;
            this.tabsGlide.reset();
            this.tabsGlide.size(all, bottom - top);
            this.tabsGlide.at = Mth.clamp(headH + (float)(at / cols) * row - (bottom - top - ch) / 2.0F, 0.0F, this.tabsGlide.max);
        }

        if (front.secret && l.stream().allMatch(Tab::blank) && l.size() == 1 && over > 0.99F) {
            float s = even(0.62F * this.k);
            float y = bottom - 34.0F * this.k;

            for (String t : this.lines("Private tabs aren’t remembered once you close them.", (this.sw - 20.0F) / s, 3)) {
                this.middle(g, t, this.sx + this.sw / 2.0F, y, s, this.soft());
                y += 10.0F * s;
            }
        }

        float[] big = new float[4];
        this.list(g, this.tabsGlide, this.sx, top, this.sw, bottom - top, ly -> {
            if (search) {
                float h = 11.5F * this.k;
                Symbols.round(g, this.sx + gap, ly + 1.0F, this.sw - gap * 2.0F, h, 3.8F * this.k, this.dark() ? 0xFF2F2F33 : 0xFFD5D5DB);
                Symbols.icon(g, "search", this.sx + gap + 5.5F * this.k, ly + 1.0F + h / 2.0F, 6.4F * this.k, this.soft());
                if (this.tabFind != null) {
                    this.lineBox(g, this.tabFind, this.sx + gap + 11.0F * this.k, ly + 1.0F, this.sw - gap * 2.0F - 14.0F * this.k, h, even(0.66F * this.k), this.ink());
                }
            }

            for (int i = 0; i < l.size(); i++) {
                Tab t = l.get(i);
                float x = this.sx + gap + i % cols * (cw + gap);
                float y = ly + headH + i / cols * row;
                if (i == at && over < 0.995F) {
                    big[0] = x;
                    big[1] = y;
                    big[2] = cw;
                    big[3] = ch;
                    continue;
                }

                if (y + row < top || y > bottom) {
                    continue;
                }

                float by = this.swiped(t, () -> Safari.close(t), cw);
                this.drawCard(g, t, x + by, y, cw, ch, t == front, over, 1.0F);
                if (over > 0.8F) {
                    this.tap(x, y, x + cw, y + row - 2.0F, () -> {
                        Safari.show(t);
                        this.showFront = false;
                        this.openOverview(false);
                    });
                    this.hold(x, y, x + cw, y + row - 2.0F, () -> this.cardMenu(t));
                    this.zone(x, y, x + cw, y + row - 2.0F, this.swipe(t, cw, true));
                    float cx = x + cw - 5.0F * this.k;
                    float cy = y + 5.0F * this.k;
                    this.tap(cx - 5.0F * this.k, cy - 5.0F * this.k, cx + 5.0F * this.k, cy + 5.0F * this.k, () -> Safari.close(t));
                }
            }

            return ly + headH + (l.size() + cols - 1) / cols * row + 4.0F;
        });
        if (over < 0.995F) {
            if (big[2] == 0.0F) {
                big[0] = this.sx + this.sw / 2.0F - cw / 2.0F;
                big[1] = bottom - ch;
                big[2] = cw;
                big[3] = ch;
            }

            float x = Mth.lerp(over, px, big[0]);
            float y = Mth.lerp(over, py, big[1]);
            float w = Mth.lerp(over, pw, big[2]);
            float h = Mth.lerp(over, ph, big[3]);
            g.scissor(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh);
            this.drawCard(g, front, x, y, w, h, true, over, over);
            g.endScissor();
        }
    }

    abstract int startColor(Tab t);

    private void drawCard(Gfx g, Tab t, float x, float y, float w, float h, boolean front, float over, float round) {
        float r = 4.6F * this.k * round;
        if (front && round > 0.9F) {
            Symbols.round(g, x - 1.2F, y - 1.2F, w + 2.4F, h + 2.4F, r + 1.2F, alpha(this.accent(), Math.min(1.0F, (round - 0.9F) * 10.0F)));
        }

        Images.LiveTexture p = t.small.prepare() ? t.small : null;
        if (front && over < 0.995F && t.painted && t.picture.prepare()) {
            p = t.picture;
        }

        if (t.blank()) {
            Symbols.round(g, x, y, w, h, r, this.startColor(t));
            float z = w * 0.17F;
            List<WebStore.Entry> f = t.secret ? List.of() : WebStore.list(WebStore.Shelf.FAVORITES);
            if (t.secret) {
                Symbols.icon(g, "hand", x + w / 2.0F, y + h * 0.4F, w * 0.3F, this.soft());
            }

            for (int i = 0; i < f.size() && i < 8; i++) {
                float ix = x + w * 0.08F + i % 4 * w * 0.224F;
                float iy = y + h * 0.16F + i / 4 * w * 0.27F;
                this.siteIcon(g, f.get(i).url(), f.get(i).name(), ix, iy, z);
            }
        } else if (p != null && p.width > 0) {
            float s = w / p.width;
            int rows = Math.max(1, Math.min(p.height, Math.round(h / s)));
            float ph = Math.min(h, rows * s);
            Symbols.round(g, x, y, w, h, r, t.page != null && t.page.paper != -1 ? t.page.paper : this.dark() ? 0xFF000000 : -1);
            g.stamp(p.id, x, y, w, ph, 0, 0, p.width, rows, p.width, p.height, -1);
            if (round > 0.05F) {
                Symbols.corners(g, x, y, w, h, Math.max(0.6F, r), this.overviewColor());
            }
        } else {
            Symbols.round(g, x, y, w, h, r, this.cell());
            float z = Math.min(w * 0.3F, 20.0F * this.k);
            this.siteIcon(g, t.url, t.name(), x + (w - z) / 2.0F, y + (h - z) / 2.2F, z);
        }

        if (round < 0.6F) {
            return;
        }

        float a = Math.min(1.0F, (round - 0.6F) / 0.4F);
        float cx = x + w - 5.0F * this.k;
        float cy = y + 5.0F * this.k;
        Symbols.circle(g, cx, cy, 3.4F * this.k, alpha(0xB03A3A3C, a));
        Symbols.icon(g, "x", cx, cy, 4.8F * this.k, alpha(-1, a));
        float s = even(0.54F * this.k);
        float iz = 5.6F * this.k;
        float wanted = this.font().width(t.name()) * s;
        if (wanted > w - iz - 5.0F * this.k) {
            s = Math.max(s * 0.76F, s * (w - iz - 5.0F * this.k) / wanted);
        }

        String n = this.cut(t.name(), (w - iz - 5.0F * this.k) / s + 0.5F);
        float tw = this.font().width(n) * s + (t.blank() ? 0.0F : iz + 2.0F * this.k);
        float tx = x + (w - tw) / 2.0F;
        float ty = y + h + 3.0F * this.k;
        if (!t.blank()) {
            if (a > 0.9F) {
                this.siteIcon(g, t.url, t.name(), tx, ty - 1.0F * this.k, iz);
            }

            tx += iz + 2.0F * this.k;
        }

        this.text(g, n, tx, ty, s, alpha(this.ink(), a));
    }

    private void cardMenu(Tab t) {
        Menu m = this.newMenu((float)this.clickX, (float)this.clickY);
        m.title = t.name();
        if (!t.blank()) {
            m.under = Address.shown(t.url);
            m.url = t.url;
            m.add("Copy Link", "copy", () -> this.copy(t.url, "Link copied"));
            m.add("Add Bookmark", "book", () -> this.keep(WebStore.Shelf.BOOKMARKS, t.url, t.name()));
            m.add("Add to Reading List", "glasses", () -> this.keep(WebStore.Shelf.READING, t.url, t.name()));
        }

        List<Tab> l = Safari.of(t.secret);
        int i = l.indexOf(t);
        if (i > 0) {
            m.add("Move to the Front", "up", () -> Safari.move(t, l.get(0)));
        }

        m.add("Close Tab", "x", () -> Safari.close(t)).red().gap();
        if (l.size() > 1) {
            m.add("Close Other Tabs", "trash", () -> {
                Safari.show(t);
                new ArrayList<>(l).stream().filter(o -> o != t).forEach(Safari::close);
            }).red();
        }

        this.open(m);
    }

    void drawOverviewBar(Gfx g, float a, boolean wide) {
        boolean secret = Safari.front().secret;
        float barH = 17.0F * this.k + (wide ? 0.0F : 7.0F);
        float y = this.sy + this.sh - barH;
        Symbols.rect(g, this.sx, y, this.sw, barH, alpha(this.overviewColor(), a));
        if (a > 0.6F) {
            this.tap(this.sx, y, this.sx + this.sw, this.sy + this.sh, () -> {
            });
        }

        float cy = y + 8.5F * this.k;
        float s = even(0.7F * this.k);
        int on = alpha(this.accent(), a);
        Symbols.icon(g, "plus", this.sx + 11.0F * this.k, cy, 10.0F * this.k, on);
        this.middle(g, "§lDone", this.sx + this.sw - 13.0F * this.k, cy - 3.6F * s, s, on);
        int n = Safari.of(false).size();
        String tabs = n == 1 ? "1 Tab" : n + " Tabs";
        float room = Math.min(this.sw - 46.0F * this.k, 100.0F * this.k);
        float x = this.sx + (this.sw - room) / 2.0F - 1.0F * this.k;
        float h = 11.5F * this.k;
        Symbols.round(g, x, cy - h / 2.0F, room, h, h / 2.0F, alpha(this.dark() ? 0xFF343438 : 0xFFD2D2D8, a));
        float half = room / 2.0F;
        Symbols.round(g, (secret ? x : x + half) + 0.8F, cy - h / 2.0F + 0.8F, half - 1.6F, h - 1.6F, h / 2.0F - 0.8F, alpha(this.dark() ? 0xFF66666B : -1, a));
        float z = even(0.6F * this.k);
        this.fit(g, "Private", x + half / 2.0F, cy, z, half - 5.0F * this.k, alpha(this.ink(), a));
        this.fit(g, tabs, x + half * 1.5F, cy, z, half - 5.0F * this.k, alpha(this.ink(), a));
        if (a > 0.6F) {
            this.tap(this.sx, y, this.sx + 21.0F * this.k, y + 17.0F * this.k, () -> this.newTab(secret));
            this.hold(this.sx, y, this.sx + 21.0F * this.k, y + 17.0F * this.k, () -> {
                if (!Safari.recentlyClosed().isEmpty()) {
                    this.closedMenu((float)this.clickX, (float)this.clickY);
                }
            });
            this.tap(this.sx + this.sw - 26.0F * this.k, y, this.sx + this.sw, y + 17.0F * this.k, () -> this.openOverview(false));
            this.hold(this.sx + this.sw - 26.0F * this.k, y, this.sx + this.sw, y + 17.0F * this.k, () -> {
                Menu m = this.newMenu((float)this.clickX, (float)this.clickY - 6.0F);
                m.add("Close All " + Safari.of(secret).size() + " Tabs", "trash", () -> Safari.closeAll(secret)).red();
                this.open(m);
            });
            this.tap(x, cy - h / 2.0F - 1.0F, x + half, cy + h / 2.0F + 1.0F, () -> this.side(true));
            this.tap(x + half, cy - h / 2.0F - 1.0F, x + room, cy + h / 2.0F + 1.0F, () -> this.side(false));
        }
    }

    private void side(boolean secret) {
        if (Safari.front().secret != secret) {
            Safari.secret(secret);
            this.tabFind = null;
            this.showFront = true;
        }
    }

}
