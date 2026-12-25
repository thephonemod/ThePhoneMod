package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.AudioIO;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.media.Capture;
import dev.thephonemod.media.Images;
import dev.thephonemod.net.Google;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

abstract class CallScreens extends PhoneUiBase {
    String pendingLookup;
    int pendingCallMode = -1;
    final PhoneUiBase.Field dialField = new PhoneUiBase.Field(32);
    int volumeScroll;
    private boolean callExpanded;

    public void debugVolumePanel(boolean on) {
        this.volumePanel = on;
    }

    void dial(int mode) {
        String q = this.dialField.get().trim();
        if (!q.isEmpty()) {
            for (PhoneData.Contact c : ThePhoneMod.data.contacts.values()) {
                String want = q.startsWith("@") ? q.substring(1) : q;
                if (c.name.equalsIgnoreCase(want) || want.equalsIgnoreCase(Config.nickname(c.id))) {
                    this.startCall(c, mode == 1);
                    return;
                }
            }

            this.pendingLookup = q;
            this.pendingCallMode = mode;
            ThePhoneMod.lookup(q);
        }
    }

    void startGroupCall(PhoneData.Group g, boolean video) {
        ThePhoneMod.calls.callGroup(g, video);
        if (ThePhoneMod.calls.state() != CallManager.State.NONE) {
            this.go(PhoneUiBase.App.CALL);
        }
    }

    void startCall(PhoneData.Contact c, boolean video) {
        ThePhoneMod.calls.call(c, video);
        if (ThePhoneMod.calls.state() != CallManager.State.NONE) {
            this.go(PhoneUiBase.App.CALL);
        }
    }

    public boolean fullScreenCall() {
        return Compat.phoneOpen() && (this.expandedCall() || this.fullPhoto() || this.fullScreenVideo());
    }

    boolean expandedCall() {
        return this.app == PhoneUiBase.App.CALL && this.callExpanded && ThePhoneMod.calls.video() && ThePhoneMod.calls.state() == CallManager.State.ACTIVE;
    }

    static final int FACETIME = 0xFF30B858;

    void drawPhoneApp(Gfx g) {
        int top = this.header(g, "Phone", true);
        this.field(g, this.dialField, this.sx + 5, top + 4, this.sw - 10, 14, "Username");
        int bw = (this.sw - 15) / 2;
        this.iconLabelButton(g, this.sx + 5, top + 21, bw, 14, Icons.PHONE, "Call", 0xFF34C759, () -> this.dial(0));
        this.iconLabelButton(g, this.sx + 10 + bw, top + 21, bw, 14, Icons.VIDEO, "Video", 0xFF2F7CF6, () -> this.dial(1));
        top += 40;
        List<PhoneData.Contact> favs = new ArrayList<>();

        for (PhoneData.Contact c : ThePhoneMod.data.sortedContacts()) {
            if (Config.isFavorite(c.id)) {
                favs.add(c);
            }
        }

        if (!favs.isEmpty()) {
            g.text("§lFavorites", this.sx + 6, top, -1);
            top += 11;
            int per = Math.max(1, (this.sw - 8) / 26);

            for (int i = 0; i < Math.min(per, favs.size()); i++) {
                PhoneData.Contact c = favs.get(i);
                int cx = this.sx + 4 + 13 + i * 26;
                this.avatar(g, c.id, c.shown(), cx, top + 9, 9);
                if (c.online) {
                    circle(g, cx + 6, top + 15, 3, c.presenceColor());
                }

                this.centeredScaled(g, this.ellipsize(c.shown(), 30), cx, top + 21, 0.55F, 0xFF9A9AA4);
                this.hit(cx - 12, top, cx + 12, top + 27, () -> this.startCall(c, false));
            }

            top += 31;
        }

        g.text("§lRecents", this.sx + 6, top, -1);
        top += 11;
        int bottom = this.sy + this.sh - 10;
        List<PhoneData.CallLog> logs = ThePhoneMod.data.calls;
        if (logs.isEmpty()) {
            this.centered(g, "No recent calls", this.sx + this.sw / 2, top + 16, 0xFF9A9AA4);
        } else {
            int rowH = 20;
            this.scroll = Math.min(this.scroll, Math.max(0, logs.size() * rowH - (bottom - top)));
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int y = top - this.scroll;

            for (int i = logs.size() - 1; i >= 0; i--) {
                PhoneData.CallLog l = logs.get(i);
                if (y + rowH > top && y < bottom) {
                    Icons.centered(
                        g, l.group ? Icons.GROUP : (l.video ? Icons.VIDEO : Icons.PHONE), this.sx + 10, y + rowH / 2.0F, 8.0F, l.missed ? 0xFFFF3B30 : 0xFF9A9AA4
                    );
                    g.text(this.ellipsize(l.group ? l.name : PhoneData.nick(l.peer, l.name), this.sw - 46), this.sx + 18, y + 2, l.missed ? 0xFFFF3B30 : -1);
                    String sub = (l.group ? (l.video ? "Group video" : "Group call") : (l.video ? "Video" : "Call"))
                        + " · "
                        + (l.missed ? "Missed" : (l.seconds > 0 ? duration(l.seconds) : (l.outgoing ? "No answer" : "Declined")));
                    g.textScaled(this.ellipsize(sub, (int)((this.sw - 46) / 0.75F)), this.sx + 18, y + 12, 0.75F, 0xFF9A9AA4);
                    String t = ago(l.time);
                    g.textScaled(t, this.sx + this.sw - 6 - this.font().width(t) * 0.75F, y + 7, 0.75F, 0xFF9A9AA4);
                    PhoneData.Contact c = ThePhoneMod.data.contacts.get(l.peer);
                    PhoneData.Group grp = ThePhoneMod.data.groups.get(l.peer);
                    boolean video = l.video;
                    if (grp != null) {
                        this.hit(this.sx, Math.max(y, top), this.sx + this.sw, Math.min(y + rowH, bottom), () -> this.startGroupCall(grp, video));
                    } else if (c != null) {
                        this.hit(this.sx, Math.max(y, top), this.sx + this.sw, Math.min(y + rowH, bottom), () -> this.startCall(c, video));
                    }
                }

                y += rowH;
            }

            g.endScissor();
        }
    }

    private boolean faceContacts;

    void drawFaceTime(Gfx g) {
        int top = this.header(g, "FaceTime", true);
        List<PhoneData.CallLog> logs = new ArrayList<>();
        for (int i = ThePhoneMod.data.calls.size() - 1; i >= 0; i--) {
            PhoneData.CallLog l = ThePhoneMod.data.calls.get(i);
            if (l.video) {
                logs.add(l);
            }
        }

        boolean contacts = this.faceContacts || logs.isEmpty();
        int half = (this.sw - 10) / 2;
        roundRect(g, this.sx + 5, top + 4, this.sw - 10, 13, 6, 0xFF1C1C22);
        roundRect(g, this.sx + 5 + (contacts ? half : 0), top + 4, half, 13, 6, FACETIME);
        this.centeredScaled(g, "Recents", this.sx + 5 + half / 2, top + 8, 0.75F, contacts ? 0xFF9A9AA4 : -1);
        this.centeredScaled(g, "Contacts", this.sx + 5 + half + half / 2, top + 8, 0.75F, contacts ? -1 : 0xFF9A9AA4);
        this.hit(this.sx + 5, top + 3, this.sx + 5 + half, top + 18, () -> {
            this.faceContacts = false;
            this.scroll = 0;
        });
        this.hit(this.sx + 5 + half, top + 3, this.sx + this.sw - 5, top + 18, () -> {
            this.faceContacts = true;
            this.scroll = 0;
        });
        int y0 = top + 20;
        int bottom = this.sy + this.sh - 10;
        int row = 22;
        g.scissor(this.sx, y0, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = y0 + 1 - this.scroll;
        if (contacts) {
            for (PhoneData.Group grp : ThePhoneMod.data.groups.values()) {
                boolean live = grp.activeCall != 0L;
                circle(g, this.sx + 14, y + row / 2, 8, avatarColor(grp.id));
                Icons.centered(g, Icons.GROUP, this.sx + 14, y + row / 2, 10.0F, -1);
                this.fitScaled(g, grp.name, this.sx + 26, y + 4, this.sw - 50, 0.85F, -1);
                this.fitScaled(g, live ? "Call in progress" : "Group", this.sx + 26, y + 13, this.sw - 50, 0.6F, live ? GREEN : 0xFF9A9AA4);
                this.roundButton(g, this.sx + this.sw - 13, y + row / 2, 8, Icons.VIDEO, FACETIME, -1, () -> this.startGroupCall(grp, true));
                y += row;
            }

            List<PhoneData.Contact> all = ThePhoneMod.data.sortedContacts();
            for (PhoneData.Contact c : all) {
                if (y + row > y0 && y < bottom) {
                    this.avatar(g, c.id, c.shown(), this.sx + 14, y + row / 2, 8);
                    if (c.online) {
                        circle(g, this.sx + 20, y + row / 2 + 6, 3, c.presenceColor());
                    }

                    this.fitScaled(g, c.shown(), this.sx + 26, y + 4, this.sw - 68, 0.85F, -1);
                    this.fitScaled(g, c.online ? "Online" : "Offline", this.sx + 26, y + 13, this.sw - 68, 0.6F, 0xFF9A9AA4);
                    this.roundButton(g, this.sx + this.sw - 31, y + row / 2, 8, Icons.PHONE, 0xFF2A2A30, -1, () -> this.startCall(c, false));
                    this.roundButton(g, this.sx + this.sw - 13, y + row / 2, 8, Icons.VIDEO, FACETIME, -1, () -> this.startCall(c, true));
                }

                y += row;
            }

            if (all.isEmpty() && ThePhoneMod.data.groups.isEmpty()) {
                Icons.centered(g, Icons.VIDEO, this.sx + this.sw / 2, y + 30, 18.0F, 0xFF4A4A54);
                this.centeredScaled(g, "No one to call yet", this.sx + this.sw / 2, y + 46, 0.75F, 0xFF9A9AA4);
                this.button(g, this.sx + this.sw / 2 - 30, y + 58, 60, 13, "Add contacts", FACETIME, -1, () -> this.go(PhoneUiBase.App.CONTACTS));
            }
        } else {
            for (PhoneData.CallLog l : logs) {
                if (y + row > y0 && y < bottom) {
                    String name = l.group ? l.name : PhoneData.nick(l.peer, l.name);
                    if (l.group) {
                        circle(g, this.sx + 14, y + row / 2, 8, avatarColor(l.peer));
                        Icons.centered(g, Icons.GROUP, this.sx + 14, y + row / 2, 10.0F, -1);
                    } else {
                        this.avatar(g, l.peer, name, this.sx + 14, y + row / 2, 8);
                    }

                    boolean bad = l.missed && !l.outgoing;
                    this.fitScaled(g, name, this.sx + 26, y + 4, this.sw - 50, 0.85F, bad ? RED : -1);
                    this.callArrow(g, this.sx + 26, y + 13, l.outgoing, bad);
                    String how = l.missed && !l.outgoing ? "Missed" : l.seconds > 0 ? duration(l.seconds) : l.outgoing ? "No answer" : "Declined";
                    this.fitScaled(g, how + " · " + ago(l.time), this.sx + 32, y + 13, this.sw - 56, 0.6F, 0xFF9A9AA4);
                    PhoneData.Contact c = ThePhoneMod.data.contacts.get(l.peer);
                    PhoneData.Group grp = ThePhoneMod.data.groups.get(l.peer);
                    if (c != null || grp != null) {
                        Runnable again = () -> {
                            if (grp != null) {
                                this.startGroupCall(grp, true);
                            } else {
                                this.startCall(c, true);
                            }
                        };
                        this.hit(this.sx, y, this.sx + this.sw - 24, y + row, again);
                        this.roundButton(g, this.sx + this.sw - 13, y + row / 2, 8, Icons.VIDEO, FACETIME, -1, again);
                    }
                }

                y += row;
            }
        }

        g.endScissor();
        this.scroll = Math.max(0, Math.min(this.scroll, y + this.scroll - bottom + 4));
        this.clipHits(firstHit, y0, bottom);
    }

    private void callArrow(Gfx g, int x, int y, boolean out, boolean missed) {
        int c = missed ? RED : out ? BLUE : GREEN;
        for (int i = 0; i < 4; i++) {
            g.fill(x + i, out ? y + 3 - i : y + i, x + i + 1, (out ? y + 3 - i : y + i) + 1, c);
        }

        if (out) {
            g.fill(x + 1, y, x + 4, y + 1, c);
            g.fill(x + 3, y, x + 4, y + 3, c);
        } else {
            g.fill(x + 3, y + 1, x + 4, y + 4, c);
            g.fill(x + 1, y + 3, x + 4, y + 4, c);
        }
    }

    static void fit(Gfx g, Images.LiveTexture t, int x, int y, int w, int h) {
        float target = (float)w / h;
        float src = (float)t.width / Math.max(1, t.height);
        int dw = w;
        int dh = h;
        if (src > target) {
            dh = Math.max(1, Math.round(w / src));
        } else {
            dw = Math.max(1, Math.round(h * src));
        }

        g.image(t.id, x + (w - dw) / 2, y + (h - dh) / 2, dw, dh, 0, 0, t.width, t.height, t.width, t.height);
    }

    static void cover(Gfx g, Images.LiveTexture t, int x, int y, int w, int h) {
        float target = (float)w / h;
        float src = (float)t.width / t.height;
        int u = 0;
        int v = 0;
        int rw = t.width;
        int rh = t.height;
        if (src > target) {
            rw = Math.max(1, Math.round(t.height * target));
            u = (t.width - rw) / 2;
        } else {
            rh = Math.max(1, Math.round(t.width / target));
            v = (t.height - rh) / 2;
        }

        g.image(t.id, x, y, w, h, u, v, rw, rh, t.width, t.height);
    }

    static void show(Gfx g, Images.LiveTexture t, int x, int y, int w, int h) {
        if (t.width > t.height && w < h) {
            g.fill(x, y, x + w, y + h, 0xFF000000);
            fit(g, t, x, y, w, h);
        } else {
            cover(g, t, x, y, w, h);
        }
    }

    public boolean onCallScreen() {
        return this.app == PhoneUiBase.App.CALL && Compat.phoneOpen();
    }

    private void backdrop(Gfx g, UUID who) {
        int tint = who == null ? 0xFF2A3A6A : avatarColor(who);
        int from = lerpColor(tint, 0xFF000000, 0.55F);
        for (int i = 0; i < 16; i++) {
            int inset = i == 0 || i == 15 ? 3 : 0;
            g.fill(
                this.sx + inset, this.sy + this.sh * i / 16, this.sx + this.sw - inset, this.sy + this.sh * (i + 1) / 16, lerpColor(from, 0xFF0C0C12, i / 15.0F)
            );
        }
    }

    private void drawEnded(Gfx g, CallManager.Ended e) {
        this.backdrop(g, e.who());
        int cx = this.sx + this.sw / 2;
        int cy = this.sy + this.sh / 3 - 8;
        if (e.group() || e.who() == null) {
            circle(g, cx, cy, 22, avatarColor(e.who() == null ? new UUID(0L, 0L) : e.who()));
            Icons.centered(g, Icons.GROUP, cx, cy, 26.0F, -1);
        } else {
            this.avatar(g, e.who(), e.name(), cx, cy, 22);
        }

        this.centeredScaled(g, this.ellipsize(e.name(), (int)((this.sw - 10) / 1.3F)), cx, cy + 30, 1.3F, -1);
        this.centered(g, e.line(), cx, cy + 46, 0xFFFF6470);
        if (e.seconds() > 0) {
            this.centeredScaled(g, duration(e.seconds()), cx, cy + 58, 0.8F, 0xFFB8B8C2);
        }

        this.hit(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, ThePhoneMod.calls::dismissEnded);
    }

    void drawCall(Gfx g) {
        CallManager calls = ThePhoneMod.calls;
        CallManager.State state = calls.state();
        CallManager.Ended over = calls.ended();
        if (over != null) {
            this.drawEnded(g, over);
        }

        if (state != CallManager.State.NONE) {
            boolean active = state == CallManager.State.ACTIVE;
            boolean group = calls.isGroup();
            UUID main = calls.mainSpeaker();
            Map<UUID, String> people = calls.participants();
            int cx = this.sx + this.sw / 2;
            boolean videoActive = calls.video() && active;
            Images.LiveTexture mainView = main == null ? null : calls.view(main);
            boolean remoteVideo = false;
            boolean selfBig = calls.video() && !active && state == CallManager.State.OUTGOING && calls.cameraOn() && Capture.selfView.prepare();
            if (videoActive) {
                this.drawVideoCall(g);
            } else if (remoteVideo) {
                g.scissor(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh);
                cover(g, mainView, this.sx, this.sy, this.sw, this.sh);
                g.endScissor();
            } else if (selfBig) {
                g.scissor(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh);
                cover(g, Capture.selfView, this.sx, this.sy, this.sw, this.sh);
                g.endScissor();
                g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, 1426063360);
            } else {
                this.backdrop(g, active && main != null ? main : group ? calls.groupId() : calls.ringPeer());
            }

            if (!videoActive) {
                if (remoteVideo) {
                    g.fill(this.sx, this.sy + 12, this.sx + this.sw, this.sy + 34, 1711276032);
                    g.text("§l" + this.ellipsize(calls.nameOf(main), this.sw - 12), this.sx + 6, this.sy + 14, -1);
                    String sub = (group ? calls.title() + " · " : "") + this.callLine(calls);
                    g.textScaled(this.ellipsize(sub, (int)((this.sw - 12) / 0.75F)), this.sx + 6, this.sy + 25, 0.75F, 0xFFDDDDDD);
                } else {
                    int ry = this.sy + this.sh / 3 - 8;
                    String bigName;
                    if (!active && group) {
                        circle(g, cx, ry, 22, avatarColor(calls.groupId()));
                        Icons.centered(g, Icons.GROUP, cx, ry, 26.0F, -1);
                        bigName = calls.title();
                    } else {
                        UUID who = main != null ? main : calls.ringPeer();
                        String whoName = calls.nameOf(who);
                        if (active) {
                            int pulse = Math.round(calls.level(who) * 10.0F);
                            if (pulse > 0) {
                                circle(g, cx, ry, 22 + pulse, 1429522265);
                            }
                        }

                        if (who != null) {
                            this.avatar(g, who, whoName, cx, ry, 22);
                        }

                        bigName = who != null ? whoName : calls.title();
                    }

                    this.centeredScaled(g, this.ellipsize(bigName, (int)((this.sw - 10) / 1.5F)), cx, ry + 30, 1.5F, -1);

                    String sub = switch (state) {
                        case INCOMING -> group ? calls.ringPeerName() + " is calling" : (calls.video() ? "FaceTime Video..." : "FaceTime Audio...");
                        case OUTGOING -> (group ? "Ringing the group" : "Calling") + ".".repeat((int)(System.currentTimeMillis() / 400L % 4L));
                        default -> (group ? calls.title() + " · " : "") + this.callLine(calls);
                    };
                    this.centered(g, this.ellipsize(sub, this.sw - 10), cx, ry + 46, 0xFFCCCCCC);
                    if (group && active && people.isEmpty()) {
                        this.centeredScaled(g, "Waiting for others to join...", cx, ry + 58, 0.75F, 0xFF9A9AA4);
                    }
                }
            }

            boolean selfPip = false;
            if (selfPip) {
                int pw = group ? this.sw / 3 : this.sw * 2 / 5;
                int ph = pw * 4 / 3;
                int px = this.sx + this.sw - pw - 5;
                int py = this.sy + 38;
                roundRect(g, px - 1, py - 1, pw + 2, ph + 2, 4, -1426063361);
                cover(g, Capture.selfView, px, py, pw, ph);
            }

            int by = this.sy + this.sh - 32;
            if (active && !videoActive && !this.volumePanel && people.size() > (main == null ? 0 : 1)) {
                int tile = calls.video() ? 30 : 22;
                int th = calls.video() ? 40 : 22;
                int gap = 4;
                List<UUID> others = new ArrayList<>();

                for (UUID p : people.keySet()) {
                    if (!p.equals(main)) {
                        others.add(p);
                    }
                }

                int maxTiles = Math.max(1, (this.sw - 8) / (tile + gap));
                int shown = Math.min(others.size(), maxTiles);
                int total = shown * tile + (shown - 1) * gap;
                int tx = this.sx + (this.sw - total) / 2;
                int ty = by - 22 - th;

                for (int i = 0; i < shown; i++) {
                    UUID p = others.get(i);
                    boolean talking = calls.level(p) > 0.05F;
                    int x = tx + i * (tile + gap);
                    if (calls.video()) {
                        roundRect(g, x - 1, ty - 1, tile + 2, th + 2, 4, talking ? 0xFF34C759 : -1996488705);
                        Images.LiveTexture v = calls.view(p);
                        if (v.prepare()) {
                            cover(g, v, x, ty, tile, th);
                        } else {
                            g.fill(x, ty, x + tile, ty + th, 0xFF1C1C22);
                            this.avatar(g, p, people.get(p), x + tile / 2, ty + th / 2, 8);
                        }
                    } else {
                        if (talking) {
                            circle(g, x + tile / 2, ty + th / 2, tile / 2 + 2, 0xFF34C759);
                        }

                        this.avatar(g, p, people.get(p), x + tile / 2, ty + th / 2, tile / 2);
                    }

                    this.centeredScaled(g, this.ellipsize(people.get(p), (int)((tile + gap) / 0.6F)), x + tile / 2, ty + th + 2, 0.6F, -1);
                }

                if (others.size() > shown) {
                    this.centeredScaled(g, "+" + (others.size() - shown) + " more", cx, ty - 8, 0.6F, 0xFF9A9AA4);
                }
            }

            String audioError = AudioIO.micError != null ? AudioIO.micError : AudioIO.speakerError;
            if (audioError != null && active && !this.volumePanel) {
                int ey = videoActive ? this.sy + 40 : this.sy + this.sh - 66 - (people.size() > 1 ? 50 : 0);
                if (videoActive) {
                    g.fill(this.sx, ey - 2, this.sx + this.sw, ey + 8, -1728053248);
                }

                this.centeredScaled(g, this.ellipsize(audioError, (int)((this.sw - 8) / 0.75F)), cx, ey, 0.75F, 0xFFFF3B30);
            }

            if (state == CallManager.State.INCOMING) {
                this.callButton(g, this.sx + this.sw / 4, by, 12, Icons.CLOSE, 0xFFFF3B30, -1, "Decline", calls::hangUp);
                this.callButton(
                    g, this.sx + this.sw * 3 / 4, by, 12, calls.video() ? Icons.VIDEO : Icons.PHONE, 0xFF34C759, -1, group ? "Join" : "Accept", calls::accept
                );
            } else {
                g.fill(this.sx, by - 18, this.sx + this.sw, this.sy + this.sh, 1426063360);
                boolean v = calls.video();
                boolean vol = active && !people.isEmpty() && !v;
                int n = v ? (active ? 5 : 4) : 2 + (vol ? 1 : 0);
                int r = v ? 9 : 11;
                int step = this.sw / n;
                int x = this.sx + step / 2;
                this.captionMaxW = step - 3;
                boolean muted = AudioIO.muted;
                if (!muted && AudioIO.transmitting) {
                    circle(g, x, by, r + 2, 0xFF34C759);
                }

                this.callButton(
                    g,
                    x,
                    by,
                    r,
                    muted ? Icons.MIC_OFF : Icons.MIC,
                    muted ? -1 : 1728053247,
                    muted ? 0xFF000000 : -1,
                    muted ? "Unmute" : "Mute",
                    () -> AudioIO.muted = !AudioIO.muted
                );
                x += step;
                if (v) {
                    boolean cam = calls.cameraOn();
                    this.callButton(g, x, by, r, Icons.VIDEO, cam ? 1728053247 : -1, cam ? -1 : 0xFF000000, cam ? "Cam" : "Cam off", calls::toggleCamera);
                    x += step;
                    if (active) {
                        boolean share = calls.sharing();
                        this.callButton(g, x, by, r, Icons.CAST, share ? 0xFFFF9F0A : 1728053247, -1, share ? "Stop" : "Screen", calls::toggleSharing);
                        x += step;
                    }

                    boolean selfie = Capture.selfie();
                    this.callButton(g, x, by, r, Icons.FLIP, selfie ? -1 : 1728053247, selfie ? 0xFF000000 : -1, selfie ? "Selfie" : "Flip", calls::flipCamera);
                    x += step;
                }

                if (vol) {
                    boolean deaf = AudioIO.deafened;
                    this.callButton(
                        g,
                        x,
                        by,
                        r,
                        deaf ? Icons.SPEAKER_OFF : Icons.SPEAKER,
                        !this.volumePanel && !deaf ? 1728053247 : -1,
                        !this.volumePanel && !deaf ? -1 : 0xFF000000,
                        deaf ? "Deafened" : "Volume",
                        () -> {
                            this.volumePanel = !this.volumePanel;
                            this.volumeScroll = 0;
                        }
                    );
                    x += step;
                }

                this.callButton(g, x, by, r, Icons.HANG_UP, 0xFFFF3B30, -1, group ? "Leave" : "End", calls::hangUp);
                this.captionMaxW = Integer.MAX_VALUE;
            }

            if (this.volumePanel && (!active || people.isEmpty())) {
                this.volumePanel = false;
            }

            if (this.volumePanel) {
                this.drawVolumePanel(g, people, by - 20);
            }
        }
    }

    private String callLine(CallManager calls) {
        if (ThePhoneMod.relay.reconnecting) {
            return "Reconnecting...";
        }

        for (UUID id : calls.participants().keySet()) {
            if (calls.away(id)) {
                return calls.participants().size() == 1 ? "They're reconnecting..." : calls.nameOf(id) + " is reconnecting...";
            }
        }

        return duration(calls.seconds());
    }

    private void drawVideoCall(Gfx g) {
        CallManager calls = ThePhoneMod.calls;
        UUID me = Compat.myId();
        Map<UUID, String> people = calls.participants();
        boolean expanded = this.expandedCall();
        boolean grid = calls.grid() && !people.isEmpty();
        UUID pinned = calls.pinned();
        UUID focus = calls.focus();
        int top = this.sy + (expanded ? 0 : 12);
        int by = this.sy + this.sh - 32;
        int areaTop = top + 24;
        int areaBottom = by - 20;
        List<UUID> everyone = new ArrayList<>(people.keySet());
        everyone.add(me);
        if (grid) {
            g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, 0xFF0B0F16);
            int gap = 3;
            int areaX = this.sx + 4;
            int areaW = this.sw - 8;
            int areaH = areaBottom - areaTop;
            int n = everyone.size();
            int bestCols = 1;
            int bestW = 0;
            int bestH = 0;

            for (int cols = 1; cols <= n; cols++) {
                int rows = (n + cols - 1) / cols;
                int tw = (areaW - (cols - 1) * gap) / cols;
                int th = (areaH - (rows - 1) * gap) / rows;
                tw = Math.min(tw, th * 16 / 9);
                th = Math.min(th, tw * 4 / 3);
                if (tw * th > bestW * bestH) {
                    bestCols = cols;
                    bestW = tw;
                    bestH = th;
                }
            }

            int rows = (n + bestCols - 1) / bestCols;
            int gridH = rows * bestH + (rows - 1) * gap;
            int y0 = areaTop + (areaH - gridH) / 2;

            for (int i = 0; i < n; i++) {
                int row = i / bestCols;
                int col = i % bestCols;
                int inRow = Math.min(bestCols, n - row * bestCols);
                int rowW = inRow * bestW + (inRow - 1) * gap;
                int x = areaX + (areaW - rowW) / 2 + col * (bestW + gap);
                int y = y0 + row * (bestH + gap);
                UUID id = everyone.get(i);
                this.videoTile(g, id, id.equals(me) ? "You" : people.get(id), x, y, bestW, bestH, id.equals(me), id.equals(pinned));
                this.hit(x, y, x + bestW, y + bestH, () -> {
                    calls.pin(id);
                    calls.setGrid(false);
                    this.toast("Pinned " + (id.equals(me) ? "yourself" : people.getOrDefault(id, "")));
                });
            }
        } else {
            boolean focusMe = me.equals(focus);
            Images.LiveTexture big = focusMe
                ? (calls.showingMe() && Capture.selfView.prepare() ? Capture.selfView : null)
                : (focus != null && calls.seen(focus) && calls.view(focus).prepare() ? calls.view(focus) : null);
            if (big != null) {
                g.scissor(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh);
                show(g, big, this.sx, this.sy, this.sw, this.sh);
                g.endScissor();
            } else {
                this.backdrop(g, focus);
                if (focus != null) {
                    int pulse = Math.round(calls.level(focus) * 10.0F);
                    int ay = (areaTop + areaBottom) / 2 - 20;
                    if (pulse > 0) {
                        circle(g, this.sx + this.sw / 2, ay, 22 + pulse, 1429522265);
                    }

                    this.avatar(g, focus, focusMe ? "You" : calls.nameOf(focus), this.sx + this.sw / 2, ay, 22);
                    String why = focusMe
                        ? (calls.cameraOn() ? "Starting your camera" : "Your camera is off")
                        : (calls.seconds() < 6 && !calls.seen(focus) ? "Connecting video" + ".".repeat(1 + (int)(System.currentTimeMillis() / 500L % 3L)) : calls.away(focus) ? "Reconnecting..." : "Camera off");
                    this.centeredScaled(g, why, this.sx + this.sw / 2, ay + 28, 0.75F, 0xFFB8B8C2);
                }
            }

            boolean pair = everyone.size() == 2;
            if (focus != null && !pair) {
                UUID f = focus;
                this.hit(this.sx, areaTop, this.sx + this.sw, areaBottom - 50, () -> {
                    if (f.equals(calls.pinned())) {
                        calls.pin(null);
                        this.toast("Unpinned: following whoever talks");
                    } else {
                        calls.pin(f);
                        this.toast("Pinned " + (f.equals(me) ? "yourself" : calls.nameOf(f)));
                    }
                });
            }

            List<UUID> others = new ArrayList<>();

            for (UUID id : everyone) {
                if (!id.equals(focus)) {
                    others.add(id);
                }
            }

            if (pair && !others.isEmpty() && !this.volumePanel) {
                UUID id = others.get(0);
                boolean mine = id.equals(me);
                Images.LiveTexture small = mine ? Capture.selfView : calls.view(id);
                boolean wide = small.width > small.height && (mine ? calls.sharing() : calls.seen(id));
                int tw = wide ? (expanded ? 112 : 44) : (expanded ? 54 : 28);
                int th = wide ? tw * 9 / 16 : tw * 13 / 9;
                int x = this.sx + this.sw - tw - 5;
                int y = areaTop + 3;
                this.videoTile(g, id, mine ? "You" : people.get(id), x, y, tw, th, mine, false);
                this.hit(x - 2, y - 2, x + tw + 2, y + th + 2, () -> calls.pin(mine ? me : null));
            } else if (!others.isEmpty() && !this.volumePanel) {
                int gap = 3;
                int maxW = expanded ? 80 : 34;
                int tw = Math.max(12, Math.min(maxW, (this.sw - 8 - (others.size() - 1) * gap) / others.size()));
                int th = expanded ? tw * 3 / 4 : tw * 4 / 3;
                int total = others.size() * tw + (others.size() - 1) * gap;
                int tx = this.sx + (this.sw - total) / 2;
                int ty = areaBottom - th - 2;

                for (int i = 0; i < others.size(); i++) {
                    UUID id = others.get(i);
                    int x = tx + i * (tw + gap);
                    this.videoTile(g, id, id.equals(me) ? "You" : people.get(id), x, ty, tw, th, id.equals(me), id.equals(pinned));
                    this.hit(x, ty, x + tw, ty + th, () -> {
                        calls.pin(id);
                        this.toast("Pinned " + (id.equals(me) ? "yourself" : people.getOrDefault(id, "")));
                    });
                }
            }
        }

        g.fill(this.sx, top, this.sx + this.sw, top + 22, 1996488704);
        String title = grid ? calls.title() : (me.equals(focus) ? "You" : calls.nameOf(focus));
        String sub = grid ? people.size() + 1 + " people" : (calls.isGroup() ? calls.title() : "");
        sub = (sub.isEmpty() ? "" : sub + " · ") + this.callLine(calls);
        boolean pairCall = people.size() == 1;
        int buttonsW = pairCall ? 34 : 50;
        g.text("§l" + this.ellipsize(title == null ? "" : title, this.sw - 12 - buttonsW - (pinned != null && !grid ? 10 : 0)), this.sx + 6, top + 2, -1);
        if (pinned != null && !grid && !pairCall && pinned.equals(focus)) {
            int tw = Math.min(this.font().width("§l" + this.ellipsize(title == null ? "" : title, this.sw - 12 - buttonsW - 10)), this.sw - 12 - buttonsW - 10);
            Icons.draw(g, Icons.PIN, this.sx + 8 + tw, top + 2, 8.0F, 0xFF2F7CF6);
        }

        g.textScaled(this.ellipsize(sub, (int)((this.sw - 12 - buttonsW) / 0.75F)), this.sx + 6, top + 13, 0.75F, 0xFFDDDDDD);
        if (!people.isEmpty()) {
            boolean deaf = AudioIO.deafened;
            this.iconButton(
                g, deaf ? Icons.SPEAKER_OFF : Icons.SPEAKER, this.sx + this.sw - (pairCall ? 27 : 43), top + 11, 10, this.volumePanel ? BLUE : deaf ? RED : -1, () -> {
                    this.volumePanel = !this.volumePanel;
                    this.volumeScroll = 0;
                }
            );
        }

        if (people.size() > 1 || grid) {
            this.iconButton(g, grid ? Icons.SPEAKER_VIEW : Icons.GRID, this.sx + this.sw - 27, top + 11, 10, -1, () -> {
                calls.setGrid(!calls.grid());
                if (calls.grid()) {
                    calls.pin(null);
                }
            });
        }

        this.iconButton(g, expanded ? Icons.SHRINK : Icons.EXPAND, this.sx + this.sw - 11, top + 11, 10, -1, () -> this.callExpanded = !this.callExpanded);
    }

    private void videoTile(Gfx g, UUID id, String name, int x, int y, int w, int h, boolean me, boolean pinned) {
        CallManager calls = ThePhoneMod.calls;
        boolean talking = me ? AudioIO.transmitting && !AudioIO.muted : calls.level(id) > 0.05F;
        roundRect(g, x - 1, y - 1, w + 2, h + 2, 4, talking ? 0xFF34C759 : (pinned ? 0xFF2F7CF6 : 1442840575));
        Images.LiveTexture tex = me
            ? (calls.showingMe() && Capture.selfView.prepare() ? Capture.selfView : null)
            : (calls.seen(id) && calls.view(id).prepare() ? calls.view(id) : null);
        if (tex != null) {
            show(g, tex, x, y, w, h);
        } else {
            g.fill(x, y, x + w, y + h, 0xFF1C1C22);
            this.avatar(g, id, name == null ? "?" : name, x + w / 2, y + h / 2 - (h >= 30 ? 3 : 0), Math.max(4, Math.min(w, h) / 4));
        }

        if (h >= 24 && w >= 20) {
            float scale = w >= 60 ? 0.75F : 0.6F;
            int lh = Math.round(9.0F * scale / 0.6F * 0.75F) + 2;
            g.fill(x, y + h - lh, x + w, y + h, -2013265920);
            String label = name == null ? "" : name;
            g.textScaled(this.ellipsize(label, (int)((w - 4 - (pinned ? 7 : 0)) / scale)), x + 2, y + h - lh + 1, scale, -1);
            if (pinned) {
                Icons.draw(g, Icons.PIN, x + w - 7, y + h - lh + 1, 6.0F, 0xFF2F7CF6);
            }
        } else if (pinned) {
            Icons.draw(g, Icons.PIN, x + w - 7, y + 1, 6.0F, 0xFF2F7CF6);
        }

        if (me && AudioIO.muted) {
            circle(g, x + w - 5, y + 5, 4, RED);
            Icons.centered(g, Icons.MIC_OFF, x + w - 5, y + 5, 6.0F, -1);
        }
    }

    public void debugCallLayout(boolean grid, boolean expanded) {
        ThePhoneMod.calls.setGrid(grid);
        this.callExpanded = expanded;
    }

    void drawVolumePanel(Gfx g, Map<UUID, String> people, int bottom) {
        List<UUID> order = new ArrayList<>(people.keySet());
        order.sort(Comparator.comparing(idx -> people.get(idx).toLowerCase(Locale.ROOT)));
        int rowH = 24;
        int head = 16;
        int maxRows = Math.max(1, (bottom - (this.sy + 16) - head - 4) / rowH);
        int rows = Math.min(order.size(), maxRows);
        this.volumeScroll = Math.max(0, Math.min(this.volumeScroll, order.size() - rows));
        int foot = 34;
        int top = bottom - head - rows * rowH - 4 - foot;
        int x1 = this.sx + 3;
        int x2 = this.sx + this.sw - 3;
        roundRect(g, x1, top, x2 - x1, bottom - top, 6, 0xFF1C1C22);
        this.hit(x1, top, x2, bottom, () -> {});
        g.text("§lVolume", x1 + 6, top + 5, -1);
        if (order.size() > rows) {
            String more = "scroll for more";
            g.textScaled(more, x2 - 6 - this.font().width(more) * 0.7F, top + 6, 0.7F, 0xFF9A9AA4);
        }

        boolean share = Config.shareGameSound;
        String sl = !Google.soundsOffered ? "Sharing sound needs a newer relay" : (share ? "Sharing your game sound" : "Share game sound");
        int sy2 = bottom - foot;
        roundRect(g, x1 + 4, sy2, x2 - x1 - 8, 14, 6, share && Google.soundsOffered ? 0xFF248A3D : 0xFF3A3A42);
        this.centeredScaled(g, sl, (x1 + x2) / 2, sy2 + 4, Math.min(0.75F, (float)(x2 - x1 - 14) / Math.max(1, this.font().width(sl))), -1);
        this.hit(x1 + 4, sy2, x2 - 4, sy2 + 14, () -> {
            if (Google.soundsOffered) {
                Config.shareGameSound = !Config.shareGameSound;
                Config.save();
                this.toast(Config.shareGameSound ? "Everyone on the call hears your game's sounds" : "Stopped sharing your game's sounds");
            }
        });
        boolean deaf = AudioIO.deafened;
        String dl = deaf ? "Deafened - tap to hear" : "Deafen";
        int fy = bottom - 18;
        roundRect(g, x1 + 4, fy, x2 - x1 - 8, 14, 6, deaf ? 0xFFFF3B30 : 0xFF3A3A42);
        float tw = this.font().width(dl) * 0.75F;
        float tx = (x1 + x2) / 2.0F - (tw + 10.0F) / 2.0F;
        Icons.centered(g, deaf ? Icons.SPEAKER_OFF : Icons.SPEAKER, tx + 3.0F, fy + 7, 8.0F, -1);
        g.textScaled(dl, tx + 10.0F, fy + 4, 0.75F, -1);
        this.hit(x1 + 4, fy, x2 - 4, fy + 14, () -> {
            AudioIO.setDeafened(!AudioIO.deafened);
            this.toast(AudioIO.deafened ? "Deafened: you hear no one, mic off" : "You can hear everyone again");
        });
        int y = top + head;

        for (int i = this.volumeScroll; i < this.volumeScroll + rows; i++) {
            UUID id = order.get(i);
            float v = Config.playerVolume(id);
            this.avatar(g, id, people.get(id), x1 + 12, y + rowH / 2, 7);
            int textX = x1 + 23;
            String pct = Math.round(v * 100.0F) + "%";
            int pctW = Math.round(this.font().width(pct) * 0.75F);
            g.textScaled(this.ellipsize(people.get(id), (int)((x2 - textX - pctW - 10) / 0.75F)), textX, y + 2, 0.75F, -1);
            g.textScaled(pct, x2 - 6 - pctW, y + 2, 0.75F, v == 0.0F ? 0xFFFF3B30 : (Math.abs(v - 1.0F) < 0.01F ? 0xFF9A9AA4 : 0xFF2F7CF6));
            int barY = y + 15;
            int bx1 = textX + 10;
            int bx2 = x2 - 16;
            this.iconButton(g, Icons.MINUS, textX + 3, barY, 7, -1, () -> {
                Config.setPlayerVolume(id, Config.playerVolume(id) - 0.1F);
                Config.save();
            });
            this.iconButton(g, Icons.PLUS, x2 - 9, barY, 7, -1, () -> {
                Config.setPlayerVolume(id, Config.playerVolume(id) + 0.1F);
                Config.save();
            });
            g.fill(bx1, barY - 1, bx2, barY + 1, 0xFF2A2A32);
            int knob = bx1 + Math.round((bx2 - bx1) * v / 2.0F);
            g.fill(bx1, barY - 1, knob, barY + 1, v == 0.0F ? 0xFFFF3B30 : 0xFF2F7CF6);
            int mid = bx1 + (bx2 - bx1) / 2;
            g.fill(mid, barY - 3, mid + 1, barY + 3, -1996488705);
            circle(g, knob, barY, 3, -1);
            int fx1 = bx1;
            int fx2 = bx2;
            this.hit(bx1 - 2, barY - 5, bx2 + 3, barY + 6, () -> {
                float f = (float)((this.clickX - fx1) / (fx2 - fx1));
                float to = Math.max(0.0F, Math.min(1.0F, f)) * 2.0F;
                if (Math.abs(to - 1.0F) < 0.08F) {
                    to = 1.0F;
                }

                Config.setPlayerVolume(id, to);
                Config.save();
            });
            y += rowH;
        }
    }
}
