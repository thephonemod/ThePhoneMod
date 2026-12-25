package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.chat.ChatVideos;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.live.Mitch;
import dev.thephonemod.media.Images;
import dev.thephonemod.net.Admin;
import dev.thephonemod.net.CommentThreads;
import dev.thephonemod.net.Mine;
import dev.thephonemod.net.Social;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.video.Clip;
import dev.thephonemod.video.FrameStore;
import dev.thephonemod.video.Sound;
import dev.thephonemod.video.SoundPlayer;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;

abstract class MineScreens extends MusicScreens {
    static final int MINE_COLOR = 0xFF00C2A8;
    int mineAt;
    boolean minePaused;
    final PhoneUiBase.Field mineCaptionField = new PhoneUiBase.Field(150);
    final PhoneUiBase.Field mineTextField = new PhoneUiBase.Field(60);
    final PhoneUiBase.Field mineCommentField = new PhoneUiBase.Field(200);
    boolean mineCommentsOpen;
    String mineAuthorName = "";
    Clip editing;
    Clip.Edit edit;
    private final Images.LiveTexture editPreview = new Images.LiveTexture("mine/edit", true);
    private BufferedImage captionLayer;
    private String captionLayerFor = "";
    private long editStarted;
    private int editShown = -1;
    boolean mineSoundOn = true;
    private Sound editSound;
    private Clip.Edit editSoundFor;
    private int mineCommentScroll;
    private Social.Comment mineReplyTo;
    private long mineReplyVideo;
    private long mineThreadsVideo;
    private final Set<Long> mineOpenThreads = new HashSet<>();
    String mineExporting = "";
    private Clip.Edit previewEdit;
    private Clip previewClip;

    void openMine() {
        this.mineAt = 0;
        this.minePaused = false;
        if (!Mine.loaded || Mine.feed.isEmpty()) {
            Mine.refresh();
        }
    }

    private long viewing1;
    private long viewingSince;
    private final java.util.Set<Long> viewed = new java.util.HashSet<>();

    private void countView(long id) {
        long now = System.currentTimeMillis();
        if (id != this.viewing1) {
            this.viewing1 = id;
            this.viewingSince = now;
        } else if (now - this.viewingSince > 2000L && this.viewed.add(id)) {
            dev.thephonemod.games.Rewards.count("mine_views");
        }
    }

    void drawMine(Gfx g) {
        boolean mineOnly = Mine.feedAuthor.equals(Compat.myId());
        boolean following = Mine.feedAuthor.equals(Proto.FOLLOWING);
        boolean someone = !mineOnly && !following && !Mine.feedAuthor.equals(Proto.NO_ONE);
        int top = this.header(g, mineOnly ? "Your videos" : (someone ? "@" + this.mineAuthorName : "Mine"), true, 32);
        this.iconButton(g, Icons.PLUS, this.sx + this.sw - 10, this.sy + 22, 10, 0xFF00C2A8, this::newMineVideo);
        this.iconButton(g, Icons.PERSON, this.sx + this.sw - 24, this.sy + 22, 9, mineOnly ? 0xFF00C2A8 : -1, () -> {
            Mine.showAuthor(mineOnly ? Proto.NO_ONE : Compat.myId());
            this.mineAt = 0;
            this.mineCommentsOpen = false;
        });
        if (Social.available() && !mineOnly && !someone) {
            top = this.feedTabs(g, top, following, 0xFF00C2A8, () -> {
                if (!Mine.feedAuthor.equals(Proto.NO_ONE)) {
                    Mine.showAuthor(Proto.NO_ONE);
                    this.mineAt = 0;
                    this.mineCommentsOpen = false;
                }
            }, () -> {
                if (!Mine.feedAuthor.equals(Proto.FOLLOWING)) {
                    Mine.showAuthor(Proto.FOLLOWING);
                    this.mineAt = 0;
                    this.mineCommentsOpen = false;
                }
            });
        } else if (following) {
            Mine.showAuthor(Proto.NO_ONE);
        }

        int bottom = this.sy + this.sh - 8;
        if (!ThePhoneMod.relay.online()) {
            this.centered(g, ThePhoneMod.noService(), this.sx + this.sw / 2, (top + bottom) / 2, 0xFF9A9AA4);
        } else if (Mine.feed.isEmpty()) {
            if (!Mine.loading && Mine.loaded) {
                this.centeredScaled(
                    g,
                    mineOnly ? "You haven't posted yet" : (following ? "Nobody you follow has posted" : (someone ? "No videos yet" : "No videos yet")),
                    this.sx + this.sw / 2,
                    (top + bottom) / 2 - 14,
                    0.8F,
                    0xFF9A9AA4
                );
                if (following || someone) {
                    return;
                }

                this.button(g, this.sx + this.sw / 2 - 35, (top + bottom) / 2, 70, 14, "Make one", 0xFF00C2A8, -1, this::newMineVideo);
            } else {
                Mine.loadMore();
                this.centeredScaled(g, "Loading...", this.sx + this.sw / 2, (top + bottom) / 2, 0.75F, 0xFF9A9AA4);
            }
        } else {
            this.mineAt = Math.max(0, Math.min(this.mineAt, Mine.feed.size() - 1));
            if (this.mineAt >= Mine.feed.size() - 3 && Mine.more) {
                Mine.loadMore();
            }

            Mine.Post p = Mine.feed.get(this.mineAt);
            this.countView(p.id);
            int areaH = bottom - top - 2;
            int vh = areaH;
            int vw = vh * 144 / 256;
            if (vw > this.sw - 4) {
                vw = this.sw - 4;
                vh = vw * 256 / 144;
            }

            int vx = this.sx + (this.sw - vw) / 2;
            int vy = top + 1;
            g.fill(this.sx, top, this.sx + this.sw, bottom, 0xFF000000);
            Mine.Playing pl = Mine.player(p.id);
            if (pl.prepare(this.minePaused)) {
                g.image(pl.texture.id, vx, vy, vw, vh, 0, 0, pl.texture.width, pl.texture.height, pl.texture.width, pl.texture.height);
            } else {
                Images.LiveTexture t = Mine.thumb(p);
                if (t != null && t.prepare()) {
                    g.image(t.id, vx, vy, vw, vh, 0, 0, t.width, t.height, t.width, t.height);
                }

                float dl = pl.download();
                String what = pl.failed ? "Couldn't play this video" : (dl >= 0.0F && dl < 1.0F ? "Loading " + Math.round(dl * 100.0F) + "%" : "Loading...");
                if (!pl.failed && dl >= 0.0F) {
                    int r = 13;
                    int cx = this.sx + this.sw / 2;
                    int cy = vy + vh / 2 - 16;
                    circle(g, cx, cy, r + 1, -2013265920);
                    int segs = 36;
                    int lit = Math.round(segs * Math.min(1.0F, dl));

                    for (int i = 0; i < segs; i++) {
                        double a = (-Math.PI / 2) + i * 2 * Math.PI / segs;
                        int px = cx + (int)Math.round(Math.cos(a) * (r - 2));
                        int py = cy + (int)Math.round(Math.sin(a) * (r - 2));
                        g.fill(px - 1, py - 1, px + 1, py + 1, i < lit ? 0xFF00C2A8 : 1442840575);
                    }
                }

                this.centeredScaled(g, what, this.sx + this.sw / 2, vy + vh / 2, 0.7F, -1);
            }

            if (this.minePaused && pl.ready()) {
                circle(g, this.sx + this.sw / 2, vy + vh / 2, 10, -1728053248);
                Icons.centered(g, Icons.PLAY, this.sx + this.sw / 2 + 1, vy + vh / 2, 11.0F, -1);
            }

            this.hit(vx, vy, vx + vw, vy + vh, () -> this.minePaused = !this.minePaused);
            g.fill(vx, vy + vh - 1, vx + Math.round(vw * pl.progress()), vy + vh, -855638017);
            g.fill(vx, vy + vh - 28, vx + vw, vy + vh - 1, 1711276032);
            String handle = "@" + PhoneData.nick(p.author, p.name);
            g.textScaled(this.ellipsize(handle, (int)((vw - 26) / 0.65F)), vx + 3, vy + vh - 26, 0.65F, -1);
            List<String> cap = this.wrapMax(p.author.equals(Compat.myId()) ? p.caption : clean(p.caption), (int)((vw - 26) / 0.58F), 2);
            int cy = vy + vh - 18;

            for (int i = 0; i < Math.min(2, cap.size()); i++) {
                g.textScaled(cap.get(i), vx + 3, cy, 0.58F, 0xFFE6E6EC);
                cy += 7;
            }

            int bx = vx + vw - 11;
            int by = vy + vh - 58;
            if (pl.sound != null) {
                boolean muted = Config.mineMuted;
                this.roundButton(g, bx, by - 20, 7, muted ? Icons.SPEAKER_OFF : Icons.SPEAKER, -2013265920, -1, () -> {
                    Config.mineMuted = !Config.mineMuted;
                    Config.save();
                    if (Config.mineMuted) {
                        SoundPlayer.stop();
                    }
                });
            }

            this.roundButton(g, bx, by - (pl.sound != null ? 40 : 20), 7, Icons.SEND, -2013265920, -1, () -> this.mineVideoMenu(pl));
            this.roundButton(g, bx, by, 8, Icons.HEART, p.liked ? 0xFFFF2D55 : -2013265920, -1, () -> Mine.like(p));
            this.centeredScaled(g, String.valueOf(p.likes), bx, by + 9, 0.55F, -1);
            by += 22;
            if (Social.available()) {
                List<Social.Comment> cs = Social.mineComments.get(p.id);
                this.roundButton(g, bx, by, 7, Icons.MESSAGE, this.mineCommentsOpen ? 0xFF00C2A8 : -2013265920, -1, () -> {
                    this.mineCommentsOpen = !this.mineCommentsOpen;
                    if (this.mineCommentsOpen) {
                        Social.loadMineComments(p.id);
                    } else {
                        this.focused = null;
                    }
                });
                this.centeredScaled(g, cs == null ? "" : String.valueOf(cs.size()), bx, by + 8, 0.55F, -1);
                by += 20;
            }

            if (p.author.equals(Compat.myId())) {
                this.roundButton(
                    g,
                    bx,
                    by,
                    7,
                    Icons.CLOSE,
                    -2013265920,
                    0xFFFF6961,
                    () -> this.openPopup("Your video", List.of(new PhoneUiBase.PopItem("Delete video", 0xFFFF3B30, () -> {
                        Mine.delete(p);
                        this.toast("Deleted");
                    })))
                );
            } else if (Admin.admin) {
                this.roundButton(
                    g,
                    bx,
                    by,
                    7,
                    Icons.FLAG,
                    -2013265920,
                    -1,
                    () -> this.openPopup(
                        "Video by " + p.name,
                        List.of(
                            new PhoneUiBase.PopItem("Report", 0xFFFF9F0A, () -> this.openReport(7, p.id, p.author, p.name, "Mine video: " + p.caption)),
                            new PhoneUiBase.PopItem(
                                "Delete video (" + Admin.role() + ")",
                                0xFFFF3B30,
                                () -> this.openPopup("Delete this video for everyone?", List.of(new PhoneUiBase.PopItem("Delete", 0xFFFF3B30, () -> {
                                    Admin.run("mine delete " + p.id);
                                    this.toast("Deleted as " + Admin.role());
                                })))
                            )
                        )
                    )
                );
            } else {
                this.roundButton(g, bx, by, 7, Icons.FLAG, -2013265920, -1, () -> this.openReport(7, p.id, p.author, p.name, "Mine video: " + p.caption));
            }

            UUID au = p.author;
            String an = p.name;
            this.hit(
                vx + 1, vy + vh - 28, vx + 6 + Math.min(vw - 26, Math.round(this.font().width(handle) * 0.65F)), vy + vh - 19, () -> this.openChannel(au, an)
            );
            if (this.mineCommentsOpen) {
                this.drawMineComments(g, p, vx, vy + vh / 3, vw, vh - vh / 3);
            }

            this.centeredScaled(g, this.mineAt + 1 + "/" + Mine.feed.size() + (Mine.more ? "+" : ""), this.sx + this.sw / 2, top + 3, 0.55F, -1426063361);
            g.textScaled(p.views + " views", vx + 3, top + 3, 0.55F, -1426063361);
        }
    }

    private void drawMineComments(Gfx g, Mine.Post p, int x, int y, int w, int h) {
        int firstHit = this.hits.size();
        this.hit(x, y, x + w, y + h, () -> {});
        roundRect(g, x, y, w, h, 6, -267119592);
        g.textScaled("§lComments", x + 5, y + 4, 0.7F, -1);
        Icons.centered(g, Icons.CLOSE, x + w - 7, y + 7, 7.0F, 0xFF9A9AA4);
        this.hit(x + w - 14, y, x + w, y + 14, () -> {
            this.mineCommentsOpen = false;
            this.focused = null;
        });
        List<Social.Comment> cs = Social.mineComments.get(p.id);
        boolean canReply = Social.repliesOffered();
        if (this.mineReplyTo != null
            && (!canReply || this.mineReplyVideo != p.id || cs == null || cs.stream().noneMatch(cx -> cx.id() == this.mineReplyTo.id()))) {
            this.mineReplyTo = null;
        }

        if (this.mineThreadsVideo != p.id) {
            this.mineThreadsVideo = p.id;
            this.mineOpenThreads.clear();
        }

        int listTop = y + 14;
        int listBottom = y + h - (this.mineReplyTo != null ? 27 : 18);
        g.scissor(x, listTop, x + w, listBottom);
        int firstListHit = this.hits.size();
        if (cs == null) {
            this.centeredScaled(g, "Loading...", x + w / 2, listTop + 10, 0.65F, 0xFF9A9AA4);
        } else if (cs.isEmpty()) {
            this.centeredScaled(g, "No comments yet. Say something!", x + w / 2, listTop + 10, 0.6F, 0xFF9A9AA4);
        } else {
            List<CommentThreads.Row<Social.Comment>> rows = Social.mineRows(p.id, this.mineOpenThreads);
            int cy = listBottom - 2 + this.mineCommentScroll;

            for (int i = rows.size() - 1; i >= 0; i--) {
                CommentThreads.Row<Social.Comment> row = rows.get(i);
                int ix = row.reply() ? 10 : 0;
                if (row.comment() == null) {
                    cy -= 10;
                    if (cy + 8 < listTop - 30) {
                        break;
                    }

                    String more = "View " + row.more() + " more repl" + (row.more() == 1 ? "y" : "ies");
                    g.textScaled(this.ellipsize(more, (int)((w - 20 - ix) / 0.55F)), x + 7 + ix, cy + 1, 0.55F, 0xFF6EA8FF);
                    long thread = row.thread();
                    this.hit(x + 2 + ix, cy - 1, x + w - 2, cy + 8, () -> this.mineOpenThreads.add(thread));
                } else {
                    Social.Comment c = row.comment();
                    boolean mineC = c.author().equals(Compat.myId());
                    List<String> lines = this.wrap(mineC ? c.text() : clean(c.text()), (int)((w - 22 - ix) / 0.6F));
                    int ch = 8 + lines.size() * 7;
                    cy -= ch + 2;
                    if (cy + ch < listTop - 30) {
                        break;
                    }

                    if (row.reply()) {
                        g.fill(x + 4 + ix - 6, cy, x + 5 + ix - 6, cy + ch, 1090519039);
                    }

                    if (this.mineReplyTo != null && this.mineReplyTo.id() == c.id()) {
                        g.fill(x + 2 + ix, cy - 1, x + w - 2, cy + ch + 1, 711895295);
                    }

                    this.avatar(g, c.author(), c.name(), x + 7 + ix, cy + 4, 3);
                    String nm = PhoneData.nick(c.author(), c.name());
                    g.textScaled(
                        this.ellipsize(nm, (int)((w - 40 - ix - (canReply ? 20 : 0)) / 0.55F)) + "  " + ago(c.time()), x + 13 + ix, cy + 1, 0.55F, 0xFF9A9AA4
                    );
                    int ly = cy + 8;

                    for (String l : lines) {
                        g.textScaled(l, x + 13 + ix, ly, 0.6F, 0xFFE6E6EC);
                        ly += 7;
                    }

                    UUID au = c.author();
                    String an = c.name();
                    long cid = c.id();
                    boolean canDelete = mineC || p.author.equals(Compat.myId());
                    this.hit(x + 2 + ix, cy, x + w - 2, cy + ch, () -> {
                        List<PhoneUiBase.PopItem> items = new ArrayList<>();
                        if (canReply) {
                            items.add(new PhoneUiBase.PopItem("Reply", 0xFF6EA8FF, () -> this.startMineReply(p.id, c)));
                        }

                        items.add(new PhoneUiBase.PopItem("View channel", -1, () -> this.openChannel(au, an)));
                        if (canDelete) {
                            items.add(new PhoneUiBase.PopItem("Delete comment", 0xFFFF3B30, () -> Social.deleteMineComment(p.id, cid)));
                        }

                        if (!mineC) {
                            items.add(new PhoneUiBase.PopItem("Report", 0xFFFF9F0A, () -> this.openReport(8, cid, au, an, c.text())));
                        }

                        this.openPopup(nm, items);
                    });
                    if (canReply) {
                        int rw = (int)(this.font().width("Reply") * 0.55F);
                        int rx = x + w - 6 - rw;
                        boolean active = this.mineReplyTo != null && this.mineReplyTo.id() == c.id();
                        g.textScaled("Reply", rx, cy + 1, 0.55F, active ? 0xFF6EA8FF : 0xFFB8B8C2);
                        this.hit(rx - 3, cy - 1, x + w - 2, cy + 7, () -> this.startMineReply(p.id, c));
                    }
                }
            }
        }

        g.endScissor();
        this.clipHits(firstListHit, listTop, listBottom);
        if (this.mineReplyTo != null) {
            String who = PhoneData.nick(this.mineReplyTo.author(), this.mineReplyTo.name());
            g.textScaled(this.ellipsize("Replying to " + who, (int)((w - 20) / 0.55F)), x + 5, y + h - 25, 0.55F, 0xFF9A9AA4);
            this.iconButton(g, Icons.CLOSE, x + w - 8, y + h - 22, 6, 0xFF9A9AA4, this::cancelMineReply);
        }

        this.field(g, this.mineCommentField, x + 3, y + h - 16, w - 22, 13, this.mineReplyTo == null ? "Add a comment" : "Add a reply");
        this.roundButton(g, x + w - 9, y + h - 10, 6, Icons.SEND, 0xFF00C2A8, -1, () -> this.sendMineComment(p.id));
    }

    private void startMineReply(long video, Social.Comment c) {
        this.mineReplyTo = c;
        this.mineReplyVideo = video;
        String cur = this.mineCommentField.get();
        if (cur.isBlank() || cur.startsWith("@")) {
            this.mineCommentField.set("@" + c.name() + " ");
        }

        this.focused = this.mineCommentField;
    }

    private void cancelMineReply() {
        if (this.mineReplyTo != null && this.mineCommentField.get().strip().equals("@" + this.mineReplyTo.name())) {
            this.mineCommentField.set("");
        }

        this.mineReplyTo = null;
    }

    void sendMineComment(long video) {
        String t = this.mineCommentField.get().strip();
        if (!t.isEmpty()) {
            Social.Comment to = this.mineReplyTo != null && this.mineReplyVideo == video ? this.mineReplyTo : null;
            if (to == null || !t.equals("@" + to.name())) {
                Social.commentMine(video, t, to == null ? 0L : to.id());
                this.mineCommentField.set("");
                if (to != null) {
                    this.mineOpenThreads.add(to.parent() != 0L ? to.parent() : to.id());
                    this.mineReplyTo = null;
                }

                this.mineCommentScroll = 0;
            }
        }
    }

    boolean submitMineComment() {
        if (this.focused == this.mineCommentField && this.app == PhoneUiBase.App.MINE && !Mine.feed.isEmpty()) {
            this.sendMineComment(Mine.feed.get(Math.max(0, Math.min(this.mineAt, Mine.feed.size() - 1))).id);
            return true;
        } else {
            return false;
        }
    }

    public String debugMineReply(long comment) {
        if (Mine.feed.isEmpty()) {
            return "";
        }

        long video = Mine.feed.get(Math.max(0, Math.min(this.mineAt, Mine.feed.size() - 1))).id;

        for (Social.Comment c : Social.mineComments.getOrDefault(video, List.of())) {
            if (c.id() == comment) {
                this.startMineReply(video, c);
            }
        }

        return this.mineReplyTo == null ? "" : "to=" + this.mineReplyTo.name() + " field='" + this.mineCommentField.get() + "'";
    }

    public void debugMineCommentText(String text, boolean append) {
        if (!Mine.feed.isEmpty()) {
            this.mineCommentField.set(append ? this.mineCommentField.get() + text : text);
            this.sendMineComment(Mine.feed.get(Math.max(0, Math.min(this.mineAt, Mine.feed.size() - 1))).id);
        }
    }

    boolean mineScroll(double amount) {
        if (this.mineCommentsOpen) {
            this.mineCommentScroll = Math.max(0, this.mineCommentScroll + (amount > 0.0 ? 8 : -8));
            return true;
        }

        int before = this.mineAt;
        this.mineAt = Math.max(0, Math.min(Mine.feed.size() - 1, this.mineAt + (amount < 0.0 ? 1 : -1)));
        if (this.mineAt != before) {
            this.minePaused = false;
        }

        return true;
    }

    void newMineVideo() {
        this.openPopup("New video", List.of(new PhoneUiBase.PopItem("Record with the camera", -1, () -> {
            if (ThePhoneMod.calls.state() == CallManager.State.NONE && !Mitch.streaming()) {
                this.cameraVideo = true;
                this.go(PhoneUiBase.App.CAMERA);
            } else {
                this.toast("You can't record during a call or a stream");
            }
        }), new PhoneUiBase.PopItem("Pick a video file (MP4)", -1, this::pickMineFile)));
    }

    void pickMineFile() {
        this.toast("Choose a video in the window that opens");
        Compat.openVideoDialog("Pick a video for Mine", picked -> {
            String f = picked != null && picked.isEmpty() ? this.newestInVideosFolder() : picked;
            if (f != null) {
                Minecraft.getInstance().execute(() -> this.toast("Reading the video..."));

                try {
                    Clip c = Clip.fromFile(Path.of(f));
                    Minecraft.getInstance().execute(() -> this.openEditor(c));
                } catch (Throwable e) {
                    ThePhoneMod.LOG.info("The Phone Mod: couldn't read {} for Mine: {}", f, e.toString());
                    Minecraft.getInstance().execute(() -> this.toast("Couldn't read that video (MP4 with H.264 works best)"));
                }
            }
        });
    }

    private String newestInVideosFolder() {
        Path dir = Config.dataDir().resolve("videos");

        try {
            Files.createDirectories(dir);

            try (Stream<Path> files = Files.list(dir)) {
                Optional<Path> newest = files.filter(f -> f.toString().toLowerCase(Locale.ROOT).endsWith(".mp4"))
                    .max(Comparator.comparingLong(f -> f.toFile().lastModified()));
                if (newest.isPresent()) {
                    return newest.get().toString();
                }
            }
        } catch (Exception ignored) {
        }

        Minecraft.getInstance().execute(() -> {
            Compat.openUrl(dir.toUri().toString());
            this.toast("Put an MP4 in the folder that opened, then pick again");
        });
        return null;
    }

    @Override
    void openEditor(Clip c) {
        this.editing = c;
        this.edit = Clip.Edit.of(c);
        this.mineTextField.set("");
        this.mineCaptionField.set("");
        Mine.postError = "";
        this.editStarted = 0L;
        this.editShown = -1;
        this.mineSoundOn = true;
        this.editSound = null;
        this.editSoundFor = null;
        this.go(PhoneUiBase.App.MINE_EDIT);
    }

    void drawMineEdit(Gfx g) {
        int top = this.header(g, "Edit video", true);
        if (this.editing != null && this.edit != null) {
            if (!this.mineTextField.get().equals(this.edit.caption())) {
                this.edit = new Clip.Edit(
                    this.edit.start(), this.edit.end(), this.edit.speed(), this.edit.filter(), this.edit.reverse(), this.mineTextField.get()
                );
            }

            int ph = Math.min(110, (this.sh - 32) * 45 / 100 - (this.sh < 280 ? 19 : 0)) - (this.editing.sound != null && !this.editing.sound.empty() ? 16 : 0);
            int pw = ph * this.editing.w / this.editing.h;
            int px = this.sx + (this.sw - pw) / 2;
            int py = top + 2;
            g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, 0xFF2A2A32);
            int[] frame = this.previewFrame();
            if (frame != null) {
                this.editPreview.setArgb(frame, this.editing.w, this.editing.h);
            }

            if (this.editPreview.prepare()) {
                g.image(
                    this.editPreview.id, px, py, pw, ph, 0, 0, this.editPreview.width, this.editPreview.height, this.editPreview.width, this.editPreview.height
                );
            }

            if (this.editing.big()) {
                String tag = this.editing.w + "x" + this.editing.h + " · " + this.editing.fps + " fps";
                int tw = Math.round(this.font().width(tag) * 0.5F) + 6;
                roundRect(g, px + pw - tw - 2, py + 2, tw, 7, 3, -2013265920);
                g.textScaled(tag, px + pw - tw + 1, py + 3, 0.5F, -855638017);
            }

            int y = py + ph + 4;
            int x = this.sx + 6;
            int w = this.sw - 12;
            int n = this.editing.frames.size();
            g.fill(x, y + 2, x + w, y + 8, 0xFF2A2A32);
            int a = x + w * this.edit.start() / n;
            int b = x + w * this.edit.end() / n;
            g.fill(a, y + 2, b, y + 8, 0xFF00C2A8);
            g.fill(a - 1, y, a + 1, y + 10, -1);
            g.fill(b - 1, y, b + 1, y + 10, -1);
            this.hit(
                x - 3,
                y - 2,
                x + w + 3,
                y + 12,
                () -> {
                    int at = (int)Math.round((this.clickX - x) / w * n);
                    at = Math.max(0, Math.min(n, at));
                    if (Math.abs(at - this.edit.start()) <= Math.abs(at - this.edit.end())) {
                        at = Math.min(at, this.edit.end() - this.editing.fps / 2);
                    } else {
                        at = Math.max(at, this.edit.start() + this.editing.fps / 2);
                    }

                    boolean isStart = Math.abs(at - this.edit.start()) <= Math.abs(at - this.edit.end());
                    this.edit = isStart
                        ? new Clip.Edit(Math.max(0, at), this.edit.end(), this.edit.speed(), this.edit.filter(), this.edit.reverse(), this.edit.caption())
                        : new Clip.Edit(this.edit.start(), Math.min(n, at), this.edit.speed(), this.edit.filter(), this.edit.reverse(), this.edit.caption());
                    this.editStarted = 0L;
                }
            );
            float secs = Math.min((float)(this.edit.end() - this.edit.start()) / this.editing.fps / this.edit.speed(), this.editing.spec().maxSeconds());
            String len = String.format("%.1fs", secs) + (this.editing.big() ? " / " + this.editing.spec().maxSeconds() + "s" : "");
            y += 12;
            g.textScaled("Trim · " + len, x, y, 0.55F, 0xFF9A9AA4);
            y += 8;
            float[] speeds = new float[]{0.5F, 1.0F, 2.0F};
            int bw = (w - 4) / 3;

            for (int i = 0; i < 3; i++) {
                float s = speeds[i];
                boolean on = this.edit.speed() == s;
                this.button(
                    g,
                    x + i * (bw + 2),
                    y,
                    bw,
                    11,
                    (s == 0.5F ? "0.5" : String.valueOf((int)s)) + "x",
                    on ? 0xFF00C2A8 : 0xFF2A2A32,
                    -1,
                    () -> this.edit = new Clip.Edit(this.edit.start(), this.edit.end(), s, this.edit.filter(), this.edit.reverse(), this.edit.caption())
                );
            }

            y += 14;
            boolean hasSound = this.editing.sound != null && !this.editing.sound.empty();
            int half2 = (w - 2) / 2;
            if (hasSound) {
                this.button(g, x, y + 14, w, 11, this.mineSoundOn ? "Sound on" : "Sound off", this.mineSoundOn ? 0xFF00C2A8 : 0xFF2A2A32, -1, () -> {
                    this.mineSoundOn = !this.mineSoundOn;
                    if (!this.mineSoundOn) {
                        SoundPlayer.stop();
                    }
                });
            }

            this.button(
                g,
                x,
                y,
                half2,
                11,
                this.edit.filter().label,
                this.edit.filter() == Clip.Filter.NONE ? 0xFF2A2A32 : 0xFF00C2A8,
                -1,
                () -> {
                    Clip.Filter[] all = Clip.Filter.values();
                    this.edit = new Clip.Edit(
                        this.edit.start(),
                        this.edit.end(),
                        this.edit.speed(),
                        all[(this.edit.filter().ordinal() + 1) % all.length],
                        this.edit.reverse(),
                        this.edit.caption()
                    );
                }
            );
            this.button(
                g,
                x + half2 + 2,
                y,
                half2,
                11,
                "Backwards",
                this.edit.reverse() ? 0xFF00C2A8 : 0xFF2A2A32,
                -1,
                () -> this.edit = new Clip.Edit(
                    this.edit.start(), this.edit.end(), this.edit.speed(), this.edit.filter(), !this.edit.reverse(), this.edit.caption()
                )
            );
            y += hasSound ? 28 : 14;
            this.field(g, this.mineTextField, x, y, w, 12, "Words on the video");
            y += 15;
            this.field(g, this.mineCaptionField, x, y, w, 12, "Caption");
            y += 15;
            boolean busy = !Mine.posting.isEmpty();
            boolean cancellable = busy && Mine.canCancel();
            int pwid = cancellable ? w - 42 : w;
            this.button(g, x, y, pwid, 14, busy ? Mine.posting : "Post to Mine", busy ? 0xFF2A2A32 : 0xFF00C2A8, -1, () -> {
                if (!busy) {
                    this.focused = null;
                    Mine.post(this.editing, this.edit, this.mineCaptionField.get().strip(), this.mineSoundOn);
                }
            });
            if (busy) {
                int pc = Mine.uploadPercent >= 0 ? Mine.uploadPercent : Mine.encodePercent;
                if (pc >= 0) {
                    g.fill(x + 1, y + 12, x + 1 + (pwid - 2) * Math.min(100, pc) / 100, y + 13, 0xFF00C2A8);
                }
            }

            if (cancellable) {
                this.button(g, x + w - 40, y, 40, 14, "Cancel", 0xFF3A2A2E, 0xFFFF8A80, () -> {
                    Mine.cancelPost();
                    this.toast("Posting cancelled");
                });
            }

            y += 17;
            int half = (w - 2) / 2;
            boolean making = !this.mineExporting.isEmpty();
            this.button(g, x, y, half, 12, making && this.mineExporting.startsWith("Sav") ? this.mineExporting : "Save as MP4", 0xFF2A2A32, -1, () -> {
                if (this.mineExporting.isEmpty()) {
                    this.saveEditedMp4();
                }
            });
            this.button(
                g, x + w - half, y, half, 12, making && this.mineExporting.startsWith("Prep") ? this.mineExporting : "Send to...", 0xFF2A2A32, -1, () -> {
                    if (this.mineExporting.isEmpty()) {
                        this.sendEditedVideo();
                    }
                }
            );
            y += 15;
            if (!Mine.postError.isEmpty()) {
                for (String l : this.wrap(Mine.postError, (int)(w / 0.6F))) {
                    g.textScaled(l, x, y, 0.6F, 0xFFFF8A80);
                    y += 7;
                }
            }
        }
    }

    private Sound editedSound() {
        return this.mineSoundOn && this.editing.sound != null && !this.editing.sound.empty() ? this.editing.soundFor(this.edit) : null;
    }

    void saveEditedMp4() {
        Clip r = this.editing.rendered(this.edit);
        Sound s = this.editedSound();
        this.mineExporting = "Saving...";
        ChatVideos.saveMp4(r, s == null ? null : s.pcm, pc -> {
            if (!this.mineExporting.isEmpty()) {
                this.mineExporting = "Saving " + pc + "%";
            }
        }, f -> {
            this.mineExporting = "";
            this.onVideoSaved(f);
        }, err -> {
            this.mineExporting = "";
            this.toast(err);
        });
    }

    void sendEditedVideo() {
        Clip r = this.editing.rendered(this.edit);
        Sound s = this.editedSound();
        this.prepareAndPick(r, s, PhoneUiBase.App.MINE_EDIT);
    }

    void prepareAndPick(Clip clip, Sound s, PhoneUiBase.App from) {
        this.mineExporting = "Preparing...";
        ChatVideos.prepare(clip, s, r -> {
            this.mineExporting = "";
            if (this.app != from) {
                this.toast("Sending cancelled");
            } else {
                if (r.video().shortened()) {
                    this.toast("Shortened to " + String.format(Locale.ROOT, "%.1f", r.video().seconds()) + "s to fit in a message");
                }

                this.pendingShare = r.text();
                this.pendingSharePhoto = r.file();
                this.pendingShareLabel = "a video (" + duration(Math.max(1, Math.round(r.video().seconds()))) + ")";
                this.go(PhoneUiBase.App.MESSAGES);
            }
        }, err -> {
            this.mineExporting = "";
            this.toast(err);
        });
    }

    private void mineVideoMenu(Mine.Playing pl) {
        if (!pl.ready()) {
            this.toast("Still loading...");
        } else {
            this.openPopup("This video", List.of(new PhoneUiBase.PopItem("Save as MP4", -1, () -> {
                this.toast("Saving video...");
                Mine.saveOf(pl, this::onVideoSaved, this::toast);
            }), new PhoneUiBase.PopItem("Send to...", -1, () -> {
                this.toast("Preparing video...");
                Mine.clipOf(pl, true, c -> this.prepareAndPick(c, c.sound, PhoneUiBase.App.MINE), this::toast);
            })));
        }
    }

    private int[] previewFrame() {
        int count = (int)Math.max(1.0F, Math.min((this.edit.end() - this.edit.start()) / this.edit.speed(), this.editing.spec().maxFrames()));
        long now = System.currentTimeMillis();
        if (this.editStarted == 0L) {
            this.editStarted = now;
        }

        int i = (int)((now - this.editStarted) * this.editing.fps / 1000L % count);
        int src = this.edit.reverse() ? this.edit.start() + (int)((count - 1 - i) * this.edit.speed()) : this.edit.start() + (int)(i * this.edit.speed());
        src = Math.max(0, Math.min(this.editing.frames.size() - 1, src));
        if (!this.edit.caption().equals(this.captionLayerFor)) {
            this.captionLayerFor = this.edit.caption();
            this.captionLayer = this.captionLayerFor.isBlank() ? null : Clip.captionLayer(this.captionLayerFor, this.editing.w, this.editing.h);
        }

        if (this.mineSoundOn && this.editing.sound != null && !this.editing.sound.empty()) {
            Clip.Edit key = new Clip.Edit(this.edit.start(), this.edit.end(), this.edit.speed(), Clip.Filter.NONE, this.edit.reverse(), "");
            if (!key.equals(this.editSoundFor)) {
                this.editSoundFor = key;
                Clip c = this.editing;
                new Thread(() -> {
                    Sound made = c.soundFor(key);
                    Minecraft.getInstance().execute(() -> {
                        if (this.editing == c && key.equals(this.editSoundFor)) {
                            this.editSound = made;
                        }
                    });
                }, "The Phone Mod video sound edit").start();
            }

            long len = count * 1000L / this.editing.fps;
            SoundPlayer.drive(this.editing, this.editSound, (now - this.editStarted) % len, len, true, SoundPlayer.masterVolume());
        }

        if (src == this.editShown && this.edit.equals(this.previewEdit) && this.previewClip == this.editing) {
            return null;
        }

        int[] raw = this.editing.frames instanceof FrameStore fs ? fs.peek(src) : this.editing.frames.get(src);
        if (raw == null) {
            return null;
        }

        this.editShown = src;
        this.previewEdit = this.edit;
        this.previewClip = this.editing;
        return Clip.apply(raw, this.edit.filter(), this.captionLayer, this.editing.w, this.editing.h);
    }

    @Override
    public void onMinePosted(long id) {
        if (this.app == PhoneUiBase.App.MINE_EDIT) {
            this.editing = null;
            this.toast("Posted to Mine");
            this.back.clear();
            this.app = PhoneUiBase.App.HOME;
            this.go(PhoneUiBase.App.MINE);
            this.mineAt = 0;
        }
    }

    public void debugMineEdit(Clip c, String text, String caption, int filter, float speed, boolean reverse) {
        this.openEditor(c);
        this.mineTextField.set(text);
        this.mineCaptionField.set(caption);
        this.edit = new Clip.Edit(0, c.frames.size(), speed, Clip.Filter.values()[filter], reverse, text);
    }

    public void debugMineSave() {
        this.saveEditedMp4();
    }

    public void debugMineSend() {
        this.sendEditedVideo();
    }

    public String debugMineExporting() {
        return this.mineExporting;
    }

    public void debugMinePost() {
        Mine.post(this.editing, this.edit, this.mineCaptionField.get().strip(), this.mineSoundOn);
    }

    public void debugMineFeedMenu(String choice) {
        if (!Mine.feed.isEmpty()) {
            Mine.Playing pl = Mine.player(Mine.feed.get(Math.max(0, Math.min(this.mineAt, Mine.feed.size() - 1))).id);
            if (choice.equals("Save as MP4")) {
                Mine.saveOf(pl, this::onVideoSaved, this::toast);
            } else {
                Mine.clipOf(pl, true, c -> this.prepareAndPick(c, c.sound, PhoneUiBase.App.MINE), this::toast);
            }
        }
    }

    public void debugMineAt(int i) {
        this.mineAt = i;
    }
}
