package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.live.LiveAudio;
import dev.thephonemod.live.Mitch;
import dev.thephonemod.media.Capture;
import dev.thephonemod.net.Social;
import dev.thephonemod.proto.ChatFilter;
import dev.thephonemod.video.Recorder;
import dev.thephonemod.video.SoundPlayer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

abstract class MitchScreens extends ArcadeScreens {
    static final int MITCH_COLOR = 0xFF9146FF;
    static final int LIVE_RED = 0xFFFF3B4E;
    final PhoneUiBase.Field mitchSearchField = new PhoneUiBase.Field(40);
    final PhoneUiBase.Field mitchTitleField = new PhoneUiBase.Field(60);
    final PhoneUiBase.Field mitchChatField = new PhoneUiBase.Field(200);
    final PhoneUiBase.Field mitchRuleField = new PhoneUiBase.Field(100);
    final PhoneUiBase.Field filterField = new PhoneUiBase.Field(100);
    private int rulesTab;
    boolean mitchFollowing;
    private static final String[] REASONS = new String[]{
        "Hate, slurs or bigotry", "Harassment or bullying", "Sexual content", "Threats or violence", "Spam or scams", "Self-harm", "Something else"
    };

    void openMitch() {
        Mitch.refresh(this.mitchSearchField.get());
        this.go(PhoneUiBase.App.MITCH);
    }

    void drawMitch(Gfx g) {
        int top = this.header(g, "Mitch", true);
        if (Social.available()) {
            top = this.feedTabs(g, top, this.mitchFollowing, 0xFF9146FF, () -> {
                this.mitchFollowing = false;
                this.scroll = 0;
            }, () -> {
                this.mitchFollowing = true;
                this.scroll = 0;
            }) - 2;
        } else {
            this.mitchFollowing = false;
        }

        if (System.currentTimeMillis() - Mitch.listedAt > 10000L) {
            Mitch.refresh(this.mitchSearchField.get());
        }

        this.field(g, this.mitchSearchField, this.sx + 5, top + 2, this.sw - 10, 14, "Search players or titles");
        top += 20;
        boolean live = Mitch.streaming();
        this.button(g, this.sx + 5, top, this.sw - 10, 15, live ? "● You're live – open" : "Go live", live ? 0xFFFF3B4E : 0xFF9146FF, -1, () -> {
            if (Mitch.streaming()) {
                Mitch.channel = Compat.myId();
                this.go(PhoneUiBase.App.MITCH_WATCH);
            } else {
                this.go(PhoneUiBase.App.MITCH_GO);
            }
        });
        top += 20;
        int bottom = this.sy + this.sh - 10;
        if (!Mitch.online()) {
            this.centeredScaled(g, ThePhoneMod.noService(), this.sx + this.sw / 2, top + 30, 0.8F, 0xFF9A9AA4);
            this.centeredScaled(g, "Mitch streams go through the relay", this.sx + this.sw / 2, top + 41, 0.6F, 0xFF5E5E68);
        } else {
            List<Mitch.Listing> list = Mitch.listing;
            if (this.mitchFollowing) {
                this.drawMitchFollowing(g, list, top, bottom);
            } else if (list.isEmpty()) {
                this.centeredScaled(
                    g, this.mitchSearchField.get().isBlank() ? "Nobody is live right now" : "No streams match", this.sx + this.sw / 2, top + 30, 0.8F, 0xFF9A9AA4
                );
            } else {
                g.scissor(this.sx, top, this.sx + this.sw, bottom);
                int firstHit = this.hits.size();
                int y = top - this.scroll;
                boolean friendsHeader = false;
                boolean othersHeader = false;

                for (Mitch.Listing l : list) {
                    boolean friend = ThePhoneMod.data.contacts.containsKey(l.streamer());
                    if (friend && !friendsHeader) {
                        friendsHeader = true;
                        g.textScaled("FRIENDS", this.sx + 7, y + 1, 0.6F, 0xFF5E5E68);
                        y += 9;
                    } else if (!friend && !othersHeader && friendsHeader) {
                        othersHeader = true;
                        g.textScaled("EVERYONE", this.sx + 7, y + 1, 0.6F, 0xFF5E5E68);
                        y += 9;
                    }

                    int h = 28;
                    roundRect(g, this.sx + 4, y, this.sw - 8, h, 6, 0xFF1C1C22);
                    String name = friend ? ThePhoneMod.data.nameOf(l.streamer()) : Config.hideName(l.name());
                    this.avatar(g, l.streamer(), l.name(), this.sx + 15, y + h / 2, 8);
                    g.fill(this.sx + 20, y + h / 2 + 4, this.sx + 25, y + h / 2 + 9, 0xFFFF3B4E);
                    this.fitText(g, "§l" + name, this.sx + 28, y + 4, this.sw - 58, -1);
                    this.fitText(g, clean(l.title()), this.sx + 28, y + 15, this.sw - 36, 0xFF9A9AA4);
                    String v = "● " + l.viewers();
                    g.textScaled(v, this.sx + this.sw - 9 - this.font().width(v) * 0.7F, y + 5, 0.7F, 0xFFFF3B4E);
                    UUID id = l.streamer();
                    String raw = l.name();
                    this.hit(this.sx + 4, y, this.sx + this.sw - 4, y + h, () -> {
                        Mitch.watch(id, raw);
                        this.go(PhoneUiBase.App.MITCH_WATCH);
                    });
                    this.hit(this.sx + 6, y + 4, this.sx + 25, y + h - 4, () -> this.openChannel(id, raw));
                    y += h + 3;
                }

                g.endScissor();
                int content = y + this.scroll - top;
                this.scroll = Math.max(0, Math.min(this.scroll, content - (bottom - top)));
                this.clipHits(firstHit, top, bottom);
            }
        }
    }

    private void drawMitchFollowing(Gfx g, List<Mitch.Listing> list, int top, int bottom) {
        Map<UUID, String> fol = Social.following;
        if (!fol.isEmpty()) {
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int firstHit = this.hits.size();
            int y = top - this.scroll;
            Set<UUID> liveNow = new HashSet<>();
            boolean header = false;

            for (Mitch.Listing l : list) {
                if (fol.containsKey(l.streamer())) {
                    liveNow.add(l.streamer());
                    if (!header) {
                        header = true;
                        g.textScaled("LIVE NOW", this.sx + 7, y + 1, 0.6F, 0xFFFF3B4E);
                        y += 9;
                    }

                    int h = 28;
                    roundRect(g, this.sx + 4, y, this.sw - 8, h, 6, 0xFF1C1C22);
                    this.avatar(g, l.streamer(), l.name(), this.sx + 15, y + h / 2, 8);
                    g.fill(this.sx + 20, y + h / 2 + 4, this.sx + 25, y + h / 2 + 9, 0xFFFF3B4E);
                    this.fitText(g, "§l" + Config.hideName(l.name()), this.sx + 28, y + 4, this.sw - 58, -1);
                    this.fitText(g, clean(l.title()), this.sx + 28, y + 15, this.sw - 36, 0xFF9A9AA4);
                    String v = "● " + l.viewers();
                    g.textScaled(v, this.sx + this.sw - 9 - this.font().width(v) * 0.7F, y + 5, 0.7F, 0xFFFF3B4E);
                    UUID id = l.streamer();
                    String raw = l.name();
                    this.hit(this.sx + 4, y, this.sx + this.sw - 4, y + h, () -> {
                        Mitch.watch(id, raw);
                        this.go(PhoneUiBase.App.MITCH_WATCH);
                    });
                    y += h + 3;
                }
            }

            g.textScaled("CHANNELS YOU FOLLOW", this.sx + 7, y + 3, 0.6F, 0xFF5E5E68);
            y += 11;

            for (Entry<UUID, String> e : fol.entrySet()) {
                if (!liveNow.contains(e.getKey())) {
                    int h = 18;
                    roundRect(g, this.sx + 4, y, this.sw - 8, h, 5, 0xFF1C1C22);
                    this.avatar(g, e.getKey(), e.getValue(), this.sx + 13, y + h / 2, 5);
                    this.fitText(g, Config.hideName(e.getValue()), this.sx + 22, y + 5, this.sw - 40, -1);
                    g.textScaled("offline", this.sx + this.sw - 10 - this.font().width("offline") * 0.55F, y + 6, 0.55F, 0xFF5E5E68);
                    UUID id = e.getKey();
                    String raw = e.getValue();
                    this.hit(this.sx + 4, y, this.sx + this.sw - 4, y + h, () -> this.openChannel(id, raw));
                    y += h + 3;
                }
            }

            g.endScissor();
            int content = y + this.scroll - top;
            this.scroll = Math.max(0, Math.min(this.scroll, content - (bottom - top)));
            this.clipHits(firstHit, top, bottom);
        } else {
            this.centeredScaled(g, "You don't follow anyone yet", this.sx + this.sw / 2, top + 26, 0.8F, 0xFF9A9AA4);
            int y = top + 38;

            for (String l : this.wrap(
                "Open someone's channel (tap their picture on a stream, a Mine video or a blog post) and tap Follow.", (int)((this.sw - 20) / 0.6F)
            )) {
                this.centeredScaled(g, l, this.sx + this.sw / 2, y, 0.6F, 0xFF5E5E68);
                y += 7;
            }
        }
    }

    void drawMitchGo(Gfx g) {
        int y = this.header(g, "Go live", true) + 4;
        g.textScaled("STREAM TITLE", this.sx + 7, y, 0.6F, 0xFF5E5E68);
        y += 8;
        this.field(g, this.mitchTitleField, this.sx + 5, y, this.sw - 10, 14, Config.hideName(ThePhoneMod.relay.myName) + "'s stream");
        y += 20;

        for (String l : this.wrap(
            "Mitch streams what your phone's camera sees (switch to the front camera in the Camera app) and has a chat anyone watching can join. You can make friends moderators, and you and they can delete messages, time people out, ban them and set chat filters.",
            (int)((this.sw - 14) / 0.6F)
        )) {
            g.textScaled(l, this.sx + 7, y, 0.6F, 0xFF9A9AA4);
            y += 7;
        }

        y += 6;
        boolean ok = Mitch.online() && Minecraft.getInstance().level != null;
        this.button(
            g,
            this.sx + 5,
            y,
            this.sw - 10,
            16,
            ok ? "● Start streaming" : (Mitch.online() ? "Join a world to stream" : ThePhoneMod.noService()),
            ok ? 0xFFFF3B4E : 0xFF2C2C33,
            ok ? -1 : 0xFF9A9AA4,
            () -> {
                if (Mitch.online() && Minecraft.getInstance().level != null) {
                    Mitch.goLive(this.mitchTitleField.get().strip());
                    this.focused = null;
                    this.go(PhoneUiBase.App.MITCH_WATCH);
                }
            }
        );
        y += 22;
        y = this.toggle(g, y, "Microphone", Config.mitchMic ? "On" : "Off", () -> {
            Config.mitchMic = !Config.mitchMic;
            Config.save();
        });
        y = this.toggle(g, y, "Game sounds", Config.mitchGameSound ? "On" : "Off", () -> {
            Config.mitchGameSound = !Config.mitchGameSound;
            Config.save();
        });
        y += 4;
        g.textScaled("Video quality follows Settings > Calls & video.", this.sx + 7, y, 0.6F, 0xFF5E5E68);
    }

    void drawMitchWatch(Gfx g) {
        boolean mine = Mitch.live && Compat.myId().equals(Mitch.channel);
        if (Mitch.channel == null) {
            this.goBack();
        } else {
            int top = this.sy + 12;
            int vh = Math.round(this.sw * 9 / 16.0F);
            g.fill(this.sx, top, this.sx + this.sw, top + vh, 0xFF000000);
            if (mine) {
                if (previewWouldLoop()) {
                    this.drawLiveCard(g, this.sx, top, this.sw, vh);
                } else if (Capture.selfView.prepare()) {
                    CallScreens.cover(g, Capture.selfView, this.sx, top, this.sw, vh);
                }
            } else if (Mitch.view.prepare() && Mitch.channelLive) {
                CallScreens.cover(g, Mitch.view, this.sx, top, this.sw, vh);
            } else {
                this.centeredScaled(g, Mitch.channelLive ? "Waiting for the picture..." : "", this.sx + this.sw / 2, top + vh / 2 - 3, 0.7F, 0xFF9A9AA4);
            }

            boolean on = mine ? Mitch.streaming() : Mitch.channelLive;
            if (on) {
                roundRect(g, this.sx + 4, top + 4, 22, 9, 3, 0xFFFF3B4E);
                this.centeredScaled(g, "LIVE", this.sx + 15, top + 6, 0.6F, -1);
                String v = "\ud83d\udc41 " + Mitch.viewers;
                roundRect(g, this.sx + 28, top + 4, 8 + Math.round(this.font().width(Mitch.viewers + " watching") * 0.6F), 9, 3, -1728053248);
                g.textScaled(Mitch.viewers + " watching", this.sx + 32, top + 6, 0.6F, -1);
            }

            Icons.centered(g, Icons.BACK, this.sx + this.sw - 9, top + 8, 8.0F, -1);
            this.hit(this.sx + this.sw - 18, top, this.sx + this.sw, top + 16, this::goBack);
            if (HandPhone.handMode()) {
                circle(g, this.sx + this.sw - 22, top + vh - 8, 6, -1442840576);
                Icons.centered(g, Icons.ROTATE, this.sx + this.sw - 22, top + vh - 8, 8.0F, -1);
                this.hit(this.sx + this.sw - 30, top + vh - 16, this.sx + this.sw - 14, top + vh, () -> {
                    this.videoSideways = true;
                    this.videoFull = false;
                    this.toast("Sideways: tap the corner arrows to turn it back");
                });
            }

            circle(g, this.sx + this.sw - 8, top + vh - 8, 6, -1442840576);
            Icons.centered(g, Icons.EXPAND, this.sx + this.sw - 8, top + vh - 8, 8.0F, -1);
            this.hit(this.sx + this.sw - 14, top + vh - 16, this.sx + this.sw, top + vh, () -> {
                this.videoFull = true;
                this.videoSideways = false;
            });
            int y = top + vh + 2;
            String who = mine
                ? "You"
                : (ThePhoneMod.data.contacts.containsKey(Mitch.channel) ? ThePhoneMod.data.nameOf(Mitch.channel) : Config.hideName(Mitch.channelName));
            this.fitText(
                g,
                "§l" + clean(Mitch.title.isEmpty() ? Mitch.channelName + "'s stream" : Mitch.title),
                this.sx + 5,
                y,
                this.sw - (mine && LiveAudio.offered() ? 82 : 50),
                -1
            );
            g.textScaled(who, this.sx + 5, y + 9, 0.6F, 0xFF9A9AA4);
            if (!mine) {
                UUID ch = Mitch.channel;
                String chName = Mitch.channelName;
                this.hit(this.sx + 3, y + 8, this.sx + 8 + Math.round(this.font().width(who) * 0.6F), y + 16, () -> this.openChannel(ch, chName));
            }

            int bx = this.sx + this.sw - 5;
            if (mine) {
                bx -= 30;
                this.button(g, bx, y, 30, 13, "End", 0xFFFF3B4E, -1, () -> {
                    Mitch.stop();
                    this.toast("Stream ended");
                });
                if (LiveAudio.offered()) {
                    int mx = bx - 16;
                    boolean mic = Config.mitchMic;
                    float lvl = LiveAudio.sendLevel;
                    roundRect(g, mx, y, 14, 13, 4, mic ? (lvl > 0.05F ? 0xFF1F5E33 : 0xFF2C2C33) : 0xFF3A2328);
                    Icons.centered(g, mic ? Icons.MIC : Icons.MIC_OFF, mx + 7, y + 6.5F, 8.0F, mic ? -1 : 0xFFFF6961);
                    this.hit(mx, y, mx + 14, y + 13, () -> {
                        Config.mitchMic = !Config.mitchMic;
                        Config.save();
                        this.toast(Config.mitchMic ? "Your mic is on the stream" : "Mic off for the stream");
                    });
                    bx = mx - 16;
                    boolean snd = Config.mitchGameSound;
                    roundRect(g, bx, y, 14, 13, 4, snd ? 0xFF2C2C33 : 0xFF3A2328);
                    Icons.centered(g, snd ? Icons.SPEAKER : Icons.SPEAKER_OFF, bx + 7, y + 6.5F, 8.0F, snd ? -1 : 0xFFFF6961);
                    this.hit(bx, y, bx + 14, y + 13, () -> {
                        Config.mitchGameSound = !Config.mitchGameSound;
                        Config.save();
                        this.toast(Config.mitchGameSound ? "Game sounds are on the stream" : "Game sounds off for the stream");
                    });
                }
            }

            if (Mitch.amMod()) {
                bx -= 16;
                roundRect(g, bx, y, 14, 13, 4, 0xFF2C2C33);
                Icons.centered(g, Icons.SHIELD, bx + 7, y + 6.5F, 8.0F, 0xFF34C759);
                this.hit(bx, y, bx + 14, y + 13, () -> {
                    Mitch.mod(9, null, 0L, "");
                    this.rulesTab = 0;
                    this.go(PhoneUiBase.App.MITCH_RULES);
                });
            }

            if (!mine) {
                bx -= 16;
                roundRect(g, bx, y, 14, 13, 4, 0xFF2C2C33);
                Icons.centered(g, Icons.FLAG, bx + 7, y + 6.5F, 8.0F, 0xFF9A9AA4);
                UUID st = Mitch.channel;
                String nm = Mitch.channelName;
                String ti = Mitch.title;
                this.hit(bx, y, bx + 14, y + 13, () -> this.openReport(6, 0L, st, nm, ti));
            }

            y += 19;
            g.fill(this.sx, y - 2, this.sx + this.sw, y - 1, 0xFF2A2A32);
            if (Mitch.removedWhy != null) {
                int yy = y + 20;

                for (String l : this.wrap(Mitch.removedWhy, (int)((this.sw - 14) / 0.8F))) {
                    this.centeredScaled(g, l, this.sx + this.sw / 2, yy, 0.8F, 0xFFFF3B30);
                    yy += 10;
                }
            } else {
                int inputY = this.sy + this.sh - 26;
                this.drawMitchChat(g, y, inputY - 2, mine);
                boolean canChat = mine || Mitch.channelLive;
                this.field(g, this.mitchChatField, this.sx + 5, inputY, this.sw - 28, 14, canChat ? "Say something" : "The stream has ended");
                roundRect(g, this.sx + this.sw - 21, inputY, 16, 14, 5, canChat ? 0xFF9146FF : 0xFF2C2C33);
                Icons.centered(g, Icons.SEND, this.sx + this.sw - 13, inputY + 7, 8.0F, -1);
                this.hit(this.sx + this.sw - 21, inputY, this.sx + this.sw - 5, inputY + 14, this::sendMitchChat);
            }
        }
    }

    private boolean drawMitchPicture(Gfx g, int x, int y, int w, int h) {
        return this.drawMitchPicture(g, x, y, w, h, false);
    }

    private boolean drawMitchPicture(Gfx g, int x, int y, int w, int h, boolean whole) {
        boolean mine = Mitch.live && Compat.myId().equals(Mitch.channel);
        if (mine) {
            if (previewWouldLoop()) {
                this.drawLiveCard(g, x, y, w, h);
                return true;
            }

            if (!Capture.selfView.prepare()) {
                return false;
            }

            if (whole) {
                CallScreens.fit(g, Capture.selfView, x, y, w, h);
            } else {
                CallScreens.cover(g, Capture.selfView, x, y, w, h);
            }

            return true;
        } else if (Mitch.channelLive && Mitch.view.prepare()) {
            if (whole) {
                CallScreens.fit(g, Mitch.view, x, y, w, h);
            } else {
                CallScreens.cover(g, Mitch.view, x, y, w, h);
            }

            return true;
        } else {
            return false;
        }
    }

    private void drawMitchChatOverlay(Gfx g, int x, int bottom, int maxW, int lines, float s) {
        List<Mitch.Line> all;
        synchronized (Mitch.chat) {
            all = new ArrayList<>(Mitch.chat.subList(Math.max(0, Mitch.chat.size() - lines), Mitch.chat.size()));
        }

        int y = bottom;

        for (int i = all.size() - 1; i >= 0; i--) {
            Mitch.Line l = all.get(i);
            String name = l.notice()
                ? ""
                : (l.from() != null && ThePhoneMod.data.contacts.containsKey(l.from()) ? ThePhoneMod.data.nameOf(l.from()) : Config.hideName(l.name()));
            String body = this.ellipsize(l.notice() ? l.text() : name + ": " + clean(l.text()), (int)(maxW / s));
            int lh = Math.round(10.0F * s) + 2;
            y -= lh;
            roundRect(g, x, y, Math.round(this.font().width(body) * s) + 6, lh, 3, -2013265920);
            g.textScaled(body, x + 3, y + 1 + Math.round(s), s, l.notice() ? 0xFF9A9AA4 : -1);
        }
    }

    @Override
    void drawFullVideo(Gfx g) {
        if (this.app != PhoneUiBase.App.MITCH_WATCH) {
            super.drawFullVideo(g);
        } else {
            int W = g.width();
            int H = g.height();
            g.fill(0, 0, W, H, 0xFF000000);
            this.sx = 0;
            this.sy = 0;
            this.sw = W;
            this.sh = H;
            if (!this.drawMitchPicture(g, 0, 0, W, H, true)) {
                this.centered(g, !Mitch.channelLive && !Mitch.live ? "The stream has ended" : "Waiting for the picture...", W / 2, H / 2 - 4, 0xFF9A9AA4);
            }

            if (Mitch.channelLive || Mitch.streaming()) {
                roundRect(g, 10, 10, 30, 12, 4, 0xFFFF3B4E);
                this.centered(g, "LIVE", 25, 12, -1);
                String v = Mitch.viewers + " watching";
                roundRect(g, 44, 10, this.font().width(v) + 8, 12, 4, -1728053248);
                g.text(v, 48, 12, -1);
            }

            this.drawMitchChatOverlay(g, 10, H - 10, Math.min(W / 2, 300), 6, 1.0F);
            circle(g, W - 14, 14, 9, -1442840576);
            Icons.centered(g, Icons.SHRINK, W - 14, 14.0F, 11.0F, -1);
            this.hit(W - 24, 4, W - 4, 24, () -> this.videoFull = false);
        }
    }

    @Override
    void drawSidewaysVideo(Gfx g) {
        if (this.app != PhoneUiBase.App.MITCH_WATCH) {
            super.drawSidewaysVideo(g);
        } else {
            g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, 0xFF000000);
            int L = this.sh;
            int S = this.sw;
            int vw = L;
            int vh = S;
            int ox = 0;
            int oy = 0;
            g.pushTurned(this.sx + this.sw, this.sy);
            if (!this.drawMitchPicture(g, 0, 0, L, S, true)) {
                this.centeredScaled(
                    g, !Mitch.channelLive && !Mitch.live ? "The stream has ended" : "Waiting for the picture...", L / 2, S / 2 - 3, 0.7F, 0xFF9A9AA4
                );
            }

            if (Mitch.channelLive || Mitch.streaming()) {
                roundRect(g, ox + 4, oy + 4, 22, 9, 3, 0xFFFF3B4E);
                this.centeredScaled(g, "LIVE", ox + 15, oy + 6, 0.6F, -1);
            }

            this.drawMitchChatOverlay(g, ox + 4, oy + vh - 4, vw / 2, 4, 0.55F);
            circle(g, L - 9, 9, 6, -1442840576);
            Icons.centered(g, Icons.ROTATE, L - 9, 9.0F, 8.0F, -1);
            g.pop();
            int baseX = this.sx + this.sw;
            int baseY = this.sy;
            this.hit(baseX - 16, baseY + L - 16, baseX, baseY + L, () -> this.videoSideways = false);
        }
    }

    public boolean watchingStream() {
        return this.app == PhoneUiBase.App.MITCH_WATCH && Mitch.channel != null && Mitch.channelLive && !ownStream();
    }

    private static boolean ownStream() {
        return Mitch.live && Compat.myId().equals(Mitch.channel);
    }

    private static boolean previewWouldLoop() {
        return ownStream() && !Capture.selfie() && HandPhone.visible();
    }

    private void drawLiveCard(Gfx g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF1A1020);
        this.centeredScaled(g, "§l● You're live", x + w / 2, y + h / 2 - 6, 0.8F, 0xFFFF3B4E);
        this.centeredScaled(
            g,
            "Preview hidden while your phone is in view",
            x + w / 2,
            y + h / 2 + 4,
            Math.min(0.5F, (float)(w - 6) / Math.max(1, this.font().width("Preview hidden while your phone is in view"))),
            0xFF9A9AA4
        );
    }

    public String debugMitchModes() {
        return "sideways=" + this.sidewaysVideo() + " full=" + this.fullScreenVideo();
    }

    void sendMitchChat() {
        String t = this.mitchChatField.get().strip();
        if (!t.isEmpty()) {
            Mitch.say(t);
            this.mitchChatField.set("");
        }
    }

    private void drawMitchChat(Gfx g, int top, int bottom, boolean mine) {
        List<Mitch.Line> lines;
        synchronized (Mitch.chat) {
            lines = new ArrayList<>(Mitch.chat);
        }

        int maxW = (int)((this.sw - 12) / 0.7F);

        record Row(Mitch.Line line, List<String> text, int h) {
        }

        List<Row> rows = new ArrayList<>();
        int total = 0;

        for (int i = lines.size() - 1; i >= 0 && total < bottom - top + this.scroll + 200; i--) {
            Mitch.Line l = lines.get(i);
            String name = l.notice()
                ? ""
                : (l.from() != null && ThePhoneMod.data.contacts.containsKey(l.from()) ? ThePhoneMod.data.nameOf(l.from()) : Config.hideName(l.name()));
            String badge = l.role() == 2 ? "★ " : (l.role() == 1 ? "⚔ " : "");
            String body = l.notice() ? l.text() : badge + name + ": " + clean(l.text());
            List<String> w = this.wrap(body, maxW);
            int h = w.size() * 8 + 2;
            rows.add(new Row(l, w, h));
            total += h;
        }

        this.scroll = Math.max(0, Math.min(this.scroll, Math.max(0, total - (bottom - top))));
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = bottom + this.scroll;
        if (rows.isEmpty()) {
            this.centeredScaled(g, mine ? "Your chat shows here" : "No messages yet", this.sx + this.sw / 2, (top + bottom) / 2 - 3, 0.7F, 0xFF5E5E68);
        }

        for (Row r : rows) {
            y -= r.h();
            if (y <= bottom && y + r.h() >= top) {
                Mitch.Line l = r.line();
                int yy = y + 1;

                for (int i = 0; i < r.text().size(); i++) {
                    String t = r.text().get(i);
                    if (l.notice()) {
                        g.textScaled("§o" + t, this.sx + 6, yy, 0.7F, 0xFF5E5E68);
                    } else if (i == 0) {
                        int c = l.role() == 2 ? 0xFFFF3B4E : (l.role() == 1 ? 0xFF34C759 : nameColor(l.from()));
                        int colon = t.indexOf(": ");
                        if (colon > 0) {
                            String head = t.substring(0, colon + 1);
                            g.textScaled(head, this.sx + 6, yy, 0.7F, c);
                            g.textScaled(t.substring(colon + 1), this.sx + 6 + this.font().width(head) * 0.7F, yy, 0.7F, -1);
                        } else {
                            g.textScaled(t, this.sx + 6, yy, 0.7F, -1);
                        }
                    } else {
                        g.textScaled(t, this.sx + 6, yy, 0.7F, -1);
                    }

                    yy += 8;
                }

                if (!l.notice() && l.from() != null) {
                    this.hit(this.sx, y, this.sx + this.sw, y + r.h(), () -> this.chatLineMenu(l, mine));
                }
            }
        }

        g.endScissor();
        this.clipHits(firstHit, top, bottom);
    }

    private static int nameColor(UUID id) {
        int[] c = new int[]{0xFF5AC8FA, 0xFFFFB800, 0xFFFF7AB6, 0xFF7CFC9A, 0xFFB388FF, 0xFFFF9F0A, 0xFF4FC3F7};
        return id == null ? -1 : c[Math.floorMod(id.hashCode(), c.length)];
    }

    private void chatLineMenu(Mitch.Line l, boolean mine) {
        UUID me = Compat.myId();
        boolean own = me.equals(l.from());
        String name = Config.hideName(l.name());
        List<PhoneUiBase.PopItem> items = new ArrayList<>();
        boolean streamer = Mitch.role == 2;
        boolean canModerate = Mitch.amMod() && !own && (streamer || l.role() == 0);
        if (Mitch.amMod() && (own || canModerate)) {
            items.add(new PhoneUiBase.PopItem("Delete message", 0xFFFF3B30, () -> Mitch.mod(1, null, l.id(), "")));
        }

        if (canModerate) {
            items.add(new PhoneUiBase.PopItem("Time out 1 minute", -1, () -> Mitch.mod(2, l.from(), 0L, "1")));
            items.add(new PhoneUiBase.PopItem("Time out 10 minutes", -1, () -> Mitch.mod(2, l.from(), 0L, "10")));
            items.add(new PhoneUiBase.PopItem("Time out 1 hour", -1, () -> Mitch.mod(2, l.from(), 0L, "60")));
            items.add(new PhoneUiBase.PopItem("Ban from my streams".replace("my", streamer ? "my" : "these"), 0xFFFF3B30, () -> Mitch.mod(3, l.from(), 0L, "")));
        }

        if (streamer && !own) {
            boolean isMod = l.role() == 1 || Mitch.mods.stream().anyMatch(m -> m.id().equals(l.from()));
            items.add(new PhoneUiBase.PopItem(isMod ? "Remove moderator" : "Make moderator", 0xFF34C759, () -> Mitch.mod(isMod ? 6 : 5, l.from(), 0L, "")));
        }

        if (!own) {
            items.add(new PhoneUiBase.PopItem("Report message", 0xFF9A9AA4, () -> this.openReport(5, l.id(), l.from(), l.name(), l.text())));
        }

        if (!items.isEmpty()) {
            this.openPopup(own ? "Your message" : name, items);
        }
    }

    void drawMitchRules(Gfx g) {
        int top = this.header(g, "Chat rules", true);
        boolean streamer = Mitch.role == 2;
        String[] tabs = new String[]{"Mods", "Banned", "Filter"};
        int tw = (this.sw - 10) / 3;

        for (int i = 0; i < 3; i++) {
            int t = i;
            roundRect(g, this.sx + 5 + i * tw + 1, top + 2, tw - 2, 13, 4, this.rulesTab == i ? 0xFF3A3A44 : 0xFF202027);
            this.centeredScaled(g, tabs[i], this.sx + 5 + i * tw + tw / 2, top + 6, 0.7F, this.rulesTab == i ? -1 : 0xFF9A9AA4);
            this.hit(this.sx + 5 + i * tw, top + 2, this.sx + 5 + (i + 1) * tw, top + 15, () -> {
                this.rulesTab = t;
                this.scroll = 0;
                this.mitchRuleField.set("");
            });
        }

        int y = top + 20;
        boolean canAdd = this.rulesTab != 0 || streamer;
        if (canAdd) {
            String ph = this.rulesTab == 0 ? "Player name to make a mod" : (this.rulesTab == 1 ? "Player name to ban" : "word, phrase, word* or /regex/");
            this.field(g, this.mitchRuleField, this.sx + 5, y, this.sw - 28, 14, ph);
            roundRect(g, this.sx + this.sw - 21, y, 16, 14, 5, 0xFF34C759);
            Icons.centered(g, Icons.PLUS, this.sx + this.sw - 13, y + 7, 8.0F, -1);
            this.hit(this.sx + this.sw - 21, y, this.sx + this.sw - 5, y + 14, this::addRule);
            y += 18;
        } else {
            g.textScaled("Only the streamer picks moderators.", this.sx + 7, y + 2, 0.6F, 0xFF5E5E68);
            y += 10;
        }

        if (this.rulesTab == 2) {
            for (String l : this.wrap(
                "Viewers' messages with any of these are held back. Moderators and the streamer aren't filtered. Slurs are always blocked everywhere.",
                (int)((this.sw - 14) / 0.55F)
            )) {
                g.textScaled(l, this.sx + 7, y, 0.55F, 0xFF5E5E68);
                y += 7;
            }

            y += 2;
        }

        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, y, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int yy = y - this.scroll;
        boolean mine = Mitch.channel != null && Mitch.channel.equals(Mitch.rulesFor);
        List<String> labels = new ArrayList<>();
        List<Runnable> removes = new ArrayList<>();
        if (mine) {
            if (this.rulesTab == 0) {
                for (Mitch.Ban m : Mitch.mods) {
                    labels.add(Config.hideName(m.name()));
                    removes.add(streamer ? () -> Mitch.mod(6, m.id(), 0L, "") : null);
                }
            }

            if (this.rulesTab == 1) {
                for (Mitch.Ban b : Mitch.bans) {
                    String left = b.until() == 0L ? "banned" : "timed out, " + RelayTime.left(b.until() - System.currentTimeMillis());
                    labels.add(Config.hideName(b.name()) + " · " + left);
                    removes.add(() -> Mitch.mod(4, b.id(), 0L, ""));
                }
            }

            if (this.rulesTab == 2) {
                for (String f : Mitch.filters) {
                    labels.add(f);
                    removes.add(() -> Mitch.mod(8, null, 0L, f));
                }
            }
        }

        if (labels.isEmpty()) {
            this.centeredScaled(
                g,
                this.rulesTab == 0 ? "No moderators yet" : (this.rulesTab == 1 ? "Nobody is banned" : "No filter words"),
                this.sx + this.sw / 2,
                yy + 10,
                0.7F,
                0xFF5E5E68
            );
        }

        for (int i = 0; i < labels.size(); i++) {
            roundRect(g, this.sx + 5, yy, this.sw - 10, 15, 5, 0xFF1C1C22);
            this.fitText(g, labels.get(i), this.sx + 10, yy + 4, this.sw - 56, -1);
            Runnable r = removes.get(i);
            if (r != null) {
                String act = this.rulesTab == 1 ? "Unban" : "Remove";
                float w = this.font().width(act) * 0.65F;
                g.textScaled(act, this.sx + this.sw - 10 - w, yy + 5, 0.65F, this.rulesTab == 1 ? 0xFF34C759 : 0xFFFF3B30);
                this.hit(this.sx + this.sw - 14 - Math.round(w), yy, this.sx + this.sw - 5, yy + 15, r);
            }

            yy += 17;
        }

        g.endScissor();
        int content = yy + this.scroll - y;
        this.scroll = Math.max(0, Math.min(this.scroll, content - (bottom - y)));
        this.clipHits(firstHit, y, bottom);
    }

    void addRule() {
        String t = this.mitchRuleField.get().strip();
        if (!t.isEmpty()) {
            switch (this.rulesTab) {
                case 0:
                    Mitch.mod(5, null, 0L, t);
                    break;
                case 1:
                    Mitch.mod(3, null, 0L, t);
                    break;
                default:
                    String bad = ChatFilter.problem(t);
                    if (bad != null) {
                        this.toast(bad);
                        return;
                    }

                    Mitch.mod(7, null, 0L, t);
            }

            this.mitchRuleField.set("");
        }
    }

    @Override
    void drawPopup(Gfx g) {
        List<PhoneUiBase.PopItem> items = this.popup;
        if (items != null && !items.isEmpty()) {
            List<String> reacts = this.popupReacts;
            int reactH = reacts == null ? 0 : 16;
            int rowH = 14;
            int w = Math.min(this.sw - 8, 104);
            int h = 13 + reactH + items.size() * rowH + 3;
            int x = Math.max(this.sx + 4, Math.min(this.popupX - w / 2, this.sx + this.sw - w - 4));
            int y = Math.max(this.sy + 14, Math.min(this.popupY, this.sy + this.sh - h - 10));
            this.hits.add(new PhoneUiBase.Hit(-10000, -10000, 10000, 10000, -1, () -> this.popup = null));
            roundRect(g, x - 1, y - 1, w + 2, h + 2, 7, -2013265920);
            roundRect(g, x, y, w, h, 6, -232644056);
            this.fitText(g, "§l" + this.popupTitle, x + 6, y + 3, w - 12, 0xFF9A9AA4);
            int iy = y + 13;
            if (reacts != null) {
                int n = reacts.size();
                int cell = Math.min(16, (w - 8) / Math.max(1, n));
                int rx = x + (w - cell * n) / 2;
                Consumer<String> act = this.popupReact;

                for (String e : reacts) {
                    boolean mine = e.equals(this.popupMine);
                    if (mine) {
                        roundRect(g, rx + 1, iy, cell - 2, 14, 5, 0xFF2E4A80);
                    }

                    Emoji.draw(g, e.substring(1, e.length() - 1), rx + (cell - 8) / 2.0F, iy + 3, 1.0F);
                    this.hit(rx, iy, rx + cell, iy + 14, () -> {
                        this.popup = null;
                        this.popupReacts = null;
                        if (act != null) {
                            act.accept(e);
                        }
                    });
                    rx += cell;
                }

                iy += reactH;
            }

            for (PhoneUiBase.PopItem it : items) {
                boolean hover = this.lastMouseX >= x
                    && this.lastMouseX < x + w
                    && this.lastMouseY >= iy
                    && this.lastMouseY < iy + rowH
                    && !HandPhone.handMode();
                if (hover) {
                    roundRect(g, x + 2, iy, w - 4, rowH, 4, 0xFF34343C);
                }

                g.fill(x + 6, iy, x + w - 6, iy + 1, 587202559);
                g.textScaled(this.ellipsize(it.label(), (int)((w - 14) / 0.75F)), x + 7, iy + 4, 0.75F, it.color());
                Runnable r = it.action();
                this.hit(x, iy, x + w, iy + rowH, () -> {
                    this.popup = null;
                    r.run();
                });
                iy += rowH;
            }
        }
    }

    void drawReport(Gfx g) {
        int y = this.header(g, "Report", true) + 4;

        String what = switch (this.reportKind) {
            case 1, 2 -> "a message";
            case 3 -> "a blog post";
            case 4 -> "a comment";
            case 5 -> "a stream chat message";
            default -> "a stream";
        };

        for (String l : this.wrap("Reporting " + what + " from " + Config.hideName(this.reportName), (int)((this.sw - 14) / 0.65F))) {
            g.textScaled(l, this.sx + 7, y, 0.65F, 0xFF9A9AA4);
            y += 8;
        }

        y -= 8;
        y += 9;
        if (!this.reportContent.isBlank()) {
            List<String> w = this.wrapMax("“" + clean(this.reportContent) + "”", (int)((this.sw - 18) / 0.65F), 3);
            int n = w.size();
            roundRect(g, this.sx + 5, y, this.sw - 10, n * 8 + 6, 5, 0xFF1C1C22);

            for (int i = 0; i < n; i++) {
                g.textScaled(w.get(i), this.sx + 9, y + 3 + i * 8, 0.65F, -1);
            }

            y += n * 8 + 10;
        }

        g.textScaled("WHAT'S WRONG?", this.sx + 7, y, 0.6F, 0xFF5E5E68);
        y += 8;

        for (String reason : REASONS) {
            roundRect(g, this.sx + 5, y, this.sw - 10, 15, 5, 0xFF202027);
            g.textScaled(reason, this.sx + 10, y + 4, 0.75F, -1);
            this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 15, () -> {
                Mitch.report(this.reportKind, this.reportId, this.reportAuthor, this.reportName, this.reportContent, reason);
                this.toast(Mitch.online() ? "Reported. The relay's owner will look at it." : "No service: couldn't send the report");
                this.goBack();
            });
            y += 17;
        }

        g.textScaled("They aren't told who reported them.", this.sx + 7, y + 2, 0.6F, 0xFF5E5E68);
    }

    @Override
    int drawFilterSettings(Gfx g, int y) {
        for (String l : this.wrap(
            "Words here are starred out in everything you read: messages, groups, blogs and stream chat. Use a word, a phrase, word* for anything starting with it, or /regex/.",
            (int)((this.sw - 14) / 0.6F)
        )) {
            g.textScaled(l, this.sx + 7, y, 0.6F, 0xFF5E5E68);
            y += 7;
        }

        y += 4;
        g.textScaled("WORD GROUPS", this.sx + 7, y, 0.6F, 0xFF5E5E68);
        y += 8;

        for (String p : ChatFilter.PRESETS.keySet()) {
            boolean on = Config.filterPresets.contains(p);
            y = this.toggle(g, y, p, on ? "On" : "Off", () -> {
                if (!Config.filterPresets.remove(p)) {
                    Config.filterPresets.add(p);
                }

                Config.filterChanged();
                Config.save();
            });
        }

        y += 4;
        g.textScaled("YOUR WORDS (" + Config.myFilter.size() + ")", this.sx + 7, y, 0.6F, 0xFF5E5E68);
        y += 8;
        this.field(g, this.filterField, this.sx + 5, y, this.sw - 28, 14, "word, phrase, word* or /regex/");
        roundRect(g, this.sx + this.sw - 21, y, 16, 14, 5, 0xFF34C759);
        Icons.centered(g, Icons.PLUS, this.sx + this.sw - 13, y + 7, 8.0F, -1);
        this.hit(this.sx + this.sw - 21, y, this.sx + this.sw - 5, y + 14, this::addFilterWord);
        y += 18;

        for (String w : List.copyOf(Config.myFilter)) {
            roundRect(g, this.sx + 5, y, this.sw - 10, 14, 5, 0xFF1C1C22);
            this.fitText(g, w, this.sx + 10, y + 3, this.sw - 44, ChatFilter.isRegex(w) ? 0xFF5AC8FA : -1);
            g.textScaled("Remove", this.sx + this.sw - 34, y + 4, 0.65F, 0xFFFF3B30);
            this.hit(this.sx + this.sw - 38, y, this.sx + this.sw - 5, y + 14, () -> {
                Config.myFilter.remove(w);
                Config.filterChanged();
                Config.save();
            });
            y += 16;
        }

        return y + 4;
    }

    void addFilterWord() {
        String t = this.filterField.get().strip();
        if (!t.isEmpty()) {
            String bad = ChatFilter.problem(t);
            if (bad != null) {
                this.toast(bad);
            } else if (Config.myFilter.size() >= 200) {
                this.toast("Your filter is full (200 entries)");
            } else {
                if (!Config.myFilter.contains(t)) {
                    Config.myFilter.add(t);
                }

                Config.filterChanged();
                Config.save();
                this.filterField.set("");
            }
        }
    }

    @Override
    void onLeave(PhoneUiBase.App from) {
        super.onLeave(from);
        if (from == PhoneUiBase.App.MITCH_WATCH) {
            this.videoSideways = false;
            this.videoFull = false;
            if (!Mitch.live) {
                Mitch.leave();
            }
        }

        if (from == PhoneUiBase.App.CAMERA && Recorder.recording()) {
            Recorder.stop();
        }

        if (from == PhoneUiBase.App.CAMERA) {
            this.cameraVideo = false;
        }

        if (from == PhoneUiBase.App.MINE || from == PhoneUiBase.App.MINE_EDIT) {
            SoundPlayer.stop();
        }
    }

    public void debugMitchWatch() {
        this.go(PhoneUiBase.App.MITCH_WATCH);
    }

    public void debugReport(int kind, UUID author, String name, String content) {
        this.openReport(kind, 1L, author, name, content);
    }

    public void debugRulesTab(int t) {
        this.rulesTab = t;
    }

    static final class RelayTime {
        static String left(long ms) {
            long m = Math.max(1L, (ms + 59999L) / 60000L);
            if (m < 60L) {
                return m + " min left";
            }

            long h = (m + 59L) / 60L;
            return h < 48L ? h + " h left" : (h + 23L) / 24L + " days left";
        }
    }
}
