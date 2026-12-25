package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.compat.PhoneSounds;
import dev.thephonemod.games.Rewards;
import dev.thephonemod.music.Music;
import dev.thephonemod.tools.Alarms;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

abstract class LockScreens extends TubeScreens {
    static final String[] LOCK_WIDGETS = new String[]{"notifications", "music", "world", "place", "gear", "goals", "alarm"};
    static final String[] LOCK_WIDGET_NAMES = new String[]{"Missed alerts", "Music controls", "Day and night", "Where you are", "Gear about to break", "Daily goals", "Next alarm"};
    private static final int GLASS = 0x8C15151C;
    private boolean locked;
    private long lastUse;
    boolean resuming;
    private final Spring lift = new Spring(0.0F, 170.0F, 0.9F);
    private final Spring nudge = new Spring(0.0F, 320.0F, 0.4F);
    private long lockFrame;
    private boolean lockDown;
    private float lockPressX;
    private float lockPressY;
    private long lockPressAt;
    private long gearAt;
    private final List<String[]> gear = new ArrayList<>();

    abstract float[] finger();

    abstract void drawWallpaper(Gfx g, boolean shade);

    abstract Notifications alerts();

    static boolean lockOn() {
        return Config.flag("lock.on", true);
    }

    static boolean widget(String key) {
        return Config.flag("lock.w." + key, true);
    }

    boolean locked() {
        return this.locked;
    }

    void lockOnOpen() {
        Rewards.usedToday();
        long now = System.currentTimeMillis();
        boolean busy = ThePhoneMod.calls.state() != CallManager.State.NONE || Alarms.ringing() != null || !Config.welcomeSeen;
        if (this.resuming) {
            this.resuming = false;
        } else if (busy) {
            this.locked = false;
        } else if (lockOn() && !this.locked && now - this.lastUse >= Config.num("lock.after", 60) * 1000L) {
            this.lockNow();
        }

        if (!this.locked) {
            this.alerts().clearMissed();
        }
    }

    void lockNow() {
        this.locked = true;
        this.lift.snap(0.0F);
        this.lockDown = false;
        this.gearAt = 0L;
        this.focused = null;
    }

    void lockOnClose() {
        this.lockDown = false;
        if (!this.locked) {
            this.lastUse = System.currentTimeMillis();
        }
    }

    void skipLock() {
        this.locked = false;
        this.lift.snap(1.0F);
        this.lastUse = System.currentTimeMillis();
    }

    void unlock() {
        if (this.locked) {
            this.locked = false;
            this.lockDown = false;
            this.lift.to(1.0F);
            this.lastUse = System.currentTimeMillis();
            this.alerts().clearMissed();
            PhoneSounds.play(PhoneSounds.Kind.UNLOCK);
            Rewards.count("unlocks");
        }
    }

    private void unlockTo(Runnable then) {
        this.unlock();
        then.run();
    }

    boolean lockCovers() {
        return this.locked && this.lift.value() <= 0.0F;
    }

    boolean lockShowing() {
        return this.locked || this.lift.target() == 1.0F && this.lift.value() < 0.99F;
    }

    void lockPress(double x, double y) {
        this.lockDown = true;
        this.lockPressX = (float)x;
        this.lockPressY = (float)y;
        this.lockPressAt = System.currentTimeMillis();
    }

    boolean lockRelease() {
        if (!this.lockDown) {
            return true;
        }

        this.lockDown = false;
        float up = this.lift.value() * this.sh;
        long took = Math.max(1L, System.currentTimeMillis() - this.lockPressAt);
        if (up > this.sh * 0.22F || up > 10.0F && up / took > 0.12F) {
            this.unlock();
            return true;
        }

        this.lift.to(0.0F);
        return up > 4.0F;
    }

    boolean lockKey(int key) {
        if (key == 44 || key == 40 || key == 88 || key == 82) {
            this.unlock();
            return true;
        } else {
            return false;
        }
    }

    void lockTap() {
        this.nudge.impulse(9.0F);
        this.lift.impulse(0.45F);
    }

    void drawLock(Gfx g) {
        long now = System.nanoTime();
        float dt = this.lockFrame == 0L ? 0.016F : Math.min(0.1F, (now - this.lockFrame) / 1.0E9F);
        this.lockFrame = now;
        if (this.locked && ThePhoneMod.calls.state() != CallManager.State.NONE) {
            this.skipLock();
        }

        if (this.lockDown) {
            float[] p = this.finger();
            if (p != null) {
                float up = Math.max(0.0F, this.lockPressY - p[1]);
                this.lift.snap(up / this.sh);
            }
        } else {
            this.lift.update(dt);
        }

        this.nudge.update(dt);
        if (!this.lockShowing()) {
            return;
        }

        float up = Math.max(0.0F, this.lift.value()) * this.sh;
        this.hits.clear();
        g.scissor(this.sx, this.sy, this.sx + this.sw, Math.max(this.sy, this.sy + this.sh - Math.round(up)));
        g.push(0.0F, -up, 1.0F);
        this.drawWallpaper(g, false);
        g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, 0x38000000);
        this.hit(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, this::lockTap);
        int cx = this.sx + this.sw / 2;
        this.centeredScaled(g, LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.ENGLISH)), cx, this.sy + 17, 0.8F, 0xE6FFFFFF);
        this.centeredScaled(g, clock(), cx, this.sy + 26, 3.0F, -1);
        int bottom = this.sy + this.sh - 34;
        int y = this.sy + 54;
        if (widget("world")) {
            y = this.worldCard(g, y);
        }

        if (widget("place")) {
            y = this.placeCard(g, y, bottom);
        }

        if (widget("music")) {
            y = this.musicCard(g, y, bottom);
        }

        if (widget("gear")) {
            y = this.gearCard(g, y, bottom);
        }

        if (widget("alarm") && y + 14 <= bottom) {
            String next = Alarms.nextText();
            if (next != null) {
                roundRect(g, this.sx + 5, y, this.sw - 10, 12, 5, GLASS);
                Icons.draw(g, Icons.CLOCK, this.sx + 8, y + 2, 8.0F, 0xFFFFA030);
                this.fitText(g, next, this.sx + 19, y + 2, this.sw - 28, -1);
                y += 15;
            }
        }

        if (widget("notifications")) {
            y = this.missedCards(g, y, bottom);
        }

        if (widget("goals") && y + 20 <= bottom) {
            y = this.goalsCard(g, y);
        }

        this.lockFooter(g, cx);
        g.pop();
        g.endScissor();
        if (!this.locked) {
            this.hits.clear();
        }
    }

    private void lockFooter(Gfx g, int cx) {
        int by = this.sy + this.sh - 21;
        int left = this.sx + 15;
        int right = this.sx + this.sw - 15;
        circle(g, left, by, 9, GLASS);
        Icons.centered(g, Icons.MESSAGE, left, by, 10.0F, -1);
        this.hit(left - 10, by - 10, left + 10, by + 10, () -> this.unlockTo(() -> this.go(PhoneUiBase.App.MESSAGES)));
        circle(g, right, by, 9, GLASS);
        Icons.centered(g, Icons.CAMERA, right, by, 10.0F, -1);
        this.hit(right - 10, by - 10, right + 10, by + 10, () -> this.unlockTo(() -> this.go(PhoneUiBase.App.CAMERA)));
        float lift = this.nudge.value() * 8.0F;
        float a = 0.65F + 0.35F * (float)Math.sin(System.currentTimeMillis() / 600.0);
        int ay = Math.round(by - 7 - lift);
        int c = Math.round(a * 255.0F) << 24 | 0xFFFFFF;

        for (int i = 0; i < 4; i++) {
            g.fill(cx - i - 1, ay + i, cx - i, ay + i + 2, c);
            g.fill(cx + i, ay + i, cx + i + 1, ay + i + 2, c);
        }

        this.centeredScaled(g, "Swipe up", cx, Math.round(by - lift), 0.6F, c);
        this.hit(cx - 20, by - 10, cx + 20, this.sy + this.sh, this::unlock);
    }

    static String span(long ticks) {
        long s = Math.max(0L, ticks / 20L);
        return s / 60L + ":" + String.format("%02d", s % 60L);
    }

    private int worldCard(Gfx g, int y) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return y;
        }

        long total = Compat.worldClock();
        long t = Math.floorMod(total, 24000L);
        boolean night = t >= 13000L && t < 23000L;
        int h = (int)((t / 1000L + 6L) % 24L);
        int m = (int)(t % 1000L * 60L / 1000L);
        String time = (h % 12 == 0 ? 12 : h % 12) + ":" + String.format("%02d", m) + (h < 12 ? " AM" : " PM");
        String next = night ? "Sunrise in " + span(23000L - t) : "Monsters in " + span(Math.floorMod(13000L - t, 24000L));
        String sky = mc.level.isThundering() ? "Storm" : (mc.level.isRaining() ? "Rain" : "");
        roundRect(g, this.sx + 5, y, this.sw - 10, 21, 6, GLASS);
        int ix = this.sx + 15;
        int iy = y + 10;
        if (night) {
            circle(g, ix, iy, 6, 0xFFE4E8F4);
            circle(g, ix + 3, iy - 2, 5, 0xFF2A2C3C);
        } else {
            circle(g, ix, iy, 6, 0x55FFD34A);
            circle(g, ix, iy, 4, 0xFFFFD34A);
        }

        g.textScaled("Day " + (Math.floorDiv(total, 24000L) + 1L) + " · " + time, this.sx + 26, y + 3, 0.75F, -1);
        boolean soon = !night && Math.floorMod(13000L - t, 24000L) < 1800L;
        g.textScaled(next, this.sx + 26, y + 12, 0.65F, soon ? 0xFFFF9A5A : 0xFFC8CCD8);
        if (!sky.isEmpty()) {
            float w = this.font().width(sky) * 0.6F;
            g.textScaled(sky, this.sx + this.sw - 9 - w, y + 12, 0.6F, 0xFF8FC4FF);
        }

        return y + 24;
    }

    private int placeCard(Gfx g, int y, int bottom) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || y + 21 > bottom) {
            return y;
        }

        boolean hide = Config.streamerMode;
        roundRect(g, this.sx + 5, y, this.sw - 10, 21, 6, GLASS);
        Icons.draw(g, Icons.LOCATION, this.sx + 10, y + 5, 11.0F, 0xFF5AB4FF);
        String at = hide ? "Hidden (streamer mode)" : p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ();
        float s = Math.min(0.75F, (float)(this.sw - 35) / Math.max(1, this.font().width(at)));
        g.textScaled(at, this.sx + 26, y + 3, s, -1);
        String biome = dev.thephonemod.net.Share.biomeOf(p);
        String dir = p.getDirection().toString();
        String line = biome + " · " + (dir.isEmpty() ? "" : Character.toUpperCase(dir.charAt(0)) + dir.substring(1).toLowerCase(Locale.ROOT));
        g.textScaled(this.ellipsize(line, (int)((this.sw - 35) / 0.65F)), this.sx + 26, y + 12, 0.65F, 0xFFC8CCD8);
        return y + 24;
    }

    private int musicCard(Gfx g, int y, int bottom) {
        String now = Music.nowPlaying();
        if (now == null || y + 24 > bottom) {
            return y;
        }

        roundRect(g, this.sx + 5, y, this.sw - 10, 24, 6, GLASS);
        Icons.draw(g, Icons.MUSIC, this.sx + 9, y + 3, 8.0F, 0xFFFF5A7A);
        g.textScaled(this.ellipsize(now, (int)((this.sw - 30) / 0.7F)), this.sx + 20, y + 4, 0.7F, -1);
        int cx = this.sx + this.sw / 2;
        int by = y + 17;
        Icons.centered(g, Icons.PREV, cx - 20, by, 9.0F, -1);
        Icons.centered(g, Icons.PAUSE, cx, by, 9.0F, -1);
        Icons.centered(g, Icons.NEXT, cx + 20, by, 9.0F, -1);
        this.hit(cx - 28, by - 6, cx - 11, by + 7, () -> Music.skip(-1));
        this.hit(cx - 9, by - 6, cx + 9, by + 7, () -> Music.togglePause());
        this.hit(cx + 11, by - 6, cx + 28, by + 7, () -> Music.skip(1));
        return y + 27;
    }

    private int gearCard(Gfx g, int y, int bottom) {
        LocalPlayer p = Minecraft.getInstance().player;
        long now = System.currentTimeMillis();
        if (now - this.gearAt > 1000L) {
            this.gearAt = now;
            this.gear.clear();
            if (p != null) {
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    ItemStack st = p.getItemBySlot(slot);
                    if (!st.isEmpty() && st.isDamageableItem()) {
                        int left = st.getMaxDamage() - st.getDamageValue();
                        int pct = Math.round(100.0F * left / Math.max(1, st.getMaxDamage()));
                        if (pct <= 20) {
                            this.gear.add(new String[]{st.getHoverName().getString(), pct + "%"});
                        }
                    }
                }
            }
        }

        for (String[] low : this.gear) {
            if (y + 12 > bottom) {
                break;
            }

            roundRect(g, this.sx + 5, y, this.sw - 10, 12, 5, 0xA0581E1E);
            Icons.draw(g, Icons.SHIELD, this.sx + 8, y + 2, 8.0F, 0xFFFF8A7A);
            float w = this.font().width(low[1]) * 0.7F;
            g.textScaled(this.ellipsize(low[0], (int)((this.sw - 34 - w) / 0.7F)), this.sx + 19, y + 3, 0.7F, -1);
            g.textScaled(low[1], this.sx + this.sw - 9 - w, y + 3, 0.7F, 0xFFFFB0A0);
            y += 15;
        }

        return y;
    }

    private int missedCards(Gfx g, int y, int bottom) {
        List<Notifications.Missed> all = this.alerts().missed();
        int room = Math.max(0, (bottom - y) / 23);
        int show = Math.min(all.size(), all.size() > room ? Math.max(0, room - (bottom - y - room * 23 >= 8 ? 0 : 1)) : room);

        for (int i = 0; i < show; i++) {
            Notifications.Missed n = all.get(i);
            roundRect(g, this.sx + 5, y, this.sw - 10, 20, 6, GLASS);
            roundRect(g, this.sx + 8, y + 4, 12, 12, 4, n.kind().color);
            Icons.centered(g, n.kind().icon, this.sx + 14, y + 10, 8.0F, -1);
            long mins = (System.currentTimeMillis() - n.at()) / 60000L;
            String when = mins < 1L ? "now" : (mins < 60L ? mins + "m" : mins / 60L + "h");
            float w = this.font().width(when) * 0.55F;
            g.textScaled(this.ellipsize(n.title(), (int)((this.sw - 35 - w) / 0.7F)), this.sx + 23, y + 3, 0.7F, -1);
            g.textScaled(when, this.sx + this.sw - 9 - w, y + 3, 0.55F, 0xFFB0B4C0);
            g.textScaled(this.ellipsize(n.body(), (int)((this.sw - 33) / 0.6F)), this.sx + 23, y + 12, 0.6F, 0xFFD0D4DE);
            this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 20, () -> this.unlockTo(() -> this.openAlert(n)));
            y += 23;
        }

        if (all.size() > show) {
            this.centeredScaled(g, "+" + (all.size() - show) + " more", this.sx + this.sw / 2, y, 0.6F, 0xFFD0D4DE);
            y += 8;
        }

        return y;
    }

    private void openAlert(Notifications.Missed n) {
        String key = n.key() == null ? "" : n.key();
        if (key.startsWith("msg:")) {
            try {
                this.openChat(UUID.fromString(key.substring(4)));
                return;
            } catch (IllegalArgumentException ignored) {
            }
        }

        switch (n.kind()) {
            case MESSAGE, PHOTO -> this.go(PhoneUiBase.App.MESSAGES);
            case MISSED_CALL -> this.go(PhoneUiBase.App.PHONE);
            case ONLINE, REQUEST -> this.go(PhoneUiBase.App.CONTACTS);
            case GAME -> this.go(PhoneUiBase.App.GAMES);
            case REWARD -> this.go(PhoneUiBase.App.GOALS);
            case BLOG -> this.go(PhoneUiBase.App.BLOG);
            case MINE -> {
                this.go(PhoneUiBase.App.MINE);
                this.openMine();
            }
            default -> {
            }
        }
    }

    private int goalsCard(Gfx g, int y) {
        int done = 0;
        List<Rewards.Daily> all = Rewards.today3();
        Rewards.Daily next = null;

        for (Rewards.Daily d : all) {
            if (Rewards.dailyProgress(d) >= d.target()) {
                done++;
            } else if (next == null) {
                next = d;
            }
        }

        roundRect(g, this.sx + 5, y, this.sw - 10, 20, 6, GLASS);
        Icons.draw(g, Icons.TROPHY, this.sx + 9, y + 4, 11.0F, 0xFFFFC300);
        String n = done + "/" + all.size();
        float w = this.font().width(n) * 0.65F;
        this.fitScaled(g, next == null ? "Daily goals done" : next.title(), this.sx + 24, y + 4, this.sw - 36 - w, 0.7F, -1);
        g.textScaled(n, this.sx + this.sw - 9 - w, y + 4, 0.65F, 0xFFFFC300);
        this.bar(g, this.sx + 24, y + 13, this.sw - 34, 3, next == null ? 1.0F : (float)Rewards.dailyProgress(next) / next.target(), 0xFFFFC300);
        this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 20, () -> this.unlockTo(() -> this.go(PhoneUiBase.App.GOALS)));
        return y + 23;
    }

    static boolean handHeld() {
        return HandPhone.handMode() && Compat.phoneOpen();
    }
}
