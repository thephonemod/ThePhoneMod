package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.games.CardBattle;
import dev.thephonemod.games.Cards;
import dev.thephonemod.games.CardsOnline;
import dev.thephonemod.games.Rewards;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

abstract class CardScreens extends RhythmScreens {
    static final int CARDS_COLOR = 0xFF2E7DA8;
    private static final int YOU_COLOR = 0xFF4FA3FF;
    private static final int BOT_COLOR = 0xFFFF5A5A;
    private static final String[] SKILLS = new String[]{"Easy", "Normal", "Hard"};
    private static final int[][] REWARD = new int[][]{{15, 30, 50}, {8, 8, 8}, {3, 3, 3}};
    public CardBattle battle;
    int battleSkill;
    public boolean battleOnline;
    private int rewardedMatch;
    private long resignTapAt;
    private int fieldX;
    private int fieldY;
    private float fieldTs;
    private boolean fieldFlip;
    private int battleSlot = -1;
    private long battleLast;
    private float battleAcc;
    private boolean battleRewarded;
    private int battleCoins;
    public List<Cards.Pull> packShown;
    private long packAt;
    private int deckSlot = -1;
    private String cardInfo;
    private final Random packRandom = new Random();

    static void cardArt(Gfx g, Cards.Card c, int x, int y, int size) {
        String[] art = c.art();
        int[] pal = c.palette();
        if (!SpriteCache.draw(g, "card_" + c.id(), 8, 8, x, y, size, size, 0L, (pxx, pyx) -> {
            char chx = art[pyx].charAt(pxx);
            int kx = chx - 'a';
            return chx != 46 && kx >= 0 && kx < pal.length ? pal[kx] : 0;
        })) {
            for (int py = 0; py < 8; py++) {
                for (int px = 0; px < 8; px++) {
                    char ch = art[py].charAt(px);
                    int k = ch - 'a';
                    if (ch != '.' && k >= 0 && k < pal.length) {
                        g.fill(x + px * size / 8, y + py * size / 8, x + (px + 1) * size / 8, y + (py + 1) * size / 8, pal[k]);
                    }
                }
            }
        }
    }

    void cardTile(Gfx g, Cards.Card c, int x, int y, int w, int h, int level, boolean dim, boolean picked) {
        roundRect(g, x, y, w, h, 4, picked ? -1 : c.rarity().color);
        roundRect(g, x + 1, y + 1, w - 2, h - 2, 3, dim ? 0xFF1C1C22 : 0xFF2A2E3A);
        int art = Math.min(w - 6, h - (level > 0 ? 12 : 8));
        cardArt(g, c, x + (w - art) / 2, y + 3, art);
        if (dim) {
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, -2013265920);
        }

        circle(g, x + 4, y + 4, 4, 0xFFB65CFF);
        this.centeredScaled(g, String.valueOf(c.cost()), x + 4, y + 2, 0.5F, -1);
        if (level > 0) {
            this.centeredScaled(g, "Lv" + level, x + w / 2, y + h - 8, 0.45F, 0xFFCFD8DC);
        }
    }

    void drawCards(Gfx g) {
        int top = this.header(g, "Tower Tussle", true);
        if (this.packShown != null) {
            this.drawPack(g, top);
        } else {
            String coins = String.format("%,d coins · %d wins", Config.coins, Config.gameInt("cards.wins", 0) + Config.gameInt("cards.friendWins", 0));
            this.centeredScaled(g, coins, this.sx + this.sw / 2, top + 3, 0.65F, 0xFFFFD54F);
            int y = top + 14;
            roundRect(g, this.sx + 6, y, this.sw - 12, 44, 8, 0xFF1E3A52);
            g.textScaled("§lBattle", this.sx + 12, y + 5, 0.8F, -1);
            int bw = (this.sw - 24) / 3;

            for (int i = 0; i < 3; i++) {
                int skill = i;
                this.button(
                    g, this.sx + 9 + i * (bw + 3), y + 20, bw, 16, SKILLS[i], new int[]{0xFF2E7D32, 0xFF1E5FD8, 0xFF8B1A1A}[i], -1, () -> this.startBattle(skill)
                );
            }

            int fw0 = 38;
            int fx0 = this.sx + this.sw - 11 - fw0;
            this.button(g, fx0, y + 4, fw0, 12, CardsOnline.playing() ? "Match" : "Friend", 0xFF7B4FE0, -1, () -> {
                if (CardsOnline.playing()) {
                    this.battleOnline = true;
                    this.go(PhoneUiBase.App.CARDS_PLAY);
                } else {
                    this.go(PhoneUiBase.App.CARDS_FRIENDS);
                }
            });
            if (!CardsOnline.invites.isEmpty()) {
                circle(g, fx0 + fw0 - 2, y + 4, 5, 0xFFFF3B30);
                this.centeredScaled(g, String.valueOf(Math.min(9, CardsOnline.invites.size())), fx0 + fw0 - 2, y + 1, 0.6F, -1);
            }

            y += 50;
            List<String> deck = Cards.deck();
            Map<String, Integer> copies = Cards.copies();
            g.textScaled("§lYour deck", this.sx + 8, y, 0.7F, -1);
            this.button(g, this.sx + this.sw - 46, y - 2, 40, 11, "Edit", 0xFF34303F, -1, () -> {
                this.deckSlot = -1;
                this.cardInfo = null;
                this.go(PhoneUiBase.App.CARDS_DECK);
            });
            y += 12;
            int cw = (this.sw - 12 - 9) / 4;
            int ch = cw + 8;

            for (int i = 0; i < deck.size(); i++) {
                Cards.Card c = Cards.card(deck.get(i));
                int x = this.sx + 6 + i % 4 * (cw + 3);
                int cy = y + i / 4 * (ch + 3);
                this.cardTile(g, c, x, cy, cw, ch, Cards.levelFor(copies.getOrDefault(c.id(), 0)), false, false);
            }

            y += 2 * (ch + 3) + 4;
            boolean afford = Config.coins >= 60;
            this.button(g, this.sx + 6, y, this.sw - 12, 16, "Card pack · 60 coins", afford ? 0xFFB8860B : 0xFF3A3328, afford ? -1 : 0xFF8A7A50, () -> {
                List<Cards.Pull> got = Cards.openPack(this.packRandom);
                if (got == null) {
                    this.toast("You need 60 coins (games give coins)");
                } else {
                    this.packShown = got;
                    this.packAt = System.currentTimeMillis();
                    ThePhoneMod.playMessage();
                }
            });
            this.centeredScaled(
                g, Cards.ownedCount() + " of " + Cards.ALL.size() + " cards found · copies level them up", this.sx + this.sw / 2, y + 20, 0.5F, 0xFF9A9AA4
            );
        }
    }

    private void drawPack(Gfx g, int top) {
        long since = System.currentTimeMillis() - this.packAt;
        this.centeredScaled(g, "§lYou got", this.sx + this.sw / 2, top + 6, 0.9F, -1);
        int n = this.packShown.size();
        int cw = Math.min(40, (this.sw - 16) / n - 4);
        int ch = cw + 14;
        int x0 = this.sx + (this.sw - (n * (cw + 4) - 4)) / 2;
        int y = top + 22;

        for (int i = 0; i < n; i++) {
            Cards.Pull p = this.packShown.get(i);
            int x = x0 + i * (cw + 4);
            boolean shown = since > 350L * (i + 1);
            if (!shown) {
                roundRect(g, x, y, cw, ch, 4, 0xFF5A4AA0);
                this.centeredScaled(g, "?", x + cw / 2, y + ch / 2 - 4, 1.2F, 0xFFD9C6FF);
            } else {
                this.cardTile(g, p.card(), x, y, cw, ch, p.levelAfter(), false, false);
                this.centeredScaled(g, p.card().rarity().label, x + cw / 2, y + ch + 2, 0.5F, p.card().rarity().color);
                String note = p.refund() > 0
                    ? "+" + p.refund() + " coins"
                    : (p.isNew() ? "New!" : (p.levelAfter() > p.levelBefore() ? "Level up!" : "+1 copy"));
                this.centeredScaled(g, note, x + cw / 2, y + ch + 9, 0.5F, !p.isNew() && p.levelAfter() <= p.levelBefore() ? 0xFF9A9AA4 : 0xFFFFD54F);
                this.centeredScaled(g, this.ellipsize(p.card().name(), (int)((cw + 2) / 0.45F)), x + cw / 2, y + ch + 16, 0.45F, -1);
            }
        }

        if (since > 350L * (n + 1)) {
            Cards.Pull best = this.packShown.get(0);

            for (Cards.Pull p : this.packShown) {
                if (p.card().rarity().ordinal() > best.card().rarity().ordinal()) {
                    best = p;
                }
            }

            int ty = y + ch + 28;

            for (String l : this.wrap(
                best.card().text() + (best.card().nod().isEmpty() ? "" : " (a nod to " + best.card().nod() + ")"), (int)((this.sw - 16) / 0.55F)
            )) {
                this.centeredScaled(g, l, this.sx + this.sw / 2, ty, 0.55F, 0xFFCFD8DC);
                ty += 7;
            }

            boolean again = Config.coins >= 60;
            int bw = (this.sw - 16) / 2;
            this.button(g, this.sx + 6, this.sy + this.sh - 20, bw, 13, "Done", 0xFF34303F, -1, () -> this.packShown = null);
            this.button(g, this.sx + 10 + bw, this.sy + this.sh - 20, bw, 13, "Another", again ? 0xFFB8860B : 0xFF3A3328, again ? -1 : 0xFF8A7A50, () -> {
                List<Cards.Pull> got = Cards.openPack(this.packRandom);
                if (got != null) {
                    this.packShown = got;
                    this.packAt = System.currentTimeMillis();
                    ThePhoneMod.playMessage();
                }
            });
        }
    }

    void drawCardsDeck(Gfx g) {
        int top = this.header(g, "Deck", true);
        List<String> deck = Cards.deck();
        Map<String, Integer> copies = Cards.copies();
        this.centeredScaled(
            g, this.deckSlot < 0 ? "Tap a deck card, then one to swap in" : "Now tap a card below to put in", this.sx + this.sw / 2, top + 2, 0.5F, 0xFF9A9AA4
        );
        int cw = (this.sw - 12 - 9) / 4;
        int ch = cw + 8;
        int y = top + 10;

        for (int i = 0; i < deck.size(); i++) {
            Cards.Card c = Cards.card(deck.get(i));
            int x = this.sx + 6 + i % 4 * (cw + 3);
            int cy = y + i / 4 * (ch + 3);
            this.cardTile(g, c, x, cy, cw, ch, Cards.levelFor(copies.getOrDefault(c.id(), 0)), false, this.deckSlot == i);
            int slot = i;
            this.hit(x, cy, x + cw, cy + ch, () -> {
                this.deckSlot = this.deckSlot == slot ? -1 : slot;
                this.cardInfo = c.id();
            });
        }

        y += 2 * (ch + 3) + 4;
        g.fill(this.sx + 6, y, this.sx + this.sw - 6, y + 1, 872415231);
        y += 4;
        int infoH = 30;
        int bottom = this.sy + this.sh - infoH - 4;
        int cols = 5;
        int sw5 = (this.sw - 12 - (cols - 1) * 2) / cols;
        int sh5 = sw5 + 8;
        g.scissor(this.sx, y, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int yy = y - this.scroll;
        int i = 0;

        for (Cards.Card c : Cards.ALL) {
            int have = copies.getOrDefault(c.id(), 0);
            int x = this.sx + 6 + i % cols * (sw5 + 2);
            int cy = yy + i / cols * (sh5 + 2);
            boolean inDeck = deck.contains(c.id());
            if (have > 0) {
                this.cardTile(g, c, x, cy, sw5, sh5, Cards.levelFor(have), inDeck, c.id().equals(this.cardInfo));
            } else {
                roundRect(g, x, cy, sw5, sh5, 4, 0xFF1A1A20);
                this.centeredScaled(g, "?", x + sw5 / 2, cy + sh5 / 2 - 4, 0.9F, 0xFF3A3A44);
            }

            this.hit(x, cy, x + sw5, cy + sh5, () -> {
                this.cardInfo = c.id();
                if (have > 0 && this.deckSlot >= 0) {
                    Cards.swapInto(this.deckSlot, c.id());
                    this.deckSlot = -1;
                }
            });
            i++;
        }

        g.endScissor();
        int content = (i + cols - 1) / cols * (sh5 + 2);
        this.scroll = Math.min(this.scroll, Math.max(0, content - (bottom - y)));
        this.clipHits(firstHit, y, bottom);
        Cards.Card c = this.cardInfo == null ? null : Cards.card(this.cardInfo);
        int iy = this.sy + this.sh - infoH;
        roundRect(g, this.sx + 4, iy, this.sw - 8, infoH - 3, 5, 0xFF1C1C22);
        if (c == null) {
            this.centeredScaled(g, "Find more cards in packs from the Tower Tussle menu", this.sx + this.sw / 2, iy + 10, 0.5F, 0xFF9A9AA4);
        } else {
            int have = copies.getOrDefault(c.id(), 0);
            g.textScaled("§l" + (have > 0 ? c.name() : "???"), this.sx + 8, iy + 3, 0.6F, c.rarity().color);
            String right = have > 0
                ? "Lv" + Cards.levelFor(have) + (Cards.nextLevelAt(have) > 0 ? " · " + have + "/" + Cards.nextLevelAt(have) : " · max")
                : c.rarity().label;
            g.textScaled(right, this.sx + this.sw - 8 - this.font().width(right) * 0.5F, iy + 4, 0.5F, 0xFF9A9AA4);
            String text = have > 0 ? c.text() + (c.kind() == Cards.Kind.UNIT ? " · " + statLine(c, Cards.levelFor(have)) : "") : "Not found yet";
            int ty = iy + 11;

            for (String l : this.wrapMax(text, (int)((this.sw - 16) / 0.45F), (infoH - 8 - 11) / 6 + 1)) {
                g.textScaled(l, this.sx + 8, ty, 0.45F, 0xFFCFD8DC);
                ty += 6;
            }
        }
    }

    private static String statLine(Cards.Card c, int level) {
        float s = Cards.scale(level);
        return (c.count() > 1 ? c.count() + "x " : "")
            + Math.round(c.hp() * s)
            + " hp, "
            + Math.round(c.damage() * s)
            + " dmg"
            + (c.flying() ? ", flies" : "")
            + (c.range() >= 1.5F ? ", ranged" : "");
    }

    void drawCardsFriends(Gfx g) {
        int top = this.header(g, "Play a friend", true);
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 5 - this.scroll;
        if (CardsOnline.started && CardsOnline.sim != null) {
            this.button(
                g,
                this.sx + 5,
                y,
                this.sw - 10,
                15,
                (CardsOnline.playing() ? "Back to the match vs " : "Last match vs ") + CardsOnline.opponentName,
                0xFF2E7DA8,
                -1,
                () -> {
                    this.battleOnline = true;
                    this.go(PhoneUiBase.App.CARDS_PLAY);
                }
            );
            y += 20;
        }

        for (String l : this.wrap(
            "Battle a friend who's online. You each bring your own deck and card levels. Wins pay 20 coins.", (int)((this.sw - 14) / 0.55F)
        )) {
            g.textScaled(l, this.sx + 7, y, 0.55F, 0xFF9A9AA4);
            y += 7;
        }

        y += 4;

        for (CardsOnline.Invite inv : List.copyOf(CardsOnline.invites)) {
            roundRect(g, this.sx + 5, y, this.sw - 10, 18, 5, 0xFF1E2A1E);
            this.fitText(g, inv.name() + " invited you", this.sx + 9, y + 5, this.sw - 54, -1);
            this.button(g, this.sx + this.sw - 40, y + 3, 32, 12, "Play", 0xFF34C759, -1, () -> {
                CardsOnline.join(inv);
                this.toast("Joining...");
            });
            y += 21;
        }

        if (CardsOnline.inRoom() && !CardsOnline.started) {
            g.textScaled(
                this.ellipsize("Waiting for " + CardsOnline.opponentName + " to join...", (int)((this.sw - 14) / 0.7F)), this.sx + 7, y + 2, 0.7F, 0xFFFFD60A
            );
            y += 12;
        }

        y = this.friendList(g, y, (id, name) -> {
            CardsOnline.invite(id, name);
            this.toast("Invited " + name);
        });
        g.endScissor();
        int content = y + this.scroll - top;
        this.scroll = Math.max(0, Math.min(this.scroll, content - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
    }

    public void onCardsOnlineStarted() {
        this.battleOnline = true;
        this.battleSlot = -1;
        if (this.app != PhoneUiBase.App.CARDS
            && this.app != PhoneUiBase.App.CARDS_FRIENDS
            && this.app != PhoneUiBase.App.GAMES
            && this.app != PhoneUiBase.App.CARDS_PLAY) {
            this.toast("Tower Tussle with " + CardsOnline.opponentName + " has started");
        } else if (this.app != PhoneUiBase.App.CARDS_PLAY) {
            this.go(PhoneUiBase.App.CARDS_PLAY);
        }
    }

    private int fx(float x) {
        return this.fieldX + Math.round((this.fieldFlip ? 9.0F - x : x) * this.fieldTs);
    }

    private int fy(float y) {
        return this.fieldY + Math.round((this.fieldFlip ? 15.0F - y : y) * this.fieldTs);
    }

    void startBattle(int skill) {
        this.battleOnline = false;
        this.battleSkill = skill;
        List<String> deck = Cards.deck();
        Map<String, Integer> copies = Cards.copies();
        Map<String, Integer> levels = new HashMap<>();
        int sum = 0;

        for (String id : deck) {
            int l = Math.max(1, Cards.levelFor(copies.getOrDefault(id, 0)));
            levels.put(id, l);
            sum += l;
        }

        int avg = Math.max(1, Math.round((float)sum / deck.size()));
        long seed = System.nanoTime();
        this.battle = new CardBattle(deck, levels, CardBattle.botDeck(seed, skill), Math.min(5, avg + (skill == 2 ? 1 : 0)), skill, seed);
        this.battleSlot = -1;
        this.battleLast = System.nanoTime();
        this.battleAcc = 0.0F;
        this.battleRewarded = false;
        this.battleCoins = 0;
        this.go(PhoneUiBase.App.CARDS_PLAY);
    }

    void drawCardsPlay(Gfx g) {
        boolean online = this.battleOnline;
        CardBattle b = online ? CardsOnline.sim : this.battle;
        if (b == null) {
            this.goBack();
        } else {
            int me = online ? CardsOnline.me : 0;
            int them = 1 - me;
            long now = System.nanoTime();
            float dt = Math.min(0.1F, (float)(now - this.battleLast) / 1.0E9F);
            this.battleLast = now;
            if (online) {
                CardsOnline.update();
            } else if (b.winner < 0) {
                for (this.battleAcc += dt; this.battleAcc >= 0.05F && b.winner < 0; this.battleAcc -= 0.05F) {
                    b.step();
                }
            }

            g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, 0xFF1A2A1A);
            int tl = (int)Math.ceil(b.timeLeft());
            String time = tl / 60 + ":" + String.format("%02d", tl % 60);
            int bar = this.sy + 14;
            this.centeredScaled(g, time + (b.doubleMana() ? " · x2" : ""), this.sx + this.sw / 2, bar + 1, 0.65F, b.doubleMana() ? 0xFFFFD54F : -1);
            this.crowns(g, this.sx + (online ? 18 : 8), bar, b.crowns(them), 0xFFFF5A5A);
            this.crowns(g, this.sx + this.sw - 8 - 24, bar, b.crowns(me), 0xFF4FA3FF);
            if (online && CardsOnline.playing()) {
                this.button(g, this.sx + 4, bar - 1, 11, 9, "×", -1440077262, -1, () -> {
                    if (System.currentTimeMillis() - this.resignTapAt < 3000L) {
                        CardsOnline.resign();
                    } else {
                        this.resignTapAt = System.currentTimeMillis();
                        this.toast("Tap × again to resign");
                    }
                });
            }

            int handH = 44;
            float ts = Math.min((this.sw - 6) / 9.0F, (this.sh - 25 - handH) / 15.0F);
            int fw = Math.round(ts * 9.0F);
            int fh = Math.round(ts * 15.0F);
            int fx = this.sx + (this.sw - fw) / 2;
            int fy = this.sy + 23;
            this.fieldX = fx;
            this.fieldY = fy;
            this.fieldTs = ts;
            this.fieldFlip = me == 1;

            for (int ty = 0; ty < 15; ty++) {
                for (int tx = 0; tx < 9; tx++) {
                    g.fill(
                        fx + Math.round(tx * ts),
                        fy + Math.round(ty * ts),
                        fx + Math.round((tx + 1) * ts),
                        fy + Math.round((ty + 1) * ts),
                        (tx + ty & 1) == 0 ? 0xFF4E8A3A : 0xFF467F34
                    );
                }
            }

            g.fill(fx, fy + Math.round(7.0F * ts), fx + fw, fy + Math.round(8.0F * ts), 0xFF3A7FC4);

            for (float bx : CardBattle.BRIDGES) {
                g.fill(fx + Math.round((bx - 0.6F) * ts), fy + Math.round(6.9F * ts), fx + Math.round((bx + 0.6F) * ts), fy + Math.round(8.1F * ts), 0xFF8D6E43);
            }

            Cards.Card picked = this.battleSlot >= 0 && this.battleSlot < b.hands.get(me).size() ? Cards.card(b.hands.get(me).get(this.battleSlot)) : null;
            if (picked != null && picked.kind() == Cards.Kind.UNIT) {
                g.fill(fx, fy + Math.round(8.2F * ts), fx + fw, fy + fh, 587202559);
            }

            for (CardBattle.Tower t : b.towers) {
                float size = t.core ? 1.9F : 1.5F;
                int s = Math.round(size * ts);
                int x0 = this.fx(t.x) - s / 2;
                int y0 = this.fy(t.y) - s / 2;
                int col = t.side == me ? 0xFF4FA3FF : 0xFFFF5A5A;
                if (!t.alive()) {
                    g.fill(x0, y0, x0 + s, y0 + s, 0xFF5A5148);
                    g.fill(x0 + s / 4, y0 + s / 4, x0 + s * 3 / 4, y0 + s * 3 / 4, 0xFF3E3832);
                } else {
                    g.fill(x0, y0, x0 + s, y0 + s, t.hitFlash > 0.0F ? -1 : 0xFF8A8A8A);
                    g.fill(x0 + 1, y0 + 1, x0 + s - 1, y0 + s - 1, lerpColor(col, 0xFF000000, 0.25F));
                    g.fill(x0 + s / 4, y0 + s / 4, x0 + s * 3 / 4, y0 + s * 3 / 4, col);
                    if (t.core) {
                        this.centeredScaled(g, "★", x0 + s / 2, y0 + s / 2 - 3, 0.6F, -8090);
                    }

                    hpBar(g, x0, y0 - 3, s, (float)t.hp / t.maxHp, col);
                }
            }

            for (CardBattle.Unit u : b.units) {
                float size = u.radius() * 2.6F;
                int s = Math.max(4, Math.round(size * ts));
                int cx = this.fx(u.x);
                int cy = this.fy(u.y);
                int col = u.side == me ? 0xFF4FA3FF : 0xFFFF5A5A;
                if (u.flying()) {
                    g.fill(cx - s / 3, cy + s / 2, cx + s / 3, cy + s / 2 + 1, 1426063360);
                }

                int lift = u.flying() ? s / 3 : 0;
                g.fill(cx - s / 2, cy + s / 2 - lift - 1, cx + s / 2, cy + s / 2 - lift, col);
                cardArt(g, u.card, cx - s / 2, cy - s / 2 - lift, s);
                if (u.deploy > 0.0F) {
                    g.fill(cx - s / 2, cy - s / 2 - lift, cx + s / 2, cy + s / 2 - lift, -1996488705);
                } else if (u.stun > 0.0F) {
                    g.fill(cx - s / 2, cy - s / 2 - lift, cx + s / 2, cy + s / 2 - lift, 1721692415);
                } else if (u.hitFlash > 0.0F) {
                    g.fill(cx - s / 2, cy - s / 2 - lift, cx + s / 2, cy + s / 2 - lift, 1442840575);
                }

                if (u.hp < u.maxHp) {
                    hpBar(g, cx - s / 2, cy - s / 2 - lift - 3, s, u.hp / u.maxHp, col);
                }
            }

            for (CardBattle.Spell sp : b.spells) {
                int r = Math.round(sp.card.radius() * ts);
                ring(g, this.fx(sp.x), this.fy(sp.y), r, sp.side == me ? -2008046593 : -1996531110);
            }

            for (CardBattle.Fx f : b.fx) {
                float age = (b.time - f.at()) / 0.35F;
                int x0 = this.fx(f.x0());
                int y0 = this.fy(f.y0());
                int x1 = this.fx(f.x1());
                int y1 = this.fy(f.y1());
                switch (f.kind()) {
                    case 0:
                    case 1:
                        float k = Math.min(1.0F, age * 3.0F);
                        int px = Math.round(x0 + (x1 - x0) * k);
                        int py = Math.round(y0 + (y1 - y0) * k);
                        if (k < 1.0F) {
                            g.fill(px - 1, py - 1, px + 1, py + 1, f.kind() == 0 ? -8090 : -1);
                        }
                        break;
                    case 2:
                    case 3:
                    case 4:
                        int r = Math.round((0.5F + age * 2.5F) * ts);
                        ring(g, x0, y0, r, f.kind() == 2 ? -855668166 : (f.kind() == 3 ? -864224102 : -861998849));
                        break;
                    default:
                        if (age < 0.4F) {
                            g.fill(x1 - 2, y1 - 2, x1 + 2, y1 + 2, -1426063361);
                        }
                }
            }

            if (online && CardsOnline.pendingCard != null) {
                Cards.Card pc = Cards.card(CardsOnline.pendingCard);
                int s = Math.max(5, Math.round(ts * 1.2F));
                if (pc != null) {
                    cardArt(g, pc, this.fx(CardsOnline.pendingX) - s / 2, this.fy(CardsOnline.pendingY) - s / 2, s);
                }

                g.fill(
                    this.fx(CardsOnline.pendingX) - s / 2,
                    this.fy(CardsOnline.pendingY) - s / 2,
                    this.fx(CardsOnline.pendingX) + s / 2,
                    this.fy(CardsOnline.pendingY) + s / 2,
                    -1996488705
                );
            }

            this.hit(fx, fy, fx + fw, fy + fh, () -> {
                if (this.battleSlot >= 0 && b.winner < 0 && this.battleSlot < b.hands.get(me).size()) {
                    float xx = (float)((this.clickX - fx) / ts);
                    float y = (float)((this.clickY - fy) / ts);
                    if (this.fieldFlip) {
                        xx = 9.0F - xx;
                        y = 15.0F - y;
                    }

                    Cards.Card c = Cards.card(b.hands.get(me).get(this.battleSlot));
                    if (c != null && b.mana[me] < c.cost()) {
                        this.toast("Not enough mana yet");
                    } else if (online ? c == null || !CardsOnline.play(c.id(), xx, y) : !b.play(me, this.battleSlot, xx, y)) {
                        if (online && System.currentTimeMillis() < CardsOnline.startsAt) {
                            this.toast("Get ready...");
                        } else {
                            this.toast("Troops go on your side of the river");
                        }
                    } else {
                        this.battleSlot = -1;
                        ThePhoneMod.playClick(1.2F);
                    }
                }
            });
            int hy = fy + fh + 3;
            float mana = b.mana[me];
            int mw = this.sw - 12;
            g.fill(this.sx + 6, hy, this.sx + 6 + mw, hy + 5, 0xFF2A2238);
            g.fill(this.sx + 6, hy, this.sx + 6 + Math.round(mw * mana / 10.0F), hy + 5, 0xFFB65CFF);

            for (int k = 1; k < 10; k++) {
                g.fill(this.sx + 6 + mw * k / 10, hy, this.sx + 7 + mw * k / 10, hy + 5, 1426063360);
            }

            this.centeredScaled(g, String.valueOf((int)mana), this.sx + 6 + Math.round(mw * Math.max(0.05F, Math.min(0.95F, mana / 10.0F))), hy - 1, 0.5F, -1);
            int cy = hy + 8;
            int cardW = Math.min(28, (this.sw - 12 - 22 - 9) / 4);
            int cardH = Math.min(this.sy + this.sh - cy - 2, cardW + 6);
            List<String> hand = b.hands.get(me);

            for (int i = 0; i < hand.size(); i++) {
                Cards.Card c = Cards.card(hand.get(i));
                int x = this.sx + 6 + i * (cardW + 3);
                this.cardTile(g, c, x, cy - (this.battleSlot == i ? 3 : 0), cardW, cardH, 0, c.cost() > mana, this.battleSlot == i);
                int slot = i;
                this.hit(x, cy - 3, x + cardW, cy + cardH, () -> this.battleSlot = this.battleSlot == slot ? -1 : slot);
            }

            String next = b.nextCard(me);
            if (next != null) {
                int nx = this.sx + this.sw - 6 - 20;
                this.centeredScaled(g, "Next", nx + 10, cy - 1, 0.4F, 0xFF9A9AA4);
                this.cardTile(g, Cards.card(next), nx, cy + 5, 20, 22, 0, true, false);
            }

            if (picked != null) {
                this.centeredScaled(g, picked.name() + ": tap the field", this.sx + this.sw / 2, fy + fh - 9, 0.5F, -285212673);
            }

            if (online
                && CardsOnline.playing()
                && (System.currentTimeMillis() < CardsOnline.startsAt || !CardsOnline.isHost() && CardsOnline.debugHorizon() == 0)) {
                g.fill(this.sx, fy + fh / 2 - 20, this.sx + this.sw, fy + fh / 2 + 20, -1442840576);
                this.centeredScaled(g, "vs " + CardsOnline.opponentName, this.sx + this.sw / 2, fy + fh / 2 - 15, 0.7F, -1);
                long left = CardsOnline.startsAt - System.currentTimeMillis();
                this.centeredScaled(
                    g, "§l" + (left > 0L ? String.valueOf(left / 1000L + 1L) : "Get ready"), this.sx + this.sw / 2, fy + fh / 2 - 3, 1.2F, 0xFFFFD54F
                );
            } else if (b.time < 3.0F && b.winner < 0) {
                this.centeredScaled(g, "Tap a card, then the field", this.sx + this.sw / 2, fy + fh / 2 + 10, 0.6F, -1);
            }

            if (online) {
                if (CardsOnline.winner() >= 0) {
                    this.onlineOver(g, b, me);
                }
            } else if (b.winner >= 0) {
                this.battleOver(g, b);
            }
        }
    }

    private void onlineOver(Gfx g, CardBattle b, int me) {
        int w = CardsOnline.winner();
        String why = CardsOnline.endedBy;
        boolean counts = why == null || !why.contains("sync");
        if (this.rewardedMatch != CardsOnline.matchNo) {
            this.rewardedMatch = CardsOnline.matchNo;
            this.battleCoins = !counts ? 0 : (w == me ? 20 : 5);
            if (this.battleCoins > 0) {
                Rewards.earn(this.battleCoins);
            }

            if (counts) {
                Config.setGameInt("cards.friendGames", Config.gameInt("cards.friendGames", 0) + 1);
                if (w == me) {
                    Config.setGameInt("cards.friendWins", Config.gameInt("cards.friendWins", 0) + 1);
                }
            }

            Config.save();
            if (w == me) {
                ThePhoneMod.playMessage();
            } else {
                ThePhoneMod.playClick(0.6F);
            }
        }

        g.fill(this.sx, this.sy + this.sh / 2 - 40, this.sx + this.sw, this.sy + this.sh / 2 + 40, -872415232);
        String title = !counts ? "No result" : (w == me ? "Victory!" : (w == 2 ? "Draw" : "Defeat"));
        int tc = w == me ? 0xFFFFD54F : (w == 2 ? -1 : 0xFFFF6B6B);
        this.centeredScaled(g, "§l" + title, this.sx + this.sw / 2, this.sy + this.sh / 2 - 34, 1.4F, tc);
        String line = why != null ? why : b.crowns(me) + " – " + b.crowns(1 - me) + " crowns vs " + CardsOnline.opponentName;
        this.centeredScaled(g, this.ellipsize(line, (int)((this.sw - 10) / 0.55F)), this.sx + this.sw / 2, this.sy + this.sh / 2 - 16, 0.55F, -1);
        this.centeredScaled(g, "+" + this.battleCoins + " coins", this.sx + this.sw / 2, this.sy + this.sh / 2 - 8, 0.55F, 0xFFFFD54F);
        int bw = (this.sw - 16) / 2;
        boolean gone = why != null && (why.contains("left") || why.contains("connection") || why.contains("closed"));
        String again = gone ? "Gone" : (CardsOnline.rematchAsked ? "Waiting..." : (CardsOnline.rematchOffered ? "Accept rematch" : "Rematch"));
        this.button(
            g, this.sx + 6, this.sy + this.sh / 2 + 6, bw, 14, again, !gone && !CardsOnline.rematchAsked ? 0xFF2E7DA8 : 0xFF34303F, -1, CardsOnline::rematch
        );
        this.button(g, this.sx + 10 + bw, this.sy + this.sh / 2 + 6, bw, 14, "Leave", 0xFF34303F, -1, () -> {
            CardsOnline.leave();
            this.battleOnline = false;
            this.goBack();
        });
    }

    private void battleOver(Gfx g, CardBattle b) {
        if (!this.battleRewarded) {
            this.battleRewarded = true;
            int row = b.winner == 0 ? 0 : (b.winner == 2 ? 1 : 2);
            this.battleCoins = REWARD[row][this.battleSkill];
            Rewards.earn(this.battleCoins);
            Config.setGameInt("cards.games", Config.gameInt("cards.games", 0) + 1);
            if (row == 0) {
                Config.setGameInt("cards.wins", Config.gameInt("cards.wins", 0) + 1);
            }

            Config.save();
            if (row == 0) {
                ThePhoneMod.playMessage();
            } else {
                ThePhoneMod.playClick(0.6F);
            }
        }

        g.fill(this.sx, this.sy + this.sh / 2 - 36, this.sx + this.sw, this.sy + this.sh / 2 + 36, -872415232);
        String title = b.winner == 0 ? "Victory!" : (b.winner == 2 ? "Draw" : "Defeat");
        int tc = b.winner == 0 ? 0xFFFFD54F : (b.winner == 2 ? -1 : 0xFFFF6B6B);
        this.centeredScaled(g, "§l" + title, this.sx + this.sw / 2, this.sy + this.sh / 2 - 30, 1.4F, tc);
        this.centeredScaled(
            g, b.crowns(0) + " – " + b.crowns(1) + " crowns · +" + this.battleCoins + " coins", this.sx + this.sw / 2, this.sy + this.sh / 2 - 12, 0.6F, -1
        );
        int bw = (this.sw - 16) / 2;
        this.button(g, this.sx + 6, this.sy + this.sh / 2 + 4, bw, 14, "Again", 0xFF2E7DA8, -1, () -> {
            this.goBack();
            this.startBattle(this.battleSkill);
        });
        this.button(g, this.sx + 10 + bw, this.sy + this.sh / 2 + 4, bw, 14, "Menu", 0xFF34303F, -1, this::goBack);
    }

    private void crowns(Gfx g, int x, int y, int n, int col) {
        for (int i = 0; i < 3; i++) {
            int c = i < n ? col : 0xFF3A3A44;
            g.fill(x + i * 8, y + 3, x + i * 8 + 6, y + 7, c);
            g.fill(x + i * 8, y + 1, x + i * 8 + 1, y + 3, c);
            g.fill(x + i * 8 + 5, y + 1, x + i * 8 + 6, y + 3, c);
            g.fill(x + i * 8 + 2, y, x + i * 8 + 4, y + 3, c);
        }
    }

    private static void hpBar(Gfx g, int x, int y, int w, float f, int col) {
        g.fill(x, y, x + w, y + 2, -1442840576);
        g.fill(x, y, x + Math.max(0, Math.round(w * Math.max(0.0F, Math.min(1.0F, f)))), y + 2, col);
    }

    private static void ring(Gfx g, int cx, int cy, int r, int col) {
        if (r > 0) {
            int steps = Math.max(12, r * 4);

            for (int i = 0; i < steps; i++) {
                double a = (Math.PI * 2) * i / steps;
                int x = cx + (int)Math.round(Math.cos(a) * r);
                int y = cy + (int)Math.round(Math.sin(a) * r);
                g.fill(x, y, x + 1, y + 1, col);
            }
        }
    }

    @Override
    void onLeave(PhoneUiBase.App from) {
        super.onLeave(from);
        if (from == PhoneUiBase.App.CARDS_PLAY && !this.battleOnline && this.battle != null && this.battle.winner < 0) {
            this.battle = null;
        }

        if (from == PhoneUiBase.App.CARDS) {
            this.packShown = null;
        }
    }

    public void debugBattle(int skill, int steps, boolean autoPlay) {
        this.startBattle(skill);
        Random r = new Random(7L);

        for (int i = 0; i < steps && this.battle.winner < 0; i++) {
            this.battle.step();
            if (autoPlay && i % 25 == 0) {
                this.battle.play(0, r.nextInt(4), 1.0F + r.nextFloat() * 7.0F, 9.0F + r.nextFloat() * 5.0F);
            }
        }

        this.battleLast = System.nanoTime();
    }

    public String debugBattleState() {
        CardBattle b = this.battle;
        if (b == null) {
            return "none";
        }

        int hp = 0;

        for (CardBattle.Tower t : b.towers) {
            hp += Math.max(0, t.hp);
        }

        return "t=" + Math.round(b.time) + " units=" + b.units.size() + " crowns=" + b.crowns(0) + "-" + b.crowns(1) + " winner=" + b.winner + " towerHp=" + hp;
    }

    public String debugPack() {
        List<Cards.Pull> got = Cards.openPack(new Random(42L));
        if (got == null) {
            return "not enough coins";
        }

        this.packShown = got;
        this.packAt = System.currentTimeMillis() - 5000L;
        StringBuilder sb = new StringBuilder();

        for (Cards.Pull p : got) {
            sb.append(p.card().id()).append(p.isNew() ? "(new)" : "").append(' ');
        }

        return sb.toString().strip();
    }

    public void debugDeckPick(int slot, String id) {
        this.deckSlot = slot;
        this.cardInfo = id;
    }
}
