package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.live.Mitch;
import dev.thephonemod.net.Google;
import dev.thephonemod.stream.StreamChat;
import dev.thephonemod.stream.Twitch;
import dev.thephonemod.stream.YouTubeChat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

abstract class StreamScreens extends BlogScreens {
    static final int TWITCH_COLOR = 0xFF9146FF;
    static final int YOUTUBE_COLOR = 0xFFE5484D;
    static final int MITCH_PILL = 0xFF2FB67C;
    final PhoneUiBase.Field streamField = new PhoneUiBase.Field(500);
    final PhoneUiBase.Field twitchChannelField = new PhoneUiBase.Field(60);
    final PhoneUiBase.Field youtubeLinkField = new PhoneUiBase.Field(200);
    private int lastStreamVersion;
    static final String[] CORNERS = new String[]{"", "top left", "top right", "bottom right"};

    void drawStream(Gfx g) {
        int top = this.header(g, "Stream", true, 32);
        this.iconButton(g, Icons.GEAR, this.sx + this.sw - 10, this.sy + 22, 10, 0xFF2F7CF6, this::openStreamSetup);
        this.iconButton(g, Icons.PIN, this.sx + this.sw - 24, this.sy + 22, 9, Config.streamCorner == 0 ? 0xFF5E5E68 : -1, () -> {
            Config.streamCorner = (Config.streamCorner + 1) % 4;
            Config.save();
            this.toast(Config.streamCorner == 0 ? "Phone down: chat hidden" : "Phone down: chat in the " + CORNERS[Config.streamCorner] + " corner");
        });
        int cx = this.sx + 5;
        cx = this.sourcePill(g, cx, top + 2, "Twitch", Twitch.stream.state == Twitch.State.CONNECTED, Twitch.stream.state == Twitch.State.CONNECTING, 0xFF9146FF);
        cx = this.sourcePill(
            g,
            cx + 3,
            top + 2,
            "YouTube",
            YouTubeChat.connected(),
            YouTubeChat.state == YouTubeChat.State.FINDING || YouTubeChat.state == YouTubeChat.State.WAITING_FOR_STREAM,
            0xFFE5484D
        );
        this.sourcePill(g, cx + 3, top + 2, "Mitch", Mitch.streaming(), false, 0xFF2FB67C);
        int listTop = top + 15;
        int bottom = this.sy + this.sh - 28;
        List<StreamChat.Line> lines = StreamChat.lines();
        if (lines.isEmpty()) {
            for (String l : this.wrap(
                StreamChat.anyConnected()
                    ? "Waiting for chat..."
                    : "Connect your Twitch channel and YouTube stream to see their chat here, together. Your Mitch stream's chat shows here too while you're live.",
                (int)((this.sw - 20) / 0.75F)
            )) {
                this.centeredScaled(g, l, this.sx + this.sw / 2, listTop + 30, 0.75F, 0xFF9A9AA4);
                listTop += 8;
            }

            if (!StreamChat.anyConnected()) {
                this.button(g, this.sx + this.sw / 2 - 30, listTop + 44, 60, 14, "Set up", 0xFF2F7CF6, -1, () -> this.openStreamSetup());
            }
        } else {
            if (StreamChat.version != this.lastStreamVersion && this.scroll < 20) {
                this.scroll = 0;
            }

            this.lastStreamVersion = StreamChat.version;
            this.drawChatLines(g, lines, listTop, bottom);
        }

        int by = this.sy + this.sh - 24;
        StreamChat.Target t = StreamChat.target();
        int tw = 30;
        int fw = this.sw - 10 - tw - 4 - 18;
        this.field(g, this.streamField, this.sx + 5, by, fw, 14, "Chat");
        int tColor = t == StreamChat.Target.TWITCH
            ? 0xFF9146FF
            : (t == StreamChat.Target.YOUTUBE ? 0xFFE5484D : (t == StreamChat.Target.MITCH ? 0xFF2FB67C : 0xFF3A3A44));
        this.button(g, this.sx + 7 + fw, by, tw, 14, t.label, tColor, -1, StreamChat::nextTarget);
        boolean ready = !this.streamField.get().isBlank();
        this.roundButton(g, this.sx + this.sw - 12, by + 7, 7, Icons.SEND, ready ? 0xFF2F7CF6 : 0xFF2C2C33, ready ? -1 : 0xFF5E5E68, this::sendStream);
    }

    public boolean streamCornerShown() {
        return this.app == PhoneUiBase.App.STREAM
            && Config.streamCorner != 0
            && !Compat.phoneOpen()
            && !HandPhone.holdingOut()
            && Minecraft.getInstance().level != null;
    }

    void drawStreamCorner(Gfx g) {
        if (this.streamCornerShown()) {
            List<StreamChat.Line> lines = StreamChat.lines();
            int w = Math.min(170, g.width() / 3);
            int maxLines = 9;
            float s = 0.75F;
            int lineH = 8;
            long now = System.currentTimeMillis();
            List<String[]> rows = new ArrayList<>();

            for (int i = lines.size() - 1; i >= 0 && rows.size() < maxLines; i--) {
                StreamChat.Line l = lines.get(i);
                if (now - l.time() > 90000L) {
                    break;
                }

                List<String> rs = this.streamRows(l, (int)((w - 12) / s));

                for (int r = rs.size() - 1; r >= 0 && rows.size() < maxLines; r--) {
                    rows.add(
                        0,
                        new String[]{
                            rs.get(r),
                            String.valueOf(r == 0 && l.kind() != StreamChat.Kind.EVENT && !l.author().isEmpty() ? l.author().length() + 1 : 0),
                            String.valueOf(l.color()),
                            String.valueOf(l.time()),
                            l.source().name()
                        }
                    );
                }
            }

            int h = Math.max(1, rows.size()) * lineH + 14;
            boolean right = Config.streamCorner >= 2;
            boolean bottom = Config.streamCorner == 3;
            int x = right ? g.width() - w - 6 : 6;
            int y = bottom ? g.height() - h - 40 : 6;
            if (!right && ThePhoneMod.calls.state() != CallManager.State.NONE) {
                y += 20;
            }

            roundRect(g, x, y, w, h, 5, -2012213228);
            g.textScaled("§lStream chat", x + 5, y + 3, 0.6F, -855638017);
            String hint = "press " + ThePhoneMod.openKey.getTranslatedKeyMessage().getString();
            g.textScaled(hint, x + w - 5 - this.font().width(hint) * 0.55F, y + 3, 0.55F, -1711276033);
            if (rows.isEmpty()) {
                g.textScaled("Quiet for now...", x + 5, y + 12, s, -1711276033);
            } else {
                int ty = y + 12;

                for (String[] r : rows) {
                    long age = now - Long.parseLong(r[3]);
                    int alpha = age < 60000L ? 255 : Math.max(85, 255 - (int)((age - 60000L) * 170L / 30000L));

                    int tag = switch (StreamChat.Source.valueOf(r[4])) {
                        case TWITCH -> 0xFF9146FF;
                        case YOUTUBE -> 0xFFE5484D;
                        case MITCH -> 0xFF2FB67C;
                        default -> 0xFF3A3A44;
                    };
                    g.fill(x + 3, ty, x + 5, ty + lineH - 1, tag & 16777215 | alpha << 24);
                    int nameEnd = Integer.parseInt(r[1]);
                    String row = r[0];
                    if (nameEnd > 0 && nameEnd <= row.length()) {
                        String name = row.substring(0, nameEnd);
                        g.textScaled("§l" + name, x + 7, ty, s, Integer.parseInt(r[2]) & 16777215 | alpha << 24);
                        g.textScaled(row.substring(nameEnd), x + 7 + Math.round(this.font().width("§l" + name) * s), ty, s, 15132396 | alpha << 24);
                    } else {
                        g.textScaled(row, x + 7, ty, s, 15132396 | alpha << 24);
                    }

                    ty += lineH;
                }
            }
        }
    }

    void drawChatLines(Gfx g, List<StreamChat.Line> lines, int listTop, int bottom) {
        g.scissor(this.sx, listTop, this.sx + this.sw, bottom);
        int textW = this.sw - 12;
        float s = 0.7F;
        int lineH = 7;
        int y = bottom - 2 + this.scroll;
        int total = 0;

        for (int i = lines.size() - 1; i >= 0; i--) {
            StreamChat.Line l = lines.get(i);
            List<String> rows = this.streamRows(l, (int)((textW - 12) / s));
            int h = rows.size() * lineH + 3;
            y -= h;
            total += h;
            if (y + h >= listTop && y <= bottom) {
                int tagColor = switch (l.source()) {
                    case TWITCH -> 0xFF9146FF;
                    case YOUTUBE -> 0xFFE5484D;
                    case MITCH -> 0xFF2FB67C;
                    default -> 0xFF3A3A44;
                };
                g.fill(this.sx + 5, y + 1, this.sx + 8, y + h - 3, tagColor);
                int ty = y;

                for (int r = 0; r < rows.size(); r++) {
                    String row = rows.get(r);
                    if (r == 0 && l.kind() != StreamChat.Kind.EVENT && !l.author().isEmpty()) {
                        String name = l.author() + ":";
                        g.textScaled("§l" + name, this.sx + 11, ty, s, l.color());
                        g.textScaled(
                            row.substring(Math.min(row.length(), name.length())),
                            this.sx + 11 + Math.round(this.font().width("§l" + name) * s),
                            ty,
                            s,
                            0xFFE6E6EC
                        );
                    } else {
                        g.textScaled(row, this.sx + 11, ty, s, l.kind() == StreamChat.Kind.EVENT ? 0xFFB8B8C2 : 0xFFE6E6EC);
                    }

                    ty += lineH;
                }
            }
        }

        g.endScissor();
        this.scroll = Math.min(this.scroll, Math.max(0, total - (bottom - listTop) + 4));
    }

    private List<String> streamRows(StreamChat.Line l, int maxW) {
        String text = l.kind() != StreamChat.Kind.EVENT && !l.author().isEmpty() ? l.author() + ": " + l.text() : l.text();
        List<String> rows = this.wrap(text, maxW);
        return rows.isEmpty() ? List.of("") : rows;
    }

    private int sourcePill(Gfx g, int x, int y, String label, boolean on, boolean trying, int color) {
        int w = (int)(this.font().width(label) * 0.6F) + 14;
        roundRect(g, x, y, w, 10, 5, on ? color : 0xFF24242B);
        circle(g, x + 5, y + 5, 2, on ? -1 : (trying ? 0xFFFFD54F : 0xFF5E5E68));
        g.textScaled(label, x + 9, y + 3, 0.6F, on ? -1 : 0xFF9A9AA4);
        this.hit(x, y, x + w, y + 10, label.equals("Mitch") ? () -> this.go(PhoneUiBase.App.MITCH) : this::openStreamSetup);
        return x + w;
    }

    void sendStream() {
        String text = this.streamField.get().strip();
        if (!text.isEmpty()) {
            String why = StreamChat.send(text);
            if (why == null) {
                this.streamField.set("");
                this.scroll = 0;
            } else {
                this.toast(why);
            }
        }
    }

    void openStreamSetup() {
        this.twitchChannelField.set(Config.streamTwitch);
        this.youtubeLinkField.set(Config.streamYouTube);
        this.go(PhoneUiBase.App.STREAM_SETUP);
    }

    void drawStreamSetup(Gfx g) {
        int top = this.header(g, "Sources", true);
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 5 - this.scroll;
        int x = this.sx + 6;
        int w = this.sw - 12;
        g.textScaled("TWITCH CHANNEL", x, y, 0.6F, 0xFF9A9AA4);
        y += 6;
        boolean twitchOn = Twitch.stream.state != Twitch.State.OFF;
        this.field(g, this.twitchChannelField, x, y, w - 46, 14, "channel name");
        this.button(g, x + w - 44, y, 44, 14, twitchOn ? "Leave" : "Join", twitchOn ? 0xFF3A2328 : 0xFF9146FF, twitchOn ? 0xFFFF6961 : -1, () -> {
            if (Twitch.stream.state != Twitch.State.OFF) {
                Twitch.disconnect();
                StreamChat.note("Left Twitch chat");
            } else {
                Config.streamTwitch = this.twitchChannelField.get().strip();
                Config.save();
                Twitch.connect(Config.streamTwitch);
            }
        });
        y += 18;
        y = this.accountLink(g, x, y, w, "Twitch");
        y += 8;
        g.textScaled("YOUTUBE LIVE", x, y, 0.6F, 0xFF9A9AA4);
        y += 6;
        boolean ytOn = YouTubeChat.state != YouTubeChat.State.OFF;
        this.field(g, this.youtubeLinkField, x, y, w - 46, 14, Google.signedIn() ? "empty = my stream" : "live video link");
        this.button(g, x + w - 44, y, 44, 14, ytOn ? "Leave" : "Join", ytOn ? 0xFF3A2328 : 0xFFE5484D, ytOn ? 0xFFFF6961 : -1, () -> {
            if (YouTubeChat.state != YouTubeChat.State.OFF) {
                YouTubeChat.disconnect();
                StreamChat.note("Left YouTube chat");
            } else {
                Config.streamYouTube = this.youtubeLinkField.get().strip();
                Config.save();
                YouTubeChat.connect(Config.streamYouTube);
            }
        });
        y += 18;
        if (!YouTubeChat.title.isEmpty()) {
            g.textScaled(this.ellipsize("Live: " + YouTubeChat.title, (int)(w / 0.6F)), x, y - 2, 0.6F, 0xFFB8B8C2);
            y += 7;
        }

        y = this.accountLink(g, x, y, w, "Google");
        y += 8;
        g.textScaled("MITCH", x, y, 0.6F, 0xFF9A9AA4);
        y += 6;
        boolean mitchLive = Mitch.streaming();

        for (String l : this.wrap(
            mitchLive ? "You're live on Mitch: its chat shows here." : "While you're live on Mitch, its chat shows here too.", (int)((w - 46) / 0.6F)
        )) {
            g.textScaled(l, x, y + 1, 0.6F, mitchLive ? 0xFFCFCFD6 : 0xFF5E5E68);
            y += 7;
        }

        this.button(g, x + w - 44, y - 11, 44, 12, "Open Mitch", 0xFF2FB67C, -1, () -> this.go(PhoneUiBase.App.MITCH));
        y += 10;

        for (String l : this.wrap(
            "Chat comes straight from Twitch and YouTube, so it works with OBS or whatever you stream with. Reading Twitch needs no account; sending needs your account connected in Settings.",
            (int)(w / 0.6F)
        )) {
            g.textScaled(l, x, y, 0.6F, 0xFF5E5E68);
            y += 7;
        }

        y += 4;
        g.endScissor();
        int content = y + this.scroll - top;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
        int bt = top;
        this.clipHits(firstHit, bt, bottom);
    }

    public void debugStreamSetup() {
        this.openStreamSetup();
    }
}
