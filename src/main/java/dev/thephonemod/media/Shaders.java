package dev.thephonemod.media;

import java.lang.reflect.Method;

public final class Shaders {
    private static Method inUse;
    private static Object api;
    private static boolean looked;
    private static boolean cached;
    private static long cachedAt;
    public static Boolean debugForce;

    private Shaders() {
    }

    public static boolean active() {
        long now = System.nanoTime();
        if (now - cachedAt < 250000000L) {
            return cached;
        }

        cachedAt = now;
        cached = ask();
        return cached;
    }

    private static boolean ask() {
        if (debugForce != null) {
            return debugForce;
        }

        if (!looked) {
            looked = true;

            try {
                Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                api = c.getMethod("getInstance").invoke(null);
                inUse = c.getMethod("isShaderPackInUse");
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                api = null;
            }
        }

        if (api == null) {
            return false;
        }

        try {
            return (Boolean)inUse.invoke(api);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }
}
