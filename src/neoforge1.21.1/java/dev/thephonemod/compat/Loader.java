package dev.thephonemod.compat;

import dev.thephonemod.browser.api.Engine;
import dev.thephonemod.media.Chromium;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;

public final class Loader {
    private Loader() {
    }

    public static Path game() {
        return FMLPaths.GAMEDIR.get();
    }

    public static Path config() {
        return FMLPaths.CONFIGDIR.get();
    }

    public static boolean has(String mod) {
        return LoadingModList.get().getModFileById(mod) != null;
    }

    public static String version(String mod, String otherwise) {
        ModFileInfo f = LoadingModList.get().getModFileById(mod);
        return f == null ? otherwise : f.versionString();
    }

    // Where this mod was loaded from
    public static List<Path> files() {
        return List.of(LoadingModList.get().getModFileById("thephonemod").getFile().getFilePath());
    }

    // The version of the browser library that can be used, if any
    public static String jcef() {
        return has("mcef") ? null : Chromium.RELEASE;
    }

    public static Engine browser() throws Exception {
        BrowserClasses c = new BrowserClasses(Loader.class.getClassLoader());
        return (Engine)c.loadClass("dev.thephonemod.browser.impl.CefEngine").getConstructor().newInstance();
    }

    // Two mods with the same package stop the game from starting, so the browser library is kept away from the other mods
    private static final class BrowserClasses extends ClassLoader {
        private final Map<String, byte[]> classes = new HashMap<>();

        BrowserClasses(ClassLoader parent) throws IOException {
            super("phone browser", parent);

            for (String jar : new String[]{"jcef-api-146.0.10", "thephonemod-browser"}) {
                try (InputStream in = Loader.class.getResourceAsStream("/META-INF/jars/" + jar + ".jar"); ZipInputStream zip = new ZipInputStream(in)) {
                    for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                        if (e.getName().endsWith(".class")) {
                            this.classes.put(e.getName().replace('/', '.').substring(0, e.getName().length() - 6), zip.readAllBytes());
                        }
                    }
                }
            }
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (this.getClassLoadingLock(name)) {
                Class<?> c = this.findLoadedClass(name);
                if (c == null) {
                    byte[] b = this.classes.remove(name);
                    if (b == null) {
                        return super.loadClass(name, resolve);
                    }

                    c = this.defineClass(name, b, 0, b.length);
                }

                if (resolve) {
                    this.resolveClass(c);
                }

                return c;
            }
        }
    }
}
