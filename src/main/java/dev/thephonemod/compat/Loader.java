package dev.thephonemod.compat;

import dev.thephonemod.browser.api.Engine;
import dev.thephonemod.browser.impl.CefEngine;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin.Kind;

public final class Loader {
    private Loader() {
    }

    public static Path game() {
        return FabricLoader.getInstance().getGameDir();
    }

    public static Path config() {
        return FabricLoader.getInstance().getConfigDir();
    }

    public static boolean has(String mod) {
        return FabricLoader.getInstance().isModLoaded(mod);
    }

    public static String version(String mod, String otherwise) {
        return FabricLoader.getInstance().getModContainer(mod).map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse(otherwise);
    }

    // Where this mod was loaded from
    public static List<Path> files() {
        ModContainer c = FabricLoader.getInstance().getModContainer("thephonemod").orElseThrow();
        return c.getOrigin().getKind() == Kind.PATH ? c.getOrigin().getPaths() : List.of();
    }

    // The version of the browser library that can be used, if any
    public static String jcef() {
        return has("thephonemod-browser") ? version("me_friwi_jcef-api", null) : null;
    }

    public static Engine browser() throws Exception {
        return new CefEngine();
    }
}
