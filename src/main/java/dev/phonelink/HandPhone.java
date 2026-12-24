package dev.phonelink;

import com.mojang.blaze3d.platform.Window;
import dev.phonelink.call.CallManager;
import dev.phonelink.compat.Compat;
import dev.phonelink.media.Capture;
import dev.phonelink.ui.PhoneUi;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class HandPhone {
    private static final HandMotion MOTION = new HandMotion();
    private static long lastNanos;
    private static float lastYaw = Float.NaN;
    private static float lastPitch;
    private static float spin;
    private static final double HAND_TAN = Math.tan(Math.toRadians(35.0));
    public static final float SCALE = 0.75F;
    public static final float FACE_X = 0.1875F;
    public static final float FACE_Y = 0.375F;
    public static final float FACE_Z = 0.03125F;
    private static long inspectAt;
    public static boolean out;
    public static boolean away;
    private static boolean wasSelfieCall;
    private static boolean wasOnCall;
    private static boolean wasHoldable;
    public static boolean preview;
    private static boolean carried;
    // Where PixelPhone holds a phone: y, z, yaw, pitch, roll, size
    public static float[] HELD = new float[]{-0.24F, -0.78F, -12.0F, -8.0F, 4.0F, 1.04F};
    public static float HELD_ARM = 1.0F;
    public static float[] BEHIND = new float[]{0.0F, 0.0F, -1.0F};
    public static float[] ARM_TILT = new float[]{0.0F, 0.0F};
    public static float FIST_X = 0.735F;
    public static float FIST_Y = -0.479F;
    public static float FIST_Z = -1.138F;
    private static boolean inHands;
    private static boolean bobbed;
    private static final Matrix4f BOB_BEFORE = new Matrix4f();
    private static final Matrix4f BOB_AFTER = new Matrix4f();
    private static volatile float zoomK = 1.0F;
    private static boolean zoomifyMissing;
    private static Method zoomDivisor;
    private static Method affectHand;
    private static Method entryGet;
    private static Object zoomSettings;
    public static boolean drawingArm;
    private static final float RAISED_ARM_ALPHA = 0.35F;
    public static final int ARM_ORDER = 1000;
    private static Vector3f c00;
    private static Vector3f c10;
    private static Vector3f c01;
    public static int drawCount;
    public static boolean debugTrace;
    public static float[] debugMarker;

    private HandPhone() {
    }

    public static boolean enabled() {
        if (Config.handPhone != Config.HandPhone.OFF && !Compat.phoneScreenBroken()) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (p == null || mc.level == null) {
                return false;
            }

            if (p.isSpectator()) {
                return false;
            }

            if (mc.options.getCameraType().isFirstPerson() && !Compat.isHudHidden()) {
                if (p.isUsingItem() && p.getUsedItemHand() == InteractionHand.OFF_HAND) {
                    return false;
                }

                PhoneUi ui = PhoneLink.ui();
                return !ui.fullScreenCall();
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    public static void inspect() {
        if (enabled()) {
            inspectAt = System.currentTimeMillis();
        }
    }

    public static float inspecting() {
        if (inspectAt == 0L) {
            return -1.0F;
        }

        float u = (float)(System.currentTimeMillis() - inspectAt) / 1000.0F / HandMotion.INSPECT_SECS;
        if (!(u >= 1.0F) && enabled()) {
            return u;
        }

        inspectAt = 0L;
        return -1.0F;
    }

    private static float[] inspectPose(float u, float[] from) {
        float s = side() == HumanoidArm.LEFT ? -1.0F : 1.0F;
        float k = HandMotion.held(u);
        float t = HandMotion.turns(u);
        float lean = (float)Math.sin(t * Math.PI * 2.0);
        float[] show = new float[]{s * 0.12F, -0.02F, -0.86F, -s * 6.0F, 5.0F - 9.0F * (float)Math.sin(t * Math.PI), s * 7.0F * lean, 1.0F};
        return mix(from, show, k);
    }

    private static float target() {
        if (!enabled()) {
            return 0.0F;
        } else if (inspecting() >= 0.0F && !Compat.phoneOpen()) {
            return 1.0F;
        } else if (Compat.phoneOpen() || PhoneLink.ui().covered()) {
            return preview ? 1.0F : 2.0F;
        } else if (away && holdable()) {
            return 0.0F;
        } else if (holdingOut()) {
            return 1.0F;
        } else if (Config.handPhone == Config.HandPhone.ALWAYS) {
            return 1.0F;
        } else {
            return PhoneLink.calls.state() != CallManager.State.NONE ? 1.0F : 0.0F;
        }
    }

    public static boolean onCall() {
        return PhoneLink.calls.state() != CallManager.State.NONE;
    }

    public static boolean holdable() {
        return onCall()
            || carried && canHoldOut()
            || PhoneLink.ui().showingStreamChat()
            || Config.handPhone == Config.HandPhone.ALWAYS
            || (PhoneLink.ui().watchingVideo() || PhoneLink.ui().watchingStream()) && canHoldOut();
    }

    public static void carry() {
        if (canHoldOut() && enabled()) {
            carried = true;
            wasHoldable = true;
        }
    }

    public static void enteredWorld() {
        carried = false;
        out = Config.handPhone == Config.HandPhone.ALWAYS;
        away = false;
    }

    public static boolean selfieCall() {
        return PhoneLink.calls.state() != CallManager.State.NONE && PhoneLink.calls.video() && Capture.selfie();
    }

    public static boolean canHoldOut() {
        return Config.phoneSize == Config.PhoneSize.SMALL && Config.handPhone != Config.HandPhone.OFF;
    }

    public static boolean holdingOut() {
        return out && !away && canHoldOut() && enabled() && holdable();
    }

    public static boolean takeOut() {
        if (!enabled() || !holdable()) {
            return false;
        }

        if (!canHoldOut()) {
            away = false;
            return false;
        }

        if (holdingOut()) {
            return false;
        }

        out = true;
        away = false;
        return true;
    }

    public static boolean onEscape() {
        Minecraft mc = Minecraft.getInstance();
        if (holdable() && !away && enabled() && !Compat.phoneOpen() && mc.level != null && mc.isWindowActive()) {
            putAway();
            return true;
        } else {
            return false;
        }
    }

    public static void putAway() {
        out = false;
        carried = false;
        away = holdable();
    }

    public static void backOut() {
        out = true;
        away = false;
    }

    private static HandMotion.Mode mode() {
        float t = target();
        if (t <= 0.0F) {
            return HandMotion.Mode.HIDDEN;
        } else if (t >= 2.0F) {
            return HandMotion.Mode.OPEN;
        } else {
            return canHoldOut() ? HandMotion.Mode.HELD : HandMotion.Mode.LOWERED;
        }
    }

    public static float update() {
        if (Capture.selfiePass) {
            return MOTION.raised();
        }

        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0.0F : Math.min(0.1F, (float)(now - lastNanos) / 1.0E9F);
        lastNanos = now;
        boolean sc = selfieCall();
        boolean call = onCall();
        boolean hold = holdable();
        if (call && !wasOnCall) {
            backOut();
        }

        if (sc && !wasSelfieCall) {
            backOut();
        }

        if (hold && !wasHoldable && !call) {
            backOut();
        }

        if (!hold && wasHoldable) {
            out = false;
            away = false;
        }

        wasSelfieCall = sc;
        wasOnCall = call;
        wasHoldable = hold;
        LocalPlayer p = Minecraft.getInstance().player;
        if (!enabled() || p == null) {
            MOTION.vanish();
            lastYaw = Float.NaN;
            return 0.0F;
        }

        float yaw = p.getYRot();
        float pitch = p.getXRot();
        float turnYaw = Float.isNaN(lastYaw) ? 0.0F : clamp(net.minecraft.util.Mth.wrapDegrees(yaw - lastYaw), 15.0F);
        float turnPitch = Float.isNaN(lastYaw) ? 0.0F : clamp(pitch - lastPitch, 15.0F);
        lastYaw = yaw;
        lastPitch = pitch;
        HandMotion.Mode mode = mode();
        float[] rest = pose(mode);
        float u = inspecting();
        if (u >= 0.0F) {
            float s = side() == HumanoidArm.LEFT ? -1.0F : 1.0F;
            spin = s * 360.0F * HandMotion.turns(u);
            rest = inspectPose(u, rest);
        } else if (spin != 0.0F) {
            MOTION.unwind(Math.abs(spin) > 180.0F ? Math.signum(spin) * 360.0F : 0.0F);
            spin = 0.0F;
        }

        float speed = p.isPassenger() || !p.onGround() ? 0.0F : (float)p.getDeltaMovement().horizontalDistance();
        MOTION.update(dt, mode, pose(HandMotion.Mode.HIDDEN), rest, PhoneLink.ui().sidewaysVideo(), spin, turnYaw, turnPitch, speed, Config.steadyPhone ? 0.35F : 1.0F);
        return MOTION.raised();
    }

    private static float clamp(float v, float most) {
        return Math.max(-most, Math.min(most, v));
    }

    public static float debugPos() {
        return MOTION.raised();
    }

    public static boolean noVignette() {
        return Compat.phoneOpen() || visible();
    }

    public static boolean visible() {
        return !MOTION.gone() && enabled();
    }

    public static boolean handMode() {
        return enabled();
    }

    public static HumanoidArm side() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p == null ? HumanoidArm.LEFT : p.getMainArm().getOpposite();
    }

    private static float distance() {
        return switch (Config.phoneDistance) {
            case CLOSE -> 0.44F;
            case NORMAL -> 0.52F;
            case FAR -> 0.62F;
        };
    }

    private static float heightOffset() {
        return switch (Config.phoneHeight) {
            case LOW -> -0.07F;
            case MIDDLE -> 0.0F;
            case HIGH -> 0.06F;
        };
    }

    public static float outX() {
        float o = Config.phoneOffset;
        Window w = Minecraft.getInstance().getWindow();
        float aspect = (float)w.getWidth() / Math.max(1, w.getHeight()) / (16.0F / 9.0F);
        return (o <= 0.6F ? 0.08F + 0.9F * o : 0.62F + 0.3F * (o - 0.6F)) * Math.max(0.55F, Math.min(1.35F, aspect));
    }

    // x, y, z, yaw, pitch, roll, size
    private static float[] pose(HandMotion.Mode which) {
        float s = side() == HumanoidArm.LEFT ? -1.0F : 1.0F;
        float d = distance();

        return switch (which) {
            case LOWERED -> new float[]{s * 0.28F, -0.3F, -0.5F, -s * 12.0F, -42.0F, 0.0F, 1.0F};
            case HELD -> {
                float far = switch (Config.phoneDistance) {
                    case CLOSE -> 0.0F;
                    case NORMAL -> 0.1F;
                    case FAR -> 0.22F;
                };
                yield new float[]{s * outX(), HELD[0] + heightOffset(), HELD[1] - far, s * HELD[2], HELD[3], s * HELD[4], HELD[5]};
            }
            case OPEN -> new float[]{s * 0.42F * d, heightOffset(), -d, -s * 12.0F, -3.0F, 0.0F, 1.0F};
            case HIDDEN -> new float[]{s * (canHoldOut() ? outX() * 0.8F : 0.28F), -1.35F, -0.75F, -s * 4.0F, -38.0F, s * 8.0F, 1.0F};
        };
    }

    private static float[] mix(float[] a, float[] b, float t) {
        float[] r = new float[a.length];

        for (int i = 0; i < a.length; i++) {
            r[i] = a[i] + (b[i] - a[i]) * t;
        }

        return r;
    }

    private static Matrix4f matrix(float[] q, float sideways) {
        return new Matrix4f()
            .translation(q[0], q[1], q[2])
            .rotateY((float)Math.toRadians(q[3]))
            .rotateX((float)Math.toRadians(q[4]))
            .rotateZ((float)Math.toRadians(q[5] + 90.0F * sideways))
            .scale(0.75F * q[6])
            .translate(0.0F, 0.0F, -0.03125F);
    }

    private static float[] now() {
        return MOTION.pose(Config.sidewaysMiddle);
    }

    public static float[] tilt() {
        float[] q = now();
        return new float[]{q[5] + 90.0F * q[7], q[4]};
    }

    public static Matrix4f phoneMatrix() {
        float[] q = now();
        return matrix(q, q[7]);
    }

    public static Matrix4f armMatrix() {
        float s = side() == HumanoidArm.LEFT ? -1.0F : 1.0F;
        float up = MOTION.raised();
        float held = canHoldOut() ? Math.max(0.0F, Math.min(1.0F, 2.0F - up)) : 0.0F;
        float k = 1.0F + (HELD_ARM - 1.0F) * held;
        float b = Math.max(0.0F, Math.min(1.0F, MOTION.sideways()));
        Vector3f corner = new Vector3f(s * 0.1875F * (1.25F - 0.1F * held), -0.375F * (1.0F - 0.1F * held), -0.0625F);
        Vector3f behind = new Vector3f(BEHIND[0], BEHIND[1], BEHIND[2]);
        float[] q = now();
        float turned = (float)Math.toRadians(net.minecraft.util.Mth.wrapDegrees(spin));
        Matrix4f m = matrix(q, q[7]);
        if (spin != 0.0F) {
            m = m.rotateY(-turned);
        }

        Vector3f grip = m.transformPosition(corner.lerp(behind, HandMotion.ease(b)));
        return new Matrix4f()
            .translation(grip.x, grip.y, grip.z)
            .rotateX((float)Math.toRadians(ARM_TILT[0] * b))
            .rotateZ((float)Math.toRadians(s * ARM_TILT[1] * b))
            .scale(k)
            .translate(-s * FIST_X, -FIST_Y, -FIST_Z);
    }

    public static void handPass(boolean start) {
        inHands = start;
        if (start) {
            bobbed = false;
        }
    }

    public static void bobBefore(Matrix4f m) {
        if (inHands) {
            BOB_BEFORE.set(m);
        }
    }

    public static void bobAfter(Matrix4f m) {
        if (inHands) {
            BOB_AFTER.set(m);
            bobbed = true;
        }
    }

    public static Matrix4f steady(Matrix4f base) {
        float k = zoomCompensation();
        zoomK = k;
        Matrix4f m = Config.steadyPhone && bobbed ? new Matrix4f(BOB_BEFORE).mul(new Matrix4f(BOB_AFTER).invert()).mul(base) : base;
        return k == 1.0F ? m : new Matrix4f().scale(1.0F / k, 1.0F / k, 1.0F).mul(m);
    }

    private static float zoomCompensation() {
        if (zoomifyMissing) {
            return 1.0F;
        }

        try {
            if (zoomDivisor == null) {
                if (!FabricLoader.getInstance().isModLoaded("zoomify")) {
                    zoomifyMissing = true;
                    return 1.0F;
                }

                zoomDivisor = Class.forName("dev.isxander.zoomify.Zoomify").getMethod("getZoomDivisor", float.class);
                Class<?> settings = Class.forName("dev.isxander.zoomify.config.ZoomifySettings");
                zoomSettings = settings.getField("Companion").get(null);
                affectHand = zoomSettings.getClass().getMethod("getAffectHandFov");
                entryGet = Class.forName("dev.isxander.yacl3.config.v3.ConfigEntry").getMethod("get");
            }

            if (!Boolean.TRUE.equals(entryGet.invoke(affectHand.invoke(zoomSettings)))) {
                return 1.0F;
            }

            float d = (Float)zoomDivisor.invoke(null, Compat.partialTick());
            return d > 1.0001F && !Float.isInfinite(d) ? (float)(HAND_TAN / Math.tan(Math.atan(HAND_TAN) / d)) : 1.0F;
        } catch (Throwable t) {
            zoomifyMissing = true;
            return 1.0F;
        }
    }

    public static float debugZoomK() {
        return zoomK;
    }

    private static double handTan() {
        return HAND_TAN / zoomK;
    }

    public static float armAlpha() {
        if (Config.handArm == 1) {
            return 0.35F;
        } else if (Config.handArm == 2) {
            return 1.0F;
        }

        float t = Math.max(0.0F, Math.min(1.0F, MOTION.raised() - 1.0F));
        return 1.0F - 0.65F * t;
    }

    public static int armColor() {
        return Math.round(armAlpha() * 255.0F) << 24 | 16777215;
    }

    public static boolean fadeArm() {
        return drawingArm && armAlpha() < 0.999F;
    }

    public static Vector3f debugCorner() {
        return c00 == null ? null : new Vector3f(c00);
    }

    public static boolean skipHandThisPass() {
        return Capture.selfiePass;
    }

    public static void drawnAt(Matrix4f m) {
        if (!Capture.selfiePass) {
            drawCount++;
            c00 = m.transformPosition(new Vector3f(-0.1875F, 0.375F, 0.03125F));
            c10 = m.transformPosition(new Vector3f(0.1875F, 0.375F, 0.03125F));
            c01 = m.transformPosition(new Vector3f(-0.1875F, -0.375F, 0.03125F));
        }
    }

    public static float[] toPhone(double gx, double gy) {
        if (c00 == null) {
            return null;
        }

        Window w = Minecraft.getInstance().getWindow();
        float aspect = (float)w.getWidth() / Math.max(1, w.getHeight());
        float nx = (float)(2.0 * gx / w.getGuiScaledWidth() - 1.0);
        float ny = (float)(1.0 - 2.0 * gy / w.getGuiScaledHeight());
        Vector3f dir = new Vector3f((float)(nx * handTan() * aspect), (float)(ny * handTan()), -1.0F);
        Vector3f a = new Vector3f(c10).sub(c00);
        Vector3f b = new Vector3f(c01).sub(c00);
        Vector3f n = new Vector3f(a).cross(b);
        float dn = dir.dot(n);
        if (Math.abs(dn) < 1.0E-6F) {
            return null;
        }

        float t = c00.dot(n) / dn;
        if (t <= 0.0F) {
            return null;
        }

        Vector3f hit = dir.mul(t).sub(c00);
        float u = hit.dot(a) / a.lengthSquared();
        float v = hit.dot(b) / b.lengthSquared();
        if (debugTrace) {
            PhoneLink.LOG.info("[selftest] trace: c00={} c10={} c01={} dir={} t={} u={} v={}", new Object[]{c00, c10, c01, dir, t, u, v});
        }

        if (!(u < -0.03F) && !(u > 1.03F) && !(v < -0.03F) && !(v > 1.03F)) {
            int[] size = PhoneUi.phoneSize(w.getGuiScaledHeight());
            return new float[]{u * size[0], v * size[1]};
        } else {
            return null;
        }
    }

    public static float[] toScreen(float ux, float uy) {
        if (c00 == null) {
            return null;
        }

        Window w = Minecraft.getInstance().getWindow();
        int[] size = PhoneUi.phoneSize(w.getGuiScaledHeight());
        Vector3f a = new Vector3f(c10).sub(c00).mul(ux / size[0]);
        Vector3f b = new Vector3f(c01).sub(c00).mul(uy / size[1]);
        Vector3f p = new Vector3f(c00).add(a).add(b);
        float aspect = (float)w.getWidth() / Math.max(1, w.getHeight());
        float nx = (float)(p.x / -p.z / (handTan() * aspect));
        float ny = (float)(p.y / -p.z / handTan());
        return new float[]{(nx + 1.0F) / 2.0F * w.getGuiScaledWidth(), (1.0F - ny) / 2.0F * w.getGuiScaledHeight()};
    }

    public static Vector3f[] frontCamera() {
        Matrix4f m = visible() ? phoneMatrix() : matrix(pose(HandMotion.Mode.OPEN), 0.0F);
        Vector3f at = m.transformPosition(new Vector3f(0.0F, 0.31875002F, 0.03125F));
        Vector3f facing = m.transformDirection(new Vector3f(0.0F, 0.0F, 1.0F)).normalize();
        return new Vector3f[]{at, facing};
    }

    public static float[] selfieArm(float headX, float headY, boolean leftArm) {
        float side = leftArm ? 1.0F : -1.0F;
        float length = Math.max(0.4F, Math.min(1.0F, (Capture.selfieReach() - 0.04F) / 0.7F));
        return new float[]{headX - (float) (Math.PI / 2) + 0.22F, headY + side * 0.12F, 0.0F, length};
    }

    public static ItemStack offhand(LocalPlayer player, ItemStack real) {
        return visible() ? Compat.phoneStack() : real;
    }
}
