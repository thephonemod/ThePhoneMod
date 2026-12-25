package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.net.JoinServer;
import dev.thephonemod.net.Share;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

abstract class ShareScreens extends CameraScreens {
    private int shareTab;
    private UUID shareFriend;
    private UUID confirmJoin;
    private long confirmJoinUntil;

    public void debugShare(int tab, UUID friend) {
        this.shareTab = tab;
        this.go(PhoneUiBase.App.SHARE);
        if (friend != null) {
            this.shareFriend = friend;
            this.go(PhoneUiBase.App.SHARE_FRIEND);
        }
    }

    void drawShare(Gfx g) {
        int top = this.header(g, "Share", true);
        int tw = (this.sw - 12) / 2;
        String[] tabs = new String[]{"Friends", "My sharing"};

        for (int i = 0; i < 2; i++) {
            int tab = i;
            boolean on = this.shareTab == i;
            this.button(g, this.sx + 5 + i * (tw + 2), top + 4, tw, 13, tabs[i], on ? 0xFF2F7CF6 : 0xFF1C1C22, on ? -1 : 0xFF9A9AA4, () -> {
                this.shareTab = tab;
                this.scroll = 0;
            });
        }

        top += 21;
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = this.shareTab == 0 ? this.drawShareFriends(g, top - this.scroll) : this.drawMySharing(g, top - this.scroll);
        g.endScissor();
        int contentHeight = y + this.scroll - top + 4;
        this.scroll = Math.min(this.scroll, Math.max(0, contentHeight - (bottom - top)));
        int listTop = top;
        this.clipHits(firstHit, listTop, bottom);
    }

    private void note(Gfx g, String text, int y, int color) {
        for (String l : this.wrap(text, (int)((this.sw - 16) / 0.75F))) {
            this.centeredScaled(g, l, this.sx + this.sw / 2, y, 0.75F, color);
            y += 8;
        }
    }

    private static String coords(Share.Status s) {
        return Math.round(Math.floor(s.x)) + ", " + Math.round(Math.floor(s.y)) + ", " + Math.round(Math.floor(s.z));
    }

    private static String secondsAgo(long t) {
        long s = Math.max(0L, (System.currentTimeMillis() - t) / 1000L);
        if (s < 5L) {
            return "live";
        } else if (s < 60L) {
            return s + "s ago";
        } else {
            return s < 3600L ? s / 60L + "m ago" : s / 3600L + "h ago";
        }
    }

    private int drawShareFriends(Gfx g, int y) {
        List<Share.Status> list = Share.list();
        if (list.isEmpty()) {
            this.centered(g, "Nobody yet", this.sx + this.sw / 2, y + 16, 0xFF9A9AA4);
            this.note(g, "When a contact lets you see them on a server, their location, inventory and what they're doing show up here.", y + 32, 0xFF5E5E68);
            return y + 70;
        }

        int rowH = 34;

        for (Share.Status st : list) {
            boolean fresh = st.fresh();
            this.avatar(g, st.id, PhoneData.nick(st.id, st.name), this.sx + 14, y + 13, 9);
            if (fresh) {
                circle(g, this.sx + 20, y + 19, 3, 0xFF34C759);
            }

            String age = st.active ? secondsAgo(st.receivedAt) : "stopped";
            int ageW = Math.round(this.font().width(age) * 0.75F);
            this.fitText(g, PhoneData.nick(st.id, st.name), this.sx + 27, y + 3, this.sw - 36 - ageW, -1);
            g.textScaled(age, this.sx + this.sw - 6 - ageW, y + 4, 0.75F, fresh ? 0xFF34C759 : 0xFF9A9AA4);
            int textW = (int)((this.sw - 33) / 0.75F);
            if (st.active) {
                g.textScaled(this.ellipsize(st.activity, textW), this.sx + 27, y + 13, 0.75F, fresh ? 0xFFDADAE0 : 0xFF9A9AA4);
                g.textScaled(this.ellipsize(Share.pretty(st.dimension) + " · " + coords(st), textW), this.sx + 27, y + 21, 0.75F, 0xFF9A9AA4);
            } else {
                g.textScaled(this.ellipsize("Not sharing right now", textW), this.sx + 27, y + 13, 0.75F, 0xFF9A9AA4);
            }

            g.fill(this.sx + 27, y + rowH - 1, this.sx + this.sw, y + rowH, 0xFF2A2A32);
            UUID id = st.id;
            this.hit(this.sx, y, this.sx + this.sw, y + rowH, () -> {
                this.shareFriend = id;
                this.go(PhoneUiBase.App.SHARE_FRIEND);
            });
            if (fresh && JoinServer.check(st) == JoinServer.Can.YES) {
                y += rowH;
                y = this.joinButton(g, st, y + 1, 12) + 2;
                g.fill(this.sx + 27, y - 1, this.sx + this.sw, y, 0xFF2A2A32);
            } else {
                y += rowH;
            }
        }

        return y;
    }

    private int joinButton(Gfx g, Share.Status st, int y, int h) {
        boolean sure = st.id.equals(this.confirmJoin) && System.currentTimeMillis() < this.confirmJoinUntil;
        String label = sure ? "Leave and join?" : "Join " + PhoneData.nick(st.id, st.name);
        this.button(g, this.sx + 5, y, this.sw - 10, h, label, sure ? 0xFFD07A12 : 0xFF1F8F45, -1, () -> {
            if (sure || !this.inWorld()) {
                this.confirmJoin = null;
                JoinServer.join(st);
            } else {
                this.confirmJoin = st.id;
                this.confirmJoinUntil = System.currentTimeMillis() + 6000L;
            }
        });
        y += h + 2;
        String to = JoinServer.home(st.server) ? st.server + " (home network)" : st.server;
        this.fitScaled(g, to, this.sx + 7, y, this.sw - 14, 0.6F, sure ? 0xFFFFC98A : 0xFF8A8A92);
        return y + 7;
    }

    private boolean inWorld() {
        return net.minecraft.client.Minecraft.getInstance().level != null;
    }

    private int drawMySharing(Gfx g, int y) {
        String server = Share.currentServer();
        g.textScaled(server.startsWith("singleplayer: ") ? "THIS WORLD" : "THIS SERVER", this.sx + 6, y + 2, 0.75F, 0xFF9A9AA4);
        y += 10;
        if (server.isEmpty()) {
            this.fitText(g, "Not in a world", this.sx + 6, y, this.sw - 12, -1);
            this.note(
                g,
                "Join a server or open a world to share. You pick who can see you on each one, and it updates every 3 seconds while you play there.",
                y + 14,
                0xFF5E5E68
            );
            y += 52;
        } else {
            this.fitText(g, Share.label(server), this.sx + 6, y, this.sw - 12, -1);
            int n = Share.recipients(server).size();
            g.textScaled(
                n == 0 ? "Not sharing with anyone here" : "Sharing with " + n + " · every 3s", this.sx + 6, y + 10, 0.75F, n == 0 ? 0xFF9A9AA4 : 0xFF34C759
            );
            y += 20;
            List<PhoneData.Contact> mutual = ThePhoneMod.data.sortedContacts();
            if (mutual.isEmpty()) {
                this.note(g, "Add contacts first. Only people who've added you back can be trusted.", y + 4, 0xFF5E5E68);
                y += 30;
            }

            Set<UUID> trusted = Config.shareTrust(server);

            for (PhoneData.Contact c : mutual) {
                boolean on = trusted.contains(c.id);
                this.avatar(g, c.id, c.shown(), this.sx + 14, y + 10, 7);
                this.fitText(g, c.shown(), this.sx + 25, y + 6, this.sw - 60, -1);
                int bw = 26;
                int bx = this.sx + this.sw - bw - 5;
                roundRect(g, bx, y + 4, bw, 12, 6, on ? 0xFF34C759 : 0xFF3A3A40);
                circle(g, on ? bx + bw - 6 : bx + 6, y + 10, 4, -1);
                UUID id = c.id;
                String name = c.shown();
                this.hit(
                    this.sx,
                    y,
                    this.sx + this.sw,
                    y + 20,
                    () -> {
                        Share.setTrusted(server, id, !on);
                        this.toast(
                            !on
                                ? name + " can see you " + (server.startsWith("singleplayer: ") ? "in this world" : "on this server")
                                : name + " can't see you any more"
                        );
                    }
                );
                y += 20;
            }
        }

        List<String> others = new ArrayList<>(Config.sharingServers());
        others.remove(server);
        others.sort(null);
        if (!others.isEmpty()) {
            y += 6;
            g.textScaled("OTHER SERVERS AND WORLDS", this.sx + 6, y, 0.75F, 0xFF9A9AA4);
            y += 9;

            for (String other : others) {
                int n = Config.shareTrust(other).size();
                this.fitText(g, Share.label(other), this.sx + 6, y + 2, this.sw - 50, -1);
                g.textScaled(n + (n == 1 ? " person" : " people"), this.sx + 6, y + 11, 0.75F, 0xFF9A9AA4);
                this.button(g, this.sx + this.sw - 37, y + 3, 32, 13, "Stop", 0xFF3A3A40, 0xFFFF3B30, () -> {
                    Config.setShareTrust(other, Set.of());
                    Config.save();
                    this.toast("Stopped sharing " + Share.where(other));
                });
                y += 22;
            }
        }

        return y;
    }

    void drawShareFriend(Gfx g) {
        Share.Status st = this.shareFriend == null ? null : Share.friends.get(this.shareFriend);
        int top = this.header(g, st == null ? "Share" : PhoneData.nick(st.id, st.name), true);
        int bottom = this.sy + this.sh - 10;
        if (st == null) {
            this.note(g, "They're not sharing with you any more.", top + 20, 0xFF9A9AA4);
        } else {
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int firstHit = this.hits.size();
            int y = top + 5 - this.scroll;
            boolean fresh = st.fresh();
            String age = !st.active ? "Stopped sharing" : (fresh ? "Live · updates every 3s" : "Last update " + secondsAgo(st.receivedAt));
            g.textScaled(age, this.sx + 6, y, 0.75F, fresh ? 0xFF34C759 : 0xFFFFD60A);
            y += 9;
            if (st.active) {
                for (String l : this.wrap(st.activity, this.sw - 12)) {
                    g.text(l, this.sx + 6, y, -1);
                    y += 10;
                }

                y += 2;
                JoinServer.Can can = JoinServer.check(st);
                if (can == JoinServer.Can.YES) {
                    y = this.joinButton(g, st, y, 15) + 4;
                } else if (can == JoinServer.Can.HERE) {
                    roundRect(g, this.sx + 5, y, this.sw - 10, 12, 5, 0xFF183A24);
                    this.centeredScaled(g, "You're on this server too", this.sx + this.sw / 2, y + 3, Math.min(0.75F, (this.sw - 16.0F) / this.font().width("You're on this server too")), 0xFF7CF29A);
                    y += 16;
                }

                y = this.infoRow(g, y, st.server.startsWith("singleplayer: ") ? "World" : "Server", Share.label(st.server));
                y = this.infoRow(g, y, "World", Share.pretty(st.dimension));
                y = this.infoRow(g, y, "Biome", Share.pretty(st.biome));
                y = this.infoRow(g, y, "XYZ", coords(st));
                y = this.infoRow(g, y, "Facing", Share.pretty(st.facing));
                y = this.infoRow(g, y, "Health", fmt(st.health) + " / " + fmt(st.maxHealth));
                y = this.infoRow(g, y, "Food", st.food + " / 20");
                y = this.infoRow(g, y, "Armor", String.valueOf(st.armor));
                y = this.infoRow(g, y, "Level", String.valueOf(st.xpLevel));
                y = this.infoRow(g, y, "Holding", st.held.isEmpty() ? "Nothing" : st.held);
                y += 4;
                g.textScaled("INVENTORY", this.sx + 6, y, 0.75F, 0xFF9A9AA4);
                y += 9;
                int cell = Math.max(8, (this.sw - 10) / 9);
                int gx = this.sx + (this.sw - cell * 9) / 2;

                for (int row = 0; row < 3; row++) {
                    y = this.slotRow(g, st, gx, y, cell, 9 + row * 9, 9);
                }

                y += 2;
                y = this.slotRow(g, st, gx, y, cell, 0, 9);
                y += 4;
                g.textScaled("ARMOR & OFFHAND", this.sx + 6, y, 0.75F, 0xFF9A9AA4);
                y += 9;
                int[] gear = new int[]{39, 38, 37, 36, 40};

                for (int i = 0; i < gear.length; i++) {
                    this.slot(g, st, gx + i * cell, y, cell, gear[i]);
                }

                y += cell + 4;
            }

            g.endScissor();
            int contentHeight = y + this.scroll - top + 4;
            this.scroll = Math.min(this.scroll, Math.max(0, contentHeight - (bottom - top)));
            this.clipHits(firstHit, top, bottom);
        }
    }

    private static String fmt(float f) {
        return f == Math.floor(f) ? String.valueOf((int)f) : String.format(Locale.ROOT, "%.1f", f);
    }

    public void debugShareMine() {
        this.go(PhoneUiBase.App.SHARE);
        this.shareTab = 1;
    }
}
