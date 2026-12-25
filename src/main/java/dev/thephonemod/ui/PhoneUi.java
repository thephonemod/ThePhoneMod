package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.Keys;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.AudioIO;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.compat.Loader;
import dev.thephonemod.compat.PhoneSounds;
import dev.thephonemod.games.Battle;
import dev.thephonemod.games.CardsOnline;
import dev.thephonemod.games.ChessOnline;
import dev.thephonemod.games.Cosmetics;
import dev.thephonemod.games.FourOnline;
import dev.thephonemod.games.Sketch;
import dev.thephonemod.live.Mitch;
import dev.thephonemod.media.Capture;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.Photos;
import dev.thephonemod.media.Wallpaper;
import dev.thephonemod.net.Presence;
import dev.thephonemod.net.RelayClient;
import dev.thephonemod.tools.Alarms;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.world.entity.HumanoidArm;

public final class PhoneUi extends HomeScreens {
    public final Notifications notifications = new Notifications();
    private static KeyMapping[] zoomKeys;
    private String hudHint;
    private long hudHintUntil;
    public boolean closingOnPurpose;
    private boolean covered;
    private boolean keepOut;
    private int takeOutHints;
    private boolean lookDrag;
    private int lookButton;
    private double lookX;
    private double lookY;
    private boolean pressPending;
    private double pressX;
    private double pressY;
    private double pressRawX;
    private double pressRawY;
    private PhoneUiBase.App pressApp;
    static final int SWIPE = 14;
    public static int[] debugMouse;
    public static float[] debugPhoneMouse;
    public static volatile String debugTipDrawn;
    public static volatile double debugDrawMs;
    static final EnumSet<PhoneUiBase.App> DARK_APPS = EnumSet.of(
        PhoneUiBase.App.CAMERA,
        PhoneUiBase.App.CALL,
        PhoneUiBase.App.WEB,
        PhoneUiBase.App.VIDEO,
        PhoneUiBase.App.VIDEO_SHORTS,
        PhoneUiBase.App.YT_WATCH,
        PhoneUiBase.App.YT_SHORTS,
        PhoneUiBase.App.MITCH_WATCH,
        PhoneUiBase.App.MITCH_GO,
        PhoneUiBase.App.ALARM_RING,
        PhoneUiBase.App.STACKER_PLAY,
        PhoneUiBase.App.STACKER_BATTLE,
        PhoneUiBase.App.CHESS_PLAY,
        PhoneUiBase.App.CARDS_PLAY,
        PhoneUiBase.App.SWEEPER,
        PhoneUiBase.App.PIXEL,
        PhoneUiBase.App.SKETCH_PLAY,
        PhoneUiBase.App.SNAKE,
        PhoneUiBase.App.FLAP,
        PhoneUiBase.App.RUN,
        PhoneUiBase.App.SIEGE,
        PhoneUiBase.App.DIGGER,
        PhoneUiBase.App.HOP_PLAY,
        PhoneUiBase.App.CONNECT4_PLAY,
        PhoneUiBase.App.PURRZLE,
        PhoneUiBase.App.RHYTHM_PLAY,
        PhoneUiBase.App.PET
    );
    static final List<HomeApp> HOME_APPS = List.of(
        new HomeApp("messages", "Messages", Icons.MESSAGE, 0xFF34C759, PhoneUiBase.App.MESSAGES),
        new HomeApp("phone", "Phone", Icons.PHONE, 0xFF30D158, PhoneUiBase.App.PHONE),
        new HomeApp("facetime", "FaceTime", Icons.VIDEO, 0xFF30B858, PhoneUiBase.App.FACETIME, "phone"),
        new HomeApp("safari", "Safari", Icons.GLOBE, 0xFFF4F6FA, PhoneUiBase.App.WEB, "camera"),
        new HomeApp("contacts", "Contacts", Icons.PERSON, 0xFF8E8E93, PhoneUiBase.App.CONTACTS),
        new HomeApp("camera", "Camera", Icons.CAMERA, 0xFF3A3A3C, PhoneUiBase.App.CAMERA),
        new HomeApp("photos", "Photos", Icons.PHOTOS, 0xFFFF9F0A, PhoneUiBase.App.GALLERY),
        new HomeApp("settings", "Settings", Icons.GEAR, 0xFF636366, PhoneUiBase.App.SETTINGS),
        new HomeApp("share", "Share", Icons.LOCATION, 0xFF2F7CF6, PhoneUiBase.App.SHARE),
        new HomeApp("blog", "Blog", Icons.BLOG, 0xFF5AC8FA, PhoneUiBase.App.BLOG),
        new HomeApp("style", "Style", Icons.PALETTE, 0xFFFFB800, PhoneUiBase.App.SHOP),
        new HomeApp("goals", "Goals", Icons.TROPHY, 0xFFE09A10, PhoneUiBase.App.GOALS, "style"),
        new HomeApp("stream", "Stream Chat", Icons.STREAM, 0xFF7B4FE0, PhoneUiBase.App.STREAM),
        new HomeApp("youtube", "YouTube", Icons.PLAY, 0xFFE8202E, PhoneUiBase.App.YOUTUBE, "stream"),
        new HomeApp("blockcast", "BlockCast", Icons.CAST, 0xFF14A38B, PhoneUiBase.App.VIDEOS),
        new HomeApp("mitch", "Mitch", Icons.LIVE, 0xFF9146FF, PhoneUiBase.App.MITCH),
        new HomeApp("music", "Music", Icons.MUSIC, 0xFFFF2D55, PhoneUiBase.App.MUSIC),
        new HomeApp("mine", "Mine", Icons.PLAY, 0xFF00C2A8, PhoneUiBase.App.MINE),
        new HomeApp("pixel", "Pixel", Icons.PALETTE, 0xFFFF6F61, PhoneUiBase.App.PIXEL),
        new HomeApp("pet", "Pet", Icons.HEART, 0xFFFF9F43, PhoneUiBase.App.PET),
        new HomeApp("games", "Games", null, 1442840575, PhoneUiBase.App.GAMES),
        new HomeApp("calculator", "Calculator", Icons.CALC, 0xFF3A3A3C, PhoneUiBase.App.CALC),
        new HomeApp("notes", "Notes", Icons.NOTE, 0xFFFFCC00, PhoneUiBase.App.NOTES),
        new HomeApp("clock", "Clock", Icons.CLOCK, 0xFF1C1C1E, PhoneUiBase.App.CLOCK)
    );
    public boolean debugVolumeSheet;

    public void tick() {
        this.tickCovered();
        if (this.app == PhoneUiBase.App.CALL && ThePhoneMod.calls.state() == CallManager.State.NONE && ThePhoneMod.calls.ended() == null) {
            this.app = this.back.isEmpty() ? PhoneUiBase.App.HOME : this.back.pop();
        }

        if (this.isTyping() || this.gameActive()) {
            releaseMovement();
        }

        if (this.app != PhoneUiBase.App.PHOTO || !Compat.phoneOpen() && !HandPhone.visible()) {
            this.stopGalleryVideo();
        }

        if (Battle.started && Battle.game != null && !Compat.phoneOpen()) {
            Battle.game.update(50L);
            this.afterStackerUpdate(Battle.game);
            this.stackerNanos = 0L;
        }

        boolean videoCall = ThePhoneMod.calls.state() != CallManager.State.NONE && ThePhoneMod.calls.video();
        if (!videoCall && !this.inCameraApp()) {
            Capture.setSelfie(false);
        }
    }

    public boolean isTyping() {
        return this.focused != null;
    }

    private static KeyMapping[] movementKeys() {
        Options o = Minecraft.getInstance().options;
        KeyMapping[] z = zoomKeys();
        KeyMapping[] k = new KeyMapping[]{o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyShift, o.keySprint, z[0], z[1]};
        return Arrays.stream(k).filter(Objects::nonNull).toArray(KeyMapping[]::new);
    }

    private static KeyMapping[] zoomKeys() {
        if (zoomKeys != null) {
            return zoomKeys;
        }

        KeyMapping[] r = new KeyMapping[2];
        if (Loader.has("zoomify")) {
            String[] names = new String[]{"zoomKey", "secondaryZoomKey"};

            for (int i = 0; i < 2; i++) {
                try {
                    java.lang.reflect.Field f = Class.forName("dev.isxander.zoomify.Zoomify").getDeclaredField(names[i]);
                    f.setAccessible(true);
                    if (f.get(null) instanceof KeyMapping m) {
                        r[i] = m;
                    }
                } catch (Throwable ignored) {
                }
            }
        }

        zoomKeys = r;
        return r;
    }

    public boolean passMovement(int key, int scancode, boolean down) {
        if (!down || !this.isTyping() && !this.gameActive() && this.bindingAction < 0) {
            boolean any = false;

            for (KeyMapping k : movementKeys()) {
                if (Compat.keyMatches(k, key, scancode)) {
                    k.setDown(down);
                    any = true;
                }
            }

            return any;
        } else {
            return false;
        }
    }

    private static void releaseMovement() {
        for (KeyMapping k : movementKeys()) {
            k.setDown(false);
        }
    }

    public boolean showingStreamChat() {
        return this.app == PhoneUiBase.App.STREAM;
    }

    public boolean inCameraApp() {
        return this.app == PhoneUiBase.App.CAMERA && Compat.phoneOpen();
    }

    public void openFromKey(String name) {
        this.skipLock();
        PhoneUiBase.App a = PhoneUiBase.App.valueOf(name);
        if (this.app != a) {
            if (a == PhoneUiBase.App.MITCH) {
                this.openMitch();
            } else {
                this.go(a);
                if (a == PhoneUiBase.App.MINE) {
                    this.openMine();
                }
            }
        }
    }

    public void hudHint(String s) {
        this.hudHint = s;
        this.hudHintUntil = System.currentTimeMillis() + 2000L;
    }

    @Override
    Notifications alerts() {
        return this.notifications;
    }

    public void onOpened() {
        this.lockOnOpen();
        if (this.toast != null && this.toast.endsWith("Esc to put it away")) {
            this.toast = null;
        }

        if (ThePhoneMod.calls.state() != CallManager.State.NONE) {
            this.go(PhoneUiBase.App.CALL);
        } else if (!Config.welcomeSeen && System.getProperty("thephonemod.selftest") == null) {
            this.app = PhoneUiBase.App.WELCOME;
            this.welcomeAt = System.currentTimeMillis();
        } else if (Alarms.ringing() != null) {
            this.go(PhoneUiBase.App.ALARM_RING);
        }

        Photos.refresh();
    }

    public boolean covered() {
        return this.covered;
    }

    private static boolean coverable() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.player != null && mc.player.isAlive();
    }

    private void tickCovered() {
        if (this.covered) {
            if (!coverable()) {
                this.covered = false;
                HandPhone.putAway();
            } else if (Compat.currentScreen() == null) {
                this.covered = false;
                this.resuming = true;
                Compat.openPhone();
            }
        }
    }

    public void onClosed() {
        this.leftHeld = false;
        if (!this.closingOnPurpose && coverable()) {
            this.covered = true;
            this.focused = null;
            this.sliderDrag = false;
            this.dragging = "";
            this.pixelRelease();
        } else {
            this.covered = false;
            this.lockOnClose();
            this.focused = null;
            if (!this.keepOut) {
                this.videoSideways = false;
            }

            this.videoFull = false;
            this.sliderDrag = false;
            this.dragging = "";
            HandPhone.preview = false;
            if (this.keepOut) {
                if (this.app != PhoneUiBase.App.HOME && this.app != PhoneUiBase.App.CAMERA) {
                    HandPhone.carry();
                }

                HandPhone.backOut();
            } else {
                HandPhone.putAway();
            }

            if (this.keepOut && HandPhone.holdingOut()) {
                this.onTakenOut();
            }

            this.keepOut = false;
        }
    }

    public void onTakenOut() {
        if (this.takeOutHints++ < 3) {
            String key = ThePhoneMod.openKey.getTranslatedKeyMessage().getString();
            this.toast(key + " to use your phone · Esc to put it away");
        }
    }

    public void onIncomingCall() {
        if (Compat.phoneOpen()) {
            this.skipLock();
            this.go(PhoneUiBase.App.CALL);
        }
    }

    public boolean isViewingThread(UUID peer) {
        return Compat.phoneOpen() && this.app == PhoneUiBase.App.CHAT && peer.equals(this.chatPeer);
    }

    public void debugShow(String appName, UUID peer) {
        this.skipLock();
        if (peer != null) {
            this.chatPeer = peer;
        }

        this.micPicker = false;
        this.go(PhoneUiBase.App.valueOf(appName));
    }

    public static float[] debugHomeIcon(int i, int W, int H) {
        int sw = W - 10;
        int icon = Math.min(30, (sw - 40) / 3);
        int gap = (sw - icon * 3) / 4;
        int col = i % 3;
        int row = i / 3;
        return new float[]{5 + gap + col * (icon + gap) + icon / 2.0F, 71 + row * (icon + 17) + icon / 2.0F};
    }

    public void debugEmoji(boolean open) {
        this.emojiOpen = open;
    }

    public int debugEmojiScroll() {
        return this.emojiScroll;
    }

    public int[] debugEmojiPanel() {
        return new int[]{this.emojiPanelY1, this.emojiPanelY2};
    }

    public void debugBackOut() {
        this.keepOut = HandPhone.canHoldOut() && HandPhone.enabled();
        Compat.closeScreen();
    }

    public void debugVideoModes(boolean sideways, boolean full) {
        this.videoSideways = sideways;
        this.videoFull = full;
    }

    public void debugShareInMessage(String rich, String label) {
        this.shareInMessage(rich, label);
    }

    public void debugOpenChat(UUID peer) {
        this.openChat(peer);
    }

    public void debugOpenAccounts() {
        this.openAccounts();
    }

    public void debugBack() {
        this.goBack();
    }

    public String debugApp() {
        return this.app.name();
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            this.leftHeld = true;
        }

        double rawX = mx;
        double rawY = my;
        this.lastMouseX = (int)mx;
        this.lastMouseY = (int)my;
        this.lookDrag = false;
        if (HandPhone.handMode() && !this.flatOverlay()) {
            float[] p = HandPhone.toPhone(mx, my);
            if (p == null) {
                this.focused = null;
                return false;
            }

            mx = p[0];
            my = p[1];
        }

        if (this.locked()) {
            if (button == 0) {
                this.pressPending = true;
                this.pressX = mx;
                this.pressY = my;
                this.pressRawX = rawX;
                this.pressRawY = rawY;
                this.pressApp = null;
                this.lockPress(mx, my);
            }

            return true;
        }

        if (this.app == PhoneUiBase.App.WEB) {
            return this.webDown(mx, my, button);
        }

        if (this.app == PhoneUiBase.App.CAMERA && (button == 0 || button == 1) && this.popup == null && !this.hitAt(mx, my, button)) {
            this.lookDrag = true;
            this.lookButton = button;
            this.lookX = rawX;
            this.lookY = rawY;
            return true;
        }

        boolean inEmoji = this.app == PhoneUiBase.App.CHAT && this.emojiOpen && my >= this.emojiPanelY1 && my < this.emojiPanelY2;
        if (button == 0
            && (this.app == PhoneUiBase.App.HOME || this.app == PhoneUiBase.App.MINE || this.shortsSwipes() || inEmoji)
            && this.menuFor == null
            && this.popup == null
            && mx >= this.sx
            && mx < this.sx + this.sw
            && my >= this.sy
            && my < this.sy + this.sh) {
            this.pressPending = true;
            this.pressX = mx;
            this.pressY = my;
            this.pressRawX = rawX;
            this.pressRawY = rawY;
            this.pressApp = this.app;
            if (this.app == PhoneUiBase.App.HOME) {
                this.homePress(mx, my);
            }

            return true;
        } else {
            return this.clickAt(mx, my, button);
        }
    }

    private void pollLook(int mouseX, int mouseY) {
        if (this.lookDrag) {
            if (this.app != PhoneUiBase.App.CAMERA || !Compat.keyDown(this.lookButton)) {
                this.lookDrag = false;
            } else if (mouseX != (int)this.lookX || mouseY != (int)this.lookY) {
                look(mouseX - this.lookX, mouseY - this.lookY);
                this.lookX = mouseX;
                this.lookY = mouseY;
            }
        }
    }

    private boolean hitAt(double mx, double my, int button) {
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            PhoneUiBase.Hit h = this.hits.get(i);
            if (mx >= h.x1() && mx < h.x2() && my >= h.y1() && my < h.y2() && (h.button() == -1 || h.button() == button)) {
                return true;
            }
        }

        return false;
    }

    private static void look(double dx, double dy) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            double f = mc.options.sensitivity().get() * 0.6 + 0.2;
            double k = f * f * f * 8.0 * mc.getWindow().getGuiScale();
            mc.player.turn(dx * k, dy * k * (Compat.invertMouseY() ? -1 : 1));
        }
    }

    public void notice(Gfx g, String text, int x, int y, int w, int h) {
        List<String> lines = this.wrapMax(text, (int)((w - 12) / 0.65F), 4);
        float ty = y + (h - lines.size() * 8) / 2.0F;

        for (String l : lines) {
            this.centeredScaled(g, l, x + w / 2, Math.round(ty), 0.65F, 0xFFDDDDDD);
            ty += 8.0F;
        }
    }

    public void debugLook(double dx, double dy) {
        look(dx, dy);
    }

    public boolean mouseReleased(double mx, double my, int button) {
        if (this.lookDrag) {
            this.lookDrag = false;
            return true;
        }

        if (button != 0) {
            this.pixelPanEnd();
        }

        if (button == 0) {
            this.leftHeld = false;
            this.lastMouseX = (int)mx;
            this.lastMouseY = (int)my;
            this.pixelRelease();
        }

        if (button == 0 && this.webPressed()) {
            float[] p = this.onScreen(mx, my);
            this.webUp(p == null ? this.webX() : p[0], p == null ? this.webY() : p[1]);
            return true;
        }

        if (this.pressPending && button == 0) {
            this.pressPending = false;
            if (this.pressApp == null) {
                return this.lockRelease() || this.clickAt(this.pressX, this.pressY, 0);
            }

            if (this.pressApp == PhoneUiBase.App.HOME) {
                return this.homeRelease() || this.clickAt(this.pressX, this.pressY, 0);
            }

            float[] p = HandPhone.handMode() && !this.flatOverlay() ? HandPhone.toPhone(mx, my) : new float[]{(float)mx, (float)my};
            double dx;
            double dy;
            if (p != null) {
                dx = p[0] - this.pressX;
                dy = p[1] - this.pressY;
            } else {
                dx = mx - this.pressRawX;
                dy = my - this.pressRawY;
            }

            return this.app == this.pressApp && this.swipe(dx, dy) ? true : this.clickAt(this.pressX, this.pressY, 0);
        } else {
            return false;
        }
    }

    public boolean mouseDragged(double mx, double my, int button) {
        if (this.lookDrag) {
            if (this.app == PhoneUiBase.App.CAMERA) {
                look(mx - this.lookX, my - this.lookY);
            }

            this.lookX = mx;
            this.lookY = my;
            return true;
        } else {
            if (button != 0) {
                return this.pixelPanDrag(mx, my);
            }

            this.lastMouseX = (int)mx;
            this.lastMouseY = (int)my;
            if (this.webPressed()) {
                float[] p = this.onScreen(mx, my);
                if (p != null) {
                    this.webMove(p[0], p[1]);
                }

                return true;
            }

            this.pixelDrag();
            this.sketchDrag();
            return this.app == PhoneUiBase.App.PIXEL || this.app == PhoneUiBase.App.SKETCH_PLAY;
        }
    }

    public void debugDrag(double x1, double y1, double x2, double y2) {
        this.pressPending = true;
        this.pressX = this.pressRawX = x1;
        this.pressY = this.pressRawY = y1;
        this.pressApp = this.app;
        this.pressPending = false;
        if (this.app != this.pressApp || !this.swipe(x2 - x1, y2 - y1)) {
            this.clickAt(x1, y1, 0);
        }
    }

    public int debugHomePage() {
        return this.homePage;
    }

    public int debugMineAt() {
        return this.mineAt;
    }

    public boolean debugMinePaused() {
        return this.minePaused;
    }

    public int[] debugScreenRect() {
        return new int[]{this.sx, this.sy, this.sw, this.sh};
    }

    private boolean overEmojiPanel() {
        double my = this.lastMouseY;
        if (HandPhone.handMode()) {
            float[] p = HandPhone.toPhone(this.lastMouseX, this.lastMouseY);
            if (p == null) {
                return false;
            }

            my = p[1];
        }

        return my >= this.emojiPanelY1 && my < this.emojiPanelY2;
    }

    private float[] onScreen(double mx, double my) {
        return HandPhone.handMode() && !this.flatOverlay() ? HandPhone.toPhone(mx, my) : new float[]{(float)mx, (float)my};
    }

    boolean swipe(double dx, double dy) {
        if (this.app == PhoneUiBase.App.CHAT && this.emojiOpen && this.pressY >= this.emojiPanelY1 && this.pressY < this.emojiPanelY2) {
            if (!(Math.abs(dy) < 6.0) && !(Math.abs(dy) < Math.abs(dx))) {
                this.emojiScroll = Math.max(0, this.emojiScroll - (int)Math.round(dy));
                return true;
            } else {
                return false;
            }
        } else if (this.app == PhoneUiBase.App.HOME && Math.abs(dx) >= 14.0 && Math.abs(dx) > Math.abs(dy)) {
            this.homeTurn(dx < 0.0 ? 1 : -1);
            return true;
        } else if (this.shortsSwipes() && Math.abs(dy) >= 14.0 && Math.abs(dy) > Math.abs(dx)) {
            this.shortsStep(dy < 0.0 ? 1 : -1);
            return true;
        } else if (this.app == PhoneUiBase.App.MINE && Math.abs(dy) >= 14.0 && Math.abs(dy) > Math.abs(dx)) {
            this.mineScroll(dy < 0.0 ? -1.0 : 1.0);
            return true;
        } else {
            return false;
        }
    }

    private boolean clickAt(double mx, double my, int button) {
        PhoneUiBase.Field before = this.focused;
        this.clickX = mx;
        this.clickY = my;

        for (int i = this.hits.size() - 1; i >= 0; i--) {
            PhoneUiBase.Hit h = this.hits.get(i);
            if (mx >= h.x1() && mx < h.x2() && my >= h.y1() && my < h.y2() && (h.button() == -1 || h.button() == button)) {
                if (this.focused == before) {
                    this.focused = null;
                }

                long before0 = System.nanoTime();
                h.action().run();
                if (!this.gameActive() && !PhoneSounds.since(before0)) {
                    PhoneSounds.play(PhoneSounds.Kind.TAP);
                }

                return true;
            }
        }

        this.focused = null;
        return mx >= this.sx - 6 && mx < this.sx + this.sw + 6 && my >= this.sy - 6 && my < this.sy + this.sh + 6;
    }

    public boolean mouseScrolled(double amount) {
        return this.mouseScrolled(0.0, amount);
    }

    public boolean mouseScrolled(double right, double amount) {
        if (!this.locked() && this.webWheel(right, amount, this.lastMouseX, this.lastMouseY)) {
            return true;
        }

        if (this.locked()) {
            if (amount < 0.0) {
                this.unlock();
            }

            return true;
        }

        if (this.pixelWheel(amount) || this.tubeWheel(amount)) {
            return true;
        }

        if (this.app == PhoneUiBase.App.CAMERA) {
            Capture.setZoom(Capture.zoom() * (amount > 0.0 ? 1.15F : 1.0F / 1.15F));
            return true;
        }

        if (this.app == PhoneUiBase.App.CALL && this.volumePanel) {
            this.volumeScroll = Math.max(0, this.volumeScroll - (int)Math.signum(amount));
            return true;
        }

        if (this.app == PhoneUiBase.App.HOME) {
            this.homeTurn(amount < 0.0 ? 1 : -1);
            return true;
        }

        if (this.app == PhoneUiBase.App.CHAT && this.emojiOpen && this.overEmojiPanel()) {
            this.emojiScroll = Math.max(0, this.emojiScroll - (int)Math.signum(amount) * 13);
            return true;
        }

        if (this.app == PhoneUiBase.App.MINE) {
            return this.mineScroll(amount);
        }

        if (this.shortsSwipes()) {
            this.shortsStep(amount < 0.0 ? 1 : -1);
            return true;
        }

        int step = (int)Math.signum(amount) * 14;
        this.scroll = Math.max(0, this.scroll + (this.app != PhoneUiBase.App.CHAT && this.app != PhoneUiBase.App.STREAM ? -step : step));
        return true;
    }

    public boolean keyPressed(int key, int modifiers) {
        return this.keyPressed(key, 0, modifiers);
    }

    public boolean keyPressed(int key, int scancode, int modifiers) {
        Presence.active();
        if (this.locked() && !ThePhoneMod.isOpenKey(key)) {
            return this.lockKey(key);
        }

        if (this.focused == null && this.bindingAction < 0 && Keys.onPhoneKey(key, scancode)) {
            return true;
        }

        if (this.focused == null && this.app == PhoneUiBase.App.MINE && this.popup == null) {
            switch (key) {
                case 79:
                case 81:
                    return this.mineScroll(-1.0);
                case 80:
                case 82:
                    return this.mineScroll(1.0);
            }
        }

        if (this.menuFor != null && key == 41) {
            this.menuFor = null;
            return true;
        }

        if (this.bindingAction >= 0 && this.app == PhoneUiBase.App.STACKER_KEYS) {
            int slot = this.bindingAction;
            this.bindingAction = -1;
            if (key == 41) {
                return true;
            }

            for (int i = 0; i < Config.stackerKeys.length; i++) {
                if (Config.stackerKeys[i] == key) {
                    Config.stackerKeys[i] = 0;
                }
            }

            Config.stackerKeys[slot] = key != 42 && key != 76 ? key : 0;
            Config.save();
            return true;
        } else {
            if (this.bindingAction >= 0 && this.app == PhoneUiBase.App.RHYTHM_KEYS) {
                this.rhythmBind(key);
                return true;
            }

            if (this.focused != null || !this.catKey(key) && !this.rhythmKey(key)) {
                if (this.focused != null
                    || !this.snakeKey(key) && !this.flapKey(key) && !this.runKey(key) && !this.siegeKey(key) && !this.toolKey(key) && !this.diggerKey(key)) {
                    if (this.gameActive() && key != 41 && !ThePhoneMod.isOpenKey(key)) {
                        return true;
                    }

                    if (this.popup == null && (this.focused == null || this.focused == this.webKeys) && this.webKey(key, modifiers)) {
                        return true;
                    }

                    if (this.focused != null) {
                        switch (key) {
                            case 25:
                                if ((modifiers & 3264) != 0) {
                                    String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
                                    this.type(clip.replace('\n', ' '));
                                }
                                break;
                            case 40:
                            case 88:
                                this.submit(this.focused);
                                break;
                            case 41:
                                this.focused = null;
                                break;
                            case 42:
                                if (!this.focused.text.isEmpty()) {
                                    if ((modifiers & 192) == 0 && (modifiers & 768) == 0) {
                                        this.focused.text.setLength(this.focused.text.length() - 1);
                                    } else {
                                        String s = this.focused.get().stripTrailing();
                                        int cut = s.lastIndexOf(' ');
                                        this.focused.set(cut < 0 ? "" : s.substring(0, cut + 1));
                                    }
                                }
                        }

                        return true;
                    } else {
                        if (this.popup == null && this.tubeKey(key) || key == 41 && this.pixelEscape()) {
                            return true;
                        }

                        if (key == 41 && this.app == PhoneUiBase.App.HOME && this.homeBack()) {
                            return true;
                        }

                        if (key == 41) {
                            return false;
                        }

                        if (ThePhoneMod.isOpenKey(key)) {
                            this.keepOut = HandPhone.canHoldOut() && HandPhone.enabled();
                            Compat.closeScreen();
                            return true;
                        }

                        if (this.pixelKey(key)) {
                            return true;
                        }

                        if (this.app != PhoneUiBase.App.HOME || key != 80 && key != 79) {
                            if (key == 42 && this.app != PhoneUiBase.App.HOME) {
                                this.goBack();
                                return true;
                            }

                            if (this.app == PhoneUiBase.App.CAMERA && key == 40) {
                                Capture.takePhoto();
                                return true;
                            }

                            if (this.app == PhoneUiBase.App.CALL) {
                                CallManager calls = ThePhoneMod.calls;
                                if (key == 40 && calls.state() == CallManager.State.INCOMING) {
                                    calls.accept();
                                }

                                if (key == 16) {
                                    AudioIO.muted = !AudioIO.muted;
                                }

                                return true;
                            } else {
                                return false;
                            }
                        } else {
                            this.homeTurn(key == 80 ? -1 : 1);
                            return true;
                        }
                    }
                } else {
                    return true;
                }
            } else {
                return true;
            }
        }
    }

    public boolean charTyped(String s) {
        if (this.webType(s)) {
            return true;
        }

        if (this.focused != null) {
            this.type(s);
            return true;
        }

        boolean used = false;

        for (char c : s.toCharArray()) {
            used |= this.calcChar(c);
        }

        return used;
    }

    private void type(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != 167 && c >= ' ' && c != 127 && this.focused.text.length() < this.focused.max) {
                this.focused.text.append(c);
            }
        }
    }

    private void submit(PhoneUiBase.Field f) {
        if (f == this.mineCommentField) {
            this.submitMineComment();
        } else if (!this.submitExtra(f)) {
            if (f == this.blogTitleField) {
                this.focused = this.blogBodyField;
            } else if (f == this.blogBodyField) {
                if (f.text.length() < f.max) {
                    f.text.append('\n');
                }
            } else if (f == this.blogCommentField) {
                this.sendBlogComment();
            } else if (f == this.streamField) {
                this.sendStream();
            } else if (f == this.twitchChatField) {
                this.sendTwitchWatch();
            } else if (f == this.tubeField) {
                this.searchTube();
            } else if (f == this.videoSearchField) {
                this.searchVideos();
            } else if (f == this.commentField) {
                this.sendComment();
            } else if (f == this.playlistNameField) {
                this.createPlaylist();
            } else if (f == this.liveChatField) {
                this.sendLiveChat();
            } else if (f == this.twitchChannelField || f == this.youtubeLinkField) {
                this.focused = null;
            } else if (f == this.twitchWatchField) {
                this.watchTwitchChannel();
            } else if (f == this.musicSearchField) {
                this.searchMusic();
            } else if (f == this.soundCloudField) {
                this.playSoundCloud();
            } else if (f == this.chatField) {
                this.sendChat();
            } else if (f == this.gifField) {
                this.searchGifs();
            } else if (f == this.emojiNameField) {
                this.uploadEmoji();
            } else if (f == this.mitchSearchField) {
                Mitch.refresh(f.get());
            } else if (f == this.mitchTitleField) {
                this.focused = null;
            } else if (f == this.mitchChatField) {
                this.sendMitchChat();
            } else if (f == this.mitchRuleField) {
                this.addRule();
            } else if (f == this.filterField) {
                this.addFilterWord();
            } else if (f == this.contactField) {
                this.addContact();
            } else if (f == this.dialField) {
                this.dial(0);
            } else if (f == this.relayField) {
                this.saveRelay();
            } else if (f == this.colorFieldA || f == this.colorFieldB) {
                this.focused = null;
            } else if (f == this.groupNameField && this.app == PhoneUiBase.App.NEW_GROUP) {
                this.createGroup();
            } else if (f == this.groupNameField && this.app == PhoneUiBase.App.GROUP_INFO) {
                this.renameGroup();
            } else if (f == this.nickField) {
                this.saveNickname();
            } else if (f == this.noteField) {
                if (f.text.length() < f.max) {
                    f.text.append('\n');
                }
            } else if (f == this.alarmLabelField) {
                this.focused = null;
            }
        }
    }

    public void render(Gfx g, int mouseX, int mouseY) {
        if (debugMouse != null) {
            mouseX = debugMouse[0];
            mouseY = debugMouse[1];
        }

        this.pollLook(mouseX, mouseY);
        int H = Math.min(Math.round((g.height() - 6) / 1.2F), 300);
        int W = Math.round(H * 0.5F);
        int x0 = g.width() - W - 28 - W / 12;
        if (x0 < 8) {
            x0 = (g.width() - W) / 2;
        }

        int y0 = (g.height() - H) / 2;
        if (Cosmetics.equipped(Cosmetics.Slot.TOPPER) != null) {
            y0 = Math.min(y0 + 8, g.height() - H - Math.round(H * 0.1F) - 2);
        }

        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
        this.drawPhotoFrame(g);
        if (this.flatOverlay()) {
            this.hits.clear();
            HoverTips.Watch t = this.tips.begin(g, mouseX, mouseY, this.font()::width);
            this.drawFlatOverlay(t);
            this.tipText = this.tips.settle();
            this.drawTip(g, mouseX, mouseY);
        } else if (HandPhone.handMode()) {
            this.drawTip(g, mouseX, mouseY);
        } else {
            this.hits.clear();
            boolean onScreen = mouseX >= x0 + 5 && mouseX < x0 + W - 5 && mouseY >= y0 + 5 && mouseY < y0 + H - 5;
            HoverTips.Watch t = this.tips.begin(g, onScreen ? mouseX : Float.NaN, onScreen ? mouseY : Float.NaN, this.font()::width);
            this.drawFrame(t, x0, y0, W, H);
            this.tipText = this.tips.settle();
            this.drawTip(g, mouseX, mouseY);
        }
    }

    private void drawTip(Gfx g, int mouseX, int mouseY) {
        debugTipDrawn = null;
        if (this.tipText != null && Compat.phoneOpen()) {
            if (!HandPhone.handMode() || this.flatOverlay() || HandPhone.toPhone(mouseX, mouseY) != null) {
                debugTipDrawn = this.tipText;
                HoverTips.draw(g, this.tipText, mouseX, mouseY, this.font()::width, this::wrap);
            }
        }
    }

    public String debugHoverText() {
        return this.tips.debugHovered();
    }

    public float[] debugTipSpot(String start) {
        for (Object[] o : this.tips.spots) {
            if (((String)o[0]).startsWith(start)) {
                return new float[]{(Float)o[1], (Float)o[2]};
            }
        }

        return null;
    }

    public String debugTipText() {
        return this.tipText;
    }

    public static int[] phoneSize(int guiH) {
        int h = Math.min(guiH - 16, 300);
        return new int[]{Math.round(h * 0.5F), h};
    }

    public void renderOnPhone(Gfx g, int W, int H) {
        if (this.flatOverlay()) {
            g.fill(0, 0, W, H, 0xFF0C0D10);
        } else {
            this.hits.clear();
            this.onPhone = true;
            long t0 = System.nanoTime();

            try {
                if (HandPhone.handMode()) {
                    float[] m = debugPhoneMouse != null ? debugPhoneMouse : (Compat.phoneOpen() ? HandPhone.toPhone(this.lastMouseX, this.lastMouseY) : null);
                    HoverTips.Watch t = this.tips.begin(g, m == null ? Float.NaN : m[0], m == null ? Float.NaN : m[1], this.font()::width);
                    this.drawFrame(t, 0, 0, W, H);
                    this.tipText = this.tips.settle();
                } else {
                    this.drawFrame(g, 0, 0, W, H);
                }

                debugDrawMs = debugDrawMs * 0.9 + (System.nanoTime() - t0) / 1000000.0 * 0.1;
            } finally {
                this.onPhone = false;
            }
        }
    }

    private void drawFrame(Gfx g, int x0, int y0, int W, int H) {
        this.sx = x0 + 5;
        this.sy = y0 + 5;
        this.sw = W - 10;
        this.sh = H - 10;
        if (this.expandedCall() && !this.onPhone) {
            this.sx = 10;
            this.sy = 10;
            this.sw = g.width() - 20;
            this.sh = g.height() - 20;
            roundRect(g, this.sx - 1, this.sy - 1, this.sw + 2, this.sh + 2, 10, 0xFF4A4D55);
            roundRect(g, this.sx, this.sy, this.sw, this.sh, 10, 0xFF0B0F16);
            this.drawCall(g);
            this.drawToast(g);
        } else if (this.fullPhoto() && !this.onPhone) {
            this.drawFullPhoto(g);
        } else if (this.fullScreenVideo() && !this.onPhone) {
            this.drawFullVideo(g);
            this.drawToast(g);
        } else if (this.sidewaysVideo() && this.onPhone) {
            this.drawSidewaysVideo(g);
        } else {
            if (!this.onPhone) {
                this.drawCosmetics2D(g, x0, y0, W, H);
            }

            Gfx plain = g;
            Gfx ui = LightGfx.wrap(g, this.sw, this.sh, DARK_APPS.contains(this.app));
            if (this.app == PhoneUiBase.App.CAMERA) {
                g.fill(x0, y0, this.sx, y0 + H, 0xFF0B0B0F);
                g.fill(this.sx + this.sw, y0, x0 + W, y0 + H, 0xFF0B0B0F);
                g.fill(this.sx, y0, this.sx + this.sw, this.sy, 0xFF0B0B0F);
                g.fill(this.sx, this.sy + this.sh, this.sx + this.sw, y0 + H, 0xFF0B0B0F);
            } else {
                g.fill(x0, y0, x0 + W, y0 + H, 0xFF0B0B0F);
                ui.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, 0xFF0F0F13);
            }

            g = ui;
            Gfx page = ui;
            this.homeFrame();
            if (this.lockCovers()) {
                this.hits.clear();
            } else if (this.zoomingIn()) {
                this.drawZoomIn(page, () -> this.drawApp(page));
            } else {
                this.drawApp(page);
                this.drawZoomOut(page);
            }

            if (this.debugVolumeSheet) {
                Map<UUID, String> fake = new LinkedHashMap<>();
                fake.put(new UUID(1L, 1L), "Alex");
                fake.put(new UUID(1L, 2L), "Sam");
                this.drawVolumePanel(g, fake, this.sy + this.sh - 60);
            }

            this.drawStatusBar(g);
            int barW = this.sw / 3;
            g.fill(this.sx + (this.sw - barW) / 2, this.sy + this.sh - 5, this.sx + (this.sw + barW) / 2, this.sy + this.sh - 3, this.homeInk());
            this.hit(this.sx, this.sy + this.sh - 9, this.sx + this.sw, this.sy + this.sh, this::goHome);
            this.drawToast(g);
            this.drawMenu(g);
            this.drawPopup(g);
            if (this.lockShowing()) {
                Gfx over = plain;
                this.drawLock(over);
                if (this.locked()) {
                    this.drawStatusBar(over);
                }
            }
        }
    }

    private void drawApp(Gfx g) {
        switch (this.app) {
            case HOME:
                this.drawHome(g);
                break;
            case MESSAGES:
                this.drawMessages(g);
                break;
            case CHAT:
                this.drawChat(g);
                break;
            case CONTACTS:
                this.drawContacts(g);
                break;
            case PLAYERS:
                this.drawPlayers(g);
                break;
            case PHONE:
                this.drawPhoneApp(g);
                break;
            case CAMERA:
                this.drawCamera(g);
                break;
            case GALLERY:
                this.drawGallery(g);
                break;
            case GIFS:
                this.drawGifs(g);
                break;
            case EMOJI_ADD:
                this.drawEmojiAdd(g);
                break;
            case PHOTO:
                this.drawPhoto(g);
                break;
            case SETTINGS:
                this.drawSettings(g);
                break;
            case RINGTONES:
                this.drawRingtones(g);
                break;
            case CALL:
                this.drawCall(g);
                break;
            case NEW_GROUP:
                this.drawNewGroup(g);
                break;
            case GROUP_INFO:
                this.drawGroupInfo(g);
                break;
            case SHARE:
                this.drawShare(g);
                break;
            case SHARE_FRIEND:
                this.drawShareFriend(g);
                break;
            case BLOCKS:
                this.drawBlocks(g);
                break;
            case PERSON:
                this.drawPerson(g);
                break;
            case PROFILE:
                this.drawProfile(g);
                break;
            case STACKER:
                this.drawStacker(g);
                break;
            case STACKER_PLAY:
                this.drawStackerPlay(g);
                break;
            case STACKER_KEYS:
                this.drawStackerKeys(g);
                break;
            case STACKER_BATTLE:
                this.drawStackerBattle(g);
                break;
            case SHOP:
                this.drawShop(g);
                break;
            case BLOG:
                this.drawBlog(g);
                break;
            case BLOG_POST:
                this.drawBlogPost(g);
                break;
            case BLOG_WRITE:
                this.drawBlogWrite(g);
                break;
            case STREAM:
                this.drawStream(g);
                break;
            case STREAM_SETUP:
                this.drawStreamSetup(g);
                break;
            case VIDEOS:
            case VIDEO_CHANNEL:
                this.drawVideos(g);
                break;
            case VIDEO:
                this.drawVideo(g);
                break;
            case VIDEO_ACCOUNT:
                this.drawVideoAccount(g);
                break;
            case VIDEO_LIBRARY:
                this.drawVideoLibrary(g);
                break;
            case FACETIME:
                this.drawFaceTime(g);
                break;
            case YOUTUBE:
                this.drawTube(g);
                break;
            case YT_CHANNEL:
                this.drawTubeChannel(g);
                break;
            case YT_WATCH:
                this.drawTubeWatch(g);
                break;
            case YT_SHORTS:
                this.drawTubeShorts(g);
                break;
            case VIDEO_SHORTS:
                this.drawShorts(g);
                break;
            case WEB:
                this.drawWeb(g);
                break;
            case SNAKE:
                this.drawSnake(g);
                break;
            case GAMES:
                this.drawGames(g);
                break;
            case FLAP:
                this.drawFlap(g);
                break;
            case RUN:
                this.drawRun(g);
                break;
            case SIEGE:
                this.drawSiege(g);
                break;
            case CALC:
                this.drawCalc(g);
                break;
            case NOTES:
                this.drawNotes(g);
                break;
            case NOTE_EDIT:
                this.drawNoteEdit(g);
                break;
            case CLOCK:
                this.drawClock(g);
                break;
            case ALARM_EDIT:
                this.drawAlarmEdit(g);
                break;
            case ALARM_RING:
                this.drawAlarmRing(g);
                break;
            case HOME_EDIT:
                this.drawHomeEdit(g);
                break;
            case CHESS:
                this.drawChessMenu(g);
                break;
            case CHESS_PLAY:
                this.drawChessPlay(g);
                break;
            case DIGGER:
                this.drawDigger(g);
                break;
            case HOP:
                this.drawHopMenu(g);
                break;
            case HOP_PLAY:
                this.drawHopPlay(g);
                break;
            case MITCH:
                this.drawMitch(g);
                break;
            case MUSIC:
                this.drawMusic(g);
                break;
            case MUSIC_NOW:
                this.drawMusicNow(g);
                break;
            case WELCOME:
                this.drawWelcome(g);
                break;
            case MINE:
                this.drawMine(g);
                break;
            case MINE_EDIT:
                this.drawMineEdit(g);
                break;
            case SWEEPER:
                this.drawSweeper(g);
                break;
            case MITCH_GO:
                this.drawMitchGo(g);
                break;
            case MITCH_WATCH:
                this.drawMitchWatch(g);
                break;
            case MITCH_RULES:
                this.drawMitchRules(g);
                break;
            case REPORT:
                this.drawReport(g);
                break;
            case CHANNEL:
                this.drawChannel(g);
                break;
            case CHANNEL_EDIT:
                this.drawChannelEdit(g);
                break;
            case PIXEL:
                this.drawPixel(g);
                break;
            case PIXEL_POST:
                this.drawPixelPost(g);
                break;
            case PET:
                this.drawPet(g);
                break;
            case CONNECT4:
                this.drawConnect4Menu(g);
                break;
            case CONNECT4_PLAY:
                this.drawConnect4(g);
                break;
            case SKETCH:
                this.drawSketchMenu(g);
                break;
            case SKETCH_PLAY:
                this.drawSketch(g);
                break;
            case PURRZLE:
                this.drawCatGrid(g);
                break;
            case RHYTHM:
                this.drawRhythmMenu(g);
                break;
            case RHYTHM_PLAY:
                this.drawRhythmPlay(g);
                break;
            case RHYTHM_BOARD:
                this.drawRhythmBoard(g);
                break;
            case RHYTHM_KEYS:
                this.drawRhythmKeys(g);
                break;
            case CARDS:
                this.drawCards(g);
                break;
            case CARDS_PLAY:
                this.drawCardsPlay(g);
                break;
            case CARDS_DECK:
                this.drawCardsDeck(g);
                break;
            case CARDS_FRIENDS:
                this.drawCardsFriends(g);
                break;
            case ADMIN:
                this.drawAdmin(g);
                break;
            case ADMIN_REPORTS:
                this.drawAdminReports(g);
                break;
            case GOALS:
                this.drawGoals(g);
        }
    }

    private void drawStatusBar(Gfx g) {
        boolean overlay = this.app == PhoneUiBase.App.CAMERA || this.app == PhoneUiBase.App.CALL && ThePhoneMod.calls.video();
        if (overlay) {
            g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + 12, 1711276032);
        }

        int ink = this.locked() ? -1 : this.statusInk();
        CallManager calls = ThePhoneMod.calls;
        if (this.app != PhoneUiBase.App.CALL && calls.state() != CallManager.State.NONE) {
            String t = calls.state() == CallManager.State.ACTIVE ? (ThePhoneMod.relay.reconnecting ? "Reconnecting..." : duration(calls.seconds())) : clock();
            int pw = this.font().width(t) + 8;
            roundRect(g, this.sx + 4, this.sy + 1, pw, 10, 5, 0xFF34C759);
            g.text(t, this.sx + 8, this.sy + 2, -1);
            this.hit(this.sx, this.sy, this.sx + pw + 6, this.sy + 13, () -> this.go(PhoneUiBase.App.CALL));
        } else {
            g.text(clock(), this.sx + 8, this.sy + 2, ink);
        }

        int island = Math.max(10, Math.min(28, this.sw - 2 * (10 + this.font().width(clock()))));
        LightGfx.raw(g, () -> roundRect(g, this.sx + (this.sw - island) / 2, this.sy + 2, island, 8, 4, 0xFF000000));
        RelayClient.Status st = ThePhoneMod.relay.status;
        int bars = st == RelayClient.Status.ONLINE ? 4 : (st == RelayClient.Status.CONNECTING ? 2 : 0);
        int bx = this.sx + this.sw - 30;

        for (int i = 0; i < 4; i++) {
            int bh = 2 + i * 2;
            g.fill(bx + i * 3, this.sy + 10 - bh, bx + i * 3 + 2, this.sy + 10, i < bars ? ink : 1426063360 | ink & 0xFFFFFF);
        }

        g.fill(this.sx + this.sw - 16, this.sy + 4, this.sx + this.sw - 6, this.sy + 9, ink);
        g.fill(this.sx + this.sw - 6, this.sy + 5, this.sx + this.sw - 5, this.sy + 8, ink);
        if (ThePhoneMod.relay.reconnecting) {
            g.fill(this.sx, this.sy + 12, this.sx + this.sw, this.sy + 20, -578131456);
            this.centeredScaled(
                g, this.ellipsize(ThePhoneMod.relay.reconnectingText(), (int)((this.sw - 6) / 0.6F)), this.sx + this.sw / 2, this.sy + 13, 0.6F, -1
            );
        }
    }

    public void renderHud(Gfx g) {
        if (HandPhone.debugMarker != null) {
            int mx = Math.round(HandPhone.debugMarker[0]);
            int my = Math.round(HandPhone.debugMarker[1]);
            g.fill(mx - 4, my, mx + 5, my + 1, 0xFFFF2020);
            g.fill(mx, my - 4, mx + 1, my + 5, 0xFFFF2020);
        }

        boolean held = HandPhone.update() > 0.0F && HandPhone.visible() && ThePhoneMod.calls.state() != CallManager.State.NONE;
        if (HandPhone.visible()) {
            int[] size = phoneSize(g.height());
            Compat.renderPhoneScreen(size[0], size[1], pg -> this.renderOnPhone(pg, size[0], size[1]));
        }

        boolean ringing = (ThePhoneMod.calls.state() == CallManager.State.INCOMING || Alarms.ringing() != null) && !Compat.phoneOpen();
        this.notifications.render(g, ringing ? 36 : 0);
        if (this.covered && !HandPhone.handMode()) {
            this.render(g, -1, -1);
        } else if (!Compat.phoneOpen()) {
            this.drawStreamCorner(g);
            CallManager calls = ThePhoneMod.calls;
            long now = System.currentTimeMillis();
            if (this.hudHint != null && now < this.hudHintUntil) {
                int hw = this.font().width(this.hudHint) + 14;
                int hx = (g.width() - hw) / 2;
                int hy = g.height() - 64;
                roundRect(g, hx, hy, hw, 14, 7, -871033572);
                g.text(this.hudHint, hx + 7, hy + 3, -1);
            }

            int w = g.width();
            String key = ThePhoneMod.openKey.getTranslatedKeyMessage().getString();
            Alarms.Alarm alarm = Alarms.ringing();
            if (alarm != null && calls.state() != CallManager.State.INCOMING) {
                int bw = Math.min(180, w - 12);
                int bx = (w - bw) / 2;
                int by = 6;
                roundRect(g, bx, by, bw, 30, 10, -299230712);
                circle(g, bx + 15, by + 15, 9, 0xFFFF9F0A);
                Icons.centered(g, Icons.CLOCK, bx + 15, by + 15, 12.0F, -1);
                g.text(this.ellipsize(alarm.time() + "  " + (alarm.label.isEmpty() ? "Alarm" : alarm.label), bw - 34), bx + 29, by + 5, -1);
                g.textScaled(this.ellipsize("Press " + key + " to stop or snooze", (int)((bw - 34) / 0.75F)), bx + 29, by + 17, 0.75F, 0xFFFF9F0A);
            }

            if (calls.state() == CallManager.State.INCOMING) {
                int bw = Math.min(180, w - 12);
                int bx = (w - bw) / 2;
                int by = 6;
                roundRect(g, bx, by, bw, 30, 10, -300147678);
                if (calls.isGroup()) {
                    circle(g, bx + 15, by + 15, 9, avatarColor(calls.groupId()));
                    Icons.centered(g, Icons.GROUP, bx + 15, by + 15, 11.0F, -1);
                } else {
                    this.avatar(g, calls.ringPeer(), calls.ringPeerName(), bx + 15, by + 15, 9);
                }

                g.text(this.ellipsize(calls.title(), bw - 52), bx + 29, by + 5, -1);
                String kind = calls.isGroup()
                    ? calls.ringPeerName() + " started a group " + (calls.video() ? "video call" : "call")
                    : (calls.video() ? "Video call" : "Audio call");
                String hint = kind + " · press " + key + " to answer";
                g.textScaled(this.ellipsize(hint, (int)((bw - 52) / 0.75F)), bx + 29, by + 17, 0.75F, 0xFF34C759);
                circle(g, bx + bw - 15, by + 15, 9, 0xFF34C759);
                Icons.centered(g, calls.video() ? Icons.VIDEO : Icons.PHONE, bx + bw - 15, by + 15, 10.0F, -1);
            } else if (calls.state() != CallManager.State.NONE) {
                boolean active = calls.state() == CallManager.State.ACTIVE;
                UUID main = calls.focusOther();
                String who = active && calls.isGroup() && main != null ? calls.nameOf(main) + " - " : "";
                String label = active
                    ? who + calls.title() + "  " + (ThePhoneMod.relay.reconnecting ? "Reconnecting..." : duration(calls.seconds()))
                    : "Calling " + calls.title() + "...";
                if (AudioIO.muted) {
                    label = label + "  (muted)";
                }

                label = this.ellipsize(label, 170);
                int pw = this.font().width(label) + 20;
                int px = 6;
                int py = 6;
                if (!held && calls.video() && active && main != null && calls.view(main).prepare()) {
                    int vw = 96;
                    int vh = 128;
                    roundRect(g, px - 1, py - 1, vw + 2, vh + 2, 4, -1442840576);
                    cover(g, calls.view(main), px, py, vw, vh);
                    if (calls.isGroup()) {
                        g.fill(px, py + vh - 11, px + vw, py + vh, -2013265920);
                        g.textScaled(this.ellipsize(calls.nameOf(main), (int)((vw - 6) / 0.75F)), px + 3, py + vh - 9, 0.75F, -1);
                    }

                    py += vh + 4;
                }

                roundRect(g, px, py, pw, 13, 6, -300535778);
                circle(g, px + 8, py + 6, 3, main != null && calls.level(main) > 0.05F ? 0xFF7CFC9A : 0xFF34C759);
                g.text(label, px + 14, py + 3, -1);
            }

            if (this.toast != null && now < this.toastUntil) {
                String t = this.ellipsize(this.toast, w - 40);
                int tw = this.font().width(t) + 14;
                int tx = (w - tw) / 2;
                if (HandPhone.holdingOut() && HandPhone.visible()) {
                    int[] size = phoneSize(g.height());
                    float[] edge = HandPhone.toScreen(HandPhone.side() == HumanoidArm.LEFT ? size[0] : 0.0F, size[1] * 0.75F);
                    if (edge != null) {
                        tx = HandPhone.side() == HumanoidArm.LEFT
                            ? Math.max(tx, Math.min(w - tw - 4, Math.round(edge[0]) + 8))
                            : Math.min(tx, Math.max(4, Math.round(edge[0]) - 8 - tw));
                    }
                }

                roundRect(g, tx, g.height() - 70, tw, 14, 7, -585360350);
                this.centered(g, t, tx + tw / 2, g.height() - 67, -1);
            }
        }
    }

    record HomeApp(String key, String name, String[] glyph, int color, PhoneUiBase.App app, String near) {
        HomeApp(String key, String name, String[] glyph, int color, PhoneUiBase.App app) {
            this(key, name, glyph, color, app, null);
        }

        boolean dark() {
            return this.app == PhoneUiBase.App.NOTES;
        }
    }
}
