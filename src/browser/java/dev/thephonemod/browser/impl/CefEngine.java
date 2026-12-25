package dev.thephonemod.browser.impl;

import dev.thephonemod.browser.api.Engine;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Vector;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import org.cef.CefApp;
import org.cef.CefClient;
import org.cef.CefSettings;
import org.cef.CefSettings.LogSeverity;
import org.cef.SystemBootstrap;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.browser.CefRequestContext;
import org.cef.browser.PhoneBrowser;
import org.cef.callback.CefBeforeDownloadCallback;
import org.cef.callback.CefCommandLine;
import org.cef.callback.CefContextMenuParams;
import org.cef.callback.CefDownloadItem;
import org.cef.callback.CefDownloadItemCallback;
import org.cef.callback.CefFileDialogCallback;
import org.cef.callback.CefJSDialogCallback;
import org.cef.callback.CefMenuModel;
import org.cef.handler.CefAppHandlerAdapter;
import org.cef.handler.CefContextMenuHandlerAdapter;
import org.cef.handler.CefDialogHandler.FileDialogMode;
import org.cef.handler.CefDisplayHandlerAdapter;
import org.cef.handler.CefDownloadHandler;
import org.cef.handler.CefFocusHandlerAdapter;
import org.cef.handler.CefJSDialogHandler.JSDialogType;
import org.cef.handler.CefJSDialogHandlerAdapter;
import org.cef.handler.CefLifeSpanHandlerAdapter;
import org.cef.handler.CefLoadHandler.ErrorCode;
import org.cef.handler.CefLoadHandlerAdapter;
import org.cef.handler.CefRequestHandler.TerminationStatus;
import org.cef.handler.CefRequestHandlerAdapter;
import org.cef.handler.CefResourceRequestHandler;
import org.cef.handler.CefResourceRequestHandlerAdapter;
import org.cef.misc.BoolRef;
import org.cef.network.CefRequest;
import org.cef.network.CefRequest.ReferrerPolicy;
import org.cef.network.CefRequest.TransitionType;

public final class CefEngine implements Engine {
    private static final String PREFIX = "thephonemod:";
    private CefClient client;
    private Consumer<String> log = s -> {
    };
    private CefRequestContext secrets;
    private final Map<CefBrowser, PageImpl> pages = new ConcurrentHashMap<>();

    @Override
    public void start(File dir, File cache, Consumer<String> log) throws Exception {
        this.log = log;
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        boolean mac = os.contains("mac");
        boolean windows = os.contains("win");
        String dirPath = dir.getAbsolutePath();
        SystemBootstrap.setLoader(name -> {
            if (name.equals("jawt")) {
                try {
                    System.loadLibrary("jawt");
                } catch (UnsatisfiedLinkError e) {
                    log.accept("no jawt (" + e.getMessage() + "), carrying on");
                }
            } else {
                File f = new File(dir, System.mapLibraryName(name));
                if (f.isFile()) {
                    System.load(f.getAbsolutePath());
                } else {
                    System.loadLibrary(name);
                }
            }
        });
        List<String> args = new ArrayList<>();
        CefSettings settings = new CefSettings();
        if (mac) {
            args.add("--framework-dir-path=" + dirPath + "/Chromium Embedded Framework.framework");
            args.add("--main-bundle-path=" + dirPath + "/jcef Helper.app");
            args.add("--browser-subprocess-path=" + dirPath + "/jcef Helper.app/Contents/MacOS/jcef Helper");
            settings.browser_subprocess_path = dirPath + "/jcef Helper.app/Contents/MacOS/jcef Helper";
        } else if (windows) {
            loadIfThere(dir, "chrome_elf.dll");
            loadIfThere(dir, "libcef.dll");
            loadIfThere(dir, "jcef.dll");
            File helper = new File(dir, "jcef_helper.exe");
            if (helper.isFile()) {
                settings.browser_subprocess_path = helper.getAbsolutePath();
            }
        } else {
            loadIfThere(dir, "libjcef.so");
            File helper = new File(dir, "jcef_helper");
            if (helper.isFile()) {
                settings.browser_subprocess_path = helper.getAbsolutePath();
            }
        }

        String[] argv = args.toArray(new String[0]);
        if (!CefApp.startup(argv)) {
            throw new IllegalStateException("Chromium didn't start (CefApp.startup)");
        }

        if (!mac && !windows) {
            loadIfThere(dir, "libcef.so");
        }

        settings.windowless_rendering_enabled = true;
        cache.mkdirs();
        settings.root_cache_path = cache.getAbsolutePath();
        settings.cache_path = new File(cache, "default").getAbsolutePath();
        settings.persist_session_cookies = true;
        settings.log_file = new File(cache, "chromium.log").getAbsolutePath();
        settings.log_severity = LogSeverity.LOGSEVERITY_WARNING;
        settings.locale = "en-US";
        CefApp.addAppHandler(new CefAppHandlerAdapter(argv) {
            @Override
            public void onBeforeCommandLineProcessing(String process, CefCommandLine line) {
                super.onBeforeCommandLineProcessing(process, line);
                line.appendSwitchWithValue("autoplay-policy", "no-user-gesture-required");
            }
        });
        CefApp app = CefApp.getInstance(argv, settings);
        this.client = app.createClient();
        this.listen();
        log.accept("Chromium " + app.getVersion() + " ready");
    }

    @Override
    public void stop() throws InterruptedException {
        CefApp.getInstance().dispose();
        for (int i = 0; i < 60 && CefApp.getState() != CefApp.CefAppState.TERMINATED; i++) {
            Thread.sleep(50L);
        }
    }

    private static void loadIfThere(File dir, String file) {
        File f = new File(dir, file);
        if (f.isFile()) {
            System.load(f.getAbsolutePath());
        }
    }

    private Engine.Events events(CefBrowser b) {
        PageImpl p = b == null ? null : this.pages.get(b);
        return p == null ? null : p.events;
    }

    private void tell(CefBrowser b, Consumer<Engine.Events> what) {
        Engine.Events e = this.events(b);
        if (e != null) {
            try {
                what.accept(e);
            } catch (Throwable t) {
                this.log.accept("a page's news got lost: " + t);
            }
        }
    }

    // CEF never asks for HTTP auth here, it only fails the load. Passing the login in the URL works.
    private void askToSignIn(CefBrowser browser, PageImpl p, String url) {
        int at = url.indexOf("//") + 2;
        String host = url.substring(at).replaceFirst("[/?#].*", "");
        this.tell(browser, e -> e.signIn(host, url, (user, password) -> {
            if (user != null) {
                p.navigate(url.substring(0, at) + coded(user) + ":" + coded(password == null ? "" : password) + "@" + url.substring(at), null);
                p.signedInto = url;
            }
        }));
    }

    private static String coded(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private void listen() {
        this.client.addRequestHandler(new CefRequestHandlerAdapter() {
            @Override
            public CefResourceRequestHandler getResourceRequestHandler(
                CefBrowser browser, CefFrame frame, CefRequest request, boolean navigation, boolean download, String initiator, BoolRef disableDefault
            ) {
                PageImpl p = navigation && frame != null && frame.isMain() ? CefEngine.this.pages.get(browser) : null;
                String referrer = p == null ? null : p.referrer;
                return referrer == null ? null : new CefResourceRequestHandlerAdapter() {
                    @Override
                    public boolean onBeforeResourceLoad(CefBrowser b, CefFrame f, CefRequest r) {
                        r.setReferrer(referrer, ReferrerPolicy.REFERRER_POLICY_DEFAULT);
                        return false;
                    }
                };
            }

            @Override
            public boolean onOpenURLFromTab(CefBrowser browser, CefFrame frame, String url, boolean gesture) {
                Engine.Events e = CefEngine.this.events(browser);
                if (e == null) {
                    return false;
                }

                CefEngine.this.tell(browser, x -> x.popup(url, true));
                return true;
            }

            @Override
            public void onRenderProcessTerminated(CefBrowser browser, TerminationStatus status, int code, String text) {
                CefEngine.this.tell(browser, Engine.Events::crashed);
            }
        });
        this.client.addLifeSpanHandler(new CefLifeSpanHandlerAdapter() {
            @Override
            public void onAfterCreated(CefBrowser browser) {
                PageImpl p = CefEngine.this.pages.get(browser);
                if (p != null) {
                    p.created();
                }
            }

            @Override
            public void onBeforeClose(CefBrowser browser) {
                CefEngine.this.pages.remove(browser);
            }

            @Override
            public boolean onBeforePopup(CefBrowser browser, CefFrame frame, String target, String name) {
                if (target != null && !target.isEmpty() && CefEngine.this.events(browser) == null) {
                    browser.loadURL(target);
                }

                return true;
            }
        });
        this.client.addLoadHandler(new CefLoadHandlerAdapter() {
            @Override
            public void onLoadingStateChange(CefBrowser browser, boolean isLoading, boolean canGoBack, boolean canGoForward) {
                PageImpl p = CefEngine.this.pages.get(browser);
                if (p != null) {
                    p.loading = isLoading;
                    p.canGoBack = canGoBack;
                    p.canGoForward = canGoForward;
                }
            }

            @Override
            public void onLoadStart(CefBrowser browser, CefFrame frame, TransitionType type) {
                PageImpl p = CefEngine.this.pages.get(browser);
                if (p != null && frame != null && frame.isMain()) {
                    p.error = null;
                    if (p.preload != null) {
                        frame.executeJavaScript(p.preload, frame.getURL(), 0);
                    }

                    String url = frame.getURL();
                    CefEngine.this.tell(browser, e -> e.started(url));
                }
            }

            @Override
            public void onLoadError(CefBrowser browser, CefFrame frame, ErrorCode code, String text, String url) {
                PageImpl p = CefEngine.this.pages.get(browser);
                if (p != null && frame != null && frame.isMain() && code != ErrorCode.ERR_ABORTED) {
                    p.error = text != null && !text.isEmpty() ? text : String.valueOf(code);
                    p.signedInto = null;
                    if (code == ErrorCode.ERR_INVALID_AUTH_CREDENTIALS && url != null && url.startsWith("http")) {
                        CefEngine.this.askToSignIn(browser, p, url.replaceFirst("//[^/@]*@", "//"));
                    }
                }
            }

            @Override
            public void onLoadEnd(CefBrowser browser, CefFrame frame, int status) {
                PageImpl p = CefEngine.this.pages.get(browser);
                if (p != null && frame != null && frame.isMain() && p.signedInto != null && p.error == null) {
                    String url = p.signedInto;
                    p.signedInto = null;
                    frame.executeJavaScript("location.replace('" + url.replace("\\", "%5C").replace("'", "%27") + "')", url, 0);
                }
            }
        });
        this.client.addJSDialogHandler(new CefJSDialogHandlerAdapter() {
            @Override
            public boolean onJSDialog(
                CefBrowser browser, String origin, JSDialogType type, String message, String preset, CefJSDialogCallback callback, BoolRef suppress
            ) {
                if (CefEngine.this.events(browser) == null) {
                    suppress.set(true);
                    return false;
                }

                int kind = type == JSDialogType.JSDIALOGTYPE_ALERT ? 0 : type == JSDialogType.JSDIALOGTYPE_CONFIRM ? 1 : 2;
                AtomicBoolean once = new AtomicBoolean();
                CefEngine.this.tell(browser, e -> e.dialog(kind, origin, message, preset, (ok, text) -> {
                    if (once.compareAndSet(false, true)) {
                        callback.Continue(ok, text == null ? "" : text);
                    }
                }));
                return true;
            }

            @Override
            public boolean onBeforeUnloadDialog(CefBrowser browser, String message, boolean reload, CefJSDialogCallback callback) {
                callback.Continue(true, "");
                return true;
            }

            @Override
            public void onResetDialogState(CefBrowser browser) {
                CefEngine.this.tell(browser, Engine.Events::dialogGone);
            }

            @Override
            public void onDialogClosed(CefBrowser browser) {
                CefEngine.this.tell(browser, Engine.Events::dialogGone);
            }
        });
        this.client.addDisplayHandler(new CefDisplayHandlerAdapter() {
            @Override
            public boolean onConsoleMessage(CefBrowser browser, LogSeverity level, String message, String source, int line) {
                if (message == null || !message.startsWith(PREFIX)) {
                    return CefEngine.this.events(browser) != null;
                }

                PageImpl p = CefEngine.this.pages.get(browser);
                String text = message.substring(PREFIX.length());
                if (p != null) {
                    p.report = text;
                }

                CefEngine.this.tell(browser, e -> e.message(text));
                return true;
            }

            @Override
            public void onTitleChange(CefBrowser browser, String title) {
                PageImpl p = CefEngine.this.pages.get(browser);
                if (p != null && title != null) {
                    p.title = title;
                }
            }

            @Override
            public void onAddressChange(CefBrowser browser, CefFrame frame, String url) {
                PageImpl p = CefEngine.this.pages.get(browser);
                if (p != null && url != null && (frame == null || frame.isMain())) {
                    p.address = url;
                    CefEngine.this.tell(browser, e -> e.address(url));
                }
            }

            @Override
            public void onFullscreenModeChange(CefBrowser browser, boolean on) {
                CefEngine.this.tell(browser, e -> e.fullscreen(on));
            }
        });
        this.client.addContextMenuHandler(new CefContextMenuHandlerAdapter() {
            @Override
            public void onBeforeContextMenu(CefBrowser browser, CefFrame frame, CefContextMenuParams params, CefMenuModel menu) {
                menu.clear();
            }
        });
        this.client.addFocusHandler(new CefFocusHandlerAdapter() {
            @Override
            public void onTakeFocus(CefBrowser browser, boolean next) {
                browser.setFocus(false);
            }
        });
        this.client.addDialogHandler((browser, mode, title, path, filters, extensions, descriptions, callback) -> {
            if (CefEngine.this.events(browser) == null) {
                callback.Cancel();
                return true;
            }

            List<String> kinds = filters == null ? List.of() : new ArrayList<>(filters);
            AtomicBoolean once = new AtomicBoolean();
            CefEngine.this.tell(browser, e -> e.files(mode == FileDialogMode.FILE_DIALOG_OPEN_MULTIPLE, kinds, files -> {
                if (once.compareAndSet(false, true)) {
                    if (files == null || files.isEmpty()) {
                        callback.Cancel();
                    } else {
                        callback.Continue(new Vector<>(files));
                    }
                }
            }));
            return true;
        });
        this.client.addDownloadHandler(new CefDownloadHandler() {
            @Override
            public boolean onBeforeDownload(CefBrowser browser, CefDownloadItem item, String name, CefBeforeDownloadCallback callback) {
                String url = item.getURL();
                String type = item.getMimeType();
                long size = item.getTotalBytes();
                AtomicBoolean once = new AtomicBoolean();
                CefEngine.this.tell(browser, e -> e.download(url, name, type, size, path -> {
                    if (path != null && once.compareAndSet(false, true)) {
                        callback.Continue(path, false);
                    }
                }));
                return true;
            }

            @Override
            public void onDownloadUpdated(CefBrowser browser, CefDownloadItem item, CefDownloadItemCallback callback) {
                if (item.isValid()) {
                    int state = item.isComplete() ? DOWNLOAD_DONE : item.isCanceled() || !item.isInProgress() ? DOWNLOAD_STOPPED : DOWNLOAD_RUNNING;
                    int id = item.getId();
                    String url = item.getURL();
                    String path = item.getFullPath();
                    long done = item.getReceivedBytes();
                    long size = item.getTotalBytes();
                    CefEngine.this.tell(browser, e -> e.downloading(id, url, path, done, size, state));
                }
            }
        });
    }

    private static String text(String json, String name) {
        int i = json.indexOf("\"" + name + "\":\"");
        if (i < 0) {
            return null;
        }

        StringBuilder b = new StringBuilder();

        for (i += name.length() + 4; i < json.length() && json.charAt(i) != '"'; i++) {
            char c = json.charAt(i);
            if (c == '\\' && ++i < json.length()) {
                c = json.charAt(i);
                if (c == 'u' && i + 4 < json.length()) {
                    c = (char)Integer.parseInt(json.substring(i + 1, i + 5), 16);
                    i += 4;
                }
            }

            b.append(c);
        }

        return b.toString();
    }

    @Override
    public String debug() {
        return "pages=" + this.pages.size() + " waiting to close=" + this.pages.values().stream().filter(p -> p.closed).count();
    }

    @Override
    public Engine.Page open(String url, String referrer, int width, int height, FrameSink frames) {
        PageImpl p = new PageImpl(null);
        p.referrer = referrer;
        p.start(new PhoneBrowser(this.client, url, width, height, 1.0, 30, null, frames::frame));
        p.b.resize(width, height);
        return p;
    }

    @Override
    public synchronized Engine.Tab tab(int width, int height, double scale, boolean secret, FrameSink frames, Engine.Events events) {
        if (secret && this.secrets == null) {
            this.secrets = CefRequestContext.createContext(null);
        }

        PageImpl p = new PageImpl(events);
        p.start(new PhoneBrowser(this.client, "about:blank", width, height, scale, 60, secret ? this.secrets : null, frames::frame));
        p.b.resize(width, height);
        return p;
    }

    @Override
    public synchronized void forgetSecrets() {
        if (this.secrets != null) {
            this.secrets.dispose();
            this.secrets = null;
        }
    }

    private final class PageImpl implements Engine.Tab {
        final Engine.Events events;
        PhoneBrowser b;
        volatile String referrer;
        volatile String preload;
        volatile String title;
        volatile String report;
        volatile String address;
        volatile String error;
        volatile String signedInto;
        volatile boolean loading;
        volatile boolean canGoBack;
        volatile boolean canGoForward;
        volatile boolean closed;
        private boolean created;
        private String loadWhenCreated;

        PageImpl(Engine.Events events) {
            this.events = events;
        }

        void start(PhoneBrowser b) {
            this.b = b;
            CefEngine.this.pages.put(b, this);
            b.createImmediately();
        }

        void created() {
            String load;
            boolean close;
            synchronized (this) {
                this.created = true;
                load = this.loadWhenCreated;
                close = this.closed;
            }

            if (close) {
                this.b.close(true);
                return;
            }

            if (this.events != null) {
                this.b.getDevToolsClient().addEventListener((name, what) -> {
                    if (name.equals("Page.windowOpen")) {
                        String url = text(what, "url");
                        boolean asked = what.replace(" ", "").contains("\"userGesture\":true");
                        if (url != null) {
                            CefEngine.this.tell(this.b, e -> e.popup(url, asked));
                        }
                    }
                });
            }

            CefEngine.this.tell(this.b, Engine.Events::ready);
            if (load != null) {
                this.b.loadURL(load);
            }
        }

        @Override
        public void navigate(String url, String referrer) {
            this.referrer = referrer;
            this.title = null;
            this.report = null;
            synchronized (this) {
                if (!this.created) {
                    this.loadWhenCreated = url;
                    return;
                }
            }

            this.b.loadURL(url);
        }

        @Override
        public void close() {
            synchronized (this) {
                if (this.closed) {
                    return;
                }

                this.closed = true;
                if (!this.created) {
                    return;
                }
            }

            this.b.close(true);
        }

        @Override
        public void call(String method, String params, Consumer<String> then) {
            try {
                this.b.getDevToolsClient().executeDevToolsMethod(method, params).whenComplete((answer, problem) -> {
                    if (then != null) {
                        then.accept(problem == null ? answer : null);
                    }
                });
            } catch (RuntimeException e) {
                if (then != null) {
                    then.accept(null);
                }
            }
        }

        @Override
        public void view(int width, int height, double scale) {
            this.b.resize(width, height, scale);
        }

        @Override
        public boolean menuAt(int x, int y) {
            return this.b.menuAt(x, y);
        }

        @Override
        public void click(int x, int y) {
            this.b.click(x, y);
        }

        @Override
        public void script(String js) {
            this.b.executeJavaScript(js, "", 0);
        }

        @Override
        public String report() {
            return this.report;
        }

        @Override
        public String title() {
            return this.title;
        }

        @Override
        public String url() {
            try {
                return this.b.getURL();
            } catch (RuntimeException e) {
                return null;
            }
        }

        @Override
        public String address() {
            return this.address;
        }

        @Override
        public void back() {
            this.b.goBack();
        }

        @Override
        public void forward() {
            this.b.goForward();
        }

        @Override
        public void reload() {
            this.error = null;
            this.b.reload();
        }

        @Override
        public void stopLoading() {
            this.b.stopLoad();
        }

        @Override
        public boolean loading() {
            return this.loading;
        }

        @Override
        public boolean canGoBack() {
            return this.canGoBack;
        }

        @Override
        public boolean canGoForward() {
            return this.canGoForward;
        }

        @Override
        public String loadError() {
            return this.error;
        }

        @Override
        public void resize(int w, int h) {
            this.b.resize(w, h);
        }

        @Override
        public void focus(boolean on) {
            this.b.setFocus(on);
        }

        @Override
        public void repaint() {
            this.b.repaint();
            this.b.setWindowlessFrameRate(60);
        }

        @Override
        public void hidden(boolean hidden) {
            this.b.setWindowlessFrameRate(hidden ? 1 : this.events == null ? 30 : 60);
        }

        @Override
        public void zoom(double level) {
            this.b.setZoomLevel(level);
        }

        @Override
        public void preload(String js) {
            this.preload = js;
        }

        @Override
        public void press(int x, int y) {
            this.b.setFocus(true);
            this.b.press(x, y);
        }

        @Override
        public void drag(int x, int y) {
            this.b.drag(x, y);
        }

        @Override
        public void release(int x, int y) {
            this.b.release(x, y);
        }
    }
}
