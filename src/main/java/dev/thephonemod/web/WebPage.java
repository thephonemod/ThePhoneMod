package dev.thephonemod.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.thephonemod.browser.api.Engine;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class WebPage implements Engine.Events {
    private static final double DESKTOP_WIDTH = 1100.0;
    private static final String CHROME = "146";
    private static final String PHONE = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + CHROME + ".0.0.0 Mobile Safari/537.36";
    private static final String COMPUTER = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + CHROME + ".0.0.0 Safari/537.36";
    // Speed left after a second of rolling: what UIScrollView calls the normal deceleration rate, 0.998 each millisecond
    private static final double DRAG = -1000.0 * Math.log(0.998);
    private static String agent;
    private static String inPage;

    public interface Host {
        void picture(int[] argb, int width, int height);

        void popup(String url, boolean asked);

        void dialog(int kind, String from, String message, String preset, BiConsumer<Boolean, String> answer);

        void dialogGone();

        void fullscreen(boolean on);

        void download(String url, String name, String type, long size, Consumer<String> answer);

        void downloading(int id, String url, String path, long done, long size, int state);

        void files(boolean many, List<String> kinds, Consumer<List<String>> answer);

        void signIn(String host, String realm, BiConsumer<String, String> answer);

        void pick(Pick pick);

        void share(String url, String text, String title);

        void mic(int state);

        void started(String url);

        void crashed();
    }

    public record Pick(float x, float y, float w, float h, int at, boolean main, List<Choice> choices) {
    }

    public record Choice(String text, String group, boolean off, boolean hidden) {
    }

    public record Spot(String key, int count, String url) {
    }

    private final Executor engine;
    private final Host host;
    private final String key = Long.toHexString(new SecureRandom().nextLong() | 1L << 62) + ":";
    private volatile Engine.Tab tab;
    private volatile boolean ready;
    private volatile String waiting;
    private boolean desktop;
    private boolean dark;
    private volatile double zoom = 1.0;
    private volatile double wide;
    private volatile double high;
    private volatile double sharp;
    // Points to one pixel of the page
    private volatile double factor = 1.0;
    private volatile Integer world;

    public volatile String url = "";
    public volatile String title = "";
    public volatile String icon = "";
    public volatile Spot spot;
    // loading, interactive or complete
    public volatile String stage = "";
    public volatile boolean started;
    public volatile double scrollY;
    public volatile double scrollMax;
    public volatile double pinch = 1.0;
    public volatile int topColor = -1;
    public volatile int paper = -1;
    public volatile int editing;
    // 0 nothing to read, 1 the page has an article, 2 it's shown in Reader
    public volatile int reader;
    public volatile boolean sound;
    public volatile boolean fingerPulls;
    public volatile boolean fingerPushes;
    public volatile boolean fingerMoved;
    public volatile boolean fingerTaken;
    public volatile long focusChangedAt;
    public volatile int chosenStamp;

    public WebPage(Engine e, Executor engine, Host host, boolean secret, double wide, double high, double sharp, double zoom, boolean desktop, boolean dark) {
        this.engine = engine;
        this.host = host;
        this.desktop = desktop;
        this.dark = dark;
        this.wide = wide;
        this.high = high;
        this.sharp = sharp;
        this.zoom = zoom;
        this.shape();
        int w = this.pixels(wide);
        int h = this.pixels(high);
        double s = sharp * this.factor;
        engine.execute(() -> this.tab = e.tab(w, h, s, secret, host::picture, this));
    }

    private void run(Consumer<Engine.Tab> what) {
        this.engine.execute(() -> {
            Engine.Tab t = this.tab;
            if (t != null) {
                what.accept(t);
            }
        });
    }

    public void load(String url) {
        this.stopRolling();
        this.url = url;
        this.title = "";
        this.icon = "";
        this.stage = "loading";
        this.started = false;
        this.editing = 0;
        this.reader = 0;
        if (this.ready) {
            this.run(t -> t.navigate(url, null));
        } else {
            this.waiting = url;
            if (this.ready) {
                this.go();
            }
        }
    }

    private synchronized void go() {
        String to = this.waiting;
        this.waiting = null;
        if (to != null) {
            this.run(t -> t.navigate(to, null));
        }
    }

    public void close() {
        this.stopRolling();
        this.run(Engine.Tab::close);
    }

    public void back() {
        this.stopRolling();
        this.run(Engine.Tab::back);
    }

    public void forward() {
        this.stopRolling();
        this.run(Engine.Tab::forward);
    }

    public void reload() {
        this.stopRolling();
        this.run(Engine.Tab::reload);
    }

    public void stop() {
        this.run(Engine.Tab::stopLoading);
    }

    public boolean canGoBack() {
        Engine.Tab t = this.tab;
        return t != null && t.canGoBack();
    }

    public boolean canGoForward() {
        Engine.Tab t = this.tab;
        return t != null && t.canGoForward();
    }

    public boolean loading() {
        Engine.Tab t = this.tab;
        return t == null || !this.ready || t.loading();
    }

    public String error() {
        Engine.Tab t = this.tab;
        return t == null ? null : t.loadError();
    }

    public double wide() {
        return this.wide;
    }

    public double high() {
        return this.high;
    }

    private int pixels(double points) {
        return Math.max(1, (int)Math.round(points / this.factor));
    }

    // Desktop pages get a wide viewport and are scaled down
    private void shape() {
        this.factor = this.desktop ? Math.min(1.0, this.wide / DESKTOP_WIDTH) * this.zoom : this.zoom;
    }

    public void view(double wide, double high, double sharp) {
        if (wide != this.wide || high != this.high || sharp != this.sharp) {
            this.wide = wide;
            this.high = high;
            this.sharp = sharp;
            this.reshape();
        }
    }

    public void repaint() {
        this.run(Engine.Tab::repaint);
    }

    private void reshape() {
        this.shape();
        int w = this.pixels(this.wide);
        int h = this.pixels(this.high);
        double s = this.sharp * this.factor;
        this.run(t -> t.view(w, h, s));
    }

    public void shown(boolean on) {
        if (!on) {
            this.stopRolling();
        }

        this.run(t -> {
            t.focus(on);
            t.hidden(!on);
        });
    }

    public void zoom(double zoom) {
        if (zoom != this.zoom) {
            this.zoom = zoom;
            this.reshape();
        }
    }

    public double zoom() {
        return this.zoom;
    }

    public void desktop(boolean on) {
        if (on != this.desktop) {
            this.desktop = on;
            this.introduce();
            this.reshape();
        }
    }

    public boolean desktop() {
        return this.desktop;
    }

    public void dark(boolean on) {
        if (on != this.dark) {
            this.dark = on;
            this.colours();
        }
    }

    public void call(String method, JsonObject params, Consumer<JsonObject> then) {
        String p = params == null ? "{}" : ascii(params.toString());
        this.run(t -> t.call(method, p, then == null ? null : answer -> {
            JsonObject o = null;
            try {
                o = answer == null ? null : JsonParser.parseString(answer).getAsJsonObject();
            } catch (RuntimeException ignored) {
            }

            then.accept(o);
        }));
    }

    // Non-ASCII gets mangled on the way to CEF, so escape it
    static String ascii(String json) {
        StringBuilder b = null;

        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c > '~') {
                if (b == null) {
                    b = new StringBuilder(json.length() + 64).append(json, 0, i);
                }

                b.append("\\u").append(Character.forDigit(c >> 12 & 15, 16)).append(Character.forDigit(c >> 8 & 15, 16));
                b.append(Character.forDigit(c >> 4 & 15, 16)).append(Character.forDigit(c & 15, 16));
            } else if (b != null) {
                b.append(c);
            }
        }

        return b == null ? json : b.toString();
    }

    static JsonObject json(Object... pairs) {
        JsonObject o = new JsonObject();

        for (int i = 0; i < pairs.length; i += 2) {
            String k = (String)pairs[i];
            switch (pairs[i + 1]) {
                case null -> {
                }
                case Number n -> o.addProperty(k, n);
                case Boolean b -> o.addProperty(k, b);
                case JsonElement e -> o.add(k, e);
                case Object v -> o.addProperty(k, v.toString());
            }
        }

        return o;
    }

    public void choose(Pick p, int i) {
        if (p.main()) {
            this.ask("P.choose(" + i + ")", null);
            return;
        }

        int by = i < p.at() ? -1 : 1;

        for (int j = p.at(); j != i; ) {
            j += by;
            if (j >= 0 && j < p.choices().size() && !p.choices().get(j).off() && !p.choices().get(j).hidden()) {
                this.key(by < 0 ? "ArrowUp" : "ArrowDown", by < 0 ? "ArrowUp" : "ArrowDown", by < 0 ? 38 : 40, 0, null, null);
            }
        }
    }

    public void ask(String js, Consumer<String> then) {
        this.ask(js, then, true);
    }

    private void ask(String js, Consumer<String> then, boolean again) {
        Integer w = this.world;
        if (w == null) {
            this.call("Page.getFrameTree", null, tree -> {
                String frame = null;
                try {
                    frame = tree.getAsJsonObject("frameTree").getAsJsonObject("frame").get("id").getAsString();
                } catch (RuntimeException ignored) {
                }

                if (frame == null) {
                    done(then, null);
                    return;
                }

                this.call("Page.createIsolatedWorld", json("frameId", frame, "worldName", "phone"), made -> {
                    if (made == null || !made.has("executionContextId")) {
                        done(then, null);
                    } else {
                        this.find(made.get("executionContextId").getAsInt(), 0, js, then, again);
                    }
                });
            });
        } else {
            this.evaluate(w, js, then, again);
        }
    }

    // The isolated world's context id can change after some navigations
    private void find(int first, int tried, String js, Consumer<String> then, boolean again) {
        int id = first - tried;
        if (tried > 40 || id < 1) {
            // agent.js is missing in this one
            this.call("Runtime.evaluate", json("expression", this.agent(), "contextId", first), o -> {
                this.world = first;
                this.evaluate(first, js, then, again);
            });
            return;
        }

        String ours = "typeof P==='object'&&P.k==='" + this.key + "'&&window===top";
        this.call("Runtime.evaluate", json("expression", ours, "returnByValue", true, "contextId", id), o -> {
            boolean yes = false;
            try {
                yes = o != null && o.getAsJsonObject("result").get("value").getAsBoolean();
            } catch (RuntimeException ignored) {
            }

            if (yes) {
                this.world = id;
                this.evaluate(id, js, then, again);
            } else {
                this.find(first, tried + 1, js, then, again);
            }
        });
    }

    private String agent() {
        return resource("agent.js").replace("%KEY%", this.key);
    }

    private void evaluate(Integer world, String js, Consumer<String> then, boolean again) {
        // The answer comes back in basic characters only, for the same reason
        String plain = "(v=>typeof v==='string'?encodeURIComponent(v.toWellFormed?v.toWellFormed():v):null)(" + js + ")";
        this.call("Runtime.evaluate", json("expression", plain, "returnByValue", true, "contextId", world), o -> {
            if (o == null && again) {
                this.world = null;
                this.ask(js, then, false);
                return;
            }

            String v = null;
            try {
                JsonObject r = o == null ? null : o.getAsJsonObject("result");
                v = r != null && r.has("value") && !o.has("exceptionDetails") && r.get("value").isJsonPrimitive()
                    ? URLDecoder.decode(r.get("value").getAsString().replace("+", "%2B"), StandardCharsets.UTF_8)
                    : null;
            } catch (RuntimeException ignored) {
            }

            done(then, v);
        });
    }

    private static void done(Consumer<String> then, String v) {
        if (then != null) {
            then.accept(v);
        }
    }

    public record Under(String link, String text, String image, String alt, boolean field, boolean other, float[] box) {
    }

    public record Chosen(String text, float[] box, float[] first, float[] last) {
        public boolean some() {
            return !this.text.isEmpty();
        }
    }

    public static final Chosen NOTHING = new Chosen("", null, null, null);

    private float[] box(JsonObject o, String name) {
        if (!o.has(name) || !o.get(name).isJsonArray()) {
            return null;
        }

        float[] b = new float[4];

        for (int i = 0; i < 4; i++) {
            b[i] = (float)(o.getAsJsonArray(name).get(i).getAsDouble() * this.factor);
        }

        return b;
    }

    private static String text(JsonObject o, String name) {
        return o.has(name) && o.get(name).isJsonPrimitive() ? o.get(name).getAsString() : "";
    }

    public void under(double x, double y, Consumer<Under> then) {
        this.ask("P.under(" + x / this.factor + "," + y / this.factor + ")", s -> {
            try {
                JsonObject o = JsonParser.parseString(s).getAsJsonObject();
                then.accept(new Under(text(o, "link"), text(o, "text"), text(o, "image"), text(o, "alt"), o.has("field"), o.has("other"), this.box(o, "box")));
            } catch (RuntimeException e) {
                then.accept(null);
            }
        });
    }

    private Consumer<String> chosen(Consumer<Chosen> then) {
        return s -> {
            try {
                JsonObject o = JsonParser.parseString(s).getAsJsonObject();
                then.accept(new Chosen(text(o, "t"), this.box(o, "b"), this.box(o, "s"), this.box(o, "e")));
            } catch (RuntimeException e) {
                then.accept(NOTHING);
            }
        };
    }

    public void word(double x, double y, Consumer<Chosen> then) {
        this.ask("P.word(" + x / this.factor + "," + y / this.factor + ")", this.chosen(then));
    }

    public void stretch(double x, double y, Consumer<Chosen> then) {
        this.ask("P.stretch(" + x / this.factor + "," + y / this.factor + ")", this.chosen(then));
    }

    public void grip(boolean end) {
        this.ask("P.hold(" + end + ")", null);
    }

    public void chosenNow(Consumer<Chosen> then) {
        this.ask("P.chosen()", this.chosen(then));
    }

    public void chooseAll(Consumer<Chosen> then) {
        this.ask("P.all()", this.chosen(then));
    }

    public void image(String url, Consumer<byte[]> then) {
        this.call("Page.getFrameTree", null, tree -> {
            String frame;
            try {
                frame = tree.getAsJsonObject("frameTree").getAsJsonObject("frame").get("id").getAsString();
            } catch (RuntimeException e) {
                then.accept(null);
                return;
            }

            this.call("Page.getResourceContent", json("frameId", frame, "url", url), o -> {
                String data = null;
                try {
                    data = o.get("base64Encoded").getAsBoolean() ? o.get("content").getAsString() : null;
                } catch (RuntimeException e) {
                    int at = url.indexOf(";base64,");
                    data = url.startsWith("data:") && at > 0 ? url.substring(at + 8) : null;
                }

                if (data == null || data.length() > 40000000) {
                    then.accept(null);
                } else if (data.startsWith("/9j/") || data.startsWith("iVBORw0KGgo")) {
                    then.accept(bytes(data));
                } else {
                    // WebP and the like: Chromium can read them, Java can't
                    String js = "(async()=>{const s=atob('" + data.replaceAll("[^A-Za-z0-9+/=]", "") + "'),a=new Uint8Array(s.length);for(let i=0;i<s.length;i++)a[i]=s.charCodeAt(i);"
                        + "const b=await createImageBitmap(new Blob([a])),c=document.createElement('canvas'),k=Math.min(1,2048/Math.max(b.width,b.height));"
                        + "c.width=b.width*k;c.height=b.height*k;c.getContext('2d').drawImage(b,0,0,c.width,c.height);return c.toDataURL('image/png').split(',')[1]})()";
                    this.ask("0", w -> this.call("Runtime.evaluate", json("expression", js, "returnByValue", true, "awaitPromise", true, "contextId", this.world), r -> {
                        String png = null;
                        try {
                            png = r.getAsJsonObject("result").get("value").getAsString();
                        } catch (RuntimeException ignored) {
                        }

                        then.accept(png == null ? null : bytes(png));
                    }));
                }
            });
        });
    }

    private static byte[] bytes(String base64) {
        try {
            return java.util.Base64.getMimeDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public void script(String js) {
        this.call("Runtime.evaluate", json("expression", js), null);
    }

    public void jump(int by) {
        this.stopRolling();
        this.script("history.go(" + by + ")");
    }

    public void forgetEverything(Runnable then) {
        this.call("Network.clearBrowserCookies", null, a -> this.call("Network.clearBrowserCache", null, b -> then.run()));
    }

    private final Object moving = new Object();
    private double nextX;
    private double nextY;
    private boolean moveWaits;
    private int movesOnTheWay;
    private boolean down;
    private boolean menu;
    private int menuX;
    private int menuY;
    private final double[] trackX = new double[32];
    private final double[] trackY = new double[32];
    private final long[] trackT = new long[32];
    private int tracked;

    private static JsonArray points(double... xy) {
        JsonArray a = new JsonArray();

        for (int i = 0; i + 1 < xy.length; i += 2) {
            a.add(json("x", xy[i], "y", xy[i + 1], "id", i / 2, "radiusX", 8, "radiusY", 8));
        }

        return a;
    }

    private void touch(String type, Consumer<JsonObject> then, double... xy) {
        this.call("Input.dispatchTouchEvent", json("type", type, "touchPoints", points(xy)), then);
    }

    public void press(double px, double py) {
        double x = px / this.factor;
        double y = py / this.factor;
        this.stopRolling();
        this.focus();
        Engine.Tab t = this.tab;
        this.menu = t != null && t.menuAt((int)x, (int)y);
        if (this.menu) {
            this.menuX = (int)x;
            this.menuY = (int)y;
            return;
        }

        if (t != null && t.menuAt(-1, -1)) {
            this.key("Escape", "Escape", 27, 0, null, null);
        }

        this.fingerPulls = this.fingerPushes = this.fingerMoved = this.fingerTaken = false;
        synchronized (this.moving) {
            this.down = true;
            this.moveWaits = false;
            this.tracked = 0;
        }

        this.track(x, y);
        this.touch("touchStart", null, x, y);
    }

    private void track(double x, double y) {
        int i = this.tracked++ % this.trackT.length;
        this.trackX[i] = x;
        this.trackY[i] = y;
        this.trackT[i] = System.nanoTime();
    }

    public void move(double px, double py) {
        double x = px / this.factor;
        double y = py / this.factor;
        if (this.menu || !this.down) {
            return;
        }

        this.track(x, y);
        synchronized (this.moving) {
            this.nextX = x;
            this.nextY = y;
            this.moveWaits = true;
            if (this.movesOnTheWay >= 2) {
                return;
            }
        }

        this.sendMove();
    }

    private void sendMove() {
        double x;
        double y;
        synchronized (this.moving) {
            if (!this.moveWaits || !this.down) {
                return;
            }

            this.moveWaits = false;
            this.movesOnTheWay++;
            x = this.nextX;
            y = this.nextY;
        }

        this.touch("touchMove", a -> {
            synchronized (this.moving) {
                this.movesOnTheWay = Math.max(0, this.movesOnTheWay - 1);
            }

            this.sendMove();
        }, x, y);
    }

    private double[] speed() {
        long now = System.nanoTime();
        int n = Math.min(this.tracked, this.trackT.length);
        if (n < 2) {
            return new double[2];
        }

        int newest = (this.tracked - 1) % this.trackT.length;
        int oldest = newest;

        for (int k = 1; k < n; k++) {
            int i = (this.tracked - 1 - k) % this.trackT.length;
            if (now - this.trackT[i] > 90_000_000L) {
                break;
            }

            oldest = i;
        }

        double dt = (this.trackT[newest] - this.trackT[oldest]) / 1.0E9;
        if (dt < 0.004 || now - this.trackT[newest] > 70_000_000L) {
            return new double[2];
        }

        return new double[]{(this.trackX[newest] - this.trackX[oldest]) / dt, (this.trackY[newest] - this.trackY[oldest]) / dt};
    }

    public void release(double px, double py) {
        double x = px / this.factor;
        double y = py / this.factor;
        if (this.menu) {
            this.menu = false;
            int mx = this.menuX;
            int my = this.menuY;
            this.run(t -> t.click(mx, my));
            return;
        }

        synchronized (this.moving) {
            if (!this.down) {
                return;
            }

            this.down = false;
            this.moveWaits = false;
        }

        double[] v = this.speed();
        this.touch("touchEnd", null);
        if (this.fingerMoved && !this.fingerTaken && Math.abs(v[1]) > 120.0 && Math.abs(v[1]) > Math.abs(v[0]) * 1.4) {
            this.roll(x, y, -Math.max(-9000.0, Math.min(9000.0, v[1])));
        }
    }

    public void cancel() {
        this.menu = false;
        synchronized (this.moving) {
            if (!this.down) {
                return;
            }

            this.down = false;
            this.moveWaits = false;
        }

        this.touch("touchCancel", null);
    }

    public void tap(double x, double y) {
        this.press(x, y);
        this.release(x, y);
    }

    private volatile Zooming zooming;

    private static final class Zooming {
        double x;
        double y;
        double now;
        volatile double to;
        volatile boolean stopped;
    }

    public void pinch(double px, double py, double by) {
        this.stopRolling();
        Zooming z = this.zooming;
        if (z != null && !z.stopped) {
            z.to = Math.max(0.1, Math.min(5.0, z.to * by));
            return;
        }

        this.pinchTo(px, py, this.pinch * by);
    }

    public void pinchTo(double px, double py, double to) {
        this.stopRolling();
        Zooming was = this.zooming;
        if (was != null) {
            was.stopped = true;
        }

        Zooming z = new Zooming();
        z.x = px / this.factor;
        z.y = py / this.factor;
        z.now = this.pinch;
        z.to = Math.max(0.1, Math.min(5.0, to));
        this.zooming = z;
        Thread t = new Thread(() -> this.keepZooming(z), "The Phone Mod scrolling");
        t.setDaemon(true);
        t.start();
    }

    private void keepZooming(Zooming z) {
        try {
            for (int i = 0; i < 90 && !z.stopped; i++) {
                double to = z.to;
                double next = Math.abs(to / z.now - 1.0) < 0.004 ? to : z.now * Math.pow(to / z.now, 0.24);
                double by = next / z.now;
                this.call("Emulation.setPageScaleFactor", json("pageScaleFactor", next), null);
                this.wheelNow(z.x, z.y, z.x * (by - 1.0), z.y * (by - 1.0), null);
                z.now = next;
                if (next == to && z.to == to) {
                    break;
                }

                Thread.sleep(13L);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            z.stopped = true;
            if (this.zooming == z) {
                this.zooming = null;
            }
        }
    }

    public void doubleTap(double px, double py) {
        this.ask("P.block(" + px / this.factor + "," + py / this.factor + ")", s -> {
            try {
                JsonArray a = JsonParser.parseString(s).getAsJsonArray();
                double to = a.get(0).getAsDouble();
                this.pinchTo(px, py, to);
            } catch (RuntimeException ignored) {
            }
        });
    }

    private volatile Roll rolling;

    private static final class Roll {
        double x;
        double y;
        double left;
        double leftX;
        double speed;
        long last = System.nanoTime();
        int onTheWay;
        double owedX;
        double owedY;
        volatile boolean stopped;
    }

    public void stopRolling() {
        Roll r = this.rolling;
        if (r != null) {
            r.stopped = true;
            this.rolling = null;
        }
    }

    public boolean rolling() {
        return this.rolling != null;
    }

    private void roll(double x, double y, double speed) {
        Roll r = new Roll();
        r.x = x;
        r.y = y;
        r.speed = speed;
        this.rolling = r;
        Thread t = new Thread(() -> this.keepRolling(r), "The Phone Mod scrolling");
        t.setDaemon(true);
        t.start();
    }

    public void wheel(double px, double py, double pdx, double pdy) {
        double x = px / this.factor;
        double y = py / this.factor;
        double dx = pdx / this.factor;
        double dy = pdy / this.factor;
        Engine.Tab t = this.tab;
        if (t != null && t.menuAt((int)x, (int)y)) {
            this.run(p -> this.wheelNow(x, y, dx, dy, null));
            return;
        }

        Roll r = this.rolling;
        if (r != null && r.speed == 0.0 && !r.stopped) {
            synchronized (r) {
                r.x = x;
                r.y = y;
                r.left = r.left * dy < 0.0 ? dy : r.left + dy;
                r.leftX = r.leftX * dx < 0.0 ? dx : r.leftX + dx;
            }

            if (!r.stopped) {
                return;
            }
        }

        this.stopRolling();
        Roll n = new Roll();
        n.x = x;
        n.y = y;
        n.left = dy;
        n.leftX = dx;
        this.rolling = n;
        Thread th = new Thread(() -> this.keepRolling(n), "The Phone Mod scrolling");
        th.setDaemon(true);
        th.start();
    }

    private void wheelNow(double x, double y, double dx, double dy, Runnable then) {
        this.call(
            "Input.dispatchMouseEvent",
            json("type", "mouseWheel", "x", x, "y", y, "deltaX", dx, "deltaY", dy),
            a -> {
                if (then != null) {
                    then.run();
                }
            }
        );
    }

    private void keepRolling(Roll r) {
        try {
            while (!r.stopped) {
                Thread.sleep(7L);
                long now = System.nanoTime();
                double dt = Math.min(0.1, (now - r.last) / 1.0E9);
                double dx = 0.0;
                double dy;
                boolean over;
                synchronized (r) {
                    r.last = now;
                    if (r.speed != 0.0) {
                        double after = r.speed * Math.exp(-DRAG * dt);
                        dy = (r.speed - after) / DRAG;
                        r.speed = after;
                        over = Math.abs(after) < 14.0;
                    } else {
                        double part = 1.0 - Math.exp(-dt / 0.075);
                        dy = r.left * part;
                        dx = r.leftX * part;
                        over = Math.abs(r.left) < 0.6 && Math.abs(r.leftX) < 0.6;
                        if (over) {
                            dy = r.left;
                            dx = r.leftX;
                            r.stopped = true;
                        }

                        r.left -= dy;
                        r.leftX -= dx;
                    }

                    r.owedX += dx;
                    r.owedY += dy;
                    if (r.onTheWay >= 2 && !over) {
                        continue;
                    }

                    dx = r.owedX;
                    dy = r.owedY;
                    r.owedX = r.owedY = 0.0;
                    if (dx != 0.0 || dy != 0.0) {
                        r.onTheWay++;
                    }
                }

                if (dx != 0.0 || dy != 0.0) {
                    this.wheelNow(r.x, r.y, dx, dy, () -> {
                        synchronized (r) {
                            r.onTheWay--;
                        }
                    });
                }

                if (over || r.speed != 0.0 && (r.speed < 0.0 ? this.scrollY <= 0.0 : this.scrollY >= this.scrollMax) && this.atEnd(r)) {
                    break;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            r.stopped = true;
            if (this.rolling == r) {
                this.rolling = null;
            }
        }
    }

    private boolean atEnd(Roll r) {
        return this.scrollMax > 0.0;
    }

    public void focus() {
        this.run(t -> t.focus(true));
    }

    public void type(String text) {
        this.call("Input.insertText", json("text", text), null);
    }

    // modifiers: 1 Alt, 2 Control, 4 Command, 8 Shift
    public void key(String key, String code, int number, int modifiers, String text, String command) {
        JsonObject o = json("type", text == null ? "rawKeyDown" : "keyDown", "key", key, "code", code, "windowsVirtualKeyCode", number, "nativeVirtualKeyCode", number, "modifiers", modifiers, "text", text, "unmodifiedText", text);
        if (command != null) {
            JsonArray a = new JsonArray();
            a.add(command);
            o.add("commands", a);
        }

        this.call("Input.dispatchKeyEvent", o, null);
        this.call("Input.dispatchKeyEvent", json("type", "keyUp", "key", key, "code", code, "windowsVirtualKeyCode", number, "nativeVirtualKeyCode", number, "modifiers", modifiers), null);
    }

    @Override
    public void ready() {
        this.call("Page.enable", null, null);
        this.call("Page.addScriptToEvaluateOnNewDocument", json("source", this.agent(), "worldName", "phone", "runImmediately", true), null);
        this.call("Page.addScriptToEvaluateOnNewDocument", json("source", resource("page.js")), null);
        this.call("Emulation.setTouchEmulationEnabled", json("enabled", true, "maxTouchPoints", 5), null);
        this.introduce();
        this.colours();
        this.ready = true;
        this.go();
    }

    private void introduce() {
        this.call("Emulation.setDeviceMetricsOverride", json("width", 0, "height", 0, "deviceScaleFactor", 0, "mobile", !this.desktop), null);
        JsonArray brands = new JsonArray();
        brands.add(json("brand", "Chromium", "version", CHROME));
        brands.add(json("brand", "Google Chrome", "version", CHROME));
        brands.add(json("brand", "Not-A.Brand", "version", "24"));
        JsonObject about = this.desktop
            ? json("brands", brands, "platform", "Windows", "platformVersion", "15.0.0", "architecture", "x86", "model", "", "mobile", false)
            : json("brands", brands, "platform", "Android", "platformVersion", "15.0.0", "architecture", "", "model", "Pixel 9", "mobile", true);
        this.call(
            "Emulation.setUserAgentOverride",
            json("userAgent", this.desktop ? COMPUTER : PHONE, "platform", this.desktop ? "Win32" : "Linux armv81", "userAgentMetadata", about),
            null
        );
    }

    private void colours() {
        JsonArray f = new JsonArray();
        f.add(json("name", "prefers-color-scheme", "value", this.dark ? "dark" : "light"));
        this.call("Emulation.setEmulatedMedia", json("features", f), null);
    }

    private static String resource(String name) {
        String have = name.equals("agent.js") ? agent : inPage;
        if (have == null) {
            try (InputStream in = WebPage.class.getResourceAsStream("/assets/thephonemod/web/" + name)) {
                have = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException | NullPointerException e) {
                have = "";
            }

            if (name.equals("agent.js")) {
                agent = have;
            } else {
                inPage = have;
            }
        }

        return have;
    }

    @Override
    public void started(String url) {
        this.host.started(clean(url));
    }

    @Override
    public void address(String url) {
        if (this.waiting == null && this.ready && !(url.equals("about:blank") && !this.started) && !url.startsWith("chrome-error:")) {
            this.url = clean(url);
        }
    }

    private static String clean(String url) {
        return url.startsWith("http") ? url.replaceFirst("^(https?://)[^/?#@]*@", "$1") : url;
    }

    @Override
    public void message(String text) {
        // Pages can log too, only our script knows the key
        if (!text.startsWith(this.key)) {
            return;
        }

        int bar = text.indexOf('|');
        if (bar < 0) {
            return;
        }

        String kind = text.substring(this.key.length(), bar);
        try {
            this.message(kind, bar + 1 == text.length() ? null : JsonParser.parseString(text.substring(bar + 1)));
        } catch (RuntimeException ignored) {
        }
    }

    private void message(String kind, JsonElement what) {
        switch (kind) {
            case "here" -> {
                if (what != null && what.isJsonPrimitive()) {
                    this.world = null;
                    this.started |= !what.getAsString().equals("about:blank");
                    this.scrollY = 0.0;
                    this.editing = 0;
                    this.sound = false;
                    this.stage = "loading";
                    this.host.mic(0);
                }
            }
            case "state" -> {
                JsonObject o = what.getAsJsonObject();
                String u = clean(o.get("u").getAsString());
                if (u.equals("about:blank") && this.waiting != null) {
                    return;
                }

                this.place(o);
                this.stage = o.get("r").getAsString();
                this.title = o.get("t").getAsString();
                this.icon = o.get("i").getAsString();
                this.topColor = 0xFF000000 | o.get("c").getAsInt();
                this.paper = 0xFF000000 | o.get("b").getAsInt();
                this.reader = o.get("d").getAsInt();
                this.edit(o.get("e").getAsInt());
                if (!u.equals("about:blank") && !u.startsWith("chrome-error:")) {
                    this.url = u;
                }

                String k = o.get("k").getAsString();
                Spot s = new Spot(k.isEmpty() ? "?" + this.url : k, o.get("n").getAsInt(), this.url);
                if (!u.equals("about:blank") && !s.equals(this.spot)) {
                    this.spot = s;
                }
            }
            case "y" -> this.place(what.getAsJsonObject());
            case "focus" -> this.edit(what.getAsInt());
            case "touch" -> {
                this.fingerPulls = what.getAsJsonArray().get(0).getAsInt() == 1;
                this.fingerPushes = what.getAsJsonArray().get(1).getAsInt() == 1;
            }
            case "chosen" -> this.chosenStamp++;
            case "drag" -> {
                this.fingerMoved = what.getAsJsonArray().get(0).getAsInt() == 1;
                this.fingerTaken = what.getAsJsonArray().get(1).getAsInt() == 1;
            }
            case "pick" -> {
                JsonObject o = what.getAsJsonObject();
                List<Choice> l = new ArrayList<>();

                for (JsonElement e : o.getAsJsonArray("o")) {
                    JsonObject c = e.getAsJsonObject();
                    l.add(new Choice(c.get("t").getAsString(), c.get("g").getAsString(), c.get("d").getAsBoolean(), c.get("h").getAsBoolean()));
                }

                float f = (float)this.factor;
                this.host.pick(
                    new Pick(
                        o.get("x").getAsFloat() * f, o.get("y").getAsFloat() * f, o.get("w").getAsFloat() * f, o.get("h").getAsFloat() * f, o.get("at").getAsInt(), o.get("main").getAsBoolean(), l
                    )
                );
            }
            case "sound" -> this.sound = what.getAsBoolean();
            case "mic" -> this.host.mic(what.getAsInt());
            case "share" -> {
                JsonObject o = JsonParser.parseString(what.getAsString()).getAsJsonObject();
                this.host.share(o.get("url").getAsString(), o.get("text").getAsString(), o.get("title").getAsString());
            }
            default -> {
            }
        }
    }

    private void place(JsonObject o) {
        this.scrollY = o.get("y").getAsDouble();
        this.scrollMax = o.get("m").getAsDouble();
        this.pinch = o.get("z").getAsDouble();
    }

    private void edit(int now) {
        if (now != this.editing) {
            this.editing = now;
            this.focusChangedAt = System.currentTimeMillis();
        }
    }

    @Override
    public void popup(String url, boolean asked) {
        this.host.popup(url, asked);
    }

    @Override
    public void dialog(int kind, String from, String message, String preset, BiConsumer<Boolean, String> answer) {
        this.host.dialog(kind, from, message, preset, (ok, text) -> {
            if (ok && text != null && !ascii(text).equals(text)) {
                this.call("Page.handleJavaScriptDialog", json("accept", true, "promptText", text), null);
            } else {
                this.engine.execute(() -> answer.accept(ok, text));
            }
        });
    }

    @Override
    public void dialogGone() {
        this.host.dialogGone();
    }

    @Override
    public void fullscreen(boolean on) {
        this.host.fullscreen(on);
    }

    @Override
    public void download(String url, String name, String type, long size, Consumer<String> answer) {
        this.host.download(url, name, type, size, path -> this.engine.execute(() -> answer.accept(path)));
    }

    @Override
    public void downloading(int id, String url, String path, long done, long size, int state) {
        this.host.downloading(id, url, path, done, size, state);
    }

    @Override
    public void files(boolean many, List<String> kinds, Consumer<List<String>> answer) {
        this.host.files(many, kinds, l -> this.engine.execute(() -> answer.accept(l)));
    }

    @Override
    public void signIn(String host, String realm, BiConsumer<String, String> answer) {
        this.host.signIn(host, realm, (user, password) -> this.engine.execute(() -> answer.accept(user, password)));
    }

    @Override
    public void crashed() {
        this.host.crashed();
    }
}
