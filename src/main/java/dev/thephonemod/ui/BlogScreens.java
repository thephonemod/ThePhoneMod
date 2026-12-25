package dev.thephonemod.ui;

import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.games.Rewards;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.Photos;
import dev.thephonemod.net.Admin;
import dev.thephonemod.net.Blog;
import dev.thephonemod.net.CommentThreads;
import dev.thephonemod.net.Social;
import dev.thephonemod.proto.Proto;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

abstract class BlogScreens extends StyleScreens {
    private long blogOpen;
    final PhoneUiBase.Field blogTitleField = new PhoneUiBase.Field(80);
    final PhoneUiBase.Field blogBodyField = new PhoneUiBase.Field(4000);
    final PhoneUiBase.Field blogCommentField = new PhoneUiBase.Field(500);
    private long confirmDeleteComment;
    private Blog.Comment blogReplyTo;
    private final Set<Long> blogOpenThreads = new HashSet<>();

    private List<String> wrapParagraphs(String text, int maxW) {
        List<String> out = new ArrayList<>();

        for (String para : text.split("\n", -1)) {
            if (para.isBlank()) {
                out.add("");
            } else {
                out.addAll(this.wrap(para.strip(), maxW));
            }
        }

        return out;
    }

    private static String blogDate(long time) {
        long age = System.currentTimeMillis() - time;
        return age < 604800000L
            ? ago(time) + (age < 60000L ? "" : " ago")
            : Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH));
    }

    private void openPost(long id) {
        this.blogOpen = id;
        this.confirmDeletePost = false;
        this.confirmDeleteComment = 0L;
        this.blogCommentField.set("");
        this.blogReplyTo = null;
        this.blogOpenThreads.clear();
        this.go(PhoneUiBase.App.BLOG_POST);
    }

    public void onOwnPostPublished(long id) {
        this.blogTitleField.set("");
        this.blogBodyField.set("");
        Rewards.reach("blogger");
        if (this.app == PhoneUiBase.App.BLOG_WRITE) {
            this.focused = null;
            this.blogOpen = id;
            this.confirmDeletePost = false;
            this.app = PhoneUiBase.App.BLOG_POST;
            this.scroll = 0;
        }

        this.toast("Posted");
    }

    public void onPostDeleted(long id) {
        if (this.app == PhoneUiBase.App.BLOG_POST && this.blogOpen == id) {
            this.goBack();
            this.toast("That post was deleted");
        }
    }

    void drawBlog(Gfx g) {
        int top = this.header(g, "Blog", true);
        this.button(g, this.sx + this.sw - 34, this.sy + 16, 30, 12, "Write", 0xFF2F7CF6, -1, () -> this.go(PhoneUiBase.App.BLOG_WRITE));
        if (!Blog.loaded && !Blog.loading && ThePhoneMod.relay.online()) {
            Blog.refresh();
        }

        if (Social.available()) {
            top = this.feedTabs(g, top, Blog.filter.equals(Proto.FOLLOWING), 0xFF5AC8FA, () -> {
                Blog.setFilter(Proto.NO_ONE);
                this.scroll = 0;
            }, () -> {
                Blog.setFilter(Proto.FOLLOWING);
                this.scroll = 0;
            });
        } else if (!Blog.filter.equals(Proto.NO_ONE)) {
            Blog.setFilter(Proto.NO_ONE);
        }

        int bottom = this.sy + this.sh - 10;
        List<Blog.Summary> posts = Blog.posts;
        if (posts.isEmpty()) {
            boolean fol = Blog.filter.equals(Proto.FOLLOWING);
            String msg = !ThePhoneMod.relay.online()
                ? ThePhoneMod.noService()
                : (!Blog.loaded ? "Loading..." : (fol ? "Nobody you follow has posted." : "No posts yet."));
            if (fol && Blog.loaded) {
                for (String l : this.wrap("Tap someone's name on a post, then Follow, to see their posts here.", (int)((this.sw - 20) / 0.7F))) {
                    top += 8;
                    this.centeredScaled(g, l, this.sx + this.sw / 2, top + 46, 0.7F, 0xFF5E5E68);
                }
            } else {
                this.centered(g, msg, this.sx + this.sw / 2, top + 40, 0xFF9A9AA4);
                if (Blog.loaded && ThePhoneMod.relay.online()) {
                    for (String l : this.wrap("Tap Write to post something everyone on The Phone Mod can read.", (int)((this.sw - 20) / 0.7F))) {
                        top += 8;
                        this.centeredScaled(g, l, this.sx + this.sw / 2, top + 46, 0.7F, 0xFF5E5E68);
                    }
                }
            }
        } else {
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int firstHit = this.hits.size();
            int y = top + 4 - this.scroll;
            int textW = this.sw - 16;

            for (Blog.Summary p : posts) {
                int boldW = (int)(textW / 0.85F * 0.86F);
                List<String> title = this.wrapMax(p.title(), boldW, 2);
                List<String> prev = this.wrapMax(p.preview(), (int)(textW / 0.6F), 2);
                int h = 6 + title.size() * 9 + 9 + prev.size() * 6 + 5;
                if (y + h > top - 40 && y < bottom + 40) {
                    roundRect(g, this.sx + 4, y, this.sw - 8, h, 6, 0xFF1C1C22);
                    int ly = y + 5;

                    for (String l : title) {
                        g.textScaled("§l" + l, this.sx + 8, ly, 0.85F, -1);
                        ly += 9;
                    }

                    this.avatar(g, p.author(), PhoneData.nick(p.author(), p.name()), this.sx + 11, ly + 3, 3);
                    g.textScaled(
                        this.ellipsize(PhoneData.nick(p.author(), p.name()), (int)((textW - 50) / 0.6F)) + "  ·  " + blogDate(p.time()),
                        this.sx + 17,
                        ly + 1,
                        0.6F,
                        0xFF9A9AA4
                    );
                    ly += 9;

                    for (String l : prev) {
                        g.textScaled(l, this.sx + 8, ly, 0.6F, 0xFFB8B8C2);
                        ly += 6;
                    }

                    long id = p.id();
                    this.hit(this.sx + 4, y, this.sx + this.sw - 4, y + h, () -> this.openPost(id));
                    UUID au = p.author();
                    String an = p.name();
                    int nameY = y + 5 + title.size() * 9;
                    this.hit(
                        this.sx + 6,
                        nameY - 1,
                        this.sx + 20 + Math.min(textW - 50, Math.round(this.font().width(PhoneData.nick(au, an)) * 0.6F)),
                        nameY + 7,
                        () -> this.openChannel(au, an)
                    );
                }

                y += h + 4;
            }

            if (Blog.more) {
                this.centeredScaled(g, "Loading older posts...", this.sx + this.sw / 2, y + 2, 0.65F, 0xFF5E5E68);
                if (y < bottom + 20) {
                    Blog.loadOlder();
                }

                y += 14;
            }

            g.endScissor();
            int content = y + this.scroll - top;
            this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
            int bt = top;
            this.clipHits(firstHit, bt, bottom);
        }
    }

    void drawBlogPost(Gfx g) {
        Blog.Summary sum = Blog.summary(this.blogOpen);
        Blog.Post p = Blog.post(this.blogOpen);
        int top = this.header(g, "", true);
        int bottom = this.sy + this.sh - 10;
        if (p == null && sum == null) {
            this.centered(g, ThePhoneMod.relay.online() ? "Loading..." : ThePhoneMod.noService(), this.sx + this.sw / 2, top + 40, 0xFF9A9AA4);
        } else {
            UUID author = p != null ? p.author() : sum.author();
            boolean others = !author.equals(Compat.myId());
            String title = others ? clean(p != null ? p.title() : sum.title()) : (p != null ? p.title() : sum.title());
            String name = PhoneData.nick(author, p != null ? p.name() : sum.name());
            long time = p != null ? p.time() : sum.time();
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int firstHit = this.hits.size();
            int y = top + 6 - this.scroll;
            int textW = this.sw - 14;

            for (String l : this.wrap(title, (int)(textW * 0.86F))) {
                g.text("§l" + l, this.sx + 7, y, -1);
                y += 10;
            }

            y += 2;
            this.avatar(g, author, name, this.sx + 13, y + 6, 6);
            g.textScaled(this.ellipsize(name, (int)((textW - 20) / 0.75F)), this.sx + 23, y + 1, 0.75F, 0xFFCFCFD6);
            String rawName = p != null ? p.name() : sum.name();
            this.hit(
                this.sx + 6,
                y,
                this.sx + 23 + Math.min(textW - 50, Math.round(this.font().width(name) * 0.75F)),
                y + 14,
                () -> this.openChannel(author, rawName)
            );
            g.textScaled(blogDate(time), this.sx + 23, y + 8, 0.6F, 0xFF9A9AA4);
            if (others && p != null) {
                float rw = this.font().width("Report") * 0.6F;
                g.textScaled("Report", this.sx + this.sw - 8 - rw, y + 4, 0.6F, 0xFF5E5E68);
                Blog.Post rp = p;
                this.hit(
                    this.sx + this.sw - 12 - Math.round(rw),
                    y,
                    this.sx + this.sw - 4,
                    y + 14,
                    () -> this.openReport(3, rp.id(), rp.author(), rp.name(), rp.title() + ": " + rp.body())
                );
            }

            y += 18;
            g.fill(this.sx + 7, y, this.sx + this.sw - 7, y + 1, 0xFF2A2A32);
            y += 6;
            if (p == null) {
                this.centeredScaled(g, "Loading...", this.sx + this.sw / 2, y + 4, 0.75F, 0xFF9A9AA4);
                y += 16;
            } else {
                Images.LiveTexture pic = Blog.picture(p);
                if (p.image().length > 0) {
                    int pw = this.sw - 14;
                    int ph = pic == null ? pw * 9 / 16 : Math.min(pw * 3 / 2, pw * pic.height / Math.max(1, pic.width));
                    g.fill(this.sx + 7, y, this.sx + 7 + pw, y + ph, 0xFF1A1A20);
                    if (pic != null) {
                        pic.prepare();
                        g.image(pic.id, this.sx + 7, y, pw, ph, 0, 0, pic.width, pic.height, pic.width, pic.height);
                    }

                    y += ph + 6;
                }

                for (String l : this.wrapParagraphs(others ? clean(p.body()) : p.body(), (int)(textW / 0.75F))) {
                    if (!l.isEmpty()) {
                        g.textScaled(l, this.sx + 7, y, 0.75F, 0xFFE6E6EC);
                    }

                    y += l.isEmpty() ? 5 : 8;
                }

                y += 8;
                if (author.equals(Compat.myId())) {
                    long id = p.id();
                    this.button(
                        g,
                        this.sx + 8,
                        y,
                        this.sw - 16,
                        14,
                        this.confirmDeletePost ? "Delete it? Tap again" : "Delete post",
                        this.confirmDeletePost ? 0xFFFF3B30 : 0xFF3A2328,
                        this.confirmDeletePost ? -1 : 0xFFFF6961,
                        () -> {
                            if (!this.confirmDeletePost) {
                                this.confirmDeletePost = true;
                            } else {
                                this.confirmDeletePost = false;
                                Blog.delete(id);
                            }
                        }
                    );
                    y += 20;
                } else if (Admin.admin) {
                    long id = p.id();
                    this.button(
                        g,
                        this.sx + 8,
                        y,
                        this.sw - 16,
                        14,
                        this.confirmDeletePost ? "Delete for everyone? Tap again" : "Delete post (" + Admin.role() + ")",
                        this.confirmDeletePost ? 0xFFFF3B30 : 0xFF3A2328,
                        this.confirmDeletePost ? -1 : 0xFFFF6961,
                        () -> {
                            if (!this.confirmDeletePost) {
                                this.confirmDeletePost = true;
                            } else {
                                this.confirmDeletePost = false;
                                Admin.run("blog delete " + id);
                                this.toast("Deleted as " + Admin.role());
                            }
                        }
                    );
                    y += 20;
                }

                y = this.drawComments(g, p, y, textW);
            }

            g.endScissor();
            int content = y + this.scroll - top;
            this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
            int bt = top;
            this.clipHits(firstHit, bt, bottom);
        }
    }

    private int drawComments(Gfx g, Blog.Post p, int y, int textW) {
        List<Blog.Comment> list = Blog.comments(p.id());
        if (list == null) {
            return y;
        }

        g.fill(this.sx + 7, y, this.sx + this.sw - 7, y + 1, 0xFF2A2A32);
        y += 5;
        g.textScaled("COMMENTS" + (list.isEmpty() ? "" : " · " + list.size()), this.sx + 7, y, 0.6F, 0xFF9A9AA4);
        y += 9;
        UUID me = Compat.myId();
        boolean myPost = p.author().equals(me);
        boolean canReply = Blog.repliesOffered();
        if (this.blogReplyTo != null && (!canReply || list.stream().noneMatch(x -> x.id() == this.blogReplyTo.id()))) {
            this.blogReplyTo = null;
        }

        for (CommentThreads.Row<Blog.Comment> row : Blog.rows(p.id(), this.blogOpenThreads)) {
            int indent = row.reply() ? 12 : 0;
            int cx = this.sx + 5 + indent;
            int cw = this.sw - 10 - indent;
            if (row.comment() == null) {
                String more = "View " + row.more() + " more repl" + (row.more() == 1 ? "y" : "ies");
                g.fill(cx - 5, y - 1, cx - 4, y + 7, 0xFF2A2A32);
                g.textScaled(this.ellipsize(more, (int)((cw - 4) / 0.6F)), cx + 2, y, 0.6F, 0xFF6EA8FF);
                long thread = row.thread();
                this.hit(cx, y - 2, cx + cw, y + 8, () -> this.blogOpenThreads.add(thread));
                y += 11;
            } else {
                Blog.Comment c = row.comment();
                String name = PhoneData.nick(c.author(), c.name());
                List<String> lines = this.wrap(c.author().equals(me) ? c.text() : clean(c.text()), (int)((textW - 14 - indent) / 0.7F));
                int h = 10 + lines.size() * 7 + 3 + (canReply ? 8 : 0);
                if (row.reply()) {
                    g.fill(cx - 5, y - 2, cx - 4, y + h, 0xFF2A2A32);
                }

                roundRect(g, cx, y, cw, h, 5, this.blogReplyTo != null && this.blogReplyTo.id() == c.id() ? 0xFF2A2F3D : 0xFF1C1C22);
                this.avatar(g, c.author(), name, cx + 6, y + 5, 3);
                String when = "  ·  " + blogDate(c.time());
                int nameRoom = (int)((cw - 30) / 0.6F) - this.font().width(when);
                g.textScaled(this.ellipsize(name, nameRoom) + when, cx + 12, y + 3, 0.6F, 0xFF9A9AA4);
                int ly = y + 10;

                for (String l : lines) {
                    g.textScaled(l, cx + 4, ly, 0.7F, 0xFFE6E6EC);
                    ly += 7;
                }

                if (canReply) {
                    Blog.Comment rc = c;
                    boolean active = this.blogReplyTo != null && this.blogReplyTo.id() == c.id();
                    g.textScaled("Reply", cx + 4, ly + 1, 0.55F, active ? 0xFF6EA8FF : 0xFFB8B8C2);
                    this.hit(cx + 2, ly - 1, cx + 22, ly + 8, () -> this.startBlogReply(rc));
                }

                if (!c.author().equals(me)) {
                    int fx = this.sx + this.sw - (myPost ? 30 : 16);
                    Icons.centered(g, Icons.FLAG, fx + 4, y + 5, 6.0F, 0xFF5E5E68);
                    Blog.Comment rc = c;
                    this.hit(fx - 1, y, fx + 9, y + 10, () -> this.openReport(4, rc.id(), rc.author(), rc.name(), rc.text()));
                }

                if (myPost || c.author().equals(me)) {
                    long id = c.id();
                    long post = p.id();
                    boolean sure = this.confirmDeleteComment == id;
                    String label = sure ? "Delete?" : "×";
                    int lw = (int)(this.font().width(label) * 0.6F) + 6;
                    int bx = this.sx + this.sw - 9 - lw;
                    g.textScaled(label, bx + 3, y + 3, 0.6F, sure ? 0xFFFF6961 : 0xFF5E5E68);
                    this.hit(bx, y, bx + lw + 3, y + 9, () -> {
                        if (!sure) {
                            this.confirmDeleteComment = id;
                        } else {
                            this.confirmDeleteComment = 0L;
                            Blog.deleteComment(post, id);
                        }
                    });
                }

                y += h + 3;
            }
        }

        if (list.isEmpty()) {
            g.textScaled("No comments yet. Say something!", this.sx + 7, y, 0.65F, 0xFF5E5E68);
            y += 9;
        }

        y += 2;
        if (this.blogReplyTo != null) {
            g.textScaled(
                this.ellipsize("Replying to " + PhoneData.nick(this.blogReplyTo.author(), this.blogReplyTo.name()), (int)((this.sw - 26) / 0.6F)),
                this.sx + 7,
                y + 1,
                0.6F,
                0xFF9A9AA4
            );
            this.iconButton(g, Icons.CLOSE, this.sx + this.sw - 10, y + 4, 6, 0xFF9A9AA4, this::cancelBlogReply);
            y += 10;
        }

        int sendW = 30;
        this.field(g, this.blogCommentField, this.sx + 5, y, this.sw - 14 - sendW, 14, this.blogReplyTo == null ? "Add a comment" : "Add a reply");
        boolean ready = !this.blogCommentField.get().isBlank();
        this.button(
            g, this.sx + this.sw - 5 - sendW, y, sendW, 14, "Send", ready ? 0xFF2F7CF6 : 0xFF2C2C33, ready ? -1 : 0xFF5E5E68, () -> this.sendComment(p.id())
        );
        return y + 20;
    }

    private void startBlogReply(Blog.Comment c) {
        this.blogReplyTo = c;
        String at = "@" + c.name() + " ";
        String cur = this.blogCommentField.get();
        if (cur.isBlank() || cur.startsWith("@")) {
            this.blogCommentField.set(at);
        }

        this.focused = this.blogCommentField;
    }

    private void cancelBlogReply() {
        if (this.blogReplyTo != null && this.blogCommentField.get().strip().equals("@" + this.blogReplyTo.name())) {
            this.blogCommentField.set("");
        }

        this.blogReplyTo = null;
    }

    void sendBlogComment() {
        this.sendComment(this.blogOpen);
    }

    private void sendComment(long post) {
        String text = this.blogCommentField.get().strip();
        if (!text.isEmpty()) {
            Blog.Comment to = this.blogReplyTo;
            if (to == null || !text.equals("@" + to.name())) {
                if (Blog.comment(post, text, to == null ? 0L : to.id())) {
                    this.blogCommentField.set("");
                    this.focused = null;
                    if (to != null) {
                        this.blogOpenThreads.add(to.parent() != 0L ? to.parent() : to.id());
                    }

                    this.blogReplyTo = null;
                }
            }
        }
    }

    void drawBlogWrite(Gfx g) {
        int top = this.header(g, "New post", true);
        int x = this.sx + 6;
        int w = this.sw - 12;
        g.textScaled("TITLE", x, top + 5, 0.6F, 0xFF9A9AA4);
        this.field(g, this.blogTitleField, x, top + 11, w, 15, "Give it a title");
        int by = top + 32;
        g.textScaled("POST", x, by, 0.6F, 0xFF9A9AA4);
        String count = this.blogBodyField.text.length() + "/" + this.blogBodyField.max;
        g.textScaled(
            count, x + w - this.font().width(count) * 0.6F, by, 0.6F, this.blogBodyField.text.length() > this.blogBodyField.max - 200 ? 0xFFFFD54F : 0xFF5E5E68
        );
        by += 6;
        int bh = this.sh - (by - this.sy) - 34 - 18;
        roundRect(g, x, by, w, bh, 6, this.focused == this.blogBodyField ? 0xFF2A2A34 : 0xFF202027);
        this.hit(x, by, x + w, by + bh, () -> this.focused = this.blogBodyField);
        float s = 0.75F;
        int lineH = 8;
        int maxLines = (bh - 6) / lineH;
        if (this.blogBodyField.text.isEmpty() && this.focused != this.blogBodyField) {
            for (String l : this.wrap("Write anything: news from your base, a build guide, a story... Enter starts a new line.", (int)((w - 10) / s))) {
                g.textScaled(l, x + 5, by + 4 + 0, s, 0xFF5E5E68);
                by += lineH;
            }

            by = top + 38;
        } else {
            boolean blink = this.focused == this.blogBodyField && System.currentTimeMillis() / 500L % 2L == 0L;
            List<String> lines = this.wrapParagraphs(this.blogBodyField.get() + (blink ? "_" : " "), (int)((w - 10) / s));
            int first = Math.max(0, lines.size() - maxLines);

            for (int i = first; i < lines.size(); i++) {
                g.textScaled(lines.get(i), x + 5, by + 4 + (i - first) * lineH, s, -1);
            }
        }

        int py = this.sy + this.sh - 44;
        if (this.blogPhoto == null) {
            this.button(g, x, py, w, 14, "+ Add a picture", 0xFF2A2A32, -1, () -> {
                this.blogPickMode = true;
                this.go(PhoneUiBase.App.GALLERY);
                Photos.refresh();
            });
        } else {
            Images.LiveTexture pt = Photos.texture(this.blogPhoto, 96);
            g.fill(x, py, x + 20, py + 14, 0xFF26262C);
            if (pt != null) {
                cover(g, pt, x, py, 20, 14);
            }

            g.textScaled("Picture", x + 24, py + 4, 0.75F, 0xFFCFCFD6);
            this.roundButton(g, x + w - 7, py + 7, 6, Icons.CLOSE, 0xFF3A2328, 0xFFFF6961, () -> this.blogPhoto = null);
        }

        boolean ready = !this.blogTitleField.get().isBlank() && !this.blogBodyField.get().isBlank();
        this.button(g, x, this.sy + this.sh - 26, w, 15, "Publish", ready ? 0xFF2F7CF6 : 0xFF2C2C33, ready ? -1 : 0xFF5E5E68, () -> {
            if (!ready) {
                this.toast("Add a title and some text first");
            } else {
                if (Blog.publish(this.blogTitleField.get().strip(), this.blogBodyField.get().strip(), this.blogPhoto)) {
                    this.blogPhoto = null;
                    this.focused = null;
                    this.toast("Publishing...");
                }
            }
        });
    }

    public void debugBlogWrite(String title, String body) {
        this.go(PhoneUiBase.App.BLOG_WRITE);
        this.blogTitleField.set(title);
        this.blogBodyField.set(body);
    }

    public void debugBlogPublish() {
        Blog.publish(this.blogTitleField.get().strip(), this.blogBodyField.get().strip(), this.blogPhoto);
        this.blogPhoto = null;
    }

    public void debugOpenPost(long id) {
        this.openPost(id);
    }

    public void debugComment(String text) {
        this.blogCommentField.set(text);
        this.sendBlogComment();
    }

    public String debugBlogReply(long comment) {
        List<Blog.Comment> list = Blog.comments(this.blogOpen);
        if (list != null) {
            for (Blog.Comment c : list) {
                if (c.id() == comment) {
                    this.startBlogReply(c);
                }
            }
        }

        return this.blogReplyTo == null ? "" : "to=" + this.blogReplyTo.name() + " field='" + this.blogCommentField.get() + "'";
    }

    public void debugBlogReplyText(String text) {
        this.blogCommentField.set(this.blogCommentField.get() + text);
        this.sendBlogComment();
    }

    public void debugBlogThread(long thread, boolean open) {
        if (open) {
            this.blogOpenThreads.add(thread);
        } else {
            this.blogOpenThreads.remove(thread);
        }
    }

    public void debugBlogScroll(int to) {
        this.scroll = to;
    }

    public String debugBlogCommentField() {
        return this.blogCommentField.get();
    }

    public long debugOpenPostId() {
        return this.blogOpen;
    }

    public void debugClickWrite() {
        this.go(PhoneUiBase.App.BLOG_WRITE);
    }
}
