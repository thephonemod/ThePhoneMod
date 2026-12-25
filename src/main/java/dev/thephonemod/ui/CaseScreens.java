package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.BlockArt;
import dev.thephonemod.games.CaseDesign;
import dev.thephonemod.games.CaseDesign.Mix;
import dev.thephonemod.games.CaseDesign.Shape;
import dev.thephonemod.games.CaseDesign.Sticker;
import dev.thephonemod.games.CaseDesign.Stickers;
import dev.thephonemod.games.Cases;
import dev.thephonemod.games.Cosmetics;
import dev.thephonemod.games.PhoneArt;
import dev.thephonemod.games.Rewards;
import dev.thephonemod.tools.PixelArt;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

abstract class CaseScreens extends SettingsScreens {
    static final int[] SWATCHES = new int[]{
        16416882, 16748472, 16731549, 15022389, 16747586, 16765503, 9166926, 3055195, 9433291, 46296, 5941759, 3103699, 8081376, 12031222, 16119285, 1842210
    };
    private static final String[] TABS = {"Block", "Mix", "Shape", "Trim", "Stickers"};
    private static final int CELL = 17;
    CaseDesign making;
    private int makingAt = -1;
    private boolean makingNew;
    private int makerTab;
    private final int[] makerScroll = new int[TABS.length];
    private int picked = -1;
    private boolean moving;
    private float grabX;
    private float grabY;
    private int colorSide;
    final PhoneUiBase.Field blockSearch = new PhoneUiBase.Field(24);
    final PhoneUiBase.Field caseName = new PhoneUiBase.Field(16);
    private String searched = "";
    private List<String> found = List.of();
    private int confirmRemove = -1;

    private static long clockMs() {
        return System.currentTimeMillis();
    }

    static void phoneBack(Gfx g, String finish, CaseDesign c, int x, int y, int h) {
        int w = Math.round(h * PhoneArt.W / (float)PhoneArt.H);
        String key = "back:" + finish + ":" + (c == null ? "" : c.encode());
        SpriteCache.draw(g, key, PhoneArt.W, PhoneArt.H, x, y, w, h, PhoneArt.moving(c) ? 100L : 0L, (px, py) -> PhoneArt.back(finish, c, px, py, clockMs()));
    }

    static void phoneFront(Gfx g, String finish, CaseDesign c, int x, int y, int w, int h) {
        float kx = w / 48.0F;
        float ky = h / 96.0F;
        String key = "front:" + finish + ":" + (c == null ? "" : c.encode());
        SpriteCache.draw(
            g,
            key,
            PhoneArt.W,
            PhoneArt.H,
            x - Math.round(12 * kx),
            y - Math.round(12 * ky),
            Math.round(PhoneArt.W * kx),
            Math.round(PhoneArt.H * ky),
            PhoneArt.moving(c) ? 100L : 0L,
            (px, py) -> PhoneArt.front(finish, c, px, py, clockMs())
        );
    }

    static void material(Gfx g, String id, int x, int y, int size) {
        boolean fx = id.startsWith("fx:");
        boolean moves = fx ? CaseDesign.fx(id) != null && Cosmetics.animated(CaseDesign.fx(id)) : BlockArt.block(id).moving();
        SpriteCache.draw(g, "mat:" + id, 16, 16, x, y, size, size, moves ? 100L : 0L, (px, py) -> {
            int c = fx ? CaseDesign.pixel(id, px * 14 / 16, 4 + py, clockMs()) : BlockArt.block(id).at(px, py, clockMs());
            return c >>> 24 == 255 ? c : 0;
        });
        if (!fx && BlockArt.block(id).cover() < 0.99F) {
            g.fill(x, y, x + size, y + size, 0x30FFFFFF);
        }
    }

    static void sticker(Gfx g, String art, int x, int y, int size) {
        BlockArt.Tex t = Stickers.art(art);
        int n = Math.max(t.w(), t.h());
        SpriteCache.draw(g, "sticker:" + art, t.w(), t.h(), x + (size - size * t.w() / n) / 2, y + (size - size * t.h() / n) / 2, size * t.w() / n, size * t.h() / n, t.moving() ? 100L : 0L, (px, py) -> t.at(px, py, clockMs()));
    }

    private void coin(Gfx g, int x, int y) {
        g.fill(x, y, x + 4, y + 4, 0xFF8A5A00);
        g.fill(x, y, x + 3, y + 3, 0xFFFFC300);
    }

    private void outline(Gfx g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    int drawCases(Gfx g, int y) {
        List<CaseDesign> mine = Cases.saved();
        int cols = Math.max(3, (this.sw - 6) / 42);
        int cw = (this.sw - 8) / cols;
        int ch = cw * 5 / 3 + 11;
        y = this.heading(g, "My cases", y);

        for (int i = 0; i <= mine.size(); i++) {
            int x = this.sx + 4 + i % cols * cw;
            int cy = y + i / cols * (ch + 3);
            if (i == mine.size()) {
                roundRect(g, x + 1, cy, cw - 2, ch, 5, 0xFF1C2B4A);
                Icons.centered(g, Icons.PLUS, x + cw / 2, cy + ch / 2 - 6, 11.0F, 0xFF6AA8FF);
                this.centeredScaled(g, "New case", x + cw / 2, cy + ch - 9, 0.5F, 0xFF9CC4FF);
                this.hit(x, cy, x + cw, cy + ch, () -> {
                    if (Cases.saved().size() >= Cases.MAX_SAVED) {
                        this.toast("Remove a case first");
                    } else {
                        this.startCase(CaseDesign.PLAIN, -1);
                    }
                });
            } else {
                CaseDesign d = mine.get(i);
                boolean on = Cases.isWorn(d);
                int at = i;
                this.caseCard(g, d, x, cy, cw, ch, on ? 0xFF1F4A2B : 0xFF1C1C22, on ? "On" : null);
                this.hit(x, cy, x + cw, cy + ch, () -> {
                    this.confirmRemove = -1;
                    Cases.wear(Cases.isWorn(d) ? null : d);
                    ThePhoneMod.playClick(1.4F);
                });
                int bx = x + cw - 7;
                Icons.centered(g, Icons.PENCIL, bx, cy + 7, 7.0F, -1);
                this.hit(bx - 7, cy, bx + 6, cy + 14, () -> this.startCase(d, at));
                boolean sure = this.confirmRemove == at;
                Icons.centered(g, sure ? Icons.CHECK : Icons.TRASH, x + 7, cy + 7, 7.0F, sure ? 0xFFFF5A4F : 0xFF8A8A92);
                this.hit(x, cy, x + 13, cy + 14, () -> {
                    if (this.confirmRemove == at) {
                        this.confirmRemove = -1;
                        Cases.remove(at);
                    } else {
                        this.confirmRemove = at;
                        this.toast("Tap again to remove");
                    }
                });
            }
        }

        y += (mine.size() / cols + 1) * (ch + 3) + 3;
        y = this.heading(g, "Ready-made", y);

        for (int i = 0; i < Cases.READY.size(); i++) {
            CaseDesign d = Cases.READY.get(i);
            int x = this.sx + 4 + i % cols * cw;
            int cy = y + i / cols * (ch + 3);
            int cost = Cases.price(d);
            this.caseCard(g, d, x, cy, cw, ch, 0xFF1C1C22, cost > 0 ? cost + "" : null);
            this.hit(x, cy, x + cw, cy + ch, () -> this.startCase(d, -1));
        }

        return y + (Cases.READY.size() + cols - 1) / cols * (ch + 3);
    }

    private void caseCard(Gfx g, CaseDesign d, int x, int y, int w, int h, int bg, String tag) {
        roundRect(g, x + 1, y, w - 2, h, 5, bg);
        int ph = h - 13;
        phoneBack(g, Cases.finish(), d, x + (w - Math.round(ph * 0.6F)) / 2, y + 2, ph);
        this.fitScaled(g, d.name(), x + 3 + Math.max(0, (w - 6 - this.font().width(d.name()) * 0.5F) / 2.0F), y + h - 9, w - 6, 0.5F, -1);
        if (tag != null) {
            boolean price = Character.isDigit(tag.charAt(0));
            int tw = Math.round(this.font().width(tag) * 0.5F) + (price ? 9 : 5);
            roundRect(g, x + w / 2 - tw / 2, y + h - 18, tw, 8, 3, price ? 0xE0332600 : 0xE0144A24);
            if (price) {
                this.coin(g, x + w / 2 - tw / 2 + 2, y + h - 16);
            }

            g.textScaled(tag, x + w / 2 - tw / 2 + (price ? 7 : 2.5F), y + h - 16, 0.5F, price ? 0xFFFFD54F : 0xFF7CF29A);
        }
    }

    int heading(Gfx g, String s, int y) {
        g.textScaled(s, this.sx + 6, y + 2, 0.65F, 0xFF9A9AA4);
        return y + 10;
    }

    int drawFinishes(Gfx g, int y) {
        int h = Math.min(110, this.sh * 2 / 5);
        int w = Math.round(h * 0.6F);
        roundRect(g, this.sx + 4, y + 2, this.sw - 8, h + 4, 7, 0xFF17171C);
        phoneBack(g, Cases.finish(), null, this.sx + this.sw / 2 - w - 1, y + 4, h);
        phoneBack(g, Cases.finish(), Cases.worn(), this.sx + this.sw / 2 + 1, y + 4, h);
        y += h + 9;
        int bw = (this.sw - 11) / 2;
        this.button(g, this.sx + 4, y, bw, 13, "See it", 0xFF2C62D8, -1, this::spin);
        CaseDesign on = Cases.worn();
        this.button(g, this.sx + 7 + bw, y, bw, 13, on == null ? "No case" : "Take off case", 0xFF2C2C34, on == null ? 0xFF7A7A84 : -1, () -> Cases.wear(null));
        y += 17;
        y = this.heading(g, "Made of", y);
        int cols = this.sw >= 130 ? 4 : 3;
        int cw = (this.sw - 8) / cols;

        for (int i = 0; i < Cases.FINISHES.size(); i++) {
            Cases.Material m = Cases.FINISHES.get(i);
            int x = this.sx + 4 + i % cols * cw;
            int cy = y + i / cols * 34;
            boolean on2 = m.id().equals(Config.opt("finish", Cases.FINISHES.get(0).id()));
            boolean own = Cases.ownsFinish(m);
            roundRect(g, x + 1, cy, cw - 2, 32, 5, on2 ? 0xFF1F4A2B : 0xFF1C1C22);
            material(g, m.id(), x + cw / 2 - 8, cy + 2, 16);
            this.fitScaled(g, m.title(), x + cw / 2.0F - Math.min(cw - 6, this.font().width(m.title()) * 0.5F) / 2.0F, cy + 20, cw - 6, 0.5F, -1);
            String t = on2 ? "On" : own ? "Yours" : ("finish:" + m.id()).equals(this.confirmBuy) ? "Buy?" : m.price() + "";
            this.centeredScaled(g, t, x + cw / 2, cy + 26, 0.45F, on2 ? 0xFF7CF29A : own ? 0xFF8A8A92 : 0xFFFFD54F);
            this.hit(x, cy, x + cw, cy + 32, () -> this.tapFinish(m));
        }

        return y + (Cases.FINISHES.size() + cols - 1) / cols * 34;
    }

    private void tapFinish(Cases.Material m) {
        String key = "finish:" + m.id();
        if (!Cases.ownsFinish(m)) {
            if (Config.coins < m.price()) {
                this.toast("You need " + (m.price() - Config.coins) + " more coins");
                return;
            }

            if (!key.equals(this.confirmBuy)) {
                this.confirmBuy = key;
                return;
            }

            Rewards.spend(m.price());
            Config.owned.add("finish_" + m.id());
            Rewards.onBought();
        }

        this.confirmBuy = null;
        Config.put("finish", m.id());
        ThePhoneMod.playClick(1.4F);
    }

    private void spin() {
        if (HandPhone.enabled() && HandPhone.handMode()) {
            HandPhone.inspect();
        } else {
            this.toast("Hold the phone in your hand to spin it");
        }
    }

    void startCase(CaseDesign d, int at) {
        this.making = d;
        this.makingAt = at;
        this.makingNew = at < 0;
        this.makerTab = 0;
        this.picked = -1;
        java.util.Arrays.fill(this.makerScroll, 0);
        this.caseName.set(d.name());
        this.blockSearch.set("");
        this.focused = null;
        this.confirmRemove = -1;
        this.scroll = 0;
    }

    void stopCase() {
        this.making = null;
        this.focused = null;
        this.scroll = 0;
        Cases.tryOn(null);
    }

    @Override
    void goBack() {
        if (this.app == PhoneUiBase.App.SHOP && this.making != null) {
            this.stopCase();
        } else {
            super.goBack();
        }
    }

    private void change(CaseDesign d) {
        this.making = d;
    }

    void drawMaker(Gfx g) {
        CaseDesign d = this.making;
        Cases.tryOn(d);
        int top = this.header(g, this.makingNew ? "New case" : "Case maker", true);
        int ph = Math.min(120, Math.max(72, this.sh * 2 / 5));
        int pw = Math.round(ph * PhoneArt.W / (float)PhoneArt.H);
        int px = this.sx + 3;
        int py = top + 1;
        roundRect(g, px, py + 1, pw, ph - 2, 6, 0xFF17171C);
        this.dragSticker(px, py, pw, ph);
        phoneBack(g, Cases.finish(), this.making, px, py, ph);
        if (this.makerTab == 4 && this.picked >= 0 && this.picked < d.stickers().size()) {
            this.pickedBox(g, d.stickers().get(this.picked), px, py, ph);
        }

        this.hit(px, py, px + pw, py + ph, () -> this.pressPreview(px, py, ph));
        int rx = px + pw + 3;
        int rw = this.sx + this.sw - 3 - rx;
        this.makerSide(g, d, rx, py + 2, rw, ph - 4);

        int ty = py + ph + 1;
        float total = 0.0F;

        for (String t : TABS) {
            total += this.font().width(t) + 8;
        }

        float k = (this.sw - 6) / total;
        float tx = this.sx + 3;

        for (int i = 0; i < TABS.length; i++) {
            int tab = i;
            float tw = (this.font().width(TABS[i]) + 8) * k;
            int x1 = Math.round(tx);
            int x2 = Math.round(tx + tw);
            roundRect(g, x1, ty, x2 - x1 - 1, 12, 5, this.makerTab == i ? -1 : 0xFF26262C);
            float s = Math.min(0.75F, k * 0.92F);
            this.centeredScaled(g, TABS[i], (x1 + x2) / 2, Math.round(ty + 6 - 4 * s), s, this.makerTab == i ? 0xFF000000 : -1);
            this.hit(x1, ty - 1, x2, ty + 13, () -> {
                this.makerScroll[this.makerTab] = this.scroll;
                this.makerTab = tab;
                this.scroll = this.makerScroll[tab];
                this.focused = null;
            });
            tx += tw;
        }

        int a = ty + 14;
        int bottom = this.sy + this.sh - 26;
        g.scissor(this.sx, a, this.sx + this.sw, bottom);
        int first = this.hits.size();
        int y = a - this.scroll;

        y = switch (this.makerTab) {
            case 0 -> this.blockPicker(g, y, a, bottom, d.main(), m -> this.change(this.making.withMain(m)));
            case 1 -> this.mixTab(g, y, a, bottom, d);
            case 2 -> this.shapeTab(g, y, d);
            case 3 -> this.trimTab(g, y, a, bottom, d);
            default -> this.stickerTab(g, y, a, bottom, d);
        };
        g.endScissor();
        int content = y + this.scroll - a;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - a)));
        this.clipHits(first, a, bottom);
        this.saveBar(g, bottom + 1);
    }

    private void makerSide(Gfx g, CaseDesign d, int x, int y, int w, int h) {
        this.fitScaled(g, Cases.title(d.main()), x + 1, y, w - 2, 0.6F, -1);
        if (d.mix() != Mix.PLAIN) {
            this.fitScaled(g, "+ " + Cases.title(d.second()), x + 1, y + 7, w - 2, 0.55F, 0xFFB0B0BA);
        }

        int by = y + 16;
        int bh = Math.max(11, Math.min(15, (h - 18) / 4 - 2));
        if (this.makerTab == 4 && this.picked >= 0 && this.picked < d.stickers().size()) {
            Sticker s = d.stickers().get(this.picked);
            this.button(g, x, by, w, bh, "Bigger", 0xFF2C2C34, s.size() < 2 ? -1 : 0xFF6A6A74, () -> this.resize(1));
            this.button(g, x, by + bh + 2, w, bh, "Smaller", 0xFF2C2C34, s.size() > 0 ? -1 : 0xFF6A6A74, () -> this.resize(-1));
            this.button(g, x, by + 2 * (bh + 2), w, bh, "To front", 0xFF2C2C34, -1, () -> {
                List<Sticker> l = new ArrayList<>(this.making.stickers());
                l.add(l.remove(this.picked));
                this.picked = l.size() - 1;
                this.change(this.making.withStickers(l));
            });
            this.button(g, x, by + 3 * (bh + 2), w, bh, "Remove", 0xFF5A1F1F, -1, () -> {
                List<Sticker> l = new ArrayList<>(this.making.stickers());
                l.remove(this.picked);
                this.picked = -1;
                this.change(this.making.withStickers(l));
            });
        } else {
            this.button(g, x, by, w, bh, "See it", 0xFF2C62D8, -1, this::spin);
            this.button(g, x, by + bh + 2, w, bh, d.glow() ? "Glow: on" : "Glow: off", d.glow() ? 0xFF6E5A12 : 0xFF2C2C34, d.glow() ? 0xFFFFE27A : -1, () -> this.change(this.making.withGlow(!this.making.glow())));
            this.button(g, x, by + 2 * (bh + 2), w, bh, "Surprise", 0xFF2C2C34, -1, this::surprise);
            this.button(g, x, by + 3 * (bh + 2), w, bh, "Swap", 0xFF2C2C34, -1, () -> this.change(this.making.withMain(this.making.second()).withSecond(this.making.main())));
        }
    }

    private void surprise() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<Cases.Group> gs = Cases.BLOCKS;
        CaseDesign d = this.making;
        String[] pick = new String[3];

        for (int i = 0; i < 3; i++) {
            List<Cases.Material> l = gs.get(r.nextInt(gs.size())).items();
            pick[i] = l.get(r.nextInt(l.size())).id();
        }

        d = d.withMain(pick[0]).withSecond(pick[1]).withTrim(r.nextInt(3) == 0 ? "" : pick[2]);
        d = d.withMix(Mix.values()[r.nextInt(Mix.values().length)]).withShape(Shape.values()[r.nextInt(Shape.values().length)]);
        this.change(d);
        ThePhoneMod.playClick(1.6F);
    }

    private void saveBar(Gfx g, int y) {
        CaseDesign d = this.making;
        int cost = Cases.price(d);
        Cosmetics.Item lock = Cases.locked(d);
        int nw = (this.sw - 9) * 45 / 100;
        this.field(g, this.caseName, this.sx + 3, y, nw, 14, "Name");
        String label = lock != null ? "Locked" : cost > 0 ? "Save · " + cost : "Save";
        boolean can = lock == null && Config.coins >= cost;
        this.button(g, this.sx + 6 + nw, y, this.sw - 9 - nw, 14, label, can ? 0xFF1F8F45 : 0xFF3A3A42, can ? -1 : 0xFFB0A070, () -> this.saveCase());
    }

    private void saveCase() {
        CaseDesign d = this.making.withName(this.caseName.get());
        Cosmetics.Item lock = Cases.locked(d);
        if (lock != null) {
            Rewards.Goal goal = Rewards.goal(lock.goal());
            this.toast(goal == null ? "That finish is locked" : "Unlock: " + goal.detail());
            return;
        }

        int cost = Cases.price(d);
        if (Config.coins < cost) {
            this.toast("You need " + (cost - Config.coins) + " more coins");
            return;
        }

        Cases.pay(d);
        boolean fresh = this.makingNew;
        int at = Cases.save(this.makingAt, d);
        if (at < 0) {
            this.toast("Remove a case first");
            return;
        }

        if (fresh) {
            Rewards.count("cases_built");
        }

        this.stopCase();
        Cases.wear(d);
        this.toast(fresh ? "Case made!" : "Case saved");
        ThePhoneMod.playClick(1.8F);
        if (HandPhone.enabled() && HandPhone.handMode()) {
            HandPhone.inspect();
        }
    }

    private int blockPicker(Gfx g, int y, int a, int b, String now, Consumer<String> pick) {
        this.field(g, this.blockSearch, this.sx + 4, y + 1, this.sw - 8, 13, "Search any block");
        y += 17;
        String q = this.blockSearch.get().trim();
        if (!q.isEmpty()) {
            if (!q.equals(this.searched)) {
                this.searched = q;
                this.found = BlockArt.search(q, 80);
            }

            if (this.found.isEmpty()) {
                this.centeredScaled(g, "No block like that", this.sx + this.sw / 2, y + 8, 0.7F, 0xFF8A8A92);
                return y + 24;
            }

            return this.swatches(g, y, a, b, this.found, now, pick);
        }

        if (now.startsWith("fx:") && CaseDesign.fx(now) != null && Cosmetics.customizable(CaseDesign.fx(now))) {
            y = this.finishColors(g, y, now, pick);
        }

        List<String> fx = new ArrayList<>();

        for (Cosmetics.Item i : Cosmetics.inSlot(Cosmetics.Slot.CASE)) {
            if (Cosmetics.customizable(i)) {
                String mine = CaseDesign.colored(i.id(), i.color(), i.accent(), Config.fadeDirection);
                fx.add(now.startsWith("fx:" + i.id() + ",") ? now : mine);
            } else {
                fx.add("fx:" + i.id());
            }
        }

        y = this.heading(g, "Finishes", y);
        y = this.swatches(g, y, a, b, fx, now, pick) + 2;

        for (Cases.Group gr : Cases.BLOCKS) {
            y = this.heading(g, gr.title(), y);
            y = this.swatches(g, y, a, b, gr.items().stream().map(Cases.Material::id).toList(), now, pick) + 2;
        }

        return y;
    }

    private int swatches(Gfx g, int y, int a, int b, List<String> ids, String now, Consumer<String> pick) {
        int cols = Math.max(4, (this.sw - 6) / CELL);
        int x0 = this.sx + (this.sw - cols * CELL) / 2;

        for (int i = 0; i < ids.size(); i++) {
            int x = x0 + i % cols * CELL;
            int cy = y + i / cols * CELL;
            if (cy + CELL <= a || cy >= b) {
                continue;
            }

            String id = ids.get(i);
            boolean on = id.equals(now);
            material(g, id, x + 1, cy + 1, CELL - 2);
            if (on) {
                this.outline(g, x, cy, CELL, CELL, -1);
                this.outline(g, x + 1, cy + 1, CELL - 2, CELL - 2, 0xFF2C62D8);
            }

            Cosmetics.Item fx = id.startsWith("fx:") ? CaseDesign.fx(id) : null;
            if (fx != null && fx.goal() != null && !Cosmetics.owns(fx)) {
                Icons.draw(g, Icons.TROPHY, x + CELL - 8, cy + CELL - 8, 7.0F, 0xFFFFC300);
            } else if (Cases.price(id) > 0) {
                this.coin(g, x + CELL - 6, cy + CELL - 6);
            }

            this.hit(x, cy, x + CELL, cy + CELL, () -> {
                pick.accept(id);
                int cost = Cases.price(id);
                Rewards.Goal goal = fx != null && fx.goal() != null && !Cosmetics.owns(fx) ? Rewards.goal(fx.goal()) : null;
                this.toast(Cases.title(id) + (goal != null ? ": " + goal.title() : cost > 0 ? " · " + cost + " coins" : ""));
            });
        }

        return y + (ids.size() + cols - 1) / cols * CELL;
    }

    private int finishColors(Gfx g, int y, String now, Consumer<String> pick) {
        Cosmetics.Item i = CaseDesign.fx(now);
        boolean one = Cosmetics.oneColor(i);
        if (one) {
            this.colorSide = 0;
        } else {
            int bw = (this.sw - 11) / 3;
            String[] names = {"From", "To"};

            for (int k = 0; k < 2; k++) {
                int kk = k;
                this.button(g, this.sx + 4 + k * (bw + 1), y, bw, 12, names[k], this.colorSide == k ? -1 : 0xFF26262C, this.colorSide == k ? 0xFF000000 : -1, () -> this.colorSide = kk);
            }

            int f = CaseDesign.fade(now);
            this.button(g, this.sx + 6 + 2 * (bw + 1), y, bw, 12, new String[]{"Down", "Across", "Corner"}[f], 0xFF26262C, -1, () -> pick.accept(CaseDesign.colored(i.id(), i.color(), i.accent(), (f + 1) % 3)));
            y += 15;
        }

        int cur = this.colorSide == 0 ? i.color() : i.accent();
        Consumer<Integer> set = c -> pick.accept(
            CaseDesign.colored(
                i.id(),
                this.colorSide == 0 ? c : i.color(),
                one ? Cosmetics.mixColor(c, 0xFF000000, 0.3F) : this.colorSide == 1 ? c : i.accent(),
                CaseDesign.fade(now)
            )
        );
        int n = SWATCHES.length / 2;
        int cell = (this.sw - 10) / n;

        for (int k = 0; k < SWATCHES.length; k++) {
            int cx = this.sx + 5 + k % n * cell;
            int cy = y + k / n * cell;
            int c = 0xFF000000 | SWATCHES[k];
            if ((cur & 0xFFFFFF) == SWATCHES[k]) {
                g.fill(cx, cy, cx + cell - 1, cy + cell - 1, -1);
            }

            g.fill(cx + 1, cy + 1, cx + cell - 2, cy + cell - 2, c);
            this.hit(cx, cy, cx + cell, cy + cell, () -> set.accept(c));
        }

        y += 2 * cell + 2;
        float[] h = Color.RGBtoHSB(cur >> 16 & 0xFF, cur >> 8 & 0xFF, cur & 0xFF, null);
        if (h[1] > 0.02F && h[2] > 0.02F) {
            this.keptHue = h[0];
        }

        y = this.slider(g, y, "caseHue", "Hue", Math.round(this.keptHue * 360.0F) + "°", this.keptHue, false, v -> {
            this.keptHue = v;
            set.accept(Color.HSBtoRGB(v, Math.max(0.05F, h[1]), Math.max(0.05F, h[2])) | 0xFF000000);
        }, null, null);
        y = this.slider(g, y, "caseSat", "Strength", Math.round(h[1] * 100.0F) + "%", h[1], false, v -> set.accept(Color.HSBtoRGB(this.keptHue, v, Math.max(0.05F, h[2])) | 0xFF000000), null, null);
        return this.slider(g, y, "caseBri", "Light", Math.round(h[2] * 100.0F) + "%", h[2], false, v -> set.accept(Color.HSBtoRGB(this.keptHue, h[1], v) | 0xFF000000), null, null);
    }

    private float keptHue;

    private int mixTab(Gfx g, int y, int a, int b, CaseDesign d) {
        Mix[] all = Mix.values();
        int cols = this.sw >= 130 ? 6 : 4;
        int cw = (this.sw - 6) / cols;
        int ch = 48;

        for (int i = 0; i < all.length; i++) {
            Mix m = all[i];
            int x = this.sx + 3 + i % cols * cw;
            int cy = y + i / cols * (ch + 2);
            boolean on = d.mix() == m;
            roundRect(g, x + 1, cy, cw - 2, ch, 4, on ? 0xFF2C62D8 : 0xFF1C1C22);
            CaseDesign show = new CaseDesign("", d.main(), d.second(), m, Shape.SLIM, d.trim(), false, List.of());
            int ph = ch - 9;
            phoneBack(g, Cases.finish(), show, x + (cw - Math.round(ph * 0.6F)) / 2, cy + 1, ph);
            this.centeredScaled(g, m.title, x + cw / 2, cy + ch - 7, 0.5F, -1);
            this.hit(x, cy, x + cw, cy + ch, () -> this.change(this.making.withMix(m)));
        }

        y += (all.length + cols - 1) / cols * (ch + 2) + 1;
        y = this.heading(g, "Second block", y);
        return this.blockPicker(g, y, a, b, d.second(), m -> {
            CaseDesign n = this.making.withSecond(m);
            this.change(n.mix() == Mix.PLAIN ? n.withMix(Mix.FADE) : n);
        });
    }

    private int shapeTab(Gfx g, int y, CaseDesign d) {
        Shape[] all = Shape.values();
        int cols = this.sw >= 130 ? 4 : 3;
        int cw = (this.sw - 6) / cols;
        int ch = cw * 5 / 3 + 14;

        for (int i = 0; i < all.length; i++) {
            Shape s = all[i];
            int x = this.sx + 3 + i % cols * cw;
            int cy = y + i / cols * (ch + 2);
            boolean on = d.shape() == s;
            roundRect(g, x + 1, cy, cw - 2, ch, 4, on ? 0xFF2C62D8 : 0xFF1C1C22);
            int ph = ch - 15;
            phoneBack(g, Cases.finish(), d.withShape(s).withStickers(List.of()), x + (cw - Math.round(ph * 0.6F)) / 2, cy + 1, ph);
            this.centeredScaled(g, s.title, x + cw / 2, cy + ch - 13, 0.55F, -1);
            int cost = Cases.price(s);
            this.centeredScaled(g, cost > 0 ? cost + " coins" : "Yours", x + cw / 2, cy + ch - 6, 0.42F, cost > 0 ? 0xFFFFD54F : on ? 0xFFD0DCFF : 0xFF8A8A92);
            this.hit(x, cy, x + cw, cy + ch, () -> this.change(this.making.withShape(s)));
        }

        return y + (all.length + cols - 1) / cols * (ch + 2);
    }

    private int trimTab(Gfx g, int y, int a, int b, CaseDesign d) {
        g.textScaled("The edge, buttons and camera", this.sx + 5, y + 2, Math.min(0.6F, (this.sw - 10.0F) / this.font().width("The edge, buttons and camera")), 0xFF9A9AA4);
        y += 10;
        boolean none = d.trim().isEmpty();
        this.button(g, this.sx + 4, y, this.sw - 8, 13, "Same as the case", none ? -1 : 0xFF26262C, none ? 0xFF000000 : -1, () -> this.change(this.making.withTrim("")));
        return this.blockPicker(g, y + 16, a, b, d.trim(), m -> {
            if (m.startsWith("fx:")) {
                this.toast("The trim has to be a block");
            } else {
                this.change(this.making.withTrim(m));
            }
        });
    }

    private int stickerTab(Gfx g, int y, int a, int b, CaseDesign d) {
        String tip = d.stickers().isEmpty() ? "Tap one to stick it on" : "Drag stickers on the case to move them";
        g.textScaled(tip, this.sx + 5, y + 2, Math.min(0.6F, (this.sw - 10.0F) / this.font().width(tip)), 0xFF9A9AA4);
        y += 10;
        this.button(g, this.sx + 4, y, this.sw - 8, 13, "Use my Pixel drawing", 0xFF3B2A6B, -1, this::stickDrawing);
        y += 16;
        int cols = Math.max(4, (this.sw - 6) / CELL);
        int x0 = this.sx + (this.sw - cols * CELL) / 2;

        for (int i = 0; i < Stickers.ALL.size(); i++) {
            Stickers.Kind k = Stickers.ALL.get(i);
            int x = x0 + i % cols * CELL;
            int cy = y + i / cols * CELL;
            if (cy + CELL <= a || cy >= b) {
                continue;
            }

            g.fill(x + 1, cy + 1, x + CELL - 1, cy + CELL - 1, 0xFF1C1C22);
            sticker(g, k.art(), x + 1, cy + 1, CELL - 2);
            if (Cases.stickerPrice(k.art()) > 0) {
                this.coin(g, x + CELL - 6, cy + CELL - 6);
            }

            this.hit(x, cy, x + CELL, cy + CELL, () -> {
                int cost = Cases.stickerPrice(k.art());
                this.stick(k.art(), k.title() + (cost > 0 ? " · " + cost + " coins" : ""));
            });
        }

        return y + (Stickers.ALL.size() + cols - 1) / cols * CELL;
    }

    private void stick(String art, String say) {
        List<Sticker> l = new ArrayList<>(this.making.stickers());
        if (l.size() >= CaseDesign.MAX_STICKERS) {
            this.toast(CaseDesign.MAX_STICKERS + " stickers fit on a case");
            return;
        }

        int n = l.size();
        l.add(new Sticker(art, n % 2 == 0 ? 14 : 9 + 10 * (n / 2 % 2), 32 - 6 * n, 1));
        this.picked = n;
        this.change(this.making.withStickers(l));
        this.toast(say);
    }

    private void stickDrawing() {
        for (Sticker s : this.making.stickers()) {
            if (s.drawing()) {
                this.toast("One drawing fits on a case");
                return;
            }
        }

        PixelArt art = ((ArtScreens)this).art();
        int[] src = art.composite(art.frame);
        int n = art.size;
        int[] px = new int[256];
        boolean any = false;

        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                px[y * 16 + x] = src[(y * n / 16 + n / 32) * n + x * n / 16 + n / 32];
                any |= px[y * 16 + x] >>> 24 >= 128;
            }
        }

        if (any) {
            this.stick(Stickers.pack(px), "Your drawing");
        } else {
            this.toast("Draw something in Pixel first");
        }
    }

    private float[] finger() {
        if (HandPhone.handMode() && !this.flatOverlay()) {
            return PhoneUi.debugPhoneMouse != null ? PhoneUi.debugPhoneMouse : HandPhone.toPhone(this.lastMouseX, this.lastMouseY);
        }

        return new float[]{this.lastMouseX, this.lastMouseY};
    }

    private static float[] onBack(float x, float y, int px, int py, int ph) {
        float k = PhoneArt.H / (float)ph;
        return new float[]{((x - px) * k - PhoneArt.M) / PhoneArt.K * 2.0F, ((y - py) * k - PhoneArt.M) / PhoneArt.K * 2.0F};
    }

    private void pressPreview(int px, int py, int ph) {
        if (this.making.stickers().isEmpty()) {
            this.spin();
            return;
        }

        float[] at = onBack((float)this.clickX, (float)this.clickY, px, py, ph);
        this.picked = -1;

        for (int i = this.making.stickers().size() - 1; i >= 0; i--) {
            Sticker s = this.making.stickers().get(i);
            float r = size(s) + 1.0F;
            if (Math.abs(at[0] - s.x()) <= r && Math.abs(at[1] - s.y()) <= r) {
                this.picked = i;
                this.moving = true;
                this.grabX = at[0] - s.x();
                this.grabY = at[1] - s.y();
                if (this.makerTab != 4) {
                    this.makerScroll[this.makerTab] = this.scroll;
                    this.makerTab = 4;
                    this.scroll = this.makerScroll[4];
                }

                return;
            }
        }
    }

    private static float size(Sticker s) {
        return s.size() == 0 ? 6.0F : s.size() == 1 ? 9.0F : 13.0F;
    }

    private void dragSticker(int px, int py, int pw, int ph) {
        if (!this.moving) {
            return;
        }

        if (!this.leftHeld || this.picked < 0 || this.picked >= this.making.stickers().size()) {
            this.moving = false;
            return;
        }

        float[] f = this.finger();
        if (f != null) {
            float[] at = onBack(f[0], f[1], px, py, ph);
            Sticker s = this.making.stickers().get(this.picked);
            int x = Math.round(at[0] - this.grabX);
            int y = Math.round(at[1] - this.grabY);
            Sticker n = new Sticker(s.art(), x, y, s.size());
            if (!n.equals(s)) {
                List<Sticker> l = new ArrayList<>(this.making.stickers());
                l.set(this.picked, n);
                this.change(this.making.withStickers(l));
            }
        }
    }

    private void pickedBox(Gfx g, Sticker s, int px, int py, int ph) {
        float k = ph / (float)PhoneArt.H;
        float r = size(s) * PhoneArt.K / 2.0F * k + 1.0F;
        float cx = px + (PhoneArt.M + s.x() * PhoneArt.K / 2.0F) * k;
        float cy = py + (PhoneArt.M + s.y() * PhoneArt.K / 2.0F) * k;
        this.outline(g, Math.round(cx - r), Math.round(cy - r), Math.round(2.0F * r), Math.round(2.0F * r), 0xFF6AA8FF);
    }

    private void resize(int by) {
        List<Sticker> l = new ArrayList<>(this.making.stickers());
        Sticker s = l.get(this.picked);
        l.set(this.picked, new Sticker(s.art(), s.x(), s.y(), s.size() + by));
        this.change(this.making.withStickers(l));
    }
}
