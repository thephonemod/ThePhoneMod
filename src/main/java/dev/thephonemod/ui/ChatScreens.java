package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.call.Ringtones;
import dev.thephonemod.chat.ChatVideos;
import dev.thephonemod.chat.CustomEmoji;
import dev.thephonemod.chat.Gifs;
import dev.thephonemod.chat.Rich;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.games.Battle;
import dev.thephonemod.media.Avatars;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.Photos;
import dev.thephonemod.media.Wallpaper;
import dev.thephonemod.net.BlockCast;
import dev.thephonemod.net.Directory;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;

abstract class ChatScreens extends CallScreens {
    final PhoneUiBase.Field chatField = new PhoneUiBase.Field(300);
    final PhoneUiBase.Field contactField = new PhoneUiBase.Field(32);
    final PhoneUiBase.Field nickField = new PhoneUiBase.Field(24);
    final PhoneUiBase.Field gifField = new PhoneUiBase.Field(60);
    final PhoneUiBase.Field emojiNameField = new PhoneUiBase.Field(20);
    PhoneData.Message replyTo;
    String replyToName = "";
    boolean emojiOpen;
    int emojiScroll;
    int emojiPanelY1;
    int emojiPanelY2;
    String emojiPhoto;
    int lastMouseX = -1;
    int lastMouseY = -1;
    boolean leftHeld;
    private UUID personId;
    ChatVideos.Player chatVideo;
    UUID chatVideoThread;
    private PhoneData.Message chatVideoMsg;
    final Map<Long, int[]> debugBubbles = new HashMap<>();
    int pinAt;
    static final List<String> REACTIONS = List.of(":heart:", ":thumbsup:", ":joy:", ":wow:", ":sad:", ":fire:");
    private String gifTyped = "";
    private String gifSearched = "";
    private long gifTypedAt;
    final PhoneUiBase.Field playerSearch = new PhoneUiBase.Field(16);
    private String playerSearchSent = "";
    private String playerTyped = "";
    private long playerTypedAt;
    private boolean menuFromContacts;
    private int menuX;
    private int menuY;

    public void onLookup(String query, PhoneData.Contact c) {
        if (query.equals(this.pendingLookup)) {
            this.pendingLookup = null;
            int mode = this.pendingCallMode;
            this.pendingCallMode = -1;
            if (c == null) {
                this.toast(query + " isn't on The Phone Mod");
            } else {
                if (mode == 0 || mode == 1) {
                    ThePhoneMod.calls.call(c, mode == 1);
                    if (ThePhoneMod.calls.state() != CallManager.State.NONE) {
                        this.go(PhoneUiBase.App.CALL);
                    }
                } else if (c.mutual()) {
                    this.toast(c.shown() + " is already a contact");
                } else if (c.state == 1) {
                    this.toast("Already waiting for " + c.shown());
                } else {
                    ThePhoneMod.addContact(c.id);
                    this.toast(c.state == 2 ? "You and " + c.shown() + " are now contacts" : "Request sent to " + c.shown());
                    this.contactField.set("");
                }
            }
        }
    }

    public void debugReplyTo(int fromEnd) {
        List<PhoneData.Message> t = ThePhoneMod.data.thread(this.chatPeer);
        PhoneData.Message m = t.get(t.size() - 1 - fromEnd);
        this.startReply(m, m.outgoing ? "yourself" : ThePhoneMod.data.nameOf(this.chatPeer));
    }

    public void debugType(String s) {
        this.chatField.set(s);
        this.focused = this.chatField;
    }

    public void debugSend() {
        this.sendChat();
    }

    public void debugEmojiPanel(boolean on) {
        this.emojiOpen = on;
        this.emojiScroll = 0;
    }

    public void debugInsertEmoji(String n) {
        this.insertEmoji(n);
    }

    public void debugEmojiAdd(String photo, String name) {
        this.emojiPhoto = photo;
        this.emojiNameField.set(name);
        this.go(PhoneUiBase.App.EMOJI_ADD);
    }

    public void debugUploadEmoji() {
        this.uploadEmoji();
    }

    public void debugBlogPhoto(String photo) {
        this.blogPhoto = photo;
    }

    public void debugNickname(String n) {
        this.nickField.set(n);
        this.saveNickname();
    }

    public void debugFocusChat(boolean on) {
        this.focused = on ? this.chatField : null;
    }

    public void debugNewGroup(String name, Collection<UUID> members) {
        this.go(PhoneUiBase.App.NEW_GROUP);
        this.groupNameField.set(name);
        this.groupPicks.addAll(members);
    }

    void sendChat() {
        String text = this.chatField.get().trim();
        if (!text.isEmpty() && this.chatPeer != null) {
            this.sendBody(text);
            this.chatField.set("");
            this.emojiOpen = false;
            this.scroll = 0;
            ThePhoneMod.playClick(1.4F);
        }
    }

    void sendBody(String text) {
        if (this.replyTo != null) {
            text = Rich.withReply(
                this.replyTo.id, this.replyToName, this.replyTo.text.isEmpty() && !this.replyTo.photo.isEmpty() ? "Photo" : this.replyTo.text, text
            );
        }

        this.replyTo = null;
        ThePhoneMod.sendText(this.chatPeer, text, null);
        this.scroll = 0;
    }

    void startReply(PhoneData.Message m, String name) {
        this.replyTo = m;
        this.replyToName = name;
        this.focused = this.chatField;
    }

    void insertEmoji(String name) {
        String tok = ":" + name + ": ";
        if (this.chatField.text.length() + tok.length() <= this.chatField.max) {
            this.chatField.text.append(tok);
            this.focused = this.chatField;
            if (!name.startsWith("c") || name.length() != 13) {
                Config.recentEmoji.remove(name);
                Config.recentEmoji.add(0, name);

                while (Config.recentEmoji.size() > 8) {
                    Config.recentEmoji.remove(Config.recentEmoji.size() - 1);
                }

                Config.save();
            }
        }
    }

    void addContact() {
        String q = this.contactField.get().trim();
        if (!q.isEmpty()) {
            this.pendingLookup = q;
            this.pendingCallMode = 2;
            ThePhoneMod.lookup(q);
        }
    }

    void createGroup() {
        String name = this.groupNameField.get().trim();
        if (name.isEmpty()) {
            this.toast("Name the group first");
            this.focused = this.groupNameField;
        } else if (this.groupPicks.isEmpty()) {
            this.toast("Pick at least one friend");
        } else {
            ThePhoneMod.createGroup(name, new ArrayList<>(this.groupPicks));
            this.toast("Created " + name);
            this.goBack();
        }
    }

    void renameGroup() {
        String name = this.groupNameField.get().trim();
        if (!name.isEmpty() && this.chatPeer != null) {
            ThePhoneMod.renameGroup(this.chatPeer, name);
            this.focused = null;
            this.toast("Renamed to " + name);
        }
    }

    void drawMessages(Gfx g) {
        int top = this.header(g, this.pendingShare != null ? "Send to..." : "Messages", true, this.pendingShare != null ? 0 : 34);
        if (this.pendingShare != null) {
            roundRect(g, this.sx + 4, top + 2, this.sw - 8, 14, 5, 0xFF1E2A3E);
            g.textScaled(this.ellipsize("Tap a chat to send: " + this.pendingShareLabel, (int)((this.sw - 24) / 0.6F)), this.sx + 8, top + 6.5F, 0.6F, -1);
            g.textScaled("×", this.sx + this.sw - 12, top + 5, 0.8F, 0xFF9A9AA4);
            this.hit(this.sx + this.sw - 16, top + 2, this.sx + this.sw - 4, top + 16, () -> {
                this.pendingShare = null;
                this.pendingSharePhoto = null;
                this.goBack();
            });
            top += 18;
        }

        if (this.pendingShare == null) {
            this.iconButton(g, Icons.GROUP, this.sx + this.sw - 25, this.sy + 22, 11, 0xFF2F7CF6, () -> this.go(PhoneUiBase.App.NEW_GROUP));
            this.iconButton(g, Icons.PLUS, this.sx + this.sw - 9, this.sy + 22, 10, 0xFF2F7CF6, () -> this.go(PhoneUiBase.App.CONTACTS));
        }

        List<UUID> order = ThePhoneMod.data.threadOrder();

        for (UUID gid : ThePhoneMod.data.groups.keySet()) {
            if (!order.contains(gid)) {
                order.add(gid);
            }
        }

        int bottom = this.sy + this.sh - 10;
        if (order.isEmpty()) {
            this.centered(g, "No messages yet", this.sx + this.sw / 2, top + 30, 0xFF9A9AA4);
            this.centeredScaled(g, "Tap + to text a friend,", this.sx + this.sw / 2, top + 44, 0.75F, 0xFF5E5E68);
            this.centeredScaled(g, "or the people icon for a group", this.sx + this.sw / 2, top + 52, 0.75F, 0xFF5E5E68);
        } else {
            int rowH = 26;
            this.scroll = Math.min(this.scroll, Math.max(0, order.size() * rowH - (bottom - top)));
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int y = top - this.scroll;

            for (UUID id : order) {
                if (y + rowH > top && y < bottom) {
                    List<PhoneData.Message> msgs = ThePhoneMod.data.threads.get(id);
                    PhoneData.Message last = msgs != null && !msgs.isEmpty() ? msgs.get(msgs.size() - 1) : null;
                    String name = ThePhoneMod.data.nameOf(id);
                    boolean group = ThePhoneMod.data.isGroup(id);
                    int unread = ThePhoneMod.data.unread.getOrDefault(id, 0);
                    this.threadAvatar(g, id, this.sx + 14, y + 13, 9);
                    this.fitText(g, (unread > 0 ? "§l" : "") + name, this.sx + 27, y + 4, this.sw - 60, -1);
                    String preview;
                    if (last == null) {
                        preview = group ? ThePhoneMod.data.groups.get(id).members.size() + " members - say hi!" : "";
                    } else {
                        String body = Rich.video(last.text) != null ? "Video" : (last.photo.isEmpty() ? Rich.preview(last.text) : "Photo");
                        String who = last.outgoing ? "You: " : (group && !last.fromName.isEmpty() ? PhoneData.nick(last.from, last.fromName) + ": " : "");
                        preview = who + body;
                    }

                    g.textScaled(this.ellipsize(preview, (int)((this.sw - 34) / 0.75F)), this.sx + 27, y + 15, 0.75F, unread > 0 ? 0xFFD0D0D8 : 0xFF9A9AA4);
                    if (last != null) {
                        String t = ago(last.time);
                        g.textScaled(t, this.sx + this.sw - 6 - this.font().width(t) * 0.75F, y + 5, 0.75F, 0xFF9A9AA4);
                    }

                    if (group && ThePhoneMod.data.groups.get(id).activeCall != 0L) {
                        Icons.centered(g, Icons.PHONE, this.sx + this.sw - 9, y + 17, 7.0F, 0xFF34C759);
                    } else if (Config.isMuted(id)) {
                        Icons.centered(g, Icons.SPEAKER_OFF, this.sx + this.sw - 9, y + 17, 7.0F, unread > 0 ? 0xFFD0D0D8 : 0xFF9A9AA4);
                    } else if (unread > 0) {
                        circle(g, this.sx + this.sw - 9, y + 17, 3, 0xFF2F7CF6);
                    }

                    g.fill(this.sx + 27, y + rowH - 1, this.sx + this.sw, y + rowH, 0xFF2A2A32);
                    if (y >= top) {
                        this.hit(this.sx, Math.max(y, top), this.sx + this.sw, Math.min(y + rowH, bottom), () -> this.openChat(id));
                        this.hitButton(this.sx, Math.max(y, top), this.sx + this.sw, Math.min(y + rowH, bottom), 1, () -> this.openMenu(id, false));
                    }
                }

                y += rowH;
            }

            g.endScissor();
        }
    }

    void drawChat(Gfx g) {
        if (this.chatPeer == null) {
            this.goBack();
        } else {
            if (this.chatVideo != null) {
                if (this.chatPeer.equals(this.chatVideoThread)) {
                    this.drawChatVideo(g);
                    return;
                }

                this.closeChatVideo();
            }

            PhoneData.Contact c = ThePhoneMod.data.contacts.get(this.chatPeer);
            PhoneData.Group grp = ThePhoneMod.data.groups.get(this.chatPeer);
            String name = ThePhoneMod.data.nameOf(this.chatPeer);
            int y = this.sy + 15;
            Icons.centered(g, Icons.BACK, this.sx + 7, y + 10, 9.0F, 0xFF2F7CF6);
            this.hit(this.sx, y, this.sx + 14, y + 20, this::goBack);
            this.threadAvatar(g, this.chatPeer, this.sx + 21, y + 10, 7);
            boolean announcements = PhoneData.ANNOUNCEMENTS.equals(this.chatPeer);
            int textW = this.sw - 32 - (announcements ? 4 : 30);
            this.fitText(g, name, this.sx + 31, y + 2, textW, -1);
            String status;
            boolean good;
            if (announcements) {
                status = "From the relay";
                good = false;
            } else if (grp != null) {
                int on = 0;

                for (UUID m : grp.members.keySet()) {
                    PhoneData.Contact mc = ThePhoneMod.data.contacts.get(m);
                    if (mc != null && mc.online) {
                        on++;
                    }
                }

                status = grp.members.size() + " members" + (on > 0 ? " · " + on + " on" : "");
                good = on > 0;
                this.hit(this.sx + 14, y, this.sx + this.sw - 32, y + 20, () -> this.go(PhoneUiBase.App.GROUP_INFO));
            } else {
                status = c != null && c.mutual() ? c.presenceText() : "@" + name;
                good = c != null && c.mutual() && c.online;
                UUID peer = this.chatPeer;
                this.hit(this.sx + 14, y, this.sx + this.sw - 32, y + 20, () -> this.openPerson(peer));
            }

            g.textScaled(this.ellipsize(status, (int)(textW / 0.75F)), this.sx + 31, y + 12, 0.75F, good ? 0xFF34C759 : 0xFF9A9AA4);
            if (!announcements) {
                if (grp != null) {
                    this.iconButton(g, Icons.PHONE, this.sx + this.sw - 23, y + 10, 10, 0xFF2F7CF6, () -> this.startGroupCall(grp, false));
                    this.iconButton(g, Icons.VIDEO, this.sx + this.sw - 9, y + 10, 10, 0xFF2F7CF6, () -> this.startGroupCall(grp, true));
                } else {
                    PhoneData.Contact who = ThePhoneMod.data.person(this.chatPeer);
                    this.iconButton(g, Icons.PHONE, this.sx + this.sw - 23, y + 10, 10, 0xFF2F7CF6, () -> this.startCall(who, false));
                    this.iconButton(g, Icons.VIDEO, this.sx + this.sw - 9, y + 10, 10, 0xFF2F7CF6, () -> this.startCall(who, true));
                }
            }

            g.fill(this.sx, y + 20, this.sx + this.sw, y + 21, 0xFF2A2A32);
            int top = y + 21;
            if (grp == null && !announcements && (c == null || !c.mutual())) {
                int state = c == null ? 0 : c.state;
                String msg = state == 2 ? name + " added you" : (state != 1 && state != -1 ? "Not in your contacts" : "Contact request sent");
                g.fill(this.sx, top, this.sx + this.sw, top + 16, 0xFF1C1C26);
                g.textScaled(this.ellipsize(msg, (int)((this.sw - 56) / 0.75F)), this.sx + 6, top + 5, 0.75F, 0xFFB4A9FF);
                if (state == 2 || state == 0) {
                    UUID who = this.chatPeer;
                    this.button(g, this.sx + this.sw - 46, top + 2, 42, 12, state == 2 ? "Add back" : "Add", 0xFF2F7CF6, -1, () -> {
                        ThePhoneMod.addContact(who);
                        this.toast(state == 2 ? "You're now contacts" : "Request sent");
                    });
                }

                top += 16;
            }

            if (grp != null && grp.activeCall != 0L && ThePhoneMod.calls.state() == CallManager.State.NONE) {
                roundRect(g, this.sx + 4, top + 3, this.sw - 8, 14, 7, 0xFF34C759);
                Icons.centered(g, grp.activeCallVideo ? Icons.VIDEO : Icons.PHONE, this.sx + 13, top + 10, 8.0F, -1);
                g.text("Call in progress", this.sx + 21, top + 6, -1);
                String join = "Join";
                g.text("§l" + join, this.sx + this.sw - 10 - this.font().width(join) - 1, top + 6, -1);
                this.hit(this.sx + 4, top + 3, this.sx + this.sw - 4, top + 17, () -> {
                    ThePhoneMod.calls.joinGroupCall(grp);
                    if (ThePhoneMod.calls.state() != CallManager.State.NONE) {
                        this.go(PhoneUiBase.App.CALL);
                    }
                });
                top += 20;
            }

            LinkedHashMap<Long, String> pinned = announcements ? new LinkedHashMap<>() : ThePhoneMod.data.pinsOf(this.chatPeer);
            if (!pinned.isEmpty()) {
                List<Long> ids = new ArrayList<>(pinned.keySet());
                int n = ids.size();
                int k = Math.floorMod(this.pinAt, n);
                long pid = ids.get(n - 1 - k);
                g.fill(this.sx, top, this.sx + this.sw, top + 14, 0xFF1C2230);
                g.fill(this.sx, top, this.sx + 2, top + 14, 0xFFFFD60A);
                String label = "Pinned" + (n > 1 ? " " + (k + 1) + "/" + n : "");
                g.textScaled(label, this.sx + 5, top + 1.5F, 0.55F, 0xFFFFD60A);
                String snip = pinned.get(pid);

                for (PhoneData.Message pm : ThePhoneMod.data.thread(this.chatPeer)) {
                    if (pm.id == pid) {
                        snip = !pm.photo.isEmpty() && Rich.rest(pm.text).isEmpty() ? "Photo" : Rich.preview(Rich.rest(pm.text));
                    }
                }

                g.textScaled(this.ellipsize(snip, (int)((this.sw - 10) / 0.65F)), this.sx + 5, top + 7, 0.65F, -1);
                this.hit(this.sx, top, this.sx + this.sw, top + 14, () -> this.pinAt++);
                g.fill(this.sx, top + 14, this.sx + this.sw, top + 15, 0xFF2A2A32);
                top += 15;
            }

            int inputH = 16;
            int inputY = this.sy + this.sh - 11 - inputH;
            if (this.replyTo != null && !ThePhoneMod.data.thread(this.chatPeer).contains(this.replyTo)) {
                this.replyTo = null;
            }

            int panelH = announcements ? 0 : (this.emojiOpen ? 78 : 0) + (this.replyTo != null ? 14 : 0);
            int bottom = inputY - 3 - panelH;
            int maxBubble = (int)(this.sw * 0.72F);
            List<PhoneData.Message> msgs = ThePhoneMod.data.thread(this.chatPeer);
            this.debugBubbles.clear();
            ThePhoneMod.data.unread.remove(this.chatPeer);
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int cursor = bottom - 2 + this.scroll;
            int lastOutgoing = -1;

            for (int i = msgs.size() - 1; i >= 0; i--) {
                if (msgs.get(i).outgoing) {
                    lastOutgoing = i;
                    break;
                }
            }

            int contentHeight = 0;

            for (int i = msgs.size() - 1; i >= 0; i--) {
                PhoneData.Message m = msgs.get(i);
                if (i == lastOutgoing) {
                    String s = switch (m.state) {
                        case 0 -> !ThePhoneMod.isWaiting(m)
                            ? "Sending..."
                            : (ThePhoneMod.relay.reconnecting ? "Waiting to reconnect..." : "Waiting for service...");
                        case 1 -> "Delivered";
                        case 2 -> grp != null ? "Delivered" : "Sent - they'll get it when they're on";
                        default -> "Not delivered";
                    };
                    cursor -= 8;
                    contentHeight += 8;
                    if (cursor < bottom) {
                        g.textScaled(s, this.sx + this.sw - 6 - this.font().width(s) * 0.75F, cursor + 1, 0.75F, m.state == 3 ? 0xFFFF3B30 : 0xFF9A9AA4);
                    }
                }

                boolean showSender = grp != null
                    && !m.outgoing
                    && !m.fromName.isEmpty()
                    && (i == 0 || msgs.get(i - 1).outgoing || !m.fromName.equals(msgs.get(i - 1).fromName));
                Images.LiveTexture tex = null;
                Rich.Reply reply = Rich.reply(m.text);
                String gifUrl = Rich.gif(m.text);
                String body = Rich.rest(m.text);
                if (!m.outgoing) {
                    body = clean(body);
                }

                Gifs.Anim anim = gifUrl != null ? Gifs.anim(gifUrl) : null;
                Rich.Video video = Rich.video(m.text);
                Rich.Shared shared = anim == null && video == null ? Rich.shared(m.text) : null;
                String link = anim == null && shared == null && video == null ? Rich.link(m.text) : null;
                List<List<RichText.Piece>> lines = List.of();
                boolean fwd = Rich.forwarded(m.text);
                int replyH = reply != null ? 21 : (fwd ? 9 : 0);
                Map<UUID, String> rx = ThePhoneMod.data.reactions.get(m.id);
                int rxH = rx != null && !rx.isEmpty() ? 12 : 0;
                int bh;
                int bw;
                if (video != null) {
                    bw = Math.max(40, maxBubble * 2 / 3);
                    bh = (bw - 4) * 256 / 144 + 4 + replyH;
                } else if (shared != null) {
                    bw = maxBubble;
                    bh = (shared.thumb().isEmpty() ? 0 : (bw - 4) * 9 / 16 + 2) + 24 + replyH;
                } else if (anim != null) {
                    bw = maxBubble;
                    bh = (anim.width > 0 ? Math.min(bw * 3 / 2, (bw - 4) * anim.height / anim.width + 4) : bw * 3 / 4) + replyH;
                } else if (!m.photo.isEmpty() && !ChatVideos.isVideoFile(m.photo)) {
                    tex = Photos.texture(m.photo, 160);
                    bw = maxBubble;
                    bh = (tex == null ? bw * 9 / 16 : Math.min(bw * 2, bw * tex.height / Math.max(1, tex.width))) + replyH;
                    if (!body.isEmpty()) {
                        lines = RichText.wrap(body, maxBubble - 10);
                        bh += lines.size() * 10 + 4;
                    }
                } else {
                    lines = RichText.wrap(body, maxBubble - 10);
                    int w = 0;

                    for (List<RichText.Piece> l : lines) {
                        w = Math.max(w, RichText.width(l));
                    }

                    if (reply != null) {
                        w = Math.max(w, Math.min(maxBubble - 10, 70));
                    }

                    if (fwd) {
                        w = Math.max(w, 40);
                    }

                    bw = w + 10;
                    bh = lines.size() * 10 + 5 + replyH;
                }

                cursor -= rxH;
                contentHeight += rxH;
                if (rxH > 0) {
                    this.drawReactions(g, m, rx, m.outgoing, this.sx, this.sx + this.sw, cursor + 1, top, bottom);
                }

                cursor -= bh;
                contentHeight += bh + 3;
                int bx = m.outgoing ? this.sx + this.sw - 5 - bw : this.sx + 5;
                if (cursor < bottom && cursor + bh > top) {
                    roundRect(g, bx, cursor, bw, bh, 6, m.outgoing ? 0xFF2F7CF6 : 0xFF2C2C33);
                    this.debugBubbles.put(m.id, new int[]{bx, Math.max(cursor, top), bx + bw, Math.min(cursor + bh, bottom)});
                    if (!announcements) {
                        PhoneData.Group g2 = grp;
                        this.hitButton(bx, Math.max(cursor, top), bx + bw, Math.min(cursor + bh, bottom), 1, () -> this.openMessageMenu(m, g2));
                    }

                    int ty = cursor + 3;
                    if (fwd) {
                        g.textScaled("§oForwarded", bx + 5, cursor + 2.5F, 0.6F, m.outgoing ? 0xFFD6E4FF : 0xFF9A9AA4);
                        ty += replyH;
                    }

                    if (reply != null) {
                        g.fill(bx + 4, cursor + 3, bx + bw - 4, cursor + 19, m.outgoing ? 1140850688 : 872415231);
                        g.fill(bx + 4, cursor + 3, bx + 5, cursor + 19, m.outgoing ? -1426063361 : 0xFF2F7CF6);
                        g.textScaled(this.ellipsize(reply.name(), (int)((bw - 14) / 0.7F)), bx + 7, cursor + 4.5F, 0.7F, m.outgoing ? 0xFFE0E8FF : 0xFF8AB4FF);
                        String snip = m.outgoing ? reply.snippet() : clean(reply.snippet());
                        g.textScaled(this.ellipsize(snip, (int)((bw - 14) / 0.7F)), bx + 7, cursor + 12, 0.7F, 0xFFD0D0D8);
                        long target = reply.id();
                        this.hitButton(bx + 4, Math.max(cursor + 3, top), bx + bw - 4, Math.min(cursor + 19, bottom), 0, () -> this.jumpTo(msgs, target));
                        ty += replyH;
                    }

                    if (video != null) {
                        this.drawVideoBubble(g, m, video, bx, cursor + replyH, bw, bh - replyH, top, bottom);
                    }

                    if (shared != null) {
                        int cy = cursor + 2 + replyH;
                        if (!shared.thumb().isEmpty()) {
                            int th = (bw - 4) * 9 / 16;
                            Images.LiveTexture t = BlockCast.thumb(shared.thumb());
                            if (t != null && t.prepare()) {
                                CallScreens.cover(g, t, bx + 2, cy, bw - 4, th);
                            } else {
                                g.fill(bx + 2, cy, bx + bw - 2, cy + th, 0xFF1E1E24);
                            }

                            circle(g, bx + bw / 2, cy + th / 2, 7, -872415232);
                            Icons.centered(
                                g, shared.kind() == 'v' ? Icons.PLAY : Icons.MUSIC, bx + bw / 2.0F + (shared.kind() == 'v' ? 1 : 0), cy + th / 2.0F, 8.0F, -1
                            );
                            cy += th + 2;
                        }

                        g.textScaled(shared.label().toUpperCase(Locale.ROOT), bx + 5, cy + 2, 0.55F, m.outgoing ? 0xFFD6E4FF : 0xFF9A9AA4);
                        String title = m.outgoing ? shared.title() : clean(shared.title());
                        g.textScaled(this.ellipsize(title, (int)((bw - 10) / 0.7F)), bx + 5, cy + 9, 0.7F, -1);
                        String sub = m.outgoing ? shared.subtitle() : clean(shared.subtitle());
                        g.textScaled(this.ellipsize(sub, (int)((bw - 10) / 0.55F)), bx + 5, cy + 17, 0.55F, m.outgoing ? 0xFFD6E4FF : 0xFF9A9AA4);
                        Rich.Shared open = shared;
                        this.hitButton(bx, Math.max(cursor + replyH, top), bx + bw, Math.min(cursor + bh, bottom), 0, () -> this.openShared(open));
                    }

                    if (link != null) {
                        String url = link;
                        this.hitButton(bx, Math.max(cursor + replyH, top), bx + bw, Math.min(cursor + bh, bottom), 0, () -> this.openLink(url));
                    }

                    if (anim != null) {
                        int gy = cursor + 2 + replyH;
                        int gh = bh - 4 - replyH;
                        if (anim.prepare()) {
                            g.image(anim.texture.id, bx + 2, gy, bw - 4, gh, 0, 0, anim.width, anim.height, anim.width, anim.height);
                        } else {
                            this.centeredScaled(g, anim.failed() ? "GIF unavailable" : "Loading GIF...", bx + bw / 2, gy + gh / 2 - 3, 0.75F, -1);
                        }

                        g.fill(bx + bw - 22, gy + gh - 9, bx + bw - 3, gy + gh - 1, -1728053248);
                        g.textScaled("GIF", bx + bw - 19, gy + gh - 7.5F, 0.75F, -1);
                    }

                    if (!m.photo.isEmpty() && video == null && !ChatVideos.isVideoFile(m.photo)) {
                        cursor += replyH;
                        int ih = bh - replyH - (body.isEmpty() ? 0 : lines.size() * 10 + 4);
                        if (tex != null) {
                            g.image(tex.id, bx + 2, cursor + 2, bw - 4, ih - 4, 0, 0, tex.width, tex.height, tex.width, tex.height);
                        } else {
                            this.centeredScaled(g, Photos.waiting(m.photo), bx + bw / 2, cursor + ih / 2 - 4, 0.8F, -1);
                        }

                        String photo = m.photo;
                        this.hitButton(bx, Math.max(cursor, top), bx + bw, Math.min(cursor + ih, bottom), 0, () -> {
                            this.viewing = photo;
                            this.go(PhoneUiBase.App.PHOTO);
                            this.photoFull = true;
                            this.closeFullReturns = true;
                        });
                        ty = cursor + ih;
                        cursor -= replyH;
                    }

                    for (List<RichText.Piece> l : lines) {
                        RichText.draw(g, l, bx + 5, ty, 1.0F, -1);
                        ty += 10;
                    }
                }

                if (showSender) {
                    int nameY = cursor - 8;
                    if (nameY < bottom && nameY + 8 > top) {
                        g.textScaled(
                            this.ellipsize(PhoneData.nick(m.from, m.fromName), (int)((this.sw - 20) / 0.75F)),
                            bx + 4,
                            nameY,
                            0.75F,
                            lighten(avatarColor(m.from))
                        );
                    }

                    cursor -= 8;
                    contentHeight += 8;
                }

                cursor -= 3;
                if (cursor < top - 400) {
                    break;
                }
            }

            this.scroll = Math.min(this.scroll, Math.max(0, contentHeight - (bottom - top) + 4));
            if (msgs.isEmpty()) {
                this.centered(g, grp != null ? "Say hi to the group!" : "Say hi!", this.sx + this.sw / 2, (top + bottom) / 2, 0xFF9A9AA4);
            }

            g.endScissor();
            if (announcements) {
                this.centeredScaled(g, "Only the relay can post here", this.sx + this.sw / 2, inputY + 5, 0.75F, 0xFF5E5E68);
            } else {
                int py = inputY - panelH;
                if (this.replyTo != null) {
                    g.fill(this.sx, py, this.sx + this.sw, py + 13, 0xFF1C1C26);
                    g.fill(this.sx, py, this.sx + 2, py + 13, 0xFF2F7CF6);
                    String what = !this.replyTo.photo.isEmpty() && this.replyTo.text.isEmpty() ? "Photo" : Rich.preview(Rich.rest(this.replyTo.text));
                    g.textScaled(
                        this.ellipsize("Replying to " + this.replyToName + ": " + what, (int)((this.sw - 22) / 0.75F)), this.sx + 5, py + 3.5F, 0.75F, 0xFFB4C8FF
                    );
                    g.textScaled("×", this.sx + this.sw - 9, py + 2, 1.0F, 0xFF9A9AA4);
                    this.hit(this.sx + this.sw - 13, py, this.sx + this.sw, py + 13, () -> this.replyTo = null);
                    py += 14;
                }

                if (this.emojiOpen) {
                    this.drawEmojiPanel(g, py, 76);
                }

                this.roundButton(g, this.sx + 11, inputY + inputH / 2, 7, Icons.PLUS, 0xFF3A3A42, -1, () -> {
                    this.attachMode = true;
                    this.go(PhoneUiBase.App.GALLERY);
                    Photos.refresh();
                });
                int ex = this.sx + 21;
                circle(g, ex + 7, inputY + inputH / 2, 7, this.emojiOpen ? 0xFF2F7CF6 : 0xFF3A3A42);
                Emoji.draw(g, "smile", ex + 3, inputY + inputH / 2 - 4, 1.0F);
                this.hit(ex, inputY, ex + 14, inputY + inputH, () -> {
                    this.emojiOpen = !this.emojiOpen;
                    this.emojiScroll = 0;
                });
                ex += 16;
                if (this.chatField.text.isEmpty() || this.focused != this.chatField) {
                    roundRect(g, ex, inputY + 2, 18, inputH - 4, 5, 0xFF3A3A42);
                    this.centeredScaled(g, "GIF", ex + 9, inputY + inputH / 2 - 3, 0.75F, -1);
                    this.hit(ex, inputY, ex + 18, inputY + inputH, () -> {
                        this.emojiOpen = false;
                        Gifs.results = List.of();
                        Gifs.status = Gifs.offered() ? "" : "GIFs aren't set up on this relay";
                        this.gifField.set("");
                        this.go(PhoneUiBase.App.GIFS);
                        this.focused = this.gifField;
                    });
                    ex += 20;
                }

                this.field(g, this.chatField, ex, inputY, this.sx + this.sw - 21 - ex, inputH, grp != null ? "Message " + grp.name : "Text message");
                this.roundButton(
                    g, this.sx + this.sw - 11, inputY + inputH / 2, 7, Icons.SEND, this.chatField.text.isEmpty() ? 0xFF3A3A42 : 0xFF2F7CF6, -1, this::sendChat
                );
            }
        }
    }

    private void drawVideoBubble(Gfx g, PhoneData.Message m, Rich.Video video, int bx, int y, int bw, int h, int top, int bottom) {
        int vx = bx + 2;
        int vy = y + 2;
        int vw = bw - 4;
        int vh = h - 4;
        g.fill(vx, vy, vx + vw, vy + vh, 0xFF101014);
        boolean have = ChatVideos.isVideoFile(m.photo);
        Images.LiveTexture t = have ? ChatVideos.thumb(m.photo) : null;
        if (t != null) {
            g.image(t.id, vx, vy, vw, vh, 0, 0, t.width, t.height, t.width, t.height);
        }

        if (have && !ChatVideos.thumbFailed(m.photo)) {
            circle(g, bx + bw / 2, vy + vh / 2, 9, -1442840576);
            Icons.centered(g, Icons.PLAY, bx + bw / 2.0F + 1.0F, vy + vh / 2.0F, 10.0F, -1);
        } else {
            this.centeredScaled(g, "Video unavailable", bx + bw / 2, vy + vh / 2 - 3, 0.6F, 0xFF9A9AA4);
        }

        String len = duration(Math.max(1, Math.round(video.seconds())));
        int lw = Math.round(this.font().width(len) * 0.6F) + 6;
        roundRect(g, vx + 3, vy + vh - 11, lw + 9, 8, 3, -1728053248);
        Icons.centered(g, Icons.VIDEO, vx + 8, vy + vh - 7, 5.0F, -1);
        g.textScaled(len, vx + 12, vy + vh - 9.5F, 0.6F, -1);
        if (have) {
            this.hitButton(bx, Math.max(y, top), bx + bw, Math.min(y + h, bottom), 0, () -> this.openChatVideo(m));
        }
    }

    void openChatVideo(PhoneData.Message m) {
        if (ChatVideos.isVideoFile(m.photo)) {
            this.focused = null;
            this.chatVideo = ChatVideos.play(m.photo);
            this.chatVideoThread = this.chatPeer;
            this.chatVideoMsg = m;
        }
    }

    void closeChatVideo() {
        this.chatVideo = null;
        this.chatVideoThread = null;
        this.chatVideoMsg = null;
        ChatVideos.stop();
    }

    @Override
    void goBack() {
        if (this.app == PhoneUiBase.App.CHAT && this.chatVideo != null) {
            this.closeChatVideo();
        } else {
            super.goBack();
        }
    }

    private void drawChatVideo(Gfx g) {
        PhoneData.Message m = this.chatVideoMsg;
        String who = m == null
            ? ""
            : (m.outgoing ? "You" : (m.from != null && !m.fromName.isEmpty() ? PhoneData.nick(m.from, m.fromName) : ThePhoneMod.data.nameOf(this.chatPeer)));
        int top = this.header(g, who.isEmpty() ? "Video" : who, true);
        ChatVideos.Player p = this.chatVideo;
        int bottom = this.sy + this.sh - 26;
        int areaH = bottom - top - 4;
        int vh = areaH;
        int vw = vh * 144 / 256;
        if (vw > this.sw - 8) {
            vw = this.sw - 8;
            vh = vw * 256 / 144;
        }

        int vx = this.sx + (this.sw - vw) / 2;
        int vy = top + 2;
        g.fill(this.sx, top, this.sx + this.sw, bottom, 0xFF000000);
        if (p.prepare(false)) {
            g.image(p.texture.id, vx, vy, vw, vh, 0, 0, 144, 256, 144, 256);
        } else {
            Images.LiveTexture t = ChatVideos.thumb(p.file);
            if (t != null) {
                g.image(t.id, vx, vy, vw, vh, 0, 0, t.width, t.height, t.width, t.height);
            }

            this.centeredScaled(g, p.failed ? "Couldn't play this video" : "Loading...", this.sx + this.sw / 2, vy + vh / 2, 0.7F, -1);
        }

        if (p.paused && p.frames != null) {
            circle(g, this.sx + this.sw / 2, vy + vh / 2, 10, -1728053248);
            Icons.centered(g, Icons.PLAY, this.sx + this.sw / 2 + 1, vy + vh / 2, 11.0F, -1);
        }

        this.hit(vx, vy, vx + vw, vy + vh, () -> p.paused = !p.paused);
        g.fill(vx, vy + vh - 1, vx + Math.round(vw * p.progress()), vy + vh, -855638017);
        if (p.frames != null) {
            String t = duration((int)(p.progress() * p.seconds())) + " / " + duration(Math.max(1, Math.round(p.seconds())));
            g.textScaled(t, vx + 3, vy + vh - 9, 0.6F, -570425345);
            if (p.sound != null) {
                Icons.centered(g, Icons.SPEAKER, vx + vw - 7, vy + vh - 6, 6.0F, -570425345);
            }
        }

        int half = (this.sw - 14) / 2;
        int by = this.sy + this.sh - 23;
        String file = p.file;
        this.button(g, this.sx + 5, by, half, 13, "Save as MP4", 0xFF2A2A32, -1, () -> this.saveChatVideo(file));
        PhoneData.Message fm = m;
        this.button(g, this.sx + 9 + half, by, half, 13, "Forward", 0xFF2F7CF6, -1, () -> {
            if (fm != null) {
                this.closeChatVideo();
                this.forward(fm);
            }
        });
    }

    void saveChatVideo(String file) {
        this.toast("Saving video...");
        ChatVideos.saveChatVideo(file, this::onVideoSaved, this::toast);
    }

    void onVideoSaved(Path f) {
        String name = f.getFileName().toString();
        this.toast("Saved " + name);
        this.openPopup(
            "Saved " + name,
            List.of(
                new PhoneUiBase.PopItem("Show in folder", -1, () -> ChatVideos.showInFolder(f)),
                new PhoneUiBase.PopItem("Open video", -1, () -> ChatVideos.open(f))
            )
        );
    }

    public void debugCloseChatVideo() {
        this.closeChatVideo();
    }

    public String debugChatVideo() {
        ChatVideos.Player p = this.chatVideo;
        return p == null
            ? null
            : (p.failed ? "failed" : (p.frames == null ? "loading" : p.frames.size() + " frames, sound " + (p.sound != null) + ", paused " + p.paused));
    }

    public int[] debugBubble(long id) {
        return this.debugBubbles.get(id);
    }

    public String debugMenu() {
        if (this.popup == null) {
            return null;
        }

        StringBuilder b = new StringBuilder(this.popupTitle + (this.popupReacts != null ? " [reactions]" : "") + ":");

        for (PhoneUiBase.PopItem p : this.popup) {
            b.append(' ').append(p.label()).append(',');
        }

        return b.toString();
    }

    public void debugMenuReact(String emoji) {
        if (this.popupReact != null) {
            this.popupReact.accept(emoji);
        }

        this.popup = null;
    }

    public void debugMenuChoose(String label) {
        List<PhoneUiBase.PopItem> items = this.popup;
        this.popup = null;
        if (items != null) {
            for (PhoneUiBase.PopItem p : items) {
                if (p.label().equals(label)) {
                    p.action().run();
                }
            }
        }
    }

    public void debugOpenChatWith(UUID peer) {
        this.openChat(peer);
    }

    void openMessageMenu(PhoneData.Message m, PhoneData.Group grp) {
        UUID thread = this.chatPeer;
        UUID author = m.outgoing ? null : (m.from != null ? m.from : this.chatPeer);
        String shownName = m.outgoing ? "yourself" : (grp != null ? PhoneData.nick(m.from, m.fromName) : ThePhoneMod.data.nameOf(author));
        List<PhoneUiBase.PopItem> items = new ArrayList<>();
        items.add(new PhoneUiBase.PopItem("Reply", -1, () -> this.startReply(m, shownName)));
        items.add(new PhoneUiBase.PopItem("Forward", -1, () -> this.forward(m)));
        boolean pinnedNow = ThePhoneMod.data.pinsOf(thread).containsKey(m.id);
        String quoted = !m.photo.isEmpty() && Rich.rest(m.text).isEmpty() ? "Photo" : m.text;
        items.add(new PhoneUiBase.PopItem(pinnedNow ? "Unpin" : "Pin", -1, () -> {
            ThePhoneMod.sendText(thread, Rich.pinText(m.id, !pinnedNow, Rich.rest(quoted)), null);
            this.toast(pinnedNow ? "Unpinned" : "Pinned for everyone in this chat");
        }));
        String words = Rich.preview(Rich.rest(m.text));
        boolean isVideo = Rich.video(m.text) != null;
        if (isVideo && ChatVideos.isVideoFile(m.photo)) {
            String file = m.photo;
            items.add(new PhoneUiBase.PopItem("Save as MP4", -1, () -> this.saveChatVideo(file)));
        }

        if (!words.isEmpty() && !isVideo) {
            items.add(new PhoneUiBase.PopItem("Copy text", -1, () -> {
                Minecraft.getInstance().keyboardHandler.setClipboard(words);
                this.toast("Copied");
            }));
        }

        if (!m.outgoing) {
            String who = m.from != null ? m.fromName : ThePhoneMod.data.realName(this.chatPeer);
            String txt = m.text.isEmpty() ? "(a photo)" : (isVideo ? "(a video)" : m.text);
            int kind = grp != null ? 2 : 1;
            long mid = m.id;
            items.add(new PhoneUiBase.PopItem("Report message", 0xFFFF3B30, () -> this.openReport(kind, mid, author, who, txt)));
        }

        this.openPopup(m.outgoing ? "Your message" : ThePhoneMod.data.nameOf(author), items);
        Map<UUID, String> rx = ThePhoneMod.data.reactions.get(m.id);
        this.popupMine = rx == null ? null : rx.get(Compat.myId());
        this.popupReacts = REACTIONS;
        this.popupReact = e -> this.react(thread, m, e);
    }

    void react(UUID thread, PhoneData.Message m, String emoji) {
        Map<UUID, String> rx = ThePhoneMod.data.reactions.get(m.id);
        String mine = rx == null ? null : rx.get(Compat.myId());
        ThePhoneMod.sendText(thread, Rich.reactionText(m.id, emoji.equals(mine) ? "" : emoji), null);
    }

    void forward(PhoneData.Message m) {
        this.pendingShare = Rich.forwardText(m.text);
        this.pendingSharePhoto = m.photo;
        String what = Rich.preview(Rich.rest(m.text));
        this.pendingShareLabel = Rich.video(m.text) != null ? "a video" : (what.isEmpty() ? "a photo" : "\"" + this.ellipsize(what, 90) + "\"");
        this.go(PhoneUiBase.App.MESSAGES);
    }

    private void drawReactions(Gfx g, PhoneData.Message m, Map<UUID, String> rx, boolean right, int left, int rightEdge, int y, int top, int bottom) {
        LinkedHashMap<String, Integer> counts = new LinkedHashMap<>();

        for (String e : rx.values()) {
            counts.merge(e, 1, Integer::sum);
        }

        String mine = rx.get(Compat.myId());
        int total = 0;

        for (Entry<String, Integer> e : counts.entrySet()) {
            total += 14 + (e.getValue() > 1 ? this.font().width(String.valueOf(e.getValue())) * 6 / 10 + 2 : 0) + 2;
        }

        int x = right ? rightEdge - 6 - total : left + 6;
        if (y + 10 >= top && y <= bottom) {
            UUID thread = this.chatPeer;

            for (Entry<String, Integer> e : counts.entrySet()) {
                int w = 14 + (e.getValue() > 1 ? this.font().width(String.valueOf(e.getValue())) * 6 / 10 + 2 : 0);
                boolean isMine = e.getKey().equals(mine);
                roundRect(g, x, y, w, 10, 5, isMine ? 0xFF2E4A80 : 0xFF2A2A32);
                String name = e.getKey().length() > 2 ? e.getKey().substring(1, e.getKey().length() - 1) : e.getKey();
                if (Emoji.ALL.containsKey(name)) {
                    Emoji.draw(g, name, x + 3, y + 1, 1.0F);
                } else {
                    g.textScaled("?", x + 4, y + 2, 0.6F, -1);
                }

                if (e.getValue() > 1) {
                    g.textScaled(String.valueOf(e.getValue()), x + 13, y + 2.5F, 0.6F, -1);
                }

                String emoji = e.getKey();
                this.hitButton(x, Math.max(y, top), x + w, Math.min(y + 10, bottom), 0, () -> this.react(thread, m, emoji));
                x += w + 2;
            }
        }
    }

    void jumpTo(List<PhoneData.Message> msgs, long id) {
        for (PhoneData.Message m : msgs) {
            if (m.id == id) {
                this.toast("Answering: " + this.ellipsize(Rich.preview(Rich.rest(m.text)).isEmpty() ? "Photo" : Rich.preview(Rich.rest(m.text)), 120));
                return;
            }
        }

        this.toast("That message isn't here any more");
    }

    void drawEmojiPanel(Gfx g, int y, int h) {
        g.fill(this.sx, y, this.sx + this.sw, y + h, 0xFF17171C);
        g.fill(this.sx, y, this.sx + this.sw, y + 1, 0xFF2A2A32);
        List<String> items = new ArrayList<>();
        List<String> heads = new ArrayList<>();
        int cell = 13;
        int cols = Math.max(1, (this.sw - 12) / cell);
        if (!Config.recentEmoji.isEmpty()) {
            section(items, heads, "Recent", Config.recentEmoji, cols);
        }

        List<String> mine = new ArrayList<>();

        for (String id : Config.myEmoji) {
            mine.add("c" + id);
        }

        mine.add("+");
        section(items, heads, "Yours (custom)", mine, cols);
        section(items, heads, "Emoji", new ArrayList<>(Emoji.ALL.keySet()), cols);
        int rows = items.size() / cols;
        int maxScroll = Math.max(0, rows * cell - (h - 4));
        this.emojiScroll = Math.max(0, Math.min(this.emojiScroll, maxScroll));
        g.scissor(this.sx, y + 1, this.sx + this.sw, y + h);

        for (int i = 0; i < items.size(); i++) {
            int r = i / cols;
            int c = i % cols;
            int cx = this.sx + 4 + c * cell;
            int cy = y + 3 + r * cell - this.emojiScroll;
            if (cy + cell >= y && cy <= y + h) {
                String it = items.get(i);
                if (!it.isEmpty()) {
                    if (it.startsWith("#")) {
                        g.textScaled(it.substring(1), cx, cy + 3, 0.7F, 0xFF9A9AA4);
                    } else if (it.equals("+")) {
                        roundRect(g, cx, cy, cell - 2, cell - 2, 3, 0xFF2A2A32);
                        this.centered(g, "+", cx + 6, cy + 1, -1);
                        this.hit(cx, Math.max(cy, y), cx + cell, Math.min(cy + cell, y + h), () -> {
                            this.emojiPickMode = true;
                            this.attachMode = false;
                            this.go(PhoneUiBase.App.GALLERY);
                            Photos.refresh();
                            this.toast("Pick a picture for your emoji");
                        });
                    } else {
                        if (this.lastMouseX >= cx && this.lastMouseX < cx + cell && this.lastMouseY >= cy && this.lastMouseY < cy + cell) {
                            g.fill(cx - 1, cy - 1, cx + cell - 1, cy + cell - 1, 872415231);
                        }

                        RichText.drawEmoji(g, it, cx + 1.5F, cy + 1.5F, 9.0F);
                        this.hit(cx, Math.max(cy, y), cx + cell, Math.min(cy + cell, y + h), () -> this.insertEmoji(it));
                    }
                }
            }
        }

        g.endScissor();
        if (maxScroll > 0) {
            int trackX = this.sx + this.sw - 4;
            int trackY = y + 3;
            int trackH = h - 6;
            g.fill(trackX, trackY, trackX + 2, trackY + trackH, 0xFF2A2A32);
            int thumbH = Math.max(8, trackH * (h - 4) / Math.max(1, rows * cell));
            int thumbY = trackY + (trackH - thumbH) * this.emojiScroll / maxScroll;
            g.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xFF8E8E93);
            int max = maxScroll;
            this.hit(
                trackX - 4,
                trackY,
                this.sx + this.sw,
                trackY + trackH,
                () -> this.emojiScroll = (int)Math.round(Math.max(0.0, Math.min(1.0, (this.clickY - trackY) / trackH)) * max)
            );
        }

        this.emojiPanelY1 = y;
        this.emojiPanelY2 = y + h;
    }

    private static void section(List<String> items, List<String> heads, String title, List<String> add, int cols) {
        items.add("#" + title);

        for (int i = 1; i < cols; i++) {
            items.add("");
        }

        items.addAll(add);

        while (items.size() % cols != 0) {
            items.add("");
        }

        heads.add(title);
    }

    void drawGifs(Gfx g) {
        int top = this.header(g, "GIFs", true);
        this.field(g, this.gifField, this.sx + 4, top + 4, this.sw - 8, 14, "Search KLIPY");
        String typed = this.gifField.get().trim();
        if (!typed.equals(this.gifTyped)) {
            this.gifTyped = typed;
            this.gifTypedAt = System.currentTimeMillis();
        } else if (this.gifTypedAt > 0L && System.currentTimeMillis() - this.gifTypedAt > 700L) {
            this.gifTypedAt = 0L;
            if (!typed.isEmpty() && !typed.equals(this.gifSearched)) {
                this.searchGifs();
            }
        }

        top += 22;
        int bottom = this.sy + this.sh - 20;
        List<Gifs.Result> res = Gifs.results;
        if (res.isEmpty()) {
            String st = Gifs.status.isEmpty() ? "Search for a GIF to send" : Gifs.status;
            int ty = top + 20;

            for (String l : this.wrap(st, (int)((this.sw - 16) / 0.8F))) {
                this.centeredScaled(g, l, this.sx + this.sw / 2, ty, 0.8F, 0xFF9A9AA4);
                ty += 9;
            }
        }

        int colW = (this.sw - 12) / 2;
        int[] colY = new int[]{top - this.scroll, top - this.scroll};
        int content = 0;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);

        for (Gifs.Result r : res) {
            int c = colY[0] <= colY[1] ? 0 : 1;
            int x = this.sx + 4 + c * (colW + 4);
            int y = colY[c];
            int h = Math.max(20, Math.min(colW * 2, colW * r.height() / Math.max(1, r.width())));
            colY[c] += h + 4;
            content = Math.max(content, colY[c] + this.scroll - top);
            if (y + h >= top && y <= bottom) {
                Gifs.Anim a = Gifs.anim(r.preview());
                g.fill(x, y, x + colW, y + h, 0xFF26262C);
                if (a.prepare()) {
                    g.image(a.texture.id, x, y, colW, h, 0, 0, a.width, a.height, a.width, a.height);
                } else if (a.failed()) {
                    this.centeredScaled(g, "?", x + colW / 2, y + h / 2 - 3, 0.75F, 0xFF5E5E68);
                }

                this.hit(x, Math.max(y, top), x + colW, Math.min(y + h, bottom), () -> {
                    if (this.chatPeer != null) {
                        this.sendBody(Rich.gifText(r.send()));
                        this.goBack();
                    }
                });
            }
        }

        g.endScissor();
        this.scroll = Math.max(0, Math.min(this.scroll, content - (bottom - top)));
        this.centeredScaled(g, "Powered by KLIPY", this.sx + this.sw / 2, bottom + 3, 0.7F, 0xFF5E5E68);
    }

    void searchGifs() {
        String q = this.gifField.get().trim();
        if (!q.isEmpty()) {
            this.gifSearched = q;
            this.scroll = 0;
            Gifs.search(q);
        }
    }

    void drawEmojiAdd(Gfx g) {
        int top = this.header(g, "New emoji", true);
        if (this.emojiPhoto != null) {
            Images.LiveTexture t = Photos.texture(this.emojiPhoto, 96);
            int s = 48;
            int x = this.sx + this.sw / 2 - s / 2;
            int y = top + 8;
            g.fill(x - 1, y - 1, x + s + 1, y + s + 1, 0xFF2A2A32);
            if (t != null) {
                cover(g, t, x, y, s, s);
            }

            this.centeredScaled(g, "Uses the middle square", this.sx + this.sw / 2, y + s + 5, 0.7F, 0xFF9A9AA4);
            this.field(g, this.emojiNameField, this.sx + 10, y + s + 16, this.sw - 20, 14, "Name (letters, numbers, _)");
            this.button(g, this.sx + 10, y + s + 36, this.sw - 20, 16, "Add emoji", 0xFF2F7CF6, -1, this::uploadEmoji);
            int ty = y + s + 60;

            for (String l : this.wrap(
                "The relay checks every emoji, and ones that aren't OK for everyone are blocked. Anyone who sees it in a message can see it.",
                (int)((this.sw - 16) / 0.7F)
            )) {
                this.centeredScaled(g, l, this.sx + this.sw / 2, ty, 0.7F, 0xFF5E5E68);
                ty += 8;
            }
        }
    }

    void uploadEmoji() {
        String n = this.emojiNameField.get().trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "");
        if (n.isEmpty()) {
            this.toast("Give it a name");
            this.focused = this.emojiNameField;
        } else {
            try {
                BufferedImage img = Images.read(Photos.resolve(this.emojiPhoto));
                String err = CustomEmoji.upload(n, img);
                if (err != null) {
                    this.toast(err);
                    return;
                }
            } catch (Exception e) {
                this.toast("Couldn't read that picture");
                return;
            }

            this.toast("Sending to the relay...");
            this.emojiNameField.set("");
            this.goBack();
            if (this.app == PhoneUiBase.App.GALLERY) {
                this.goBack();
            }
        }
    }

    public void debugOpenPlayers() {
        this.openPlayers();
    }

    public void debugPlayerSearch(String s) {
        this.playerSearch.set(s);
    }

    void openPlayers() {
        this.playerSearch.set("");
        this.playerSearchSent = this.playerTyped = "";
        this.scroll = 0;
        Directory.search("");
        this.go(PhoneUiBase.App.PLAYERS);
    }

    void drawPlayers(Gfx g) {
        int top = this.header(g, "All players", true);
        Directory.tick();
        this.field(g, this.playerSearch, this.sx + 5, top + 4, this.sw - 10, 14, "Search names");
        String typed = this.playerSearch.get().strip();
        if (!typed.equals(this.playerTyped)) {
            this.playerTyped = typed;
            this.playerTypedAt = System.currentTimeMillis();
        }

        if (!typed.equals(this.playerSearchSent) && System.currentTimeMillis() - this.playerTypedAt > 400L) {
            this.playerSearchSent = typed;
            this.scroll = 0;
            Directory.search(typed);
        }

        top += 22;
        int bottom = this.sy + this.sh - 10;
        List<Directory.Player> list = Directory.players;
        String note = !Directory.supported
            ? "This relay doesn't have a player list yet"
            : (Directory.loading && list.isEmpty() ? "Loading..." : (list.isEmpty() ? (typed.isEmpty() ? "Nobody else here yet" : "Nobody called that") : null));
        g.textScaled(Directory.matching + (typed.isEmpty() ? " players" : " found"), this.sx + 6, top, 0.6F, 0xFF9A9AA4);
        top += 8;
        if (note != null) {
            this.centeredScaled(g, note, this.sx + this.sw / 2, top + 20, 0.75F, 0xFF9A9AA4);
        } else {
            int rowH = 20;
            this.scroll = Math.min(this.scroll, Math.max(0, list.size() * rowH - (bottom - top)));
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int firstHit = this.hits.size();
            int y = top - this.scroll;

            for (Directory.Player p : list) {
                if (y + rowH > top && y < bottom) {
                    this.avatar(g, p.id(), p.name(), this.sx + 13, y + 10, 7);
                    PhoneData.Contact c = ThePhoneMod.data.contacts.get(p.id());
                    String tag = c == null ? "" : (c.mutual() ? "Contact" : (c.state == 2 ? "Added you" : "Requested"));
                    int tagW = tag.isEmpty() ? 0 : (int)(this.font().width(tag) * 0.6F) + 6;
                    this.fitText(g, p.name(), this.sx + 24, y + 6, this.sw - 34 - tagW, -1);
                    if (!tag.isEmpty()) {
                        g.textScaled(tag, this.sx + this.sw - 6 - tagW + 3, y + 7.5F, 0.6F, c.mutual() ? 0xFF34C759 : 0xFF9A9AA4);
                    }

                    UUID id = p.id();
                    String name = p.name();
                    this.hit(this.sx, Math.max(y, top), this.sx + this.sw, Math.min(y + rowH, bottom), () -> {
                        ThePhoneMod.data.remember(id, name);
                        this.openPerson(id);
                    });
                }

                y += rowH;
            }

            this.clipHits(firstHit, top, bottom);
            g.endScissor();
            if (list.size() * rowH - this.scroll < bottom - top + rowH * 5) {
                Directory.more();
            }
        }
    }

    void drawContacts(Gfx g) {
        boolean picking = this.photoToSend != null;
        int top = this.header(g, picking ? "Send photo to..." : "Contacts", true);
        if (!picking) {
            this.field(g, this.contactField, this.sx + 5, top + 4, this.sw - 40, 14, "Add by username");
            this.button(g, this.sx + this.sw - 33, top + 4, 28, 14, "Add", 0xFF2F7CF6, -1, this::addContact);
            top += 22;
            if (Directory.supported) {
                int n = Directory.registered;
                roundRect(g, this.sx + 5, top, this.sw - 10, 13, 5, 0xFF1C1C22);
                Icons.centered(g, Icons.PERSON, this.sx + 12, top + 6.5F, 7.0F, 0xFF2F7CF6);
                g.textScaled("Browse all players" + (n > 0 ? " (" + n + ")" : ""), this.sx + 19, top + 3.5F, 0.7F, -1);
                g.textScaled("›", this.sx + this.sw - 11, top + 3, 0.8F, 0xFF9A9AA4);
                this.hit(this.sx + 5, top, this.sx + this.sw - 5, top + 13, this::openPlayers);
                top += 16;
            }
        }

        int bottom = this.sy + this.sh - 10;
        List<PhoneData.Contact> requests = picking ? List.of() : ThePhoneMod.data.requests();
        List<PhoneData.Contact> mutual = ThePhoneMod.data.sortedContacts();
        List<PhoneData.Contact> waiting = picking ? List.of() : ThePhoneMod.data.pending();
        if (!requests.isEmpty() || !mutual.isEmpty() || !waiting.isEmpty() || !picking && !ThePhoneMod.data.blocked.isEmpty()) {
            int rowH = 26;
            int headH = 12;
            Map<UUID, String> blockedList = picking ? Map.of() : ThePhoneMod.data.blocked;
            long favCount = mutual.stream().filter(c -> Config.isFavorite(c.id)).count();
            int total = (requests.isEmpty() ? 0 : headH + requests.size() * rowH)
                + (mutual.isEmpty() ? 0 : headH + mutual.size() * rowH)
                + (favCount > 0L ? headH : 0)
                + (waiting.isEmpty() ? 0 : headH + waiting.size() * 20)
                + (blockedList.isEmpty() ? 0 : headH + blockedList.size() * 20);
            this.scroll = Math.min(this.scroll, Math.max(0, total - (bottom - top)));
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int firstHit = this.hits.size();
            int y = top - this.scroll;
            if (!requests.isEmpty()) {
                g.textScaled("REQUESTS (" + requests.size() + ")", this.sx + 6, y + 3, 0.75F, 0xFFB4A9FF);
                y += headH;

                for (PhoneData.Contact c : requests) {
                    this.avatar(g, c.id, c.shown(), this.sx + 14, y + 13, 9);
                    this.hit(this.sx, y, this.sx + 25, y + rowH, () -> this.openPerson(c.id));
                    int bw = 34;
                    int bx = this.sx + this.sw - bw - 5;
                    this.fitText(g, c.shown(), this.sx + 27, y + 4, bx - this.sx - 31, -1);
                    g.textScaled(this.ellipsize("added you", (int)((bx - this.sx - 31) / 0.75F)), this.sx + 27, y + 15, 0.75F, 0xFF9A9AA4);
                    this.button(g, bx, y + 6, bw, 14, "Add", 0xFF2F7CF6, -1, () -> {
                        ThePhoneMod.addContact(c.id);
                        this.toast("You and " + c.shown() + " are now contacts");
                    });
                    g.fill(this.sx + 27, y + rowH - 1, this.sx + this.sw, y + rowH, 0xFF2A2A32);
                    this.hit(this.sx, y, bx - 2, y + rowH, () -> this.openChat(c.id));
                    y += rowH;
                }
            }

            if (!mutual.isEmpty()) {
                if (favCount > 0L) {
                    g.textScaled("FAVORITES", this.sx + 6, y + 3, 0.75F, 0xFFFF6B8A);
                    y += headH;
                } else if (!requests.isEmpty() || !waiting.isEmpty()) {
                    g.textScaled("CONTACTS", this.sx + 6, y + 3, 0.75F, 0xFF9A9AA4);
                    y += headH;
                }

                boolean inFavs = favCount > 0L;

                for (PhoneData.Contact c : mutual) {
                    if (inFavs && !Config.isFavorite(c.id)) {
                        inFavs = false;
                        g.textScaled("CONTACTS", this.sx + 6, y + 3, 0.75F, 0xFF9A9AA4);
                        y += headH;
                    }

                    if (!picking) {
                        UUID cid = c.id;
                        this.hitButton(
                            this.sx,
                            y,
                            this.sx + this.sw,
                            y + rowH,
                            1,
                            () -> this.openPopup(
                                c.shown(),
                                List.of(
                                    new PhoneUiBase.PopItem(
                                        Config.isFavorite(cid) ? "Remove from favorites" : "Add to favorites",
                                        0xFFFF6B8A,
                                        () -> this.toast(Config.toggleFavorite(cid) ? "Added to favorites" : "Removed from favorites")
                                    )
                                )
                            )
                        );
                    }

                    this.avatar(g, c.id, c.shown(), this.sx + 14, y + 13, 9);
                    if (!picking) {
                        this.hit(this.sx, y, this.sx + 25, y + rowH, () -> this.openPerson(c.id));
                    }

                    if (c.online) {
                        circle(g, this.sx + 20, y + 19, 3, c.presenceColor());
                    }

                    int textW = this.sw - 27 - (picking ? 6 : 46);
                    this.fitText(g, c.shown(), this.sx + 27, y + 4, textW, -1);
                    String sub = c.presenceText();
                    g.textScaled(this.ellipsize(sub, (int)(textW / 0.75F)), this.sx + 27, y + 15, 0.75F, c.online ? c.presenceColor() : 0xFF9A9AA4);
                    if (!picking) {
                        int cy = y + rowH / 2;
                        int bx = this.sx + this.sw - 38;
                        Icons.centered(g, Icons.MESSAGE, bx, cy, 9.0F, 0xFF2F7CF6);
                        Icons.centered(g, Icons.PHONE, bx + 14, cy, 9.0F, 0xFF2F7CF6);
                        Icons.centered(g, Icons.VIDEO, bx + 28, cy, 9.0F, 0xFF2F7CF6);
                        this.hit(bx - 7, y, bx + 7, y + rowH, () -> this.openChat(c.id));
                        this.hit(bx + 7, y, bx + 21, y + rowH, () -> this.startCall(c, false));
                        this.hit(bx + 21, y, bx + 35, y + rowH, () -> this.startCall(c, true));
                    }

                    g.fill(this.sx + 27, y + rowH - 1, this.sx + this.sw, y + rowH, 0xFF2A2A32);
                    this.hit(this.sx, y, this.sx + this.sw - (picking ? 0 : 46), y + rowH, () -> {
                        if (picking) {
                            String p = this.photoToSend;
                            this.photoToSend = null;
                            ThePhoneMod.sendText(c.id, "", p);
                            this.back.clear();
                            this.back.push(PhoneUiBase.App.HOME);
                            this.app = PhoneUiBase.App.MESSAGES;
                            this.openChat(c.id);
                        } else {
                            this.openChat(c.id);
                        }
                    });
                    if (!picking) {
                        this.hitButton(this.sx, y, this.sx + this.sw, y + rowH, 1, () -> this.openMenu(c.id, true));
                    }

                    y += rowH;
                }
            }

            if (!waiting.isEmpty()) {
                g.textScaled("WAITING FOR THEM TO ADD YOU", this.sx + 6, y + 3, 0.75F, 0xFF9A9AA4);
                y += headH;

                for (PhoneData.Contact c : waiting) {
                    this.avatar(g, c.id, c.shown(), this.sx + 13, y + 10, 7);
                    this.fitText(g, c.shown(), this.sx + 25, y + 6, this.sw - 50, 0xFFB0B0B8);
                    this.iconButton(g, Icons.CLOSE, this.sx + this.sw - 12, y + 10, 8, 0xFF9A9AA4, () -> {
                        ThePhoneMod.removeContact(c.id);
                        this.toast("Cancelled request to " + c.shown());
                    });
                    y += 20;
                }
            }

            if (!blockedList.isEmpty()) {
                g.textScaled("BLOCKED", this.sx + 6, y + 3, 0.75F, 0xFFFF6961);
                y += headH;

                for (Entry<UUID, String> e : List.copyOf(blockedList.entrySet())) {
                    UUID id = e.getKey();
                    this.avatar(g, id, e.getValue(), this.sx + 13, y + 10, 7);
                    this.fitText(g, e.getValue(), this.sx + 25, y + 6, this.sw - 72, 0xFF8A8A92);
                    this.button(g, this.sx + this.sw - 46, y + 3, 41, 14, "Unblock", 0xFF3A3A42, -1, () -> {
                        ThePhoneMod.unblock(id);
                        this.toast("Unblocked " + e.getValue());
                    });
                    y += 20;
                }
            }

            g.endScissor();
            int listTop = top;
            this.clipHits(firstHit, listTop, bottom);
        } else {
            this.centered(g, "No contacts", this.sx + this.sw / 2, top + 20, 0xFF9A9AA4);
            int ty = top + 36;

            for (String l : this.wrap("Add friends by their Minecraft name. Once they add you back, they show up here.", (int)((this.sw - 16) / 0.75F))) {
                this.centeredScaled(g, l, this.sx + this.sw / 2, ty, 0.75F, 0xFF5E5E68);
                ty += 8;
            }
        }
    }

    void drawNewGroup(Gfx g) {
        int top = this.header(g, "New group", true);
        this.field(g, this.groupNameField, this.sx + 5, top + 4, this.sw - 10, 14, "Group name");
        g.textScaled("ADD FRIENDS (" + this.groupPicks.size() + " picked)", this.sx + 6, top + 23, 0.75F, 0xFF9A9AA4);
        int listTop = top + 32;
        int bottom = this.sy + this.sh - 32;
        List<PhoneData.Contact> list = ThePhoneMod.data.sortedContacts();
        if (list.isEmpty()) {
            for (String l : this.wrap("Add friends in Contacts first - they need The Phone Mod too.", this.sw - 16)) {
                this.centeredScaled(g, l, this.sx + this.sw / 2, listTop + 10, 0.75F, 0xFF5E5E68);
                listTop += 9;
            }
        } else {
            int rowH = 20;
            this.scroll = Math.min(this.scroll, Math.max(0, list.size() * rowH - (bottom - listTop)));
            g.scissor(this.sx, listTop, this.sx + this.sw, bottom);
            int y = listTop - this.scroll;

            for (PhoneData.Contact c : list) {
                if (y + rowH > listTop && y < bottom) {
                    boolean picked = this.groupPicks.contains(c.id);
                    this.avatar(g, c.id, c.shown(), this.sx + 13, y + 10, 7);
                    g.text(this.ellipsize(c.shown(), this.sw - 50), this.sx + 25, y + 6, -1);
                    int bx = this.sx + this.sw - 14;
                    if (picked) {
                        circle(g, bx, y + 10, 6, 0xFF2F7CF6);
                        Icons.centered(g, Icons.CHECK, bx, y + 10, 9.0F, -1);
                    } else {
                        circle(g, bx, y + 10, 6, 0xFF55555E);
                        circle(g, bx, y + 10, 5, 0xFF0F0F13);
                    }

                    this.hit(this.sx, Math.max(y, listTop), this.sx + this.sw, Math.min(y + rowH, bottom), () -> {
                        if (!this.groupPicks.remove(c.id) && this.groupPicks.size() < 15) {
                            this.groupPicks.add(c.id);
                        }
                    });
                }

                y += rowH;
            }

            g.endScissor();
        }

        boolean ready = !this.groupNameField.get().isBlank() && !this.groupPicks.isEmpty();
        this.button(
            g, this.sx + 5, this.sy + this.sh - 28, this.sw - 10, 16, "Create group", ready ? 0xFF2F7CF6 : 0xFF3A3A42, ready ? -1 : 0xFF9A9AA4, this::createGroup
        );
    }

    void drawGroupInfo(Gfx g) {
        PhoneData.Group grp = ThePhoneMod.data.groups.get(this.chatPeer);
        if (grp == null) {
            this.goBack();
        } else {
            int top = this.header(g, grp.name, true);
            int bottom = this.sy + this.sh - 10;
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int firstHit = this.hits.size();
            int y = top + 5 - this.scroll;
            this.field(g, this.groupNameField, this.sx + 5, y, this.sw - 26, 14, "Group name");
            boolean changed = !this.groupNameField.get().trim().equals(grp.name) && !this.groupNameField.get().isBlank();
            this.roundButton(g, this.sx + this.sw - 12, y + 7, 7, Icons.CHECK, changed ? 0xFF2F7CF6 : 0xFF3A3A42, changed ? -1 : 0xFF9A9AA4, this::renameGroup);
            y += 20;
            g.textScaled(grp.members.size() + " MEMBERS", this.sx + 6, y, 0.75F, 0xFF9A9AA4);
            y += 9;
            UUID me = Compat.myId();

            for (Entry<UUID, String> m : grp.members.entrySet()) {
                UUID id = m.getKey();
                PhoneData.Contact c = ThePhoneMod.data.contacts.get(id);
                String memberName = id.equals(me) ? m.getValue() : PhoneData.nick(id, m.getValue());
                this.avatar(g, id, memberName, this.sx + 13, y + 9, 7);
                if (c != null && c.online) {
                    circle(g, this.sx + 18, y + 14, 2, c.presenceColor());
                }

                String label = memberName + (id.equals(me) ? " (you)" : "") + (id.equals(grp.owner) ? " - owner" : "");
                g.text(this.ellipsize(label, this.sw - 30), this.sx + 25, y + 2, -1);
                String sub = id.equals(me) ? "" : (c == null ? "Not in your contacts" : c.presenceText());
                g.textScaled(
                    this.ellipsize(sub, (int)((this.sw - 30) / 0.75F)), this.sx + 25, y + 11, 0.75F, c != null && c.online ? c.presenceColor() : 0xFF9A9AA4
                );
                if (c != null && !id.equals(me)) {
                    this.hit(this.sx, y, this.sx + this.sw, y + 19, () -> this.openChat(id));
                }

                y += 20;
            }

            List<PhoneData.Contact> addable = new ArrayList<>();

            for (PhoneData.Contact c : ThePhoneMod.data.sortedContacts()) {
                if (!grp.members.containsKey(c.id)) {
                    addable.add(c);
                }
            }

            if (!addable.isEmpty() && grp.members.size() < 16) {
                y += 4;
                g.textScaled("ADD PEOPLE", this.sx + 6, y, 0.75F, 0xFF9A9AA4);
                y += 9;

                for (PhoneData.Contact c : addable) {
                    this.avatar(g, c.id, c.shown(), this.sx + 13, y + 8, 6);
                    g.text(this.ellipsize(c.shown(), this.sw - 50), this.sx + 24, y + 4, -1);
                    this.iconButton(g, Icons.PLUS, this.sx + this.sw - 12, y + 8, 9, 0xFF2F7CF6, () -> {
                        ThePhoneMod.addToGroup(grp.id, c.id);
                        this.toast("Added " + c.shown());
                    });
                    y += 17;
                }
            }

            y += 8;
            this.button(
                g,
                this.sx + 5,
                y,
                this.sw - 10,
                16,
                this.confirmLeave ? "Tap again to leave" : "Leave group",
                this.confirmLeave ? 0xFFFF3B30 : 0xFF3A2224,
                this.confirmLeave ? -1 : 0xFFFF3B30,
                () -> {
                    if (!this.confirmLeave) {
                        this.confirmLeave = true;
                    } else {
                        ThePhoneMod.leaveGroup(grp.id);
                        ThePhoneMod.data.groups.remove(grp.id);
                        ThePhoneMod.data.threads.remove(grp.id);
                        ThePhoneMod.data.unread.remove(grp.id);
                        ThePhoneMod.data.markDirty();
                        this.toast("Left " + grp.name);
                        this.goHome();
                        this.go(PhoneUiBase.App.MESSAGES);
                    }
                }
            );
            y += 20;
            g.endScissor();
            int contentHeight = y + this.scroll - top;
            this.scroll = Math.min(this.scroll, Math.max(0, contentHeight - (bottom - top)));
            this.clipHits(firstHit, top, bottom);
        }
    }

    private void openPerson(UUID id) {
        this.personId = id;
        String n = Config.nickname(id);
        this.nickField.set(n == null ? "" : n);
        this.go(PhoneUiBase.App.PERSON);
    }

    void saveNickname() {
        if (this.personId != null) {
            String n = this.nickField.get().strip();
            if (!Config.setNickname(this.personId, n)) {
                this.toast("Too many nicknames");
            } else {
                Config.save();
                this.focused = null;
                this.toast(n.isEmpty() ? "Nickname removed" : "Nickname saved");
            }
        }
    }

    void drawPerson(Gfx g) {
        if (this.personId == null) {
            this.goBack();
        } else {
            UUID id = this.personId;
            String name = ThePhoneMod.data.nameOf(id);
            PhoneData.Contact c = ThePhoneMod.data.contacts.get(id);
            boolean blocked = ThePhoneMod.data.blocked.containsKey(id);
            if (blocked) {
                name = ThePhoneMod.data.blocked.get(id);
            }

            int top = this.header(g, "", true);
            this.avatar(g, id, name, this.sx + this.sw / 2, top + 30, 22);
            this.centered(g, "§l" + this.ellipsize(name, this.sw - 12), this.sx + this.sw / 2, top + 58, -1);
            String status = blocked
                ? "Blocked"
                : (c == null ? "Not a contact" : (c.mutual() ? c.presenceText() : (c.state == 2 ? "Added you" : "Request sent")));
            String nick = blocked ? null : Config.nickname(id);
            if (nick != null) {
                status = "@" + ThePhoneMod.data.realName(id) + "  ·  " + status;
            }

            this.centeredScaled(
                g,
                this.ellipsize(status, (int)((this.sw - 12) / 0.75F)),
                this.sx + this.sw / 2,
                top + 70,
                0.75F,
                c != null && c.online && !blocked ? c.presenceColor() : 0xFF9A9AA4
            );
            int y = top + 84;
            int bw = this.sw - 16;
            int bx = this.sx + 8;
            if (!blocked && !PhoneData.ANNOUNCEMENTS.equals(id) && !id.equals(Compat.myId())) {
                this.field(g, this.nickField, bx, y, bw - 18, 14, "Nickname (only you see it)");
                String typed = this.nickField.get().strip();
                boolean changed = !typed.equals(nick == null ? "" : nick);
                this.roundButton(g, bx + bw - 7, y + 7, 7, Icons.CHECK, changed ? 0xFF2F7CF6 : 0xFF3A3A42, changed ? -1 : 0xFF9A9AA4, this::saveNickname);
                y += 20;
            }

            if (blocked) {
                for (String l : this.wrap("They can't add, text, call or invite you, and won't see you online.", (int)((this.sw - 16) / 0.75F))) {
                    this.centeredScaled(g, l, this.sx + this.sw / 2, y, 0.75F, 0xFF5E5E68);
                    y += 8;
                }

                this.button(g, bx, y + 6, bw, 16, "Unblock", 0xFF2F7CF6, -1, () -> {
                    ThePhoneMod.unblock(id);
                    this.toast("Unblocked");
                });
            } else {
                if (!PhoneData.ANNOUNCEMENTS.equals(id)) {
                    int third = (bw - 8) / 3;
                    PhoneData.Contact who = ThePhoneMod.data.person(id);
                    this.iconLabelButton(g, bx, y, third, 16, Icons.MESSAGE, "", 0xFF2F7CF6, () -> this.openChat(id));
                    this.iconLabelButton(g, bx + third + 4, y, third, 16, Icons.PHONE, "", 0xFF34C759, () -> this.startCall(who, false));
                    this.iconLabelButton(g, bx + 2 * (third + 4), y, third, 16, Icons.VIDEO, "", 0xFF34C759, () -> this.startCall(who, true));
                    y += 22;
                    if (c != null && c.mutual()) {
                        boolean fav = Config.isFavorite(id);
                        this.iconLabelButton(
                            g,
                            bx,
                            y,
                            bw,
                            16,
                            Icons.HEART,
                            fav ? "Favorite" : "Add to favorites",
                            fav ? 0xFFFF375F : 0xFF3A3A42,
                            () -> this.toast(Config.toggleFavorite(id) ? "Added to favorites" : "Removed from favorites")
                        );
                        y += 20;
                    }

                    String profileName = name;
                    this.iconLabelButton(g, bx, y, bw, 16, Icons.PERSON, "Public profile", 0xFF3A3A42, () -> this.openChannel(id, profileName));
                    y += 20;
                    String tone = Config.ringtoneFor.get(id);
                    this.button(
                        g, bx, y, bw, 16, "Ringtone: " + (tone == null ? "Default" : Ringtones.nameOf(tone)), 0xFF3A3A42, -1, () -> this.openRingtones(id)
                    );
                    y += 20;
                    if (c != null && c.mutual() && c.online) {
                        this.button(g, bx, y, bw, 16, "Stacker battle", 0xFFFF375F, -1, () -> {
                            Battle.create(List.of(id));
                            this.go(PhoneUiBase.App.STACKER_BATTLE);
                        });
                        y += 20;
                    }

                    if (c != null && c.state != 2) {
                        this.button(g, bx, y, bw, 16, c.mutual() ? "Remove contact" : "Cancel request", 0xFF3A3A42, -1, () -> {
                            ThePhoneMod.removeContact(id);
                            this.toast("Removed");
                        });
                    } else {
                        this.button(g, bx, y, bw, 16, c == null ? "Add contact" : "Add back", 0xFF3A3A42, -1, () -> {
                            ThePhoneMod.addContact(id);
                            this.toast("Request sent");
                        });
                    }

                    y += 20;
                    this.button(
                        g,
                        bx,
                        y,
                        bw,
                        16,
                        this.confirmBlock ? "Block " + this.ellipsize(name, bw - 50) + "?" : "Block",
                        this.confirmBlock ? 0xFFFF3B30 : 0xFF3A2328,
                        this.confirmBlock ? -1 : 0xFFFF6961,
                        () -> {
                            if (!this.confirmBlock) {
                                this.confirmBlock = true;
                            } else {
                                this.confirmBlock = false;
                                ThePhoneMod.block(id);
                                this.toast("Blocked");
                            }
                        }
                    );
                }
            }
        }
    }

    void drawProfile(Gfx g) {
        int top = this.header(g, "Profile & wallpaper", true);
        int y = top + 6;
        int bw = this.sw - 12;
        int bx = this.sx + 6;
        UUID me = Compat.myId();
        this.avatar(g, me, ThePhoneMod.relay.myName, this.sx + 26, y + 18, 18);
        g.text("§l" + this.ellipsize(ThePhoneMod.relay.myName.isEmpty() ? "You" : ThePhoneMod.relay.myName, this.sw - 56), this.sx + 50, y + 6, -1);
        g.textScaled(Avatars.hasCustom() ? "Your picture" : "Your Minecraft face", this.sx + 50, y + 18, 0.75F, 0xFF9A9AA4);
        y += 42;
        this.button(g, bx, y, bw, 14, "Picture from a file...", 0xFF2F7CF6, -1, () -> Wallpaper.pickFile("Pick a profile picture", img -> {
            try {
                Avatars.setMine(img);
                Wallpaper.toastLater("Profile picture updated");
            } catch (Exception e) {
                Wallpaper.toastLater("Couldn't use that picture");
            }
        }));
        y += 17;
        this.button(g, bx, y, bw, 14, "Picture from Photos", 0xFF3A3A42, -1, () -> {
            this.pickFor = "avatar";
            this.go(PhoneUiBase.App.GALLERY);
        });
        y += 17;
        if (Avatars.hasCustom()) {
            this.button(g, bx, y, bw, 14, "Use my Minecraft face", 0xFF3A3A42, -1, () -> {
                Avatars.clearMine();
                this.toast("Back to your Minecraft face");
            });
            y += 17;
        }

        g.fill(this.sx, y + 2, this.sx + this.sw, y + 3, 0xFF2A2A32);
        y += 8;
        g.textScaled("WALLPAPER", this.sx + 6, y, 0.75F, 0xFF9A9AA4);
        y += 9;
        this.button(g, bx, y, bw, 14, "Wallpaper from a file...", 0xFF2F7CF6, -1, () -> Wallpaper.pickFile("Pick a wallpaper", img -> {
            try {
                Wallpaper.set(img);
                Wallpaper.toastLater("Wallpaper set");
            } catch (Exception e) {
                Wallpaper.toastLater("Couldn't use that picture");
            }
        }));
        y += 17;
        this.button(g, bx, y, bw, 14, "Wallpaper from Photos", 0xFF3A3A42, -1, () -> {
            this.pickFor = "wallpaper";
            this.go(PhoneUiBase.App.GALLERY);
        });
        y += 17;
        if (Wallpaper.custom()) {
            this.button(g, bx, y, bw, 14, "Default wallpaper", 0xFF3A3A42, -1, () -> {
                Wallpaper.reset();
                this.toast("Default wallpaper");
            });
            y += 17;
        }

        g.fill(this.sx, y + 2, this.sx + this.sw, y + 3, 0xFF2A2A32);
        y += 6;
        this.toggle(g, y, "Minecraft faces", Config.headAvatars ? "On" : "Off", () -> {
            Config.headAvatars = !Config.headAvatars;
            Avatars.forgetAll();
            this.toast(Config.headAvatars ? "People without a picture show their Minecraft face" : "People without a picture show their initial");
        });
    }

    public void debugPerson(UUID id) {
        this.openPerson(id);
    }

    private void openMenu(UUID id, boolean fromContacts) {
        this.menuFor = id;
        this.menuFromContacts = fromContacts;
        this.menuX = (int)this.clickX;
        this.menuY = (int)this.clickY;
    }

    void drawMenu(Gfx g) {
        UUID id = this.menuFor;
        if (id != null) {
            boolean group = ThePhoneMod.data.isGroup(id);
            if (group && !ThePhoneMod.data.groups.containsKey(id)) {
                this.menuFor = null;
            } else {
                boolean announcements = PhoneData.ANNOUNCEMENTS.equals(id);
                boolean muted = Config.isMuted(id);
                String name = ThePhoneMod.data.nameOf(id);
                List<MenuItem> items = new ArrayList<>();
                if (!this.menuFromContacts) {
                    items.add(new MenuItem("Open chat", Icons.MESSAGE, -1, () -> this.openChat(id)));
                }

                if (group) {
                    items.add(new MenuItem("Group info", Icons.GROUP, -1, () -> {
                        this.chatPeer = id;
                        this.go(PhoneUiBase.App.GROUP_INFO);
                    }));
                } else if (!announcements) {
                    items.add(new MenuItem("View profile", Icons.PERSON, -1, () -> this.openPerson(id)));
                }

                if (this.menuFromContacts) {
                    items.add(new MenuItem("Message", Icons.MESSAGE, -1, () -> this.openChat(id)));
                }

                items.add(new MenuItem(muted ? "Unmute" : "Mute", muted ? Icons.SPEAKER : Icons.SPEAKER_OFF, -1, () -> {
                    if (!Config.setMuted(id, !muted)) {
                        this.toast("You've muted too many chats");
                    } else {
                        Config.save();
                        this.toast(muted ? "Unmuted " + name : "Muted " + name);
                    }
                }));
                if (this.menuFromContacts) {
                    PhoneData.Contact c = ThePhoneMod.data.contacts.get(id);
                    if (c != null) {
                        items.add(new MenuItem("Remove contact", Icons.MINUS, 0xFFFF3B30, () -> {
                            ThePhoneMod.removeContact(id);
                            this.toast("Removed " + c.shown());
                        }));
                    }
                }

                int rowH = 15;
                int w = 86;
                int h = 13 + items.size() * rowH + 3;
                int x = Math.max(this.sx + 2, Math.min(this.menuX, this.sx + this.sw - w - 2));
                int y = Math.max(this.sy + 14, Math.min(this.menuY, this.sy + this.sh - h - 10));
                this.hits.add(new PhoneUiBase.Hit(-10000, -10000, 10000, 10000, -1, () -> this.menuFor = null));
                roundRect(g, x - 1, y - 1, w + 2, h + 2, 7, -2013265920);
                roundRect(g, x, y, w, h, 6, -232644056);
                this.fitText(g, "§l" + name, x + 6, y + 3, w - 12, 0xFF9A9AA4);
                int iy = y + 13;

                for (MenuItem it : items) {
                    boolean hover = this.lastMouseX >= x
                        && this.lastMouseX < x + w
                        && this.lastMouseY >= iy
                        && this.lastMouseY < iy + rowH
                        && !HandPhone.handMode();
                    if (hover) {
                        roundRect(g, x + 2, iy, w - 4, rowH, 4, 0xFF34343C);
                    }

                    g.fill(x + 6, iy, x + w - 6, iy + 1, 587202559);
                    Icons.centered(g, it.icon(), x + 10, iy + rowH / 2.0F, 8.0F, it.color());
                    g.textScaled(it.label(), x + 18, iy + 4, 0.8F, it.color());
                    Runnable r = it.action();
                    this.hit(x, iy, x + w, iy + rowH, () -> {
                        this.menuFor = null;
                        r.run();
                    });
                    iy += rowH;
                }
            }
        }
    }

    public void debugMenu(UUID id, boolean fromContacts, int x, int y) {
        this.clickX = x;
        this.clickY = y;
        this.openMenu(id, fromContacts);
    }

    public void debugMenuClick(int index) {
        int n = 0;

        for (int i = this.hits.size() - 1; i >= 0 && this.hits.get(i).x1() > -10000; i--) {
            n++;
        }

        List<PhoneUiBase.Hit> items = this.hits.subList(this.hits.size() - n, this.hits.size());
        items.get(index).action().run();
    }

    private record MenuItem(String label, String[] icon, int color, Runnable action) {
    }

    private static final class ChatLimits {
        static final int TEXT = 300;
    }
}
