package dev.thephonemod.call;

import dev.thephonemod.ThePhoneMod;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

public final class NearbyPlaces {
    private static final double REACH = 128.0;
    private static volatile Map<UUID, double[]> places = Map.of();
    private static volatile double[] me;

    private NearbyPlaces() {
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (ThePhoneMod.voiceChatInstalled && AudioIO.isRunning() && mc.level != null && mc.player != null) {
            double x = mc.player.getX();
            double y = mc.player.getEyeY();
            double z = mc.player.getZ();
            Map<UUID, double[]> m = new HashMap<>();

            for (Entity e : mc.level.entitiesForRendering()) {
                if (e != mc.player && !(e.distanceToSqr(x, y, z) > 16384.0)) {
                    m.put(e.getUUID(), new double[]{e.getX(), e.getEyeY(), e.getZ()});
                }
            }

            me = new double[]{x, y, z};
            places = m;
        } else {
            places = Map.of();
            me = null;
        }
    }

    public static double distanceTo(UUID entity) {
        double[] p = places.get(entity);
        return p == null ? -1.0 : distanceTo(p[0], p[1], p[2]);
    }

    public static double distanceTo(double x, double y, double z) {
        double[] m = me;
        if (m == null) {
            return -1.0;
        }

        double dx = x - m[0];
        double dy = y - m[1];
        double dz = z - m[2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
