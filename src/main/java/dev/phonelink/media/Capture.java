package dev.phonelink.media;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Window;
import dev.phonelink.Config;
import dev.phonelink.HandPhone;
import dev.phonelink.Perf;
import dev.phonelink.PhoneLink;
import dev.phonelink.call.CallManager;
import dev.phonelink.call.VideoPace;
import dev.phonelink.compat.Compat;
import dev.phonelink.compat.PhoneSounds;
import dev.phonelink.games.Rewards;
import dev.phonelink.live.Mitch;
import dev.phonelink.proto.Proto;
import dev.phonelink.video.Recorder;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class Capture {
    private static final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod capture");
        t.setDaemon(true);
        return t;
    });
    public static final int[] PHOTO_LONG = new int[]{3840, 2560, 1920, 0};
    public static final String[] PHOTO_NAMES = new String[]{"4K", "1440p", "1080p", "Window"};
    public static final float AUTO_FOV = 76.0F;
    public static final float MAX_ZOOM = 8.0F;
    private static boolean photoArmed;
    private static long nextLive;
    private static volatile long lastSent;
    public static volatile int framesDone;
    public static long flashUntil;
    private static boolean selfie;
    // true during the extra world pass for the camera
    public static boolean selfiePass;
    public static boolean frontPass;
    private static boolean photoPass;
    private static CameraType passRestoreType;
    private static int[] passRestoreSize;
    public static final Images.LiveTexture selfView = new Images.LiveTexture("self_view", true);
    private static float extraMs = 6.0F;
    private static float zoom = 1.0F;
    private static volatile boolean frameErrorLogged;
    private static long passStart;
    private static int selfiePasses;
    public static volatile float debugSelfieFov;
    public static double[] debugCamera;
    public static float[] RUN_FRONT = new float[]{2.2F, 0.35F, 0.25F};
    private static float runBlend;
    private static long runBlendAt;
    public static volatile float[] debugAim;

    private Capture() {
    }

    public static boolean selfie() {
        return selfie;
    }

    public static void setSelfie(boolean on) {
        if (on != selfie) {
            selfie = on;
            zoom = 1.0F;
            CameraFeed.flush();
            selfView.clear();
        }
    }

    public static float zoom() {
        return zoom;
    }

    public static void setZoom(float z) {
        zoom = Math.max(1.0F, Math.min(MAX_ZOOM, z));
    }

    public static void takePhoto() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null) {
            photoArmed = true;
        }
    }

    public static int photoSize() {
        return Math.max(0, Math.min(PHOTO_LONG.length - 1, Config.num("camera.size", 0)));
    }

    public static boolean armOut() {
        if (!selfie) {
            return false;
        }

        CallManager calls = PhoneLink.calls;
        boolean callCam = calls.state() != CallManager.State.NONE && calls.video() && calls.cameraOn() && !calls.sharing();
        return callCam || PhoneLink.ui().inCameraApp();
    }

    public static boolean armOutOnBody() {
        return armOut() && (selfiePass || !Minecraft.getInstance().options.getCameraType().isFirstPerson());
    }

    private static boolean cameraOpen() {
        CallManager calls = PhoneLink.calls;
        boolean callCam = calls.state() != CallManager.State.NONE && calls.video() && calls.cameraOn() && !calls.sharing();
        return callCam || PhoneLink.ui().inCameraApp() || Mitch.streaming() || Recorder.recording();
    }

    private static boolean needsExtra() {
        // Shader packs draw hands with the world, which would put the phone in its own picture
        return selfie || !Minecraft.getInstance().options.getCameraType().isFirstPerson() || Shaders.active();
    }

    private static float liveRate() {
        float want = Recorder.recording() ? Math.max(30, Recorder.spec().fps()) : Math.max(Config.videoFps, Config.num("camera.fps", 60));
        // cap the second pass at about a third of the frame time
        return needsExtra() ? Math.min(want, Math.max(10.0F, 350.0F / Math.max(1.0F, extraMs))) : want;
    }

    private static boolean liveDue() {
        return cameraOpen() && !CameraFeed.busy() && System.nanoTime() >= nextLive - 1_500_000L;
    }

    private static void markLive() {
        long now = System.nanoTime();
        long step = (long)(1.0E9 / liveRate());
        nextLive = now - nextLive > step ? now + step : nextLive + step;
    }

    public static boolean wantSelfieFrame() {
        Minecraft mc = Minecraft.getInstance();
        return !selfiePass && mc.level != null && mc.getCameraEntity() != null && (photoArmed || needsExtra() && liveDue());
    }

    public static int debugSelfiePasses() {
        return selfiePasses;
    }

    public static float fov(float game) {
        if (!selfiePass) {
            return game;
        }

        float f = frontPass ? (Config.selfieFov > 0 ? Config.selfieFov : AUTO_FOV) : game;
        if (zoom > 1.0F && (photoPass || frontPass)) {
            f = (float)Math.toDegrees(2.0 * Math.atan(Math.tan(Math.toRadians(f) / 2.0) / zoom));
        }

        if (frontPass) {
            debugSelfieFov = f;
        }

        return f;
    }

    public static void beginSelfiePass() {
        selfiePasses++;
        Perf.selfieBegin();
        Minecraft mc = Minecraft.getInstance();
        passStart = System.nanoTime();
        photoPass = photoArmed;
        selfiePass = true;
        frontPass = selfie;
        passRestoreType = mc.options.getCameraType();
        mc.gameRenderer.setRenderBlockOutline(false);
        if (!frontPass) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }

        if (photoPass) {
            photoArmed = false;
            int size = PHOTO_LONG[photoSize()];
            if (size > 0) {
                Window win = mc.getWindow();
                RenderTarget target = Compat.mainTarget();
                int[] was = new int[]{win.getWidth(), win.getHeight()};
                int side = size * 9 / 16;
                int w = Config.photoPortrait ? side : size;
                int h = Config.photoPortrait ? size : side;
                win.setWidth(w);
                win.setHeight(h);
                target.resize(w, h);
                passRestoreSize = was;
            }
        } else {
            markLive();
        }
    }

    public static void endSelfiePass() {
        Minecraft mc = Minecraft.getInstance();
        if (passRestoreSize != null) {
            mc.getWindow().setWidth(passRestoreSize[0]);
            mc.getWindow().setHeight(passRestoreSize[1]);
            Compat.mainTarget().resize(passRestoreSize[0], passRestoreSize[1]);
            passRestoreSize = null;
        }

        mc.options.setCameraType(passRestoreType);
        mc.gameRenderer.setRenderBlockOutline(true);
        selfiePass = false;
        frontPass = false;
        Perf.selfieEnd();
        if (!photoPass) {
            extraMs = extraMs * 0.9F + (float)(System.nanoTime() - passStart) / 1000000.0F * 0.1F;
        }

        photoPass = false;
    }

    public static void onSelfieRendered() {
        if (photoPass) {
            develop();
        }
    }

    public static void onWorldDrawn() {
        if (selfiePass) {
            if (!photoPass) {
                live();
            }
        } else if (!cameraOpen()) {
            CameraFeed.rest();
        } else if (!needsExtra() && liveDue()) {
            markLive();
            live();
        }
    }

    private static void develop() {
        flashUntil = System.currentTimeMillis() + 180L;
        boolean portrait = Config.photoPortrait;
        boolean front = frontPass;
        Compat.takeScreenshot(img -> worker.execute(() -> {
            BufferedImage photo;

            try {
                photo = Images.fromNative(img, 4096, 4096);
            } finally {
                img.close();
            }

            Photos.savePhoto(portrait ? portraitCrop(photo) : photo);
            Rewards.count("photos");
            if (front) {
                Rewards.count("selfies");
            }
        }));
        PhoneSounds.play(PhoneSounds.Kind.UNLOCK);
    }

    private static void live() {
        long t0 = System.nanoTime();

        try {
            List<CameraFeed.Sink> sinks = new ArrayList<>();
            if (Recorder.due()) {
                Recorder.markRequested();
                sinks.add(new CameraFeed.Sink(Recorder.width(), Recorder.height(), Recorder::add));
            }

            CallManager calls = PhoneLink.calls;
            long callId = calls.callId();
            boolean send = calls.state() == CallManager.State.ACTIVE && calls.video() && calls.cameraOn() && !calls.sharing();
            boolean live = Mitch.streaming();
            Config.VideoQuality chosen = calls.effectiveQuality();
            Config.VideoQuality q = VideoPace.size(chosen);
            boolean app = PhoneLink.ui().inCameraApp();
            int w = app ? 540 : q.width;
            int h = app ? 960 : q.height;
            sinks.add(new CameraFeed.Sink(w, h, px -> {
                selfView.setArgb(px, w, h);
                framesDone++;
            }));
            long now = System.currentTimeMillis();
            if ((send || live) && now - lastSent >= 1000L / Math.max(1, Config.videoFps) - 4L && VideoPace.room()) {
                lastSent = now;
                sinks.add(new CameraFeed.Sink(q.width, q.height, px -> send(px, q.width, q.height, chosen, chosen.jpegQuality, callId, send, live)));
            }

            CameraFeed.grab(Compat.mainTarget(), 9.0F / 16.0F, frontPass ? 1.0F : zoom, sinks);
        } finally {
            Perf.capture(System.nanoTime() - t0);
        }
    }

    // Includes HUD and phone, used for screen sharing
    public static void onScreenDrawn() {
        CallManager calls = PhoneLink.calls;
        long now = System.currentTimeMillis();
        if (calls.sharing() && !CameraFeed.busy() && now - lastSent >= 1000L / Math.max(1, Math.min(30, Config.videoFps)) - 4L && VideoPace.room()) {
            lastSent = now;
            long callId = calls.callId();
            Config.VideoQuality q = calls.participants().size() > 2 ? Config.VideoQuality.HIGH : Config.VideoQuality.ULTRA;
            int w = q.height;
            int h = q.width;
            CameraFeed.grab(Compat.mainTarget(), 16.0F / 9.0F, 1.0F, List.of(new CameraFeed.Sink(w, h, px -> {
                selfView.setArgb(px, w, h);
                framesDone++;
                send(px, w, h, q, 0.7F, callId, true, false);
            })));
        }
    }

    private static void send(int[] px, int w, int h, Config.VideoQuality chosen, float quality, long callId, boolean call, boolean live) {
        try {
            byte[] jpeg = Images.jpeg(Images.fromArgb(px, w, h), VideoPace.sharpness(quality));
            VideoPace.sent(jpeg.length, quality, chosen);
            if (call) {
                PhoneLink.relay.sendVideo(Proto.w().l(callId).b(jpeg).done());
            }

            if (live) {
                Mitch.sendFrame(jpeg);
            }
        } catch (Exception e) {
            if (!frameErrorLogged) {
                PhoneLink.LOG.warn("The Phone Mod video frame failed", e);
            }

            frameErrorLogged = true;
        }
    }

    static BufferedImage portraitCrop(BufferedImage img) {
        int h = img.getHeight();
        int w = Math.min(img.getWidth(), Math.round(h * 9 / 16.0F));
        BufferedImage out = new BufferedImage(w, h, 1);
        Graphics2D g = out.createGraphics();
        g.drawImage(img, 0, 0, w, h, (img.getWidth() - w) / 2, 0, (img.getWidth() - w) / 2 + w, h, null);
        g.dispose();
        return out;
    }

    public static double[] debugCameraPose(Entity e, float partialTick) {
        Vec3 eye = e.getEyePosition(partialTick);
        double x = eye.x + debugCamera[0];
        double y = eye.y + debugCamera[1];
        double z = eye.z + debugCamera[2];
        double dx = eye.x - x;
        double dy = eye.y - 0.45 - y;
        double dz = eye.z - z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        return new double[]{x, y, z, Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, horiz))};
    }

    public static float selfieReach() {
        return fromHand() ? Math.max(0.3F, HandPhone.frontCamera()[0].length()) : Config.selfieDistance;
    }

    public static boolean fromHand() {
        return Config.selfieFromHand && HandPhone.visible();
    }

    private static float runBlend(Entity e) {
        boolean want = Config.selfieRunFront && e.isSprinting();
        long now = System.nanoTime();
        float dt = runBlendAt == 0L ? 0.0F : Math.min(0.1F, (float)(now - runBlendAt) / 1.0E9F);
        runBlendAt = now;
        runBlend = want ? Math.min(1.0F, runBlend + dt * 2.5F) : Math.max(0.0F, runBlend - dt * 2.5F);
        float u = runBlend;
        return u * u * (3.0F - 2.0F * u);
    }

    private static Vec3 outOfWalls(Entity e, Vec3 eye, Vec3 want) {
        double far = want.distanceTo(eye);
        if (far < 0.01) {
            return want;
        }

        BlockHitResult hit = e.level().clip(new ClipContext(eye, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, e));
        if (hit.getType() == HitResult.Type.MISS) {
            return want;
        }

        double d = Math.min(far, Math.max(0.35, hit.getLocation().distanceTo(eye) - 0.12));
        return eye.add(want.subtract(eye).scale(d / far));
    }

    public static double[] selfiePose(Entity e, float partialTick) {
        Vec3 eye = e.getEyePosition(partialTick);
        float yaw = e.getViewYRot(partialTick);
        float pitch = e.getViewXRot(partialTick);
        Vec3 look = e.getViewVector(partialTick);
        float[] aim = debugAim;
        if (aim != null && e == Minecraft.getInstance().player) {
            double ay = Math.toRadians(yaw + aim[0]);
            return new double[]{eye.x - Math.sin(ay) * aim[2], eye.y + aim[3], eye.z + Math.cos(ay) * aim[2], yaw + aim[0], aim[1]};
        }

        if (e == Minecraft.getInstance().player) {
            Vector3f[] front = HandPhone.frontCamera();
            Vector3f at = new Vector3f(front[0]);
            float len = at.length();
            if (!fromHand() && len > 0.001F) {
                at.mul(Config.selfieDistance / len);
            }

            double yr = Math.toRadians(yaw);
            double pr = Math.toRadians(pitch);
            double fx = look.x;
            double fy = look.y;
            double fz = look.z;
            double rx = -Math.cos(yr);
            double ry = 0.0;
            double rz = -Math.sin(yr);
            double ux = ry * fz - rz * fy;
            double uy = rz * fx - rx * fz;
            double uz = rx * fy - ry * fx;
            if (uy < 0.0) {
                ux = -ux;
                uy = -uy;
                uz = -uz;
            }

            double x = eye.x + rx * at.x + ux * at.y + fx * -at.z;
            double y = eye.y + ry * at.x + uy * at.y + fy * -at.z;
            double z = eye.z + rz * at.x + uz * at.y + fz * -at.z;
            float run = runBlend(e);
            if (run > 0.0F) {
                double fl = Math.sqrt(look.x * look.x + look.z * look.z);
                double hx = fl < 1.0E-4 ? -Math.sin(yr) : look.x / fl;
                double hz = fl < 1.0E-4 ? Math.cos(yr) : look.z / fl;
                double ax = eye.x + hx * RUN_FRONT[0] + rx * RUN_FRONT[2];
                double ay = eye.y + RUN_FRONT[1];
                double az = eye.z + hz * RUN_FRONT[0] + rz * RUN_FRONT[2];
                x += (ax - x) * run;
                y += (ay - y) * run;
                z += (az - z) * run;
            }

            Vec3 clear = outOfWalls(e, eye, new Vec3(x, y, z));
            x = clear.x;
            y = clear.y;
            z = clear.z;
            double dx = eye.x - x;
            double dy = eye.y - y;
            double dz = eye.z - z;
            double horiz = Math.sqrt(dx * dx + dz * dz);
            return new double[]{x, y, z, Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, horiz))};
        } else {
            double yr = Math.toRadians(yaw);
            double rx = -Math.cos(yr);
            double rz = -Math.sin(yr);
            boolean rightHanded = !(e instanceof Player p && p.getMainArm() != HumanoidArm.RIGHT);
            double side = rightHanded ? -0.32 : 0.32;
            double x = eye.x + look.x * 1.15 + rx * side;
            double y = eye.y + look.y * 1.15 - 0.18;
            double z = eye.z + look.z * 1.15 + rz * side;
            double dx = eye.x - x;
            double dy = eye.y - y;
            double dz = eye.z - z;
            double horiz = Math.sqrt(dx * dx + dz * dz);
            double camYaw = Math.toDegrees(Math.atan2(-dx, dz));
            double camPitch = -Math.toDegrees(Math.atan2(dy, horiz));
            return new double[]{x, y, z, camYaw, camPitch};
        }
    }
}
