package dev.thephonemod.games;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class BeatHop {
    public static final int HEIGHT = 10;
    public static final float DT = 0.004166667F;
    static final float GRAVITY = 88.0F;
    static final float JUMP_V = 19.5F;
    static final float PAD_V = 27.0F;
    static final float ORB_V = 20.0F;
    static final float MAX_FALL = 30.0F;
    static final float FAST = 1.35F;
    static final float LAND = 0.35F;
    public static final char EMPTY = '.';
    public static final char BLOCK = '#';
    public static final char SPIKE = '^';
    public static final char SPIKE_DOWN = 'v';
    public static final char PAD = 'p';
    public static final char ORB = 'o';
    public static final char FLIP = 'G';
    public static final char NORMAL = 'N';
    public static final char FASTER = 'F';
    public static final char SLOWER = 'S';
    public final Level level;
    public final char[][] cells;
    public final int length;
    public final boolean practice;
    public float x;
    public float y;
    public float vy;
    public float speedMul = 1.0F;
    public int gravity = 1;
    public boolean onGround = true;
    public boolean dead;
    public boolean won;
    private final Set<Integer> used = new HashSet<>();
    private boolean wasHeld;
    private float pressBuffer;
    public int ticks;
    public float spin;
    private float[] checkpoint;
    private int lastCheckpointTick;
    private Set<Integer> checkpointUsed;
    public static final List<Level> LEVELS = List.of(
        new Level(
            "First Steps",
            "Very easy",
            0xFF3B7DD8,
            0xFF7EC8E3,
            7.5F,
            110,
            "12. ^ 8. ^ 8. ^ 7. # # # 6. ^ 7. ^ 9. # # # # 6. ^ 7. #. #. ## ## 8. ^ 8. ^ 9. # 6. 4p. 10. ^ 7. ^ 12."
        ),
        new Level(
            "Meadow Beat",
            "Easy",
            0xFF2E9E4F,
            0xFFA8E063,
            8.0F,
            120,
            "10. ^ 6. ^ ^ 7. # # #^ # # 6. ^ ^ 7. # ## ## 6. ^ 5. ^ 6. p 4. ^ ^ 6. ## ## ## #^ ## 7. ^ ^ 6. # # # 5. ^ 4. ^ 10."
        ),
        new Level(
            "Cavern Groove",
            "Normal",
            0xFF5B3A8C,
            0xFFC86DD7,
            8.5F,
            128,
            "10. ^ ^ 6. # ## ### ### 5. ^ ^ 6. p 2. ^ ^ 6. ...o 2. 3^ 6. ^ ^ 5. # # #^ # 6. ^ 4. ^ ^ 5. ## ## ...o 2. 2^ 5. # ## ### 4. ^ ^ 10."
        ),
        new Level(
            "Redstone Rush",
            "Hard",
            0xFF8C1F1F,
            0xFFE8603C,
            9.0F,
            136,
            "10. ^ ^ 5. # ## ##^ ## 5. p 2. 3^ 5. ^ ^..o 2^ 6. ^ ^ 5. ## 2^ ## 5. # # #^ # # 5. ^ ^..o 2^ 6. ^ ^ ^ 6. G/# 2/# /# /# /# /# /# /#v /# /# /# /# /#v /# /# /# N/# 8. ^ ^ 4. # ## ### ### 6. ^ 12."
        ),
        new Level(
            "Skyline Pulse",
            "Harder",
            0xFF1F3C8C,
            0xFF5BD3E8,
            9.5F,
            140,
            "10. ^ ^ 4. # ## ### ### 4. ^ ^ 4. p 2. 3^ 4. ^ ^..o 2^ 4. F 6. ^ 5. ^ ^ 5. # ## ##^ ## 4. S 4. ^ ^..o 2^ ^..o 2^ 4. ^ ^ 4. G/# 2/# /# /# /# /# /#v /# /# /# /#v /#v /# /# /# /#v /# /# N/# 6. ## 2^ ## 5. ^ ^ ^ 4. ^ 12."
        ),
        new Level(
            "Nether Drift",
            "Insane",
            0xFF5A1010,
            0xFFFF7A1A,
            10.0F,
            150,
            "10. ^ ^ 4. # #^ #^ # 4. ^ ^ 3. ^ ^..o 2^ ^..o 2^ 3. p 2. 3^ 3. ## 2^ ## 3. F 5. ^ ^ 4. ^ 3. ^ ^...o 3^ 3. S 3. G/# 2/# /# /# /# /#v /# /# /# /#v /#v /# /# /# /#v /# /# /# /#v /# N/# 5. p 2. 3^ 3. ^ ^..o 2^ 3. # ## ### ### 5. ^ ^ ^ 4. ^ ^ 12."
        ),
        new Level(
            "Void Cascade",
            "Nightmare",
            0xFF101030,
            0xFF6A3FD6,
            10.5F,
            160,
            "10. ^ ^ 3. ## 2^ ## 3. # ## ##^ ## 3. ^ ^ 2. ^ ^..o 2^ ^..o 2^ 2. p 2. 3^ 2. ^ ^ ^ 3. F 5. ^ ^ 5. ^ ^ 5. ^ ^...o 3^ 4. S 2. G/# 2/# /# /# /#v /# /# /#v /#v /# /# /# /#v /# /# /# /#v /#v /# /# N/# 3. p 2. 3^ 2. ^ ^..o 2^ 3. # ## ### ### 2. ^ ^ ^ 3. ^ ^ 2. ^ ^ 12."
        ),
        new Level(
            "Endless Night",
            "Extreme nightmare",
            0xFF050508,
            0xFF8C1F5A,
            11.0F,
            174,
            "10. ^ ^ 3. ## 2^ ## 2. ## 2^ ## 3. ^ ^ 2. ^ ^..o 2^ ^..o 2^ 2. ^ ^...o 3^ 2. p 2. 3^ 2. F 5. ^ ^ 5. ^ ^ 5. ^ ^..o 2^ 4. S 2. G/# 2/# /# /# /#v /#v /# /# /# /#v /#v /# /# /# /#v /# /# /# /#v /#v /# /# N/# 2. p 2. 3^ 2. ^ ^..o 2^ ^..o 2^ 2. # ## ### ### 2. ^ ^ ^ 3. ^ ^ 3. ^ ^ 3. ^ 12."
        )
    );

    public static char[][] parse(String data) {
        List<char[]> cols = new ArrayList<>();

        for (String tok : data.trim().split("\\s+")) {
            int i = 0;

            while (i < tok.length() && Character.isDigit(tok.charAt(i))) {
                i++;
            }

            int n = i == 0 ? 1 : Integer.parseInt(tok.substring(0, i));
            String c = tok.substring(i);
            char[] col = new char[10];
            Arrays.fill(col, '.');
            int slash = c.indexOf('/');
            String up = slash < 0 ? c : c.substring(0, slash);
            String down = slash < 0 ? "" : c.substring(slash + 1);

            for (int k = 0; k < up.length() && k < 10; k++) {
                col[k] = up.charAt(k);
            }

            for (int k = 0; k < down.length() && k < 10; k++) {
                col[9 - k] = down.charAt(k);
            }

            for (int r = 0; r < n; r++) {
                cols.add((char[])col.clone());
            }
        }

        return cols.toArray(new char[0][]);
    }

    public BeatHop(Level level, boolean practice) {
        this.level = level;
        this.cells = parse(level.data());
        this.length = this.cells.length;
        this.practice = practice;
        this.x = 0.0F;
    }

    public float speed() {
        return this.level.speed() * this.speedMul;
    }

    public float progress() {
        return Math.min(1.0F, Math.max(0.0F, this.x / this.length));
    }

    char at(int cx, int cy) {
        return cx >= 0 && cx < this.length && cy >= 0 && cy < 10 ? this.cells[cx][cy] : '.';
    }

    public void step(boolean held) {
        if (!this.dead && !this.won) {
            this.ticks++;
            boolean pressed = held && !this.wasHeld;
            this.wasHeld = held;
            if (pressed) {
                this.pressBuffer = 0.1F;
            } else {
                this.pressBuffer = Math.max(0.0F, this.pressBuffer - 0.004166667F);
            }

            if (this.onGround && (held || this.pressBuffer > 0.0F)) {
                this.vy = 19.5F * this.gravity;
                this.onGround = false;
                this.pressBuffer = 0.0F;
                this.spin++;
            }

            this.x = this.x + this.speed() * 0.004166667F;
            this.vy = this.vy - 88.0F * this.gravity * 0.004166667F;
            this.vy = Math.max(-30.0F, Math.min(30.0F, this.vy));
            this.y = this.y + this.vy * 0.004166667F;
            this.onGround = false;
            if (this.gravity > 0 && this.y <= 0.0F) {
                this.y = 0.0F;
                this.vy = 0.0F;
                this.onGround = true;
            }

            if (!(this.y > 11.0F) && !(this.y < -2.0F)) {
                int x0 = (int)Math.floor(this.x);
                int x1 = (int)Math.floor(this.x + 0.999F);
                int y0 = (int)Math.floor(this.y);
                int y1 = (int)Math.floor(this.y + 0.999F);

                for (int cx = x0; cx <= x1; cx++) {
                    for (int cy = y0; cy <= y1; cy++) {
                        char c = this.at(cx, cy);
                        if (c == '#' && this.overlaps(cx, cy, cx + 1, cy + 1, 0.001F)) {
                            if (this.gravity > 0 && this.vy <= 0.0F && this.y > cy + 1 - 0.35F) {
                                this.y = cy + 1;
                                this.vy = 0.0F;
                                this.onGround = true;
                            } else {
                                if (this.gravity >= 0 || !(this.vy >= 0.0F) || !(this.y + 1.0F < cy + 0.35F)) {
                                    this.die();
                                    return;
                                }

                                this.y = cy - 1;
                                this.vy = 0.0F;
                                this.onGround = true;
                            }
                        }
                    }
                }

                for (int cx = x0 - 1; cx <= x1 + 1; cx++) {
                    for (int cy = Math.max(0, y0 - 1); cy <= Math.min(9, y1 + 1); cy++) {
                        char c = this.at(cx, cy);
                        switch (c) {
                            case '^':
                                if (this.hazard(cx + 0.3F, cy, cx + 0.7F, cy + 0.55F)) {
                                    this.die();
                                    return;
                                }
                                break;
                            case 'o':
                                int key = cx * 10 + cy;
                                if (this.pressBuffer > 0.0F && !this.used.contains(key) && this.overlaps(cx - 0.15F, cy - 0.15F, cx + 1.15F, cy + 1.15F, 0.0F)) {
                                    this.used.add(key);
                                    this.pressBuffer = 0.0F;
                                    this.vy = 20.0F * this.gravity;
                                    this.onGround = false;
                                    this.spin++;
                                }
                                break;
                            case 'p':
                                int keyx = cx * 10 + cy;
                                boolean touch = this.gravity > 0
                                    ? this.overlaps(cx, cy, cx + 1, cy + 0.35F, 0.0F)
                                    : this.overlaps(cx, cy + 0.65F, cx + 1, cy + 1, 0.0F);
                                if (touch && !this.used.contains(keyx)) {
                                    this.used.add(keyx);
                                    this.vy = 27.0F * this.gravity;
                                    this.onGround = false;
                                    this.spin++;
                                }
                                break;
                            case 'v':
                                if (this.hazard(cx + 0.3F, cy + 0.45F, cx + 0.7F, cy + 1)) {
                                    this.die();
                                    return;
                                }
                        }
                    }

                    if (cx >= 0 && cx < this.length && this.x + 0.5F >= cx + 0.5F && this.x + 0.5F - this.speed() * 0.004166667F < cx + 0.5F) {
                        for (char c : this.cells[cx]) {
                            switch (c) {
                                case 'F':
                                    this.speedMul = 1.35F;
                                    break;
                                case 'G':
                                    if (this.gravity > 0) {
                                        this.gravity = -1;
                                        this.onGround = false;
                                    }
                                    break;
                                case 'N':
                                    if (this.gravity < 0) {
                                        this.gravity = 1;
                                        this.onGround = false;
                                    }
                                    break;
                                case 'S':
                                    this.speedMul = 1.0F;
                            }
                        }
                    }
                }

                if (this.x >= this.length) {
                    this.won = true;
                }

                if (this.practice && this.onGround && this.ticks - this.lastCheckpointTick > 720) {
                    this.saveCheckpoint();
                }
            } else {
                this.die();
            }
        }
    }

    private boolean overlaps(float ax, float ay, float bx, float by, float inset) {
        return this.x + inset < bx && this.x + 1.0F - inset > ax && this.y + inset < by && this.y + 1.0F - inset > ay;
    }

    private boolean hazard(float ax, float ay, float bx, float by) {
        return this.overlaps(ax, ay, bx, by, 0.12F);
    }

    private void die() {
        this.dead = true;
    }

    private void saveCheckpoint() {
        this.lastCheckpointTick = this.ticks;
        this.checkpoint = new float[]{this.x, this.y, this.vy, this.speedMul, this.gravity, this.ticks, this.spin};
        this.checkpointUsed = new HashSet<>(this.used);
    }

    public boolean hasCheckpoint() {
        return this.checkpoint != null;
    }

    public void respawn() {
        if (this.checkpoint != null) {
            this.x = this.checkpoint[0];
            this.y = this.checkpoint[1];
            this.vy = this.checkpoint[2];
            this.speedMul = this.checkpoint[3];
            this.gravity = (int)this.checkpoint[4];
            this.ticks = (int)this.checkpoint[5];
            this.spin = this.checkpoint[6];
            this.used.clear();
            this.used.addAll(this.checkpointUsed);
            this.dead = false;
            this.onGround = true;
            this.wasHeld = true;
            this.lastCheckpointTick = this.ticks;
        }
    }

    public BeatHop copy() {
        BeatHop c = new BeatHop(this.level, this.cells, this.practice);
        c.x = this.x;
        c.y = this.y;
        c.vy = this.vy;
        c.speedMul = this.speedMul;
        c.gravity = this.gravity;
        c.onGround = this.onGround;
        c.dead = this.dead;
        c.won = this.won;
        c.used.addAll(this.used);
        c.wasHeld = this.wasHeld;
        c.pressBuffer = this.pressBuffer;
        c.ticks = this.ticks;
        c.spin = this.spin;
        return c;
    }

    private BeatHop(Level level, char[][] cells, boolean practice) {
        this.level = level;
        this.cells = cells;
        this.length = cells.length;
        this.practice = practice;
    }

    public String stateKey() {
        return this.ticks
            + ":"
            + Math.round(this.y * 1000.0F)
            + ":"
            + Math.round(this.vy * 100.0F)
            + ":"
            + this.gravity
            + ":"
            + this.onGround
            + ":"
            + this.wasHeld
            + ":"
            + (this.pressBuffer > 0.0F)
            + ":"
            + this.speedMul
            + ":"
            + this.used;
    }

    public boolean fresh(int cx, int cy) {
        return !this.used.contains(cx * 10 + cy);
    }

    public static int reward(int level) {
        return new int[]{15, 25, 40, 60, 90, 130, 180, 260}[level];
    }

    public record Level(String name, String difficulty, int top, int bottom, float speed, int bpm, String data) {
    }
}
