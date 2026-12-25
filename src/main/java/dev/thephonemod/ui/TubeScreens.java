package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.games.Rewards;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.WebView;
import dev.thephonemod.net.BlockCast;
import dev.thephonemod.net.Tube;
import dev.thephonemod.net.YouTube;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

abstract class TubeScreens extends GoalScreens {
    static final int TUBE_RED = 0xFFFF2D3A;
    private static final int GREY = 0xFF9A9AA4;
    private static final int PANEL = 0xFF1C1C22;
    private static final long CONTROLS_MS = 3200L;
    private static final String[] HOME_TABS = {"Videos", "Shorts", "Saved", "History"};
    private static final String[] CHANNEL_TABS = {"Videos", "Shorts", "Live"};

    final PhoneUiBase.Field tubeField = new PhoneUiBase.Field(80);
    private String tubeQuery = "";
    private int tubeTab;
    private Tube.Channel tubeChannel;
    private int channelTab;
    private BlockCast.Video tubeVideo;
    private List<BlockCast.Video> upNext = List.of();
    private List<BlockCast.Video> shortList = List.of();
    private int shortAt;
    private final Spring shortSlide = new Spring(0.0F, 260.0F, 0.9F);
    private String track = "";
    private float trackValue;
    private boolean turned;
    private long controlsAt;
    private int seenMouseX;
    private int seenMouseY;

    private String searchKey(boolean shorts) {
        String q = this.tubeQuery.isBlank() ? "minecraft" : this.tubeQuery;
        return (shorts ? "shorts:" : "search:") + q;
    }

    void searchTube() {
        this.focused = null;
        this.tubeQuery = this.tubeField.get().strip();
        if (this.tubeTab > 1) {
            this.tubeTab = 0;
        }

        this.scroll = 0;
    }

    private static void shade(Gfx g, int x1, int y1, int x2, int y2, int from, int to) {
        int n = y2 - y1;
        for (int i = 0; i < n; i++) {
            float f = (i + 0.5F) / n;
            int a = Math.round((from >>> 24) * (1.0F - f) + (to >>> 24) * f);
            g.fill(x1, y1 + i, x2, y1 + i + 1, a << 24);
        }
    }

    private void logo(Gfx g, int x, int y) {
        roundRect(g, x, y, 13, 9, 3, TUBE_RED);
        g.fill(x + 5, y + 2, x + 6, y + 7, -1);
        g.fill(x + 6, y + 3, x + 7, y + 6, -1);
        g.fill(x + 7, y + 4, x + 8, y + 5, -1);
    }

    void drawTube(Gfx g) {
        int top = this.header(g, "", true);
        this.logo(g, this.sx + 18, this.sy + 18);
        g.text("§lYouTube", this.sx + 34, this.sy + 18, -1);
        int gap = 3;
        this.field(g, this.tubeField, this.sx + 5, top + gap, this.sw - 32, 13, "Search");
        this.button(g, this.sx + this.sw - 25, top + gap, 20, 13, "Go", TUBE_RED, -1, this::searchTube);
        int y0 = this.tabs(g, top + 19, HOME_TABS, this.tubeTab, i -> {
            this.tubeTab = i;
            this.scroll = 0;
        });
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, y0, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = y0 + 3 - this.scroll;
        if (this.tubeTab == 2 || this.tubeTab == 3) {
            List<BlockCast.Video> list = (this.tubeTab == 2 ? YouTube.later() : YouTube.history())
                .stream()
                .filter(v -> !BlockCast.isTwitch(v.id()))
                .toList();
            if (list.isEmpty()) {
                y = this.message(g, y + 20, this.tubeTab == 2 ? "Videos you save show up here" : "Videos you watch show up here");
            } else {
                if (this.tubeTab == 3) {
                    this.button(g, this.sx + this.sw - 41, y, 36, 10, "Clear", PANEL, GREY, YouTube::clearHistory);
                    y += 13;
                }

                y = this.cards(g, list, y, y0, bottom);
            }
        } else {
            String key = this.searchKey(this.tubeTab == 1);
            Tube.Feed f = Tube.feed(key);
            if (this.tubeTab == 0) {
                for (Tube.Channel c : f.channels) {
                    y = this.channelRow(g, c, y);
                }
            }

            y = this.feed(g, f, key, y, y0, bottom, this.tubeTab == 1);
        }

        this.endList(g, firstHit, y, y0, bottom);
    }

    private void endList(Gfx g, int firstHit, int y, int y0, int bottom) {
        g.endScissor();
        this.scroll = Math.max(0, Math.min(this.scroll, y + this.scroll - bottom + 4));
        this.clipHits(firstHit, y0, bottom);
    }

    private int tabs(Gfx g, int y, String[] names, int on, Consumer<Integer> pick) {
        float total = 0.0F;
        for (String n : names) {
            total += this.font().width(n);
        }

        int room = this.sw - 10 - (names.length - 1) * 2 - names.length * 5;
        float scale = Math.min(0.65F, room / total);
        total *= scale;

        int pad = (int)Math.max(2.0F, Math.min(6.0F, (this.sw - 10 - total - (names.length - 1) * 2) / names.length / 2.0F));
        int x = this.sx + 5;
        for (int i = 0; i < names.length; i++) {
            int w = Math.round(this.font().width(names[i]) * scale) + pad * 2;
            roundRect(g, x, y, w, 11, 5, i == on ? -1 : 0xFF2A2A30);
            this.centeredScaled(g, names[i], x + w / 2, y + 3, scale, i == on ? 0xFF101014 : -1);
            int tab = i;
            this.hit(x - 1, y - 1, x + w + 1, y + 12, () -> pick.accept(tab));
            x += w + 2;
        }

        return y + 14;
    }

    private int message(Gfx g, int y, String text) {
        for (String l : this.wrap(text, (int)((this.sw - 16) / 0.7F))) {
            this.centeredScaled(g, l, this.sx + this.sw / 2, y, 0.7F, GREY);
            y += 8;
        }

        return y;
    }

    private int feed(Gfx g, Tube.Feed f, String key, int y, int y0, int bottom, boolean shorts) {
        if (f.loading) {
            float glow = 0.5F + 0.5F * (float)Math.sin(System.nanoTime() / 2.4e8);
            int c = 0xFF000000 | (int)(0x22 + 0x12 * glow) * 0x010101;
            for (int i = 0; i < 3; i++) {
                int h = shorts ? 70 : 46;
                roundRect(g, this.sx + 5, y, shorts ? (this.sw - 13) / 2 : this.sw - 10, h, 4, c);
                if (shorts) {
                    roundRect(g, this.sx + 8 + (this.sw - 13) / 2, y, (this.sw - 13) / 2, h, 4, c);
                } else {
                    roundRect(g, this.sx + 5, y + h + 4, this.sw - 30, 5, 2, c);
                }

                y += h + 15;
            }

            return y;
        } else if (f.failed || f.videos.isEmpty()) {
            y = this.message(g, y + 24, f.failed ? "Couldn't reach YouTube. Check your internet." : "Nothing here");
            this.button(g, this.sx + this.sw / 2 - 24, y + 6, 48, 12, "Try again", PANEL, -1, () -> Tube.reload(key));
            return y + 22;
        } else {
            return shorts ? this.shortGrid(g, f.videos, y, y0, bottom) : this.cards(g, f.videos, y, y0, bottom);
        }
    }

    private int cards(Gfx g, List<BlockCast.Video> list, int y, int y0, int bottom) {
        int w = this.sw - 10;
        int th = w * 9 / 16;
        for (BlockCast.Video v : list) {
            List<String> title = this.wrapMax(v.title(), (int)((w - 4) / 0.7F), 2);
            int h = th + 4 + title.size() * 8 + 8;
            if (y + h > y0 && y < bottom) {
                int x = this.sx + 5;
                this.thumb(g, v, x, y, w, th);
                int ty = y + th + 4;
                for (String l : title) {
                    g.textScaled(l, x + 1, ty, 0.7F, -1);
                    ty += 8;
                }

                this.fitScaled(g, this.meta(v, true), x + 1, ty, w - 2, 0.6F, GREY);
                this.hit(x, y, x + w, y + h, () -> this.openTube(v, list));
                this.hits.add(new PhoneUiBase.Hit(x, y, x + w, y + h, 1, () -> this.tubeMenu(v)));
            }

            y += h + 6;
        }

        return y;
    }

    private String meta(BlockCast.Video v, boolean owner) {
        StringBuilder b = new StringBuilder(owner ? v.channel() : "");
        String views = v.views() < 0L ? "" : v.duration().equals("LIVE") ? BlockCast.views(v.views()).replaceAll(" views?$", " watching") : BlockCast.views(v.views());
        for (String s : new String[]{views, BlockCast.age(v.published())}) {
            if (!s.isEmpty()) {
                b.append(b.isEmpty() ? "" : " · ").append(s);
            }
        }

        return b.toString();
    }

    private void thumb(Gfx g, BlockCast.Video v, int x, int y, int w, int h) {
        this.drawThumb(g, v.thumb(), x, y, w, h);
        String d = v.duration();
        if (!d.isEmpty() && !d.equals("SHORT")) {
            int dw = Math.round(this.font().width(d) * 0.6F) + 5;
            roundRect(g, x + w - dw - 2, y + h - 10, dw, 8, 2, d.equals("LIVE") ? 0xEEDD1111 : 0xCC000000);
            g.textScaled(d, x + w - dw + 0.5F, y + h - 8, 0.6F, -1);
        }
    }

    private int shortGrid(Gfx g, List<BlockCast.Video> list, int y, int y0, int bottom) {
        int w = (this.sw - 13) / 2;
        int th = w * 16 / 9;
        int h = th + 19;
        for (int i = 0; i < list.size(); i++) {
            BlockCast.Video v = list.get(i);
            int x = this.sx + 5 + i % 2 * (w + 3);
            int cy = y + i / 2 * h;
            if (cy + h > y0 && cy < bottom) {
                this.drawThumb(g, v.thumb(), x, cy, w, th);
                if (v.views() >= 0L) {
                    shade(g, x, cy + th - 14, x + w, cy + th, 0, 0xAA000000);
                    this.fitScaled(g, BlockCast.views(v.views()), x + 3, cy + th - 7, w - 6, 0.55F, -1);
                }

                int ty = cy + th + 2;
                for (String l : this.wrapMax(v.title(), (int)(w / 0.6F), 2)) {
                    g.textScaled(l, x, ty, 0.6F, -1);
                    ty += 7;
                }

                int at = i;
                this.hit(x, cy, x + w, cy + h - 2, () -> this.openShort(list, at));
            }
        }

        return y + (list.size() + 1) / 2 * h;
    }

    private void avatar(Gfx g, Tube.Channel c, int cx, int cy, int r) {
        Images.LiveTexture t = c.avatar().isEmpty() ? null : BlockCast.thumb(c.avatar());
        if (t != null && t.prepare()) {
            CallScreens.cover(g, t, cx - r, cy - r, r * 2, r * 2);
        } else {
            circle(g, cx, cy, r, 0xFF3A3A42);
            this.centered(g, c.name().isEmpty() ? "?" : c.name().substring(0, 1).toUpperCase(java.util.Locale.ROOT), cx, cy - 4, -1);
        }
    }

    private int channelRow(Gfx g, Tube.Channel c, int y) {
        roundRect(g, this.sx + 5, y, this.sw - 10, 20, 5, PANEL);
        this.avatar(g, c, this.sx + 15, y + 10, 7);
        this.fitScaled(g, "§l" + c.name(), this.sx + 26, y + 4, this.sw - 42, 0.7F, -1);
        this.fitScaled(g, c.subs().isEmpty() ? c.handle() : c.subs(), this.sx + 26, y + 12, this.sw - 42, 0.55F, GREY);
        this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 20, () -> this.openTubeChannel(c));
        return y + 23;
    }

    void openTubeChannel(Tube.Channel c) {
        if (!c.id().isEmpty()) {
            this.tubeChannel = c;
            this.channelTab = 0;
            this.go(PhoneUiBase.App.YT_CHANNEL);
        }
    }

    void drawTubeChannel(Gfx g) {
        Tube.Channel c = this.tubeChannel;
        if (c == null) {
            this.goBack();
            return;
        }

        int top = this.header(g, "Channel", true);
        this.avatar(g, c, this.sx + 15, top + 14, 10);
        this.fitScaled(g, "§l" + c.name(), this.sx + 29, top + 6, this.sw - 34, 0.8F, -1);
        String sub = c.subs().isEmpty() ? c.handle() : c.subs();
        this.fitScaled(g, sub.isEmpty() ? "YouTube channel" : sub, this.sx + 29, top + 16, this.sw - 34, 0.6F, GREY);
        int y0 = this.tabs(g, top + 28, CHANNEL_TABS, this.channelTab, i -> {
            this.channelTab = i;
            this.scroll = 0;
        });
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, y0, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        String key = "ch:" + c.id() + ":" + (this.channelTab == 0 ? "videos" : this.channelTab == 1 ? "shorts" : "streams");
        int y = this.feed(g, Tube.feed(key), key, y0 + 3 - this.scroll, y0, bottom, this.channelTab == 1);
        this.endList(g, firstHit, y, y0, bottom);
    }

    private void tubeMenu(BlockCast.Video v) {
        this.openPopup(
            v.title(),
            List.of(
                new PhoneUiBase.PopItem(YouTube.inLater(v.id()) ? "Remove from Saved" : "Save", -1, () -> this.saveTube(v)),
                new PhoneUiBase.PopItem("Share", BLUE, () -> this.shareVideo(v)),
                new PhoneUiBase.PopItem("Open on your computer", -1, () -> this.watchOutside(v))
            )
        );
    }

    private void saveTube(BlockCast.Video v) {
        this.toast(YouTube.toggleLater(v) ? "Saved" : "Removed from Saved");
    }

    private void watchOutside(BlockCast.Video v) {
        if (WebView.current() != null && !WebView.paused()) {
            WebView.togglePause();
        }

        Compat.openUrl("https://www.youtube.com/" + (v.duration().equals("SHORT") ? "shorts/" : "watch?v=") + v.id());
    }

    public void openTube(BlockCast.Video v, List<BlockCast.Video> list) {
        if (v.duration().equals("SHORT")) {
            this.openShort(List.of(v), 0);
            return;
        }

        this.tubeVideo = v;
        this.upNext = list;
        this.scroll = 0;
        this.controlsAt = System.currentTimeMillis();
        YouTube.watched(v);
        Rewards.count("yt_videos");
        if (this.app != PhoneUiBase.App.YT_WATCH) {
            this.go(PhoneUiBase.App.YT_WATCH);
        }

        this.startTube();
    }

    @Override
    void openVideo(BlockCast.Video v) {
        this.openTube(v, List.of());
    }

    private void startTube() {
        String id = WebView.tube(this.tubeVideo.id());
        if (WebView.canPlay(id)) {
            WebView.play(id);
        } else {
            this.watchOutside(this.tubeVideo);
            this.toast("Opened in your browser");
        }
    }

    private boolean tubePlaying() {
        return this.tubeVideo != null && WebView.playing(WebView.tube(this.tubeVideo.id()));
    }

    private void toggleTube() {
        if (!this.tubePlaying()) {
            this.startTube();
        } else {
            WebView.togglePause();
            this.controlsAt = System.currentTimeMillis();
        }
    }

    private void skip(double by) {
        WebView.Progress p = WebView.progress();
        if (p != null && !this.live()) {
            WebView.seek(Math.min(p.time() + by, Math.max(0.0, p.duration() - 1.0)));
            this.controlsAt = System.currentTimeMillis();
        }
    }

    private boolean live() {
        return this.tubeVideo != null && this.tubeVideo.duration().equals("LIVE");
    }

    private static String clockTime(double s) {
        int v = (int)Math.max(0.0, s);
        return v >= 3600 ? String.format("%d:%02d:%02d", v / 3600, v / 60 % 60, v % 60) : String.format("%d:%02d", v / 60, v % 60);
    }

    void drawTubeWatch(Gfx g) {
        BlockCast.Video v = this.tubeVideo;
        if (v == null) {
            this.goBack();
            return;
        }

        WebView.sharp(false);
        int top = this.header(g, "", true);
        this.logo(g, this.sx + 18, this.sy + 18);
        g.text("§lYouTube", this.sx + 34, this.sy + 18, -1);
        int bottom = this.sy + this.sh - 10;
        int w = this.sw;
        int vh = w * 9 / 16;
        int vy = top;
        boolean on = this.tubePlaying();
        if (on) {
            WebView.draw(g, this.sx, vy, w, vh);
            this.videoNote(g, this.sx, vy, w, vh);
            this.hit(this.sx, vy, this.sx + w, vy + vh, this::toggleTube);
            int bx = this.sx + w - 8;
            circle(g, bx, vy + vh - 8, 6, 0x99000000);
            Icons.centered(g, Icons.EXPAND, bx, vy + vh - 8, 8.0F, -1);
            this.hit(bx - 7, vy + vh - 15, bx + 8, vy + vh, () -> this.expandTube(false));
            if (HandPhone.handMode()) {
                circle(g, bx - 15, vy + vh - 8, 6, 0x99000000);
                Icons.centered(g, Icons.ROTATE, bx - 15, vy + vh - 8, 8.0F, -1);
                this.hit(bx - 22, vy + vh - 15, bx - 8, vy + vh, () -> this.expandTube(true));
            }
        } else {
            this.drawThumb(g, v.thumb(), this.sx, vy, w, vh);
            g.fill(this.sx, vy, this.sx + w, vy + vh, 0x55000000);
            circle(g, this.sx + w / 2, vy + vh / 2, 10, 0xE6FF2D3A);
            Icons.centered(g, Icons.PLAY, this.sx + w / 2.0F + 1.0F, vy + vh / 2.0F, 11.0F, -1);
            this.hit(this.sx, vy, this.sx + w, vy + vh, this::startTube);
        }

        int y0 = vy + vh;
        int cy = y0 + 6;
        this.timeline(g, this.sx + 6, cy, w - 12, 0.6F, true);
        int by = cy + 21;
        int mid = this.sx + w / 2;
        this.skipButton(g, mid - 24, by, 8, "-10", -10.0);
        circle(g, mid, by, 9, TUBE_RED);
        Icons.centered(g, !on || WebView.paused() ? Icons.PLAY : Icons.PAUSE, mid + (!on || WebView.paused() ? 0.5F : 0.0F), by, 10.0F, -1);
        this.hit(mid - 11, by - 10, mid + 11, by + 10, this::toggleTube);
        this.skipButton(g, mid + 24, by, 8, "+10", 10.0);
        int voly = by + 16;
        this.volumeTrack(g, this.sx + 8, voly, w - 16);
        int listTop = voly + 8;
        g.scissor(this.sx, listTop, this.sx + w, bottom);
        int firstHit = this.hits.size();
        int y = listTop + 2 - this.scroll;
        for (String l : this.wrapMax(v.title(), (int)((w - 12) / 0.75F), 3)) {
            g.textScaled(l, this.sx + 6, y, 0.75F, -1);
            y += 8;
        }

        this.fitScaled(g, this.meta(v, false), this.sx + 6, y + 1, w - 12, 0.6F, GREY);
        y += 9;
        if (!v.channel().isEmpty()) {
            this.fitScaled(g, "§l" + v.channel() + (v.channelId().isEmpty() ? "" : " ›"), this.sx + 6, y, w - 12, 0.7F, 0xFFFF6470);
            this.hit(
                this.sx + 4, y - 2, this.sx + w - 4, y + 8, () -> this.openTubeChannel(new Tube.Channel(v.channelId(), v.channel(), "", "", ""))
            );
            y += 11;
        }

        int bw = (w - 16) / 3;
        boolean saved = YouTube.inLater(v.id());
        this.chip(g, this.sx + 6, y, bw, saved ? "Saved" : "Save", saved, () -> this.saveTube(v));
        this.chip(g, this.sx + 8 + bw, y, bw, "Share", false, () -> this.shareVideo(v));
        this.chip(g, this.sx + 10 + bw * 2, y, bw, "On PC", false, () -> this.watchOutside(v));
        y += 17;
        for (BlockCast.Video n : this.upNext) {
            if (n.id().equals(v.id()) || n.duration().equals("SHORT")) {
                continue;
            }

            if (y + 22 > listTop && y < bottom) {
                this.thumb(g, n, this.sx + 6, y, 37, 21);
                int ty = y + 1;
                for (String l : this.wrapMax(n.title(), (int)((w - 53) / 0.55F), 2)) {
                    g.textScaled(l, this.sx + 46, ty, 0.55F, -1);
                    ty += 6;
                }

                this.fitScaled(g, n.channel(), this.sx + 46, ty + 1, w - 53, 0.5F, GREY);
                this.hit(this.sx + 4, y - 1, this.sx + w - 4, y + 22, () -> this.openTube(n, this.upNext));
            }

            y += 25;
        }

        this.endList(g, firstHit, y, listTop, bottom);
    }

    private void chip(Gfx g, int x, int y, int w, String label, boolean on, Runnable r) {
        roundRect(g, x, y, w, 12, 5, on ? -1 : 0xFF2A2A30);
        this.centeredScaled(g, label, x + w / 2, y + 4, Math.min(0.65F, (w - 4.0F) / this.font().width(label)), on ? 0xFF101014 : -1);
        this.hit(x, y, x + w, y + 12, r);
    }

    private void skipButton(Gfx g, int cx, int cy, int r, String label, double by) {
        circle(g, cx, cy, r, 0xFF2A2A30);
        this.centeredScaled(g, label, cx, cy - 2, 0.6F * r / 8.0F, -1);
        this.area(cx - r - 2, cy - r - 1, cx + r + 2, cy + r + 1, () -> this.skip(by));
    }

    private void videoNote(Gfx g, int x, int y, int w, int h) {
        String text = null;
        if (WebView.playerError()) {
            text = "This video can't play here. Try On PC.";
        } else if (WebView.gaveUp()) {
            text = "YouTube stopped the video. Tap to try again.";
        }

        if (text != null) {
            g.fill(x, y, x + w, y + h, 0xD0000000);
            int ty = y + h / 2 - 6;
            for (String l : this.wrapMax(text, (int)((w - 12) / 0.65F), 3)) {
                this.centeredScaled(g, l, x + w / 2, ty, 0.65F, -1);
                ty += 8;
            }
        } else if (WebView.reconnecting()) {
            int tw = Math.round(this.font().width("Reconnecting...") * 0.55F) + 8;
            roundRect(g, x + 3, y + 3, tw, 9, 4, 0xCC000000);
            g.textScaled("Reconnecting...", x + 7, y + 5.5F, 0.55F, -1);
        } else if (WebView.paused() && WebView.progress() != null) {
            circle(g, x + w / 2, y + h / 2, 9, 0x99000000);
            Icons.centered(g, Icons.PLAY, x + w / 2.0F + 1.0F, y + h / 2.0F, 10.0F, -1);
        }
    }

    private void area(int x1, int y1, int x2, int y2, Runnable r) {
        if (this.turned) {
            int bx = this.sx + this.sw;
            this.hit(bx - y2, this.sy + x1, bx - y1, this.sy + x2, r);
        } else {
            this.hit(x1, y1, x2, y2, r);
        }
    }

    private float pointerX() {
        float[] p = HandPhone.handMode() && !this.flatOverlay() && !this.fullScreenVideo()
            ? HandPhone.toPhone(this.lastMouseX, this.lastMouseY)
            : new float[]{this.lastMouseX, this.lastMouseY};
        return p == null ? Float.NaN : this.turned ? p[1] - this.sy : p[0];
    }

    private float slide(Gfx g, String id, int x, int y, int w, int thick, float value, int color, Consumer<Float> drop) {
        String full = this.turned + id;
        if (this.track.equals(full)) {
            float px = this.pointerX();
            if (!Float.isNaN(px)) {
                this.trackValue = Math.max(0.0F, Math.min(1.0F, (px - x) / w));
            }

            value = this.trackValue;
            this.controlsAt = System.currentTimeMillis();
            if (!Minecraft.getInstance().mouseHandler.isLeftPressed()) {
                this.track = "";
                this.sliderDrag = false;
                drop.accept(value);
            }
        }

        g.fill(x, y, x + w, y + thick, 0x66FFFFFF);
        int kx = x + Math.round(w * Math.max(0.0F, Math.min(1.0F, value)));
        g.fill(x, y, kx, y + thick, color);
        circle(g, kx, y + thick / 2, thick + 1, color);
        float shown = value;
        this.area(x - 4, y - 5, x + w + 4, y + thick + 5, () -> {
            this.track = full;
            this.trackValue = shown;
            this.sliderDrag = true;
        });
        return value;
    }

    private void timeline(Gfx g, int x, int y, int w, float scale, boolean below) {
        WebView.Progress p = this.tubePlaying() ? WebView.progress() : null;
        double len = p == null ? 0.0 : p.duration();
        if (this.live()) {
            g.fill(x, y, x + w, y + 2, TUBE_RED);
            circle(g, x + 2, y + 9, 2, TUBE_RED);
            g.textScaled("LIVE", x + 7, y + 7, scale, -1);
            return;
        }

        float at = len <= 0.0 ? 0.0F : (float)(p.time() / len);
        at = this.slide(g, "seek", x, y, w, 2, at, TUBE_RED, f -> {
            WebView.Progress now = WebView.progress();
            if (now != null && now.duration() > 0.0) {
                WebView.seek(f * now.duration());
            }
        });
        String a = clockTime(at * len);
        String b = p == null && !this.tubeVideo.duration().isEmpty() ? this.tubeVideo.duration() : clockTime(len);
        float ty = below ? y + 6 : y - 8 * scale - 3;
        g.textScaled(a, x, ty, scale, GREY);
        g.textScaled(b, x + w - this.font().width(b) * scale, ty, scale, GREY);
    }

    private void volumeTrack(Gfx g, int x, int y, int w) {
        Icons.centered(g, WebView.volume() <= 0.01F ? Icons.SPEAKER_OFF : Icons.SPEAKER, x + 3, y, 8.0F, GREY);
        this.area(x - 2, y - 6, x + 9, y + 6, () -> WebView.setVolume(WebView.volume() <= 0.01F ? 0.5F : 0.0F));
        float v = this.slide(g, "vol", x + 13, y - 1, w - 16, 2, WebView.volume(), -1, WebView::setVolume);
        if (this.track.endsWith("vol") && Math.abs(v - WebView.volume()) >= 0.05F) {
            WebView.setVolume(v);
        }
    }

    void expandTube(boolean sideways) {
        this.videoSideways = sideways;
        this.videoFull = !sideways;
        this.controlsAt = System.currentTimeMillis();
    }

    private void shrinkTube() {
        this.videoFull = false;
        this.videoSideways = false;
        this.track = "";
    }

    private boolean controlsShown() {
        if (this.lastMouseX != this.seenMouseX || this.lastMouseY != this.seenMouseY) {
            this.seenMouseX = this.lastMouseX;
            this.seenMouseY = this.lastMouseY;
            this.controlsAt = System.currentTimeMillis();
        }

        return WebView.paused() || !this.track.isEmpty() || System.currentTimeMillis() - this.controlsAt < CONTROLS_MS;
    }

    private void cinema(Gfx g, int W, int H, float u) {
        g.fill(0, 0, W, H, 0xFF000000);
        int vw = Math.min(W, H * 16 / 9);
        int vh = vw * 9 / 16;
        int vx = (W - vw) / 2;
        int vy = (H - vh) / 2;
        WebView.draw(g, vx, vy, vw, vh);
        if (!this.tubePlaying()) {
            this.shrinkTube();
            return;
        }

        boolean shown = this.controlsShown();
        this.area(0, 0, W, H, () -> {
            if (shown) {
                this.toggleTube();
            } else {
                this.controlsAt = System.currentTimeMillis();
            }
        });
        if (WebView.playerError() || WebView.gaveUp()) {
            this.videoNote(g, vx, vy, vw, vh);
        }

        if (!shown) {
            return;
        }

        int bar = Math.round(16 * u);
        shade(g, 0, 0, W, bar, 0xCC000000, 0x00000000);
        shade(g, 0, H - Math.round(26 * u), W, H, 0x00000000, 0xDD000000);
        int c = Math.round(8 * u);
        Icons.centered(g, Icons.BACK, c, c, 9.0F * u, -1);
        Icons.centered(g, Icons.SHRINK, W - c, c, 9.0F * u, -1);
        this.area(0, 0, Math.round(16 * u), Math.round(16 * u), this::shrinkTube);
        this.area(W - Math.round(16 * u), 0, W, Math.round(16 * u), this::shrinkTube);
        int r = Math.round(10 * u);
        int mid = W / 2;
        int cy = H / 2;
        circle(g, mid, cy, r, 0xB0000000);
        boolean stop = WebView.paused();
        Icons.centered(g, stop ? Icons.PLAY : Icons.PAUSE, mid + (stop ? 0.5F * u : 0.0F), cy, 11.0F * u, -1);
        this.area(mid - r - 2, cy - r - 2, mid + r + 2, cy + r + 2, this::toggleTube);
        if (!this.live()) {
            this.skipButton(g, mid - Math.round(34 * u), cy, Math.round(8 * u), "-10", -10.0);
            this.skipButton(g, mid + Math.round(34 * u), cy, Math.round(8 * u), "+10", 10.0);
        }

        int m = Math.round(8 * u);
        int volW = Math.round(58 * u);
        this.timeline(g, m, H - Math.round(12 * u), W - m * 3 - volW, 0.6F * u, false);
        this.volumeTrack(g, W - m - volW, H - Math.round(11 * u), volW);
    }

    @Override
    void drawFullVideo(Gfx g) {
        if (this.app != PhoneUiBase.App.YT_WATCH) {
            super.drawFullVideo(g);
            return;
        }

        this.sx = 0;
        this.sy = 0;
        this.sw = g.width();
        this.sh = g.height();
        WebView.sharp(true);
        this.cinema(g, this.sw, this.sh, Math.max(1.0F, Math.min(2.4F, this.sh / 190.0F)));
    }

    @Override
    void drawSidewaysVideo(Gfx g) {
        if (this.app != PhoneUiBase.App.YT_WATCH) {
            super.drawSidewaysVideo(g);
            return;
        }

        WebView.sharp(false);
        this.turned = true;
        g.pushTurned(this.sx + this.sw, this.sy);

        try {
            this.cinema(g, this.sh, this.sw, 1.0F);
        } finally {
            g.pop();
            this.turned = false;
        }
    }

    @Override
    public boolean sidewaysVideo() {
        return super.sidewaysVideo() || this.videoSideways && this.app == PhoneUiBase.App.YT_WATCH && (Compat.phoneOpen() || HandPhone.holdingOut());
    }

    @Override
    public boolean fullScreenVideo() {
        return super.fullScreenVideo() || this.videoFull && this.app == PhoneUiBase.App.YT_WATCH && Compat.phoneOpen();
    }

    @Override
    public boolean watchingVideo() {
        return super.watchingVideo()
            || this.app == PhoneUiBase.App.YT_WATCH && this.tubePlaying()
            || this.app == PhoneUiBase.App.YT_SHORTS && WebView.current() != null;
    }

    private void openShort(List<BlockCast.Video> list, int at) {
        this.shortList = list;
        this.shortAt = at;
        this.shortSlide.snap(0.0F);
        this.go(PhoneUiBase.App.YT_SHORTS);
        this.startShort();
    }

    private BlockCast.Video shortNow() {
        return this.shortList.isEmpty() ? null : this.shortList.get(Math.floorMod(this.shortAt, this.shortList.size()));
    }

    private void startShort() {
        BlockCast.Video v = this.shortNow();
        String id = "short:" + v.id();
        if (WebView.canPlay(id)) {
            WebView.play(id);
            YouTube.watched(v);
            Rewards.count("yt_shorts");
        } else {
            this.watchOutside(v);
        }
    }

    void drawTubeShorts(Gfx g) {
        BlockCast.Video v = this.shortNow();
        if (v == null) {
            this.goBack();
            return;
        }

        g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, 0xFF000000);
        int areaY = this.sy + 30;
        int areaH = this.sh - 40;
        int vw = Math.min(this.sw, areaH * 9 / 16);
        int vh = vw * 16 / 9;
        int vx = this.sx + (this.sw - vw) / 2;
        int off = Math.round(this.shortSlide.step() * (vh + 6));
        int vy = areaY + (areaH - vh) / 2 + off;
        g.scissor(this.sx, areaY, this.sx + this.sw, areaY + areaH);
        String id = "short:" + v.id();
        if (WebView.playing(id) && Math.abs(off) < 3) {
            WebView.draw(g, vx, vy, vw, vh);
            this.videoNote(g, vx, vy, vw, vh);
        } else {
            this.drawThumb(g, v.thumb(), vx, vy, vw, vh);
        }

        if (off != 0 && this.shortList.size() > 1) {
            BlockCast.Video old = this.shortList.get(Math.floorMod(this.shortAt + (off > 0 ? -1 : 1), this.shortList.size()));
            this.drawThumb(g, old.thumb(), vx, vy + (off > 0 ? -vh - 6 : vh + 6), vw, vh);
        }

        g.endScissor();
        this.hit(this.sx, areaY, this.sx + this.sw, areaY + areaH, () -> {
            if (WebView.playing(id)) {
                WebView.togglePause();
            } else {
                this.startShort();
            }
        });
        this.iconButton(g, Icons.BACK, this.sx + 8, this.sy + 21, 9, -1, this::goBack);
        g.text("§lShorts", this.sx + 17, this.sy + 17, -1);
        String at = Math.floorMod(this.shortAt, this.shortList.size()) + 1 + "/" + this.shortList.size();
        g.textScaled(at, this.sx + this.sw - 6 - this.font().width(at) * 0.6F, this.sy + 19, 0.6F, GREY);
        int rx = this.sx + this.sw - 11;
        int ry = this.sy + this.sh - 12 - 20 - 82;
        boolean saved = YouTube.inLater(v.id());
        ry = this.sideButton(g, rx, ry, Icons.BOOKMARK, saved ? "Saved" : "Save", saved, () -> this.saveTube(v));
        ry = this.sideButton(g, rx, ry, Icons.SEND, "Share", false, () -> this.shareVideo(v));
        this.sideButton(g, rx, ry, Icons.NEXT, "Next", false, () -> this.shortsStep(1));
        int by = this.sy + this.sh - 34;
        g.fill(this.sx, by - 3, this.sx + this.sw, this.sy + this.sh - 10, 0x99000000);
        int tw = this.sw - 10;
        int ty = by;
        if (!v.channel().isEmpty()) {
            this.fitScaled(g, "§l" + v.channel() + (v.channelId().isEmpty() ? "" : " ›"), this.sx + 5, by, tw, 0.7F, -1);
            this.hit(this.sx, by - 3, this.sx + this.sw, by + 8, () -> this.openTubeChannel(new Tube.Channel(v.channelId(), v.channel(), "", "", "")));
            ty += 9;
        }

        for (String l : this.wrapMax(v.title(), (int)(tw / 0.6F), 2)) {
            g.textScaled(l, this.sx + 5, ty, 0.6F, 0xFFE0E0E6);
            ty += 7;
        }

        WebView.Progress p = WebView.progress();
        if (p != null && p.duration() > 0.0) {
            int py = this.sy + this.sh - 11;
            g.fill(this.sx, py, this.sx + this.sw, py + 1, 0x55FFFFFF);
            g.fill(this.sx, py, this.sx + (int)(this.sw * Math.min(1.0, p.time() / p.duration())), py + 1, TUBE_RED);
        }
    }

    @Override
    boolean shortsSwipes() {
        return super.shortsSwipes() || this.app == PhoneUiBase.App.YT_SHORTS;
    }

    @Override
    void shortsStep(int by) {
        if (this.app != PhoneUiBase.App.YT_SHORTS) {
            super.shortsStep(by);
        } else if (this.shortList.size() > 1) {
            this.shortAt = Math.floorMod(this.shortAt + by, this.shortList.size());
            this.shortSlide.snap(by > 0 ? 1.0F : -1.0F);
            this.shortSlide.to(0.0F);
            this.startShort();
        }
    }

    boolean tubeWheel(double amount) {
        if (this.app != PhoneUiBase.App.YT_WATCH || !this.fullScreenVideo() && !this.sidewaysVideo()) {
            return false;
        }

        WebView.changeVolume(amount > 0.0 ? 0.1F : -0.1F);
        this.controlsAt = System.currentTimeMillis();
        return true;
    }

    boolean tubeKey(int key) {
        if (this.app == PhoneUiBase.App.YT_SHORTS) {
            switch (key) {
                case 81 -> this.shortsStep(1);
                case 82 -> this.shortsStep(-1);
                case 44 -> WebView.togglePause();
                default -> {
                    return false;
                }
            }

            return true;
        } else if (this.app == PhoneUiBase.App.YT_WATCH) {
            switch (key) {
                case 41 -> {
                    if (!this.videoFull && !this.videoSideways) {
                        return false;
                    }

                    this.shrinkTube();
                }
                case 9 -> {
                    if (this.videoFull || this.videoSideways) {
                        this.shrinkTube();
                    } else {
                        this.expandTube(false);
                    }
                }
                case 40, 44 -> this.toggleTube();
                case 79 -> this.skip(10.0);
                case 80 -> this.skip(-10.0);
                case 81 -> WebView.changeVolume(-0.1F);
                case 82 -> WebView.changeVolume(0.1F);
                default -> {
                    return false;
                }
            }

            this.controlsAt = System.currentTimeMillis();
            return true;
        } else {
            return false;
        }
    }

    @Override
    void goBack() {
        if (this.app == PhoneUiBase.App.YT_WATCH && (this.videoFull || this.videoSideways)) {
            this.shrinkTube();
        } else if (this.app == PhoneUiBase.App.YOUTUBE && !this.tubeQuery.isEmpty() && this.tubeTab < 2) {
            this.tubeQuery = "";
            this.tubeField.set("");
            this.scroll = 0;
        } else {
            super.goBack();
        }
    }

    @Override
    void onLeave(PhoneUiBase.App from) {
        super.onLeave(from);
        if (from == PhoneUiBase.App.YT_WATCH || from == PhoneUiBase.App.YT_SHORTS) {
            WebView.stop();
            this.shrinkTube();
        }
    }
}
