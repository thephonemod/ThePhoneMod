package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.live.Mitch;
import dev.thephonemod.net.Blog;
import dev.thephonemod.net.Mine;
import dev.thephonemod.net.Social;
import dev.thephonemod.proto.Proto;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

abstract class SocialScreens extends SweeperScreens {
    UUID channelId;
    String channelName = "";
    final PhoneUiBase.Field bioField = new PhoneUiBase.Field(200);
    final PhoneUiBase.Field pronounsField = new PhoneUiBase.Field(24);
    final PhoneUiBase.Field linkField = new PhoneUiBase.Field(80);
    int cardColorEdit;
    static final int[] CARD_COLORS = new int[]{
        0xFF5E5CE6, 0xFF2F7CF6, 0xFF00C2A8, 0xFF34C759, 0xFFFFB800, 0xFFFF9F0A, 0xFFFA8072, 0xFFFF2D55, 0xFFFF8FB8, 0xFFAF52DE, 0xFF8E8E93, 0xFF3A3A42
    };

    @Override
    void openChannel(UUID id, String name) {
        if (id != null) {
            this.channelId = id;
            this.channelName = name == null ? "" : name;
            this.scroll = 0;
            Social.card(id);
            if (this.app != PhoneUiBase.App.CHANNEL) {
                this.go(PhoneUiBase.App.CHANNEL);
            }
        }
    }

    private static String since(long t) {
        return t <= 0L ? "" : Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH));
    }

    void drawChannel(Gfx g) {
        if (this.channelId == null) {
            this.goBack();
        } else {
            boolean me = this.channelId.equals(Compat.myId());
            Social.Card c = Social.card(this.channelId);
            String name = me ? ThePhoneMod.relay.myName : PhoneData.nick(this.channelId, c != null ? c.name() : this.channelName);
            int color = c != null && (c.color() & 16777215) != 0 ? c.color() : (me ? Config.cardColor : avatarColor(this.channelId));
            int top = this.header(g, "", true);
            int bottom = this.sy + this.sh - 10;
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int firstHit = this.hits.size();
            int y = top - this.scroll;
            g.fill(this.sx, y, this.sx + this.sw, y + 26, color);
            g.fill(this.sx, y + 18, this.sx + this.sw, y + 26, lerpColor(color, 0xFF000000, 0.25F));
            circle(g, this.sx + 22, y + 26, 14, 0xFF0F0F13);
            this.avatar(g, this.channelId, name, this.sx + 22, y + 26, 12);
            if (c != null && c.live()) {
                roundRect(g, this.sx + 10, y + 36, 24, 8, 3, 0xFFFF3B4E);
                this.centeredScaled(g, "LIVE", this.sx + 22, y + 38, 0.55F, -1);
            }

            if (!ThePhoneMod.relay.online() || !Social.available()) {
                g.textScaled(ThePhoneMod.relay.online() ? "This relay has no channels yet" : ThePhoneMod.noService(), this.sx + 40, y + 30, 0.6F, 0xFF9A9AA4);
            } else if (me) {
                this.button(g, this.sx + this.sw - 62, y + 29, 56, 13, "Edit profile", 0xFF2C2C33, -1, this::openCardEditor);
            } else {
                boolean f = Social.follows(this.channelId);
                UUID id = this.channelId;
                String raw = c != null ? c.name() : this.channelName;
                this.button(g, this.sx + this.sw - 50, y + 29, 44, 13, f ? "Following" : "Follow", f ? 0xFF2C2C33 : color, -1, () -> {
                    Social.follow(id, raw, !f);
                    this.toast(f ? "Unfollowed " + raw : "Following " + raw);
                });
            }

            y += 44;
            this.fitText(g, "§l" + name, this.sx + 7, y, this.sw - 14, -1);
            y += 10;
            String pron = me ? Config.cardPronouns : (c != null ? c.pronouns() : "");
            String line2 = (pron.isEmpty() ? "" : (me ? pron : clean(pron)) + "  ·  ") + "@" + (c != null ? c.name() : this.channelName);
            g.textScaled(this.ellipsize(line2, (int)((this.sw - 14) / 0.62F)), this.sx + 7, y, 0.62F, 0xFF9A9AA4);
            y += 9;
            if (c == null) {
                if (Social.available()) {
                    g.textScaled("Loading...", this.sx + 7, y + 2, 0.62F, 0xFF5E5E68);
                }

                y += 12;
            } else {
                String[][] stats = new String[][]{
                    {String.valueOf(c.followers()), c.followers() == 1 ? "follower" : "followers"},
                    {String.valueOf(c.following()), "following"},
                    {String.valueOf(c.mineVideos()), "videos"},
                    {String.valueOf(c.blogPosts()), "posts"}
                };
                int cw = (this.sw - 10) / stats.length;

                for (int i = 0; i < stats.length; i++) {
                    int cx = this.sx + 5 + i * cw + cw / 2;
                    this.centeredScaled(g, "§l" + stats[i][0], cx, y + 2, 0.75F, -1);
                    this.centeredScaled(g, stats[i][1], cx, y + 10, 0.52F, 0xFF9A9AA4);
                }

                y += 20;
                String bio = me ? Config.cardBio : clean(c.bio());
                if (bio.isBlank()) {
                    if (me) {
                        g.textScaled("Add a bio and pronouns with Edit profile.", this.sx + 7, y, 0.6F, 0xFF5E5E68);
                        y += 9;
                    }
                } else {
                    for (String para : bio.split("\n")) {
                        for (String l : this.wrap(para.strip(), (int)((this.sw - 14) / 0.65F))) {
                            g.textScaled(l, this.sx + 7, y, 0.65F, 0xFFE0E0E6);
                            y += 7;
                        }
                    }

                    y += 3;
                }

                if (!c.link().isEmpty()) {
                    String link = c.link();
                    g.textScaled("\ud83d\udd17 " + this.ellipsize(link, (int)((this.sw - 24) / 0.62F)), this.sx + 7, y, 0.62F, 0xFF5AC8FA);
                    this.hit(this.sx + 5, y - 1, this.sx + this.sw - 5, y + 7, () -> this.openLink(link.startsWith("http") ? link : "https://" + link));
                    y += 9;
                }

                if (c.firstSeen() > 0L) {
                    g.textScaled("Here since " + since(c.firstSeen()), this.sx + 7, y, 0.55F, 0xFF5E5E68);
                    y += 8;
                }

                y += 4;
                UUID id = this.channelId;
                String raw = c.name();
                if (c.live()) {
                    this.button(
                        g,
                        this.sx + 5,
                        y,
                        this.sw - 10,
                        15,
                        "● Watch live: " + this.ellipsize(clean(c.liveTitle()).isEmpty() ? raw + "'s stream" : clean(c.liveTitle()), 200),
                        0xFFFF3B4E,
                        -1,
                        () -> {
                            Mitch.watch(id, raw);
                            this.go(PhoneUiBase.App.MITCH_WATCH);
                        }
                    );
                    y += 18;
                }

                this.button(g, this.sx + 5, y, (this.sw - 12) / 2, 14, "Videos (" + c.mineVideos() + ")", 0xFF00C2A8, -1, () -> {
                    this.mineAuthorName = raw;
                    Mine.showAuthor(id);
                    this.mineAt = 0;
                    this.mineCommentsOpen = false;
                    this.go(PhoneUiBase.App.MINE);
                });
                this.button(g, this.sx + 7 + (this.sw - 12) / 2, y, (this.sw - 12) / 2, 14, "Posts (" + c.blogPosts() + ")", 0xFF5AC8FA, -1, () -> {
                    Blog.setFilter(id);
                    this.go(PhoneUiBase.App.BLOG);
                });
                y += 18;
                if (!me) {
                    boolean contact = ThePhoneMod.data.contacts.containsKey(id);
                    this.button(g, this.sx + 5, y, this.sw - 10, 13, contact ? "Message" : "Add as contact", 0xFF2C2C33, -1, () -> {
                        if (contact) {
                            this.openChat(id);
                        } else {
                            ThePhoneMod.relay.send((byte)19, Proto.w().u(id).done());
                            this.toast("Contact request sent to " + raw);
                        }
                    });
                    y += 16;
                    g.textScaled("Report profile", this.sx + 7, y + 2, 0.55F, 0xFF5E5E68);
                    this.hit(
                        this.sx + 5,
                        y,
                        this.sx + 60,
                        y + 9,
                        () -> this.openReport(9, 0L, id, raw, "bio: " + c.bio() + " | pronouns: " + c.pronouns() + " | link: " + c.link())
                    );
                    y += 12;
                }
            }

            g.endScissor();
            int content = y + this.scroll - top;
            this.scroll = Math.max(0, Math.min(this.scroll, content - (bottom - top)));
            this.clipHits(firstHit, top, bottom);
        }
    }

    void openCardEditor() {
        this.bioField.set(Config.cardBio);
        this.pronounsField.set(Config.cardPronouns);
        this.linkField.set(Config.cardLink);
        this.cardColorEdit = Config.cardColor;
        this.go(PhoneUiBase.App.CHANNEL_EDIT);
    }

    void saveCard() {
        Config.cardBio = this.bioField.get().strip();
        Config.cardPronouns = this.pronounsField.get().strip();
        Config.cardLink = this.linkField.get().strip();
        Config.cardColor = this.cardColorEdit;
        Config.save();
        Social.sendCard();
        this.focused = null;
        this.toast("Profile saved");
        this.goBack();
    }

    void drawChannelEdit(Gfx g) {
        int top = this.header(g, "Edit profile", true);
        int x = this.sx + 6;
        int w = this.sw - 12;
        int y = top + 5;
        g.textScaled("PRONOUNS", x, y, 0.6F, 0xFF5E5E68);
        y += 7;
        this.field(g, this.pronounsField, x, y, w, 13, "e.g. she/her, he/him, they/them");
        y += 17;
        String[] picks = new String[]{"she/her", "he/him", "they/them", "any"};
        int pw = (w - 6) / 4;

        for (int i = 0; i < picks.length; i++) {
            String p = picks[i];
            this.button(
                g, x + i * (pw + 2), y, pw, 10, p, this.pronounsField.get().equals(p) ? this.cardColorEdit : 0xFF2A2A32, -1, () -> this.pronounsField.set(p)
            );
        }

        y += 14;
        g.textScaled("BIO", x, y, 0.6F, 0xFF5E5E68);
        y += 7;
        roundRect(g, x, y, w, 34, 5, this.focused == this.bioField ? 0xFF2A2A34 : 0xFF202027);
        List<String> lines = this.wrap(
            this.bioField.get() + (this.focused == this.bioField && System.currentTimeMillis() / 500L % 2L == 0L ? "_" : ""), (int)((w - 8) / 0.65F)
        );
        if (this.bioField.get().isEmpty() && this.focused != this.bioField) {
            g.textScaled("Say something about yourself", x + 4, y + 4, 0.65F, 0xFF5E5E68);
        }

        int ly = y + 3;

        for (int i = Math.max(0, lines.size() - 4); i < lines.size(); i++) {
            g.textScaled(lines.get(i), x + 4, ly, 0.65F, -1);
            ly += 7;
        }

        this.hit(x, y, x + w, y + 34, () -> this.focused = this.bioField);
        y += 36;
        this.centeredScaled(g, this.bioField.get().length() + "/200", x + w - 14, y, 0.5F, 0xFF5E5E68);
        y += 7;
        g.textScaled("LINK", x, y, 0.6F, 0xFF5E5E68);
        y += 7;
        this.field(g, this.linkField, x, y, w, 13, "A website (optional)");
        y += 17;
        g.textScaled("COLOUR", x, y, 0.6F, 0xFF5E5E68);
        y += 7;
        int sw2 = (w - 22) / 12;

        for (int i = 0; i < CARD_COLORS.length; i++) {
            int c = CARD_COLORS[i];
            int cx = x + i * (sw2 + 2);
            roundRect(g, cx, y, sw2, sw2, 3, c);
            if (c == this.cardColorEdit) {
                g.fill(cx, y + sw2 + 1, cx + sw2, y + sw2 + 2, -1);
            }

            this.hit(cx, y, cx + sw2, y + sw2, () -> this.cardColorEdit = c);
        }

        y += sw2 + 6;
        this.button(g, x, y, w, 14, "Save", this.cardColorEdit, -1, this::saveCard);
        y += 18;

        for (String l : this.wrap("Everyone on The Phone Mod can see your profile. Anyone can follow you; contacts still need a request.", (int)(w / 0.55F))) {
            g.textScaled(l, x, y, 0.55F, 0xFF5E5E68);
            y += 7;
        }
    }

    @Override
    boolean submitExtra(PhoneUiBase.Field f) {
        if (f == this.pronounsField) {
            this.focused = this.bioField;
            return true;
        }

        if (f == this.bioField) {
            if (f.text.length() < f.max) {
                f.text.append('\n');
            }

            return true;
        } else if (f == this.linkField) {
            this.focused = null;
            return true;
        } else {
            return false;
        }
    }

    public void debugChannel(UUID id, String name) {
        this.openChannel(id, name);
    }

    public void debugEditCard(String bio, String pronouns, String link, int color) {
        this.openCardEditor();
        this.bioField.set(bio);
        this.pronounsField.set(pronouns);
        this.linkField.set(link);
        this.cardColorEdit = color;
    }

    public void debugSaveCard() {
        this.saveCard();
    }
}
