package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.games.Rewards;
import java.util.List;

abstract class GoalScreens extends CardScreens {
    private static final int GOLD = 0xFFFFC300;
    private Rewards.Cat goalCat;

    private static String[] catIcon(Rewards.Cat c) {
        return switch (c) {
            case DAILY -> Icons.STAR;
            case SOCIAL -> Icons.MESSAGE;
            case CALLS -> Icons.PHONE;
            case CAMERA -> Icons.CAMERA;
            case MEDIA -> Icons.PLAY;
            case APPS -> Icons.GRID;
            case STYLE -> Icons.PALETTE;
            case GAMES -> Icons.GAMES;
        };
    }

    private static int catColor(Rewards.Cat c) {
        return switch (c) {
            case DAILY -> 0xFFFFB020;
            case SOCIAL -> GREEN;
            case CALLS -> 0xFF30C0A8;
            case CAMERA -> 0xFF8E8E9A;
            case MEDIA -> 0xFFFF3B4E;
            case APPS -> BLUE;
            case STYLE -> 0xFFB36BFF;
            case GAMES -> 0xFFFF6A3D;
        };
    }

    void openGoals(Rewards.Cat c) {
        this.go(PhoneUiBase.App.GOALS);
        this.goalCat = c;
        this.scroll = 0;
    }

    @Override
    void goBack() {
        if (this.app == PhoneUiBase.App.GOALS && this.goalCat != null) {
            this.goalCat = null;
            this.scroll = 0;
        } else {
            super.goBack();
        }
    }

    void bar(Gfx g, int x, int y, int w, int h, float f, int color) {
        roundRect(g, x, y, w, h, h / 2, 0xFF3A3A42);
        int fw = Math.round(w * Math.max(0.0F, Math.min(1.0F, f)));
        if (fw > 0) {
            roundRect(g, x, y, Math.max(h, fw), h, h / 2, color);
        }
    }

    void drawGoals(Gfx g) {
        ThePhoneMod.data.contacts.size();
        Rewards.atLeast("contacts", ThePhoneMod.data.contacts.size());
        int top = this.header(g, this.goalCat == null ? "Goals" : this.goalCat.title, true);
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 4 - this.scroll;
        y = this.goalCat == null ? this.goalOverview(g, y) : this.goalList(g, y);
        g.endScissor();
        int content = y + this.scroll - top + 4;
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
    }

    private int goalOverview(Gfx g, int y) {
        String coins = String.format("%,d", Config.coins);
        int done = 0;

        for (Rewards.Goal o : Rewards.GOALS) {
            done += Rewards.done(o.id()) ? 1 : 0;
        }

        roundRect(g, this.sx + 5, y, this.sw - 10, 24, 7, CARD);
        Icons.draw(g, Icons.COIN, this.sx + 10, y + 6, 12.0F, GOLD);
        g.text(coins, this.sx + 25, y + 4, -1);
        g.textScaled("coins", this.sx + 25, y + 14, 0.6F, MUTED);
        String d = done + "/" + Rewards.GOALS.size();
        g.text(d, this.sx + this.sw - 10 - this.font().width(d), y + 4, -1);
        g.textScaled("done", this.sx + this.sw - 10 - this.font().width("done") * 0.6F, y + 14, 0.6F, MUTED);
        y += 28;
        g.textScaled("TODAY", this.sx + 7, y, 0.65F, MUTED);
        String bonus = "All three: +25";
        g.textScaled(bonus, this.sx + this.sw - 7 - this.font().width(bonus) * 0.6F, y, 0.6F, GOLD);
        y += 8;

        for (Rewards.Daily t : Rewards.today3()) {
            int have = Rewards.dailyProgress(t);
            boolean ok = have >= t.target();
            roundRect(g, this.sx + 5, y, this.sw - 10, 21, 6, CARD);
            Icons.draw(g, ok ? Icons.CHECK : Icons.STAR_OUTLINE, this.sx + 9, y + 5, 10.0F, ok ? GREEN : GOLD);
            String pay = ok ? "Done" : "+" + t.coins();
            float pw = this.font().width(pay) * 0.65F;
            this.fitScaled(g, t.title(), this.sx + 23, y + 4, this.sw - 36 - pw, 0.7F, -1);
            g.textScaled(pay, this.sx + this.sw - 9 - pw, y + 4, 0.65F, ok ? GREEN : GOLD);
            String n = have + "/" + t.target();
            float nw = this.font().width(n) * 0.55F;
            this.bar(g, this.sx + 23, y + 14, Math.round(this.sw - 36 - nw), 3, (float)have / t.target(), ok ? GREEN : GOLD);
            g.textScaled(n, this.sx + this.sw - 9 - nw, y + 13, 0.55F, MUTED);
            y += 24;
        }

        y += 2;
        g.textScaled("EVERY APP", this.sx + 7, y, 0.65F, MUTED);
        y += 8;

        for (Rewards.Cat c : Rewards.Cat.values()) {
            int all = 0;
            int got = 0;

            for (Rewards.Goal o : Rewards.GOALS) {
                if (o.cat() == c) {
                    all++;
                    got += Rewards.done(o.id()) ? 1 : 0;
                }
            }

            if (all > 0) {
                roundRect(g, this.sx + 5, y, this.sw - 10, 21, 6, CARD);
                roundRect(g, this.sx + 8, y + 4, 13, 13, 4, catColor(c));
                Icons.centered(g, catIcon(c), this.sx + 14.5F, y + 10.5F, 9.0F, -1);
                g.textScaled(c == Rewards.Cat.DAILY ? "Daily streaks" : c.title, this.sx + 25, y + 4, 0.75F, -1);
                String n = got + "/" + all;
                float nw = this.font().width(n) * 0.6F;
                g.textScaled(n, this.sx + this.sw - 9 - nw, y + 5, 0.6F, got == all ? GREEN : MUTED);
                this.bar(g, this.sx + 25, y + 14, this.sw - 34, 3, (float)got / all, catColor(c));
                this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 21, () -> {
                    this.goalCat = c;
                    this.scroll = 0;
                });
                y += 24;
            }
        }

        return y;
    }

    private int goalList(Gfx g, int y) {
        for (int pass = 0; pass < 2; pass++) {
            for (Rewards.Goal o : Rewards.GOALS) {
                boolean ok = Rewards.done(o.id());
                if (o.cat() == this.goalCat && ok == (pass == 1)) {
                    boolean counted = !o.stat().isEmpty() && o.target() > 1 && !ok;
                    List<String> text = this.wrapMax(o.detail(), (int)((this.sw - 34) / 0.6F), 2);
                    int h = 14 + text.size() * 6 + (counted ? 7 : 0);
                    roundRect(g, this.sx + 5, y, this.sw - 10, h, 6, ok ? 0xFF1E2A1F : CARD);
                    Icons.draw(g, ok ? Icons.TROPHY : catIcon(o.cat()), this.sx + 9, y + 5, 10.0F, ok ? GOLD : DIM);
                    String pay = ok ? "Done" : "+" + o.coins();
                    float pw = this.font().width(pay) * 0.65F;
                    this.fitScaled(g, o.title(), this.sx + 23, y + 4, this.sw - 36 - pw, 0.75F, -1);
                    g.textScaled(pay, this.sx + this.sw - 9 - pw, y + 4, 0.65F, ok ? GREEN : GOLD);
                    int ty = y + 12;

                    for (String l : text) {
                        g.textScaled(l, this.sx + 23, ty, 0.6F, MUTED);
                        ty += 6;
                    }

                    if (counted) {
                        int have = Math.min(o.target(), Rewards.progress(o.stat()));
                        String n = have + "/" + o.target();
                        float nw = this.font().width(n) * 0.55F;
                        this.bar(g, this.sx + 23, ty + 2, Math.round(this.sw - 36 - nw), 3, (float)have / o.target(), catColor(o.cat()));
                        g.textScaled(n, this.sx + this.sw - 9 - nw, ty + 1, 0.55F, MUTED);
                    }

                    y += h + 3;
                }
            }
        }

        return y;
    }
}
