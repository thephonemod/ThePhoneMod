package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.compat.PhoneSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

abstract class SafariBase extends VideoScreens {
    final PhoneUiBase.Field webKeys = new PhoneUiBase.Field(0);
    float k = 1.0F;
    float dt;
    private long frameAt;
    Line line;

    boolean dark() {
        return !Config.lightMode;
    }

    int ink() {
        return this.dark() ? 0xFFFFFFFF : 0xFF000000;
    }

    int soft() {
        return this.dark() ? 0xFF98989F : 0xFF85858B;
    }

    int faint() {
        return this.dark() ? 0xFF5A5A60 : 0xFFC2C2C7;
    }

    int accent() {
        return this.dark() ? 0xFF0A84FF : 0xFF007AFF;
    }

    int red() {
        return this.dark() ? 0xFFFF453A : 0xFFFF3B30;
    }

    int ground() {
        return this.dark() ? 0xFF1C1C1E : 0xFFF2F2F7;
    }

    int cell() {
        return this.dark() ? 0xFF2C2C2E : 0xFFFFFFFF;
    }

    int hair() {
        return this.dark() ? 0x33FFFFFF : 0x26000000;
    }

    static int mix(int a, int b, float t) {
        int al = Math.round(Mth.lerp(t, a >>> 24, b >>> 24));
        return al << 24 | lerpColor(a, b, t) & 0xFFFFFF;
    }

    static int alpha(int c, float a) {
        return Math.round((c >>> 24) * Math.max(0.0F, Math.min(1.0F, a))) << 24 | c & 0xFFFFFF;
    }

    static boolean bright(int c) {
        return (0.299F * (c >> 16 & 0xFF) + 0.587F * (c >> 8 & 0xFF) + 0.114F * (c & 0xFF)) > 150.0F;
    }

    void beginFrame() {
        long now = System.nanoTime();
        this.dt = Math.min(0.1F, (now - this.frameAt) / 1.0E9F);
        this.frameAt = now;
        Symbols.ps = (float)Math.max(1.0, Minecraft.getInstance().getWindow().getGuiScale());
        this.zones.clear();
        this.holds.clear();
        this.floor = 0;
    }

    static float even(float want) {
        float ps = Symbols.ps;
        float r = Math.round(want * ps) / ps;
        float min = ps >= 3.0F ? 2.0F / ps : 1.0F / ps;
        return Math.max(min, r);
    }

    float text(Gfx g, String s, float x, float y, float size, int color) {
        g.textScaled(s, Symbols.snap(x), Symbols.snap(y), size, color);
        return this.font().width(s) * size;
    }

    void middle(Gfx g, String s, float cx, float y, float size, int color) {
        this.text(g, s, cx - this.font().width(s) * size / 2.0F, y, size, color);
    }

    void fit(Gfx g, String s, float cx, float cy, float size, float room, int color) {
        float w = Math.max(1, this.font().width(s));
        float z = w * size > room ? Math.max(size * 0.74F, room / w) : size;
        this.middle(g, this.cut(s, room / z + 0.5F), cx, cy - 3.6F * z, z, color);
    }

    float fitFrom(Gfx g, String s, float x, float cy, float size, float room, int color) {
        float w = Math.max(1, this.font().width(s));
        float z = w * size > room ? Math.max(size * 0.74F, room / w) : size;
        String shown = this.cut(s, room / z + 0.5F);
        this.text(g, shown, x, cy - 3.6F * z, z, color);
        return this.font().width(shown) * z;
    }

    void right(Gfx g, String s, float x, float y, float size, int color) {
        this.text(g, s, x - this.font().width(s) * size, y, size, color);
    }

    String cut(String s, float room) {
        if (this.font().width(s) <= room) {
            return s;
        }

        int dots = this.font().width("…");
        int n = s.length();

        while (n > 0 && this.font().width(s.substring(0, n)) + dots > room) {
            n -= Math.max(1, (int)((this.font().width(s.substring(0, n)) + dots - room) / 12.0F));
        }

        n = Math.max(0, n);
        if (n > 0 && Character.isHighSurrogate(s.charAt(n - 1))) {
            n--;
        }

        return s.substring(0, n).stripTrailing() + "…";
    }

    List<String> lines(String s, float room, int max) {
        List<String> out = new ArrayList<>();

        for (String p : s.replace("\r", "").split("\n")) {
            out.addAll(this.wrap(p, (int)room));
            if (out.size() > max) {
                break;
            }
        }

        if (out.size() > max) {
            List<String> l = new ArrayList<>(out.subList(0, max));
            l.set(max - 1, this.cut(l.get(max - 1) + " " + out.get(max), room - 4.0F));
            if (!l.get(max - 1).endsWith("…")) {
                l.set(max - 1, l.get(max - 1) + "…");
            }

            return l;
        }

        return out;
    }

    interface Drag {
        boolean wants(float dx, float dy);

        void start(float x, float y);

        void move(float dx, float dy);

        void end(float dx, float dy, float vx, float vy);
    }

    private record Zone(float x1, float y1, float x2, float y2, Drag drag, int at) {
        boolean has(double x, double y) {
            return x >= this.x1 && x < this.x2 && y >= this.y1 && y < this.y2;
        }
    }

    private record Hold(float x1, float y1, float x2, float y2, Runnable action, int at) {
    }

    private final List<Zone> zones = new ArrayList<>();
    private final List<Hold> holds = new ArrayList<>();
    // Blocks touches on everything drawn before this
    int floor;

    void tap(float x1, float y1, float x2, float y2, Runnable r) {
        this.hit((int)Math.floor(x1), (int)Math.floor(y1), (int)Math.ceil(x2), (int)Math.ceil(y2), r);
    }

    void zone(float x1, float y1, float x2, float y2, Drag d) {
        this.zones.add(new Zone(x1, y1, x2, y2, d, this.hits.size()));
    }

    void hold(float x1, float y1, float x2, float y2, Runnable r) {
        this.holds.add(new Hold(x1, y1, x2, y2, r, this.hits.size()));
    }

    void modal(Runnable r) {
        this.floor = this.hits.size();
        this.hit(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, r);
    }

    Drag zoneAt(double x, double y) {
        for (int i = this.zones.size() - 1; i >= 0; i--) {
            Zone z = this.zones.get(i);
            if (z.has(x, y) && z.at >= this.floor) {
                return z.drag;
            }
        }

        return null;
    }

    Drag zoneFor(double x, double y, float dx, float dy) {
        for (int i = this.zones.size() - 1; i >= 0; i--) {
            Zone z = this.zones.get(i);
            if (z.has(x, y) && z.at >= this.floor && z.drag.wants(dx, dy)) {
                return z.drag;
            }
        }

        return null;
    }

    Runnable holdAt(double x, double y) {
        for (int i = this.holds.size() - 1; i >= 0; i--) {
            Hold h = this.holds.get(i);
            if (x >= h.x1 && x < h.x2 && y >= h.y1 && y < h.y2 && h.at >= this.floor) {
                return h.action;
            }
        }

        return null;
    }

    PhoneUiBase.Hit topHit(double x, double y) {
        for (int i = this.hits.size() - 1; i >= this.floor; i--) {
            PhoneUiBase.Hit h = this.hits.get(i);
            if (x >= h.x1() && x < h.x2() && y >= h.y1() && y < h.y2() && h.button() <= 0) {
                return h;
            }
        }

        return null;
    }

    static final class Glide implements Drag {
        float at;
        float max;
        private float speed;
        private boolean held;
        private float from;
        private float wheel;

        void size(float content, float room) {
            this.max = Math.max(0.0F, content - room);
        }

        void reset() {
            this.at = this.speed = this.wheel = 0.0F;
        }

        void update(float dt) {
            if (this.held) {
                return;
            }

            if (Math.abs(this.wheel) > 0.05F) {
                float d = this.wheel * (1.0F - (float)Math.exp(-dt / 0.07));
                this.wheel -= d;
                this.at = Math.max(0.0F, Math.min(this.max, this.at + d));
            }

            if (this.speed != 0.0F) {
                float after = this.speed * (float)Math.exp(-2.0 * dt);
                this.at += (this.speed - after) / 2.0F;
                this.speed = Math.abs(after) < 2.0F ? 0.0F : after;
                if (this.at < 0.0F || this.at > this.max) {
                    this.speed *= (float)Math.exp(-22.0 * dt);
                }
            }

            float home = Math.max(0.0F, Math.min(this.max, this.at));
            if (this.at != home) {
                this.at = home + (this.at - home) * (float)Math.exp(-11.0 * dt);
                if (Math.abs(this.at - home) < 0.1F) {
                    this.at = home;
                }
            }
        }

        void roll(float by) {
            this.speed = 0.0F;
            this.wheel = Math.signum(this.wheel) == -Math.signum(by) ? by : this.wheel + by;
        }

        void show(float top, float bottom, float room) {
            if (top < this.at) {
                this.wheel = top - this.at;
            } else if (bottom > this.at + room) {
                this.wheel = bottom - room - this.at;
            }
        }

        @Override
        public boolean wants(float dx, float dy) {
            return Math.abs(dy) > Math.abs(dx);
        }

        @Override
        public void start(float x, float y) {
            this.held = true;
            this.speed = this.wheel = 0.0F;
            this.from = this.at;
        }

        @Override
        public void move(float dx, float dy) {
            float want = this.from - dy;
            if (want < 0.0F) {
                want *= 0.45F;
            } else if (want > this.max) {
                want = this.max + (want - this.max) * 0.45F;
            }

            this.at = want;
        }

        @Override
        public void end(float dx, float dy, float vx, float vy) {
            this.held = false;
            this.speed = Math.max(-900.0F, Math.min(900.0F, -vy));
        }

        boolean still() {
            return this.speed == 0.0F && !this.held;
        }

        void stop() {
            this.speed = 0.0F;
        }
    }

    void list(Gfx g, Glide glide, float x, float y, float w, float h, java.util.function.Function<Float, Float> rows) {
        glide.update(this.dt);
        int from = this.hits.size();
        int hold = this.holds.size();
        this.zone(x, y, x + w, y + h, glide);
        g.scissor((int)Math.floor(x), Math.round(y), (int)Math.ceil(x + w), Math.round(y + h));
        float top = y - Symbols.snap(glide.at);
        float bottom = rows.apply(top);
        g.endScissor();
        this.clipHits(from, Math.round(y), Math.round(y + h));

        for (int i = this.holds.size() - 1; i >= hold; i--) {
            Hold o = this.holds.get(i);
            if (o.y2 <= y || o.y1 >= y + h) {
                this.holds.remove(i);
            } else {
                this.holds.set(i, new Hold(o.x1, Math.max(o.y1, y), o.x2, Math.min(o.y2, y + h), o.action, o.at));
            }
        }

        glide.size(bottom - top, h);
        if (glide.max > 0.0F && !glide.still()) {
            float bar = Math.max(6.0F, h * h / (h + glide.max));
            float p = Math.max(0.0F, Math.min(1.0F, glide.at / glide.max));
            Symbols.round(g, x + w - 1.8F, y + 1.0F + (h - 2.0F - bar) * p, 1.1F, bar, 0.5F, this.dark() ? 0x88FFFFFF : 0x66000000);
        }
    }

    final class Line {
        final StringBuilder text = new StringBuilder();
        final String hint;
        final boolean hidden;
        final Runnable enter;
        int caret;
        int anchor;
        private float shift;
        private float left;
        private float size;
        private long moved = System.currentTimeMillis();
        String rest = "";
        long changed = System.currentTimeMillis();

        Line(String hint, String text, boolean hidden, Runnable enter) {
            this.hint = hint;
            this.hidden = hidden;
            this.enter = enter;
            this.text.append(text);
            this.anchor = 0;
            this.caret = this.text.length();
        }

        String get() {
            return this.text.toString();
        }

        void set(String s) {
            this.text.setLength(0);
            this.text.append(s);
            this.caret = this.anchor = s.length();
            this.rest = "";
            this.touched();
        }

        private void touched() {
            this.moved = System.currentTimeMillis();
        }

        private String shown() {
            return this.hidden ? "•".repeat(this.text.length()) : this.text.toString();
        }

        boolean some() {
            return this.caret != this.anchor;
        }

        private String picked() {
            return this.text.substring(Math.min(this.caret, this.anchor), Math.max(this.caret, this.anchor));
        }

        void type(String s) {
            StringBuilder b = new StringBuilder();
            s.codePoints().filter(c -> c >= ' ' && c != 127 && c != 167).forEach(b::appendCodePoint);
            int a = Math.min(this.caret, this.anchor);
            this.text.replace(a, Math.max(this.caret, this.anchor), b.toString());
            this.caret = this.anchor = a + b.length();
            if (this.text.length() > 4000) {
                this.text.setLength(4000);
                this.caret = this.anchor = Math.min(this.caret, 4000);
            }

            this.rest = "";
            this.changed = System.currentTimeMillis();
            this.touched();
        }

        private int step(int from, int by, boolean word) {
            int i = from;
            if (!word) {
                i = by < 0 ? (i > 0 ? this.text.offsetByCodePoints(i, -1) : 0) : (i < this.text.length() ? this.text.offsetByCodePoints(i, 1) : i);
                return i;
            }

            while (i + Math.min(0, by) >= 0 && i + Math.min(0, by) < this.text.length() && !Character.isLetterOrDigit(this.text.charAt(i + Math.min(0, by)))) {
                i += by;
            }

            while (i + Math.min(0, by) >= 0 && i + Math.min(0, by) < this.text.length() && Character.isLetterOrDigit(this.text.charAt(i + Math.min(0, by)))) {
                i += by;
            }

            return i;
        }

        boolean key(int key, int modifiers) {
            boolean ctrl = (modifiers & 3264) != 0;
            boolean shift = (modifiers & 3) != 0;
            this.touched();
            switch (key) {
                case 40:
                case 88:
                    this.enter.run();
                    return true;
                case 42:
                case 76:
                    if (!this.rest.isEmpty()) {
                        this.rest = "";
                    } else if (this.some()) {
                        this.type("");
                    } else {
                        this.anchor = this.step(this.caret, key == 42 ? -1 : 1, ctrl || (modifiers & 768) != 0);
                        this.type("");
                    }

                    this.changed = 0L;
                    return true;
                case 79:
                case 80:
                    this.takeRest();
                    if (this.some() && !shift) {
                        this.caret = key == 80 ? Math.min(this.caret, this.anchor) : Math.max(this.caret, this.anchor);
                    } else {
                        this.caret = this.step(this.caret, key == 80 ? -1 : 1, ctrl);
                    }

                    if (!shift) {
                        this.anchor = this.caret;
                    }

                    return true;
                case 74:
                case 77:
                    this.takeRest();
                    this.caret = key == 74 ? 0 : this.text.length();
                    if (!shift) {
                        this.anchor = this.caret;
                    }

                    return true;
                case 4:
                    if (ctrl) {
                        this.anchor = 0;
                        this.caret = this.text.length();
                    }

                    return true;
                case 6:
                case 27:
                    if (ctrl && this.some() && !this.hidden) {
                        Minecraft.getInstance().keyboardHandler.setClipboard(this.picked());
                        if (key == 27) {
                            this.type("");
                        }
                    }

                    return true;
                case 25:
                    if (ctrl) {
                        this.type(Minecraft.getInstance().keyboardHandler.getClipboard().strip().replace('\n', ' '));
                    }

                    return true;
                default:
                    return false;
            }
        }

        void takeRest() {
            if (!this.rest.isEmpty()) {
                this.text.append(this.rest);
                this.rest = "";
                this.caret = this.anchor = this.text.length();
            }
        }

        void draw(Gfx g, float x, float y, float w, float size, int ink) {
            this.size = size;
            boolean on = SafariBase.this.line == this;
            String s = this.shown();
            float at = SafariBase.this.font().width(s.substring(0, Math.min(this.caret, s.length()))) * size;
            float all = SafariBase.this.font().width(s) * size;
            if (at - this.shift > w - 2.0F) {
                this.shift = at - w + 2.0F;
            } else if (at - this.shift < 0.0F) {
                this.shift = Math.max(0.0F, at - w * 0.3F);
            }

            if (all < w - 2.0F) {
                this.shift = 0.0F;
            }

            this.left = Symbols.snap(x - this.shift);
            float h = 8.0F * size;
            g.scissor((int)Math.floor(x), (int)Math.floor(y - 3.0F), (int)Math.ceil(x + w), (int)Math.ceil(y + h + 3.0F));
            if (s.isEmpty()) {
                SafariBase.this.text(g, SafariBase.this.cut(this.hint, w / size), x, y, size, SafariBase.this.soft());
            }

            if (on && this.some()) {
                float a = this.left + SafariBase.this.font().width(s.substring(0, Math.min(this.caret, this.anchor))) * size;
                float b = this.left + SafariBase.this.font().width(s.substring(0, Math.max(this.caret, this.anchor))) * size;
                Symbols.rect(g, a - 0.3F, y - 1.2F, b - a + 0.6F, h + 2.0F, SafariBase.this.dark() ? 0xFF2A5A94 : 0xFFB9D7FB);
            }

            SafariBase.this.text(g, s, this.left, y, size, ink);
            if (on && !this.rest.isEmpty() && !this.some()) {
                float rw = SafariBase.this.font().width(this.rest) * size;
                Symbols.rect(g, this.left + all, y - 1.2F, rw + 0.4F, h + 2.0F, SafariBase.this.dark() ? 0xFF2A5A94 : 0xFFB9D7FB);
                SafariBase.this.text(g, this.rest, this.left + all, y, size, ink);
            } else if (on && !this.some() && (System.currentTimeMillis() - this.moved) % 1000L < 560L) {
                Symbols.rect(g, this.left + at - 0.2F, y - 1.4F, Math.max(1.0F / Symbols.ps, 0.5F), h + 2.2F, SafariBase.this.accent());
            }

            g.endScissor();
        }

        private int near(float x) {
            String s = this.shown();
            int best = 0;
            float d = Float.MAX_VALUE;

            for (int i = 0; i <= s.length(); i++) {
                float e = Math.abs(this.left + SafariBase.this.font().width(s.substring(0, i)) * this.size - x);
                if (e > d) {
                    break;
                }

                d = e;
                best = i;
            }

            return best;
        }

        void place(float x, boolean keep) {
            this.takeRest();
            this.caret = this.near(x);
            if (!keep) {
                this.anchor = this.caret;
            }

            this.touched();
        }

        void all() {
            this.anchor = 0;
            this.caret = this.text.length();
        }
    }

    void lineBox(Gfx g, Line l, float x, float y, float w, float h, float size, int ink) {
        this.tap(x, y, x + w, y + h, () -> {
            boolean was = this.line == l;
            this.typeIn(l);
            if (was) {
                l.place((float)this.clickX, false);
            } else {
                l.all();
            }
        });
        this.zone(x, y, x + w, y + h, new Drag() {
            @Override
            public boolean wants(float dx, float dy) {
                return SafariBase.this.line == l && Math.abs(dx) > Math.abs(dy);
            }

            private float from;

            @Override
            public void start(float sx, float sy) {
                this.from = sx;
                l.place(sx, false);
            }

            @Override
            public void move(float dx, float dy) {
                l.place(this.from + dx, true);
            }

            @Override
            public void end(float dx, float dy, float vx, float vy) {
            }
        });
        l.draw(g, x, y + (h - 7.0F * size) / 2.0F, w, size, ink);
    }

    void typeIn(Line l) {
        this.line = l;
        this.focused = l == null ? null : this.webKeys;
    }

    static boolean ctrlHeld() {
        return Compat.keyDown(224) || Compat.keyDown(228) || Compat.keyDown(227) || Compat.keyDown(231);
    }

    static boolean shiftHeld() {
        return Compat.keyDown(225) || Compat.keyDown(229);
    }

    static void click() {
        PhoneSounds.play(PhoneSounds.Kind.TAP);
    }

    static String clipboard() {
        String s = Minecraft.getInstance().keyboardHandler.getClipboard();
        return s == null ? "" : s;
    }

    void copy(String s, String said) {
        Minecraft.getInstance().keyboardHandler.setClipboard(s);
        this.toast(said);
    }
}
