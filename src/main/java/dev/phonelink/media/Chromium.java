package dev.phonelink.media;

import dev.phonelink.Folders;
import dev.phonelink.Config;
import dev.phonelink.PhoneLink;
import dev.phonelink.browser.api.Engine;
import dev.phonelink.browser.impl.CefEngine;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.FabricLoader;

public final class Chromium {
    private static final String RELEASE = "jcef-d3de827+cef-146.0.10+g8219561+chromium-146.0.7680.179";
    private static final Map<String, String> SHA1 = Map.of(
        "macosx-arm64",
        "1f248b59177c1f8558678a3b9f70233fe708c19f",
        "macosx-amd64",
        "852dfaa2e4f9764691f55ae760fe8e2bd3b17312",
        "windows-amd64",
        "94a5137a695bbfa88ebb593eb912098f614de78c",
        "windows-arm64",
        "b372578047a0c4067b9ddad04867fa657ff029c1",
        "linux-amd64",
        "d20c20a71d2237e2b79021fa12c65454a56ede67",
        "linux-arm64",
        "1315c082d439f6d117156dc1997cc1e1b5d7c014"
    );
    private static final Map<String, Integer> MB = Map.of(
        "macosx-arm64", 136, "macosx-amd64", 145, "windows-amd64", 162, "windows-arm64", 160, "linux-amd64", 148, "linux-arm64", 165
    );
    private static Boolean bundled;
    private static volatile State state = State.IDLE;
    private static volatile int percent;
    private static volatile String failure;
    private static Engine engine;
    private static final ExecutorService THREAD = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod browser");
        t.setDaemon(true);
        return t;
    });

    private Chromium() {
    }

    public static boolean mac() {
        String p = platform();
        return p != null && p.startsWith("macosx");
    }

    static String platform() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        String o = os.contains("win") ? "windows" : (!os.contains("mac") && !os.contains("darwin") ? (os.contains("linux") ? "linux" : null) : "macosx");
        String a = !arch.equals("amd64") && !arch.equals("x86_64") ? (!arch.equals("aarch64") && !arch.equals("arm64") ? null : "arm64") : "amd64";
        return o != null && a != null ? o + "-" + a : null;
    }

    static WebView.Backend backend() {
        String p = platform();
        if (p == null || !SHA1.containsKey(p)) {
            PhoneLink.LOG.info("The Phone Mod: no built-in video player for {} {}", System.getProperty("os.name"), System.getProperty("os.arch"));
            return null;
        } else if (!bundled()) {
            return null;
        } else if (p.startsWith("macosx") && !Config.macVideoPlayer) {
            WebView.setUnavailableReason("Tap to watch in your browser (or turn on Settings › Phone in hand › Video player)");
            return null;
        } else {
            return new Player(p, "webview_chromium");
        }
    }

    // Why there can't be a browser on this computer, or null when there can
    public static String missing() {
        String p = platform();
        if (p == null || !SHA1.containsKey(p)) {
            return "Safari doesn't run on this computer.";
        } else if (!bundled()) {
            return FabricLoader.getInstance().isModLoaded("mcef")
                ? "Safari can't run while the MCEF mod is installed. Take it out to use Safari."
                : "Another mod brings its own browser, and Safari can't run next to it.";
        } else if (p.startsWith("macosx") && !Config.macVideoPlayer) {
            return "Turn on Settings › Phone in hand › Video player to use Safari on a Mac.";
        } else {
            return null;
        }
    }

    public static boolean installed() {
        return state == State.READY || state == State.STARTING || missing() == null && Files.isRegularFile(folder(platform()).resolve(".installed"));
    }

    // Gets Chromium going when it isn't, and tells what it's doing. null: it's ready
    public static String preparing() {
        switch (state) {
            case IDLE:
                state = installed() ? State.STARTING : State.DOWNLOADING;
                percent = 0;
                String p = platform();
                THREAD.execute(() -> prepare(p));
                return state == State.STARTING ? "Starting Safari..." : "Getting Safari ready...";
            case DOWNLOADING:
                return "Downloading Safari (" + MB.get(platform()) + " MB, only once)";
            case UNPACKING:
                return "Unpacking Safari...";
            case STARTING:
                return "Starting Safari...";
            case FAILED:
                return "Safari couldn't start" + (failure == null ? "" : ": " + failure);
            case READY:
            default:
                return null;
        }
    }

    // From 0 to 100 while it downloads, otherwise -1
    public static int downloaded() {
        return state == State.DOWNLOADING ? percent : -1;
    }

    public static Engine engine() {
        return state == State.READY ? engine : null;
    }

    public static java.util.concurrent.Executor thread() {
        return THREAD;
    }

    public static void run(Consumer<Engine> what) {
        if (state == State.READY) {
            THREAD.execute(() -> what.accept(engine));
        }
    }

    private static Path folder(String platform) {
        return root().resolve(platform + "-" + RELEASE.substring(RELEASE.indexOf("+cef-") + 5, RELEASE.indexOf("+g")));
    }

    static boolean bundled() {
        if (bundled == null) {
            FabricLoader fabric = FabricLoader.getInstance();
            String jcef = fabric.getModContainer("me_friwi_jcef-api").map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse(null);
            bundled = fabric.isModLoaded("phonelink-browser") && "jcef-d3de827+cef-146.0.10+g8219561+chromium-146.0.7680.179".equals(jcef);
            if (!bundled) {
                PhoneLink.LOG
                    .info(
                        "The Phone Mod: built-in browser off ({})",
                        fabric.isModLoaded("mcef")
                            ? "MCEF provides Chromium"
                            : "JCEF " + jcef + " instead of jcef-d3de827+cef-146.0.10+g8219561+chromium-146.0.7680.179"
                    );
            }
        }

        return bundled;
    }

    static Path root() {
        return Folders.browser();
    }

    private static void prepare(String platform) {
        try {
            Path dir = folder(platform);
            if (!Files.isRegularFile(dir.resolve(".installed"))) {
                install(platform, dir);
            }

            state = State.STARTING;

            try {
                deleteTree(root().resolve("java"));
            } catch (IOException ignored) {
            }

            Engine e = new CefEngine();
            Thread.currentThread().setContextClassLoader(Chromium.class.getClassLoader());
            e.start(dir.toFile(), root().resolve("cache").toFile(), s -> PhoneLink.LOG.info("The Phone Mod browser: {}", s));
            engine = e;
            state = State.READY;
        } catch (Throwable t) {
            PhoneLink.LOG.warn("The Phone Mod: the built-in video player couldn't start; videos will open in your browser", t);
            failure = t.getMessage();
            state = State.FAILED;
        }
    }

    private static void install(String platform, Path dir) throws Exception {
        state = State.DOWNLOADING;
        Files.createDirectories(root());
        String v = URLEncoder.encode("jcef-d3de827+cef-146.0.10+g8219561+chromium-146.0.7680.179", StandardCharsets.UTF_8);
        String url = "https://repo1.maven.org/maven2/me/friwi/jcef-natives-" + platform + "/" + v + "/jcef-natives-" + platform + "-" + v + ".jar";
        Path jar = root().resolve("download-" + platform + ".jar");
        HttpClient http = HttpClient.newBuilder().followRedirects(Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20L)).build();
        HttpResponse<InputStream> res = http.send(
            HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "The Phone Mod").build(), BodyHandlers.ofInputStream()
        );
        if (res.statusCode() != 200) {
            throw new IOException("download failed: HTTP " + res.statusCode());
        }

        long total = res.headers().firstValueAsLong("Content-Length").orElse(MB.get(platform).intValue() * 1000000L);
        MessageDigest sha1 = MessageDigest.getInstance("SHA-1");

        try (
            InputStream in = res.body();
            OutputStream out = Files.newOutputStream(jar);
        ) {
            byte[] buf = new byte[65536];

            int n;
            for (long done = 0L; (n = in.read(buf)) > 0; percent = (int)Math.min(99L, done * 100L / Math.max(1L, total))) {
                out.write(buf, 0, n);
                sha1.update(buf, 0, n);
                done += n;
            }
        }

        String got = HexFormat.of().formatHex(sha1.digest());
        if (!got.equals(SHA1.get(platform))) {
            Files.deleteIfExists(jar);
            throw new IOException("the download didn't match its checksum (got " + got + ")");
        }

        state = State.UNPACKING;
        Path partial = root().resolve(dir.getFileName() + ".partial");
        deleteTree(partial);
        deleteTree(dir);
        Files.createDirectories(partial);

        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(Files.newInputStream(jar)))) {
            boolean found = false;

            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                if (e.getName().endsWith(".tar.gz") && !e.getName().contains("/")) {
                    untar(new GZIPInputStream(zip, 65536), partial);
                    found = true;
                    break;
                }
            }

            if (!found) {
                throw new IOException("no Chromium inside the download");
            }
        }

        Files.move(partial, dir, StandardCopyOption.ATOMIC_MOVE);
        Files.writeString(dir.resolve(".installed"), "jcef-d3de827+cef-146.0.10+g8219561+chromium-146.0.7680.179\n");
        Files.deleteIfExists(jar);
    }

    static void untar(InputStream in, Path into) throws IOException {
        Path root = into.toAbsolutePath().normalize();
        byte[] header = new byte[512];
        String longName = null;
        String longLink = null;
        String paxPath = null;
        String paxLink = null;
        long paxSize = -1L;

        while (readFully(in, header)) {
            boolean empty = true;

            for (byte b : header) {
                if (b != 0) {
                    empty = false;
                    break;
                }
            }

            if (empty) {
                break;
            }

            char type = (char)header[156];
            long size = paxSize >= 0L ? paxSize : octal(header, 124, 12);
            String name = longName != null ? longName : (paxPath != null ? paxPath : ustarName(header));
            String link = longLink != null ? longLink : (paxLink != null ? paxLink : cString(header, 157, 100));
            if (type != 'L' && type != 'K' && type != 'x' && type != 'g') {
                paxLink = null;
                paxPath = null;
                longLink = null;
                longName = null;
                paxSize = -1L;
                Path target = root.resolve(name).normalize();
                if (!target.startsWith(root)) {
                    throw new IOException("unsafe path in the download: " + name);
                }

                int mode = (int)octal(header, 100, 8);
                switch (type) {
                    case '\u0000':
                    case '0':
                    case '7':
                        Files.createDirectories(target.getParent());

                        try (OutputStream out = Files.newOutputStream(target)) {
                            long left = size;
                            byte[] buf = new byte[65536];

                            while (left > 0L) {
                                int n = in.read(buf, 0, (int)Math.min(buf.length, left));
                                if (n < 0) {
                                    throw new IOException("the download ends early");
                                }

                                out.write(buf, 0, n);
                                left -= n;
                            }
                        }

                        skip(in, (512L - size % 512L) % 512L);
                        if ((mode & 73) != 0) {
                            executable(target);
                        }
                        break;
                    case '2':
                        Path to = target.getParent().resolve(link).normalize();
                        if (!to.startsWith(root)) {
                            throw new IOException("unsafe link in the download: " + name + " -> " + link);
                        }

                        Files.createDirectories(target.getParent());
                        Files.deleteIfExists(target);

                        try {
                            Files.createSymbolicLink(target, target.getParent().relativize(to));
                        } catch (UnsupportedOperationException | IOException e) {
                            PhoneLink.LOG.warn("The Phone Mod: couldn't make link {} ({})", name, e.toString());
                        }

                        skip(in, size);
                        break;
                    case '5':
                        Files.createDirectories(target);
                        skip(in, size);
                        break;
                    default:
                        skip(in, (size + 511L) / 512L * 512L);
                }
            } else {
                byte[] data = readData(in, size);
                if (type == 'L') {
                    longName = cString(data, 0, data.length);
                } else if (type == 'K') {
                    longLink = cString(data, 0, data.length);
                } else if (type == 'x') {
                    Map<String, String> pax = pax(data);
                    paxPath = pax.get("path");
                    paxLink = pax.get("linkpath");
                    paxSize = pax.containsKey("size") ? Long.parseLong(pax.get("size")) : -1L;
                }
            }
        }
    }

    private static void executable(Path p) {
        try {
            Set<PosixFilePermission> perms = EnumSet.copyOf(Files.getPosixFilePermissions(p));
            perms.add(PosixFilePermission.OWNER_EXECUTE);
            perms.add(PosixFilePermission.GROUP_EXECUTE);
            perms.add(PosixFilePermission.OTHERS_EXECUTE);
            Files.setPosixFilePermissions(p, perms);
        } catch (UnsupportedOperationException | IOException e) {
            p.toFile().setExecutable(true);
        }
    }

    private static String ustarName(byte[] h) {
        String name = cString(h, 0, 100);
        boolean ustar = h[257] == 117 && h[258] == 115 && h[259] == 116 && h[260] == 97 && h[261] == 114;
        String prefix = ustar ? cString(h, 345, 155) : "";
        return prefix.isEmpty() ? name : prefix + "/" + name;
    }

    private static String cString(byte[] b, int off, int len) {
        int end = off;

        while (end < off + len && b[end] != 0) {
            end++;
        }

        return new String(b, off, end - off, StandardCharsets.UTF_8);
    }

    private static long octal(byte[] b, int off, int len) {
        if ((b[off] & 128) != 0) {
            long v = 0L;

            for (int i = off + 1; i < off + len; i++) {
                v = v << 8 | b[i] & 0xFF;
            }

            return v;
        } else {
            long v = 0L;

            for (int i = off; i < off + len; i++) {
                int c = b[i];
                if (c != 0 && c != 32) {
                    if (c < 48 || c > 55) {
                        break;
                    }

                    v = v * 8L + (c - 48);
                } else if (v > 0L) {
                    break;
                }
            }

            return v;
        }
    }

    private static Map<String, String> pax(byte[] data) {
        Map<String, String> m = new HashMap<>();
        int i = 0;

        while (i < data.length) {
            int sp = i;

            while (sp < data.length && data[sp] != 32) {
                sp++;
            }

            if (sp >= data.length) {
                break;
            }

            int len = Integer.parseInt(new String(data, i, sp - i, StandardCharsets.US_ASCII).trim());
            if (len <= 0) {
                break;
            }

            String rec = new String(data, sp + 1, i + len - sp - 2, StandardCharsets.UTF_8);
            int eq = rec.indexOf('=');
            if (eq > 0) {
                m.put(rec.substring(0, eq), rec.substring(eq + 1));
            }

            i += len;
        }

        return m;
    }

    private static byte[] readData(InputStream in, long size) throws IOException {
        if (size > 1048576L) {
            throw new IOException("oversized tar header");
        }

        byte[] d = new byte[(int)size];
        if (!readFully(in, d)) {
            throw new IOException("the download ends early");
        }

        skip(in, (512L - size % 512L) % 512L);
        return d;
    }

    private static boolean readFully(InputStream in, byte[] b) throws IOException {
        int off = 0;

        while (off < b.length) {
            int n = in.read(b, off, b.length - off);
            if (n < 0) {
                if (off == 0) {
                    return false;
                }

                throw new IOException("the download ends early");
            }

            off += n;
        }

        return true;
    }

    private static void skip(InputStream in, long n) throws IOException {
        byte[] buf = new byte[8192];

        while (n > 0L) {
            int r = in.read(buf, 0, (int)Math.min(buf.length, n));
            if (r < 0) {
                throw new IOException("the download ends early");
            }

            n -= r;
        }
    }

    private static void deleteTree(Path p) throws IOException {
        if (Files.exists(p, LinkOption.NOFOLLOW_LINKS)) {
            try (Stream<Path> walk = Files.walk(p)) {
                for (Path q : walk.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(q);
                }
            }
        }
    }

    public static String debugPages() {
        Engine e = engine;
        return e == null ? "no engine" : e.debug();
    }

    // AWT keeps the JVM alive once CEF has run, and Minecraft reports that as a crash after 15 s. Let the game stop first, then
    // close CEF and exit.
    public static void onStopping() {
        if (state == State.IDLE) {
            return;
        }

        Thread game = Thread.currentThread();
        Thread closer = new Thread(() -> {
            try {
                game.join();
                if (state == State.READY && !mac()) {
                    THREAD.execute(Chromium::closeEngine);
                    for (int i = 0; i < 60 && !closed; i++) {
                        Thread.sleep(50L);
                    }
                }

                // Another mod may still be finishing something of its own
                for (int i = 0; i < 100 && othersRunning(); i++) {
                    Thread.sleep(100L);
                }

                System.exit(0);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "The Phone Mod closing");
        closer.setDaemon(true);
        closer.start();
    }

    private static volatile boolean closed;

    private static void closeEngine() {
        try {
            org.cef.CefApp.getInstance().dispose();
            for (int i = 0; i < 60 && org.cef.CefApp.getState() != org.cef.CefApp.CefAppState.TERMINATED; i++) {
                Thread.sleep(50L);
            }
        } catch (Throwable t) {
            PhoneLink.LOG.warn("The Phone Mod: the built-in browser didn't close properly", t);
        } finally {
            closed = true;
        }
    }

    private static boolean othersRunning() {
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            if (t.isAlive() && !t.isDaemon() && !t.getName().startsWith("AWT-") && !t.getName().equals("DestroyJavaVM")) {
                return true;
            }
        }

        return false;
    }

    private static final class Player implements WebView.Backend {
        private final String platform;
        private final Images.LiveTexture picture;
        private volatile Engine.Page page;
        private volatile String preload;
        private volatile int generation;

        Player(String platform, String texture) {
            this.platform = platform;
            this.picture = new Images.LiveTexture(texture, true);
        }

        @Override
        public String status() {
            switch (Chromium.state) {
                case IDLE:
                    Chromium.state = State.DOWNLOADING;
                    Chromium.percent = 0;
                    Chromium.THREAD.execute(() -> Chromium.prepare(this.platform));
                    return "Getting the video player ready...";
                case DOWNLOADING:
                    return "Downloading the video player (" + Chromium.MB.get(this.platform) + " MB, once)... " + Chromium.percent + "%";
                case UNPACKING:
                    return "Unpacking the video player...";
                case STARTING:
                    return "Starting the video player...";
                case READY:
                default:
                    return null;
                case FAILED:
                    return "The video player couldn't start" + (Chromium.failure == null ? "" : ": " + Chromium.failure);
            }
        }

        @Override
        public void open(String url, String referrer, int width, int height) {
            Engine.Page reuse;
            int gen;
            synchronized (this) {
                gen = ++this.generation;
                reuse = this.page;
            }

            this.picture.clear();
            if (reuse != null) {
                Chromium.THREAD.execute(() -> {
                    if (this.generation == gen) {
                        reuse.navigate(url, referrer);
                    }
                });
            } else {
                Chromium.THREAD.execute(() -> {
                    if (this.generation == gen) {
                        AtomicReference<Engine.Page> self = new AtomicReference<>();
                        Engine.Page p = Chromium.engine.open(url, referrer, width, height, (argb, w, h) -> {
                            if (this.page != null && this.page == self.get()) {
                                this.picture.setArgb(argb, w, h);
                            }
                        });
                        self.set(p);
                        if (this.preload != null) {
                            p.preload(this.preload);
                        }

                        synchronized (this) {
                            if (this.generation == gen && this.page == null) {
                                this.page = p;
                                return;
                            }
                        }

                        p.close();
                    }
                });
            }
        }

        @Override
        public void close() {
            Engine.Page p;
            synchronized (this) {
                this.generation++;
                p = this.page;
                this.page = null;
            }

            if (p != null) {
                Chromium.THREAD.execute(p::close);
            }

            this.picture.clear();
        }

        @Override
        public Object texture() {
            return this.picture.prepare() ? this.picture.id : null;
        }

        @Override
        public void click(int x, int y) {
            Engine.Page p = this.page;
            if (p != null) {
                Chromium.THREAD.execute(() -> p.click(x, y));
            }
        }

        private void onPage(Consumer<Engine.Page> action) {
            Engine.Page p = this.page;
            if (p != null) {
                Chromium.THREAD.execute(() -> action.accept(p));
            }
        }

        @Override
        public void back() {
            this.onPage(Engine.Page::back);
        }

        @Override
        public void forward() {
            this.onPage(Engine.Page::forward);
        }

        @Override
        public void reload() {
            this.onPage(Engine.Page::reload);
        }

        @Override
        public void stopLoading() {
            this.onPage(Engine.Page::stopLoading);
        }

        @Override
        public void resize(int width, int height) {
            this.onPage(p -> p.resize(width, height));
        }

        @Override
        public void hidden(boolean hidden) {
            this.onPage(p -> p.hidden(hidden));
        }

        @Override
        public void preload(String js) {
            this.preload = js;
            this.onPage(p -> p.preload(js));
        }

        @Override
        public void zoom(double level) {
            this.onPage(p -> p.zoom(level));
        }

        @Override
        public void press(int x, int y) {
            this.onPage(p -> p.press(x, y));
        }

        @Override
        public void drag(int x, int y) {
            this.onPage(p -> p.drag(x, y));
        }

        @Override
        public void release(int x, int y) {
            this.onPage(p -> p.release(x, y));
        }

        @Override
        public boolean canGoBack() {
            Engine.Page p = this.page;
            return p != null && p.canGoBack();
        }

        @Override
        public boolean canGoForward() {
            Engine.Page p = this.page;
            return p != null && p.canGoForward();
        }

        @Override
        public boolean loading() {
            Engine.Page p = this.page;
            return p == null || p.loading();
        }

        @Override
        public String url() {
            Engine.Page p = this.page;
            return p == null ? null : p.address();
        }

        @Override
        public String loadError() {
            Engine.Page p = this.page;
            return p == null ? null : p.loadError();
        }

        @Override
        public String report() {
            Engine.Page p = this.page;
            return p == null ? null : p.report();
        }

        @Override
        public String title() {
            Engine.Page p = this.page;
            return p == null ? null : p.title();
        }

        @Override
        public boolean playsH264() {
            return false;
        }

        @Override
        public void script(String js) {
            Engine.Page p = this.page;
            if (p != null) {
                Chromium.THREAD.execute(() -> p.script(js));
            }
        }
    }

    private enum State {
        IDLE,
        DOWNLOADING,
        UNPACKING,
        STARTING,
        READY,
        FAILED;
    }
}
