package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.games.CaseDesign;
import dev.thephonemod.games.Cases;
import dev.thephonemod.games.Charms;
import dev.thephonemod.games.Cosmetics;
import dev.thephonemod.games.PhoneMesh;
import dev.thephonemod.games.Rewards;
import dev.thephonemod.games.SignatureSkins;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

abstract class StyleScreens extends CaseScreens {
    private int shopTab;
    final PhoneUiBase.Field colorFieldA = new PhoneUiBase.Field(7);
    final PhoneUiBase.Field colorFieldB = new PhoneUiBase.Field(7);
    private final float[][] edHsb = new float[2][3];

    void drawCosmetics2D(Gfx g, int x0, int y0, int W, int H) {
        CaseDesign c = Cases.worn();
        float kx = W / 12.0F;
        float ky = H / 24.0F;
        int left = x0 - Math.round((PhoneMesh.halfWidth(c) / PhoneMesh.P - 6.0F) * kx);
        int top = y0 - Math.round((PhoneMesh.halfHeight(c) / PhoneMesh.P - 12.0F) * ky);
        int right = 2 * x0 + W - left;
        int col = Cosmetics.shade(CaseDesign.average(c == null ? Cases.finish() : c.trim().isEmpty() ? c.main() : c.trim()), 0.6F) | 0xFF000000;
        int d = Math.max(2, Math.round(kx * 0.45F));
        g.fill(right, y0 + Math.round(6 * ky), right + d, y0 + Math.round(10 * ky), col);
        g.fill(left - d, y0 + Math.round(6.5F * ky), left, y0 + Math.round(9 * ky), col);
        g.fill(left - d, y0 + Math.round(9.5F * ky), left, y0 + Math.round(12 * ky), col);
        phoneFront(g, Cases.finish(), c, x0, y0, W, H);
        Cosmetics.Item tp = Cosmetics.equipped(Cosmetics.Slot.TOPPER);
        if (tp != null) {
            this.topper2D(g, tp, x0 + W / 2, top, 1);
        }

        Cosmetics.Item one = Cosmetics.equipped(Cosmetics.Slot.CHARM);
        Cosmetics.Item two = Cosmetics.secondCharm();
        float t = System.currentTimeMillis() % 1_000_000L / 1000.0F;
        if (two != null) {
            this.charm2D(g, two, left, y0 + 14, 2, t + 1.0F, Config.num("strap2", 1), true);
        }

        if (one != null) {
            this.charm2D(g, one, left, y0 + 14, 2, t, Config.num("strap", 0), false);
        }
    }

    private static float charmHalf2D(Cosmetics.Shape shape) {
        return switch (shape) {
            case STAR, DIAMOND -> 3.0F;
            case HEAD -> 4.0F;
            default -> 2.0F;
        };
    }

    private static int spriteColor(Charms.Charm p, int x, int y) {
        if (!p.is3d()) {
            return p.color(x, y);
        }

        // A model seen from the front: the nearest box wins
        Charms.Vox near = null;

        for (Charms.Vox v : p.model()) {
            if (x + 0.5F >= v.x0() && x + 0.5F < v.x1() && y + 0.5F >= v.y0() && y + 0.5F < v.y1() && (near == null || v.z1() > near.z1())) {
                near = v;
            }
        }

        return near == null ? 0 : near.color();
    }

    private void charm2D(Gfx g, Cosmetics.Item c, int ax, int ay, int s, float t, int strap, boolean second) {
        this.charm2D(g, c, ax, ay, s, t, strap, second, second ? 16 : 7);
    }

    private void charm2D(Gfx g, Cosmetics.Item c, int ax, int ay, int s, float t, int strap, boolean second, int beads) {
        Charms.Charm p = c.shape() == Cosmetics.Shape.PIXEL ? Charms.of(c.id()) : null;
        int hang = ax - (p != null ? p.width() * s / 2 : (int)Math.ceil(charmHalf2D(c.shape()) * s)) - 2;
        int sway = -((int)Math.round((1.0 + Math.sin(t * 2.1)) * 1.2));
        int len = beads * s;
        g.fill(hang, ay, ax, ay + 1, 0xFFB8BCC4);

        for (int i = 0; i * 2 * s < len; i++) {
            int bx = hang - s / 2 + sway * i * 2 * s / len;
            int w = Math.max(1, s);
            g.fill(bx, ay + i * 2 * s, bx + w, Math.min(ay + len, ay + i * 2 * s + 2 * s - (s > 1 ? 1 : 0)), PhoneMesh.strapColor(strap, i));
        }

        int cx = hang + sway;
        int cy = ay + len;
        if (p != null) {
            int w = p.width();
            int h = p.height();
            SpriteCache.draw(g, "charm:" + c.id(), w, h, cx - w * s / 2, cy, w * s, h * s, 0L, (x, y) -> spriteColor(p, x, y));
            return;
        }

        g.fill(cx - 1, cy - 2, cx + 1, cy, 0xFFB8BCC4);
        int a = c.color();
        int b = c.accent();
        switch (c.shape()) {
            case STAR:
                g.fill(cx - s / 2, cy, cx + s / 2, cy + 5 * s, a);
                g.fill(cx - 5 * s / 2, cy + 3 * s / 2, cx + 5 * s / 2, cy + 5 * s / 2, a);
                g.fill(cx - 2 * s, cy + 4 * s, cx - s / 2, cy + 5 * s, a);
                g.fill(cx + s / 2, cy + 4 * s, cx + 2 * s, cy + 5 * s, a);
                break;
            case DIAMOND:
                for (int i = 0; i < 5; i++) {
                    int half = (i < 2 ? i + 1 : 5 - i) * s;
                    g.fill(cx - half, cy + i * s, cx + half, cy + (i + 1) * s, a);
                }
                break;
            case HEAD:
                int[] px = Cosmetics.skin(c);
                int cell = Math.max(1, s / 2);
                int half = 4 * cell;
                if (px == null) {
                    g.fill(cx - half, cy, cx + half, cy + 2 * half, a);
                } else {
                    for (int yy = 0; yy < 8; yy++) {
                        for (int xx = 0; xx < 8; xx++) {
                            g.fill(cx - half + xx * cell, cy + yy * cell, cx - half + (xx + 1) * cell, cy + (yy + 1) * cell, SignatureSkins.head(px, 0, xx, yy));
                        }
                    }
                }
                break;
            case KEY:
                roundRect(g, cx - 2 * s, cy, 4 * s, 4 * s, s, a);
                g.fill(cx - s / 2 - 1, cy + s, cx + s / 2 + 1, cy + 2 * s, b);
                g.fill(cx - s / 2, cy + 4 * s, cx + s / 2, cy + 8 * s, 0xFFB0B0B0);
                g.fill(cx + s / 2, cy + 7 * s, cx + s, cy + 8 * s, 0xFFB0B0B0);
                break;
            case CUBE:
                g.fill(cx - 2 * s, cy, cx + 2 * s, cy + 4 * s, a);
                g.fill(cx - 2 * s, cy, cx + 2 * s, cy + s, Cosmetics.shade(a, 1.2F) | 0xFF000000);
                break;
            case HEART:
                g.fill(cx - 2 * s, cy, cx, cy + 2 * s, a);
                g.fill(cx, cy, cx + 2 * s, cy + 2 * s, a);
                g.fill(cx - 3 * s / 2, cy + 2 * s, cx + 3 * s / 2, cy + 3 * s, a);
                g.fill(cx - s / 2, cy + 3 * s, cx + s / 2, cy + 4 * s, a);
                break;
            case XP_ORB: {
                float pulse = 0.5F + 0.5F * (float)Math.sin(t * 5.0F);
                int col = Cosmetics.mixColor(a, b, pulse);
                int rr = Math.round((1.6F + 0.4F * pulse) * s);
                circle(g, cx, cy + 2 * s, rr, col);
                g.fill(cx - Math.max(1, s / 2), cy + 2 * s - Math.max(1, s / 2), cx, cy + 2 * s, -1);
                break;
            }
            case LANTERN:
                float flick = 0.75F + 0.25F * (float)Math.sin(t * 13.0F) * (float)Math.sin(t * 7.3F);
                g.fill(cx - s, cy, cx + s, cy + s, a);
                g.fill(cx - 3 * s / 2, cy + s, cx + 3 * s / 2, cy + 4 * s, Cosmetics.mixColor(0xFF552200, b, flick));
                g.fill(cx - 2 * s, cy + 4 * s, cx + 2 * s, cy + 5 * s, a);
                break;
            case COIN:
                int w = Math.max(1, Math.round(2 * s * Math.abs((float)Math.cos(t * 3.0F))));
                g.fill(cx - w, cy, cx + w, cy + 4 * s, a);
                if (w > s) {
                    g.fill(cx - w / 2, cy + s, cx + w / 2, cy + 3 * s, b);
                }
                break;
            case RAINBOW_HEART: {
                int col = Cosmetics.hue(t * 0.3F % 1.0F);
                g.fill(cx - 2 * s, cy, cx, cy + 2 * s, col);
                g.fill(cx, cy, cx + 2 * s, cy + 2 * s, col);
                g.fill(cx - 3 * s / 2, cy + 2 * s, cx + 3 * s / 2, cy + 3 * s, col);
                g.fill(cx - s / 2, cy + 3 * s, cx + s / 2, cy + 4 * s, col);
                break;
            }
            case SWORD:
                g.fill(cx - s / 2, cy, cx + s / 2, cy + 2 * s, b);
                g.fill(cx - 2 * s, cy + 2 * s, cx + 2 * s, cy + 3 * s, b);
                g.fill(cx - s / 2, cy + 3 * s, cx + s / 2, cy + 9 * s, a);
        }
    }

    private void topper2D(Gfx g, Cosmetics.Item c, int cx, int y, int s) {
        int a = c.color();
        int b = c.accent();
        float t = (float)System.nanoTime() / 1.0E9F;
        switch (c.shape()) {
            case PROPELLER:
                roundRect(g, cx - 8 * s, y - 4 * s, 16 * s, 4 * s, 2 * s, a);
                g.fill(cx, y - 7 * s, cx + 1, y - 4 * s, 0xFF555555);
                int w = Math.max(1, Math.round(9 * s * Math.abs((float)Math.cos(t * 14.0F))));
                g.fill(cx - w, y - 8 * s, cx + w + 1, y - 7 * s, b);
                break;
            case FLAMES:
                for (int i = -2; i <= 2; i++) {
                    int x = cx + i * 4 * s;
                    int hgt = Math.round((5.0F + 4.0F * (float)Math.abs(Math.sin(t * 7.0F + i * 1.7F))) * s);
                    g.fill(x - 2 * s, y - hgt, x + 2 * s, y, a);
                    g.fill(x - s, y - hgt * 2 / 3, x + s, y, b);
                }
                break;
            case SPROUT:
                int sway = Math.round(1.5F * s * (float)Math.sin(t * 2.2F));
                g.fill(cx, y - 7 * s, cx + Math.max(1, s), y, b);
                g.fill(cx - 5 * s + sway, y - 8 * s, cx + sway, y - 5 * s, a);
                g.fill(cx + sway, y - 10 * s, cx + 5 * s + sway, y - 7 * s, a);
                break;
            case BOBBERS:
                for (int side = -1; side <= 1; side += 2) {
                    int bob = Math.round(1.6F * s * (float)Math.sin(t * 4.0F + side));
                    int x = cx + side * 7 * s;
                    g.fill(x, y - 10 * s - bob, x + Math.max(1, s), y, a);
                    circle(g, x, y - 11 * s - bob, 2 * s, b);
                }
                break;
            case CAT_EARS:
                for (int side = -1; side <= 1; side += 2) {
                    int x = cx + side * 10 * s;

                    for (int i = 0; i < 4; i++) {
                        g.fill(x - (4 - i) * s, y - (i + 1) * s * 2, x + (4 - i) * s, y - i * s * 2, a);
                    }

                    g.fill(x - s, y - 4 * s, x + s, y - s, b);
                }
                break;
            case FOX_EARS:
                for (int side = -1; side <= 1; side += 2) {
                    int x = cx + side * 9 * s;

                    for (int i = 0; i < 6; i++) {
                        int half = Math.max(1, (5 - i) * s);
                        int lean = side * (i / 2) * s;
                        g.fill(x - half + lean, y - (i + 1) * 2 * s, x + half + lean, y - i * 2 * s, a);
                    }

                    for (int i = 0; i < 3; i++) {
                        int half = Math.max(1, (2 - i / 2) * s);
                        int lean = side * (i / 2) * s;
                        g.fill(x - half + lean, y - (i + 2) * 2 * s, x + half + lean, y - (i + 1) * 2 * s, b);
                    }
                }
                break;
            case BUNNY_EARS:
                for (int side = -1; side <= 1; side += 2) {
                    int x = cx + side * 7 * s;
                    roundRect(g, x - 2 * s, y - 16 * s, 4 * s, 16 * s, 2 * s, a);
                    g.fill(x - s, y - 14 * s, x + s, y - 2 * s, b);
                }
                break;
            case HORNS:
                for (int side = -1; side <= 1; side += 2) {
                    int x = cx + side * 11 * s;

                    for (int i = 0; i < 4; i++) {
                        g.fill(x - (3 - i / 2) * s + side * i * s, y - (i + 1) * 2 * s, x + (3 - i / 2) * s + side * i * s, y - i * 2 * s, i == 3 ? b : a);
                    }
                }
                break;
            case ANTENNA:
                g.fill(cx + 8 * s, y - 12 * s, cx + 9 * s, y, a);
                g.fill(cx + 7 * s, y - 15 * s, cx + 10 * s, y - 12 * s, b);
                break;
            case CROWN:
                g.fill(cx - 10 * s, y - 4 * s, cx + 10 * s, y, a);

                for (int i = -1; i <= 1; i++) {
                    g.fill(cx + i * 8 * s - 2 * s, y - 9 * s, cx + i * 8 * s + 2 * s, y - 4 * s, a);
                }

                for (int i = -1; i <= 1; i++) {
                    g.fill(cx + i * 8 * s - s, y - 3 * s, cx + i * 8 * s + s, y - s, b);
                }
                break;
            case HALO:
                int hy = y - 8 * s;
                roundRect(g, cx - 12 * s, hy, 24 * s, 4 * s, 2 * s, a);
                roundRect(g, cx - 10 * s, hy + s, 20 * s, 2 * s, s, 0xFF121317);
        }
    }

    void drawShop(Gfx g) {
        if (this.making != null) {
            this.drawMaker(g);
            return;
        }

        if (this.styleEditing != null) {
            Cosmetics.Item ed = Cosmetics.item(this.styleEditing);
            if (ed != null && Cosmetics.owns(ed)) {
                this.drawColorEditor(g, ed);
                return;
            }

            this.styleEditing = null;
        }

        int top = this.header(g, "Style", true);
        String[] tabs = new String[]{"Cases", "Phone", "Charms", "Tops"};
        int tw = (this.sw - 8) / tabs.length;

        for (int i = 0; i < tabs.length; i++) {
            int x = this.sx + 4 + i * tw;
            int tab = i;
            roundRect(g, x + 1, top + 4, tw - 2, 13, 6, this.shopTab == i ? -1 : 0xFF26262C);
            float ts = Math.min(0.75F, (float)(tw - 5) / Math.max(1, this.font().width(tabs[i])));
            this.centeredScaled(g, tabs[i], x + tw / 2, Math.round(top + 10.5F - 4 * ts), ts, this.shopTab == i ? 0xFF000000 : -1);
            this.hit(x, top + 3, x + tw, top + 18, () -> {
                this.shopTab = tab;
                this.scroll = 0;
                this.confirmBuy = null;
            });
        }

        String coins = String.format("%,d coins", Config.coins);
        int cw = (int)(this.font().width(coins) * 0.75F) + 14;
        roundRect(g, this.sx + this.sw / 2 - cw / 2, top + 20, cw, 11, 5, 0xFF2B2510);
        Icons.draw(g, Icons.COIN, this.sx + this.sw / 2 - cw / 2 + 3, top + 22, 7.0F, 0xFFFFC300);
        g.textScaled(coins, this.sx + this.sw / 2 - cw / 2 + 11, top + 23, 0.75F, 0xFFFFD54F);
        top += 33;
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top - this.scroll;

        y = switch (this.shopTab) {
            case 0 -> this.drawCases(g, y);
            case 1 -> this.drawFinishes(g, y);
            case 2 -> this.drawItems(g, Cosmetics.Slot.CHARM, this.strapPicker(g, y));
            default -> this.drawItems(g, Cosmetics.Slot.TOPPER, y);
        };
        g.endScissor();
        int content = y + this.scroll - top;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
    }

    private int strapPicker(Gfx g, int y) {
        g.textScaled("Wear up to two. Tap to put on or take off.", this.sx + 5, y + 1, Math.min(0.6F, (this.sw - 10.0F) / this.font().width("Wear up to two. Tap to put on or take off.")), 0xFF9A9AA4);
        y += 9;
        int w = (this.sw - 11) / 2;

        for (int k = 0; k < 2; k++) {
            String key = k == 0 ? "strap" : "strap2";
            int set = Math.floorMod(Config.num(key, k), PhoneMesh.STRAPS.length);
            int x = this.sx + 4 + k * (w + 3);
            roundRect(g, x, y, w, 19, 5, 0xFF1C1C22);
            this.fitScaled(g, (k == 0 ? "Short: " : "Long: ") + PhoneMesh.STRAP_NAMES[set], x + 4, y + 3, w - 8, 0.55F, -1);

            for (int i = 0; i * 5 < w - 10; i++) {
                g.fill(x + 4 + i * 5, y + 11, x + 8 + i * 5, y + 15, PhoneMesh.strapColor(set, i));
            }

            this.hit(x, y, x + w, y + 19, () -> Config.put(key, (set + 1) % PhoneMesh.STRAPS.length));
        }

        return y + 23;
    }

    private int drawItems(Gfx g, Cosmetics.Slot slot, int y) {
        List<Cosmetics.Item> items = new ArrayList<>(Cosmetics.inSlot(slot));
        items.sort(java.util.Comparator.comparing(i -> i.shape() != Cosmetics.Shape.PIXEL));
        int colW = (this.sw - 12) / 2;
        int cardH = 64;

        for (int i = 0; i < items.size(); i++) {
            Cosmetics.Item it = items.get(i);
            int x = this.sx + 4 + i % 2 * (colW + 4);
            int cy = y + i / 2 * (cardH + 4);
            boolean owned = Cosmetics.owns(it);
            boolean on = Cosmetics.isEquipped(it);
            roundRect(g, x, cy, colW, cardH, 6, on ? 0xFF1F2B40 : 0xFF1C1C22);
            if (Cosmetics.signature(it)) {
                roundRect(g, x, cy, colW, 2, 1, 0xFFFFC300);
                this.centeredScaled(g, "SIGNATURE", x + colW / 2, cy + 4, 0.45F, 0xFFFFD54F);
            }

            if (slot == Cosmetics.Slot.CHARM) {
                Charms.Charm p = it.shape() == Cosmetics.Shape.PIXEL ? Charms.of(it.id()) : null;
                boolean second = Cosmetics.secondCharm() != null && Cosmetics.secondCharm().id().equals(it.id());
                int half = p != null ? p.width() * 3 / 2 : (int)Math.ceil(charmHalf2D(it.shape()) * 2);
                this.charm2D(g, it, x + colW / 2 + half + 3, cy + 4, p != null ? 3 : 2, (float)(System.currentTimeMillis() % 1_000_000L) / 1000.0F + i, Config.num(second ? "strap2" : "strap", second ? 1 : 0), false, 2);
            } else {
                int px = x + colW / 2 - 7;
                int py = cy + 16;
                g.fill(px - 1, py, px + 15, py + 22, CaseDesign.average(Cases.finish()));
                g.fill(px + 1, py + 2, px + 13, py + 22, 0xFF101014);
                this.topper2D(g, it, px + 7, py, 1);
            }

            if (Cosmetics.animated(it)) {
                int kx = x + 6;
                int ky = cy + 6;
                int sc = System.currentTimeMillis() / 300L % 2L == 0L ? 0xFFD9C6FF : -1;
                g.fill(kx - 3, ky, kx + 4, ky + 1, sc);
                g.fill(kx, ky - 3, kx + 1, ky + 4, sc);
                g.fill(kx - 1, ky - 1, kx + 2, ky + 2, sc);
            }

            float ns = Math.max(0.5F, Math.min(0.75F, (float)(colW - 4) / Math.max(1, this.font().width(it.name()))));
            this.centeredScaled(g, this.ellipsize(it.name(), (int)((colW - 4) / ns)), x + colW / 2, cy + cardH - 22 + Math.round((0.75F - ns) * 4.0F), ns, -1);
            String label;
            int color;
            if (on) {
                label = "On";
                color = 0xFF34C759;
            } else if (owned) {
                label = "Tap to wear";
                color = 0xFF9A9AA4;
            } else if (it.goal() != null) {
                Rewards.Goal goal = Rewards.goal(it.goal());
                label = "Goal: " + (goal == null ? "?" : goal.title());
                color = 0xFFB4A9FF;
            } else if (it.id().equals(this.confirmBuy)) {
                label = "Buy? Tap again";
                color = 0xFFFFD54F;
            } else {
                label = it.price() + " coins";
                color = Config.coins >= it.price() ? 0xFFFFD54F : 0xFF8A7A50;
            }

            this.centeredScaled(g, this.ellipsize(label, (int)((colW - 4) / 0.65F)), x + colW / 2, cy + cardH - 11, 0.65F, color);
            this.hit(x, cy, x + colW, cy + cardH, () -> this.tapCosmetic(it));
            if (owned && Cosmetics.customizable(it)) {
                int bx = x + colW - 14;
                int by = cy + 3;
                circle(g, bx + 5, by + 5, 5, 0xFF33333C);
                Icons.centered(g, Icons.PALETTE, bx + 5, by + 5, 7.0F, Config.itemColors.containsKey(it.id()) ? 0xFFFFB800 : -1);
                this.hit(bx - 4, by - 3, bx + 14, by + 13, () -> this.openColors(it));
            }
        }

        return y + (items.size() + 1) / 2 * (cardH + 4);
    }

    private void tapCosmetic(Cosmetics.Item it) {
        if (Cosmetics.owns(it)) {
            Cosmetics.equip(it);
            this.confirmBuy = null;
        } else if (it.goal() != null) {
            Rewards.Goal goal = Rewards.goal(it.goal());
            this.toast(goal == null ? "Locked" : "Unlock: " + goal.detail());
        } else if (Config.coins < it.price()) {
            this.toast("You need " + (it.price() - Config.coins) + " more coins");
        } else if (!it.id().equals(this.confirmBuy)) {
            this.confirmBuy = it.id();
        } else {
            this.confirmBuy = null;
            if (Cosmetics.buy(it)) {
                Cosmetics.equip(it);
                this.toast("Bought " + it.name() + "!");
                ThePhoneMod.playClick(1.8F);
            }
        }
    }

    void openColors(Cosmetics.Item it) {
        this.styleEditing = it.id();
        this.scroll = 0;
        this.focused = null;
        this.loadHsb(0, it.color());
        this.loadHsb(1, it.accent());
        this.colorFieldA.set(hex(it.color()));
        this.colorFieldB.set(hex(it.accent()));
        if (!Cosmetics.isEquipped(it)) {
            Cosmetics.equip(it);
        }
    }

    private void loadHsb(int k, int rgb) {
        Color.RGBtoHSB(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF, this.edHsb[k]);
    }

    private static String hex(int rgb) {
        return String.format("#%06X", rgb & 16777215);
    }

    private static int fromHsb(float[] h) {
        return Color.HSBtoRGB(h[0], h[1], h[2]) | 0xFF000000;
    }

    private void setColor(Cosmetics.Item it, int k, int rgb, boolean save) {
        int a = k == 0 ? rgb : it.color();
        int b = k == 1 ? rgb : it.accent();
        if (Cosmetics.oneColor(it)) {
            b = Cosmetics.mixColor(a, 0xFF000000, 0.3F);
        }

        if (save) {
            Cosmetics.setColors(it, a, b);
        } else {
            Config.itemColors.put(it.id(), new int[]{a | 0xFF000000, b | 0xFF000000});
        }

        PhoneUiBase.Field f = k == 0 ? this.colorFieldA : this.colorFieldB;
        if (this.focused != f) {
            f.set(hex(rgb));
        }
    }

    private void drawColorEditor(Gfx g, Cosmetics.Item it) {
        int top = this.header(g, it.name(), true);
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 4 - this.scroll;
        int pw = 26;
        int ph = 50;
        int px = this.sx + this.sw / 2 - pw / 2;
        int py = y + 10;
        g.fill(px - 1, py, px + pw + 1, py + ph, CaseDesign.average(Cases.finish()));
        g.fill(px + 1, py + 2, px + pw - 1, py + ph - 2, 0xFF101014);
        if (it.slot() == Cosmetics.Slot.CHARM) {
            this.charm2D(g, it, px - 1, py + 4, 2, (float)(System.currentTimeMillis() % 1_000_000L) / 1000.0F, Config.num("strap", 0), false);
        } else {
            this.topper2D(g, it, px + pw / 2, py, 2);
        }

        y = py + ph + 10;
        boolean one = Cosmetics.oneColor(it);
        boolean fade = Cosmetics.customFade(it);
        int count = one ? 1 : 2;

        for (int k = 0; k < count; k++) {
            int kk = k;
            int col = k == 0 ? it.color() : it.accent();
            String label = one ? "Color" : (fade ? (k == 0 ? "From" : "To") : (k == 0 ? "Main color" : "Accent"));
            PhoneUiBase.Field f = k == 0 ? this.colorFieldA : this.colorFieldB;
            if (this.focused == f) {
                String t = f.get().trim().replace("#", "");
                if (t.matches("[0-9A-Fa-f]{6}")) {
                    int rgb = 0xFF000000 | Integer.parseInt(t, 16);
                    if (rgb != col) {
                        this.loadHsb(k, rgb);
                        this.setColor(it, k, rgb, true);
                        it = Cosmetics.item(it.id());
                    }
                }
            } else if (!f.get().equalsIgnoreCase(hex(col))) {
                f.set(hex(col));
            }

            g.textScaled(label, this.sx + 8, y, 0.75F, 0xFF9A9AA4);
            y += 8;
            roundRect(g, this.sx + 5, y, this.sw - 10, 20, 5, 0xFF1C1C22);
            roundRect(g, this.sx + 8, y + 4, 12, 12, 3, 0xFF000000 | col);
            this.field(g, f, this.sx + 24, y + 3, this.sw - 32, 14, "#RRGGBB");
            y += 23;
            int n = SWATCHES.length / 2;
            int cell = (this.sw - 10) / n;

            for (int i = 0; i < SWATCHES.length; i++) {
                int cx = this.sx + 5 + i % n * cell;
                int cy = y + i / n * cell;
                int sc = 0xFF000000 | SWATCHES[i];
                boolean picked = (col & 16777215) == SWATCHES[i];
                if (picked) {
                    roundRect(g, cx, cy, cell - 1, cell - 1, 3, -1);
                }

                roundRect(g, cx + 1, cy + 1, cell - 3, cell - 3, 3, sc);
                Cosmetics.Item cur = it;
                this.hit(cx, cy, cx + cell, cy + cell, () -> {
                    this.loadHsb(kk, sc);
                    this.setColor(cur, kk, sc, true);
                });
            }

            y += 2 * cell + 3;
            float[] h = this.edHsb[k];
            Cosmetics.Item cur = it;
            y = this.slider(g, y, "hue" + k, "Hue", Math.round(h[0] * 360.0F) + "°", h[0], false, v -> {
                this.edHsb[kk][0] = v;
                this.setColor(cur, kk, fromHsb(this.edHsb[kk]), false);
            }, null, () -> Cosmetics.setColors(Cosmetics.item(cur.id()), Cosmetics.item(cur.id()).color(), Cosmetics.item(cur.id()).accent()));
            y = this.slider(g, y, "sat" + k, "Saturation", Math.round(h[1] * 100.0F) + "%", h[1], false, v -> {
                this.edHsb[kk][1] = v;
                this.setColor(cur, kk, fromHsb(this.edHsb[kk]), false);
            }, null, () -> Cosmetics.setColors(Cosmetics.item(cur.id()), Cosmetics.item(cur.id()).color(), Cosmetics.item(cur.id()).accent()));
            y = this.slider(g, y, "bri" + k, "Brightness", Math.round(h[2] * 100.0F) + "%", h[2], false, v -> {
                this.edHsb[kk][2] = v;
                this.setColor(cur, kk, fromHsb(this.edHsb[kk]), false);
            }, null, () -> Cosmetics.setColors(Cosmetics.item(cur.id()), Cosmetics.item(cur.id()).color(), Cosmetics.item(cur.id()).accent()));
            y += 4;
            it = Cosmetics.item(it.id());
        }

        if (fade) {
            y = this.toggle(g, y, "Direction", switch (Config.fadeDirection) {
                case 1 -> "Across";
                case 2 -> "Corner";
                default -> "Down";
            }, () -> Config.fadeDirection = (Config.fadeDirection + 1) % 3);
            Cosmetics.Item cur = it;
            y = this.toggle(g, y, "Swap colors", "Swap", () -> {
                Cosmetics.setColors(cur, cur.accent(), cur.color());
                this.loadHsb(0, cur.accent());
                this.loadHsb(1, cur.color());
            });
        }

        Cosmetics.Item cur = it;
        this.button(g, this.sx + 5, y + 2, this.sw - 10, 16, "Reset colors", 0xFF33333C, -1, () -> {
            Cosmetics.resetColors(cur);
            Cosmetics.Item o = Cosmetics.item(cur.id());
            this.loadHsb(0, o.color());
            this.loadHsb(1, o.accent());
            this.focused = null;
            this.toast("Back to its own colors");
        });
        y += 22;
        g.endScissor();
        int content = y + this.scroll - top;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
    }

    public String debugConfirmBuy() {
        return this.confirmBuy;
    }

    public void debugShop(int tab) {
        this.go(PhoneUiBase.App.SHOP);
        this.styleEditing = null;
        this.making = null;
        this.scroll = 0;
        this.shopTab = tab;
    }

    public void debugMake(int ready) {
        this.debugShop(0);
        this.startCase(ready < 0 ? CaseDesign.PLAIN : Cases.READY.get(ready), -1);
    }
}
