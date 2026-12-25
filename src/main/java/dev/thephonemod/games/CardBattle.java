package dev.thephonemod.games;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class CardBattle {
    public static final float W = 9.0F;
    public static final float H = 15.0F;
    public static final float RIVER_TOP = 7.0F;
    public static final float RIVER_BOTTOM = 8.0F;
    public static final float DT = 0.05F;
    public static final float[] BRIDGES = new float[]{2.0F, 7.0F};
    public static final float MATCH = 180.0F;
    public static final float DOUBLE_AT = 120.0F;
    public static final float MAX_MANA = 10.0F;
    public static final float MANA_EVERY = 2.8F;
    public static final float DEPLOY = 1.0F;
    public static final int YOU = 0;
    public static final int BOT = 1;
    public final List<Tower> towers = new ArrayList<>();
    public final List<Unit> units = new ArrayList<>();
    public final List<Spell> spells = new ArrayList<>();
    public final List<Fx> fx = new ArrayList<>();
    public final float[] mana = new float[]{5.0F, 5.0F};
    public final List<List<String>> hands = List.of(new ArrayList<>(), new ArrayList<>());
    private final List<List<String>> queues = List.of(new ArrayList<>(), new ArrayList<>());
    public final int[] levels = new int[2];
    private final List<Map<String, Integer>> sideLevels;
    public final boolean versus;
    public float time;
    public int winner = -1;
    public final int botSkill;
    private final Random rnd;
    private float botThink;
    private int nextId;
    public boolean debugBotOff;

    public CardBattle(List<String> deck, Map<String, Integer> yourLevels, List<String> botDeck, int botLevel, int botSkill, long seed) {
        this(deck, yourLevels, botDeck, Map.of(), botLevel, botSkill, false, seed);
    }

    public static CardBattle versus(List<String> deck0, Map<String, Integer> levels0, List<String> deck1, Map<String, Integer> levels1, long seed) {
        return new CardBattle(deck0, levels0, deck1, levels1, 0, -1, true, seed);
    }

    private CardBattle(
        List<String> deck,
        Map<String, Integer> yourLevels,
        List<String> botDeck,
        Map<String, Integer> botLevels,
        int botLevel,
        int botSkill,
        boolean versus,
        long seed
    ) {
        this.rnd = new Random(seed);
        this.botSkill = botSkill;
        this.versus = versus;
        this.sideLevels = List.of(yourLevels, botLevels);
        this.levels[0] = averageLevel(deck, yourLevels);
        this.levels[1] = versus ? averageLevel(botDeck, botLevels) : botLevel;
        float ty = Cards.scale(this.levels[0]);
        float tb = Cards.scale(this.levels[1]);
        this.towers.add(new Tower(0, false, 2.0F, 12.5F, ty));
        this.towers.add(new Tower(0, false, 7.0F, 12.5F, ty));
        this.towers.add(new Tower(0, true, 4.5F, 14.0F, ty));
        this.towers.add(new Tower(1, false, 2.0F, 2.5F, tb));
        this.towers.add(new Tower(1, false, 7.0F, 2.5F, tb));
        this.towers.add(new Tower(1, true, 4.5F, 1.0F, tb));
        List<String> d0 = new ArrayList<>(deck);
        List<String> d1 = new ArrayList<>(botDeck);
        Collections.shuffle(d0, this.rnd);
        Collections.shuffle(d1, this.rnd);

        for (int i = 0; i < d0.size(); i++) {
            (i < 4 ? this.hands.get(0) : this.queues.get(0)).add(d0.get(i));
        }

        for (int i = 0; i < d1.size(); i++) {
            (i < 4 ? this.hands.get(1) : this.queues.get(1)).add(d1.get(i));
        }
    }

    private static int averageLevel(List<String> deck, Map<String, Integer> lv) {
        int sum = 0;

        for (String id : deck) {
            sum += lv.getOrDefault(id, 1);
        }

        return Math.max(1, Math.round((float)sum / Math.max(1, deck.size())));
    }

    public int levelOf(int side, String id) {
        return !this.versus && side != 0 ? this.levels[1] : this.sideLevels.get(side).getOrDefault(id, 1);
    }

    public boolean playCard(int side, String id, float x, float y) {
        int slot = this.hands.get(side).indexOf(id);
        return slot >= 0 && this.play(side, slot, x, y);
    }

    public Unit debugSpawn(String id, int side, float x, float y) {
        Unit u = new Unit(Cards.card(id), side, x, y, 1, this.nextId++);
        u.deploy = 0.0F;
        this.units.add(u);
        return u;
    }

    public long checksum() {
        long h = 1125899906842597L;
        h = 31L * h + Float.floatToIntBits(this.time);
        h = 31L * h + Float.floatToIntBits(this.mana[0]);
        h = 31L * h + Float.floatToIntBits(this.mana[1]);

        for (Tower t : this.towers) {
            h = 31L * h + t.hp;
        }

        for (Unit u : this.units) {
            h = 31L * h + u.id;
            h = 31L * h + Float.floatToIntBits(u.x);
            h = 31L * h + Float.floatToIntBits(u.y);
            h = 31L * h + Float.floatToIntBits(u.hp);
        }

        h = 31L * h + this.spells.size();

        for (List<String> hand : this.hands) {
            h = 31L * h + hand.hashCode();
        }

        return h;
    }

    public String nextCard(int side) {
        return this.queues.get(side).isEmpty() ? null : this.queues.get(side).get(0);
    }

    public boolean doubleMana() {
        return this.time >= 120.0F;
    }

    public float timeLeft() {
        return Math.max(0.0F, 180.0F - this.time);
    }

    public int crowns(int side) {
        int c = 0;

        for (Tower t : this.towers) {
            if (t.side != side && !t.alive()) {
                c += t.core ? 3 : 1;
            }
        }

        return Math.min(3, c);
    }

    public boolean canDeploy(int side, Cards.Card c, float x, float y) {
        if (!(x < 0.3F) && !(x > 8.7F) && !(y < 0.3F) && !(y > 14.7F)) {
            if (c.kind() == Cards.Kind.SPELL) {
                return true;
            } else if (side == 0) {
                return y >= 8.2F ? true : y >= 4.5F && y < 7.0F && this.laneTowerDown(1, x < 4.5F ? 0 : 1);
            } else {
                return y <= 6.8F ? true : y <= 10.5F && y > 8.0F && this.laneTowerDown(0, x < 4.5F ? 0 : 1);
            }
        } else {
            return false;
        }
    }

    private boolean laneTowerDown(int side, int lane) {
        for (Tower t : this.towers) {
            if (t.side == side && !t.core && (t.x < 4.5F ? 0 : 1) == lane) {
                return !t.alive();
            }
        }

        return false;
    }

    public boolean play(int side, int slot, float x, float y) {
        if (this.winner >= 0) {
            return false;
        }

        List<String> hand = this.hands.get(side);
        if (slot >= 0 && slot < hand.size()) {
            Cards.Card c = Cards.card(hand.get(slot));
            if (c != null && !(this.mana[side] < c.cost()) && this.canDeploy(side, c, x, y)) {
                this.mana[side] = this.mana[side] - c.cost();
                int level = this.levelOf(side, c.id());
                if (c.kind() == Cards.Kind.SPELL) {
                    this.spells.add(new Spell(c, side, x, y, level));
                } else {
                    for (int i = 0; i < c.count(); i++) {
                        double a = c.count() == 1 ? 0.0 : (Math.PI * 2) * i / c.count();
                        float r = c.count() == 1 ? 0.0F : 0.45F;
                        this.units
                            .add(new Unit(c, side, clampX(x + (float)StrictMath.cos(a) * r), y + (float)StrictMath.sin(a) * r, level, this.nextId++));
                    }
                }

                hand.remove(slot);
                this.queues.get(side).add(c.id());
                hand.add(slot, this.queues.get(side).remove(0));
                return true;
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private static float clampX(float x) {
        return Math.max(0.3F, Math.min(8.7F, x));
    }

    public void step() {
        if (this.winner < 0) {
            this.time += 0.05F;
            float regen = 0.017857144F * (this.doubleMana() ? 2 : 1);
            this.mana[0] = Math.min(10.0F, this.mana[0] + regen);
            this.mana[1] = Math.min(10.0F, this.mana[1] + regen * (!this.versus && this.botSkill == 0 ? 0.7F : 1.0F));

            for (Tower t : this.towers) {
                t.hitFlash = Math.max(0.0F, t.hitFlash - 0.05F);
                if (t.alive()) {
                    t.cooldown -= 0.05F;
                    if (!(t.cooldown > 0.0F)) {
                        Unit best = null;
                        float bd = Float.MAX_VALUE;

                        for (Unit u : this.units) {
                            if (u.side != t.side && !(u.deploy > 0.0F)) {
                                float d = d2(t.x, t.y, u.x, u.y);
                                float reach = t.range + t.size() + u.radius();
                                if (d < reach * reach && d < bd) {
                                    bd = d;
                                    best = u;
                                }
                            }
                        }

                        if (best != null) {
                            this.hurt(best, t.damage);
                            this.fx.add(new Fx(t.x, t.y, best.x, best.y, 0, this.time));
                            t.cooldown = 0.8F;
                        }
                    }
                }
            }

            for (Spell sp : new ArrayList<>(this.spells)) {
                sp.wait -= 0.05F;
                if (!(sp.wait > 0.0F)) {
                    this.spells.remove(sp);
                    this.land(sp);
                }
            }

            for (Unit u : new ArrayList<>(this.units)) {
                if (!(u.hp <= 0.0F)) {
                    u.hitFlash = Math.max(0.0F, u.hitFlash - 0.05F);
                    u.attackAnim = Math.max(0.0F, u.attackAnim - 0.05F);
                    if (u.deploy > 0.0F) {
                        u.deploy -= 0.05F;
                    } else if (u.stun > 0.0F) {
                        u.stun -= 0.05F;
                    } else {
                        this.act(u);
                    }
                }
            }

            this.units.removeIf(u -> u.hp <= 0.0F);
            this.fx.removeIf(f -> this.time - f.at() > 0.35F);
            if (!this.versus && !this.debugBotOff) {
                this.botTurn();
            }

            boolean youCore = false;
            boolean botCore = false;

            for (Tower t : this.towers) {
                if (t.core && t.side == 0) {
                    youCore = t.alive();
                }

                if (t.core && t.side == 1) {
                    botCore = t.alive();
                }
            }

            if (!botCore) {
                this.winner = 0;
            } else if (!youCore) {
                this.winner = 1;
            } else if (this.time >= 180.0F) {
                int a = this.crowns(0);
                int b = this.crowns(1);
                if (a != b) {
                    this.winner = a > b ? 0 : 1;
                } else {
                    float wa = this.weakest(0);
                    float wb = this.weakest(1);
                    this.winner = Math.abs(wa - wb) < 0.005F ? 2 : (wa > wb ? 0 : 1);
                }
            }
        }
    }

    private float weakest(int side) {
        float w = 1.0F;

        for (Tower t : this.towers) {
            if (t.side == side && t.alive()) {
                w = Math.min(w, (float)t.hp / t.maxHp);
            }
        }

        return w;
    }

    private void land(Spell sp) {
        Cards.Card c = sp.card;
        float s = Cards.scale(sp.level);
        float r2 = c.radius() * c.radius();
        this.fx.add(new Fx(sp.x, sp.y, sp.x, sp.y, c.damage() < 0 ? 3 : (c.stun() > 1.0F ? 4 : 2), this.time));

        for (Unit u : this.units) {
            if (!(d2(sp.x, sp.y, u.x, u.y) > r2)) {
                if (c.damage() < 0) {
                    if (u.side == sp.side) {
                        u.hp = Math.min(u.maxHp, u.hp - c.damage() * s);
                    }
                } else if (u.side != sp.side) {
                    this.hurt(u, c.damage() * s);
                    if (c.stun() > 0.0F) {
                        u.stun = Math.max(u.stun, c.stun());
                    }
                }
            }
        }

        if (c.damage() > 0) {
            for (Tower t : this.towers) {
                if (t.side != sp.side && t.alive() && !(d2(sp.x, sp.y, t.x, t.y) > (c.radius() + 0.6F) * (c.radius() + 0.6F))) {
                    t.hp = t.hp - Math.round(c.damage() * s * 0.35F);
                    t.hitFlash = 0.2F;
                    if (c.stun() > 0.0F) {
                        t.cooldown = Math.max(t.cooldown, c.stun());
                    }
                }
            }
        }
    }

    private void hurt(Unit u, float dmg) {
        u.hp -= dmg;
        u.hitFlash = 0.15F;
    }

    private void act(Unit u) {
        Cards.Card c = u.card;
        Object target = null;
        float best = Float.MAX_VALUE;
        if (c.targets() != Cards.Targets.BUILDINGS) {
            float sight = Math.max(5.0F, c.range() + 1.5F);

            for (Unit o : this.units) {
                if (o.side != u.side && !(o.hp <= 0.0F) && !(o.deploy > 0.0F) && (!o.flying() || c.targets() != Cards.Targets.GROUND)) {
                    float d = d2(u.x, u.y, o.x, o.y);
                    if (d < sight * sight && d < best) {
                        best = d;
                        target = o;
                    }
                }
            }
        }

        if (target == null) {
            for (Tower t : this.towers) {
                if (t.side != u.side && t.alive()) {
                    float d = d2(u.x, u.y, t.x, t.y);
                    boolean otherLane = !t.core && t.x < 4.5F != u.x < 4.5F;
                    if (otherLane) {
                        d += 40.0F;
                    }

                    if (d < best) {
                        best = d;
                        target = t;
                    }
                }
            }
        }

        u.target = target;
        if (target != null) {
            float tx = target instanceof Unit o ? o.x : ((Tower)target).x;
            float ty = target instanceof Unit o ? o.y : ((Tower)target).y;
            float reach = c.range() + u.radius() + (target instanceof Tower t2 ? t2.size() : ((Unit)target).radius());
            float dist = (float)Math.sqrt(d2(u.x, u.y, tx, ty));
            u.cooldown -= 0.05F;
            if (dist <= reach) {
                if (u.cooldown <= 0.0F) {
                    u.cooldown = c.hitEvery();
                    u.attackAnim = 0.15F;
                    this.strike(u, target, tx, ty);
                }
            } else {
                float mx = tx;
                float my = ty;
                boolean uTop = u.y < 7.5F;
                boolean tTop = ty < 7.5F;
                if (!u.flying() && uTop != tTop) {
                    float bx = Math.abs(u.x - BRIDGES[0]) < Math.abs(u.x - BRIDGES[1]) ? BRIDGES[0] : BRIDGES[1];
                    if (Math.abs(u.x - bx) > 0.2F) {
                        mx = bx;
                        my = uTop ? 6.8F : 8.2F;
                    } else {
                        mx = bx;
                        my = uTop ? 8.3F : 6.7F;
                    }
                }

                float dx = mx - u.x;
                float dy = my - u.y;
                float len = (float)Math.sqrt(dx * dx + dy * dy);
                if (!(len < 1.0E-4F)) {
                    float stepLen = Math.min(len, c.speed() * 0.05F);
                    u.x = clampX(u.x + dx / len * stepLen);
                    u.y = Math.max(0.2F, Math.min(14.8F, u.y + dy / len * stepLen));

                    for (Unit o : this.units) {
                        if (o != u && o.side == u.side && o.flying() == u.flying()) {
                            float d = d2(u.x, u.y, o.x, o.y);
                            float min = u.radius() + o.radius();
                            if (d < min * min && d > 1.0E-6F) {
                                float k = (float)((min - Math.sqrt(d)) * 0.25 / Math.sqrt(d));
                                u.x = clampX(u.x + (u.x - o.x) * k);
                                u.y = u.y + (u.y - o.y) * k;
                            }
                        }
                    }
                }
            }
        }
    }

    private void strike(Unit u, Object target, float tx, float ty) {
        Cards.Card c = u.card;
        this.fx.add(new Fx(u.x, u.y, tx, ty, c.range() >= 1.5F ? 1 : 5, this.time));
        if (target instanceof Tower t) {
            t.hp = t.hp - Math.round(u.damage);
            t.hitFlash = 0.2F;
        } else {
            Unit o = (Unit)target;
            if (c.splash() > 0.0F) {
                for (Unit e : this.units) {
                    if (e.side != u.side
                        && !(e.hp <= 0.0F)
                        && (!e.flying() || c.targets() != Cards.Targets.GROUND)
                        && d2(tx, ty, e.x, e.y) <= c.splash() * c.splash()) {
                        this.hurt(e, u.damage);
                    }
                }
            } else {
                this.hurt(o, u.damage);
            }
        }
    }

    static float d2(float ax, float ay, float bx, float by) {
        return (ax - bx) * (ax - bx) + (ay - by) * (ay - by);
    }

    private void botTurn() {
        this.botThink -= 0.05F;
        if (!(this.botThink > 0.0F)) {
            this.botThink = this.botSkill == 0 ? 2.2F : (this.botSkill == 1 ? 0.9F : 0.4F);
            List<String> hand = this.hands.get(1);
            Unit threat = null;
            float threatHp = 0.0F;

            for (Unit u : this.units) {
                if (u.side == 0 && !(u.y > 9.5F) && u.hp > threatHp) {
                    threatHp = u.hp;
                    threat = u;
                }
            }

            int bestSlot = -1;
            float bx = 0.0F;
            float by = 0.0F;
            if (threat != null && this.botSkill == 0 && this.rnd.nextInt(2) == 0) {
                threat = null;
            }

            Unit pushing = null;

            for (Unit u : this.units) {
                if (u.side == 1 && u.y > 8.0F && (pushing == null || u.y > pushing.y)) {
                    pushing = u;
                }
            }

            if (threat == null && pushing != null && this.botSkill > 0 && this.mana[1] >= (this.botSkill == 2 ? 4 : 6)) {
                for (int i = 0; i < hand.size(); i++) {
                    Cards.Card c = Cards.card(hand.get(i));
                    if (c != null && !(c.cost() > this.mana[1]) && c.kind() != Cards.Kind.SPELL && c.hp() < 900) {
                        bestSlot = i;
                        bx = pushing.x;
                        by = 6.4F;
                        break;
                    }
                }

                if (bestSlot >= 0) {
                    this.play(1, bestSlot, clampX(bx), by);
                    return;
                }
            }

            if (threat != null) {
                int crowd = 0;

                for (Unit u : this.units) {
                    if (u.side == 0 && d2(u.x, u.y, threat.x, threat.y) < 4.0F) {
                        crowd++;
                    }
                }

                for (int i = 0; i < hand.size(); i++) {
                    Cards.Card c = Cards.card(hand.get(i));
                    if (c != null && !(c.cost() > this.mana[1])) {
                        if (c.kind() == Cards.Kind.SPELL) {
                            if (c.damage() > 0 && (crowd >= 3 || threatHp < c.damage() * 1.1F) && this.botSkill > 0) {
                                bestSlot = i;
                                bx = threat.x;
                                by = threat.y - 0.5F;
                                break;
                            }
                        } else if (c.targets() != Cards.Targets.BUILDINGS && (!threat.flying() || c.targets() != Cards.Targets.GROUND)) {
                            bestSlot = i;
                            bx = threat.x + (this.rnd.nextFloat() - 0.5F);
                            by = Math.max(1.5F, Math.min(6.5F, threat.y - 2.2F));
                        }
                    }
                }
            } else if (this.mana[1] >= (this.botSkill == 0 ? 9 : (this.botSkill == 1 ? 8 : 7)) || this.time > 120.0F && this.mana[1] >= 6.0F) {
                int lane = this.laneTowerHp(0, 0) <= this.laneTowerHp(0, 1) ? 0 : 1;
                int tank = -1;
                int any = -1;

                for (int i = 0; i < hand.size(); i++) {
                    Cards.Card c = Cards.card(hand.get(i));
                    if (c != null && !(c.cost() > this.mana[1]) && c.kind() != Cards.Kind.SPELL) {
                        if (c.hp() >= 900 && tank < 0) {
                            tank = i;
                        }

                        if (any < 0 || this.rnd.nextBoolean()) {
                            any = i;
                        }
                    }
                }

                bestSlot = tank >= 0 ? tank : any;
                bx = BRIDGES[lane] + (this.rnd.nextFloat() - 0.5F);
                by = tank >= 0 ? 2.2F : 5.5F;
            }

            if (bestSlot >= 0) {
                this.play(1, bestSlot, clampX(bx), by);
            }
        }
    }

    private int laneTowerHp(int side, int lane) {
        for (Tower t : this.towers) {
            if (t.side == side && !t.core && (t.x < 4.5F ? 0 : 1) == lane) {
                return t.alive() ? t.hp : 0;
            }
        }

        return 0;
    }

    public static List<String> botDeck(long seed, int skill) {
        Random r = new Random(seed);
        List<String> all = new ArrayList<>();

        for (Cards.Card c : Cards.ALL) {
            if (skill > 0 || c.rarity().ordinal() <= Cards.Rarity.RARE.ordinal()) {
                all.add(c.id());
            }
        }

        Collections.shuffle(all, r);
        List<String> d = new ArrayList<>(all.subList(0, 8));
        int troops = 0;

        for (String id : d) {
            if (Cards.card(id).kind() == Cards.Kind.UNIT) {
                troops++;
            }
        }

        for (int i = 8; i < all.size() && troops < 5; i++) {
            if (Cards.card(all.get(i)).kind() == Cards.Kind.UNIT) {
                for (int k = 0; k < d.size(); k++) {
                    if (Cards.card(d.get(k)).kind() == Cards.Kind.SPELL) {
                        d.set(k, all.get(i));
                        troops++;
                        break;
                    }
                }
            }
        }

        return d;
    }

    public record Fx(float x0, float y0, float x1, float y1, int kind, float at) {
    }

    public static final class Spell {
        public final Cards.Card card;
        public final int side;
        public final int level;
        public final float x;
        public final float y;
        public float wait;

        Spell(Cards.Card card, int side, float x, float y, int level) {
            this.card = card;
            this.side = side;
            this.x = x;
            this.y = y;
            this.level = level;
            this.wait = 0.6F;
        }
    }

    public static final class Tower {
        public final int side;
        public final boolean core;
        public final float x;
        public final float y;
        public final float range;
        public final int maxHp;
        public final int damage;
        public int hp;
        float cooldown;
        public float hitFlash;

        Tower(int side, boolean core, float x, float y, float level) {
            this.side = side;
            this.core = core;
            this.x = x;
            this.y = y;
            this.range = core ? 5.2F : 5.0F;
            this.maxHp = Math.round((core ? 2400 : 1400) * level);
            this.damage = Math.round((core ? 60 : 50) * level);
            this.hp = this.maxHp;
        }

        public boolean alive() {
            return this.hp > 0;
        }

        public float size() {
            return this.core ? 1.0F : 0.75F;
        }
    }

    public static final class Unit {
        public final Cards.Card card;
        public final int side;
        public float x;
        public float y;
        public float hp;
        public float maxHp;
        public float stun;
        public float deploy;
        public float cooldown;
        public float hitFlash;
        public float attackAnim;
        public final float damage;
        public Object target;
        public final int id;

        Unit(Cards.Card card, int side, float x, float y, int level, int id) {
            this.card = card;
            this.side = side;
            this.x = x;
            this.y = y;
            float s = Cards.scale(level);
            this.hp = this.maxHp = card.hp() * s;
            this.damage = card.damage() * s;
            this.deploy = 1.0F;
            this.id = id;
        }

        public boolean flying() {
            return this.card.flying();
        }

        public float radius() {
            return this.card.hp() >= 1500 ? 0.55F : (this.card.count() >= 4 ? 0.22F : 0.35F);
        }
    }
}
