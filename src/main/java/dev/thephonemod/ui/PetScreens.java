package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import java.time.LocalTime;
import java.util.function.IntUnaryOperator;

abstract class PetScreens extends ArtScreens {
    static final int PET_COLOR = 0xFFFF9F43;
    static final String[] KINDS = new String[]{"cat", "dog", "fox"};
    static final String[] KIND_NAMES = new String[]{"Cat", "Dog", "Fox"};
    final PhoneUiBase.Field petNameField = new PhoneUiBase.Field(16);
    private long heartsAt;
    private static final String[] CAT_A = new String[]{
        "...........o.o",
        "..........obob",
        "o.........bbbb",
        "ob........bebn",
        ".b..bbbbbbbbbb",
        "..bbbbbbbbbbb.",
        "..bdbdbdbbbb..",
        "..bbbbbbbbbb..",
        "..b.b....b.b..",
        "..o.o....o.o.."
    };
    private static final String[] CAT_B = new String[]{
        "...........o.o",
        "..........obob",
        ".o........bbbb",
        ".b........bebn",
        "..b.bbbbbbbbbb",
        "..bbbbbbbbbbb.",
        "..bdbdbdbbbb..",
        "..bbbbbbbbbb..",
        "...b.b..b.b...",
        "...o.o..o.o..."
    };
    private static final String[] DOG_A = new String[]{
        "..........bbb.",
        ".........bbbbb",
        "o.......ddbebn",
        "ob......dbbbbb",
        ".bb.....d.bbb.",
        "..bbbbbbbbbb..",
        "..bbbbbbbbbb..",
        "..llllllllbb..",
        "..b.b....b.b..",
        "..o.o....o.o.."
    };
    private static final String[] DOG_B = new String[]{
        "..........bbb.",
        ".........bbbbb",
        ".o......ddbebn",
        ".b......dbbbbb",
        "..bb....d.bbb.",
        "..bbbbbbbbbb..",
        "..bbbbbbbbbb..",
        "..llllllllbb..",
        "...b.b..b.b...",
        "...o.o..o.o..."
    };
    private static final String[] FOX_A = new String[]{
        "..........o..o",
        "..........bo.b",
        "..........bbbb",
        "w.........bebbn",
        "bb........llll.",
        ".bbbbbbbbbbbl..",
        "..bbbbbbbbbb...",
        "..bbbbbbbbbb...",
        "..d.d....d.d...",
        "..o.o....o.o..."
    };
    private static final String[] FOX_B = new String[]{
        "..........o..o",
        "..........bo.b",
        "..........bbbb",
        ".w........bebbn",
        ".bb.......llll.",
        "..bbbbbbbbbbl..",
        "..bbbbbbbbbb...",
        "..bbbbbbbbbb...",
        "...d.d..d.d....",
        "...o.o..o.o...."
    };
    private static final String[] CAT_SIT = new String[]{
        "........o.o.",
        ".......obob.",
        ".......bbbb.",
        ".......bebn.",
        "......bbbbb.",
        ".....bbbbbb.",
        "o...bbbdbbb.",
        "ob..bbbbbbb.",
        ".bbbbbbbbbb.",
        "....o.o.o.o."
    };
    private static final String[] DOG_SIT = new String[]{
        "........bbb.",
        ".......bbbbb",
        "......ddbebn",
        "......dbbbbb",
        "......dbbbb.",
        ".....bbbbbb.",
        "o...bbbllbb.",
        "ob..bbbllbb.",
        ".bbbbbbbbbb.",
        "....o.o.o.o."
    };
    private static final String[] FOX_SIT = new String[]{
        "........o..o",
        "........bo.b",
        "........bbbb",
        "........bebbn",
        "......bbllll",
        ".....bbbbll.",
        "w...bbbbbbb.",
        "bb..bbbbbbb.",
        ".bbbbbbbbbb.",
        "....o.o.o.o."
    };
    private static final String[] CAT_SLEEP = new String[]{
        "...........o.o", "..........obob", "..........bbbb", "..bbbbbbbbkbbn", ".bbbdbdbdbbbbb", "obbbbbbbbbbbb.", ".oooooooooooo."
    };
    private static final String[] DOG_SLEEP = new String[]{
        "..........bbb.", ".........bbbbb", "........ddbkbn", "..bbbbbbdbbbbb", ".bbbbbbbbbbbb.", "obbllllllllbb.", ".oooooooooooo."
    };
    private static final String[] FOX_SLEEP = new String[]{
        "..........o..o", "..........bo.b", "..........bbbb", "..bbbbbbbbbkbbn", ".bbbbbbbbbllll.", "wbbbbbbbbbbbb..", ".oooooooooooo.."
    };
    private static final String[] HEART = new String[]{".rr.rr.", "rrrrrrr", "rrrrrrr", ".rrrrr.", "..rrr..", "...r..."};
    private int[] petRemoveAt;

    static int kindIndex(String kind) {
        for (int i = 0; i < KINDS.length; i++) {
            if (KINDS[i].equals(kind)) {
                return i;
            }
        }

        return -1;
    }

    private static IntUnaryOperator palette(int kind) {
        int body = kind == 0 ? 0xFF9C9CA6 : (kind == 1 ? 0xFFB07A4A : 0xFFE8742A);
        int dark = kind == 0 ? 0xFF6E6E78 : (kind == 1 ? 0xFF6B4423 : 0xFF2A2020);
        int light = kind == 0 ? 0xFFD8D8DE : (kind == 1 ? 0xFFE8CFA8 : 0xFFF6EEE4);
        return c -> {
            return switch (c) {
                case 98 -> body;
                default -> 0;
                case 100 -> dark;
                case 101 -> 0xFF101010;
                case 107 -> 0xFF3A3A3A;
                case 108 -> light;
                case 110 -> kind == 1 ? 0xFF2A1A12 : 0xFFFF8FA3;
                case 111 -> 0xFF1A1A1E;
                case 114 -> 0xFFFF4D6D;
                case 119 -> 0xFFF6F6F6;
            };
        };
    }

    private static String[] walk(int kind, boolean b) {
        return switch (kind) {
            case 0 -> b ? CAT_B : CAT_A;
            case 1 -> b ? DOG_B : DOG_A;
            default -> b ? FOX_B : FOX_A;
        };
    }

    private static String[] sit(int kind) {
        return kind == 0 ? CAT_SIT : (kind == 1 ? DOG_SIT : FOX_SIT);
    }

    private static String[] sleep(int kind) {
        return kind == 0 ? CAT_SLEEP : (kind == 1 ? DOG_SLEEP : FOX_SLEEP);
    }

    static boolean petAsleep() {
        int h = LocalTime.now().getHour();
        return h >= 23 || h < 7;
    }

    static float petHappiness() {
        long now = System.currentTimeMillis();
        float fed = 1.0F - Math.min(1.0F, (float)(now - Config.petFed) / 4.32E7F);
        float pet = 1.0F - Math.min(1.0F, (float)(now - Config.petPetted) / 2.16E7F);
        return Math.max(0.0F, Math.min(1.0F, fed * 0.6F + pet * 0.4F));
    }

    static boolean petHungry() {
        return System.currentTimeMillis() - Config.petFed > 28800000L;
    }

    String petName() {
        int k = kindIndex(Config.petKind);
        return Config.petName.isBlank() ? (k < 0 ? "Pet" : KIND_NAMES[k]) : Config.petName;
    }

    void petIt() {
        Config.petPetted = System.currentTimeMillis();
        Config.save();
        this.heartsAt = System.currentTimeMillis();
        int k = kindIndex(Config.petKind);
        ThePhoneMod.playClick(k == 0 ? 1.6F : (k == 1 ? 0.8F : 1.3F));
    }

    void feedIt() {
        boolean wasHungry = petHungry();
        if (System.currentTimeMillis() - Config.petFed > 1200000L) {
            dev.thephonemod.games.Rewards.count("pet_meals");
        }

        Config.petFed = System.currentTimeMillis();
        Config.save();
        this.heartsAt = System.currentTimeMillis();
        this.toast(this.petName() + (wasHungry ? " gobbles it up!" : " nibbles a little"));
    }

    void drawHomePet(Gfx g, int floorY) {
        int kind = kindIndex(Config.petKind);
        if (kind >= 0) {
            int px = 2;
            long now = System.currentTimeMillis();
            long t = now % 40000L;
            boolean asleep = petAsleep() || t >= 34000L && now - Config.petPetted > 1800000L;
            boolean sitting = !asleep && t >= 24000L;
            int span = this.sw - 16 - 14 * px;
            long w = Math.min(t, 24000L);
            float f = (float)(w % 12000L) / 12000.0F;
            boolean facingRight = w < 12000L;
            float walkPos = facingRight ? f : 1.0F - f;
            if (sitting || asleep) {
                facingRight = true;
                walkPos = 0.0F;
            }

            int x = this.sx + 8 + Math.round(span * walkPos);
            String[] spr = asleep ? sleep(kind) : (sitting ? sit(kind) : walk(kind, now / 220L % 2L == 0L));
            int y = floorY - spr.length * px;
            g.fill(x + 2 * px, floorY - 1, x + 12 * px, floorY, 855638016);
            sprite(g, spr, x, y, px, !facingRight, palette(kind));
            if (asleep) {
                int zt = (int)(now / 600L % 3L);
                g.textScaled("z", x + 13 * px, y - 2 - zt * 2, 0.5F + zt * 0.1F, -855638017);
            }

            if (petHungry() && !asleep) {
                roundRect(g, x + 8 * px, y - 10, 9, 8, 3, -285212673);
                this.centeredScaled(g, "!", x + 8 * px + 5, y - 9, 0.6F, 0xFFFF6B3D);
            }

            long since = now - this.heartsAt;
            if (this.heartsAt > 0L && since < 1600L) {
                for (int i = 0; i < 3; i++) {
                    int hx = x + 2 * px + i * 8;
                    int hy = y - 4 - (int)(since / 40L) - i * 3;
                    if (hy > this.sy + 12) {
                        sprite(g, HEART, hx, hy, 1, false, palette(kind));
                    }
                }
            }

            this.hit(x, y - 4, x + 14 * px, floorY + 2, this::petIt);
        }
    }

    void drawPet(Gfx g) {
        int top = this.header(g, "Pet", true);
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = this.drawPetBody(g, top + 5 - this.scroll);
        g.endScissor();
        int content = y + this.scroll - top;
        this.scroll = Math.max(0, Math.min(this.scroll, content - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
        if (content > bottom - top) {
            int track = bottom - top;
            int bar = Math.max(12, track * track / content);
            int by = top + (track - bar) * this.scroll / Math.max(1, content - track);
            g.fill(this.sx + this.sw - 3, by, this.sx + this.sw - 1, by + bar, 1442840575);
        }
    }

    private int drawPetBody(Gfx g, int y) {
        int x = this.sx + 6;
        int w = this.sw - 12;
        int kind = kindIndex(Config.petKind);
        if (kind < 0) {
            for (String line : this.wrap("Choose a pet for your home screen", (int)((this.sw - 12) / 0.7F))) {
                this.centeredScaled(g, line, this.sx + this.sw / 2, y + 2, 0.7F, -1);
                y += 9;
            }

            y += 5;
        }

        int cw = (w - 4) / 3;

        for (int i = 0; i < KINDS.length; i++) {
            int bx = x + i * (cw + 2);
            boolean on = i == kind;
            roundRect(g, bx, y, cw, 36, 6, on ? lerpColor(0xFFFF9F43, 0xFF000000, 0.55F) : 0xFF1C1C22);
            sprite(g, sit(i), bx + (cw - 24) / 2, y + 4, 2, false, palette(i));
            this.centeredScaled(g, KIND_NAMES[i], bx + cw / 2, y + 27, 0.62F, on ? -1 : 0xFF9A9AA4);
            String k = KINDS[i];
            this.hit(bx, y, bx + cw, y + 36, () -> {
                boolean first = Config.petKind.isEmpty();
                Config.petKind = k;
                if (first) {
                    dev.thephonemod.games.Rewards.count("pets");
                    Config.petFed = Config.petPetted = System.currentTimeMillis() - 1500000L;
                }

                Config.save();
                this.toast(first ? "Say hi to your " + k + " on the home screen!" : "Your pet is a " + k + " now");
            });
        }

        y += 42;
        if (kind < 0) {
            return y;
        }

        g.textScaled("NAME", x, y, 0.6F, 0xFF5E5E68);
        y += 7;
        this.field(g, this.petNameField, x, y, w - 36, 13, KIND_NAMES[kind]);
        this.button(g, x + w - 33, y, 33, 13, "Save", 0xFFFF9F43, -1, this::savePetName);
        y += 18;
        roundRect(g, x, y, w, 54, 8, 0xFF16161C);
        boolean asleep = petAsleep();
        sprite(g, asleep ? sleep(kind) : sit(kind), this.sx + this.sw / 2 - 18, y + (asleep ? 22 : 6), 3, false, palette(kind));
        long since = System.currentTimeMillis() - this.heartsAt;
        if (this.heartsAt > 0L && since < 1600L) {
            for (int i = 0; i < 3; i++) {
                sprite(g, HEART, this.sx + this.sw / 2 - 12 + i * 9, y + 4 - (int)(since / 60L) + 10, 1, false, palette(kind));
            }
        }

        this.hit(x, y, x + w, y + 54, this::petIt);
        y += 58;
        this.fitText(g, "§l" + this.petName(), x, y, w, -1);
        y += 10;
        float happy = petHappiness();
        g.textScaled(
            asleep ? "Asleep (it's night time)" : (happy > 0.7F ? "Very happy" : (happy > 0.4F ? "Content" : (petHungry() ? "Hungry" : "Wants attention"))),
            x,
            y,
            0.62F,
            0xFF9A9AA4
        );
        y += 9;
        roundRect(g, x, y, w, 5, 2, 0xFF2A2A32);
        roundRect(g, x, y, Math.max(5, Math.round(w * happy)), 5, 2, lerpColor(0xFFFF6B3D, 0xFF34C759, happy));
        y += 9;
        g.textScaled("Fed " + agoLong(Config.petFed) + " · petted " + agoLong(Config.petPetted), x, y, 0.55F, 0xFF5E5E68);
        y += 10;
        String food = kind == 0 ? "Feed (fish)" : (kind == 1 ? "Feed (a bone)" : "Feed (berries)");
        this.button(g, x, y, (w - 2) / 2, 14, food, 0xFF2F7CF6, -1, this::feedIt);
        this.button(g, x + (w + 2) / 2, y, (w - 2) / 2, 14, "Pet", 0xFFFF4D6D, -1, this::petIt);
        y += 18;
        this.petRemoveAt = new int[]{x + w / 2, y + 6};
        this.button(g, x, y, w, 13, "Remove from home screen", 0xFF3A2328, 0xFFFF6961, () -> {
            Config.petKind = "";
            Config.save();
            this.toast("Your pet went for a long walk");
        });
        y += 17;

        for (String l : this.wrap("Tap your pet on the home screen to pet it. It naps now and then, and sleeps at night.", (int)(w / 0.55F))) {
            g.textScaled(l, x, y, 0.55F, 0xFF5E5E68);
            y += 7;
        }

        return y + 4;
    }

    private static String agoLong(long t) {
        if (t <= 0L) {
            return "never";
        }

        String a = ago(t);
        return a.equals("now") ? "just now" : a + " ago";
    }

    void savePetName() {
        Config.petName = this.petNameField.get().strip();
        Config.save();
        this.focused = null;
        this.toast("Named " + this.petName());
    }

    @Override
    boolean submitExtra(PhoneUiBase.Field f) {
        if (f == this.petNameField) {
            this.savePetName();
            return true;
        } else {
            return super.submitExtra(f);
        }
    }

    @Override
    void go(PhoneUiBase.App next) {
        if (next == PhoneUiBase.App.PET) {
            this.petNameField.set(Config.petName);
        }

        super.go(next);
    }

    public void debugPet(String kind, String name) {
        Config.petKind = kind;
        Config.petName = name;
        Config.petFed = Config.petPetted = System.currentTimeMillis();
        Config.save();
    }

    public void debugPetIt() {
        this.petIt();
    }

    public int[] debugPetRemove() {
        return this.petRemoveAt == null ? null : new int[]{this.petRemoveAt[0], this.petRemoveAt[1], this.sy + this.sh};
    }
}
