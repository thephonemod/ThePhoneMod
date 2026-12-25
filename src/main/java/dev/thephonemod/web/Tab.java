package dev.thephonemod.web;

import dev.thephonemod.games.Rewards;
import dev.thephonemod.media.Images;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

public final class Tab implements WebPage.Host {
    private static int ids;

    public final int id = ++ids;
    public final boolean secret;
    public volatile String url = "";
    public volatile String title = "";
    public WebPage page;
    public final Images.LiveTexture picture;
    public final Images.LiveTexture small;
    public volatile boolean painted;
    public volatile long paints;
    public long seen = System.currentTimeMillis();
    public Tab from;
    public volatile boolean full;
    public volatile boolean crashed;
    public volatile WebPage.Pick pick;
    public final Deque<Ask> asks = new ArrayDeque<>();
    public List<String> fileKinds;
    public boolean manyFiles;
    public Consumer<List<String>> files;
    String typed;
    private boolean triedSearch;
    double returnTo;
    private String visited = "";
    private int[] last;
    private int lastW;
    private int lastH;
    private long wrongSince;
    private final Map<String, Shot> shots = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Shot> e) {
            if (this.size() > 6) {
                e.getValue().texture.clear();
                return true;
            }

            return false;
        }
    };
    private volatile String shownUrl = "";
    // Where this tab has been, oldest first. The running page only knows the part from `base` on, `mine` long
    private final List<Visit> past = new ArrayList<>();
    private int here = -1;
    private int base;
    private int mine;
    private boolean fresh = true;
    private WebPage.Spot spot;
    private volatile int wentBy;
    private long wentAt;
    private int crashes;
    long touchedAt;
    boolean micAllowed;
    volatile int micState;
    public volatile String[] shared;

    public static final class Shot {
        public final Images.LiveTexture texture = new Images.LiveTexture("thephonemod/safari_shot_" + ++ids, true);
    }

    public static final class Visit {
        String key;
        public String url;
        public String title;
        double y;

        Visit(String key, String url, String title) {
            this.key = key;
            this.url = url;
            this.title = title == null ? "" : title;
        }
    }

    public enum Kind {
        ALERT,
        CONFIRM,
        PROMPT,
        SIGN_IN,
        DOWNLOAD,
        POPUP,
        MIC
    }

    public static final class Ask {
        public final Kind kind;
        public final String title;
        public final String message;
        public final String preset;
        private final Consumer<String[]> answer;
        private boolean done;

        Ask(Kind kind, String title, String message, String preset, Consumer<String[]> answer) {
            this.kind = kind;
            this.title = title;
            this.message = message;
            this.preset = preset == null ? "" : preset;
            this.answer = answer;
        }

        void answer(String[] with) {
            if (!this.done) {
                this.done = true;
                this.answer.accept(with);
            }
        }
    }

    Tab(boolean secret) {
        this.secret = secret;
        this.picture = new Images.LiveTexture("thephonemod/safari_" + this.id, true);
        this.small = new Images.LiveTexture("thephonemod/safari_small_" + this.id, true);
    }

    public boolean blank() {
        return this.url.isEmpty();
    }

    public String name() {
        return this.blank() ? "Start Page" : this.title == null || this.title.isBlank() ? Address.shown(this.url) : this.title;
    }

    private static void game(Runnable r) {
        Minecraft.getInstance().execute(r);
    }

    public Ask asking() {
        return this.asks.peek();
    }

    public void answer(String[] with) {
        Ask a = this.asks.poll();
        if (a != null) {
            a.answer(with);
        }
    }

    @Override
    public void picture(int[] argb, int width, int height) {
        synchronized (this.small) {
            this.last = argb;
            this.lastW = width;
            this.lastH = height;
        }

        this.picture.setArgb(argb, width, height);
        this.painted = true;
        this.paints++;
    }

    // CEF sometimes skips the repaint after a resize
    void checkSize(double wide, double high, long now) {
        if (this.page == null || !this.painted || Math.abs(this.lastW - wide) < 3.0 && Math.abs(this.lastH - high) < 3.0) {
            this.wrongSince = 0L;
        } else if (this.wrongSince == 0L) {
            this.wrongSince = now;
        } else if (now - this.wrongSince > 90L) {
            this.wrongSince = now;
            this.page.repaint();
        }
    }

    private void half(Images.LiveTexture into) {
        synchronized (this.small) {
            int[] px = this.last;
            if (px == null || !this.painted) {
                return;
            }

            int w = this.lastW / 2;
            int h = this.lastH / 2;
            int[] out = new int[w * h];

            for (int y = 0; y < h; y++) {
                int a = y * 2 * this.lastW;
                int b = a + this.lastW;

                for (int x = 0; x < w; x++) {
                    int p = px[a + x * 2];
                    int q = px[a + x * 2 + 1];
                    int r = px[b + x * 2];
                    int s = px[b + x * 2 + 1];
                    out[y * w + x] = 0xFF000000
                        | ((p & 0xFF00FF) + (q & 0xFF00FF) + (r & 0xFF00FF) + (s & 0xFF00FF) >>> 2) & 0xFF00FF
                        | ((p & 0xFF00) + (q & 0xFF00) + (r & 0xFF00) + (s & 0xFF00) >>> 2) & 0xFF00;
                }
            }

            into.setArgb(out, w, h);
        }
    }

    public void touchedNow() {
        this.touchedAt = System.currentTimeMillis();
    }

    public void snap() {
        if (!this.blank()) {
            this.half(this.small);
        }
    }

    public Images.LiveTexture shot(String url) {
        Shot s = this.shots.get(Address.plain(url));
        return s != null && s.texture.prepare() ? s.texture : null;
    }

    void forgetPictures() {
        this.picture.clear();
        this.small.clear();
        this.shots.values().forEach(s -> s.texture.clear());
        this.shots.clear();
        this.painted = false;
        synchronized (this.small) {
            this.last = null;
        }
    }

    public void go(String to) {
        this.touchedAt = System.currentTimeMillis();
        this.typed = null;
        this.triedSearch = false;
        this.start(to);
    }

    void goTyped(String to, String typed) {
        this.go(to);
        this.typed = typed;
    }

    private void start(String to) {
        this.url = to;
        this.title = "";
        this.crashed = false;
        this.full = false;
        this.pick = null;
        this.returnTo = 0.0;
        this.dropAsks();
        if (this.page != null) {
            this.page.load(to);
        } else {
            this.cut(this.here + 1);
            this.past.add(new Visit(null, to, ""));
            this.here = this.past.size() - 1;
        }

        Safari.tabsChanged();
    }

    private void cut(int size) {
        while (this.past.size() > Math.max(0, size)) {
            this.past.remove(this.past.size() - 1);
        }
    }

    void began() {
        if (this.past.isEmpty()) {
            this.past.add(new Visit(null, this.url, this.title));
            this.here = 0;
        }

        this.base = Math.max(0, this.here);
        this.mine = 1;
        this.fresh = true;
        this.spot = null;
    }

    private void arrived(WebPage.Spot s) {
        this.spot = s;
        int at = -1;

        for (int i = this.base; i < this.past.size() && i < this.base + this.mine; i++) {
            if (s.key().equals(this.past.get(i).key) && (at < 0 || Math.abs(i - this.here) < Math.abs(at - this.here))) {
                at = i;
            }
        }

        if (at < 0 && this.fresh && s.count() <= 1) {
            at = this.base;
        } else if (at < 0) {
            at = s.count() >= 50 ? this.here + 1 : Math.max(this.base, this.base + s.count() - 1);
            this.cut(at);

            while (this.past.size() < at) {
                Visit v = this.past.get(this.past.size() - 1);
                this.past.add(new Visit(v.key, v.url, v.title));
            }

            this.past.add(new Visit(s.key(), s.url(), ""));
            this.mine = this.past.size() - this.base;
            int over = this.mine - 50;
            if (over > 0) {
                this.base += over;
                this.mine -= over;
            }

            if (this.past.size() > 120) {
                this.past.remove(0);
                this.base--;
                at--;
            }
        }

        this.fresh = false;
        this.here = at;
        Visit v = this.past.get(at);
        v.key = s.key();
        v.url = s.url();
    }

    private int next(boolean back) {
        if (this.page != null && (back ? this.page.canGoBack() : this.page.canGoForward())) {
            int i = this.here + (back ? -1 : 1);
            return i < this.past.size() ? i : -1;
        }

        int i = this.page == null ? this.here + (back ? -1 : 1) : back ? this.base - 1 : this.base + this.mine;
        return i < this.past.size() ? i : -1;
    }

    public boolean canGo(boolean back) {
        return this.next(back) >= 0 || this.page != null && (back ? this.page.canGoBack() : this.page.canGoForward());
    }

    public void go(boolean back) {
        this.touchedNow();
        if (this.page != null && (back ? this.page.canGoBack() : this.page.canGoForward())) {
            this.wentBy = back ? -1 : 1;
            this.wentAt = System.currentTimeMillis();
            if (back) {
                this.page.back();
            } else {
                this.page.forward();
            }
        } else {
            int i = this.next(back);
            if (i >= 0) {
                this.goTo(this.past.get(i));
            }
        }
    }

    public Visit peek(boolean back) {
        int i = this.next(back);
        return i < 0 ? null : this.past.get(i);
    }

    public List<Visit> visits(boolean back) {
        List<Visit> l = new ArrayList<>();
        Visit last = this.here >= 0 && this.here < this.past.size() ? this.past.get(this.here) : null;

        for (int i = this.here + (back ? -1 : 1); i >= 0 && i < this.past.size(); i += back ? -1 : 1) {
            Visit v = this.past.get(i);
            if (last == null || v.key == null || !v.key.equals(last.key)) {
                l.add(v);
            }

            last = v;
        }

        return l;
    }

    public void goTo(Visit v) {
        int i = this.past.indexOf(v);
        if (i < 0 || i == this.here) {
            return;
        }

        this.touchedNow();
        if (this.page != null && i >= this.base && i < this.base + this.mine) {
            this.page.jump(i - this.here);
            return;
        }

        // Chromium has forgotten that one, so it's opened anew
        WebPage p = this.page;
        this.dropAsks();
        this.page = null;
        this.crashed = false;
        this.typed = null;
        this.here = i;
        this.url = v.url;
        this.title = v.title;
        this.returnTo = v.y;
        this.micState = 0;
        if (p != null) {
            p.close();
        }

        Safari.tabsChanged();
    }

    void forgetPast() {
        Visit v = this.here >= 0 && this.here < this.past.size() ? this.past.get(this.here) : null;
        this.past.clear();
        this.here = -1;
        if (v != null) {
            this.past.add(v);
            this.here = 0;
        }

        this.sleep();
        this.shots.values().forEach(s -> s.texture.clear());
        this.shots.clear();
    }

    List<String[]> keepPast() {
        List<String[]> l = new ArrayList<>();

        for (int i = Math.max(0, this.here - 20); i < this.past.size() && i <= this.here + 10; i++) {
            Visit v = this.past.get(i);
            l.add(new String[]{v.url, v.title, String.valueOf(Math.round(v.y)), i == this.here ? "1" : ""});
        }

        return l;
    }

    void takePast(List<String[]> l) {
        for (String[] v : l) {
            if (v != null && v.length == 4 && v[0] != null && (Address.web(v[0]) || "1".equals(v[3]))) {
                Visit x = new Visit(null, v[0], v[1]);
                try {
                    x.y = Double.parseDouble(v[2]);
                } catch (RuntimeException ignored) {
                }

                this.past.add(x);
                if ("1".equals(v[3])) {
                    this.here = this.past.size() - 1;
                }
            }
        }

        if (this.here < 0 || !this.past.get(this.here).url.equals(this.url)) {
            this.past.clear();
            this.here = -1;
        }
    }

    private void dropAsks() {
        while (!this.asks.isEmpty()) {
            this.answer(null);
        }

        if (this.files != null) {
            Consumer<List<String>> f = this.files;
            this.files = null;
            f.accept(null);
        }
    }

    public void reload() {
        this.crashed = false;
        if (this.page != null) {
            if (this.page.error() != null || !this.page.started) {
                this.page.load(this.url);
            } else {
                this.page.reload();
            }
        }
    }

    void follow() {
        WebPage p = this.page;
        if (p == null) {
            return;
        }

        String error = p.error();
        WebPage.Spot s = p.spot;
        if (s != null && !s.equals(this.spot) && !s.url().isEmpty()) {
            this.arrived(s);
            this.wentBy = 0;
            Safari.tabsChanged();
        } else if (this.wentBy != 0 && p.loading()) {
            this.wentBy = 0;
        } else if (this.wentBy != 0 && System.currentTimeMillis() - this.wentAt > 350L) {
            // CEF skips history entries without user interaction
            p.jump(this.wentBy);
            this.wentBy = 0;
        }

        if (error != null && !p.url.isEmpty()) {
            this.url = p.url;
        }

        if (error != null && this.typed != null && !this.triedSearch) {
            this.triedSearch = true;
            String t = this.typed;
            if (error.contains("NAME_NOT_RESOLVED") && !Address.web(t) && !t.contains("/")) {
                this.start(Address.searchFor(t));
                return;
            }

            if ((error.contains("CONNECTION_REFUSED") || error.contains("SSL_PROTOCOL") || error.contains("CONNECTION_CLOSED")) && this.url.startsWith("https://") && !Address.web(t)) {
                this.start("http://" + this.url.substring(8));
                return;
            }
        }

        if (p.started && error == null && !p.url.isEmpty()) {
            boolean moved = !p.url.equals(this.url);
            boolean named = !p.title.equals(this.title);
            this.url = p.url;
            this.title = p.title;
            if (this.here >= 0 && this.here < this.past.size()) {
                Visit v = this.past.get(this.here);
                if (v.url.equals(this.url)) {
                    v.title = this.title;
                    v.y = p.scrollY;
                }
            }

            if (moved || named) {
                Safari.tabsChanged();
            }

            if (Address.web(this.url) && !this.visited.equals(this.url)) {
                this.visited = this.url;
                Rewards.count("pages");
                if (!this.secret) {
                    WebStore.visit(this.url, this.title);
                }

                this.settle();
            } else if (named && !this.secret) {
                WebStore.titled(this.url, this.title);
            }

            if (!p.icon.isEmpty() && p.stage.equals("complete")) {
                SiteIcons.found(this.url, p.icon, !this.secret);
            }

            if (this.returnTo > 0.0 && p.scrollMax >= this.returnTo && !p.stage.equals("loading")) {
                p.ask("scrollTo(0," + this.returnTo + ")", null);
                this.returnTo = 0.0;
            }
        }
    }

    void settle() {
        if (this.page != null) {
            this.page.zoom(WebStore.zoom(Address.host(this.url)));
        }
    }

    @Override
    public void started(String to) {
        String before = this.shownUrl;
        this.shownUrl = to;
        this.wentBy = 0;
        if (Address.web(before) && this.painted && !Address.same(before, to)) {
            Shot s = new Shot();
            this.half(s.texture);
            game(() -> {
                Shot old = this.shots.put(Address.plain(before), s);
                if (old != null) {
                    old.texture.clear();
                }
            });
        }

        game(() -> {
            this.full = false;
            this.pick = null;
            this.micAllowed = false;
        });
    }

    @Override
    public void popup(String to, boolean asked) {
        game(() -> {
            if (!Address.web(to) && !to.startsWith("data:") && !to.startsWith("blob:") && !to.startsWith("file:")) {
                return;
            }

            if (asked || System.currentTimeMillis() - this.touchedAt < 1200L || !Safari.blockPopups()) {
                Safari.open(to, this, this.secret, true);
            } else if (this.asks.stream().noneMatch(a -> a.kind == Kind.POPUP)) {
                this.asks.add(
                    new Ask(Kind.POPUP, "This site is attempting to open a pop-up window", Address.shown(to), null, a -> {
                        if (a != null) {
                            Safari.open(to, this, this.secret, true);
                        }
                    })
                );
            }
        });
    }

    @Override
    public void dialog(int kind, String from, String message, String preset, BiConsumer<Boolean, String> answer) {
        game(() -> this.asks.addFirst(
            new Ask(
                kind == 0 ? Kind.ALERT : kind == 1 ? Kind.CONFIRM : Kind.PROMPT, Address.shown(from), message, preset, a -> answer.accept(a != null, a == null || a.length == 0 ? null : a[0])
            )
        ));
    }

    @Override
    public void dialogGone() {
        game(() -> this.asks.removeIf(a -> a.done || a.kind == Kind.ALERT && this.page == null));
    }

    @Override
    public void fullscreen(boolean on) {
        game(() -> this.full = on);
    }

    @Override
    public void download(String from, String name, String type, long size, Consumer<String> answer) {
        game(() -> {
            boolean empty = this.page != null && !this.page.started;
            String site = Address.shown(this.from != null && empty ? this.from.url : this.url);
            Tab where = this;
            if (empty && this.from != null && Safari.all().contains(this.from)) {
                where = this.from;
                Safari.show(this.from);
            }

            String clean = Downloads.clean(name);
            where.asks.add(new Ask(Kind.DOWNLOAD, "Do you want to download “" + clean + "” on “" + site + "”?", Downloads.size(size), clean, a -> {
                if (a != null) {
                    answer.accept(Downloads.start(from, clean, size));
                } else {
                    answer.accept(null);
                }

                if (empty && this.from != null) {
                    Downloads.closeAfter(this, a == null);
                }
            }));
        });
    }

    @Override
    public void downloading(int id, String from, String path, long done, long size, int state) {
        game(() -> Downloads.progress(id, from, path, done, size, state));
    }

    @Override
    public void files(boolean many, List<String> kinds, Consumer<List<String>> answer) {
        game(() -> {
            this.dropAsks();
            this.manyFiles = many;
            this.fileKinds = kinds;
            this.files = answer;
        });
    }

    @Override
    public void signIn(String host, String to, BiConsumer<String, String> answer) {
        game(() -> this.asks.add(
            new Ask(Kind.SIGN_IN, "Log in to " + host, to.startsWith("https:") ? "Your login information will be sent securely." : "Your password will be sent unencrypted.", null, a -> answer.accept(a == null ? null : a[0], a == null ? null : a[1]))
        ));
    }

    @Override
    public void pick(WebPage.Pick p) {
        this.pick = p;
    }

    @Override
    public void share(String link, String text, String name) {
        if (System.currentTimeMillis() - this.touchedAt < 5000L) {
            this.shared = new String[]{link, text, name};
        }
    }

    @Override
    public void mic(int state) {
        game(() -> {
            this.micState = state;
            if (state != 1) {
                return;
            }

            String h = Address.fullHost(this.url);
            Boolean known = WebStore.mic(h);
            if (known != null) {
                this.micAnswer(known);
            } else if (this.asks.stream().noneMatch(a -> a.kind == Kind.MIC)) {
                this.asks.add(new Ask(Kind.MIC, "“" + Address.shown(this.url) + "” Would Like to Access the Microphone", "", null, a -> {
                    if (!this.secret) {
                        WebStore.mic(h, a != null);
                    }

                    this.micAnswer(a != null);
                }));
            }
        });
    }

    private void micAnswer(boolean yes) {
        if (this.page != null) {
            this.micAllowed = yes;
            this.page.script("window.__plmic&&__plmic." + (yes ? "ok" : "no") + "()");
        }
    }

    @Override
    public void crashed() {
        game(() -> {
            this.dropAsks();
            WebPage p = this.page;
            this.page = null;
            if (p != null) {
                p.close();
            }

            this.crashed = ++this.crashes > 1;
            this.micState = 0;
        });
    }

    void sleep() {
        WebPage p = this.page;
        if (p != null) {
            this.snap();
            this.returnTo = p.scrollY;
            this.dropAsks();
            this.page = null;
            this.full = false;
            this.pick = null;
            this.micState = 0;
            p.close();
        }
    }

    void close() {
        this.sleep();
        this.forgetPictures();
    }
}
