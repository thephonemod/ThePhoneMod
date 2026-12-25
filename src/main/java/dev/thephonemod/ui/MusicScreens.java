package dev.thephonemod.ui;

import com.mojang.blaze3d.platform.Window;
import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.chat.Rich;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.WebView;
import dev.thephonemod.music.Music;
import dev.thephonemod.music.MusicLibrary;
import dev.thephonemod.music.Spotify;
import dev.thephonemod.net.BlockCast;
import dev.thephonemod.net.Google;
import dev.thephonemod.net.YouTube;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;

abstract class MusicScreens extends MitchScreens {
    static final int MUSIC_COLOR = 0xFFFF2D55;
    static final int SPOTIFY_COLOR = 0xFF1DB954;
    static final int SOUNDCLOUD_COLOR = 0xFFFF5500;
    static final int YTM_COLOR = 0xFFFF0033;
    final PhoneUiBase.Field musicSearchField = new PhoneUiBase.Field(100);
    final PhoneUiBase.Field soundCloudField = new PhoneUiBase.Field(200);
    final PhoneUiBase.Field spotifySearchField = new PhoneUiBase.Field(100);
    final PhoneUiBase.Field musicPlaylistField = new PhoneUiBase.Field(60);
    Music.Source musicTab = Music.Source.YOUTUBE;
    boolean ytLibrary;
    int spView = 4;
    int scView;
    int artistTab;
    MusicLibrary.Playlist openLocal;
    String openLikedKind;
    String namingKind;
    MusicLibrary.Item namingAdd;
    MusicLibrary.Playlist renamingPlaylist;
    boolean namingYouTube;
    private static final int ROW = 0;
    private static final int HEAD = 1;
    private static final int NOTE = 2;
    private static final int LINK = 3;
    private boolean spotifyRows;
    private static final Images.LiveTexture SP_LOGO = new Images.LiveTexture("thephonemod/spotify_logo", false, true);
    private static final Images.LiveTexture SP_ICON = new Images.LiveTexture("thephonemod/spotify_icon", false, true);
    private static final Images.LiveTexture SP_ICON_BLACK = new Images.LiveTexture("thephonemod/spotify_icon_black", false, true);
    private static final Images.LiveTexture SP_LIKE = new Images.LiveTexture("thephonemod/spotify_like", false, true);
    private static final Images.LiveTexture SP_LIKED = new Images.LiveTexture("thephonemod/spotify_liked", false, true);
    private static boolean spotifyArtLoaded;
    private static final String[] YT_CHIPS = new String[]{"Songs", "Albums", "Artists", "Playlists", "Library"};
    private long lastSongTap;
    private static final String[] SC_CHIPS = new String[]{"Recent", "Favourites", "Playlists"};
    private static final String[] SP_CHIPS = new String[]{"Songs", "Albums", "Artists", "Playlists", "Library"};

    void drawMusic(Gfx g) {
        boolean inner = this.innerMusicPage();
        int top = this.header(g, "Music", !inner);
        if (inner) {
            Icons.centered(g, Icons.BACK, this.sx + 8, this.sy + 22, 9.0F, 0xFF2F7CF6);
            this.hit(this.sx, this.sy + 14, this.sx + 20, this.sy + 30, this::closeMusicPage);
        }

        int bottom = this.sy + this.sh - 10;
        int x = this.sx + 5;
        int w = (this.sw - 10 - 6) / 3;
        Music.Source[] all = Music.Source.values();
        String[] names = new String[]{"YouTube", "SoundCloud", "Spotify"};
        int[] colors = new int[]{0xFFFF0033, 0xFFFF5500, 0xFF1DB954};

        for (int i = 0; i < 3; i++) {
            boolean on = this.musicTab == all[i];
            int bx = x + i * (w + 3);
            roundRect(g, bx, top + 3, w, 12, 5, on ? colors[i] : 0xFF2A2A32);
            this.centeredScaled(g, names[i], bx + w / 2, top + 6, Math.min(0.62F, (float)(w - 4) / this.font().width(names[i])), -1);
            Music.Source s = all[i];
            this.hit(bx, top + 3, bx + w, top + 15, () -> {
                if (this.musicTab != s) {
                    this.closeLocal();
                    this.stopNaming();
                }

                this.musicTab = s;
                this.scroll = 0;
                if (s == Music.Source.SPOTIFY && Spotify.signedIn() && Spotify.playlists.isEmpty()) {
                    Spotify.loadPlaylists();
                }
            });
        }

        int y0 = top + 19;
        String now = Music.nowPlaying();
        int barH = now != null ? 30 : 0;
        int listBottom = bottom - barH;
        switch (this.musicTab) {
            case YOUTUBE:
                this.drawYouTubeMusic(g, y0, listBottom);
                break;
            case SOUNDCLOUD:
                this.drawSoundCloud(g, y0, listBottom);
                break;
            case SPOTIFY:
                this.drawSpotify(g, y0, listBottom);
        }

        if (now != null) {
            this.drawNowPlaying(g, now, listBottom, barH);
        }
    }

    private boolean innerMusicPage() {
        if (this.openLocal == null && this.openLikedKind == null) {
            return this.musicTab == Music.Source.YOUTUBE
                ? Music.page != null
                : this.musicTab == Music.Source.SPOTIFY && Spotify.page != null && Spotify.signedIn();
        } else {
            return true;
        }
    }

    private void closeMusicPage() {
        this.scroll = 0;
        this.artistTab = 0;
        if (this.openLocal != null || this.openLikedKind != null) {
            this.closeLocal();
        } else if (this.musicTab == Music.Source.YOUTUBE) {
            Music.closePage();
        } else if (this.musicTab == Music.Source.SPOTIFY) {
            Spotify.closePage();
        }
    }

    private static Row spotifyRow(Spotify.Item it, boolean on, Runnable tap, Runnable menu) {
        return new Row(0, it.name(), it.sub(), it.image(), false, null, 0, on, tap, menu, it.uri());
    }

    private static Row spotifyLink(String uri) {
        return new Row(
            3, Spotify.hasApp() ? "OPEN SPOTIFY" : "GET SPOTIFY FREE", null, null, false, null, 0, false, () -> Spotify.openInSpotify(uri), null, uri
        );
    }

    private static void loadSpotifyArt() {
        if (!spotifyArtLoaded) {
            spotifyArtLoaded = true;
            String[][] files = new String[][]{{"full_logo_white", "0"}, {"icon_white", "1"}, {"like", "2"}, {"liked", "3"}, {"icon_black", "4"}};
            Images.LiveTexture[] to = new Images.LiveTexture[]{SP_LOGO, SP_ICON, SP_LIKE, SP_LIKED, SP_ICON_BLACK};

            for (String[] f : files) {
                try (InputStream in = MusicScreens.class.getResourceAsStream("/assets/thephonemod/textures/gui/spotify/" + f[0] + ".png")) {
                    if (in != null) {
                        to[Integer.parseInt(f[1])].set(ImageIO.read(in));
                    }
                } catch (Exception e) {
                    ThePhoneMod.LOG.warn("The Phone Mod: couldn't load the Spotify logo", e);
                }
            }
        }
    }

    private static float pixelsPerUnit() {
        Window win = Minecraft.getInstance().getWindow();
        return (float)Math.max(0.5, (double)win.getWidth() / Math.max(1, win.getGuiScaledWidth()));
    }

    int spotifyLogo(Gfx g, int x, int y, int maxW) {
        loadSpotifyArt();
        int w = Math.min(maxW, Math.max(36, (int)Math.ceil(70.0F / pixelsPerUnit())));
        int h = Math.round(w * 140.0F / 512.0F);
        if (SP_LOGO.prepare()) {
            g.image(SP_LOGO.id, x, y, w, h, 0, 0, SP_LOGO.width, SP_LOGO.height, SP_LOGO.width, SP_LOGO.height);
        }

        return h;
    }

    int spotifyIconSize() {
        return Math.max(7, (int)Math.ceil(21.0F / pixelsPerUnit()));
    }

    void spotifyIcon(Gfx g, int x, int y, int size) {
        loadSpotifyArt();
        if (SP_ICON.prepare()) {
            g.image(SP_ICON.id, x, y, size, size, 0, 0, SP_ICON.width, SP_ICON.height, SP_ICON.width, SP_ICON.height);
        }
    }

    void spotifyIconBlack(Gfx g, int x, int y, int size) {
        loadSpotifyArt();
        if (SP_ICON_BLACK.prepare()) {
            g.image(SP_ICON_BLACK.id, x, y, size, size, 0, 0, SP_ICON_BLACK.width, SP_ICON_BLACK.height, SP_ICON_BLACK.width, SP_ICON_BLACK.height);
        }
    }

    void spotifyLikeButton(Gfx g, int x, int y, int size, String uri) {
        loadSpotifyArt();
        boolean on = Spotify.liked(uri);
        Images.LiveTexture t = on ? SP_LIKED : SP_LIKE;
        if (t.prepare()) {
            g.image(t.id, x, y, size, size, 0, 0, t.width, t.height, t.width, t.height);
        }

        this.hit(
            x - 2,
            y - 2,
            x + size + 2,
            y + size + 2,
            () -> Spotify.setLiked(uri, !on, why -> this.toast(why == null ? (on ? "Removed from Liked Songs" : "Added to Liked Songs") : why))
        );
    }

    void explicitBadge(Gfx g, int x, int y) {
        roundRect(g, x, y, 7, 7, 1, 0xFFB3B3B3);
        g.textScaled("E", x + 2.0F, y + 1.5F, 0.5F, 0xFF121212);
    }

    void spotifyThumb(Gfx g, String url, int x, int y, int w, int h) {
        Images.LiveTexture t = BlockCast.thumb(url);
        if (t != null && t.prepare()) {
            CallScreens.fit(g, t, x, y, w, h);
        } else {
            g.fill(x, y, x + w, y + h, 0xFF1E1E24);
        }
    }

    private static Row head(String t) {
        return new Row(1, t, null, null, false, null, 0, false, null, null, null);
    }

    private static Row note(String t) {
        return new Row(2, t, null, null, false, null, 0, false, null, null, null);
    }

    private static Row row(String title, String sub, String thumb, boolean wide, boolean on, Runnable tap, Runnable menu) {
        return new Row(0, title, sub, thumb, wide, null, 0, on, tap, menu, null);
    }

    private static Row iconRow(String title, String sub, String[] icon, int color, Runnable tap, Runnable menu) {
        return new Row(0, title, sub, null, false, icon, color, false, tap, menu, null);
    }

    private void drawRows(Gfx g, List<Row> rows, int top, int bottom, Runnable more) {
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 1 - this.scroll;

        for (Row r : rows) {
            if (r.style() == 1) {
                if (y + 9 > top - 10 && y < bottom) {
                    g.textScaled(this.ellipsize(r.title(), (int)((this.sw - 12) / 0.55F)), this.sx + 6, y + 2, 0.55F, 0xFF9A9AA4);
                }

                y += 10;
            } else if (r.style() == 3) {
                if (y + 14 > top - 10 && y < bottom) {
                    int bw = Math.min(this.sw - 20, Math.round(this.font().width(r.title()) * 0.6F) + 26);
                    int bx = this.sx + (this.sw - bw) / 2;
                    roundRect(g, bx, y + 1, bw, 13, 6, 0xFF1DB954);
                    int is = 9;
                    this.spotifyIconBlack(g, bx + 5, y + 3, is);
                    g.textScaled(r.title(), bx + 17, y + 4.5F, 0.6F, 0xFF000000);
                    this.hit(bx, y + 1, bx + bw, y + 14, r.tap());
                }

                y += 18;
            } else if (r.style() == 2) {
                for (String l : this.wrap(r.title(), (int)((this.sw - 16) / 0.65F))) {
                    if (y + 8 > top - 10 && y < bottom) {
                        this.centeredScaled(g, l, this.sx + this.sw / 2, y + 3, 0.65F, 0xFF5E5E68);
                    }

                    y += 8;
                }

                y += 4;
            } else {
                if (y + 22 > top - 30 && y < bottom + 10) {
                    int x = this.sx + 4;
                    int w = this.sw - 8;
                    roundRect(g, x, y, w, 21, 5, r.on() ? 0xFF3A1C24 : 0xFF1C1C22);
                    int tw = r.wide() ? 30 : 17;
                    if (r.thumb() == null || r.thumb().isEmpty()) {
                        roundRect(g, x + 2, y + 2, 17, 17, 3, r.icon() != null ? r.iconColor() : 0xFF2A2A32);
                        Icons.centered(g, r.icon() != null ? r.icon() : Icons.MUSIC, x + 10.5F, y + 10.5F, 9.0F, -1);
                        tw = 17;
                    } else if (this.spotifyRows) {
                        this.spotifyThumb(g, r.thumb(), x + 2, y + 2, tw, 17);
                    } else {
                        this.drawThumb(g, r.thumb(), x + 2, y + 2, tw, 17);
                    }

                    int textX = x + tw + 5;
                    int textW = w - tw - 7 - (r.menu() != null ? 10 : 0);
                    if (this.spotifyRows && r.uri() != null && Spotify.explicit(r.uri())) {
                        this.explicitBadge(g, textX, y + 3);
                        textX += 9;
                        textW -= 9;
                    }

                    if (r.sub() != null && !r.sub().isEmpty()) {
                        g.textScaled(this.ellipsize(r.title(), (int)(textW / 0.65F)), textX, y + 4, 0.65F, -1);
                        g.textScaled(this.ellipsize(r.sub(), (int)(textW / 0.55F)), textX, y + 12, 0.55F, 0xFF9A9AA4);
                    } else {
                        g.textScaled(this.ellipsize(r.title(), (int)(textW / 0.68F)), textX, y + 7.5F, 0.68F, -1);
                    }

                    int menuX = x + w - 11;
                    if (r.menu() != null) {
                        for (int d = 0; d < 3; d++) {
                            g.fill(menuX + 4, y + 6 + d * 4, menuX + 6, y + 8 + d * 4, 0xFF9A9AA4);
                        }

                        this.hit(menuX, y, x + w, y + 21, r.menu());
                        this.hitButton(x, y, x + w, y + 21, 1, r.menu());
                    }

                    if (r.tap() != null) {
                        this.hit(x, y, r.menu() != null ? menuX : x + w, y + 21, r.tap());
                    }
                }

                y += 23;
            }
        }

        g.endScissor();
        int contentEnd = y + this.scroll;
        this.scroll = Math.min(this.scroll, Math.max(0, contentEnd - top - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
        if (more != null && y < bottom + 60) {
            more.run();
        }
    }

    private int chips(Gfx g, int y, String[] names, int sel, int color, IntConsumer pick) {
        int n = names.length;
        int gap = 2;
        int w = (this.sw - 10 - gap * (n - 1)) / n;

        for (int i = 0; i < n; i++) {
            int bx = this.sx + 5 + i * (w + gap);
            boolean on = i == sel;
            roundRect(g, bx, y, w, 11, 5, on ? color : 0xFF2A2A32);
            this.centeredScaled(g, names[i], bx + w / 2, y + 3, Math.min(0.6F, (float)(w - 4) / this.font().width(names[i])), on ? -1 : 0xFFC8C8D0);
            int idx = i;
            this.hit(bx, y, bx + w, y + 11, () -> {
                this.scroll = 0;
                pick.accept(idx);
            });
        }

        return y + 14;
    }

    private int pageTop(
        Gfx g,
        int y,
        String title,
        String sub,
        String thumb,
        boolean wide,
        String[] icon,
        int color,
        Runnable play,
        Runnable shuffle,
        Runnable queue,
        Runnable menu
    ) {
        int x = this.sx + 5;
        int w = this.sw - 10;
        int tw = wide ? 40 : 24;
        int th = wide ? 22 : 24;
        if (thumb == null || thumb.isEmpty()) {
            roundRect(g, x, y, 24, 24, 4, icon == null ? 0xFF2A2A32 : color);
            Icons.centered(g, icon == null ? Icons.MUSIC : icon, x + 12, y + 12, 13.0F, -1);
            tw = 24;
        } else if (this.spotifyRows) {
            this.spotifyThumb(g, thumb, x, y, tw, th);
        } else {
            this.drawThumb(g, thumb, x, y, tw, th);
        }

        int textW = w - tw - 4 - (menu != null ? 10 : 0);
        this.fitText(g, "§l" + title, x + tw + 4, y + 2, textW, -1);
        if (sub != null) {
            g.textScaled(this.ellipsize(sub, (int)(textW / 0.58F)), x + tw + 4, y + 13, 0.58F, 0xFF9A9AA4);
        }

        if (menu != null) {
            int mx = x + w - 8;

            for (int d = 0; d < 3; d++) {
                g.fill(mx + 3, y + 4 + d * 4, mx + 5, y + 6 + d * 4, 0xFF9A9AA4);
            }

            this.hit(mx - 2, y, x + w, y + 16, menu);
        }

        y += Math.max(th, 24) + 3;
        int n = (play != null ? 1 : 0) + (shuffle != null ? 1 : 0) + (queue != null ? 1 : 0);
        if (n > 0) {
            int bw = (w - 3 * (n - 1)) / n;
            int bx = x;
            if (play != null) {
                this.button(g, bx, y, bw, 12, "Play", color, -1, play);
                bx += bw + 3;
            }

            if (shuffle != null) {
                this.button(g, bx, y, bw, 12, "Shuffle", 0xFF2A2A32, -1, shuffle);
                bx += bw + 3;
            }

            if (queue != null) {
                this.button(g, bx, y, bw, 12, "Add to queue", 0xFF2A2A32, -1, queue);
            }

            y += 15;
        }

        return y;
    }

    private String label(String s) {
        return s;
    }

    private void drawPlaylistNamer(Gfx g, int y, int color) {
        int x = this.sx + 5;
        int w = this.sw - 10;
        this.field(
            g,
            this.musicPlaylistField,
            x,
            y,
            w - 46,
            13,
            this.renamingPlaylist != null ? "New name" : (this.namingYouTube ? "YouTube playlist name" : "Playlist name")
        );
        this.button(g, x + w - 44, y, 26, 13, this.renamingPlaylist != null ? "Save" : "Make", color, -1, this::createMusicPlaylist);
        this.button(g, x + w - 16, y, 16, 13, "X", 0xFF2C2C33, -1, this::stopNaming);
    }

    private void startNaming(String kind, MusicLibrary.Item add, boolean youtube) {
        this.namingKind = kind;
        this.namingAdd = add;
        this.namingYouTube = youtube;
        this.renamingPlaylist = null;
        this.musicPlaylistField.set("");
        this.focused = this.musicPlaylistField;
    }

    private void startRenaming(MusicLibrary.Playlist p) {
        this.namingKind = p.kind;
        this.namingAdd = null;
        this.namingYouTube = false;
        this.renamingPlaylist = p;
        this.musicPlaylistField.set(p.name);
        this.focused = this.musicPlaylistField;
    }

    private void stopNaming() {
        this.namingKind = null;
        this.namingAdd = null;
        this.renamingPlaylist = null;
        this.namingYouTube = false;
        if (this.focused == this.musicPlaylistField) {
            this.focused = null;
        }
    }

    void createMusicPlaylist() {
        String name = this.musicPlaylistField.get().strip();
        if (!name.isEmpty() && this.namingKind != null) {
            MusicLibrary.Item add = this.namingAdd;
            if (this.renamingPlaylist != null) {
                MusicLibrary.rename(this.renamingPlaylist, name);
                this.toast("Renamed to " + name);
            } else if (this.namingYouTube) {
                YouTube.newPlaylist(
                    name,
                    add == null ? null : add.id(),
                    why -> this.toast(why == null ? (add == null ? "Made " + name + " on YouTube" : "Saved to " + name + " on YouTube") : why)
                );
            } else {
                MusicLibrary.Playlist p = MusicLibrary.newPlaylist(this.namingKind, name);
                if (add != null) {
                    MusicLibrary.add(p, add);
                }

                this.toast(add == null ? "Made " + p.name : "Saved to " + p.name);
            }

            this.stopNaming();
        }
    }

    @Override
    boolean submitExtra(PhoneUiBase.Field f) {
        if (f == this.musicPlaylistField) {
            this.createMusicPlaylist();
            return true;
        } else if (f == this.spotifySearchField) {
            this.searchSpotify();
            return true;
        } else {
            return super.submitExtra(f);
        }
    }

    private void toggleLike(MusicLibrary.Item it) {
        this.toast(MusicLibrary.toggleLike(it) ? "Liked (on this phone)" : "Like taken back");
    }

    private void addToPlaylistMenu(MusicLibrary.Item it) {
        List<PhoneUiBase.PopItem> items = new ArrayList<>();
        int shown = 0;

        for (MusicLibrary.Playlist p : MusicLibrary.playlists(it.kind())) {
            if (shown++ >= 6) {
                break;
            }

            items.add(
                new PhoneUiBase.PopItem(
                    this.label(p.name), -1, () -> this.toast(MusicLibrary.add(p, it) ? "Added to " + p.name : "It's in " + p.name + " already")
                )
            );
        }

        items.add(new PhoneUiBase.PopItem("New playlist...", 0xFF2F7CF6, () -> this.startNaming(it.kind(), it, false)));
        if (it.kind().equals("yt") && Google.signedIn()) {
            List<YouTube.Playlist> pls = YouTube.playlists();
            if (pls == null) {
                items.add(new PhoneUiBase.PopItem("Loading YouTube playlists...", 0xFF5E5E68, () -> {}));
            } else {
                int n = 0;

                for (YouTube.Playlist pl : pls) {
                    if (n++ >= 4) {
                        break;
                    }

                    items.add(
                        new PhoneUiBase.PopItem(
                            this.label("YouTube: " + pl.title()),
                            0xFFFF0033,
                            () -> YouTube.addToPlaylist(pl.id(), it.id(), why -> this.toast(why == null ? "Saved to " + pl.title() + " on YouTube" : why))
                        )
                    );
                }
            }

            items.add(new PhoneUiBase.PopItem("New YouTube playlist...", 0xFFFF0033, () -> this.startNaming(it.kind(), it, true)));
        }

        this.openPopup("Save to...", items);
    }

    private void drawYouTubeMusic(Gfx g, int y0, int bottom) {
        boolean browse = Google.canBrowse();
        int y = y0;
        if (this.namingKind != null && this.namingKind.equals("yt")) {
            this.drawPlaylistNamer(g, y, 0xFFFF0033);
        } else if (browse) {
            this.field(g, this.musicSearchField, this.sx + 5, y0, this.sw - 12 - 22, 13, "Songs, albums, artists...");
            this.button(g, this.sx + this.sw - 27, y0, 22, 13, "Go", 0xFFFF0033, -1, this::searchMusic);
        } else {
            for (String l : this.wrapMax(
                !ThePhoneMod.relay.online()
                    ? "No service: your liked songs and playlists on this phone still play."
                    : "Searching YouTube isn't set up on this relay yet. Your liked songs and playlists on this phone still play.",
                (int)((this.sw - 12) / 0.6F),
                2
            )) {
                g.textScaled(l, this.sx + 6, y, 0.6F, 0xFF9A9AA4);
                y += 7;
            }
        }

        y = y0 + 17;
        if (this.openLocal != null || this.openLikedKind != null) {
            this.drawLocalPage(g, y, bottom, "yt");
        } else if (Music.page != null) {
            this.drawYouTubePage(g, y, bottom);
        } else {
            boolean library = this.ytLibrary || !browse;
            if (browse) {
                y = this.chips(g, y, YT_CHIPS, library ? 4 : Music.filter.ordinal(), 0xFFFF0033, i -> {
                    if (i == 4) {
                        this.ytLibrary = true;
                    } else {
                        this.ytLibrary = false;
                        Music.Filter f = Music.Filter.values()[i];
                        if (Music.lastQuery.isEmpty() || f == Music.filter && (!Music.results.isEmpty() || !Music.entries.isEmpty())) {
                            Music.filter = f;
                        } else {
                            Music.search(Music.lastQuery, f);
                        }
                    }
                });
            }

            List<Row> rows = new ArrayList<>();
            if (library) {
                this.libraryRows(rows, "yt");
            } else {
                this.youTubeResultRows(rows);
            }

            this.drawRows(g, rows, y, bottom, null);
        }
    }

    private void youTubeResultRows(List<Row> rows) {
        if (Music.loading) {
            rows.add(note("Loading..."));
        } else if (!Music.status.isEmpty()) {
            rows.add(note(Music.status));
        } else if (Music.results.isEmpty() && Music.entries.isEmpty()) {
            List<String> recent = MusicLibrary.searches("yt");
            if (!recent.isEmpty()) {
                rows.add(head("RECENT SEARCHES"));

                for (String q : recent) {
                    rows.add(iconRow(q, null, Icons.ROTATE, 0xFF2A2A32, () -> {
                        this.musicSearchField.set(q);
                        this.scroll = 0;
                        Music.search(q);
                    }, null));
                }

                rows.add(iconRow("Clear recent searches", null, Icons.CLOSE, 0xFF2A2A32, () -> MusicLibrary.clearSearches("yt"), null));
            }

            rows.add(
                note(
                    "Search for songs, albums, artists or playlists. Songs keep playing while you use the rest of your phone."
                        + (WebView.available() ? "" : " (Playing in game isn't available on this computer.)")
                )
            );
        } else {
            if (!Music.resultsTitle.isEmpty()) {
                rows.add(head(Music.resultsTitle.toUpperCase(Locale.ROOT)));
            }

            this.songRows(rows, Music.results, null);

            for (Music.Entry e : Music.entries) {
                rows.add(row(e.title(), e.sub(), e.thumb(), !e.kind().equals("artist"), false, () -> {
                    this.scroll = 0;
                    Music.open(e);
                }, null));
            }
        }
    }

    private void songRows(List<Row> rows, List<Music.Track> list, MusicLibrary.Playlist inList) {
        List<Music.Track> copy = List.copyOf(list);
        Music.Track cur = Music.current();

        for (int i = 0; i < copy.size(); i++) {
            Music.Track t = copy.get(i);
            int idx = i;
            boolean playing = cur != null && cur.id().equals(t.id());
            rows.add(row(t.title(), t.artist(), t.thumb(), true, playing, () -> this.playTracks(copy, idx), () -> this.songMenu(copy, idx, inList)));
        }
    }

    private void songMenu(List<Music.Track> list, int idx, MusicLibrary.Playlist inList) {
        Music.Track t = list.get(idx);
        MusicLibrary.Item it = MusicLibrary.Item.of(t);
        boolean liked = MusicLibrary.isLiked("yt", t.id());
        List<PhoneUiBase.PopItem> items = new ArrayList<>();
        items.add(new PhoneUiBase.PopItem("Play", -1, () -> this.playTracks(list, idx)));
        items.add(new PhoneUiBase.PopItem("Play next", -1, () -> this.queueAction(() -> Music.playNext(t), "Playing next")));
        items.add(new PhoneUiBase.PopItem("Add to queue", -1, () -> this.queueAction(() -> Music.addToQueue(List.of(t)), "Added to the queue")));
        items.add(new PhoneUiBase.PopItem(liked ? "Liked (tap to undo)" : "Like", liked ? 0xFFFF2D55 : -1, () -> this.toggleLike(it)));
        items.add(new PhoneUiBase.PopItem("Save to playlist...", -1, () -> this.addToPlaylistMenu(it)));
        if (inList != null) {
            int at = inList.items.indexOf(it);
            int pos = at >= 0 ? at : idx;
            if (pos > 0) {
                items.add(new PhoneUiBase.PopItem("Move up", -1, () -> MusicLibrary.move(inList, pos, -1)));
            }

            if (pos < inList.items.size() - 1) {
                items.add(new PhoneUiBase.PopItem("Move down", -1, () -> MusicLibrary.move(inList, pos, 1)));
            }

            items.add(new PhoneUiBase.PopItem("Remove from " + this.label(inList.name), 0xFFFF3B30, () -> MusicLibrary.remove(inList, pos)));
        }

        if (Google.canBrowse() && !t.artist().isEmpty()) {
            items.add(new PhoneUiBase.PopItem(this.label("Find " + t.artist()), -1, () -> {
                this.closeLocal();
                this.ytLibrary = false;
                this.musicSearchField.set(t.artist());
                this.scroll = 0;
                Music.search(t.artist(), Music.Filter.ARTISTS);
            }));
        }

        items.add(new PhoneUiBase.PopItem("Share in a message", 0xFF2F7CF6, () -> this.shareSong(t)));
        this.openPopup(t.title(), items);
    }

    private void queueAction(Runnable r, String done) {
        if (!WebView.available()) {
            this.toast("Playing in game isn't available on this computer");
        } else {
            boolean wasPlaying = !Music.queue.isEmpty();
            r.run();
            this.toast(wasPlaying ? done : "Playing");
        }
    }

    private void drawYouTubePage(Gfx g, int y, int bottom) {
        Music.Page p = Music.page;
        Music.Entry e = p.entry;
        boolean artist = e.kind().equals("artist");
        List<Music.Track> tracks = List.copyOf(p.tracks);
        boolean any = !tracks.isEmpty();

        String sub = switch (e.kind()) {
            case "artist" -> "Artist";
            case "album" -> e.sub();
            case "mine" -> "Your YouTube playlist";
            case "ytliked" -> "Liked on YouTube (music only)";
            default -> e.sub();
        };
        if (any && !artist) {
            sub = (sub != null && !sub.isEmpty() ? sub + " · " : "") + tracks.size() + (p.more() ? "+" : "") + " songs";
        }

        y = this.pageTop(
            g, y, e.title(), sub, e.thumb(), !artist, artist ? Icons.PERSON : Icons.MUSIC, 0xFFFF0033, any ? () -> this.playTracks(tracks, 0) : null, any ? () -> {
                if (WebView.available()) {
                    Music.shufflePlay(tracks);
                } else {
                    this.playTracks(tracks, 0);
                }
            } : null, any ? () -> this.queueAction(() -> Music.addToQueue(tracks), "Added " + tracks.size() + " songs to the queue") : null, null
        );
        if (artist) {
            y = this.chips(g, y, new String[]{"Songs", "Albums & playlists"}, this.artistTab, 0xFFFF0033, i -> this.artistTab = i);
        }

        List<Row> rows = new ArrayList<>();
        if (artist && this.artistTab == 1) {
            for (Music.Entry en : p.lists) {
                rows.add(row(en.title(), en.sub(), en.thumb(), true, false, () -> {
                    this.scroll = 0;
                    Music.open(en);
                }, null));
            }

            if (p.lists.isEmpty()) {
                rows.add(note(p.loading ? "Loading..." : "No albums or playlists from this artist"));
            }
        } else {
            this.songRows(rows, tracks, null);
            if (p.loading) {
                rows.add(note("Loading..."));
            } else if (!p.error.isEmpty()) {
                rows.add(note(p.error));
            }
        }

        this.drawRows(g, rows, y, bottom, !p.more() || p.loading || artist && this.artistTab != 0 ? null : Music::loadMore);
    }

    void searchMusic() {
        String q = this.musicSearchField.get().strip();
        if (!q.isEmpty()) {
            this.focused = null;
            this.scroll = 0;
            this.artistTab = 0;
            this.ytLibrary = false;
            this.closeLocal();
            Music.search(q);
        }
    }

    private void playTracks(List<Music.Track> list, int idx) {
        if (System.currentTimeMillis() - this.lastSongTap >= 350L) {
            this.lastSongTap = System.currentTimeMillis();
            if (!WebView.available()) {
                Compat.openUrl("https://music.youtube.com/watch?v=" + list.get(idx).id());
                this.toast("Opened in your browser (the phone's player doesn't run on this computer)");
            } else {
                Music.playYouTube(list, idx);
            }
        }
    }

    private void libraryRows(List<Row> rows, String kind) {
        int color = kindColor(kind);
        rows.add(head("ON THIS PHONE"));
        if (!kind.equals("sc")) {
            int n = MusicLibrary.liked(kind).size();
            rows.add(iconRow(kind.equals("sp") ? "Saved songs" : "Liked songs", n + (n == 1 ? " song" : " songs"), Icons.HEART, 0xFFFF2D55, () -> {
                this.scroll = 0;
                this.openLikedKind = kind;
            }, null));
        }

        for (MusicLibrary.Playlist p : MusicLibrary.playlists(kind)) {
            String thumb = !p.items.isEmpty() && kind.equals("yt") ? p.items.get(0).thumb() : null;
            Runnable open = () -> {
                this.scroll = 0;
                this.openLocal = p;
            };
            rows.add(
                new Row(
                    0,
                    p.name,
                    p.items.size() + (p.items.size() == 1 ? " song" : " songs"),
                    thumb,
                    thumb != null,
                    Icons.MUSIC,
                    color,
                    false,
                    open,
                    () -> this.localPlaylistMenu(p),
                    null
                )
            );
        }

        rows.add(iconRow("New playlist", null, Icons.PLUS, 0xFF2A2A32, () -> this.startNaming(kind, null, false), null));
        if (kind.equals("yt")) {
            if (Google.signedIn()) {
                rows.add(head("YOUR YOUTUBE"));
                rows.add(iconRow("Liked on YouTube", "Music you liked on YouTube", Icons.THUMB_UP, 0xFFFF0033, () -> {
                    this.scroll = 0;
                    Music.liked();
                }, null));
                List<YouTube.Playlist> pls = YouTube.playlists();
                if (pls == null) {
                    rows.add(note("Loading your playlists..."));
                } else {
                    if (!YouTube.playlistsError.isEmpty()) {
                        rows.add(note(YouTube.playlistsError));
                    }

                    for (YouTube.Playlist pl : pls) {
                        rows.add(row(pl.title(), pl.count() + " videos", pl.thumb(), true, false, () -> {
                            this.scroll = 0;
                            Music.open(new Music.Entry("mine", pl.id(), pl.title(), "", pl.thumb()));
                        }, null));
                    }
                }

                rows.add(iconRow("New YouTube playlist", null, Icons.PLUS, 0xFF2A2A32, () -> this.startNaming("yt", null, true), null));
            } else if (Google.anySignInOffered()) {
                rows.add(head("YOUR YOUTUBE"));
                rows.add(iconRow("Connect Google", "To see your YouTube playlists and likes", Icons.PERSON, 0xFF2A2A32, this::openAccounts, null));
            }
        }
    }

    private void localPlaylistMenu(MusicLibrary.Playlist p) {
        List<PhoneUiBase.PopItem> items = new ArrayList<>();
        if (!p.items.isEmpty()) {
            items.add(new PhoneUiBase.PopItem("Play", -1, () -> this.playLocal(p.items, 0, false)));
            items.add(new PhoneUiBase.PopItem("Shuffle", -1, () -> this.playLocal(p.items, 0, true)));
        }

        items.add(new PhoneUiBase.PopItem("Rename", -1, () -> this.startRenaming(p)));
        items.add(
            new PhoneUiBase.PopItem(
                "Delete playlist", 0xFFFF3B30, () -> this.openPopup("Delete " + p.name + "?", List.of(new PhoneUiBase.PopItem("Delete", 0xFFFF3B30, () -> {
                    MusicLibrary.delete(p);
                    if (this.openLocal == p) {
                        this.openLocal = null;
                    }

                    this.toast("Deleted " + p.name);
                }), new PhoneUiBase.PopItem("Keep it", -1, () -> {})))
            )
        );
        this.openPopup(p.name, items);
    }

    private void playLocal(List<MusicLibrary.Item> list, int from, boolean shuffle) {
        if (!list.isEmpty()) {
            List<MusicLibrary.Item> l = new ArrayList<>(list);
            if (shuffle) {
                Collections.shuffle(l);
                from = 0;
            }

            String kind = l.get(0).kind();
            switch (kind) {
                case "sc":
                    List<String> urls = new ArrayList<>();

                    for (MusicLibrary.Item i : l) {
                        urls.add(i.id());
                    }

                    if (!WebView.available()) {
                        Compat.openUrl(urls.get(from));
                        this.toast("Opened in your browser (the phone's player doesn't run on this computer)");
                    } else {
                        Music.playSoundCloudList(urls, from);
                    }
                    break;
                case "sp":
                    List<String> uris = new ArrayList<>();

                    for (int i = from; i < l.size(); i++) {
                        uris.add(l.get(i).id());
                    }

                    Spotify.playUris(uris);
                    break;
                default:
                    List<Music.Track> tracks = new ArrayList<>();

                    for (MusicLibrary.Item i : l) {
                        tracks.add(i.track());
                    }

                    this.playTracks(tracks, from);
            }
        }
    }

    private void drawLocalPage(Gfx g, int y, int bottom, String kind) {
        MusicLibrary.Playlist p = this.openLocal;
        List<MusicLibrary.Item> items = p != null ? List.copyOf(p.items) : MusicLibrary.liked(kind);
        boolean any = !items.isEmpty();
        String title = p != null ? p.name : (kind.equals("sp") ? "Saved songs" : (kind.equals("sc") ? "Favourites" : "Liked songs"));
        String sub = items.size() + (items.size() == 1 ? " song" : " songs") + " · on this phone";
        Runnable queue = null;
        if (any && kind.equals("yt")) {
            queue = () -> {
                List<Music.Track> ts = new ArrayList<>();

                for (MusicLibrary.Item ix : items) {
                    ts.add(ix.track());
                }

                this.queueAction(() -> Music.addToQueue(ts), "Added " + ts.size() + " songs to the queue");
            };
        }

        y = this.pageTop(
            g,
            y,
            title,
            sub,
            null,
            false,
            p != null ? Icons.MUSIC : Icons.HEART,
            p != null ? kindColor(kind) : 0xFFFF2D55,
            any ? () -> this.playLocal(items, 0, false) : null,
            any ? () -> this.playLocal(items, 0, true) : null,
            queue,
            p != null ? () -> this.localPlaylistMenu(p) : null
        );
        List<Row> rows = new ArrayList<>();
        if (!any) {
            rows.add(
                note(
                    p != null
                        ? "Nothing in here yet. Add songs from their menu (the dots on the right, or right-click), with Save to playlist."
                        : "Nothing liked yet. Like songs from their menu (the dots on the right, or right-click)."
                )
            );
        }

        if (kind.equals("yt")) {
            List<Music.Track> ts = new ArrayList<>();

            for (MusicLibrary.Item i : items) {
                ts.add(i.track());
            }

            this.songRows(rows, ts, p);
        } else {
            for (int i = 0; i < items.size(); i++) {
                MusicLibrary.Item it = items.get(i);
                int idx = i;
                if (kind.equals("sc")) {
                    Music.ScInfo info = Music.soundCloudInfo(it.id());
                    String t = info != null && !info.title().isEmpty() ? info.title() : it.title();
                    String a = info != null && !info.author().isEmpty() ? info.author() : it.artist();
                    String th = info != null ? info.thumb() : it.thumb();
                    rows.add(row(t, a, th, false, this.playingSc(it.id()), () -> this.playLocal(items, idx, false), () -> this.soundCloudMenu(it.id(), p, idx)));
                } else {
                    rows.add(
                        row(
                            it.title(),
                            it.artist(),
                            it.thumb(),
                            false,
                            false,
                            () -> this.playLocal(items, idx, false),
                            () -> this.spotifyMenu(new Spotify.Item("track", it.id(), it.title(), it.artist(), it.thumb()), null, p, idx)
                        )
                    );
                }
            }
        }

        this.drawRows(g, rows, y, bottom, null);
    }

    private void closeLocal() {
        this.openLocal = null;
        this.openLikedKind = null;
    }

    private static int kindColor(String kind) {
        return kind.equals("sc") ? 0xFFFF5500 : (kind.equals("sp") ? 0xFF1DB954 : 0xFFFF0033);
    }

    private void drawSoundCloud(Gfx g, int y0, int bottom) {
        if (this.namingKind != null && this.namingKind.equals("sc")) {
            this.drawPlaylistNamer(g, y0, 0xFFFF5500);
        } else {
            this.field(g, this.soundCloudField, this.sx + 5, y0, this.sw - 12 - 50, 13, "Link, name or search");
            this.button(g, this.sx + this.sw - 55, y0, 24, 13, "Play", 0xFFFF5500, -1, this::playSoundCloud);
            this.button(g, this.sx + this.sw - 29, y0, 24, 13, "Find", 0xFF2A2A32, -1, this::findOnSoundCloud);
        }

        int y = y0 + 17;
        if (Music.playingInBrowser() == Music.Source.SOUNDCLOUD) {
            int pw = this.sw - 8;
            int ph = Math.min(pw * 9 / 16, (bottom - y) / 2);
            WebView.draw(g, this.sx + 4, y, pw, ph);
            int px = this.sx + 4;
            int py = y;
            this.hit(px, py, px + pw, py + ph, () -> WebView.click(px, py, pw, ph, this.clickX, this.clickY));
            y += ph + 4;
        }

        if (this.openLocal == null && this.openLikedKind == null) {
            y = this.chips(g, y, SC_CHIPS, this.scView, 0xFFFF5500, ix -> this.scView = ix);
            List<Row> rows = new ArrayList<>();
            switch (this.scView) {
                case 1:
                    List<MusicLibrary.Item> favs = MusicLibrary.liked("sc");
                    if (favs.isEmpty()) {
                        rows.add(note("No favourites yet: open a song's menu (the dots, or right-click) and pick Favourite."));
                    } else {
                        for (int i = 0; i < favs.size(); i++) {
                            rows.add(this.scRow(favs.get(i).id(), favs.get(i), null, i, favs));
                        }
                    }
                    break;
                case 2:
                    this.libraryRows(rows, "sc");
                    rows.add(note("SoundCloud plays one page at a time: a playlist here plays its songs one after another."));
                    break;
                default:
                    if (Config.musicRecentSc.isEmpty()) {
                        rows.add(
                            note(
                                "Paste a SoundCloud link (a song, playlist or profile) and tap Play, or type a profile name to play its likes. Find opens SoundCloud's search in the phone's browser (SoundCloud has no search for apps like this one)."
                                    + (WebView.available() ? "" : " Playing in game isn't available on this computer.")
                            )
                        );
                    }

                    List<String> recent = List.copyOf(Config.musicRecentSc);

                    for (int i = 0; i < recent.size(); i++) {
                        rows.add(this.scRow(recent.get(i), null, null, i, null));
                    }
            }

            this.drawRows(g, rows, y, bottom, null);
        } else {
            this.drawLocalPage(g, y, bottom, "sc");
        }
    }

    private boolean playingSc(String url) {
        return Music.playingInBrowser() == Music.Source.SOUNDCLOUD && WebView.current().substring(3).equals(url);
    }

    private Row scRow(String url, MusicLibrary.Item saved, MusicLibrary.Playlist in, int idx, List<MusicLibrary.Item> list) {
        Music.ScInfo info = Music.soundCloudInfo(url);
        String path = url.replaceFirst("^https://soundcloud.com/", "");
        String title = info != null && !info.title().isEmpty() ? info.title() : (saved != null ? saved.title() : path);
        String sub = info != null && !info.author().isEmpty()
            ? info.author() + (info.title().isEmpty() ? "" : " · " + path)
            : (saved != null ? saved.artist() : "SoundCloud");
        Runnable play = list != null ? () -> this.playLocal(list, idx, false) : () -> this.playSoundCloudUrl(url);
        return row(
            title,
            sub,
            info != null ? info.thumb() : (saved != null ? saved.thumb() : null),
            false,
            this.playingSc(url),
            play,
            () -> this.soundCloudMenu(url, in, idx)
        );
    }

    private void playSoundCloudUrl(String url) {
        if (!WebView.available()) {
            Compat.openUrl(url);
            this.toast("Opened in your browser (the phone's player doesn't run on this computer)");
        } else {
            Music.playSoundCloud(url);
        }
    }

    private MusicLibrary.Item scItem(String url) {
        Music.ScInfo info = Music.soundCloudInfo(url);
        String path = url.replaceFirst("^https://soundcloud.com/", "");
        return new MusicLibrary.Item(
            "sc",
            url,
            info != null && !info.title().isEmpty() ? info.title() : path,
            info != null ? info.author() : "SoundCloud",
            info != null ? info.thumb() : ""
        );
    }

    private void soundCloudMenu(String url, MusicLibrary.Playlist in, int idx) {
        MusicLibrary.Item it = this.scItem(url);
        boolean fav = MusicLibrary.isLiked("sc", url);
        List<PhoneUiBase.PopItem> items = new ArrayList<>();
        items.add(new PhoneUiBase.PopItem("Play", -1, () -> this.playSoundCloudUrl(url)));
        items.add(
            new PhoneUiBase.PopItem(
                fav ? "Favourite (tap to undo)" : "Favourite",
                fav ? 0xFFFF5500 : -1,
                () -> this.toast(MusicLibrary.toggleLike(it) ? "Added to Favourites" : "Taken out of Favourites")
            )
        );
        items.add(new PhoneUiBase.PopItem("Save to playlist...", -1, () -> this.addToPlaylistMenu(it)));
        String profile = Music.soundCloudProfile(url);
        if (profile != null) {
            String name = profile.substring(23);
            if (!url.equals(profile)) {
                items.add(new PhoneUiBase.PopItem(this.label("Play " + name + "'s tracks"), -1, () -> this.playSoundCloudUrl(profile)));
            }

            if (!url.equals(profile + "/likes")) {
                items.add(new PhoneUiBase.PopItem(this.label("Play " + name + "'s likes"), -1, () -> this.playSoundCloudUrl(profile + "/likes")));
            }
        }

        items.add(new PhoneUiBase.PopItem("Open in Safari", -1, () -> this.openInPhoneBrowser(url)));
        if (in != null) {
            if (idx > 0) {
                items.add(new PhoneUiBase.PopItem("Move up", -1, () -> MusicLibrary.move(in, idx, -1)));
            }

            if (idx < in.items.size() - 1) {
                items.add(new PhoneUiBase.PopItem("Move down", -1, () -> MusicLibrary.move(in, idx, 1)));
            }

            items.add(new PhoneUiBase.PopItem("Remove from " + this.label(in.name), 0xFFFF3B30, () -> MusicLibrary.remove(in, idx)));
        } else if (Config.musicRecentSc.contains(url)) {
            items.add(new PhoneUiBase.PopItem("Remove from recent", 0xFFFF3B30, () -> {
                Config.musicRecentSc.remove(url);
                Config.save();
            }));
        }

        items.add(
            new PhoneUiBase.PopItem("Share in a message", 0xFF2F7CF6, () -> this.shareInMessage(Rich.shareText('c', url, it.title(), "SoundCloud"), it.title()))
        );
        this.openPopup(it.title(), items);
    }

    void playSoundCloud() {
        String typed = this.soundCloudField.get().strip();
        if (!typed.isEmpty()) {
            String url = Music.soundCloudUrl(typed);
            if (url == null) {
                if (!typed.contains("://") && !typed.contains(".")) {
                    this.findOnSoundCloud();
                } else {
                    this.toast("That isn't a SoundCloud link");
                }
            } else {
                this.focused = null;
                if (!WebView.available()) {
                    Compat.openUrl(url);
                    this.toast("Opened in your browser (the phone's player doesn't run on this computer)");
                } else {
                    this.soundCloudField.set("");
                    this.scView = 0;
                    this.closeLocal();
                    Music.playSoundCloud(url);
                }
            }
        }
    }

    void findOnSoundCloud() {
        String q = this.soundCloudField.get().strip();
        if (q.isEmpty()) {
            this.toast("Type what to look for first");
        } else {
            this.focused = null;
            this.openInPhoneBrowser(Music.soundCloudSearchUrl(q));
            this.toast("SoundCloud's search, in the browser: copy a link and paste it here to play it");
        }
    }

    private void drawSpotify(Gfx g, int y0, int bottom) {
        this.spotifyRows = true;

        try {
            this.drawSpotifyTab(g, y0, bottom);
        } finally {
            this.spotifyRows = false;
        }
    }

    private void drawSpotifyTab(Gfx g, int y0, int bottom) {
        int x = this.sx + 5;
        int w = this.sw - 10;
        int y = y0;
        y += this.spotifyLogo(g, x, y + 1, w - 44) + 5;
        if (!Spotify.offered()) {
            this.wrapNote(
                g,
                ThePhoneMod.relay.online() ? "Spotify isn't set up on this relay yet. Whoever runs it can add a Spotify app id." : ThePhoneMod.noService(),
                y0 + 20
            );
        } else if (!Spotify.signedIn()) {
            for (String l : this.wrap(
                "Spotify plays through your Spotify app (on this computer or your phone) and you control it from here. Pausing and skipping need Spotify Premium.",
                (int)(w / 0.62F)
            )) {
                g.textScaled(l, x, y, 0.62F, 0xFF9A9AA4);
                y += 7;
            }

            y += 4;
            this.accountLink(g, x, y, w, "Spotify");
        } else {
            this.button(g, x + w - 38, y0 + 1, 38, 11, "Account", 0xFF2C2C33, 0xFF9A9AA4, this::openAccounts);
            String dev = Spotify.device.isEmpty() ? "No Spotify app playing right now" : "Playing on " + Spotify.device;
            g.textScaled(this.ellipsize(dev, (int)(w / 0.6F)), x, y, 0.6F, 0xFF9A9AA4);
            y += 10;
            if (!Spotify.canEdit()) {
                for (String l : this.wrapMax("Sign in to Spotify again (Account) so Like and Add to playlist work.", (int)(w / 0.6F), 2)) {
                    g.textScaled(l, x, y, 0.6F, 0xFFFFD166);
                    y += 7;
                }

                y += 2;
            }

            if (!Spotify.error.isEmpty()) {
                for (String l : this.wrapMax(Spotify.error, (int)(w / 0.6F), 3)) {
                    g.textScaled(l, x, y, 0.6F, 0xFFFF8A80);
                    y += 7;
                }

                y += 2;
            }

            this.field(g, this.spotifySearchField, x, y, w - 24, 13, "Search Spotify");
            this.button(g, x + w - 22, y, 22, 13, "Go", 0xFF1DB954, -1, this::searchSpotify);
            y += 17;
            if (Spotify.page != null) {
                this.drawSpotifyPage(g, y, bottom);
            } else {
                y = this.chips(g, y, SP_CHIPS, this.spView, 0xFF1DB954, i -> {
                    this.spView = i;
                    if (i == 4) {
                        if (Spotify.playlists.isEmpty() && !Spotify.loadingPlaylists) {
                            Spotify.loadPlaylists();
                        }
                    } else if (Spotify.lastQuery.isEmpty() || i == Spotify.searchType && !Spotify.results.isEmpty()) {
                        Spotify.searchType = i;
                    } else {
                        Spotify.search(Spotify.lastQuery, i);
                    }
                });
                List<Row> rows = new ArrayList<>();
                if (this.spView == 4) {
                    rows.add(head("YOUR SPOTIFY"));
                    if (Spotify.loadingPlaylists) {
                        rows.add(note("Loading..."));
                    }

                    List<Spotify.Playlist> shownLists = List.copyOf(Spotify.playlists);
                    if (shownLists.size() > 20) {
                        shownLists = shownLists.subList(0, 20);
                    }

                    for (Spotify.Playlist p : shownLists) {
                        boolean liked = p.uri().equals("liked");
                        Spotify.Item it = liked
                            ? new Spotify.Item("liked", "liked", p.name(), "Your liked songs on Spotify", "")
                            : new Spotify.Item("playlist", p.uri(), p.name(), p.owner() + (p.tracks() >= 0 ? " · " + p.tracks() + " songs" : ""), p.image());
                        Runnable open = () -> {
                            this.scroll = 0;
                            Spotify.open(it);
                        };
                        Runnable menu = () -> this.openPopup(
                            p.name(), List.of(new PhoneUiBase.PopItem("Play", -1, () -> Spotify.play(p)), new PhoneUiBase.PopItem("Open", -1, open))
                        );
                        if (liked) {
                            rows.add(iconRow(p.name(), "Your liked songs on Spotify", Icons.MUSIC, 0xFF5038ED, open, menu));
                        } else {
                            rows.add(spotifyRow(it, false, open, menu));
                        }
                    }

                    if (!Spotify.loadingPlaylists) {
                        rows.add(spotifyLink("spotify:collection"));
                    }
                } else {
                    this.spotifyResultRows(rows);
                }

                this.drawRows(g, rows, y, bottom, null);
            }
        }
    }

    private void spotifyResultRows(List<Row> rows) {
        if (Spotify.searching) {
            rows.add(note("Loading..."));
        } else if (!Spotify.searchError.isEmpty()) {
            rows.add(note(Spotify.searchError));
        } else if (!Spotify.results.isEmpty()) {
            rows.add(head((SP_CHIPS[Spotify.searchType] + " for \"" + Spotify.lastQuery + "\"").toUpperCase(Locale.ROOT)));

            for (Spotify.Item it : List.copyOf(Spotify.results)) {
                boolean track = it.type().equals("track");
                Runnable tap = track ? () -> Spotify.playUris(List.of(it.uri())) : () -> {
                    this.scroll = 0;
                    Spotify.open(it);
                };
                rows.add(spotifyRow(it, false, tap, () -> this.spotifyMenu(it, null, null, -1)));
            }

            rows.add(spotifyLink(Spotify.results.isEmpty() ? "" : "spotify:search:" + Spotify.lastQuery));
        } else {
            List<String> recent = MusicLibrary.searches("sp");
            if (!recent.isEmpty()) {
                rows.add(head("RECENT SEARCHES"));

                for (String q : recent) {
                    rows.add(iconRow(q, null, Icons.ROTATE, 0xFF2A2A32, () -> {
                        this.spotifySearchField.set(q);
                        this.scroll = 0;
                        Spotify.search(q, this.spView);
                    }, null));
                }

                rows.add(iconRow("Clear recent searches", null, Icons.CLOSE, 0xFF2A2A32, () -> MusicLibrary.clearSearches("sp"), null));
            }

            rows.add(note("Search for songs, albums, artists or playlists; they play on your Spotify app. Library has your playlists."));
        }
    }

    private void spotifyMenu(Spotify.Item it, Spotify.Item context, MusicLibrary.Playlist in, int idx) {
        List<PhoneUiBase.PopItem> items = new ArrayList<>();
        boolean track = it.type().equals("track");
        if (track) {
            items.add(new PhoneUiBase.PopItem("Play", -1, () -> Spotify.playUris(List.of(it.uri()))));
            items.add(
                new PhoneUiBase.PopItem(
                    "Add to Spotify's queue", -1, () -> Spotify.addToQueue(it.uri(), why -> this.toast(why == null ? "Added to the queue" : why))
                )
            );
            boolean liked = Spotify.liked(it.uri());
            items.add(
                new PhoneUiBase.PopItem(
                    liked ? "Remove from Liked Songs" : "Add to Liked Songs",
                    liked ? 0xFF1DB954 : -1,
                    () -> Spotify.setLiked(
                        it.uri(), !liked, why -> this.toast(why == null ? (liked ? "Removed from Liked Songs" : "Added to Liked Songs") : why)
                    )
                )
            );
            items.add(new PhoneUiBase.PopItem("Add to a Spotify playlist...", -1, () -> this.spotifyPlaylistMenu(it)));
            items.add(new PhoneUiBase.PopItem(Spotify.hasApp() ? "Open Spotify" : "Get Spotify Free", -1, () -> Spotify.openInSpotify(it.uri())));
        } else {
            items.add(new PhoneUiBase.PopItem("Play", -1, () -> Spotify.playContext(it)));
            items.add(new PhoneUiBase.PopItem("Open", -1, () -> {
                this.scroll = 0;
                Spotify.open(it);
            }));
            items.add(new PhoneUiBase.PopItem(Spotify.hasApp() ? "Open Spotify" : "Get Spotify Free", -1, () -> Spotify.openInSpotify(it.uri())));
        }

        this.openPopup(it.name(), items);
    }

    private void spotifyPlaylistMenu(Spotify.Item it) {
        List<PhoneUiBase.PopItem> items = new ArrayList<>();
        if (Spotify.playlists.isEmpty() && !Spotify.loadingPlaylists) {
            Spotify.loadPlaylists();
        }

        int shown = 0;

        for (Spotify.Playlist p : Spotify.editablePlaylists()) {
            if (shown++ >= 8) {
                break;
            }

            items.add(
                new PhoneUiBase.PopItem(
                    p.name(), -1, () -> Spotify.addToPlaylist(p, it.uri(), why -> this.toast(why == null ? "Added to " + p.name() + " on Spotify" : why))
                )
            );
        }

        if (items.isEmpty()) {
            items.add(
                new PhoneUiBase.PopItem(
                    Spotify.loadingPlaylists ? "Loading your playlists..." : "You have no playlists of your own on Spotify", 0xFF5E5E68, () -> {}
                )
            );
        }

        this.openPopup("Add to a Spotify playlist", items);
    }

    private void drawSpotifyPage(Gfx g, int y, int bottom) {
        Spotify.Page p = Spotify.page;
        Spotify.Item it = p.item;
        boolean artist = it.type().equals("artist");
        List<Spotify.Item> tracks = List.copyOf(p.tracks);
        boolean any = !tracks.isEmpty();
        String sub = it.sub() + (any && !artist ? " · " + tracks.size() + (p.more() ? "+" : "") + " songs" : "");
        boolean liked = it.type().equals("liked");
        y = this.pageTop(
            g, y, it.name(), sub, liked ? null : it.image(), false, liked ? Icons.MUSIC : Icons.PERSON, 0xFF1DB954, () -> Spotify.playContext(it), () -> {
                Spotify.setShuffle(true);
                Spotify.playContext(it);
            }, null, null
        );
        if (artist) {
            y = this.chips(g, y, new String[]{"Top songs", "Albums"}, this.artistTab, 0xFF1DB954, ix -> this.artistTab = ix);
        }

        List<Row> rows = new ArrayList<>();
        if (artist && this.artistTab == 1) {
            for (Spotify.Item a : p.albums) {
                rows.add(spotifyRow(a, false, () -> {
                    this.scroll = 0;
                    Spotify.open(a);
                }, () -> this.spotifyMenu(a, null, null, -1)));
            }

            if (p.albums.isEmpty()) {
                rows.add(note(p.loading ? "Loading..." : "No albums to show"));
            }
        } else {
            Spotify.Item ctx = !artist && !liked ? it : null;

            for (int i = 0; i < tracks.size(); i++) {
                Spotify.Item t = tracks.get(i);
                int idx = i;
                boolean on = Spotify.nowTitle != null && Spotify.nowTitle.equals(t.name());
                rows.add(spotifyRow(t, on, () -> Spotify.playTrack(tracks, idx, ctx), () -> this.spotifyMenu(t, ctx, null, -1)));
            }

            if (p.loading) {
                rows.add(note("Loading..."));
            } else if (!p.error.isEmpty()) {
                rows.add(note(p.error));
            }
        }

        if (!p.loading && !p.more()) {
            rows.add(spotifyLink(it.type().equals("liked") ? "spotify:collection" : it.uri()));
        }

        this.drawRows(g, rows, y, bottom, !p.more() || p.loading || artist && this.artistTab != 0 ? null : Spotify::loadMore);
    }

    private void drawSpotifyNow(Gfx g, int top) {
        int bottom = this.sy + this.sh - 10;
        g.fill(this.sx, top, this.sx + this.sw, bottom, 0xFF191414);
        int x = this.sx + 5;
        int w = this.sw - 10;
        int y = top + 4;
        y += this.spotifyLogo(g, x, y, w) + 5;
        int art = Math.min(w - 20, bottom - y - 110);
        if (art >= 30 && !Spotify.nowImage.isEmpty()) {
            this.spotifyThumb(g, Spotify.nowImage, this.sx + (this.sw - art) / 2, y, art, art);
            y += art + 5;
        }

        String title = Spotify.nowTitle == null ? "" : Spotify.nowTitle;
        int likeSize = 10;
        int textW = w - likeSize - 4;
        int tx = x;
        if (Spotify.nowExplicit) {
            this.explicitBadge(g, tx, y + 1);
            tx += 9;
            textW -= 9;
        }

        this.fitText(g, "§l" + title, tx, y, textW, -1);
        if (Spotify.nowUri.startsWith("spotify:track:")) {
            this.spotifyLikeButton(g, x + w - likeSize, y, likeSize, Spotify.nowUri);
        }

        g.textScaled(this.ellipsize(Spotify.nowArtist == null ? "" : Spotify.nowArtist, (int)(w / 0.62F)), x, y + 10, 0.62F, 0xFF9A9AA4);
        y += 20;
        double time = Spotify.positionMs() / 1000.0;
        double length = Spotify.durationMs / 1000.0;
        boolean canSeek = Spotify.allowed("seeking");
        roundRect(g, x, y, w, 4, 2, 0xFF3A3434);
        if (length > 0.0) {
            int fill = (int)Math.round(w * Math.min(1.0, time / length));
            roundRect(g, x, y, Math.max(4, fill), 4, 2, canSeek ? 0xFF1DB954 : 0xFFB3B3B3);
            if (canSeek) {
                circle(g, x + fill, y + 2, 3, -1);
                double len = length;
                this.hit(x, y - 4, x + w, y + 8, () -> Spotify.seek(Math.round(Math.max(0.0, Math.min(1.0, (this.clickX - x) / w)) * len * 1000.0)));
            }
        }

        g.textScaled(clock(time), x, y + 7, 0.55F, 0xFF9A9AA4);
        String end = length > 0.0 ? clock(length) : "--:--";
        g.textScaled(end, x + w - this.font().width(end) * 0.55F, y + 7, 0.55F, 0xFF9A9AA4);
        y += 22;
        int cx = this.sx + this.sw / 2;
        int edge = Math.min(50, this.sw / 2 - 9);
        int mid = Math.min(34, edge - 15);
        boolean paused = !Spotify.nowPlaying;
        boolean episode = Spotify.nowUri.startsWith("spotify:episode:");
        this.spotifyControl(g, cx - edge, y, 6, Icons.ROTATE, Spotify.shuffle ? 0xFF1DB954 : 0xFF2A2A32, Spotify.allowed("toggling_shuffle"), () -> {
            boolean on = !Spotify.shuffle;
            Spotify.setShuffle(on);
            this.toast(on ? "Shuffle on" : "Shuffle off");
        });
        this.centeredScaled(g, "shuffle", cx - edge, y + 8, 0.45F, Spotify.shuffle ? -1 : 0xFF5E5E68);
        if (canSeek || episode) {
            double now = time;
            double len = length;
            int jump = episode ? 15 : 10;
            this.spotifyControl(g, cx - mid, y, 5, Icons.BACK, 0xFF2A2A32, canSeek, () -> Spotify.seek(Math.round(Math.max(0.0, now - jump) * 1000.0)));
            this.spotifyControl(
                g,
                cx + mid,
                y,
                5,
                Icons.SEND,
                0xFF2A2A32,
                canSeek,
                () -> Spotify.seek(Math.round((len > 0.0 ? Math.min(len - 1.0, now + jump) : now + jump) * 1000.0))
            );
        }

        this.spotifyControl(g, cx - 18, y, 6, Icons.PREV, 0xFF2A2A32, Spotify.allowed("skipping_prev"), () -> Music.skip(-1));
        this.spotifyControl(g, cx, y, 8, paused ? Icons.PLAY : Icons.PAUSE, 0xFF1DB954, Spotify.allowed(paused ? "resuming" : "pausing"), Music::togglePause);
        this.spotifyControl(g, cx + 18, y, 6, Icons.NEXT, 0xFF2A2A32, Spotify.allowed("skipping_next"), () -> Music.skip(1));
        String[] names = new String[]{"repeat off", "repeat all", "repeat one"};
        this.spotifyControl(
            g,
            cx + edge,
            y,
            6,
            Icons.ROTATE,
            Spotify.repeat != 0 ? 0xFF1DB954 : 0xFF2A2A32,
            Spotify.allowed(Spotify.repeat == 1 ? "toggling_repeat_track" : "toggling_repeat_context"),
            () -> {
                int next = (Spotify.repeat + 1) % 3;
                Spotify.setRepeat(next);
                this.toast(next == 0 ? "Repeat off" : (next == 1 ? "Repeating the list" : "Repeating this song"));
            }
        );
        this.centeredScaled(g, names[Spotify.repeat], cx + edge, y + 8, 0.45F, Spotify.repeat != 0 ? -1 : 0xFF5E5E68);
        y += 18;
        float vol = Spotify.volume < 0 ? 0.5F : Spotify.volume / 100.0F;
        this.roundButton(g, x + 5, y + 2, 4, Icons.MINUS, 0xFF2A2A32, -1, () -> Music.changeVolume(-0.1F));
        this.roundButton(g, x + w - 5, y + 2, 4, Icons.PLUS, 0xFF2A2A32, -1, () -> Music.changeVolume(0.1F));
        int vx = x + 13;
        int vw = w - 26;
        roundRect(g, vx, y + 1, vw, 3, 1, 0xFF3A3434);
        roundRect(g, vx, y + 1, Math.max(3, Math.round(vw * vol)), 3, 1, 0xFFDDDDE2);
        this.hit(
            vx - 2, y - 4, vx + vw + 2, y + 8, () -> Spotify.changeVolumeTo(Math.round((float)Math.max(0.0, Math.min(1.0, (this.clickX - vx) / vw)) * 100.0F))
        );
        y += 12;
        String label = Spotify.hasApp() ? "PLAY ON SPOTIFY" : "GET SPOTIFY FREE";
        int bw = Math.min(w, Math.round(this.font().width(label) * 0.6F) + 26);
        int bx = this.sx + (this.sw - bw) / 2;
        if (y + 14 <= bottom) {
            roundRect(g, bx, y, bw, 13, 6, 0xFF1DB954);
            this.spotifyIconBlack(g, bx + 5, y + 2, 9);
            g.textScaled(label, bx + 17, y + 3.5F, 0.6F, 0xFF000000);
            this.hit(bx, y, bx + bw, y + 13, () -> Spotify.openInSpotify(Spotify.nowUri));
        }
    }

    void searchSpotify() {
        String q = this.spotifySearchField.get().strip();
        if (!q.isEmpty()) {
            this.focused = null;
            this.scroll = 0;
            this.closeLocal();
            if (this.spView == 4) {
                this.spView = 0;
            }

            Spotify.search(q, this.spView);
        }
    }

    private void drawNowPlaying(Gfx g, String now, int y, int h) {
        g.fill(this.sx, y, this.sx + this.sw, y + h, 0xFF17171C);
        g.fill(this.sx, y, this.sx + this.sw, y + 1, 0xFF2A2A32);
        Music.Source src = Music.playingInBrowser();
        int color = src == Music.Source.YOUTUBE ? 0xFFFF0033 : (src == Music.Source.SOUNDCLOUD ? 0xFFFF5500 : 0xFF1DB954);
        int textX = this.sx + 10;
        if (src == null) {
            int is = Math.min(10, this.spotifyIconSize());
            this.spotifyIcon(g, this.sx + 4, y + 2, is);
            textX = this.sx + 6 + is;
        } else {
            g.fill(this.sx + 5, y + 4, this.sx + 7, y + 11, color);
        }

        g.textScaled(this.ellipsize(now, (int)((this.sx + this.sw - 14 - textX) / 0.62F)), textX, y + 5, 0.62F, -1);
        this.hit(this.sx, y, this.sx + this.sw - 14, y + 12, () -> this.go(PhoneUiBase.App.MUSIC_NOW));
        int cy = y + 20;
        int cx = this.sx + this.sw / 2;
        boolean paused = src != null ? WebView.paused() : !Spotify.nowPlaying;
        boolean sp = src == null;
        this.spotifyControl(g, cx - 22, cy, 6, Icons.PREV, 0xFF2A2A32, !sp || Spotify.allowed("skipping_prev"), () -> Music.skip(-1));
        this.spotifyControl(
            g, cx, cy, 7, paused ? Icons.PLAY : Icons.PAUSE, color, !sp || Spotify.allowed(paused ? "resuming" : "pausing"), () -> Music.togglePause()
        );
        this.spotifyControl(g, cx + 22, cy, 6, Icons.NEXT, 0xFF2A2A32, !sp || Spotify.allowed("skipping_next"), () -> Music.skip(1));
        this.roundButton(g, this.sx + 11, cy, 5, Icons.MINUS, 0xFF2A2A32, -1, () -> this.toast("Volume " + Math.round(Music.changeVolume(-0.1F) * 100.0F) + "%"));
        this.roundButton(
            g, this.sx + this.sw - 11, cy, 5, Icons.PLUS, 0xFF2A2A32, -1, () -> this.toast("Volume " + Math.round(Music.changeVolume(0.1F) * 100.0F) + "%")
        );
        if (src != null) {
            g.textScaled("×", this.sx + this.sw - 9, y + 3, 0.8F, 0xFF9A9AA4);
            this.hit(this.sx + this.sw - 13, y, this.sx + this.sw, y + 11, Music::stop);
        }
    }

    private void spotifyControl(Gfx g, int x, int y, int r, String[] icon, int color, boolean ok, Runnable act) {
        if (ok) {
            this.roundButton(g, x, y, r, icon, color, -1, act);
        } else {
            this.roundButton(g, x, y, r, icon, 0xFF242428, 0xFF55555C, () -> this.toast("Spotify doesn't allow that right now"));
        }
    }

    void drawMusicNow(Gfx g) {
        int top = this.header(g, "Now playing", true);
        int bottom = this.sy + this.sh - 10;
        Music.Source src = Music.playingInBrowser();
        if (src != null) {
            this.iconButton(g, Icons.SEND, this.sx + this.sw - 10, this.sy + 22, 10, 0xFF2F7CF6, () -> {
                Music.Track cur = Music.current();
                if (cur != null) {
                    this.shareSong(cur);
                } else if (Music.playingInBrowser() == Music.Source.SOUNDCLOUD) {
                    String url = WebView.current().substring(3);
                    this.shareInMessage(Rich.shareText('c', url, url.replaceFirst("^https://soundcloud.com/", ""), "SoundCloud"), "SoundCloud");
                }
            });
        }

        Music.Track liking = Music.current();
        if (liking != null) {
            boolean liked = MusicLibrary.isLiked("yt", liking.id());
            this.iconButton(
                g, Icons.HEART, this.sx + this.sw - 24, this.sy + 22, 9, liked ? 0xFFFF2D55 : 0xFF5E5E68, () -> this.toggleLike(MusicLibrary.Item.of(liking))
            );
        }

        boolean spotify = src == null && Spotify.active();
        if (src == null && !spotify) {
            this.centeredScaled(g, "Nothing is playing", this.sx + this.sw / 2, top + 40, 0.8F, 0xFF9A9AA4);
        } else {
            int color = src == Music.Source.YOUTUBE ? 0xFFFF0033 : (src == Music.Source.SOUNDCLOUD ? 0xFFFF5500 : 0xFF1DB954);
            int x = this.sx + 5;
            int w = this.sw - 10;
            int y = top + 3;
            if (spotify) {
                this.drawSpotifyNow(g, top);
            } else {
                if (!spotify) {
                    int ph = w * 9 / 16;
                    WebView.draw(g, x, y, w, ph);
                    y += ph + 4;
                }

                Music.Track t = Music.current();
                String title = t != null ? t.title() : (spotify ? Spotify.nowTitle : Music.nowPlaying());
                String artist = t != null ? t.artist() : (spotify ? Spotify.nowArtist : "SoundCloud");
                this.fitText(g, "§l" + (title == null ? "" : title), x, y, w, -1);
                g.textScaled(this.ellipsize(artist == null ? "" : artist, (int)(w / 0.62F)), x, y + 10, 0.62F, 0xFF9A9AA4);
                y += 20;
                double time;
                double length;
                if (spotify) {
                    time = Spotify.positionMs() / 1000.0;
                    length = Spotify.durationMs / 1000.0;
                } else {
                    WebView.Progress p = WebView.progress();
                    time = p == null ? 0.0 : p.time();
                    length = p == null ? 0.0 : p.duration();
                }

                roundRect(g, x, y, w, 4, 2, 0xFF2A2A32);
                if (length > 0.0) {
                    int fill = (int)Math.round(w * Math.min(1.0, time / length));
                    roundRect(g, x, y, Math.max(4, fill), 4, 2, color);
                    circle(g, x + fill, y + 2, 3, -1);
                    double len = length;
                    this.hit(x, y - 4, x + w, y + 8, () -> {
                        double to = Math.max(0.0, Math.min(1.0, (this.clickX - x) / w)) * len;
                        if (spotify) {
                            Spotify.seek(Math.round(to * 1000.0));
                        } else {
                            WebView.seek(to);
                        }
                    });
                }

                g.textScaled(clock(time), x, y + 7, 0.55F, 0xFF9A9AA4);
                String end = length > 0.0 ? clock(length) : "--:--";
                g.textScaled(end, x + w - this.font().width(end) * 0.55F, y + 7, 0.55F, 0xFF9A9AA4);
                y += 22;
                int cx = this.sx + this.sw / 2;
                boolean paused = spotify ? !Spotify.nowPlaying : WebView.paused();
                boolean shuffle = spotify ? Spotify.shuffle : WebView.shuffle;
                int repeat = spotify ? Spotify.repeat : WebView.repeat;
                boolean youtube = src == Music.Source.YOUTUBE;
                if (youtube || spotify) {
                    this.roundButton(g, cx - 50, y, 6, Icons.ROTATE, shuffle ? color : 0xFF2A2A32, -1, () -> {
                        boolean on = spotify ? !Spotify.shuffle : !WebView.shuffle;
                        if (spotify) {
                            Spotify.setShuffle(on);
                        } else {
                            WebView.setShuffle(on);
                        }

                        this.toast(on ? "Shuffle on" : "Shuffle off");
                    });
                    this.centeredScaled(g, "shuffle", cx - 50, y + 8, 0.45F, shuffle ? -1 : 0xFF5E5E68);
                }

                double now = time;
                double len = length;
                this.roundButton(g, cx - 34, y, 5, Icons.BACK, 0xFF2A2A32, -1, () -> {
                    if (spotify) {
                        Spotify.seek(Math.round(Math.max(0.0, now - 10.0) * 1000.0));
                    } else {
                        WebView.seek(now - 10.0);
                    }
                });
                this.roundButton(g, cx - 18, y, 6, Icons.PREV, 0xFF2A2A32, -1, () -> Music.skip(-1));
                this.roundButton(g, cx, y, 8, paused ? Icons.PLAY : Icons.PAUSE, color, -1, Music::togglePause);
                this.roundButton(g, cx + 18, y, 6, Icons.NEXT, 0xFF2A2A32, -1, () -> Music.skip(1));
                this.roundButton(g, cx + 34, y, 5, Icons.SEND, 0xFF2A2A32, -1, () -> {
                    double to = len > 0.0 ? Math.min(len - 1.0, now + 10.0) : now + 10.0;
                    if (spotify) {
                        Spotify.seek(Math.round(to * 1000.0));
                    } else {
                        WebView.seek(to);
                    }
                });
                if (youtube || spotify) {
                    String[] names = new String[]{"repeat off", "repeat all", "repeat one"};
                    this.roundButton(g, cx + 50, y, 6, Icons.ROTATE, repeat != 0 ? color : 0xFF2A2A32, -1, () -> {
                        int next = ((spotify ? Spotify.repeat : WebView.repeat) + 1) % 3;
                        if (spotify) {
                            Spotify.setRepeat(next);
                        } else {
                            WebView.setRepeat(next);
                        }

                        this.toast(next == 0 ? "Repeat off" : (next == 1 ? "Repeating the list" : "Repeating this song"));
                    });
                    this.centeredScaled(g, names[repeat], cx + 50, y + 8, 0.45F, repeat != 0 ? -1 : 0xFF5E5E68);
                }

                y += 18;
                float vol = spotify ? (Spotify.volume < 0 ? 0.5F : Spotify.volume / 100.0F) : WebView.volume();
                this.roundButton(g, x + 5, y + 2, 4, Icons.MINUS, 0xFF2A2A32, -1, () -> Music.changeVolume(-0.1F));
                this.roundButton(g, x + w - 5, y + 2, 4, Icons.PLUS, 0xFF2A2A32, -1, () -> Music.changeVolume(0.1F));
                int vx = x + 13;
                int vw = w - 26;
                roundRect(g, vx, y + 1, vw, 3, 1, 0xFF2A2A32);
                roundRect(g, vx, y + 1, Math.max(3, Math.round(vw * vol)), 3, 1, 0xFFDDDDE2);
                this.hit(vx - 2, y - 4, vx + vw + 2, y + 8, () -> {
                    float v = (float)Math.max(0.0, Math.min(1.0, (this.clickX - vx) / vw));
                    if (spotify) {
                        Spotify.changeVolumeTo(Math.round(v * 100.0F));
                    } else {
                        WebView.setVolume(v);
                    }
                });
                y += 12;
                if (youtube && Music.queueAt + 1 < Music.queue.size()) {
                    g.textScaled(shuffle ? "UP NEXT (YouTube's shuffle)" : "UP NEXT", x, y, 0.6F, 0xFF9A9AA4);
                    float ls = 0.55F;
                    int clearW = Math.round(this.font().width("Clear") * ls);
                    int mixW = Math.round(this.font().width("Mix") * ls);
                    g.textScaled("Clear", x + w - clearW, y + 0.5F, ls, 0xFF2F7CF6);
                    this.hit(x + w - clearW - 2, y - 2, x + w, y + 7, () -> {
                        Music.clearUpNext();
                        this.toast("Up next cleared");
                    });
                    g.textScaled("Mix", x + w - clearW - mixW - 6, y + 0.5F, ls, 0xFF2F7CF6);
                    this.hit(x + w - clearW - mixW - 8, y - 2, x + w - clearW - 3, y + 7, () -> {
                        Music.shuffleUpNext();
                        this.toast("Up next shuffled");
                    });
                    y += 8;
                    g.scissor(this.sx, y, this.sx + this.sw, bottom);
                    int firstHit = this.hits.size();
                    int listTop = y;
                    y -= this.scroll;
                    List<Music.Track> q = Music.queue;

                    for (int i = Music.queueAt + 1; i < q.size(); i++) {
                        Music.Track tr = q.get(i);
                        if (y + 16 > listTop - 20 && y < bottom + 10) {
                            roundRect(g, x, y, w, 15, 4, 0xFF1C1C22);
                            this.drawThumb(g, tr.thumb(), x + 2, y + 2, 20, 11);
                            g.textScaled(this.ellipsize(tr.title(), (int)((w - 38) / 0.6F)), x + 25, y + 2, 0.6F, -1);
                            g.textScaled(this.ellipsize(tr.artist(), (int)((w - 38) / 0.5F)), x + 25, y + 9, 0.5F, 0xFF9A9AA4);
                            int idx = i;
                            List<Music.Track> copy = List.copyOf(q);
                            Runnable menu = () -> this.upNextMenu(copy, idx);

                            for (int d = 0; d < 3; d++) {
                                g.fill(x + w - 6, y + 3 + d * 4, x + w - 4, y + 5 + d * 4, 0xFF9A9AA4);
                            }

                            this.hit(x + w - 11, y, x + w, y + 15, menu);
                            this.hitButton(x, y, x + w, y + 15, 1, menu);
                            this.hit(x, y, x + w - 11, y + 15, () -> this.playTracks(copy, idx));
                        }

                        y += 17;
                    }

                    g.endScissor();
                    this.scroll = Math.min(this.scroll, Math.max(0, y + this.scroll - listTop - (bottom - listTop)));
                    this.clipHits(firstHit, listTop, bottom);
                }
            }
        }
    }

    private void upNextMenu(List<Music.Track> q, int idx) {
        Music.Track t = q.get(idx);
        List<PhoneUiBase.PopItem> items = new ArrayList<>();
        items.add(new PhoneUiBase.PopItem("Play now", -1, () -> this.playTracks(q, idx)));
        if (idx > Music.queueAt + 1) {
            items.add(new PhoneUiBase.PopItem("Move up", -1, () -> Music.moveInQueue(idx, -1)));
        }

        if (idx < q.size() - 1) {
            items.add(new PhoneUiBase.PopItem("Move down", -1, () -> Music.moveInQueue(idx, 1)));
        }

        items.add(new PhoneUiBase.PopItem("Remove from queue", 0xFFFF3B30, () -> Music.removeFromQueue(idx)));
        boolean liked = MusicLibrary.isLiked("yt", t.id());
        items.add(new PhoneUiBase.PopItem(liked ? "Liked (tap to undo)" : "Like", liked ? 0xFFFF2D55 : -1, () -> this.toggleLike(MusicLibrary.Item.of(t))));
        items.add(new PhoneUiBase.PopItem("Save to playlist...", -1, () -> this.addToPlaylistMenu(MusicLibrary.Item.of(t))));
        this.openPopup(t.title(), items);
    }

    void shareSong(Music.Track t) {
        this.shareInMessage(Rich.shareText('m', t.id(), t.title(), t.artist()), t.title());
    }

    void openVideo(BlockCast.Video v) {
        this.watch(v);
    }

    @Override
    void openShared(Rich.Shared s) {
        switch (s.kind()) {
            case 'c':
                this.musicTab = Music.Source.SOUNDCLOUD;
                this.go(PhoneUiBase.App.MUSIC);
                if (WebView.available()) {
                    Music.playSoundCloud(s.id());
                    this.go(PhoneUiBase.App.MUSIC_NOW);
                } else {
                    Compat.openUrl(s.id());
                }
                break;
            case 'm':
                this.musicTab = Music.Source.YOUTUBE;
                this.go(PhoneUiBase.App.MUSIC);
                this.playTracks(List.of(new Music.Track(s.id(), s.title(), s.subtitle(), s.thumb())), 0);
                if (WebView.available()) {
                    this.go(PhoneUiBase.App.MUSIC_NOW);
                }
                break;
            case 'v':
                BlockCast.Video shared = new BlockCast.Video(s.id(), s.title(), s.subtitle(), "", "", s.thumb(), -1L, "", "");
                if (BlockCast.isTwitch(s.id())) {
                    this.watch(shared);
                } else {
                    this.openVideo(shared);
                }
        }
    }

    static String clock(double seconds) {
        long s = Math.max(0L, Math.round(Math.floor(seconds)));
        return s >= 3600L ? String.format("%d:%02d:%02d", s / 3600L, s / 60L % 60L, s % 60L) : String.format("%d:%02d", s / 60L, s % 60L);
    }

    private void wrapNote(Gfx g, String text, int y) {
        for (String l : this.wrap(text, (int)((this.sw - 20) / 0.75F))) {
            this.centeredScaled(g, l, this.sx + this.sw / 2, y, 0.75F, 0xFF9A9AA4);
            y += 9;
        }
    }

    public void debugMusicTab(String tab) {
        this.musicTab = Music.Source.valueOf(tab);
        this.scroll = 0;
        this.closeLocal();
        this.stopNaming();
    }

    public void debugMusicSearch(String q, String filter) {
        this.musicTab = Music.Source.YOUTUBE;
        this.ytLibrary = false;
        this.closeLocal();
        this.musicSearchField.set(q);
        this.scroll = 0;
        Music.search(q, Music.Filter.valueOf(filter));
    }

    public void debugMusicLibrary(boolean on) {
        this.ytLibrary = on;
        this.closeLocal();
        this.scroll = 0;
    }

    public boolean debugMusicOpenEntry(int i) {
        if (i >= 0 && i < Music.entries.size()) {
            this.scroll = 0;
            this.artistTab = 0;
            Music.open(Music.entries.get(i));
            return true;
        } else {
            return false;
        }
    }

    public void debugMusicArtistTab(int i) {
        this.artistTab = i;
        this.scroll = 0;
    }

    public void debugMusicBack() {
        this.closeMusicPage();
    }

    public void debugMusicOpenLocal(int i) {
        String kind = this.musicTab == Music.Source.SOUNDCLOUD ? "sc" : (this.musicTab == Music.Source.SPOTIFY ? "sp" : "yt");
        this.scroll = 0;
        if (i < 0) {
            this.openLocal = null;
            this.openLikedKind = kind;
        } else {
            List<MusicLibrary.Playlist> ps = MusicLibrary.playlists(kind);
            this.openLikedKind = null;
            this.openLocal = i < ps.size() ? ps.get(i) : null;
        }
    }

    public void debugMusicNewPlaylist(String kind, MusicLibrary.Item add, String name) {
        this.startNaming(kind, add, false);
        this.musicPlaylistField.set(name);
        this.createMusicPlaylist();
    }

    public void debugMusicSongMenu(int i) {
        List<Music.Track> list = Music.page != null ? List.copyOf(Music.page.tracks) : List.copyOf(Music.results);
        if (i >= 0 && i < list.size()) {
            this.clickX = this.sx + this.sw / 2.0;
            this.clickY = this.sy + this.sh / 3.0;
            this.songMenu(list, i, null);
        }
    }

    public void debugMusicUpNextMenu(int i) {
        if (i >= 0 && i < Music.queue.size()) {
            this.clickX = this.sx + this.sw / 2.0;
            this.clickY = this.sy + this.sh / 3.0;
            this.upNextMenu(List.copyOf(Music.queue), i);
        }
    }

    public void debugSpotifyView(int v) {
        this.spView = v;
        this.closeLocal();
        this.scroll = 0;
    }

    public void debugSpotifySearch(String q, int type) {
        this.musicTab = Music.Source.SPOTIFY;
        this.spView = type;
        this.closeLocal();
        this.spotifySearchField.set(q);
        this.scroll = 0;
        Spotify.search(q, type);
    }

    public boolean debugSpotifyOpen(int i) {
        if (i >= 0 && i < Spotify.results.size()) {
            this.scroll = 0;
            this.artistTab = 0;
            Spotify.open(Spotify.results.get(i));
            return true;
        } else {
            return false;
        }
    }

    public void debugSoundCloudView(int v) {
        this.scView = v;
        this.closeLocal();
        this.scroll = 0;
    }

    public boolean debugPopupHas(String label) {
        if (this.popup == null) {
            return false;
        }

        for (PhoneUiBase.PopItem p : this.popup) {
            if (p.label().startsWith(label)) {
                return true;
            }
        }

        return false;
    }

    public boolean debugPopupPick(String label) {
        if (this.popup == null) {
            return false;
        }

        for (PhoneUiBase.PopItem p : List.copyOf(this.popup)) {
            if (p.label().startsWith(label)) {
                this.popup = null;
                p.action().run();
                return true;
            }
        }

        return false;
    }

    private record Row(
        int style, String title, String sub, String thumb, boolean wide, String[] icon, int iconColor, boolean on, Runnable tap, Runnable menu, String uri
    ) {
    }
}
