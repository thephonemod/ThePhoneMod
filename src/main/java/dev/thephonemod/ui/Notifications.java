package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.compat.PhoneFonts;
import dev.thephonemod.net.Presence;
import dev.thephonemod.proto.ChatFilter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;

public final class Notifications {
    private static final int MAX_VISIBLE = 3;
    private static final long SHOW_MS = 5000L;
    private static final long SLIDE_MS = 220L;
    private static final long FADE_MS = 350L;
    private static final int W = 190;
    private static final int H = 32;
    private static final int GAP = 4;
    private final List<Notification> queue = new ArrayList<>();
    private final List<Missed> missed = new ArrayList<>();

    List<Missed> missed() {
        return this.missed;
    }

    void clearMissed() {
        this.missed.clear();
    }

    private void miss(Kind kind, String title, String body, String key) {
        if (key != null) {
            this.missed.removeIf(n -> key.equals(n.key));
        }

        this.missed.add(0, new Missed(kind, title, body == null ? "" : body, System.currentTimeMillis(), key));

        while (this.missed.size() > 20) {
            this.missed.remove(this.missed.size() - 1);
        }
    }

    public void post(Kind kind, String title, String body, String key) {
        if (Config.notifications && (!Compat.phoneOpen() || ThePhoneMod.ui().locked())) {
            this.miss(kind, title, body == null || Config.filterEntries().isEmpty() ? body : ChatFilter.maskAny(body, Config.filterEntries()), key);
        }

        if (Config.notifications && !Presence.dnd()) {
            if (key != null) {
                this.queue.removeIf(n -> key.equals(n.key));
            }

            if (body != null && !Config.filterEntries().isEmpty()) {
                body = ChatFilter.maskAny(body, Config.filterEntries());
            }

            this.queue.add(new Notification(kind, title, body, System.currentTimeMillis(), key));
        }
    }

    public int debugCount() {
        return this.queue.size();
    }

    public void render(Gfx g, int topOffset) {
        long now = System.currentTimeMillis();
        this.queue.removeIf(nx -> now - nx.created > nx.showMs() + 350L);
        if (!this.queue.isEmpty()) {
            Font font = PhoneFonts.get();
            int w = Math.min(190, g.width() - 12);
            int x = (g.width() - w) / 2;
            int y = 6 + topOffset;
            int shown = 0;

            for (int i = this.queue.size() - 1; i >= 0 && shown < 3; shown++) {
                Notification n = this.queue.get(i);
                long age = now - n.created;
                float slide = Math.min(1.0F, (float)age / 220.0F);
                slide = 1.0F - (1.0F - slide) * (1.0F - slide) * (1.0F - slide);
                float alpha = age > n.showMs() ? Math.max(0.0F, 1.0F - (float)(age - n.showMs()) / 350.0F) : 1.0F;
                if (!(alpha < 0.05F)) {
                    int by = Math.round(y - 40.0F * (1.0F - slide));
                    PhoneUi.roundRect(g, x, by, w, 32, 9, fade(-266593246, alpha));
                    PhoneUi.roundRect(g, x + 6, by + 6, 20, 20, 5, fade(n.kind.color, alpha));
                    Icons.centered(g, n.kind.icon, x + 16, by + 16, 12.0F, fade(-1, alpha));
                    int textX = x + 32;
                    int textW = w - 38;
                    String app = n.kind.app;
                    String when = age < 60000L ? "now" : age / 60000L + "m";
                    g.textScaled(app, textX, by + 4, 0.6F, fade(0xFF9A9AA4, alpha));
                    g.textScaled(when, x + w - 6 - font.width(when) * 0.6F, by + 4, 0.6F, fade(0xFF9A9AA4, alpha));
                    g.text(ellipsize(font, n.title, textW), textX, by + 11, fade(-1, alpha));
                    g.textScaled(ellipsize(font, n.body, (int)(textW / 0.75F)), textX, by + 22, 0.75F, fade(0xFFCCCCD4, alpha));
                    y += 36;
                }

                i--;
            }
        }
    }

    public boolean isEmpty() {
        return this.queue.isEmpty();
    }

    private static int fade(int argb, float alpha) {
        int a = Math.round((argb >>> 24 & 0xFF) * alpha);
        return Math.max(a, 5) << 24 | argb & 16777215;
    }

    private static String ellipsize(Font font, String s, int maxW) {
        if (font.width(s) <= maxW) {
            return s;
        }

        int w = maxW - font.width("...");
        StringBuilder b = new StringBuilder();

        for (int i = 0; i < s.length() && font.width(b.toString() + s.charAt(i)) <= w; i++) {
            b.append(s.charAt(i));
        }

        return b + "...";
    }

    public enum Kind {
        MESSAGE(Icons.MESSAGE, 0xFF34C759, "MESSAGES"),
        PHOTO(Icons.PHOTOS, 0xFFFF9F0A, "MESSAGES"),
        MISSED_CALL(Icons.PHONE, 0xFFFF3B30, "PHONE"),
        ONLINE(Icons.PERSON, 0xFF0A84FF, "CONTACTS"),
        REQUEST(Icons.PERSON, 0xFF5E5CE6, "CONTACTS"),
        ANNOUNCEMENT(Icons.MEGAPHONE, 0xFFFF9F0A, "ANNOUNCEMENT"),
        GAME(Icons.STACKER, 0xFFFF375F, "GAMES"),
        REWARD(Icons.COIN, 0xFFFFC300, "GOALS"),
        BLOG(Icons.BLOG, 0xFF5AC8FA, "BLOG"),
        MINE(Icons.PLAY, 0xFF00C2A8, "MINE"),
        SYSTEM(Icons.GEAR, 0xFF8E8E93, "THE PHONE MOD");

        final String[] icon;
        final int color;
        final String app;

        Kind(String[] icon, int color, String app) {
            this.icon = icon;
            this.color = color;
            this.app = app;
        }
    }

    record Missed(Kind kind, String title, String body, long at, String key) {
    }

    private record Notification(Kind kind, String title, String body, long created, String key) {
        long showMs() {
            return this.kind == Kind.ANNOUNCEMENT ? 9000L : 5000L;
        }
    }
}
