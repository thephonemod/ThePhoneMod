package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.chat.Rich;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.WebView;
import dev.thephonemod.net.BlockCast;
import dev.thephonemod.net.Google;
import dev.thephonemod.net.YouTube;
import dev.thephonemod.stream.StreamChat;
import dev.thephonemod.stream.Twitch;
import dev.thephonemod.stream.TwitchRoom;
import dev.thephonemod.stream.YouTubeChat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

abstract class VideoScreens extends StreamScreens {
    static final int CAST_COLOR = 0xFF14A38B;
    static final int YT_RED = 0xFFE5484D;
    final PhoneUiBase.Field videoSearchField = new PhoneUiBase.Field(100);
    final PhoneUiBase.Field twitchWatchField = new PhoneUiBase.Field(40);
    final PhoneUiBase.Field twitchChatField = new PhoneUiBase.Field(500);
    final PhoneUiBase.Field commentField = new PhoneUiBase.Field(2000);
    final PhoneUiBase.Field playlistNameField = new PhoneUiBase.Field(100);
    final PhoneUiBase.Field liveChatField = new PhoneUiBase.Field(200);
    private String twitchChatFor;
    private int lastTwitchChatVersion;
    private String videoFeed = "trending";
    private String youtubeFeed = "trending";
    private String twitchFeed = "";
    private boolean castSideLoaded;
    private int switchX;
    private int switchY;
    private int switchW;
    private String listFeed = "subs";
    private String listTitle = "";
    private BlockCast.Video watching;
    private int videoPanel;
    private YouTube.Comment replyTo;
    private final Set<String> openReplies = new HashSet<>();
    private String commentsFor = "";
    private String commentNote = "";
    private BlockCast.Video newPlaylistFor;
    private boolean namingPlaylist;
    private String youtubeChatFor;
    private String shortsFeed = "shorts";
    private int shortIndex;
    private boolean shortsComments;
    private List<PhoneUiBase.PopItem> lastTopics = List.of();
    private List<String> lastShownTabs = List.of();
    private static final int SIDE_STEP = 26;
    private int[] signInAgainAt;
    private int playerX;
    private int playerY;
    private int playerW;
    private int playerH;

    void drawVideos(Gfx g) {
        boolean list = this.app == PhoneUiBase.App.VIDEO_CHANNEL;
        String key = list ? this.listFeed : this.videoFeed;
        int top = this.header(g, list ? this.listTitle : "", true);
        if (!list) {
            int left = this.sx + 16;
            int right = this.sx + this.sw - 16;
            String title = "§lBlockCast";
            if (this.font().width(title) > right - left) {
                title = this.ellipsize("BlockCast", right - left);
            }

            this.centered(g, title, (left + right) / 2, this.sy + 18, -1);
            boolean tw = BlockCast.isTwitchFeed(this.videoFeed);
            this.iconButton(
                g,
                Icons.PERSON,
                this.sx + this.sw - 9,
                this.sy + 22,
                10,
                tw ? (Twitch.signedIn() ? 0xFF34C759 : 0xFF9146FF) : (Google.signedIn() ? 0xFF34C759 : 0xFF2F7CF6),
                this::openAccounts
            );
        }

        int bottom = this.sy + this.sh - 10;
        int y0 = top;
        boolean twitchSide = !list && BlockCast.isTwitchFeed(key);
        if (!list) {
            this.loadCastSide();
            this.drawSideSwitch(g, top + 3);
            int goW = 22;
            this.field(g, this.videoSearchField, this.sx + 5, top + 17, this.sw - 12 - goW, 13, "Search");
            this.button(g, this.sx + this.sw - 5 - goW, top + 17, goW, 13, "Go", twitchSide ? 0xFF9146FF : 0xFF14A38B, -1, this::searchVideos);
            y0 = top + 33;
        }

        if (twitchSide) {
            this.drawTwitchSide(g, key, y0, bottom);
        } else {
            boolean local = key.equals("history") || key.equals("later");
            if (!Google.canBrowse() && !local) {
                String why = !ThePhoneMod.relay.online()
                    ? ThePhoneMod.noService()
                    : (
                        !Google.servicesKnown
                            ? "This relay doesn't offer videos (it's an older version)"
                            : "Videos aren't set up on this relay yet. Whoever runs it can add a YouTube API key."
                    );
                int y = y0 + 30;

                for (String l : this.wrap(why, (int)((this.sw - 20) / 0.75F))) {
                    this.centeredScaled(g, l, this.sx + this.sw / 2, y, 0.75F, 0xFF9A9AA4);
                    y += 9;
                }

                this.button(g, this.sx + this.sw / 2 - 40, y + 6, 80, 14, "Watch Twitch", 0xFF9146FF, -1, () -> this.setTwitchSide(true));
            } else {
                g.scissor(this.sx, y0, this.sx + this.sw, bottom);
                int firstHit = this.hits.size();
                int y = y0 + 3 - this.scroll;
                if (!list && Google.canBrowse()) {
                    y = this.drawTabs(g, y);
                }

                if (!list && (key.startsWith("search:") || key.startsWith("chsearch:"))) {
                    y = this.drawSearchKinds(g, y, key);
                }

                if (list && key.startsWith("channel:")) {
                    y = this.drawChannelHeader(g, key.substring(8), y);
                }

                if (list && key.equals("history") && !YouTube.history().isEmpty()) {
                    this.button(g, this.sx + this.sw - 45, y, 40, 11, "Clear", 0xFF2C2C33, -1, () -> {
                        YouTube.clearHistory();
                        BlockCast.forget("history");
                    });
                    y += 14;
                }

                BlockCast.Feed f = BlockCast.feed(key);
                if (key.equals("subsfeed")) {
                    y = this.drawSubsStrip(g, f, y);
                }

                if (!key.equals("subs") && !key.startsWith("chsearch:")) {
                    for (BlockCast.Video v : f.videos) {
                        y = this.drawVideoCard(g, v, y, y0, bottom);
                    }
                } else {
                    y = this.drawChannels(g, f, y, bottom, key.startsWith("chsearch:"));
                }

                y = this.drawFeedState(g, f, key, y, bottom);
                g.endScissor();
                int content = y + this.scroll - y0;
                this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - y0)));
                this.clipHits(firstHit, y0, bottom);
            }
        }
    }

    private int drawVideoCard(Gfx g, BlockCast.Video v, int y, int y0, int bottom) {
        int cardW = this.sw - 10;
        int thumbH = cardW * 9 / 16;
        List<String> title = this.wrapMax(v.title(), (int)((cardW - 12) / 0.7F), 2);
        int h = thumbH + 4 + title.size() * 8 + 9;
        if (y + h > y0 - 20 && y < bottom + 20) {
            int x = this.sx + 5;
            this.drawThumb(g, v.thumb(), x, y, cardW, thumbH);
            if (!v.duration().isEmpty()) {
                int dw = (int)(this.font().width(v.duration()) * 0.6F) + 5;
                roundRect(g, x + cardW - dw - 3, y + thumbH - 10, dw, 8, 2, v.duration().equals("LIVE") ? -286963635 : -872415232);
                g.textScaled(v.duration(), x + cardW - dw - 1, y + thumbH - 8, 0.6F, -1);
            }

            int ty = y + thumbH + 4;

            for (String l : title) {
                g.textScaled(l, x + 1, ty, 0.7F, -1);
                ty += 8;
            }

            String meta = BlockCast.isTwitch(v.id())
                ? v.channel() + (v.views() >= 0L ? " · " + v.views() + " watching" : "") + (v.description().isEmpty() ? "" : " · " + v.description())
                : v.channel() + joinMeta(BlockCast.views(v.views()), BlockCast.age(v.published()));
            g.textScaled(this.ellipsize(meta, (int)((cardW - 12) / 0.6F)), x + 1, ty, 0.6F, 0xFF9A9AA4);
            BlockCast.Video vid = v;
            this.hit(x, y, x + cardW, y + h, () -> this.watch(vid));
            dots(g, x + cardW - 3, y + thumbH + 7, 0xFF9A9AA4);
            this.hit(x + cardW - 10, y + thumbH + 1, x + cardW + 2, y + thumbH + 14, () -> this.videoMenu(vid));
        }

        return y + h + 6;
    }

    private static void dots(Gfx g, int cx, int cy, int color) {
        for (int i = -1; i <= 1; i++) {
            g.fill(cx, cy + i * 3 - 1, cx + 1, cy + i * 3, color);
        }
    }

    private void videoMenu(BlockCast.Video v) {
        List<PhoneUiBase.PopItem> items = new ArrayList<>();
        boolean twitch = BlockCast.isTwitch(v.id());
        if (!twitch) {
            boolean later = YouTube.inLater(v.id());
            items.add(
                new PhoneUiBase.PopItem(
                    later ? "Remove from Watch later" : "Save to Watch later",
                    -1,
                    () -> this.toast(YouTube.toggleLater(v) ? "Saved to Watch later" : "Removed from Watch later")
                )
            );
            if (Google.signedIn()) {
                items.add(new PhoneUiBase.PopItem("Save to playlist...", -1, () -> this.saveMenu(v)));
            }
        }

        items.add(new PhoneUiBase.PopItem("Share", 0xFF2F7CF6, () -> this.shareVideo(v)));
        if (!twitch && !v.channelId().isEmpty()) {
            items.add(new PhoneUiBase.PopItem("Go to channel", -1, () -> this.openChannel(v.channelId(), v.channel())));
        }

        this.openPopup(v.title(), items);
    }

    private void saveMenu(BlockCast.Video v) {
        List<PhoneUiBase.PopItem> items = new ArrayList<>();
        boolean later = YouTube.inLater(v.id());
        items.add(
            new PhoneUiBase.PopItem(
                later ? "Watch later (saved)" : "Watch later",
                later ? 0xFF14A38B : -1,
                () -> this.toast(YouTube.toggleLater(v) ? "Saved to Watch later" : "Removed from Watch later")
            )
        );
        if (Google.signedIn()) {
            List<YouTube.Playlist> pls = YouTube.playlists();
            if (pls == null) {
                items.add(new PhoneUiBase.PopItem("Loading your playlists...", 0xFF5E5E68, () -> {}));
            } else {
                for (YouTube.Playlist pl : pls) {
                    items.add(
                        new PhoneUiBase.PopItem(
                            pl.title(), -1, () -> YouTube.addToPlaylist(pl.id(), v.id(), why -> this.toast(why == null ? "Saved to " + pl.title() : why))
                        )
                    );
                }
            }

            items.add(new PhoneUiBase.PopItem("New playlist...", 0xFF2F7CF6, () -> this.startNewPlaylist(v)));
        }

        this.openPopup("Save to...", items);
    }

    private void startNewPlaylist(BlockCast.Video v) {
        this.newPlaylistFor = v;
        this.namingPlaylist = true;
        this.playlistNameField.set("");
        this.focused = this.playlistNameField;
    }

    void createPlaylist() {
        String name = this.playlistNameField.get().strip();
        if (!name.isEmpty()) {
            BlockCast.Video v = this.newPlaylistFor;
            this.namingPlaylist = false;
            this.newPlaylistFor = null;
            this.focused = null;
            YouTube.newPlaylist(name, v == null ? null : v.id(), why -> this.toast(why == null ? (v == null ? "Made " + name : "Saved to " + name) : why));
        }
    }

    private int drawPlaylistNamer(Gfx g, int y) {
        int x = this.sx + 5;
        int w = this.sw - 10;
        this.field(g, this.playlistNameField, x, y, w - 52, 13, "Playlist name");
        this.button(g, x + w - 50, y, 30, 13, "Make", 0xFF14A38B, -1, this::createPlaylist);
        this.button(g, x + w - 18, y, 18, 13, "X", 0xFF2C2C33, -1, () -> {
            this.namingPlaylist = false;
            this.focused = null;
        });
        return y + 17;
    }

    private void loadCastSide() {
        if (!this.castSideLoaded) {
            this.castSideLoaded = true;
            if ("twitch".equals(Config.games.get("blockcast.side")) && !BlockCast.isTwitchFeed(this.videoFeed)) {
                this.youtubeFeed = this.videoFeed;
                this.videoFeed = defaultTwitchFeed();
            }
        }
    }

    private static String defaultTwitchFeed() {
        return Twitch.signedIn() ? "twitchfollow" : "twitchtop";
    }

    void setTwitchSide(boolean twitch) {
        this.loadCastSide();
        if (twitch != BlockCast.isTwitchFeed(this.videoFeed)) {
            if (!twitch) {
                this.twitchFeed = this.videoFeed;
                this.videoFeed = this.youtubeFeed;
            } else {
                this.youtubeFeed = this.videoFeed;
                this.videoFeed = !this.twitchFeed.isEmpty() && (!this.twitchFeed.equals("twitchfollow") || Twitch.signedIn())
                    ? this.twitchFeed
                    : defaultTwitchFeed();
            }

            this.scroll = 0;
            this.videoSearchField.set("");
        }

        this.rememberCastSide();
    }

    private void rememberCastSide() {
        String side = BlockCast.isTwitchFeed(this.videoFeed) ? "twitch" : "youtube";
        if (!side.equals(Config.games.get("blockcast.side"))) {
            Config.games.put("blockcast.side", side);
            Config.save();
        }
    }

    private void drawSideSwitch(Gfx g, int y) {
        int x = this.sx + 5;
        int w = this.sw - 10;
        int half = w / 2;
        this.switchX = x;
        this.switchY = y;
        this.switchW = w;
        boolean tw = BlockCast.isTwitchFeed(this.videoFeed);
        roundRect(g, x, y, w, 11, 5, 0xFF22222A);
        roundRect(g, tw ? x + half : x, y, tw ? w - half : half, 11, 5, tw ? 0xFF9146FF : 0xFFE5484D);
        this.centeredScaled(g, "YouTube", x + half / 2, y + 3, 0.65F, tw ? 0xFF9A9AA4 : -1);
        this.centeredScaled(g, "Twitch", x + half + (w - half) / 2, y + 3, 0.65F, tw ? -1 : 0xFF9A9AA4);
        this.hit(x, y, x + half, y + 11, () -> this.setTwitchSide(false));
        this.hit(x + half, y, x + w, y + 11, () -> this.setTwitchSide(true));
    }

    private void drawTwitchSide(Gfx g, String key, int y0, int bottom) {
        this.rememberCastSide();
        g.scissor(this.sx, y0, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = y0 + 3 - this.scroll;
        boolean search = key.startsWith("twitchsearch:") || key.startsWith("twitchchsearch:") || key.startsWith("twitchcatsearch:");
        boolean signedIn = Twitch.signedIn();
        boolean offered = !Google.twitchClientId.isEmpty();
        if (signedIn && offered) {
            y = this.drawTwitchTabs(g, y, key);
        }

        if (search && signedIn && offered) {
            y = this.drawTwitchSearchKinds(g, y, key);
        }

        if (key.startsWith("twitchgame:")) {
            y = this.drawTwitchGameHeader(g, y, key);
        }

        if (!search && !key.startsWith("twitchgame:")) {
            y = this.drawTwitchBar(g, y);
        }

        if (!offered) {
            y = this.note(g, y, "This relay doesn't offer Twitch browsing yet (whoever runs it can add a Twitch app). You can still watch any channel by name.");
        } else if (!signedIn) {
            y = this.drawTwitchConnect(g, y);
        } else {
            BlockCast.Feed f = BlockCast.feed(key);
            if (!key.equals("twitchgames") && !key.startsWith("twitchcatsearch:")) {
                for (BlockCast.Video v : f.videos) {
                    y = this.drawVideoCard(g, v, y, y0, bottom);
                }
            } else {
                y = this.drawTwitchCategories(g, f, y, y0, bottom);
            }

            y = this.drawFeedState(g, f, key, y, bottom);
        }

        g.endScissor();
        int content = y + this.scroll - y0;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - y0)));
        this.clipHits(firstHit, y0, bottom);
    }

    private int note(Gfx g, int y, String text) {
        for (String l : this.wrap(text, (int)((this.sw - 20) / 0.65F))) {
            this.centeredScaled(g, l, this.sx + this.sw / 2, y + 2, 0.65F, 0xFF9A9AA4);
            y += 8;
        }

        return y + 6;
    }

    private int drawTwitchConnect(Gfx g, int y) {
        int x = this.sx + 5;
        int w = this.sw - 10;
        List<String> lines = this.wrap(
            "Connect your Twitch account to see who you follow that's live, the top streams, categories and search.", (int)((w - 10) / 0.62F)
        );
        int h = 12 + lines.size() * 8 + 20;
        roundRect(g, x, y, w, h, 6, 0xFF241B33);
        this.centeredScaled(g, "§lTwitch", this.sx + this.sw / 2, y + 4, 0.75F, 0xFFBF94FF);
        int ty = y + 14;

        for (String l : lines) {
            this.centeredScaled(g, l, this.sx + this.sw / 2, ty, 0.62F, 0xFFD8CCEB);
            ty += 8;
        }

        this.button(g, this.sx + this.sw / 2 - 40, ty + 2, 80, 13, "Connect Twitch", 0xFF9146FF, -1, this::openAccounts);
        return y + h + 6;
    }

    private int drawTwitchTabs(Gfx g, int y, String key) {
        int x = this.sx + 5;
        float s = 0.6F;

        for (BlockCast.Tab t : BlockCast.twitchTabs()) {
            int w = (int)(this.font().width(t.label()) * s) + 8;
            if (x + w > this.sx + this.sw - 5) {
                x = this.sx + 5;
                y += 12;
            }

            boolean on = key.equals(t.key())
                || t.key().equals("twitchgames") && key.startsWith("twitchgame:")
                || t.key().equals("twitchfollow") && key.equals("twitch");
            roundRect(g, x, y, w, 10, 4, on ? 0xFF9146FF : 0xFF2A2A32);
            g.textScaled(t.label(), x + 4, y + 3, s, on ? -1 : 0xFFE0E0E6);
            String k = t.key();
            this.hit(x, y, x + w, y + 10, () -> {
                this.videoFeed = k;
                this.scroll = 0;
            });
            x += w + 3;
        }

        return y + 15;
    }

    private int drawTwitchSearchKinds(Gfx g, int y, String key) {
        String q = key.substring(key.indexOf(':') + 1);
        String[][] kinds = new String[][]{{"twitchsearch:", "Live"}, {"twitchchsearch:", "Channels"}, {"twitchcatsearch:", "Categories"}};
        int x = this.sx + 5;

        for (String[] k : kinds) {
            boolean on = key.startsWith(k[0]);
            int w = (int)(this.font().width(k[1]) * 0.6F) + 8;
            if (x + w > this.sx + this.sw - 5) {
                x = this.sx + 5;
                y += 13;
            }

            roundRect(g, x, y, w, 11, 5, on ? 0xFF9146FF : 0xFF2A2A32);
            g.textScaled(k[1], x + 4, y + 3, 0.6F, -1);
            String to = k[0] + q;
            this.hit(x, y, x + w, y + 11, () -> {
                this.videoFeed = to;
                this.scroll = 0;
            });
            x += w + 3;
        }

        y += 14;
        g.textScaled(this.ellipsize("Results for \"" + q + "\"", (int)((this.sw - 10) / 0.55F)), this.sx + 5, y, 0.55F, 0xFF9A9AA4);
        return y + 9;
    }

    private int drawTwitchGameHeader(Gfx g, int y, String key) {
        String rest = key.substring(11);
        String name = rest.contains(":") ? rest.substring(rest.indexOf(':') + 1) : rest;
        this.button(g, this.sx + 5, y, 22, 11, "<", 0xFF2C2C33, -1, () -> {
            this.videoFeed = "twitchgames";
            this.scroll = 0;
        });
        g.textScaled(this.ellipsize("§l" + name, (int)((this.sw - 40) / 0.75F)), this.sx + 31, y + 2, 0.75F, -1);
        return y + 15;
    }

    private int drawTwitchCategories(Gfx g, BlockCast.Feed f, int y, int y0, int bottom) {
        int cols = 3;
        int gap = 4;
        int cellW = (this.sw - 10 - gap * (cols - 1)) / cols;
        int artH = cellW * 4 / 3;
        int cellH = artH + 12;

        for (int i = 0; i < f.channels.size(); i++) {
            BlockCast.Channel c = f.channels.get(i);
            int x = this.sx + 5 + i % cols * (cellW + gap);
            int cy = y + i / cols * cellH;
            if (cy + cellH > y0 - 20 && cy < bottom + 20) {
                this.drawThumb(g, c.thumb(), x, cy, cellW, artH);
                g.textScaled(this.ellipsize(c.title(), (int)(cellW / 0.55F)), x, cy + artH + 2, 0.55F, 0xFFE0E0E6);
                String k = "twitchgame:" + c.id() + ":" + c.title();
                this.hit(x, cy, x + cellW, cy + cellH, () -> {
                    this.videoFeed = k;
                    this.scroll = 0;
                });
            }
        }

        return y + (f.channels.size() + cols - 1) / cols * cellH + 3;
    }

    private int drawTwitchBar(Gfx g, int y) {
        int x = this.sx + 5;
        int w = this.sw - 10;
        this.field(g, this.twitchWatchField, x, y, w - 34, 13, "Channel");
        this.button(g, x + w - 32, y, 32, 13, "Watch", 0xFF9146FF, -1, this::watchTwitchChannel);
        return y + 18;
    }

    void watchTwitchChannel() {
        String ch = this.twitchWatchField
            .get()
            .strip()
            .toLowerCase(Locale.ROOT)
            .replaceFirst("^(https?://)?(www\\.)?twitch\\.tv/", "")
            .replaceAll("[/?#].*", "");
        if (!ch.matches("[a-z0-9_]{2,25}")) {
            this.toast("That isn't a Twitch channel name");
        } else {
            this.focused = null;
            this.watch(new BlockCast.Video("twitch:" + ch, ch + " on Twitch", ch, "", "", "", -1L, "LIVE", ""));
        }
    }

    private static String joinMeta(String views, String age) {
        String s = "";
        if (!views.isEmpty()) {
            s = s + " · " + views;
        }

        if (!age.isEmpty()) {
            s = s + " · " + age;
        }

        return s;
    }

    private int drawTabs(Gfx g, int y) {
        float s = 0.55F;
        List<BlockCast.Tab> main = new ArrayList<>();
        List<BlockCast.Tab> more = new ArrayList<>();

        for (BlockCast.Tab t : BlockCast.tabs()) {
            (t.category().isEmpty() ? main : more).add(t);
        }

        main.sort(Comparator.comparingInt(tx -> List.of("subsfeed", "trending", "shorts", "live", "library").indexOf(tx.key())));
        BlockCast.Tab picked = null;

        for (BlockCast.Tab t : more) {
            if (this.videoFeed.equals(t.key())) {
                picked = t;
            }
        }

        String moreLabel = (picked != null ? picked.label() : "More") + " ▾";
        int moreW = (int)(this.font().width(moreLabel) * s) + 6;
        int x = this.sx + 5;
        int limit = this.sx + this.sw - 5 - moreW - 2;
        List<BlockCast.Tab> shown = new ArrayList<>();
        List<BlockCast.Tab> spill = new ArrayList<>();

        for (BlockCast.Tab t : main) {
            int w = (int)(this.font().width(t.label()) * s) + 6;
            if (spill.isEmpty() && x + w <= limit) {
                shown.add(t);
                x += w + 2;
            } else {
                spill.add(t);
            }
        }

        more.addAll(0, spill);
        x = this.sx + 5;

        for (BlockCast.Tab t : shown) {
            int w = (int)(this.font().width(t.label()) * s) + 6;
            boolean on = this.videoFeed.equals(t.key());
            roundRect(g, x, y, w, 10, 4, on ? -1 : 0xFF2A2A32);
            g.textScaled(t.label(), x + 3, y + 3, s, on ? 0xFF111111 : 0xFFE0E0E6);
            String key = t.key();
            this.hit(x, y, x + w, y + 10, () -> this.pickTab(key));
            x += w + 2;
        }

        boolean on = picked != null;
        roundRect(g, x, y, moreW, 10, 4, on ? -1 : 0xFF2A2A32);
        g.textScaled(moreLabel, x + 3, y + 3, s, on ? 0xFF111111 : 0xFFE0E0E6);
        List<PhoneUiBase.PopItem> items = new ArrayList<>();

        for (BlockCast.Tab t : more) {
            String key = t.key();
            items.add(new PhoneUiBase.PopItem(t.label(), this.videoFeed.equals(key) ? 0xFF14A38B : -1, () -> this.pickTab(key)));
        }

        this.lastTopics = items;
        this.lastShownTabs = shown.stream().map(BlockCast.Tab::label).toList();
        this.hit(x, y, x + moreW, y + 10, () -> this.openPopup("Topics", items));
        return y + 15;
    }

    public void debugBlockCastTab(String key) {
        this.popup = null;
        this.setTwitchSide(false);
        this.videoFeed = key;
        this.scroll = 0;
        this.go(PhoneUiBase.App.VIDEOS);
    }

    public String debugOpenTopics() {
        this.openPopup("Topics", this.lastTopics);
        return "row=" + this.lastShownTabs + " more=" + this.lastTopics.stream().map(PhoneUiBase.PopItem::label).toList();
    }

    private void pickTab(String key) {
        if (key.equals("shorts")) {
            this.openShorts("shorts");
        } else if (key.equals("library")) {
            this.go(PhoneUiBase.App.VIDEO_LIBRARY);
        } else {
            this.videoFeed = key;
            this.scroll = 0;
        }
    }

    private int drawSearchKinds(Gfx g, int y, String key) {
        String q = key.substring(key.indexOf(':') + 1);
        boolean channels = key.startsWith("chsearch:");
        int x = this.sx + 5;

        for (int i = 0; i < 2; i++) {
            String label = i == 0 ? "Videos" : "Channels";
            boolean on = i == 1 == channels;
            int w = (int)(this.font().width(label) * 0.65F) + 10;
            roundRect(g, x, y, w, 11, 5, on ? 0xFF14A38B : 0xFF2A2A32);
            g.textScaled(label, x + 5, y + 3, 0.65F, -1);
            String k = (i == 1 ? "chsearch:" : "search:") + q;
            this.hit(x, y, x + w, y + 11, () -> {
                this.videoFeed = k;
                this.scroll = 0;
            });
            x += w + 4;
        }

        g.textScaled(this.ellipsize("\"" + q + "\"", (int)((this.sx + this.sw - 5 - x) / 0.55F)), x + 2, y + 3, 0.55F, 0xFF9A9AA4);
        return y + 15;
    }

    private int drawSubsStrip(Gfx g, BlockCast.Feed f, int y) {
        if (f.channels.isEmpty()) {
            return y;
        }

        int allW = 20;
        int n = Math.min(5, f.channels.size());
        int cell = (this.sw - 10 - allW - 2) / 5;

        for (int i = 0; i < n; i++) {
            BlockCast.Channel c = f.channels.get(i);
            int x = this.sx + 5 + i * cell;
            this.drawThumb(g, c.thumb(), x + (cell - 16) / 2, y, 16, 16);
            this.centeredScaled(g, this.ellipsize(c.title(), (int)((cell - 1) / 0.45F)), x + cell / 2, y + 18, 0.45F, 0xFF9A9AA4);
            String id = c.id();
            String title = c.title();
            this.hit(x, y, x + cell, y + 24, () -> this.openChannel(id, title));
        }

        this.button(g, this.sx + this.sw - 5 - allW, y + 3, allW, 11, "All", 0xFF2C2C33, -1, () -> this.openList("subs", "Subscriptions"));
        return y + 27;
    }

    private int drawChannels(Gfx g, BlockCast.Feed f, int y, int bottom, boolean counts) {
        for (BlockCast.Channel c : f.channels) {
            if (y + 22 > this.sy && y < bottom + 20) {
                roundRect(g, this.sx + 5, y, this.sw - 10, 20, 5, 0xFF1C1C22);
                this.drawThumb(g, c.thumb(), this.sx + 8, y + 3, 14, 14);
                if (counts) {
                    YouTube.ChannelInfo info = YouTube.channel(c.id());
                    g.textScaled(this.ellipsize(c.title(), (int)((this.sw - 34) / 0.7F)), this.sx + 26, y + 3, 0.7F, -1);
                    String subs = info == null ? "" : YouTube.subscribers(info.subscribers());
                    g.textScaled(this.ellipsize(subs, (int)((this.sw - 34) / 0.55F)), this.sx + 26, y + 12, 0.55F, 0xFF9A9AA4);
                } else {
                    g.textScaled(this.ellipsize(c.title(), (int)((this.sw - 34) / 0.7F)), this.sx + 26, y + 7, 0.7F, -1);
                }

                String id = c.id();
                String title = c.title();
                this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 20, () -> this.openChannel(id, title));
            }

            y += 23;
        }

        return y;
    }

    private int drawChannelHeader(Gfx g, String id, int y) {
        YouTube.ChannelInfo c = YouTube.channel(id);
        int x = this.sx + 5;
        this.drawThumb(g, c == null ? "" : c.thumb(), x, y, 22, 22);
        String name = c != null && !c.title().isEmpty() ? c.title() : this.listTitle;
        this.fitText(g, "§l" + name, x + 26, y + 2, this.sw - 40, -1);
        String meta = c == null
            ? ""
            : YouTube.subscribers(c.subscribers()) + (c.videos() >= 0L ? (c.subscribers() >= 0L ? " · " : "") + videos(c.videos()) : "");
        g.textScaled(this.ellipsize(meta, (int)((this.sw - 40) / 0.55F)), x + 26, y + 13, 0.55F, 0xFF9A9AA4);
        y += 26;
        int w = this.sw - 10;
        this.subscribeButton(g, id, name, x, y, w - 44, 13);
        this.button(g, x + w - 40, y, 40, 13, "Shorts", 0xFF3A2328, -1, () -> this.openShorts("shorts:" + id));
        y += 17;
        if (c != null && !c.description().isBlank()) {
            List<String> lines = this.wrapMax(c.description().replace('\n', ' ').strip(), (int)(w / 0.55F), 3);

            for (int i = 0; i < lines.size(); i++) {
                g.textScaled(lines.get(i), x, y, 0.55F, 0xFFB8B8C2);
                y += 7;
            }

            y += 3;
        }

        return y + 2;
    }

    private void subscribeButton(Gfx g, String channelId, String name, int x, int y, int w, int h) {
        if (!Google.signedIn()) {
            this.button(g, x, y, w, h, "Subscribe", 0xFFE5484D, -1, () -> {
                this.toast("Sign in to Google to subscribe");
                this.openAccounts();
            });
        } else {
            Boolean on = YouTube.subscribed(channelId);
            if (on == null) {
                this.button(g, x, y, w, h, "...", 0xFF2C2C33, 0xFF9A9AA4, () -> {});
            } else if (on) {
                this.button(
                    g,
                    x,
                    y,
                    w,
                    h,
                    "Subscribed",
                    0xFF2C2C33,
                    -1,
                    () -> this.openPopup(
                        "Unsubscribe from " + name + "?",
                        List.of(
                            new PhoneUiBase.PopItem(
                                "Unsubscribe", 0xFFFF3B30, () -> YouTube.unsubscribe(channelId, why -> this.toast(why == null ? "Unsubscribed" : why))
                            ),
                            new PhoneUiBase.PopItem("Cancel", -1, () -> {})
                        )
                    )
                );
            } else {
                this.button(
                    g,
                    x,
                    y,
                    w,
                    h,
                    "Subscribe",
                    0xFFE5484D,
                    -1,
                    () -> YouTube.subscribe(channelId, why -> this.toast(why == null ? "Subscribed to " + name : why))
                );
            }
        }
    }

    private int drawFeedState(Gfx g, BlockCast.Feed f, String key, int y, int bottom) {
        boolean empty = f.videos.isEmpty() && f.channels.isEmpty();
        if (!f.error.isEmpty()) {
            for (String l : this.wrap(f.error, (int)((this.sw - 20) / 0.7F))) {
                this.centeredScaled(g, l, this.sx + this.sw / 2, y + 4, 0.7F, 0xFFFF8A80);
                y += 8;
            }

            this.button(g, this.sx + this.sw / 2 - 25, y + 8, 50, 12, "Try again", 0xFF2C2C33, -1, () -> BlockCast.reload(key));
            return y + 26;
        } else {
            if (f.loading) {
                this.centeredScaled(g, "Loading...", this.sx + this.sw / 2, y + 6, 0.7F, 0xFF9A9AA4);
                return y + 18;
            }

            if (empty || key.equals("subsfeed") && f.videos.isEmpty()) {
                String what = !key.startsWith("search:") && !key.startsWith("chsearch:") && !key.matches("twitch(ch|cat)?search:.*")
                    ? (
                        key.equals("twitchfollow")
                            ? "None of the channels you follow are live right now"
                            : (
                                key.startsWith("twitchgame:")
                                    ? "Nobody's live in this category right now"
                                    : (
                                        key.equals("history")
                                            ? "Videos you watch show up here"
                                            : (
                                                key.equals("later")
                                                    ? "Save videos to watch later from their menu"
                                                    : (key.equals("subsfeed") ? "Your subscriptions haven't posted anything yet" : "Nothing here yet")
                                            )
                                    )
                            )
                    )
                    : "No results";

                for (String l : this.wrap(what, (int)((this.sw - 20) / 0.7F))) {
                    this.centeredScaled(g, l, this.sx + this.sw / 2, y + 6, 0.7F, 0xFF9A9AA4);
                    y += 8;
                }

                return y + 12;
            } else if (f.more()) {
                if (y < bottom + 60) {
                    BlockCast.loadMore(key);
                }

                return y + 14;
            } else {
                return y + 4;
            }
        }
    }

    void drawThumb(Gfx g, String url, int x, int y, int w, int h) {
        Images.LiveTexture t = BlockCast.thumb(url);
        if (t != null && t.prepare()) {
            CallScreens.cover(g, t, x, y, w, h);
        } else {
            g.fill(x, y, x + w, y + h, 0xFF1E1E24);
        }
    }

    void searchVideos() {
        String q = this.videoSearchField.get().strip();
        if (!q.isEmpty()) {
            this.focused = null;
            if (BlockCast.isTwitchFeed(this.videoFeed)) {
                if (!Twitch.signedIn() || Google.twitchClientId.isEmpty()) {
                    this.toast(Google.twitchClientId.isEmpty() ? "This relay doesn't offer Twitch search" : "Connect Twitch to search it");
                    return;
                }

                this.videoFeed = (
                        this.videoFeed.startsWith("twitchchsearch:")
                            ? "twitchchsearch:"
                            : (this.videoFeed.startsWith("twitchcatsearch:") ? "twitchcatsearch:" : "twitchsearch:")
                    )
                    + q;
            } else {
                this.videoFeed = (this.videoFeed.startsWith("chsearch:") ? "chsearch:" : "search:") + q;
            }

            this.scroll = 0;
        }
    }

    void openList(String key, String title) {
        if (key.equals("history") || key.equals("later") || key.equals("liked")) {
            BlockCast.forget(key);
        }

        this.listFeed = key;
        this.listTitle = title;
        this.scroll = 0;
        this.go(PhoneUiBase.App.VIDEO_CHANNEL);
    }

    void openChannel(String id, String title) {
        this.openList("channel:" + id, title);
    }

    @Override
    void openYouTubeChannel(String id, String title) {
        this.openChannel(id, title);
    }

    void watch(BlockCast.Video v) {
        this.watching = v;
        this.videoPanel = 0;
        this.replyTo = null;
        this.openReplies.clear();
        this.commentNote = "";
        this.namingPlaylist = false;
        YouTube.watched(v);
        this.go(PhoneUiBase.App.VIDEO);
    }

    void drawVideo(Gfx g) {
        BlockCast.Video v = this.watching;
        int top = this.header(g, "", true);
        if (v != null) {
            int bottom = this.sy + this.sh - 10;
            int pw = this.sw - 4;
            int ph = pw * 9 / 16;
            int px = this.sx + 2;
            int py = top + 2;
            this.playerX = px;
            this.playerY = py;
            this.playerW = pw;
            this.playerH = ph;
            if (WebView.playing(v.id())) {
                WebView.draw(g, px, py, pw, ph);
                this.hit(px, py, px + pw, py + ph, () -> WebView.click(px, py, pw, ph, this.clickX, this.clickY));
                if (HandPhone.handMode()) {
                    circle(g, px + pw - 22, py + ph - 8, 6, -1442840576);
                    Icons.centered(g, Icons.ROTATE, px + pw - 22, py + ph - 8, 8.0F, -1);
                    this.hit(px + pw - 29, py + ph - 15, px + pw - 15, py + ph, () -> {
                        this.videoSideways = true;
                        this.toast("Sideways: tap the corner arrows to turn it back");
                    });
                }

                circle(g, px + pw - 8, py + ph - 8, 6, -1442840576);
                Icons.centered(g, Icons.EXPAND, px + pw - 8, py + ph - 8, 8.0F, -1);
                this.hit(px + pw - 15, py + ph - 15, px + pw, py + ph, () -> {
                    this.videoFull = true;
                    this.videoSideways = false;
                });
            } else {
                this.drawThumb(g, v.thumb(), px, py, pw, ph);
                g.fill(px, py, px + pw, py + ph, 1426063360);
                circle(g, px + pw / 2, py + ph / 2, 11, -300637301);
                Icons.centered(g, Icons.PLAY, px + pw / 2.0F + 1.0F, py + ph / 2.0F, 12.0F, -1);
                String note = WebView.unavailableReason(v.id());
                if (!note.isEmpty()) {
                    this.centeredScaled(g, this.ellipsize(note, (int)((pw - 8) / 0.55F)), px + pw / 2, py + ph - 8, 0.55F, 0xFFDDDDDD);
                }

                this.hit(px, py, px + pw, py + ph, () -> this.play(v));
                if (HandPhone.handMode() && WebView.canPlay(v.id())) {
                    circle(g, px + pw - 8, py + ph - 8, 6, -1442840576);
                    Icons.centered(g, Icons.ROTATE, px + pw - 8, py + ph - 8, 8.0F, -1);
                    this.hit(px + pw - 15, py + ph - 15, px + pw, py + ph, () -> {
                        this.play(v);
                        this.videoSideways = true;
                        this.toast("Sideways: tap the corner arrows to turn it back");
                    });
                }
            }

            if (BlockCast.isTwitch(v.id())) {
                this.drawTwitchWatch(g, v, py + ph, bottom);
            } else if (this.videoPanel == 1) {
                this.drawComments(g, v.id(), py + ph, bottom);
            } else if (this.videoPanel == 2) {
                this.drawYouTubeChat(g, v, py + ph, bottom);
            } else {
                this.drawVideoDetails(g, v, py + ph, bottom);
            }
        }
    }

    private void drawVideoDetails(Gfx g, BlockCast.Video v, int top, int bottom) {
        String id = v.id();
        YouTube.Info info = YouTube.info(id);
        if (Google.signedIn()) {
            YouTube.playlists();
        }

        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 5 - this.scroll;
        int textW = this.sw - 12;

        for (String l : this.wrap(v.title(), (int)(textW / 0.8F))) {
            g.textScaled(l, this.sx + 6, y, 0.8F, -1);
            y += 9;
        }

        boolean live = info != null && info.live() || v.duration().equals("LIVE");
        String sub = live
            ? "LIVE" + (info != null && info.watching() >= 0L ? " · " + info.watching() + " watching" : "")
            : BlockCast.views(v.views()) + (v.published().isEmpty() ? "" : "  " + BlockCast.age(v.published()));
        g.textScaled(this.ellipsize(sub, (int)(textW / 0.6F)), this.sx + 6, y + 1, 0.6F, live ? 0xFFFF8A80 : 0xFF9A9AA4);
        y += 10;
        String cid = v.channelId();
        String ctitle = v.channel();
        YouTube.ChannelInfo ch = cid.isEmpty() ? null : YouTube.channel(cid);
        roundRect(g, this.sx + 5, y, this.sw - 10, 18, 5, 0xFF1C1C22);
        this.drawThumb(g, ch == null ? "" : ch.thumb(), this.sx + 7, y + 2, 14, 14);
        int nameW = this.sw - 10 - 18 - 50;
        g.textScaled(this.ellipsize(ctitle, (int)(nameW / 0.65F)), this.sx + 24, y + 3, 0.65F, 0xFFE0E0E6);
        if (ch != null) {
            g.textScaled(this.ellipsize(YouTube.subscribers(ch.subscribers()), (int)(nameW / 0.5F)), this.sx + 24, y + 11, 0.5F, 0xFF9A9AA4);
        }

        if (!cid.isEmpty()) {
            this.hit(this.sx + 5, y, this.sx + this.sw - 52, y + 18, () -> this.openChannel(cid, ctitle));
            this.subscribeButton(g, cid, ctitle, this.sx + this.sw - 50, y + 3, 44, 12);
        }

        y += 22;
        String rating = YouTube.rating(id);
        boolean liked = "like".equals(rating);
        boolean disliked = "dislike".equals(rating);
        int x = this.sx + 5;
        String likes = info != null && info.likes() >= 0L ? YouTube.count(info.likes()) : "Like";
        x = this.pill(g, x, y, Icons.THUMB_UP, likes, liked, () -> this.rateVideo(id, liked ? "none" : "like"));
        x = this.pill(g, x, y, Icons.THUMB_DOWN, "", disliked, () -> this.rateVideo(id, disliked ? "none" : "dislike"));
        x = this.pill(g, x, y, Icons.BOOKMARK, "Save", YouTube.inLater(id), () -> this.saveMenu(v));
        x = this.pill(g, x, y, Icons.SEND, "", false, () -> this.shareVideo(v));
        if (x + 14 <= this.sx + this.sw - 5) {
            this.pill(g, x, y, Icons.GLOBE, "", false, () -> Compat.openUrl(BlockCast.watchUrl(id)));
        }

        y += 16;
        if (this.namingPlaylist) {
            y = this.drawPlaylistNamer(g, y);
        }

        if (live) {
            this.button(g, this.sx + 5, y, this.sw - 10, 13, "Live chat", 0xFFE5484D, -1, () -> {
                this.videoPanel = 2;
                this.scroll = 0;
            });
            y += 17;
        }

        YouTube.Comments cs = YouTube.comments("video:" + id);
        int cardH = 34;
        roundRect(g, this.sx + 5, y, this.sw - 10, cardH, 5, 0xFF1C1C22);
        String count = info != null && info.comments() >= 0L ? "  " + YouTube.count(info.comments()) : "";
        g.text("§lComments§r§7" + count, this.sx + 9, y + 4, -1);
        if (cs.disabled) {
            g.textScaled("Comments are turned off for this video", this.sx + 9, y + 17, 0.55F, 0xFF9A9AA4);
        } else if (cs.list.isEmpty()) {
            g.textScaled(cs.loading ? "Loading..." : (cs.error.isEmpty() ? "No comments yet. Say something!" : cs.error), this.sx + 9, y + 17, 0.55F, 0xFF9A9AA4);
        } else {
            YouTube.Comment c = cs.list.get(0);
            this.drawThumb(g, c.authorThumb(), this.sx + 9, y + 15, 12, 12);
            List<String> lines = this.wrapMax(c.text().replace('\n', ' '), (int)((this.sw - 34) / 0.55F), 2);

            for (int i = 0; i < lines.size(); i++) {
                g.textScaled(lines.get(i), this.sx + 24, y + 15 + i * 7, 0.55F, 0xFFDADADF);
            }
        }

        this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + cardH, () -> {
            if (!cs.disabled) {
                this.videoPanel = 1;
                this.scroll = 0;
            }
        });
        y += cardH + 6;
        String desc = v.description().length() > 2000 ? v.description().substring(0, 2000) + "..." : v.description();

        for (String para : desc.split("\n")) {
            if (para.isBlank()) {
                y += 4;
            } else {
                for (String l : this.wrap(para.strip(), (int)(textW / 0.6F))) {
                    g.textScaled(l, this.sx + 6, y, 0.6F, 0xFFB8B8C2);
                    y += 7;
                }
            }
        }

        y += 6;
        g.endScissor();
        int content = y + this.scroll - top;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
    }

    private int pill(Gfx g, int x, int y, String[] icon, String label, boolean on, Runnable r) {
        float s = 0.55F;
        int w = (icon != null ? 12 : 4) + (label.isEmpty() ? 1 : (int)(this.font().width(label) * s) + 4);
        roundRect(g, x, y, w, 12, 6, on ? -1 : 0xFF2A2A32);
        int c = on ? 0xFF111111 : -1;
        if (icon != null) {
            Icons.centered(g, icon, x + 7, y + 6, 8.0F, c);
        }

        if (!label.isEmpty()) {
            g.textScaled(label, x + (icon != null ? 12 : 4), y + 4, s, c);
        }

        this.hit(x, y, x + w, y + 12, r);
        return x + w + 3;
    }

    private void rateVideo(String id, String rating) {
        if (!Google.signedIn()) {
            this.toast("Sign in to Google to like videos");
            this.openAccounts();
        } else {
            YouTube.rate(id, rating, why -> {
                if (why != null) {
                    this.toast(why);
                }
            });
        }
    }

    private void drawComments(Gfx g, String videoId, int top, int bottom) {
        if (!videoId.equals(this.commentsFor)) {
            this.commentsFor = videoId;
            this.replyTo = null;
            this.openReplies.clear();
            this.commentNote = "";
        }

        YouTube.Info info = YouTube.info(videoId);
        YouTube.Comments cs = YouTube.comments("video:" + videoId);
        String count = info != null && info.comments() >= 0L ? "  " + YouTube.count(info.comments()) : "";
        g.text("§lComments§r§7" + count, this.sx + 6, top + 4, -1);
        this.iconButton(g, Icons.CLOSE, this.sx + this.sw - 9, top + 7, 7, 0xFF9A9AA4, this::closeComments);
        int listTop = top + 14;
        g.fill(this.sx, listTop - 1, this.sx + this.sw, listTop, 0xFF2A2A32);
        int inputY = bottom - 15;
        int listBottom = inputY - 2 - (this.replyTo != null ? 9 : 0);
        g.scissor(this.sx, listTop, this.sx + this.sw, listBottom);
        int firstHit = this.hits.size();
        int y = listTop + 3 - this.scroll;
        if (this.commentNote.startsWith("Google didn't let") && Google.signedInWithBrowser()) {
            this.commentNote = "Signed in again: post your comment now.";
        }

        if (!this.commentNote.isEmpty()) {
            for (String l : this.wrap(this.commentNote, (int)((this.sw - 14) / 0.55F))) {
                g.textScaled(l, this.sx + 7, y, 0.55F, 0xFFFFC266);
                y += 7;
            }

            if (Google.browserSignInOffered() && !Google.signedInWithBrowser()) {
                y += 2;
                if (Google.browserWaiting) {
                    g.textScaled("Finish signing in in your web browser...", this.sx + 7, y + 2, 0.55F, 0xFF9A9AA4);
                    String c = "Cancel";
                    int cw = (int)(this.font().width(c) * 0.55F);
                    g.textScaled(c, this.sx + this.sw - 7 - cw, y + 2, 0.55F, 0xFF6EA8FF);
                    this.hit(this.sx + this.sw - 9 - cw, y, this.sx + this.sw - 5, y + 9, Google::cancelBrowserSignIn);
                } else {
                    this.button(g, this.sx + 7, y, this.sw - 14, 12, "Sign in again for comments", 0xFF4285F4, -1, Google::signInWithBrowser);
                    this.signInAgainAt = new int[]{this.sx + this.sw / 2, y + 6};
                }

                y += 12;
                if (!Google.error.isEmpty()) {
                    for (String l : this.wrap(Google.error, (int)((this.sw - 14) / 0.55F))) {
                        g.textScaled(l, this.sx + 7, y + 2, 0.55F, 0xFFFF8A80);
                        y += 7;
                    }
                }
            }

            y += 4;
        }

        for (YouTube.Comment c : cs.list) {
            y = this.drawComment(g, c, c, y, listTop, listBottom, 0);
            if (c.replies() > 0L) {
                boolean open = this.openReplies.contains(c.id());
                String label = open ? "Hide replies" : c.replies() + (c.replies() == 1L ? " reply" : " replies");
                int lw = (int)(this.font().width(label) * 0.55F);
                g.textScaled(label, this.sx + 20, y, 0.55F, 0xFF6EA8FF);
                String cid = c.id();
                this.hit(this.sx + 18, y - 2, this.sx + 22 + lw, y + 7, () -> {
                    if (!this.openReplies.remove(cid)) {
                        this.openReplies.add(cid);
                    }
                });
                y += 10;
                if (open) {
                    YouTube.Comments rs = YouTube.comments("replies:" + c.id());

                    for (YouTube.Comment r : rs.list) {
                        y = this.drawComment(g, r, c, y, listTop, listBottom, 15);
                    }

                    if (rs.loading) {
                        g.textScaled("Loading...", this.sx + 20, y, 0.55F, 0xFF9A9AA4);
                        y += 9;
                    } else if (rs.more() && y < listBottom + 40) {
                        YouTube.moreComments("replies:" + c.id());
                    }
                }
            }
        }

        String state = cs.disabled
            ? "Comments are turned off for this video"
            : (!cs.error.isEmpty() ? cs.error : (cs.loading ? "Loading..." : (cs.list.isEmpty() ? "No comments yet" : "")));
        if (!state.isEmpty()) {
            this.centeredScaled(g, this.ellipsize(state, (int)((this.sw - 10) / 0.6F)), this.sx + this.sw / 2, y + 4, 0.6F, 0xFF9A9AA4);
            y += 14;
        } else if (cs.more() && y < listBottom + 60) {
            YouTube.moreComments("video:" + videoId);
        }

        g.endScissor();
        int content = y + this.scroll - listTop;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (listBottom - listTop)));
        this.clipHits(firstHit, listTop, listBottom);
        if (!Google.signedIn()) {
            this.button(g, this.sx + 4, inputY, this.sw - 8, 14, "Sign in to Google to comment", 0xFFE5484D, -1, this::openAccounts);
        } else {
            if (this.replyTo != null) {
                g.textScaled(this.ellipsize("Replying to " + this.replyTo.author(), (int)((this.sw - 24) / 0.55F)), this.sx + 6, inputY - 9, 0.55F, 0xFF9A9AA4);
                this.iconButton(g, Icons.CLOSE, this.sx + this.sw - 9, inputY - 6, 6, 0xFF9A9AA4, () -> this.replyTo = null);
            }

            int fw = this.sw - 8 - 18;
            this.field(g, this.commentField, this.sx + 4, inputY, fw, 14, this.replyTo == null ? "Add a comment..." : "Add a reply...");
            boolean ready = !this.commentField.get().isBlank();
            this.roundButton(g, this.sx + this.sw - 11, inputY + 7, 7, Icons.SEND, ready ? 0xFFE5484D : 0xFF2C2C33, ready ? -1 : 0xFF5E5E68, this::sendComment);
        }
    }

    private int drawComment(Gfx g, YouTube.Comment c, YouTube.Comment parent, int y, int top, int bottom, int indent) {
        int x = this.sx + 5 + indent;
        int w = this.sw - 10 - indent;
        List<String> lines = this.wrapMax(c.text(), (int)((w - 16) / 0.6F), 14);
        int h = 8 + lines.size() * 7 + 10;
        if (y + h > top - 20 && y < bottom + 20) {
            this.drawThumb(g, c.authorThumb(), x, y, 12, 12);
            String who = c.author() + (c.published().isEmpty() ? "" : " · " + BlockCast.age(c.published()));
            g.textScaled(this.ellipsize(who, (int)((w - 16) / 0.5F)), x + 15, y, 0.5F, 0xFF9A9AA4);
            int ty = y + 7;

            for (String l : lines) {
                g.textScaled(l, x + 15, ty, 0.6F, 0xFFE6E6EA);
                ty += 7;
            }

            Icons.centered(g, Icons.THUMB_UP, x + 18, ty + 3, 6.0F, 0xFF9A9AA4);
            if (c.likes() > 0L) {
                g.textScaled(YouTube.count(c.likes()), x + 23, ty + 1, 0.5F, 0xFF9A9AA4);
            }

            g.textScaled("Reply", x + 42, ty + 1, 0.5F, 0xFFB8B8C2);
            this.hit(x + 40, ty - 2, x + 60, ty + 8, () -> {
                this.replyTo = parent;
                this.focused = this.commentField;
            });
        }

        return y + h;
    }

    private void closeComments() {
        if (this.app == PhoneUiBase.App.VIDEO_SHORTS) {
            this.shortsComments = false;
        } else {
            this.videoPanel = 0;
        }

        this.replyTo = null;
        this.focused = null;
        this.scroll = 0;
    }

    void sendComment() {
        String text = this.commentField.get().strip();
        if (!text.isEmpty() && !this.commentsFor.isEmpty()) {
            String videoId = this.commentsFor;
            String parent = this.replyTo == null ? null : this.replyTo.id();
            this.commentField.set("");
            this.focused = null;
            YouTube.comment(
                videoId,
                parent,
                text,
                why -> {
                    if (why == null) {
                        this.toast(parent == null ? "Comment posted" : "Reply posted");
                        if (parent != null) {
                            this.openReplies.add(parent);
                        }

                        this.replyTo = null;
                        this.commentNote = "";
                    } else {
                        if (this.commentField.get().isEmpty()) {
                            this.commentField.set(text);
                        }

                        if (YouTube.needsCommentPermission(why)) {
                            this.commentNote = Google.browserSignInOffered()
                                ? "Google didn't let BlockCast post comments with the way you signed in. Sign in again in your browser to post them; reading comments works now."
                                : "Google didn't let BlockCast post comments: that needs signing in in your browser, which this relay doesn't offer yet. Reading comments works.";
                        } else {
                            this.toast(why);
                        }
                    }
                }
            );
        }
    }

    private void drawYouTubeChat(Gfx g, BlockCast.Video v, int top, int bottom) {
        if (!v.id().equals(this.youtubeChatFor)) {
            this.youtubeChatFor = v.id();
            this.liveChatField.set("");
            this.scroll = 0;
            YouTubeChat.connect(v.id());
        }

        g.text("§lLive chat", this.sx + 6, top + 4, -1);
        this.iconButton(g, Icons.CLOSE, this.sx + this.sw - 9, top + 7, 7, 0xFF9A9AA4, () -> {
            this.videoPanel = 0;
            this.scroll = 0;
            this.stopYouTubeChat();
        });
        int listTop = top + 14;
        g.fill(this.sx, listTop - 1, this.sx + this.sw, listTop, 0xFF2A2A32);
        int inputY = bottom - 14;
        List<StreamChat.Line> lines = new ArrayList<>();

        for (StreamChat.Line l : StreamChat.lines()) {
            if (l.source() == StreamChat.Source.YOUTUBE) {
                lines.add(l);
            }
        }

        if (lines.isEmpty()) {
            String s = switch (YouTubeChat.state) {
                case FINDING -> "Joining chat...";
                case WAITING_FOR_STREAM -> "Waiting for the stream...";
                case CONNECTED -> "Chat is quiet...";
                default -> "This stream's chat isn't available";
            };
            this.centeredScaled(g, s, this.sx + this.sw / 2, listTop + 20, 0.7F, 0xFF9A9AA4);
        } else {
            int firstHit = this.hits.size();
            this.drawChatLines(g, lines, listTop, inputY - 3);
            this.clipHits(firstHit, listTop, inputY - 3);
        }

        if (!Google.signedIn()) {
            this.button(g, this.sx + 4, inputY, this.sw - 8, 14, "Sign in to Google to chat", 0xFFE5484D, -1, this::openAccounts);
        } else {
            int fw = this.sw - 8 - 18;
            this.field(g, this.liveChatField, this.sx + 4, inputY, fw, 14, "Chat...");
            boolean ready = !this.liveChatField.get().isBlank();
            this.roundButton(g, this.sx + this.sw - 11, inputY + 7, 7, Icons.SEND, ready ? 0xFFE5484D : 0xFF2C2C33, ready ? -1 : 0xFF5E5E68, this::sendLiveChat);
        }
    }

    void sendLiveChat() {
        String text = this.liveChatField.get().strip();
        if (!text.isEmpty()) {
            String why = YouTubeChat.send(text);
            if (why == null) {
                this.liveChatField.set("");
                this.scroll = 0;
            } else {
                this.toast(why);
            }
        }
    }

    private void stopYouTubeChat() {
        if (this.youtubeChatFor != null) {
            YouTubeChat.disconnect();
            this.youtubeChatFor = null;
        }
    }

    void drawVideoLibrary(Gfx g) {
        int top = this.header(g, "Library", true);
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 4 - this.scroll;
        y = this.libraryRow(g, y, Icons.CLOCK, "History", videos(YouTube.history().size()), () -> this.openList("history", "History"));
        y = this.libraryRow(g, y, Icons.BOOKMARK, "Watch later", videos(YouTube.later().size()), () -> this.openList("later", "Watch later"));
        if (Google.signedIn()) {
            y = this.libraryRow(g, y, Icons.THUMB_UP, "Liked videos", "", () -> this.openList("liked", "Liked videos"));
            y = this.libraryRow(g, y, Icons.PERSON, "Subscriptions", "", () -> this.openList("subs", "Subscriptions"));
            y += 4;
            g.textScaled("§lPlaylists", this.sx + 6, y, 0.75F, -1);
            this.button(g, this.sx + this.sw - 37, y - 2, 32, 11, "+ New", 0xFF2C2C33, -1, () -> this.startNewPlaylist(null));
            y += 12;
            if (this.namingPlaylist && this.newPlaylistFor == null) {
                y = this.drawPlaylistNamer(g, y);
            }

            List<YouTube.Playlist> pls = YouTube.playlists();
            if (pls == null) {
                g.textScaled("Loading...", this.sx + 8, y, 0.6F, 0xFF9A9AA4);
                y += 10;
            } else if (pls.isEmpty()) {
                g.textScaled(YouTube.playlistsError.isEmpty() ? "No playlists yet" : YouTube.playlistsError, this.sx + 8, y, 0.6F, 0xFF9A9AA4);
                y += 10;
            } else {
                for (YouTube.Playlist p : pls) {
                    roundRect(g, this.sx + 5, y, this.sw - 10, 20, 5, 0xFF1C1C22);
                    this.drawThumb(g, p.thumb(), this.sx + 7, y + 3, 24, 14);
                    g.textScaled(this.ellipsize(p.title(), (int)((this.sw - 44) / 0.65F)), this.sx + 34, y + 4, 0.65F, -1);
                    g.textScaled(videos(p.count()), this.sx + 34, y + 12, 0.5F, 0xFF9A9AA4);
                    String id = p.id();
                    String title = p.title();
                    this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 20, () -> this.openList("playlist:" + id, title));
                    y += 23;
                }
            }
        } else {
            y += 6;

            for (String l : this.wrap(
                "Sign in to Google for your liked videos, subscriptions and playlists. History and Watch later stay on this computer.",
                (int)((this.sw - 12) / 0.6F)
            )) {
                g.textScaled(l, this.sx + 6, y, 0.6F, 0xFF9A9AA4);
                y += 7;
            }

            y = this.accountLink(g, this.sx + 6, y + 4, this.sw - 12, "Google") + 4;
        }

        g.endScissor();
        int content = y + this.scroll - top;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
    }

    private static String videos(long n) {
        return n + (n == 1L ? " video" : " videos");
    }

    private int libraryRow(Gfx g, int y, String[] icon, String title, String sub, Runnable open) {
        roundRect(g, this.sx + 5, y, this.sw - 10, 20, 5, 0xFF1C1C22);
        Icons.centered(g, icon, this.sx + 15, y + 10, 10.0F, 0xFF14A38B);
        g.textScaled(title, this.sx + 26, y + (sub.isEmpty() ? 7 : 4), 0.7F, -1);
        if (!sub.isEmpty()) {
            g.textScaled(sub, this.sx + 26, y + 12, 0.5F, 0xFF9A9AA4);
        }

        this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 20, open);
        return y + 23;
    }

    void openShorts(String key) {
        this.shortsFeed = key;
        this.shortIndex = 0;
        this.shortsComments = false;
        this.scroll = 0;
        this.go(PhoneUiBase.App.VIDEO_SHORTS);
    }

    private BlockCast.Video currentShort() {
        BlockCast.Feed f = BlockCast.feed(this.shortsFeed);
        if (f.videos.isEmpty()) {
            return null;
        }

        this.shortIndex = Math.max(0, Math.min(this.shortIndex, f.videos.size() - 1));
        return f.videos.get(this.shortIndex);
    }

    void drawShorts(Gfx g) {
        g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, 0xFF000000);
        BlockCast.Feed f = BlockCast.feed(this.shortsFeed);
        BlockCast.Video v = this.currentShort();
        int areaY = this.sy + 30;
        int areaH = this.sh - 40;
        if (v == null) {
            this.iconButton(g, Icons.BACK, this.sx + 8, this.sy + 22, 9, -1, this::goBack);
            String s = !f.error.isEmpty() ? f.error : (f.loading ? "Loading Shorts..." : "No Shorts here");

            for (String l : this.wrap(s, (int)((this.sw - 20) / 0.7F))) {
                this.centeredScaled(g, l, this.sx + this.sw / 2, this.sy + this.sh / 2, 0.7F, f.error.isEmpty() ? 0xFF9A9AA4 : 0xFFFF8A80);
            }

            if (!f.error.isEmpty()) {
                this.button(
                    g, this.sx + this.sw / 2 - 25, this.sy + this.sh / 2 + 12, 50, 12, "Try again", 0xFF2C2C33, -1, () -> BlockCast.reload(this.shortsFeed)
                );
            }
        } else {
            if (this.shortIndex >= f.videos.size() - 3) {
                BlockCast.loadMore(this.shortsFeed);
            }

            String pid = "short:" + v.id();
            boolean playable = WebView.canPlay(pid);
            if (playable && !WebView.playing(pid)) {
                WebView.play(pid);
            }

            int vw = this.sw;
            int vh = this.sw * 16 / 9;
            if (vh > areaH) {
                vh = areaH;
                vw = areaH * 9 / 16;
            }

            int vx = this.sx + (this.sw - vw) / 2;
            int vy = areaY + (areaH - vh) / 2;
            if (playable) {
                WebView.draw(g, vx, vy, vw, vh);
                this.hit(this.sx, areaY, this.sx + this.sw, areaY + areaH, () -> {
                    if (WebView.togglePause()) {
                        this.toast("Paused");
                    }
                });
            } else {
                this.drawThumb(g, v.thumb(), vx, vy, vw, vh);
                this.centeredScaled(
                    g, this.ellipsize(WebView.unavailableReason(pid), (int)((this.sw - 10) / 0.55F)), this.sx + this.sw / 2, vy + vh / 2, 0.55F, 0xFFDDDDDD
                );
                this.hit(this.sx, areaY, this.sx + this.sw, areaY + areaH, () -> Compat.openUrl("https://www.youtube.com/shorts/" + v.id()));
            }

            g.fill(this.sx, this.sy + 12, this.sx + this.sw, this.sy + 30, 1426063360);
            this.iconButton(g, Icons.BACK, this.sx + 8, this.sy + 21, 9, -1, this::goBack);
            g.text("§lShorts", this.sx + 17, this.sy + 17, -1);
            g.textScaled(this.shortIndex + 1 + "/" + f.videos.size() + (f.more() ? "+" : ""), this.sx + this.sw - 22, this.sy + 19, 0.55F, 0xFF9A9AA4);
            YouTube.Info info = YouTube.info(v.id());
            String rating = YouTube.rating(v.id());
            boolean liked = "like".equals(rating);
            boolean disliked = "dislike".equals(rating);
            int rx = this.sx + this.sw - 11;
            int ry = this.sy + this.sh - 12 - 20 - 104;
            String id = v.id();
            ry = this.sideButton(
                g,
                rx,
                ry,
                Icons.THUMB_UP,
                info != null && info.likes() >= 0L ? YouTube.count(info.likes()) : "Like",
                liked,
                () -> this.rateVideo(id, liked ? "none" : "like")
            );
            ry = this.sideButton(g, rx, ry, Icons.THUMB_DOWN, "Dislike", disliked, () -> this.rateVideo(id, disliked ? "none" : "dislike"));
            ry = this.sideButton(g, rx, ry, Icons.MESSAGE, info != null && info.comments() >= 0L ? YouTube.count(info.comments()) : "0", false, () -> {
                this.shortsComments = true;
                this.scroll = 0;
            });
            ry = this.sideButton(
                g,
                rx,
                ry,
                Icons.SEND,
                "Share",
                false,
                () -> this.shareVideo(
                    new BlockCast.Video(v.id(), v.title(), v.channel(), v.channelId(), v.published(), v.thumb(), v.views(), v.duration(), v.description())
                )
            );
            YouTube.ChannelInfo ch = v.channelId().isEmpty() ? null : YouTube.channel(v.channelId());
            this.drawThumb(g, ch == null ? "" : ch.thumb(), rx - 7, ry, 14, 14);
            this.hit(rx - 8, ry - 1, rx + 8, ry + 15, () -> this.openChannel(v.channelId(), v.channel()));
            Boolean subbed = YouTube.subscribed(v.channelId());
            if (Boolean.FALSE.equals(subbed) && !v.channelId().isEmpty()) {
                circle(g, rx, ry + 15, 4, 0xFFE5484D);
                Icons.centered(g, Icons.PLUS, rx, ry + 15, 6.0F, -1);
                this.hit(rx - 5, ry + 10, rx + 5, ry + 20, () -> {
                    if (!Google.signedIn()) {
                        this.toast("Sign in to Google to subscribe");
                        this.openAccounts();
                    } else {
                        YouTube.subscribe(v.channelId(), why -> this.toast(why == null ? "Subscribed to " + v.channel() : why));
                    }
                });
            }

            int textW = this.sw - 30;
            int by = this.sy + this.sh - 34;
            g.fill(this.sx, by - 3, this.sx + this.sw, this.sy + this.sh - 10, 1711276032);
            this.fitText(g, "§l" + v.channel(), this.sx + 5, by, textW, -1);
            this.hit(
                this.sx + 5, by - 1, this.sx + 5 + Math.min(textW, this.font().width(v.channel())), by + 9, () -> this.openChannel(v.channelId(), v.channel())
            );
            List<String> title = this.wrapMax(v.title(), (int)(textW / 0.6F), 2);

            for (int i = 0; i < title.size(); i++) {
                g.textScaled(title.get(i), this.sx + 5, by + 10 + i * 7, 0.6F, 0xFFE6E6EA);
            }

            if (this.shortsComments) {
                int sheetTop = this.sy + this.sh * 2 / 5;
                this.hit(this.sx, sheetTop, this.sx + this.sw, this.sy + this.sh, () -> {});
                roundRect(g, this.sx, sheetTop, this.sw, this.sy + this.sh - sheetTop, 6, 0xFF17171C);
                this.drawComments(g, v.id(), sheetTop, this.sy + this.sh - 10);
            }
        }
    }

    int sideButton(Gfx g, int cx, int y, String[] icon, String label, boolean on, Runnable r) {
        circle(g, cx, y + 6, 6, on ? -1 : -2013265920);
        Icons.centered(g, icon, cx, y + 6, 8.0F, on ? 0xFF111111 : -1);
        String text = this.ellipsize(label, 44);
        int tw = (int)Math.ceil(this.font().width(text) * 0.45F);
        g.fill(cx - tw / 2 - 1, y + 14, cx + (tw + 1) / 2 + 1, y + 19, -2013265920);
        this.centeredScaled(g, text, cx, y + 15, 0.45F, -1);
        this.hit(cx - 9, y - 1, cx + 9, y + 20, r);
        return y + 26;
    }

    void shortsStep(int by) {
        if (!this.shortsComments) {
            BlockCast.Feed f = BlockCast.feed(this.shortsFeed);
            int next = this.shortIndex + by;
            if (next >= 0) {
                if (next < f.videos.size()) {
                    this.shortIndex = next;
                    BlockCast.Video v = f.videos.get(next);
                    YouTube.watched(v);
                } else {
                    if (f.loading || f.more()) {
                        this.toast("Loading more...");
                    }
                }
            }
        }
    }

    boolean shortsSwipes() {
        return this.app == PhoneUiBase.App.VIDEO_SHORTS && !this.shortsComments;
    }

    void shareVideo(BlockCast.Video v) {
        String id = v.id();
        if (!id.matches("[A-Za-z0-9_-]{11}") && !id.matches("twitch:[a-z0-9_]{2,25}")) {
            this.toast("This one can't be shared");
        } else {
            this.shareInMessage(Rich.shareText('v', id, v.title(), v.channel()), v.title());
        }
    }

    private void play(BlockCast.Video v) {
        if (WebView.canPlay(v.id())) {
            WebView.play(v.id());
        } else {
            Compat.openUrl(BlockCast.watchUrl(v.id()));
            this.toast("Opened in your browser");
        }
    }

    void drawVideoAccount(Gfx g) {
        int top = this.header(g, "Account", true);
        int y = top + 6;
        int x = this.sx + 6;
        int w = this.sw - 12;

        for (String l : this.wrap(
            "Connect Google to see your subscriptions, like videos, subscribe and save to your playlists. BlockCast uses the YouTube API; it only does what you tap.",
            (int)(w / 0.65F)
        )) {
            g.textScaled(l, x, y, 0.65F, 0xFF9A9AA4);
            y += 8;
        }

        y += 6;
        this.accountLink(g, x, y, w, "Google");
    }

    private void drawTwitchWatch(Gfx g, BlockCast.Video v, int top, int bottom) {
        String ch = v.id().substring(7);
        TwitchRoom room = Twitch.watching;
        if (!ch.equals(this.twitchChatFor)) {
            this.twitchChatFor = ch;
            this.twitchChatField.set("");
            this.scroll = 0;
            room.connect(ch);
        }

        int y = top + 3;
        roundRect(g, this.sx + 4, y, this.sw - 8, 20, 5, 0xFF1C1C22);
        int textW = this.sw - 8 - 4 - 62;
        this.fitText(g, "§l" + v.channel(), this.sx + 8, y + 3, textW, -1);
        g.textScaled(
            this.ellipsize("LIVE" + (v.views() >= 0L ? " · " + v.views() + " watching" : ""), (int)(textW / 0.55F)), this.sx + 8, y + 12, 0.55F, 0xFFBF94FF
        );
        String id = v.id();
        this.button(g, this.sx + this.sw - 66, y + 4, 28, 12, "Share", 0xFF2F7CF6, -1, () -> this.shareVideo(v));
        this.button(g, this.sx + this.sw - 36, y + 4, 30, 12, "Open", 0xFF2C2C33, -1, () -> Compat.openUrl(BlockCast.watchUrl(id)));
        y += 23;
        int inputY = bottom - 14;
        List<StreamChat.Line> lines = room.lines();
        if (lines.isEmpty()) {
            this.centeredScaled(g, room.connected() ? "Chat is quiet..." : "Joining chat...", this.sx + this.sw / 2, y + 20, 0.7F, 0xFF9A9AA4);
        } else {
            if (room.version != this.lastTwitchChatVersion && this.scroll < 20) {
                this.scroll = 0;
            }

            this.lastTwitchChatVersion = room.version;
            int firstHit = this.hits.size();
            this.drawChatLines(g, lines, y, inputY - 3);
            this.clipHits(firstHit, y, inputY - 3);
        }

        if (!Twitch.signedIn()) {
            this.button(g, this.sx + 4, inputY, this.sw - 8, 14, "Connect Twitch to chat", 0xFF9146FF, -1, () -> this.openAccounts());
        } else {
            int fw = this.sw - 8 - 18;
            this.field(g, this.twitchChatField, this.sx + 4, inputY, fw, 14, "Chat as " + Twitch.login());
            boolean ready = !this.twitchChatField.get().isBlank();
            this.roundButton(g, this.sx + this.sw - 11, inputY + 7, 7, Icons.SEND, ready ? 0xFF9146FF : 0xFF2C2C33, ready ? -1 : 0xFF5E5E68, this::sendTwitchWatch);
        }
    }

    void sendTwitchWatch() {
        String text = this.twitchChatField.get().strip();
        if (!text.isEmpty()) {
            String why = Twitch.watching.send(text);
            if (why == null) {
                this.twitchChatField.set("");
                this.scroll = 0;
            } else {
                this.toast(why);
            }
        }
    }

    void drawFullVideo(Gfx g) {
        BlockCast.Video v = this.watching;
        int W = g.width();
        int H = g.height();
        g.fill(0, 0, W, H, 0xFF000000);
        this.sx = 0;
        this.sy = 0;
        this.sw = W;
        this.sh = H;
        if (v != null) {
            int vw = W;
            int vh = W * 9 / 16;
            if (vh > H) {
                vh = H;
                vw = H * 16 / 9;
            }

            int vx = (W - vw) / 2;
            int vy = (H - vh) / 2;
            WebView.draw(g, vx, vy, vw, vh);
            int fvx = vx;
            int fvy = vy;
            int fvw = vw;
            int fvh = vh;
            this.hit(vx, vy, vx + vw, vy + vh, () -> WebView.click(fvx, fvy, fvw, fvh, this.clickX, this.clickY));
            circle(g, W - 14, 14, 9, -1442840576);
            Icons.centered(g, Icons.SHRINK, W - 14, 14.0F, 11.0F, -1);
            this.hit(W - 24, 4, W - 4, 24, () -> this.videoFull = false);
        }
    }

    public boolean watchingVideo() {
        return this.app == PhoneUiBase.App.VIDEO && this.watching != null && WebView.playing(this.watching.id())
            || this.app == PhoneUiBase.App.VIDEO_SHORTS && WebView.current() != null;
    }

    void drawSidewaysVideo(Gfx g) {
        g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, 0xFF000000);
        BlockCast.Video v = this.watching;
        if (v != null) {
            int L = this.sh;
            int S = this.sw;
            int vw = L;
            int vh = L * 9 / 16;
            if (vh > S) {
                vh = S;
                vw = S * 16 / 9;
            }

            int ox = (L - vw) / 2;
            int oy = (S - vh) / 2;
            g.pushTurned(this.sx + this.sw, this.sy);
            WebView.draw(g, ox, oy, vw, vh);
            circle(g, L - 9, 9, 6, -1442840576);
            Icons.centered(g, Icons.ROTATE, L - 9, 9.0F, 8.0F, -1);
            g.pop();
            int baseX = this.sx + this.sw;
            int baseY = this.sy;
            int fw = vw;
            int fh = vh;
            this.hit(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, () -> WebView.click(ox, oy, fw, fh, this.clickY - baseY, baseX - this.clickX));
            this.hit(baseX - 16, baseY + L - 16, baseX, baseY + L, () -> this.videoSideways = false);
        }
    }

    @Override
    void goBack() {
        if (this.app == PhoneUiBase.App.VIDEO && this.videoPanel != 0) {
            if (this.videoPanel == 2) {
                this.stopYouTubeChat();
            }

            this.videoPanel = 0;
            this.replyTo = null;
            this.scroll = 0;
        } else if (this.app == PhoneUiBase.App.VIDEO_SHORTS && this.shortsComments) {
            this.shortsComments = false;
            this.replyTo = null;
            this.scroll = 0;
        } else {
            super.goBack();
        }
    }

    @Override
    void onLeave(PhoneUiBase.App from) {
        super.onLeave(from);
        if (from == PhoneUiBase.App.VIDEO) {
            this.videoSideways = false;
            this.videoFull = false;
            this.stopYouTubeChat();
        }

        if (from == PhoneUiBase.App.VIDEO && this.twitchChatFor != null) {
            Twitch.watching.disconnect();
            this.twitchChatFor = null;
        }

        if (from == PhoneUiBase.App.VIDEO_SHORTS) {
            WebView.stop();
            this.shortsComments = false;
        }
    }

    void onLeaveVideo() {
        WebView.stop();
        if (this.twitchChatFor != null) {
            Twitch.watching.disconnect();
            this.twitchChatFor = null;
        }

        this.stopYouTubeChat();
    }

    public boolean debugTapSide(boolean twitch) {
        return this.switchW == 0 ? false : this.debugTap(this.switchX + (twitch ? this.switchW * 3 / 4 : this.switchW / 4), this.switchY + 5);
    }

    public String videoFeedKey() {
        return this.videoFeed;
    }

    public void debugReloadCastSide() {
        this.castSideLoaded = false;
        this.videoFeed = "trending";
        this.youtubeFeed = "trending";
        this.twitchFeed = "";
    }

    public void debugOpenVideos() {
        this.go(PhoneUiBase.App.VIDEOS);
    }

    public void debugTwitchSearch(String q) {
        this.videoSearchField.set(q);
        this.searchVideos();
    }

    public void debugVideoFeed(String key) {
        this.videoFeed = key;
        this.scroll = 0;
        this.go(PhoneUiBase.App.VIDEOS);
    }

    public void debugPlayTap() {
        if (this.watching != null) {
            this.play(this.watching);
        }
    }

    public void debugPlayerCenterTap() {
        int pw = this.sw - 4;
        int ph = pw * 9 / 16;
        int px = this.sx + 2;
        int py = this.sy + 31 + 2;
        WebView.click(px, py, pw, ph, px + pw / 2.0, py + ph / 2.0);
    }

    public boolean debugTapSignInAgain() {
        int[] at = this.signInAgainAt;
        this.signInAgainAt = null;
        return at != null && this.debugTap(at[0], at[1]);
    }

    public boolean debugTapSideways() {
        return this.watching != null && WebView.playing(this.watching.id())
            ? this.debugTap(this.playerX + this.playerW - 22, this.playerY + this.playerH - 8)
            : this.debugTap(this.playerX + this.playerW - 8, this.playerY + this.playerH - 8);
    }

    public boolean debugTapUpright() {
        return this.debugTap(this.sx + this.sw - 8, this.sy + this.sh - 8);
    }

    public String watchingId() {
        return this.watching == null ? null : this.watching.id();
    }

    public void debugWatch(BlockCast.Video v) {
        this.watch(v);
    }

    public void debugOpenList(String key, String title) {
        this.openList(key, title);
    }

    public void debugLibrary() {
        this.go(PhoneUiBase.App.VIDEO_LIBRARY);
    }

    public void debugShorts(String key) {
        this.openShorts(key);
    }

    public void debugShortsStep(int by) {
        this.shortsStep(by);
    }

    public int debugShortIndex() {
        return this.shortIndex;
    }

    public void debugShortsComments(boolean open) {
        this.shortsComments = open;
        this.scroll = 0;
    }

    public void debugVideoPanel(int panel) {
        this.videoPanel = panel;
        this.scroll = 0;
    }

    public void debugRate(String rating) {
        if (this.watching != null) {
            this.rateVideo(this.watching.id(), rating);
        }
    }

    public void debugComment(String text, String replyToId) {
        this.replyTo = null;

        for (YouTube.Comment c : YouTube.comments("video:" + this.commentsFor).list) {
            if (c.id().equals(replyToId)) {
                this.replyTo = c;
            }
        }

        this.commentField.set(text);
        this.sendComment();
    }

    public void debugOpenReplies(String commentId) {
        this.openReplies.add(commentId);
    }

    public String debugCommentNote() {
        return this.commentNote;
    }

    public void debugSearch(String q, boolean channels) {
        this.videoFeed = (channels ? "chsearch:" : "search:") + q;
        this.scroll = 0;
        this.go(PhoneUiBase.App.VIDEOS);
    }

    public void debugNewPlaylist(String name, BlockCast.Video v) {
        this.startNewPlaylist(v);
        this.playlistNameField.set(name);
        this.createPlaylist();
    }
}
