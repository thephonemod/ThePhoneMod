package dev.thephonemod;

import dev.thephonemod.games.Cosmetics;
import dev.thephonemod.net.PhoneLooks;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.joml.Matrix4f;

public final class ThirdPersonPhone {
    public static float[] HAND = new float[]{0.0F, 0.06F, -0.06F, 15.0F, 0.0F, 0.0F, 0.42F};
    public static float[] ARM = new float[]{-1.3F, 0.42F, 0.45F};
    private static final int[] ICONS = new int[]{0xFF4CAF50, 0xFF2196F3, 0xFFFFC107, 0xFFE91E63, 0xFF9C27B0, 0xFF00BCD4, 0xFFFF5722, 0xFF8BC34A};
    private static final Set<UUID> seen = ConcurrentHashMap.newKeySet();

    private ThirdPersonPhone() {
    }

    public static Matrix4f inHand(boolean left) {
        float[] h = HAND;
        return new Matrix4f()
            .translate(left ? -h[0] : h[0], h[1], h[2])
            .rotateX((float)Math.toRadians(h[3]))
            .rotateY((float)Math.toRadians(left ? -h[4] : h[4]))
            .rotateZ((float)Math.toRadians(left ? -h[5] : h[5]))
            .scale(h[6]);
    }

    public static float[] armRotation(float headX, float headY, boolean left, boolean crouching) {
        float x = ARM[0] + Math.max(-0.6F, Math.min(0.6F, headX)) * ARM[2] - (crouching ? 0.25F : 0.0F);
        float y = Math.max(-0.15F, Math.min(0.15F, headY * 0.3F)) + (left ? ARM[1] : -ARM[1]);
        return new float[]{x, y, 0.0F};
    }

    public static List<Cosmetics.Quad> screen() {
        List<Cosmetics.Quad> out = new ArrayList<>();
        float x = 0.1875F;
        float y = 0.375F;
        float z = 0.03425F;
        out.add(new Cosmetics.Quad(new float[]{-x, -y, z, x, -y, z, x, y, z, -x, y, z}, 0.0F, 0.0F, 1.0F, 0xFF22324F));
        float s = x * 2.0F / 4.0F;
        float pad = s * 0.18F;
        int k = 0;

        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 4; col++) {
                float x0 = -x + col * s + pad;
                float x1 = x0 + s - 2.0F * pad;
                float y1 = y - s * 0.6F - row * s - pad;
                float y0 = y1 - s + 2.0F * pad;
                float zz = z + 0.001F;
                out.add(new Cosmetics.Quad(new float[]{x0, y0, zz, x1, y0, zz, x1, y1, zz, x0, y1, zz}, 0.0F, 0.0F, 1.0F, ICONS[k++ % ICONS.length]));
            }
        }

        float dock = -y + s * 0.5F;
        float zz = z + 0.001F;
        out.add(
            new Cosmetics.Quad(
                new float[]{-x * 0.8F, dock - s * 0.3F, zz, x * 0.8F, dock - s * 0.3F, zz, x * 0.8F, dock + s * 0.3F, zz, -x * 0.8F, dock + s * 0.3F, zz},
                0.0F,
                0.0F,
                1.0F,
                0xFF3A4D70
            )
        );
        return out;
    }

    public static void seen(UUID who) {
        if (seen.size() < 256) {
            seen.add(who);
        }
    }

    public static boolean debugSeen(UUID who) {
        return seen.contains(who);
    }

    public static void debugForgetSeen() {
        seen.clear();
    }
}
