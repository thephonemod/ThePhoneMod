package dev.phonelink;

import dev.phonelink.proto.Proto;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin.Kind;
import net.minecraft.client.Minecraft;

public final class Updater {
    private static final long MAX_SIZE = 67108864L;
    public static volatile State state = State.IDLE;
    public static volatile String offered = "";
    public static volatile String error = "";
    private static volatile boolean wanted;
    private static String offeredMc = "";
    private static long offeredSize;
    private static byte[] offeredSha;
    private static byte[] offeredSig;
    private static ByteArrayOutputStream buffer;
    private static boolean swapArmed;
    private static Runnable pendingSwap;
    public static volatile boolean answered;
    // Keeps PhoneLink and The Phone Mod updates apart on the relay
    private static final String CHANNEL = "-thephonemod";
    static volatile String releaseKey = bundledKey();
    private static String announced = "";

    private Updater() {
    }

    public static String modVersion() {
        String full = fullVersion();
        int plus = full.indexOf('+');
        return plus < 0 ? full : full.substring(0, plus);
    }

    public static String channel() {
        String mc = mcVersion();
        return mc.isEmpty() ? "" : mc + CHANNEL;
    }

    public static String mcVersion() {
        String full = fullVersion();
        int plus = full.indexOf('+');
        return plus < 0 ? "" : full.substring(plus + 1);
    }

    private static String fullVersion() {
        return FabricLoader.getInstance().getModContainer("thephonemod").map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0");
    }

    public static int progress() {
        ByteArrayOutputStream b = buffer;
        return b != null && offeredSize > 0L ? (int)Math.min(100L, b.size() * 100 / offeredSize) : 0;
    }

    private static String bundledKey() {
        try (java.io.InputStream in = Updater.class.getResourceAsStream("/the-phone-mod-release-key.txt")) {
            String k = in == null ? "" : new String(in.readNBytes(1024), StandardCharsets.UTF_8).strip();
            return k.matches("[0-9a-f]{88}") ? k : "";
        } catch (IOException e) {
            return "";
        }
    }

    private static boolean signed(String channel, String version, byte[] sha, byte[] sig) {
        return Proto.Secure.verifyRelease(Proto.Secure.unhex(Proto.RELEASE_KEY), channel, version, sha, sig)
            || !releaseKey.isEmpty() && Proto.Secure.verifyRelease(Proto.Secure.unhex(releaseKey), channel, version, sha, sig);
    }

    public static void init() {
        Path mods = modsDir();
        if (Files.isDirectory(mods)) {
            try (Stream<Path> files = Files.list(mods)) {
                for (Path p : (Iterable<Path>)files::iterator) {
                    String n = p.getFileName().toString();
                    if (n.startsWith("the-phone-mod-")) {
                        if (n.endsWith(".jar.new.tmp") || n.endsWith(".jar.new.sig.tmp") || n.endsWith(".jar.old")) {
                            Files.deleteIfExists(p);
                        }

                        if (n.endsWith(".jar.new.sig") && !Files.exists(p.resolveSibling(n.substring(0, n.length() - 4)))) {
                            Files.deleteIfExists(p);
                        }

                        if (n.endsWith(".jar.new")) {
                            int plus = n.indexOf('+');
                            String ver = n.substring("the-phone-mod-".length(), plus > 0 ? plus : n.length());
                            String mc = plus > 0 ? n.substring(plus + 1, n.length() - ".jar.new".length()) : "";
                            if (Proto.validVersion(ver) && Proto.compareVersions(ver, modVersion()) > 0 && mc.equals(mcVersion()) && stagedValid(p, ver, mc)) {
                                offered = ver;
                                state = State.READY;
                                armSwap(p, ver);
                            } else {
                                Files.deleteIfExists(p);
                                Files.deleteIfExists(sigFile(p));
                            }
                        }
                    }
                }
            } catch (IOException e) {
                PhoneLink.LOG.warn("The Phone Mod: couldn't tidy old updates", e);
            }
        }
    }

    public static void check() {
        if (state != State.DOWNLOADING && state != State.READY) {
            PhoneLink.relay.send((byte)24, checkFrame());
        }
    }

    public static byte[] checkFrame() {
        return Proto.w().s(modVersion()).s(channel()).done();
    }

    public static void install() {
        wanted = true;
        if (state == State.AVAILABLE || state == State.FAILED) {
            if (PhoneLink.relay.online() && offeredSha != null) {
                startDownload();
            } else {
                PhoneLink.relay.reconnect();
            }
        }
    }

    public static void debugReset() {
        wanted = false;
        state = State.IDLE;
        offered = "";
    }

    static boolean shouldDownload() {
        return state == State.AVAILABLE && (Config.autoUpdate || wanted);
    }

    public static synchronized void onFrame(Proto.Frame f) throws IOException {
        Proto.Reader r = f.reader();
        switch (f.type()) {
            case 88:
                onOffer(r.s(), r.s(), r.l(), r.b(), r.b());
                break;
            case 89:
                onChunk(r.b());
                break;
            case 90:
                onEnd(r.z(), r.s());
        }
    }

    private static void onOffer(String version, String mc, long size, byte[] sha, byte[] sig) {
        if (state != State.DOWNLOADING && state != State.READY) {
            if (version.isEmpty()) {
                state = State.IDLE;
                offered = "";
                answered = true;
            } else if (!Proto.validVersion(version)
                || !mc.equals(channel())
                || Proto.compareVersions(version, modVersion()) <= 0
                || size <= 0L
                || size > 67108864L
                || sha.length != 32) {
                answered = true;
            } else if (!signed(mc, version, sha, sig)) {
                PhoneLink.LOG.warn("The Phone Mod: the relay offered version {} that isn't signed with a release key; ignoring it", version);
                answered = true;
            } else {
                offered = version;
                offeredMc = mc;
                offeredSize = size;
                offeredSha = sha;
                offeredSig = sig;
                state = State.AVAILABLE;
                PhoneLink.LOG.info("The Phone Mod {} is available", version);
                if (shouldDownload()) {
                    startDownload();
                } else {
                    answered = true;
                    announce(version, "The Phone Mod " + version + " is out", "Settings, then About, to install it");
                }
            }
        }
    }

    private static void announce(String version, String title, String body) {
        if (!announced.equals(title)) {
            announced = title;
            Minecraft.getInstance().execute(() -> PhoneLink.ui().notifications.post(dev.phonelink.ui.Notifications.Kind.SYSTEM, title, body, "update:" + version));
        }
    }

    private static synchronized void startDownload() {
        state = State.DOWNLOADING;
        error = "";
        buffer = new ByteArrayOutputStream((int)offeredSize);
        PhoneLink.relay.send((byte)25, Proto.w().s(offered).s(offeredMc).done());
    }

    private static void onChunk(byte[] part) {
        if (state == State.DOWNLOADING && buffer != null) {
            if ((long)buffer.size() + part.length > offeredSize) {
                fail("the download was bigger than announced");
            } else {
                buffer.write(part, 0, part.length);
            }
        }
    }

    private static void onEnd(boolean ok, String why) {
        if (state == State.DOWNLOADING) {
            if (!ok) {
                fail(why);
            } else {
                byte[] jar = buffer.toByteArray();
                buffer = null;

                try {
                    verify(jar, offered, mcVersion(), offeredSha, offeredSig);
                    Path staged = stage(jar, offered, mcVersion(), offeredSig);
                    state = State.READY;
                    answered = true;
                    armSwap(staged, offered);
                    String v = offered;
                    PhoneLink.LOG.info("The Phone Mod {} downloaded to {}", v, staged);
                    announce(v, "The Phone Mod " + v + " is ready", "Restart Minecraft to finish updating");
                } catch (IOException e) {
                    fail(e.getMessage());
                }
            }
        }
    }

    public static synchronized void onDisconnect() {
        if (state == State.DOWNLOADING) {
            buffer = null;
            state = offeredSha == null ? State.IDLE : State.AVAILABLE;
        }
    }

    private static void fail(String why) {
        buffer = null;
        state = State.FAILED;
        error = why == null ? "unknown error" : why;
        answered = true;
        PhoneLink.LOG.warn("The Phone Mod update failed: {}", error);
    }

    static Path sigFile(Path staged) {
        return staged.resolveSibling(staged.getFileName() + ".sig");
    }

    static boolean stagedValid(Path staged, String version, String mc) {
        try {
            byte[] jar = Files.readAllBytes(staged);
            byte[] sig = Files.readAllBytes(sigFile(staged));
            verifyJar(jar, version, mc, sig);
            return true;
        } catch (Exception e) {
            PhoneLink.LOG.warn("The Phone Mod: ignoring {} because it couldn't be checked: {}", staged.getFileName(), e.getMessage());
            return false;
        }
    }

    static void verify(byte[] jar, String version, String mc, byte[] sha, byte[] sig) throws IOException {
        if (jar.length != offeredSize && offeredSize > 0L) {
            throw new IOException("the download was cut short");
        }

        if (!Arrays.equals(Proto.Secure.sha256(jar), sha)) {
            throw new IOException("the download was damaged");
        }

        verifyJar(jar, version, mc, sig);
    }

    static void verifyJar(byte[] jar, String version, String mc, byte[] sig) throws IOException {
        if (jar.length > 67108864) {
            throw new IOException("the update is too big");
        }

        byte[] actual = Proto.Secure.sha256(jar);
        if (sig != null
            && signed(mc + CHANNEL, version, actual, sig)) {
            String meta = null;
            try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(jar))) {
                ZipEntry e;
                while ((e = z.getNextEntry()) != null) {
                    if (e.getName().equals("fabric.mod.json")) {
                        meta = new String(z.readNBytes(262144), StandardCharsets.UTF_8);
                        break;
                    }
                }
            }

            if (meta == null
                || !Pattern.compile("\"id\"\\s*:\\s*\"thephonemod\"").matcher(meta).find()
                || !Pattern.compile("\"version\"\\s*:\\s*\"" + Pattern.quote(version + "+" + mc) + "\"").matcher(meta).find()) {
                throw new IOException("the download isn't The Phone Mod " + version);
            }
        } else {
            throw new IOException("the update isn't signed");
        }
    }

    private static Path modsDir() {
        Path game = FabricLoader.getInstance().getGameDir().resolve("mods");
        Path running = runningJarAnywhere();
        if (running != null
            && running.getParent() != null
            && running.getParent().getFileName() != null
            && running.getParent().getFileName().toString().equals("mods")) {
            return running.getParent();
        }

        if (hasPhoneLinkJar(game)) {
            return game;
        }

        Path cfg = FabricLoader.getInstance().getConfigDir().toAbsolutePath().normalize().getParent();
        return cfg != null && hasPhoneLinkJar(cfg.resolve("mods")) ? cfg.resolve("mods") : game;
    }

    private static boolean hasPhoneLinkJar(Path dir) {
        if (!Files.isDirectory(dir)) {
            return false;
        }

        try (Stream<Path> files = Files.list(dir)) {
            return files.anyMatch(p -> isPhoneLinkJar(p, null));
        } catch (IOException e) {
            return false;
        }
    }

    private static boolean isPhoneLinkJar(Path p, String version) {
        String n = p.getFileName().toString();
        if (n.toLowerCase(Locale.ROOT).endsWith(".jar") && Files.isRegularFile(p)) {
            try (ZipFile z = new ZipFile(p.toFile())) {
                ZipEntry e = z.getEntry("fabric.mod.json");
                if (e == null) {
                    return false;
                }

                String json = new String(z.getInputStream(e).readAllBytes(), StandardCharsets.UTF_8);
                return !json.replace(" ", "").contains("\"id\":\"thephonemod\"")
                    ? false
                    : version == null || json.replace(" ", "").contains("\"version\":\"" + version + "\"");
            } catch (Exception ex) {
                return false;
            }
        } else {
            return false;
        }
    }

    private static Path runningJarAnywhere() {
        List<Path> seen = new ArrayList<>();

        try {
            ModContainer c = (ModContainer)FabricLoader.getInstance().getModContainer("thephonemod").orElse(null);
            if (c != null && c.getOrigin().getKind() == Kind.PATH) {
                seen.addAll(c.getOrigin().getPaths());
            }
        } catch (Exception ignored) {
        }

        try {
            CodeSource src = PhoneLink.class.getProtectionDomain().getCodeSource();
            if (src != null && src.getLocation() != null && "file".equals(src.getLocation().getProtocol())) {
                seen.add(Path.of(src.getLocation().toURI()));
            }
        } catch (Exception ignored) {
        }

        for (Path p : seen) {
            Path abs = p.toAbsolutePath().normalize();
            if (abs.getFileName() != null && abs.getFileName().toString().endsWith(".jar") && Files.isRegularFile(abs)) {
                return abs;
            }
        }

        return null;
    }

    private static Path stage(byte[] jar, String version, String mc, byte[] sig) throws IOException {
        Path mods = modsDir();
        Files.createDirectories(mods);
        Path staged = mods.resolve("the-phone-mod-" + version + "+" + mc + ".jar.new");
        Path sigTmp = mods.resolve(staged.getFileName() + ".sig.tmp");
        Files.write(sigTmp, sig);
        Files.move(sigTmp, sigFile(staged), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        Path tmp = mods.resolve(staged.getFileName() + ".tmp");
        Files.write(tmp, jar);
        Files.move(tmp, staged, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        return staged;
    }

    static Path runningJar() {
        try {
            Path mods = modsDir().toAbsolutePath().normalize();
            Path running = runningJarAnywhere();
            if (running != null && mods.equals(running.getParent())) {
                return running;
            }

            if (!Files.isDirectory(mods)) {
                return null;
            }

            String version = modVersion();
            Path match = null;
            Path any = null;
            int count = 0;

            try (Stream<Path> files = Files.list(mods)) {
                for (Path p : (Iterable<Path>)files::iterator) {
                    if (isPhoneLinkJar(p, null)) {
                        count++;
                        any = p.toAbsolutePath().normalize();
                        if (isPhoneLinkJar(p, version)) {
                            match = any;
                        }
                    }
                }
            }

            if (match != null) {
                return match;
            }

            if (count == 1) {
                return any;
            }
        } catch (Exception e) {
            PhoneLink.LOG.warn("The Phone Mod: couldn't find its own jar", e);
        }

        return null;
    }

    private static synchronized void armSwap(Path staged, String version) {
        if (!swapArmed) {
            Path old = runningJar();
            if (old == null) {
                PhoneLink.LOG.info("The Phone Mod isn't running from a jar in the mods folder; leaving the update at {} for you to install", staged);
            } else {
                swapArmed = true;
                PhoneLink.LOG.info("The Phone Mod: the update will replace {} when the game closes", old);
                Path target = old.resolveSibling(staged.getFileName().toString().replaceFirst("\\.new$", ""));
                String mc = mcVersion();
                pendingSwap = () -> {
                    if (stagedValid(staged, version, mc)) {
                        swap(old, staged, target);
                    } else {
                        try {
                            Files.deleteIfExists(staged);
                            Files.deleteIfExists(sigFile(staged));
                        } catch (IOException ignored) {
                        }
                    }
                };
                Runtime.getRuntime().addShutdownHook(new Thread(Updater::onStopping, "The Phone Mod update"));
            }
        }
    }

    // Runs once, on window close or JVM exit
    public static void onStopping() {
        Runnable swap;
        synchronized (Updater.class) {
            swap = pendingSwap;
            pendingSwap = null;
        }

        if (swap != null) {
            swap.run();
        }
    }

    static void swap(Path old, Path staged, Path target) {
        if (!Files.isRegularFile(staged)) {
            return;
        }

        try {
            if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
                swapAfterExit(old, staged, target);
            } else {
                Files.move(staged, target, StandardCopyOption.REPLACE_EXISTING);
                if (!old.equals(target)) {
                    Files.deleteIfExists(old);
                }

                Files.deleteIfExists(sigFile(staged));
            }
        } catch (IOException e) {
            System.err.println("The Phone Mod: couldn't install the update: " + e);
        }
    }

    // Windows locks the jar until the game has exited, so a script swaps it afterwards and restores the old one if that fails.
    // Paths are passed as env vars to avoid quoting problems.
    private static void swapAfterExit(Path old, Path staged, Path target) throws IOException {
        Path bat = Files.createTempFile("the-phone-mod-update", ".bat");
        Files.writeString(
            bat,
            String.join(
                "\r\n",
                "@echo off",
                "for /l %%i in (1,1,120) do (",
                "  move /y \"%PL_OLD%\" \"%PL_BACKUP%\" >nul 2>&1",
                "  if not exist \"%PL_OLD%\" goto swap",
                "  ping -n 2 127.0.0.1 >nul",
                ")",
                "goto done",
                ":swap",
                "move /y \"%PL_NEW%\" \"%PL_TARGET%\" >nul 2>&1",
                "if errorlevel 1 (",
                "  move /y \"%PL_BACKUP%\" \"%PL_OLD%\" >nul 2>&1",
                ") else (",
                "  del /f /q \"%PL_BACKUP%\" >nul 2>&1",
                "  del /f /q \"%PL_SIG%\" >nul 2>&1",
                ")",
                ":done",
                "del \"%~f0\"",
                ""
            )
        );
        ProcessBuilder p = new ProcessBuilder("cmd.exe", "/c", "start", "\"\"", "/min", bat.toString());
        p.environment().put("PL_OLD", old.toString());
        p.environment().put("PL_BACKUP", old.resolveSibling(old.getFileName() + ".old").toString());
        p.environment().put("PL_NEW", staged.toString());
        p.environment().put("PL_TARGET", target.toString());
        p.environment().put("PL_SIG", sigFile(staged).toString());
        p.start();
    }

    public enum State {
        IDLE,
        AVAILABLE,
        DOWNLOADING,
        READY,
        FAILED;
    }
}
