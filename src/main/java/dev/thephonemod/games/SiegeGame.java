package dev.thephonemod.games;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class SiegeGame {
    public static final int COLS = 10;
    public static final int ROWS = 13;
    public static final List<Level> LEVELS = List.of(
        new Level(
            "Meadow",
            Difficulty.EASY,
            new int[][]{{0, 1}, {7, 1}, {7, 5}, {2, 5}, {2, 9}, {8, 9}, {8, 12}},
            1.0F,
            1.0F,
            20,
            50,
            6,
            0xFF6DAA45,
            0xFF9B7653,
            Deco.OAK
        ),
        new Level(
            "Birch Forest",
            Difficulty.EASY,
            new int[][]{{9, 0}, {9, 3}, {1, 3}, {1, 7}, {6, 7}, {6, 10}, {2, 10}, {2, 12}},
            1.15F,
            1.0F,
            20,
            50,
            7,
            0xFF79B653,
            0xFF8F6E4C,
            Deco.BIRCH
        ),
        new Level(
            "Desert",
            Difficulty.NORMAL,
            new int[][]{{0, 6}, {3, 6}, {3, 1}, {7, 1}, {7, 10}, {4, 10}, {4, 12}},
            1.4F,
            1.05F,
            15,
            55,
            8,
            0xFFDCCB8A,
            0xFFB89A5E,
            Deco.CACTUS
        ),
        new Level(
            "Swamp",
            Difficulty.NORMAL,
            new int[][]{{5, 0}, {5, 2}, {1, 2}, {1, 6}, {8, 6}, {8, 9}, {3, 9}, {3, 12}},
            1.95F,
            1.1F,
            15,
            60,
            9,
            0xFF4F6B3A,
            0xFF5B4A32,
            Deco.LILY
        ),
        new Level(
            "Snowy Taiga",
            Difficulty.HARD,
            new int[][]{{0, 1}, {8, 1}, {8, 4}, {1, 4}, {1, 8}, {8, 8}, {8, 11}, {0, 11}},
            2.5F,
            1.15F,
            10,
            85,
            10,
            0xFFE6EEF2,
            0xFF8C7B6B,
            Deco.SPRUCE
        ),
        new Level(
            "Nether Edge",
            Difficulty.EXPERT,
            new int[][]{{4, 0}, {4, 4}, {7, 4}, {7, 8}, {3, 8}, {3, 12}},
            2.9F,
            1.2F,
            8,
            100,
            12,
            0xFF7A2E2B,
            0xFF4A2A22,
            Deco.NETHERRACK
        )
    );
    public static final int MAX_TOWER_LEVEL = 3;
    public static final float SHOT_LIFE = 0.18F;
    public static final float BLAST_LIFE = 0.4F;
    private final int levelIndex;
    private final Level level;
    private final float[][] points;
    private final float[] segStart;
    private final float pathLength;
    private final Set<Integer> pathCells = new HashSet<>();
    private final Set<Integer> decoCells = new HashSet<>();
    private final List<Mob> mobs = new ArrayList<>();
    private final List<Tower> towers = new ArrayList<>();
    private final List<Shot> shots = new ArrayList<>();
    private final List<Blast> blasts = new ArrayList<>();
    private final List<MobType> queue = new ArrayList<>();
    private int lives;
    private int emeralds;
    private int wave;
    private int kills;
    private int leaked;
    private boolean waveRunning;
    private boolean won;
    private boolean lost;
    private boolean fast;
    private float time;
    private float spawnIn;

    public SiegeGame(int levelIndex) {
        this.levelIndex = Math.max(0, Math.min(LEVELS.size() - 1, levelIndex));
        this.level = LEVELS.get(this.levelIndex);
        int[][] wp = this.level.path();
        this.points = new float[wp.length][];

        for (int i = 0; i < wp.length; i++) {
            this.points[i] = new float[]{wp[i][0] + 0.5F, wp[i][1] + 0.5F};
        }

        this.segStart = new float[wp.length];
        float len = 0.0F;

        for (int i = 1; i < wp.length; i++) {
            this.segStart[i - 1] = len;
            len += Math.abs(this.points[i][0] - this.points[i - 1][0]) + Math.abs(this.points[i][1] - this.points[i - 1][1]);
            int dc = Integer.signum(wp[i][0] - wp[i - 1][0]);
            int dr = Integer.signum(wp[i][1] - wp[i - 1][1]);
            int c = wp[i - 1][0];
            int r = wp[i - 1][1];

            while (true) {
                this.pathCells.add(cell(c, r));
                if (c == wp[i][0] && r == wp[i][1]) {
                    break;
                }

                c += dc;
                r += dr;
            }
        }

        this.segStart[wp.length - 1] = len;
        this.pathLength = len;
        this.lives = this.level.lives();
        this.emeralds = this.level.emeralds();
        Random random = new Random(1000L + this.levelIndex);

        for (int tries = 0; this.decoCells.size() < 9 && tries < 400; tries++) {
            int c = random.nextInt(10);
            int r = random.nextInt(13);
            if ((!this.nearPath(c, r) || random.nextInt(3) == 0) && !this.pathCells.contains(cell(c, r))) {
                this.decoCells.add(cell(c, r));
            }
        }
    }

    private static int cell(int c, int r) {
        return r * 10 + c;
    }

    private boolean nearPath(int c, int r) {
        for (int dc = -1; dc <= 1; dc++) {
            for (int dr = -1; dr <= 1; dr++) {
                if (this.pathCells.contains(cell(c + dc, r + dr))) {
                    return true;
                }
            }
        }

        return false;
    }

    public float[] at(float d) {
        if (d <= 0.0F) {
            float[] a = this.points[0];
            float[] b = this.points[1];
            float dx = Math.signum(b[0] - a[0]);
            float dy = Math.signum(b[1] - a[1]);
            return new float[]{a[0] + dx * d, a[1] + dy * d};
        }

        for (int i = 1; i < this.points.length; i++) {
            if (d <= this.segStart[i] || i == this.points.length - 1) {
                float[] a = this.points[i - 1];
                float[] b = this.points[i];
                float t = Math.min(d - this.segStart[i - 1], this.segStart[i] - this.segStart[i - 1]);
                float dx = Math.signum(b[0] - a[0]);
                float dy = Math.signum(b[1] - a[1]);
                return new float[]{a[0] + dx * t, a[1] + dy * t};
            }
        }

        return (float[])this.points[this.points.length - 1].clone();
    }

    public boolean isPath(int c, int r) {
        return this.pathCells.contains(cell(c, r));
    }

    public boolean isDeco(int c, int r) {
        return this.decoCells.contains(cell(c, r));
    }

    public int[] start() {
        return this.level.path()[0];
    }

    public int[] village() {
        int[][] p = this.level.path();
        return p[p.length - 1];
    }

    public boolean canBuild(int c, int r) {
        return c >= 0 && r >= 0 && c < 10 && r < 13 && !this.isPath(c, r) && !this.isDeco(c, r) ? this.towerAt(c, r) == null : false;
    }

    public Tower towerAt(int c, int r) {
        for (Tower t : this.towers) {
            if (t.col == c && t.row == r) {
                return t;
            }
        }

        return null;
    }

    public boolean build(TowerType type, int c, int r) {
        if (!this.over() && this.canBuild(c, r) && this.emeralds >= type.cost) {
            this.emeralds = this.emeralds - type.cost;
            this.towers.add(new Tower(type, c, r));
            return true;
        } else {
            return false;
        }
    }

    public boolean upgrade(Tower t) {
        int cost = t.upgradeCost();
        if (!this.over() && cost != 0 && this.emeralds >= cost) {
            this.emeralds -= cost;
            t.spent += cost;
            t.level++;
            return true;
        } else {
            return false;
        }
    }

    public void sell(Tower t) {
        if (!this.over() && this.towers.remove(t)) {
            this.emeralds = this.emeralds + t.sellValue();
        }
    }

    public boolean startWave() {
        if (!this.over() && !this.waveRunning && this.wave < this.level.waves()) {
            this.queue.clear();
            this.queue.addAll(waveMobs(this.levelIndex, this.wave));
            this.wave++;
            this.waveRunning = true;
            this.spawnIn = 0.0F;
            return true;
        } else {
            return false;
        }
    }

    static List<MobType> waveMobs(int levelIndex, int wave) {
        Random random = new Random(levelIndex * 7919L + wave * 104729L + 17L);
        int waves = LEVELS.get(levelIndex).waves();
        List<MobType> pool = new ArrayList<>();
        pool.add(MobType.ZOMBIE);
        if (wave >= 1 || levelIndex >= 2) {
            pool.add(MobType.SPIDER);
        }

        if (wave >= 2 || levelIndex >= 3) {
            pool.add(MobType.SKELETON);
        }

        if (wave >= 3 || levelIndex >= 2 && wave >= 1) {
            pool.add(MobType.CREEPER);
        }

        if (wave >= 4 || levelIndex >= 3 && wave >= 2) {
            pool.add(MobType.IRON_ZOMBIE);
        }

        int count = 4 + wave * 2 + levelIndex;
        List<MobType> out = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            out.add(pool.get(random.nextInt(pool.size())));
        }

        if (levelIndex >= 3 && wave == waves - 1) {
            out.add(MobType.RAVAGER);
        }

        if (levelIndex >= 5 && wave == waves / 2) {
            out.add(MobType.RAVAGER);
        }

        return out;
    }

    private float spawnGap() {
        return Math.max(0.35F, 1.0F - this.wave * 0.04F - this.levelIndex * 0.06F);
    }

    private Mob spawn(MobType type) {
        float grow = 1.0F + 0.12F * (this.wave - 1);
        Mob m = new Mob(type, type.hp * this.level.hpScale() * grow, type.speed * this.level.speedScale());
        this.mobs.add(m);
        return m;
    }

    public void update(long dtMs) {
        float dt = Math.min(0.1F, (float)dtMs / 1000.0F) * (this.fast ? 2 : 1);

        while (dt > 0.0F && !this.over()) {
            float step = Math.min(dt, 0.025F);
            this.step(step);
            dt -= step;
        }

        if (this.over()) {
            this.time = this.time + Math.min(0.1F, (float)dtMs / 1000.0F);
        }

        this.shots.removeIf(s -> this.time - s.born() > 0.18F);
        this.blasts.removeIf(b -> this.time - b.born() > 0.4F);
    }

    private void step(float dt) {
        this.time += dt;
        if (this.waveRunning && !this.queue.isEmpty()) {
            this.spawnIn -= dt;
            if (this.spawnIn <= 0.0F) {
                this.spawn(this.queue.remove(0));
                this.spawnIn = this.spawnGap();
            }
        }

        for (int i = this.mobs.size() - 1; i >= 0; i--) {
            Mob m = this.mobs.get(i);
            m.sinceHit += dt;
            if (m.slowFor > 0.0F) {
                m.slowFor -= dt;
                if (m.slowFor <= 0.0F) {
                    m.slow = 1.0F;
                }
            }

            m.dist = m.dist + m.speed * m.slow * dt;
            if (m.dist >= this.pathLength) {
                this.mobs.remove(i);
                this.lives = Math.max(0, this.lives - m.type.damage);
                this.leaked++;
                if (m.type == MobType.CREEPER) {
                    float[] v = this.at(this.pathLength);
                    this.blasts.add(new Blast(v[0], v[1], 1.2F, this.time));
                }

                if (this.lives == 0) {
                    this.lost = true;
                    return;
                }
            }
        }

        for (Tower t : this.towers) {
            t.sinceShot += dt;
            t.cooldown -= dt;
            if (!(t.cooldown > 0.0F)) {
                Mob target = this.target(t);
                if (target != null) {
                    this.fire(t, target);
                    t.cooldown = t.type.cooldown;
                }
            }
        }

        if (this.waveRunning && this.queue.isEmpty() && this.mobs.isEmpty()) {
            this.waveRunning = false;
            this.emeralds = this.emeralds + 5 + this.wave * 2;
            if (this.wave >= this.level.waves()) {
                this.won = true;
            }
        }
    }

    private Mob target(Tower t) {
        float tx = t.col + 0.5F;
        float ty = t.row + 0.5F;
        float r2 = t.range() * t.range();
        Mob best = null;

        for (Mob m : this.mobs) {
            if (!(m.dist < 0.0F)) {
                float[] p = this.at(m.dist);
                float dx = p[0] - tx;
                float dy = p[1] - ty;
                if (!(dx * dx + dy * dy > r2)) {
                    if (best == null) {
                        best = m;
                    } else if (t.type == TowerType.LIGHTNING ? m.hp > best.hp : m.dist > best.dist) {
                        best = m;
                    }
                }
            }
        }

        return best;
    }

    private void fire(Tower t, Mob target) {
        float[] p = this.at(target.dist);
        float tx = t.col + 0.5F;
        float ty = t.row + 0.5F;
        this.shots.add(new Shot(t.type, tx, ty, p[0], p[1], this.time));
        t.aimX = p[0];
        t.aimY = p[1];
        t.sinceShot = 0.0F;
        if (t.type == TowerType.TNT) {
            float radius = 1.1F;
            this.blasts.add(new Blast(p[0], p[1], radius, this.time));

            for (Mob m : new ArrayList<>(this.mobs)) {
                float[] q = this.at(m.dist);
                float dx = q[0] - p[0];
                float dy = q[1] - p[1];
                if (dx * dx + dy * dy <= radius * radius) {
                    this.hurt(m, t.damage(), true);
                }
            }
        } else {
            this.hurt(target, t.damage(), t.type.piercing());
            if (t.type == TowerType.FROST && target.hp > 0.0F) {
                target.slow = Math.min(target.slow, t.slowFactor());
                target.slowFor = 1.6F;
            }
        }
    }

    private void hurt(Mob m, float damage, boolean piercing) {
        float d = piercing ? damage : Math.max(1.0F, damage - m.type.armor);
        m.hp -= d;
        m.sinceHit = 0.0F;
        if (m.hp <= 0.0F && this.mobs.remove(m)) {
            this.emeralds = this.emeralds + m.type.bounty;
            this.kills++;
        }
    }

    public int levelIndex() {
        return this.levelIndex;
    }

    public Level level() {
        return this.level;
    }

    public int lives() {
        return this.lives;
    }

    public int emeralds() {
        return this.emeralds;
    }

    public int wave() {
        return this.wave;
    }

    public int waves() {
        return this.level.waves();
    }

    public boolean waveRunning() {
        return this.waveRunning;
    }

    public int kills() {
        return this.kills;
    }

    public int leaked() {
        return this.leaked;
    }

    public boolean won() {
        return this.won;
    }

    public boolean lost() {
        return this.lost;
    }

    public boolean over() {
        return this.won || this.lost;
    }

    public boolean fast() {
        return this.fast;
    }

    public void toggleFast() {
        this.fast = !this.fast;
    }

    public float time() {
        return this.time;
    }

    public int stars() {
        if (!this.won) {
            return 0;
        } else if (this.lives == this.level.lives()) {
            return 3;
        } else {
            return this.lives * 2 >= this.level.lives() ? 2 : 1;
        }
    }

    public List<Mob> mobs() {
        return this.mobs;
    }

    public List<Tower> towers() {
        return this.towers;
    }

    public List<Shot> shots() {
        return this.shots;
    }

    public List<Blast> blasts() {
        return this.blasts;
    }

    public int queued() {
        return this.queue.size();
    }

    public void debugGive(int n) {
        this.emeralds += n;
    }

    public record Blast(float x, float y, float radius, float born) {
    }

    public enum Deco {
        OAK,
        BIRCH,
        CACTUS,
        LILY,
        SPRUCE,
        NETHERRACK;
    }

    public enum Difficulty {
        EASY("Easy", 0xFF4CAF50),
        NORMAL("Normal", 0xFFFFC107),
        HARD("Hard", 0xFFFF7043),
        EXPERT("Expert", 0xFFE53935);

        public final String label;
        public final int color;

        Difficulty(String label, int color) {
            this.label = label;
            this.color = color;
        }
    }

    public record Level(
        String name,
        Difficulty difficulty,
        int[][] path,
        float hpScale,
        float speedScale,
        int lives,
        int emeralds,
        int waves,
        int grass,
        int dirt,
        Deco deco
    ) {
    }

    public static final class Mob {
        public final MobType type;
        public final float maxHp;
        public float hp;
        public float dist;
        public float slow = 1.0F;
        public float slowFor;
        public float sinceHit = 1.0F;
        final float speed;

        Mob(MobType type, float hp, float speed) {
            this.type = type;
            this.maxHp = hp;
            this.hp = hp;
            this.speed = speed;
            this.dist = -0.6F;
        }
    }

    public enum MobType {
        ZOMBIE("Zombie", 10.0F, 0.9F, 2, 1, 0),
        SPIDER("Spider", 7.0F, 1.6F, 2, 1, 0),
        SKELETON("Skeleton", 9.0F, 1.1F, 3, 1, 0),
        CREEPER("Creeper", 14.0F, 0.85F, 4, 3, 0),
        IRON_ZOMBIE("Iron zombie", 28.0F, 0.75F, 5, 2, 2),
        RAVAGER("Ravager", 160.0F, 0.55F, 25, 6, 1);

        public final String label;
        public final float hp;
        public final float speed;
        public final int bounty;
        public final int damage;
        public final int armor;

        MobType(String label, float hp, float speed, int bounty, int damage, int armor) {
            this.label = label;
            this.hp = hp;
            this.speed = speed;
            this.bounty = bounty;
            this.damage = damage;
            this.armor = armor;
        }
    }

    public record Shot(TowerType type, float x1, float y1, float x2, float y2, float born) {
    }

    public static final class Tower {
        public final TowerType type;
        public final int col;
        public final int row;
        public int level = 1;
        public int spent;
        float cooldown;
        public float aimX;
        public float aimY;
        public float sinceShot = 9.0F;

        Tower(TowerType type, int col, int row) {
            this.type = type;
            this.col = col;
            this.row = row;
            this.spent = type.cost;
            this.aimX = col + 0.5F;
            this.aimY = row + 1.5F;
        }

        public float range() {
            return this.type.range + 0.3F * (this.level - 1);
        }

        public float damage() {
            return this.type.damage * (float)Math.pow(1.6, this.level - 1);
        }

        public int upgradeCost() {
            return this.level >= 3 ? 0 : this.type.upgrades[this.level - 1];
        }

        public int sellValue() {
            return this.spent * 7 / 10;
        }

        float slowFactor() {
            return 0.55F - 0.1F * (this.level - 1);
        }
    }

    public enum TowerType {
        ARCHER("Dispenser", 15, 2.6F, 3.0F, 0.8F, new int[]{12, 20}),
        FROST("Snow Golem", 20, 2.2F, 1.0F, 1.0F, new int[]{14, 22}),
        TNT("TNT Cannon", 30, 2.8F, 7.0F, 2.0F, new int[]{20, 32}),
        LIGHTNING("Lightning Rod", 45, 3.6F, 18.0F, 2.6F, new int[]{30, 45});

        public final String label;
        public final int cost;
        public final float range;
        public final float damage;
        public final float cooldown;
        final int[] upgrades;

        TowerType(String label, int cost, float range, float damage, float cooldown, int[] upgrades) {
            this.label = label;
            this.cost = cost;
            this.range = range;
            this.damage = damage;
            this.cooldown = cooldown;
            this.upgrades = upgrades;
        }

        boolean piercing() {
            return this == TNT || this == LIGHTNING;
        }
    }
}
