package dev.thephonemod.web;

import com.google.gson.Gson;
import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.AudioIO;
import dev.thephonemod.media.Chromium;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import javax.sound.sampled.TargetDataLine;

public final class Safari {
    // So many pages are kept running. More are only remembered: every running one takes a good hundred megabytes
    private static final int RUNNING = 3;
    private static final int MAX_TABS = 200;
    private static final long REST_MS = 10L * 60000L;
    private static final List<Tab> tabs = new ArrayList<>();
    private static Tab front;
    private static Tab openFront;
    private static Tab secretFront;
    private static boolean loaded;
    private static double wide = 393.0;
    private static double high = 700.0;
    private static double sharp = 1.0;
    private static double nextWide;
    private static double nextHigh;
    private static double nextSharp;
    private static long shapeAt;
    private static long lookedAt;
    private static long tickedAt;
    private static boolean showing;
    private static final List<String[]> closed = new ArrayList<>();

    private Safari() {
    }

    private static final class Saved {
        int front;
        List<One> tabs = new ArrayList<>();
    }

    private static final class One {
        String url;
        String title;
        double y;
        List<String[]> past;
    }

    private static void load() {
        if (loaded) {
            return;
        }

        loaded = true;
        try {
            String s = WebStore.read("safari-tabs.json");
            Saved v = s == null ? null : new Gson().fromJson(s, Saved.class);
            if (v != null && v.tabs != null) {
                for (One o : v.tabs) {
                    if (o != null && (o.url == null || o.url.isEmpty() || Address.web(o.url)) && tabs.size() < MAX_TABS) {
                        Tab t = new Tab(false);
                        t.url = o.url == null ? "" : o.url;
                        t.title = o.title == null ? "" : o.title;
                        t.returnTo = o.y;
                        if (o.past != null) {
                            t.takePast(o.past);
                        }

                        tabs.add(t);
                    }
                }

                if (!tabs.isEmpty()) {
                    front = tabs.get(Math.max(0, Math.min(tabs.size() - 1, v.front)));
                }
            }
        } catch (RuntimeException e) {
            ThePhoneMod.LOG.warn("The Phone Mod: couldn't read Safari's tabs", e);
        }

        if (tabs.isEmpty()) {
            front = new Tab(false);
            tabs.add(front);
        }

        openFront = front;
    }

    static void tabsChanged() {
        WebStore.write("safari-tabs.json", () -> {
            Saved v = new Saved();

            for (Tab t : tabs) {
                if (!t.secret) {
                    if (t == front || t == openFront && front != null && front.secret) {
                        v.front = v.tabs.size();
                    }

                    One o = new One();
                    o.url = t.url;
                    o.title = t.title;
                    o.y = t.page != null ? t.page.scrollY : t.returnTo;
                    o.past = t.keepPast();
                    v.tabs.add(o);
                }
            }

            return new Gson().toJson(v);
        });
    }

    public static List<Tab> all() {
        load();
        return tabs;
    }

    public static List<Tab> of(boolean secret) {
        load();
        List<Tab> l = new ArrayList<>();

        for (Tab t : tabs) {
            if (t.secret == secret && !Downloads.hides(t)) {
                l.add(t);
            }
        }

        return l;
    }

    public static Tab front() {
        load();
        return front;
    }

    public static void show(Tab t) {
        if (t == null || t == front || !tabs.contains(t)) {
            return;
        }

        if (front != null) {
            front.seen = System.currentTimeMillis();
            front.snap();
            if (front.page != null) {
                front.page.shown(false);
            }
        }

        front = t;
        t.seen = System.currentTimeMillis();
        if (t.secret) {
            secretFront = t;
        } else {
            openFront = t;
        }

        if (t.page != null && showing) {
            t.page.view(wide, high, sharp);
            t.page.shown(true);
        }

        tabsChanged();
    }

    public static void secret(boolean on) {
        load();
        Tab t = on ? secretFront : openFront;
        if (t == null || !tabs.contains(t)) {
            List<Tab> l = of(on);
            t = l.isEmpty() ? null : l.get(l.size() - 1);
        }

        if (t == null) {
            t = open("", null, on, false);
        }

        show(t);
    }

    public static Tab open(String url, Tab from, boolean secret, boolean show) {
        load();
        if (tabs.size() >= MAX_TABS) {
            Tab oldest = tabs.stream().filter(x -> x != front).min((a, b) -> Long.compare(a.seen, b.seen)).orElse(null);
            if (oldest != null) {
                close(oldest);
            }
        }

        Tab t = new Tab(secret);
        t.from = from;
        int at = from == null ? -1 : tabs.indexOf(from);
        tabs.add(at < 0 ? tabs.size() : at + 1, t);
        if (!url.isEmpty()) {
            t.go(url);
        }

        if (show) {
            show(t);
        } else {
            tabsChanged();
        }

        return t;
    }

    public static void close(Tab t) {
        int at = tabs.indexOf(t);
        if (at < 0) {
            return;
        }

        List<Tab> same = of(t.secret);
        int i = same.indexOf(t);
        if (!t.secret && !t.blank()) {
            closed.add(0, new String[]{t.url, t.title});
            if (closed.size() > 30) {
                closed.remove(closed.size() - 1);
            }
        }

        if (front == t) {
            Tab next = t.from != null && t.from.secret == t.secret && tabs.contains(t.from) ? t.from : null;
            if (next == null && same.size() > 1) {
                next = same.get(i > 0 ? i - 1 : 1);
            }

            if (next == null) {
                next = open("", null, t.secret, false);
            }

            show(next);
        }

        tabs.remove(t);
        t.close();
        if (openFront == t) {
            openFront = null;
        }

        if (secretFront == t) {
            secretFront = null;
        }

        if (t.secret && tabs.stream().noneMatch(x -> x.secret && x.page != null)) {
            Chromium.run(e -> e.forgetSecrets());
        }

        tabsChanged();
    }

    public static void closeAll(boolean secret) {
        for (Tab t : of(secret)) {
            t.from = null;
        }

        Tab fresh = open("", null, secret, false);
        if (front != null && front.secret == secret) {
            show(fresh);
        }

        for (Tab t : of(secret)) {
            if (t != fresh) {
                close(t);
            }
        }
    }

    public static void move(Tab t, Tab to) {
        int a = tabs.indexOf(t);
        int b = tabs.indexOf(to);
        if (a >= 0 && b >= 0 && a != b) {
            tabs.remove(a);
            tabs.add(b, t);
            tabsChanged();
        }
    }

    public static List<String[]> recentlyClosed() {
        return Collections.unmodifiableList(closed);
    }

    public static boolean reopen() {
        if (closed.isEmpty()) {
            return false;
        }

        String[] c = closed.remove(0);
        open(c[0], null, false, true).title = c[1];
        return true;
    }

    public static void forgetClosed() {
        closed.clear();
    }

    public static void go(String typed) {
        String t = typed.strip();
        if (!t.isEmpty()) {
            String url = Address.typed(t);
            if (url == null) {
                front().go(Address.searchFor(t));
            } else {
                front().goTyped(url, t);
            }
        }
    }

    public static boolean blockPopups() {
        return Config.flag("safari.popups", true);
    }

    public static void shape(double w, double h, double s) {
        if (w != nextWide || h != nextHigh || s != nextSharp) {
            nextWide = w;
            nextHigh = h;
            nextSharp = s;
            shapeAt = System.currentTimeMillis();
        }
    }

    public static void frame() {
        load();
        long now = System.currentTimeMillis();
        lookedAt = now;
        boolean fresh = !showing;
        showing = true;
        if ((wide != nextWide || high != nextHigh || sharp != nextSharp) && nextWide > 0.0 && (fresh || now - shapeAt > 40L || front.page == null)) {
            wide = nextWide;
            high = nextHigh;
            sharp = nextSharp;
            if (front.page != null) {
                front.page.view(wide, high, sharp);
            }
        }

        if (fresh && front.page != null) {
            front.page.view(wide, high, sharp);
            front.page.shown(true);
            front.page.ask("P.again()", null);
        }

        front.seen = now;
        wake(front);
        if (front.page != null) {
            front.page.dark(!Config.lightMode);
            front.checkSize(wide * sharp, high * sharp, now);
        }
    }

    private static void wake(Tab t) {
        if (t.page == null && !t.blank() && !t.crashed && Chromium.engine() != null) {
            boolean desktop = WebStore.desktop(Address.host(t.url));
            double y = t.returnTo;
            t.page = new WebPage(
                Chromium.engine(), Chromium.thread(), t, t.secret, wide, high, sharp, WebStore.zoom(Address.host(t.url)), desktop, !Config.lightMode
            );
            t.began();
            t.page.load(t.url);
            t.returnTo = y;
            if (t != front) {
                t.page.shown(false);
            }
        }
    }

    public static void tick() {
        if (!loaded) {
            return;
        }

        long now = System.currentTimeMillis();
        long stood = now - tickedAt - 50L;
        tickedAt = now;
        if (stood > 0L) {
            // A lag spike isn't leaving the app, don't pause videos for it
            lookedAt = Math.min(now, lookedAt + stood);
        }

        if (showing && now - lookedAt > 400L) {
            showing = false;
            if (front.page != null) {
                front.snap();
                front.page.ask("P.pause()", null);
                front.page.shown(false);
            }

            tabsChanged();
        }

        int running = 0;

        for (Tab t : new ArrayList<>(tabs)) {
            if (t.page != null) {
                t.follow();
                running++;
            }
        }

        if (running > 0) {
            boolean rest = !showing && now - lookedAt > REST_MS;
            int over = running - RUNNING;
            if (rest || over > 0) {
                List<Tab> l = new ArrayList<>(tabs);
                l.removeIf(t -> t.page == null || !rest && (t == front || t.page.sound || t.micState == 2 || Downloads.hides(t) || !t.asks.isEmpty()));
                l.sort((a, b) -> Long.compare(a.seen, b.seen));

                for (int i = 0; i < l.size() && (rest || i < over); i++) {
                    if (!Downloads.busy()) {
                        l.get(i).sleep();
                    }
                }
            }
        }

        micTick();
    }

    public static void forget(long since, boolean alsoTabs, Runnable after) {
        Runnable then = () -> net.minecraft.client.Minecraft.getInstance().execute(() -> {
            // Running pages would write their cookies back
            for (Tab t : tabs) {
                if (!t.secret) {
                    t.forgetPast();
                }
            }

            tabsChanged();
            after.run();
        });
        WebStore.forgetSince(since);
        forgetClosed();
        SiteIcons.forgetAll();
        if (alsoTabs) {
            closeAll(false);
        }

        Tab any = tabs.stream().filter(t -> t.page != null && !t.secret).findFirst().orElse(null);
        if (any != null) {
            any.page.forgetEverything(then);
        } else if (Chromium.engine() != null) {
            // Any page will do for this, so one is opened and closed again
            Tab t = new Tab(false);
            t.page = new WebPage(Chromium.engine(), Chromium.thread(), t, false, 50.0, 50.0, 1.0, 1.0, false, false);
            t.page.load("about:blank");
            t.page.forgetEverything(() -> {
                WebPage p = t.page;
                net.minecraft.client.Minecraft.getInstance().execute(() -> {
                    p.close();
                    t.forgetPictures();
                });
                then.run();
            });
        } else {
            then.run();
        }
    }

    private static volatile boolean micOn;
    private static volatile boolean micMuted;
    private static volatile float micLevel;
    private static final ConcurrentLinkedQueue<byte[]> micQueue = new ConcurrentLinkedQueue<>();
    private static long micIdle;

    public static Tab listening() {
        for (Tab t : tabs) {
            if (t.micState == 2 && t.micAllowed && t.page != null) {
                return t;
            }
        }

        return null;
    }

    public static boolean micMuted() {
        return micMuted;
    }

    public static void micMuted(boolean on) {
        micMuted = on;
    }

    public static float micLevel() {
        return micLevel;
    }

    private static void micTick() {
        Tab t = listening();
        if (t == null) {
            if (micOn && System.currentTimeMillis() - micIdle > 2000L) {
                micOn = false;
                micQueue.clear();
            }

            return;
        }

        micIdle = System.currentTimeMillis();
        if (!micOn) {
            micStart();
        }

        byte[] b;

        while ((b = micQueue.poll()) != null) {
            t.page.script("window.__plmic&&__plmic.push('" + Base64.getEncoder().encodeToString(micMuted ? new byte[b.length] : b) + "')");
        }
    }

    private static void micStart() {
        micOn = true;
        micQueue.clear();
        Thread th = new Thread(() -> {
            try (TargetDataLine line = AudioIO.openMic48()) {
                byte[] buf = new byte[1920];

                while (micOn) {
                    int n = line.read(buf, 0, buf.length);
                    if (n > 0) {
                        long sum = 0L;

                        for (int i = 0; i + 1 < n; i += 2) {
                            int v = (short)(buf[i] & 0xFF | buf[i + 1] << 8);
                            sum += (long)v * v;
                        }

                        micLevel = micMuted ? 0.0F : (float)Math.min(1.0, Math.sqrt((double)sum / Math.max(1, n / 2)) / 8000.0);
                        micQueue.add(Arrays.copyOf(buf, n));

                        while (micQueue.size() > 50) {
                            micQueue.poll();
                        }
                    }
                }

                line.stop();
            } catch (Exception e) {
                ThePhoneMod.LOG.warn("The Phone Mod: Safari couldn't use the microphone", e);
                net.minecraft.client.Minecraft.getInstance().execute(() -> ThePhoneMod.ui().toast("The microphone isn't available"));
            } finally {
                micLevel = 0.0F;
            }
        }, "The Phone Mod Safari microphone");
        th.setDaemon(true);
        th.start();
    }
}
