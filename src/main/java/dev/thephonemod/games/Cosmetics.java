package dev.thephonemod.games;

import dev.thephonemod.Config;
import dev.thephonemod.net.CosmeticGrants;
import dev.thephonemod.proto.Proto;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public final class Cosmetics {
    private static final List<Item> SHOP = List.of(
        new Item("case_slate", "Slate", Slot.CASE, Shape.CASE_PLAIN, 0xFF3A3F4B, 0xFF2A2E37, 0, null),
        new Item("case_salmon", "Salmon", Slot.CASE, Shape.CASE_PLAIN, 0xFFFA8072, 0xFFC4594D, 50, null),
        new Item("case_custom", "Custom color", Slot.CASE, Shape.CASE_PLAIN, 0xFF5AA9FF, 0xFF2A4E80, 0, null),
        new Item("case_custom_fade", "Custom gradient", Slot.CASE, Shape.CASE_GRADIENT, 0xFFFF7EB6, 0xFF7B4FE0, 0, null),
        new Item("case_red", "Cherry rugged", Slot.CASE, Shape.CASE_BUMPER, 0xFFD7263D, 0xFF2A2A30, 60, null),
        new Item("case_mint", "Mint fade", Slot.CASE, Shape.CASE_GRADIENT, 0xFF8FF0CB, 0xFF1E8F6B, 60, null),
        new Item("case_sky", "Sky waves", Slot.CASE, Shape.CASE_WAVES, 0xFF5AA9FF, 0xFFE3F1FF, 60, null),
        new Item("case_lilac", "Lilac glitter", Slot.CASE, Shape.CASE_GLITTER, 0xFFB794F6, -1, 60, null),
        new Item("case_sunny", "Sunny", Slot.CASE, Shape.CASE_STRIPES, 0xFFFFD23F, 0xFFFF8C42, 120, null),
        new Item("case_candy", "Candy", Slot.CASE, Shape.CASE_STRIPES, 0xFFFF7EB6, -1, 140, null),
        new Item("case_creeper", "Creepy", Slot.CASE, Shape.CASE_DOTS, 0xFF4CAF50, 0xFF1B5E20, 160, null),
        new Item("case_ocean", "Ocean", Slot.CASE, Shape.CASE_SPLIT, 0xFF00B4D8, 0xFF023E8A, 180, null),
        new Item("case_ember", "Ember", Slot.CASE, Shape.CASE_FLAME, 0xFF2B2D42, 0xFFFF6B35, 180, null),
        new Item("case_checker", "Checkers", Slot.CASE, Shape.CASE_CHECKER, 0xFFF2F2F2, 0xFF1C1C22, 150, null),
        new Item("case_oak", "Oak", Slot.CASE, Shape.CASE_WOOD, 0xFFB07A45, 0xFF7A5030, 170, null),
        new Item("case_galaxy", "Galaxy", Slot.CASE, Shape.CASE_STARS, 0xFF141432, 0xFF7B4FE0, 220, null),
        new Item("case_prism", "Prism", Slot.CASE, Shape.CASE_PRISM, 0xFFFF4D6D, 0xFF4D96FF, 260, null),
        new Item("case_gold", "Gold", Slot.CASE, Shape.CASE_GLITTER, 0xFFFFC300, -2360, 0, "marathon_done"),
        new Item("case_neon", "Neon", Slot.CASE, Shape.CASE_STRIPES, 0xFF39FF14, 0xFF0B0B0B, 0, "sprint_60"),
        new Item("case_aurora", "Aurora", Slot.CASE, Shape.CASE_AURORA, 0xFF0B1630, 0xFF3DFFB0, 240, null),
        new Item("case_rain", "Code rain", Slot.CASE, Shape.CASE_RAIN, 0xFF050A05, 0xFF3BFF6B, 230, null),
        new Item("case_lava", "Lava lamp", Slot.CASE, Shape.CASE_LAVA, 0xFF3A0B4A, 0xFFFF7A2F, 250, null),
        new Item("case_pulse", "Redstone pulse", Slot.CASE, Shape.CASE_PULSE, 0xFF7A7A7A, 0xFFFF2A1A, 220, null),
        new Item("case_portal", "Portal swirl", Slot.CASE, Shape.CASE_PORTAL, 0xFF2A0050, 0xFFB65CFF, 280, null),
        new Item("case_scroll", "Rainbow scroll", Slot.CASE, Shape.CASE_SCROLL, -1, 0xFF000000, 260, null),
        new Item("case_snow", "Snowfall", Slot.CASE, Shape.CASE_SNOW, 0xFF27466E, -1, 200, null),
        new Item("case_glint", "Enchanted", Slot.CASE, Shape.CASE_GLINT, 0xFF5B3A8C, 0xFFE8B8FF, 300, null),
        new Item("charm_key", "Key fob", Slot.CHARM, Shape.KEY, 0xFFC9A227, 0xFF333333, 80, null),
        new Item("charm_cube", "Cube", Slot.CHARM, Shape.CUBE, 0xFF4D96FF, -1, 70, null),
        new Item("charm_heart", "Heart", Slot.CHARM, Shape.HEART, 0xFFFF4D6D, -1, 90, null),
        new Item("charm_star", "Star", Slot.CHARM, Shape.STAR, 0xFFFFD60A, -1, 110, null),
        new Item("charm_gem", "Gem", Slot.CHARM, Shape.DIAMOND, 0xFF4EE6E6, -1, 150, null),
        new Item("charm_sword", "Tiny sword", Slot.CHARM, Shape.SWORD, 0xFFB0BEC5, 0xFF6D4C41, 0, "battle_win"),
        new Item("charm_trophy", "Trophy", Slot.CHARM, Shape.STAR, 0xFFFFC300, 0xFF8D6E00, 0, "battle_wins_10"),
        new Item("charm_worldheart", "World heart", Slot.CHARM, Shape.DIAMOND, 0xFFFF3B6B, 0xFFFFD6E0, 0, "digger_heart"),
        new Item("charm_xp", "XP orb", Slot.CHARM, Shape.XP_ORB, 0xFF9CFF3A, -2470, 160, null),
        new Item("charm_lantern", "Lantern", Slot.CHARM, Shape.LANTERN, 0xFF3A3F4B, 0xFFFFB13B, 170, null),
        new Item("charm_coin", "Spinning coin", Slot.CHARM, Shape.COIN, 0xFFFFC300, 0xFFB8860B, 150, null),
        new Item("charm_rainbow", "Rainbow heart", Slot.CHARM, Shape.RAINBOW_HEART, 0xFFFF4D6D, -1, 180, null),
        new Item("top_cat", "Cat ears", Slot.TOPPER, Shape.CAT_EARS, 0xFF2B2B2B, 0xFFFF8FAB, 100, null),
        new Item("top_fox_pink", "Pink fox ears", Slot.TOPPER, Shape.FOX_EARS, 0xFFFF8FB8, 0xFFFFD6E6, 110, null),
        new Item("top_bunny", "Bunny ears", Slot.TOPPER, Shape.BUNNY_EARS, 0xFFF5F5F5, 0xFFFFB3C6, 120, null),
        new Item("top_horns", "Horns", Slot.TOPPER, Shape.HORNS, 0xFFB71C1C, 0xFF7F0000, 130, null),
        new Item("top_antenna", "Antenna", Slot.TOPPER, Shape.ANTENNA, 0xFF9E9E9E, 0xFFFF1744, 90, null),
        new Item("top_crown", "Crown", Slot.TOPPER, Shape.CROWN, 0xFFFFC300, 0xFFE53935, 0, "battle_wins_10"),
        new Item("top_halo", "Halo", Slot.TOPPER, Shape.HALO, -2659, -1, 0, "perfect_clear"),
        new Item("top_propeller", "Propeller", Slot.TOPPER, Shape.PROPELLER, 0xFFE53935, 0xFFFFD23F, 160, null),
        new Item("top_flames", "Flames", Slot.TOPPER, Shape.FLAMES, 0xFFFF6B1A, -8090, 190, null),
        new Item("top_sprout", "Sprout", Slot.TOPPER, Shape.SPROUT, 0xFF4CAF50, 0xFF2E7D32, 120, null),
        new Item("top_bobbers", "Bobbers", Slot.TOPPER, Shape.BOBBERS, 0xFF2B2B2B, 0xFFFF6FA8, 140, null)
    );
    public static final String SIGNATURE = "signature";
    private static final int[][] SIGNATURE_COLORS = new int[][]{
        {0xFF8F5CF0, 0xFFC9B0FF},
        {0xFF7A2A2E, 0xFF4FD34F},
        {0xFF7A5A2E, 0xFF3FAF4F},
        {0xFFEDE6D6, 0xFF9C2C2A},
        {0xFFE6F2F6, 0xFFC8262E},
        {0xFFC8202A, 0xFF2FD8E8},
        {0xFFC62A2C, 0xFFF2C81E},
        {0xFF1C1C20, 0xFFF0F0F0},
        {0xFF3A1A4C, 0xFFF03CE6},
        {0xFF1E1E26, 0xFFE0262E}
    };
    public static final List<Item> ITEMS = withSignatures();
    private static int fadeOverride = -1;
    private static final String[] FIFTY = new String[]{
        "............",
        "............",
        "............",
        "............",
        "............",
        ".#...##...#.",
        ".##..##..##.",
        ".###.##.###.",
        ".##########.",
        ".#r##r##r##.",
        ".##########.",
        ".oooooooooo.",
        "............",
        "............",
        "#####.#####.",
        "#.....#...#.",
        "#.....#...#.",
        "####..#...#.",
        "....#.#...#.",
        "....#.#...#.",
        "#...#.#...#.",
        ".###..#####.",
        "............",
        "............"
    };

    private Cosmetics() {
    }

    private static List<Item> withSignatures() {
        List<Item> l = new ArrayList<>(SHOP);
        String[][] sigs = Proto.SIGNATURES;

        for (int k = 0; k < sigs.length; k++) {
            int[] c = SIGNATURE_COLORS[Math.min(k, SIGNATURE_COLORS.length - 1)];
            l.add(new Item("sig_" + sigs[k][0] + "_case", sigs[k][1], Slot.CASE, Shape.CASE_SKIN, c[0], c[1], 0, "signature"));
            l.add(new Item("sig_" + sigs[k][0] + "_head", sigs[k][1], Slot.CHARM, Shape.HEAD, c[0], c[1], 0, "signature"));
        }

        l.add(new Item("fx_space", "Deep space", Slot.CASE, Shape.CASE_SPACE, 0xFF2A1B5E, 0xFFB05CD0, 260, null));
        l.add(new Item("fx_holo", "Holo foil", Slot.CASE, Shape.CASE_HOLO, 0xFFB8C4E8, 0xFFFFFFFF, 240, null));
        l.add(new Item("fx_lights", "Northern lights", Slot.CASE, Shape.CASE_LIGHTS, 0xFF153A44, 0xFF3EE0A0, 220, null));
        l.add(new Item("fx_grid", "Neon grid", Slot.CASE, Shape.CASE_GRID, 0xFF1A0E30, 0xFFFF5CC8, 200, null));

        for (Charms.Charm p : Charms.ALL) {
            l.add(new Item(Charms.id(p), Charms.title(p), Slot.CHARM, Shape.PIXEL, Charms.tint(p) | 0xFF000000, -1, 0, null));
        }

        l.add(new Item("special_fifty_case", "50", Slot.CASE, Shape.CASE_FIFTY, 0xFF2A1250, 0xFFF5C542, 0, "signature"));
        return List.copyOf(l);
    }

    public static boolean signature(Item i) {
        return i != null && "signature".equals(i.goal());
    }

    public static int[] skin(Item i) {
        return i != null && i.id().startsWith("sig_") ? SignatureSkins.pixels(i.id().substring(4, i.id().lastIndexOf('_'))) : null;
    }

    public static boolean animated(Item i) {
        return i.shape() == Shape.HEAD || i.shape() == Shape.PIXEL
            ? false
            : i.shape().ordinal() >= Shape.CASE_AURORA.ordinal()
                || i.shape() == Shape.CASE_WAVES
                || i.shape() == Shape.CASE_GLITTER
                || i.shape() == Shape.CASE_STARS
                || i.shape() == Shape.CASE_PRISM
                || i.shape() == Shape.CASE_FLAME;
    }

    public static Item item(String id) {
        if (id == null) {
            return null;
        }

        for (Item i : ITEMS) {
            if (i.id().equals(id)) {
                return colored(i);
            }
        }

        return null;
    }

    public static boolean customizable(Item i) {
        return signature(i) || i.shape() == Shape.PIXEL ? false : i.slot() != Slot.CASE || i.id().startsWith("case_custom");
    }

    public static boolean oneColor(Item i) {
        return i.slot() == Slot.CASE && i.shape() == Shape.CASE_PLAIN;
    }

    public static boolean customFade(Item i) {
        return i.id().equals("case_custom_fade");
    }

    public static Item colored(Item i) {
        if (i != null && customizable(i)) {
            int[] c = Config.itemColors.get(i.id());
            return c == null ? i : new Item(i.id(), i.name(), i.slot(), i.shape(), c[0] | 0xFF000000, c[1] | 0xFF000000, i.price(), i.goal());
        } else {
            return i;
        }
    }

    public static Item original(String id) {
        for (Item i : ITEMS) {
            if (i.id().equals(id)) {
                return i;
            }
        }

        return null;
    }

    public static void setColors(Item i, int color, int accent) {
        if (oneColor(i)) {
            accent = mixColor(color, 0xFF000000, 0.3F);
        }

        Item o = original(i.id());
        if (o != null && (color | 0xFF000000) == o.color() && (accent | 0xFF000000) == o.accent()) {
            Config.itemColors.remove(i.id());
        } else {
            Config.itemColors.put(i.id(), new int[]{color | 0xFF000000, accent | 0xFF000000});
        }

        Config.save();
    }

    public static void resetColors(Item i) {
        Config.itemColors.remove(i.id());
        Config.save();
    }

    public static List<Item> inSlot(Slot s) {
        List<Item> l = new ArrayList<>();

        for (Item i : ITEMS) {
            if (i.slot() == s && (!signature(i) || owns(i))) {
                l.add(colored(i));
            }
        }

        return l;
    }

    public static boolean owns(Item i) {
        if (signature(i)) {
            return CosmeticGrants.has(i.id());
        } else {
            return i.goal() != null ? Rewards.done(i.goal()) : i.price() == 0 || Config.owned.contains(i.id());
        }
    }

    public static Item equipped(Slot s) {
        Item i = item(Config.equipped.get(s.name()));
        return i != null && owns(i) ? i : null;
    }

    public static Item secondCharm() {
        Item i = item(Config.equipped.get("CHARM2"));
        return i != null && i.slot() == Slot.CHARM && owns(i) ? i : null;
    }

    public static boolean isEquipped(Item i) {
        Item e = equipped(i.slot());
        if (e != null && e.id().equals(i.id())) {
            return true;
        }

        Item two = i.slot() == Slot.CHARM ? secondCharm() : null;
        return two != null && two.id().equals(i.id());
    }

    public static void equip(Item i) {
        if (i.slot() == Slot.CHARM) {
            String one = Config.equipped.get("CHARM");
            String two = Config.equipped.get("CHARM2");
            if (i.id().equals(two)) {
                Config.equipped.remove("CHARM2");
            } else if (i.id().equals(one)) {
                Config.equipped.remove("CHARM");
                if (two != null) {
                    Config.equipped.put("CHARM", two);
                    Config.equipped.remove("CHARM2");
                }
            } else if (one == null || equipped(Slot.CHARM) == null) {
                Config.equipped.put("CHARM", i.id());
            } else {
                Config.equipped.put("CHARM2", i.id());
                Rewards.atLeast("two_charms", 1);
            }
        } else if (isEquipped(i)) {
            Config.equipped.remove(i.slot().name());
        } else {
            Config.equipped.put(i.slot().name(), i.id());
        }

        Config.save();
    }

    public static boolean buy(Item i) {
        if (owns(i)) {
            return true;
        } else if (i.goal() == null && Config.coins >= i.price()) {
            Rewards.spend(i.price());
            Config.owned.add(i.id());
            Config.save();
            Rewards.onBought();
            return true;
        } else {
            return false;
        }
    }

    // New finishes start with "fx_", older versions don't know them
    static boolean inOldVersions(String id) {
        return !id.startsWith("fx_");
    }

    public static int caseColor(Item c, float u, float v, float t, int fade) {
        int was = fadeOverride;
        fadeOverride = fade;

        try {
            return caseColor(c, u, v, t);
        } finally {
            fadeOverride = was;
        }
    }

    public static int caseColor(Item c, float u, float v, float t) {
        int a = c.color();
        int b = c.accent();

        return switch (c.shape()) {
            case CASE_STRIPES -> ((int)Math.floor((u + v) / 1.5F) & 1) == 0 ? a : b;
            case CASE_DOTS -> {
                float du = u - Math.round(u / 1.5F) * 1.5F;
                float dv = v - Math.round(v / 1.5F) * 1.5F;
                yield du * du + dv * dv < 0.16F ? b : a;
            }
            case CASE_SPLIT -> v < 6.0F ? a : b;
            case CASE_BUMPER -> {
                boolean corner = (u < 1.3F || u > 4.7F) && (v < 1.6F || v > 10.4F);
                boolean grip = (u < 0.4F || u > 5.6F) && ((int)Math.floor(v * 2.0F) & 1) == 0;
                yield corner ? b : (grip ? shade(a, 0.72F) | 0xFF000000 : a);
            }
            case CASE_GRADIENT -> {
                float f;
                if (!customFade(c)) {
                    f = v / 12.0F;
                } else {
                    switch (fadeOverride >= 0 ? fadeOverride : Config.fadeDirection) {
                        case 1:
                            f = u / 6.0F;
                            break;
                        case 2:
                            f = (u / 6.0F + v / 12.0F) / 2.0F;
                            break;
                        default:
                            f = v / 12.0F;
                    }
                }

                yield mixColor(a, b, Math.max(0.0F, Math.min(1.0F, f)));
            }
            case CASE_WAVES -> {
                float w = v + 0.55F * (float)Math.sin(u * 1.7F + t * 1.5F);
                yield (w % 2.2F + 2.2F) % 2.2F < 0.55F ? b : a;
            }
            case CASE_GLITTER -> {
                int h = hash((int)Math.floor(u * 2.0F), (int)Math.floor(v * 2.0F));
                if ((h & 7) != 0) {
                    yield (h & 8) != 0 ? a : shade(a, 0.9F) | 0xFF000000;
                } else {
                    float tw = 0.5F + 0.5F * (float)Math.sin(t * 3.0F + (h >>> 8 & 63));
                    yield mixColor(a, b, 0.35F + 0.65F * tw);
                }
            }
            case CASE_STARS -> {
                int h = hash((int)Math.floor(u * 2.0F), (int)Math.floor(v * 2.0F));
                float nebula = 0.5F + 0.5F * (float)Math.sin(u * 0.9F + v * 0.45F);
                int sky = mixColor(a, b, nebula * nebula * 0.55F);
                yield (h & 15) == 0 ? mixColor(sky, -1, 0.6F + 0.4F * (float)Math.sin(t * 2.0F + (h >>> 8 & 63))) : sky;
            }
            case CASE_WOOD -> {
                float g = (float)Math.sin(u * 2.4F + Math.sin(v * 0.7F) * 1.8F);
                yield mixColor(a, b, 0.5F + 0.5F * g * g * g);
            }
            case CASE_PRISM -> hue((v / 12.0F + u / 30.0F + t * 0.05F) % 1.0F);
            case CASE_FLAME -> {
                float top = 12.0F - (3.4F + 1.2F * (float)Math.sin(u * 2.3F + t * 4.0F) + 0.6F * (float)Math.sin(u * 5.1F - t * 6.0F));
                yield v < top ? a : (v < top + 1.1F ? b : mixColor(b, -8090, Math.min(1.0F, (v - top - 1.1F) / 2.5F)));
            }
            case CASE_CHECKER -> ((int)Math.floor(u / 1.5F) + (int)Math.floor(v / 1.5F) & 1) == 0 ? a : b;
            default -> a;
            case CASE_AURORA -> {
                float w1 = (float)Math.sin(u * 0.9F + t * 0.7F + Math.sin(v * 0.35F + t * 0.4F) * 1.6F);
                float band = Math.max(0.0F, 1.0F - Math.abs(v - 4.5F - 1.8F * w1) / 2.2F);
                int glow = mixColor(b, 0xFFB86BFF, 0.5F + 0.5F * (float)Math.sin(u * 0.5F + t * 0.3F));
                yield mixColor(a, glow, band * band * 0.9F);
            }
            case CASE_RAIN -> {
                int col = (int)Math.floor(u * 2.0F);
                int h = hash(col, 7);
                float speed = 2.5F + (h & 7) * 0.45F;
                float head = (t * speed + (h >>> 4 & 31)) % 18.0F - 3.0F;
                float d = head - v;
                if (!(d < 0.0F) && !(d > 6.0F)) {
                    int cell = hash(col, (int)Math.floor(v * 2.0F) + (int)(t * 3.0F));
                    float bright = d < 0.5F ? 1.0F : (1.0F - d / 6.0F) * ((cell & 3) == 0 ? 0.45F : 0.8F);
                    yield d < 0.5F ? mixColor(b, -1, 0.6F) : mixColor(a, b, bright);
                } else {
                    yield a;
                }
            }
            case CASE_LAVA -> {
                float f = 0.0F;

                for (int k = 0; k < 3; k++) {
                    float bx = 3.0F + 1.8F * (float)Math.sin(t * 0.37F + k * 2.1F);
                    float by = 6.0F + 5.0F * (float)Math.sin(t * (0.23F + k * 0.07F) + k * 1.7F);
                    float dx = u - bx;
                    float dy = (v - by) * 0.8F;
                    f += 2.2F / (dx * dx + dy * dy + 0.3F);
                }

                yield f > 1.0F ? mixColor(b, 0xFFFFD36B, Math.min(1.0F, (f - 1.0F) * 0.25F)) : mixColor(a, b, Math.max(0.0F, f - 0.6F) * 0.6F);
            }
            case CASE_PULSE -> {
                float path = (float)Math.sin(v * 0.8F) * 1.8F + 3.0F;
                boolean wire = Math.abs(u - path) < 0.45F;
                if (!wire) {
                    yield ((int)Math.floor(u) + (int)Math.floor(v)) % 2 == 0 ? a : shade(a, 0.9F) | 0xFF000000;
                } else {
                    float pulse = (float)Math.max(0.0, Math.cos((v - (t * 6.0F % 16.0F - 2.0F)) * 0.9F));
                    yield mixColor(shade(b, 0.45F) | 0xFF000000, b, Math.max(0.15F, pulse * pulse));
                }
            }
            case CASE_PORTAL -> {
                float dx = u - 3.0F;
                float dy = (v - 6.0F) * 0.55F;
                float ang = (float)Math.atan2(dy, dx);
                float r = (float)Math.sqrt(dx * dx + dy * dy);
                float s = (float)Math.sin(ang * 3.0F + r * 1.7F - t * 2.2F);
                yield mixColor(a, b, Math.max(0.0F, Math.min(1.0F, 0.45F + 0.45F * s + (hash((int)(u * 2.0F), (int)(v * 2.0F)) & 15) / 60.0F)));
            }
            case CASE_SCROLL -> hue(((v - u) / 14.0F + t * 0.25F) % 1.0F + 1.0F);
            case CASE_SNOW -> {
                int col = (int)Math.floor(u * 1.5F);
                int h = hash(col, 3);
                float fall = (t * (0.8F + (h & 3) * 0.3F) + (h >>> 3 & 15)) % 14.0F - 1.0F;
                float drift = 0.3F * (float)Math.sin(t * 1.3F + col);
                float dy = v - fall;
                float dx = u - (col + 0.5F) / 1.5F - drift;
                int sky = mixColor(a, shade(a, 0.6F) | 0xFF000000, v / 12.0F);
                int h2 = hash(col, 9);
                float fall2 = (t * (0.6F + (h2 & 3) * 0.25F) + (h2 >>> 3 & 15) + 7.0F) % 14.0F - 1.0F;
                float dy2 = v - fall2;
                yield !(dx * dx + dy * dy < 0.12F) && !(dx * dx + dy2 * dy2 < 0.08F) ? (v > 11.2F ? 0xFFEAF2FF : sky) : b;
            }
            case CASE_GLINT -> {
                float sweep = ((u + v * 0.5F - t * 4.0F) % 12.0F + 12.0F) % 12.0F;
                float glow = Math.max(0.0F, 1.0F - Math.abs(sweep - 3.0F) / 1.6F) + 0.35F * Math.max(0.0F, 1.0F - Math.abs(sweep - 8.0F) / 1.2F);
                yield mixColor(a, b, Math.min(1.0F, glow * 0.85F));
            }
            case CASE_SKIN -> {
                int[] px = skin(c);
                if (px == null) {
                    yield a;
                } else {
                    int col = SignatureSkins.body(px, (int)Math.floor(u / 6.0F * 8.0F), (int)Math.floor(v));
                    float sweep = t % 5.0F * 7.0F - 6.0F;
                    float d = Math.abs(u + v * 0.5F - sweep);
                    yield d < 1.2F ? mixColor(col, -1, 0.28F * (1.0F - d / 1.2F)) : col;
                }
            }
            case CASE_SPACE, CASE_HOLO, CASE_LIGHTS, CASE_GRID -> PixelPatterns.color(c.shape(), u / 6.0F, v / 12.0F, t);
            case CASE_FIFTY -> {
                int cx = (int)Math.floor(u * 2.0F);
                int cy = (int)Math.floor(v * 2.0F);
                int col = cx >= 0 && cx < 12 && cy >= 0 && cy < 24 ? FIFTY[cy].charAt(cx) : '.';

                int base = switch (col) {
                    case 35 -> b;
                    case 111 -> shade(b, 0.72F) | 0xFF000000;
                    case 114 -> 0xFFE53950;
                    default -> mixColor(a, 0xFF120626, Math.max(0.0F, Math.min(1.0F, v / 12.0F)) * 0.6F);
                };
                float sweep = t % 4.0F * 9.0F - 6.0F;
                float d = Math.abs(u + v * 0.5F - sweep);
                yield d < 1.0F && col != 46 ? mixColor(base, -1, 0.45F * (1.0F - d)) : base;
            }
        };
    }

    private static int hash(int x, int y) {
        int h = x * 73244475 ^ y * 295559667;
        h ^= h >>> 15;
        h *= 739982445;
        return h ^ h >>> 13;
    }

    public static int mixColor(int a, int b, float t) {
        int r = Math.round((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t);
        int g = Math.round((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    public static int hue(float h) {
        return Color.HSBtoRGB(h, 0.62F, 1.0F) | 0xFF000000;
    }

    static void charmShape(List<Quad> out, Item c, float t) {
        float px = 0.0F;
        float cy = 0.0F;
        float[][] rotp = null;
        int a = c.color();
        int b = c.accent();
        switch (c.shape()) {
            case KEY:
                box(out, px - 0.05625F, cy - 0.1125F, -0.015625F, px + 0.05625F, cy, 0.015625F, a, rotp);
                box(out, px - 0.025F, cy - 0.08125F, 0.015625F, px + 0.025F, cy - 0.03125F, 0.021875F, b, rotp);
                box(out, px - 0.015625F, cy - 0.25F, -0.009375F, px + 0.015625F, cy - 0.1125F, 0.009375F, 0xFFB0B0B0, rotp);
                box(out, px + 0.015625F, cy - 0.225F, -0.009375F, px + 0.0375F, cy - 0.2F, 0.009375F, 0xFFB0B0B0, rotp);
                break;
            case CUBE:
                box(out, px - 0.05F, cy - 0.1F, -0.0375F, px + 0.05F, cy, 0.0375F, a, rotp);
                break;
            case HEART:
                box(out, px - 0.0625F, cy - 0.0625F, -0.01875F, px - 0.003125F, cy, 0.01875F, a, rotp);
                box(out, px + 0.003125F, cy - 0.0625F, -0.01875F, px + 0.0625F, cy, 0.01875F, a, rotp);
                box(out, px - 0.04375F, cy - 0.10625F, -0.01875F, px + 0.04375F, cy - 0.0625F, 0.01875F, a, rotp);
                box(out, px - 0.01875F, cy - 0.1375F, -0.01875F, px + 0.01875F, cy - 0.10625F, 0.01875F, a, rotp);
                break;
            case STAR:
                box(out, px - 0.075F, cy - 0.0875F, -0.01875F, px + 0.075F, cy - 0.05F, 0.01875F, a, rotp);
                box(out, px - 0.021875F, cy - 0.15F, -0.01875F, px + 0.021875F, cy, 0.01875F, a, rotp);
                box(out, px - 0.05625F, cy - 0.15F, -0.01875F, px - 0.021875F, cy - 0.1125F, 0.01875F, a, rotp);
                box(out, px + 0.021875F, cy - 0.15F, -0.01875F, px + 0.05625F, cy - 0.1125F, 0.01875F, a, rotp);
                break;
            case DIAMOND:
                box(out, px - 0.025F, cy - 0.03125F, -0.025F, px + 0.025F, cy, 0.025F, a, rotp);
                box(out, px - 0.05625F, cy - 0.08125F, -0.03125F, px + 0.05625F, cy - 0.03125F, 0.03125F, a, rotp);
                box(out, px - 0.03125F, cy - 0.125F, -0.025F, px + 0.03125F, cy - 0.08125F, 0.025F, a, rotp);
                box(out, px - 0.0125F, cy - 0.15625F, -0.0125F, px + 0.0125F, cy - 0.125F, 0.0125F, a, rotp);
                break;
            case SWORD:
                box(out, px - 0.015625F, cy - 0.075F, -0.0125F, px + 0.015625F, cy, 0.0125F, b, rotp);
                box(out, px - 0.05625F, cy - 0.1F, -0.015625F, px + 0.05625F, cy - 0.075F, 0.015625F, b, rotp);
                box(out, px - 0.01875F, cy - 0.275F, -0.0075F, px + 0.01875F, cy - 0.1F, 0.0075F, a, rotp);
            case CAT_EARS:
            case FOX_EARS:
            case BUNNY_EARS:
            case CROWN:
            case HORNS:
            case ANTENNA:
            case HALO:
            case CASE_AURORA:
            case CASE_RAIN:
            case CASE_LAVA:
            case CASE_PULSE:
            case CASE_PORTAL:
            case CASE_SCROLL:
            case CASE_SNOW:
            case CASE_GLINT:
            case PROPELLER:
            case FLAMES:
            case SPROUT:
            case BOBBERS:
            case CASE_SKIN:
            default:
                break;
            case XP_ORB: {
                float pulse = 0.5F + 0.5F * (float)Math.sin(t * 5.0F);
                int col = mixColor(a, b, pulse);
                float r2 = (0.75F + 0.15F * pulse) * 0.0625F;
                box(out, px - r2, cy - 0.0625F - r2, -r2, px + r2, cy - 0.0625F + r2, r2, col, rotp);
                box(out, px - 0.01875F, cy - 0.0625F - 0.01875F, r2, px + 0.01875F, cy - 0.0625F + 0.01875F, r2 + 0.003125F, -1, rotp);
                break;
            }
            case LANTERN:
                float flick = 0.75F + 0.25F * (float)Math.sin(t * 13.0F) * (float)Math.sin(t * 7.3F);
                box(out, px - 0.0375F, cy - 0.025F, -0.0375F, px + 0.0375F, cy, 0.0375F, a, rotp);
                box(out, px - 0.046875F, cy - 0.1375F, -0.046875F, px + 0.046875F, cy - 0.025F, 0.046875F, mixColor(0xFF552200, b, flick), rotp);
                box(out, px - 0.053125F, cy - 0.15625F, -0.053125F, px + 0.053125F, cy - 0.1375F, 0.053125F, a, rotp);
                break;
            case COIN:
                float w = Math.max(0.12F, Math.abs((float)Math.cos(t * 3.0F))) * 1.0F * 0.0625F;
                box(out, px - w, cy - 0.125F, -0.009375F, px + w, cy, 0.009375F, a, rotp);
                box(out, px - w * 0.5F, cy - 0.09375F, 0.009375F, px + w * 0.5F, cy - 0.03125F, 0.0125F, b, rotp);
                break;
            case RAINBOW_HEART: {
                int col = hue(t * 0.3F % 1.0F);
                box(out, px - 0.0625F, cy - 0.0625F, -0.01875F, px - 0.003125F, cy, 0.01875F, col, rotp);
                box(out, px + 0.003125F, cy - 0.0625F, -0.01875F, px + 0.0625F, cy, 0.01875F, col, rotp);
                box(out, px - 0.04375F, cy - 0.10625F, -0.01875F, px + 0.04375F, cy - 0.0625F, 0.01875F, col, rotp);
                box(out, px - 0.01875F, cy - 0.1375F, -0.01875F, px + 0.01875F, cy - 0.10625F, 0.01875F, col, rotp);
                break;
            }
            case HEAD:
                head(out, skin(c), px - 0.05625F, cy - 0.1125F, -0.05625F, 0.1125F, a, rotp);
        }
    }

    static void topperShape(List<Quad> out, Item c, float top, float t) {
        float z0 = -0.025F;
        float z1 = 0.025F;
        int a = c.color();
        int b = c.accent();
        switch (c.shape()) {
            case CAT_EARS:
                for (int s = -1; s <= 1; s += 2) {
                    float x = s * 1.9F * 0.0625F;
                    box(out, x - 0.0625F, top, z0, x + 0.0625F, top + 0.05F, z1, a, null);
                    box(out, x - 0.0375F, top + 0.05F, z0, x + 0.0375F, top + 0.09375F, z1, a, null);
                    box(out, x - 0.015625F, top + 0.09375F, z0, x + 0.015625F, top + 0.11875F, z1, a, null);
                    box(out, x - 0.028125F, top + 0.0125F, z1, x + 0.028125F, top + 0.06875F, z1 + 0.003125F, b, null);
                }
                break;
            case FOX_EARS:
                for (int s = -1; s <= 1; s += 2) {
                    float x = s * 1.8F * 0.0625F;
                    box(out, x - 0.075F, top, z0, x + 0.075F, top + 0.05625F, z1, a, null);
                    box(out, x - 0.059375F + s * 0.1F * 0.0625F, top + 0.05625F, z0, x + 0.059375F + s * 0.1F * 0.0625F, top + 0.1125F, z1, a, null);
                    box(out, x - 0.040625F + s * 0.25F * 0.0625F, top + 0.1125F, z0, x + 0.040625F + s * 0.25F * 0.0625F, top + 0.1625F, z1, a, null);
                    box(out, x - 0.021875F + s * 0.4F * 0.0625F, top + 0.1625F, z0, x + 0.021875F + s * 0.4F * 0.0625F, top + 0.2F, z1, a, null);
                    box(out, x - 0.009375F + s * 0.5F * 0.0625F, top + 0.2F, z0, x + 0.009375F + s * 0.5F * 0.0625F, top + 0.225F, z1, a, null);
                    box(
                        out,
                        x - 0.028125F + s * 0.1F * 0.0625F,
                        top + 0.01875F,
                        z1,
                        x + 0.028125F + s * 0.1F * 0.0625F,
                        top + 0.10625F,
                        z1 + 0.003125F,
                        b,
                        null
                    );
                    box(out, x - 0.015625F + s * 0.25F * 0.0625F, top + 0.10625F, z1, x + 0.015625F + s * 0.25F * 0.0625F, top + 0.15F, z1 + 0.003125F, b, null);
                }
                break;
            case BUNNY_EARS:
                for (int s = -1; s <= 1; s += 2) {
                    float x = s * 1.5F * 0.0625F;
                    box(out, x - 0.0375F, top, z0, x + 0.0375F, top + 0.2625F, z1, a, null);
                    box(out, x - 0.01875F, top + 0.03125F, z1, x + 0.01875F, top + 0.23125F, z1 + 0.003125F, b, null);
                }
                break;
            case CROWN:
                box(out, -0.15F, top, z0, 0.15F, top + 0.05625F, z1, a, null);

                for (int i = -1; i <= 1; i++) {
                    float x = i * 1.9F * 0.0625F;
                    box(out, x - 0.028125F, top + 0.05625F, z0, x + 0.028125F, top + 0.125F, z1, a, null);
                    box(out, x - 0.015625F, top + 0.01875F, z1, x + 0.015625F, top + 0.04375F, z1 + 0.00375F, b, null);
                }
                break;
            case HORNS:
                for (int s = -1; s <= 1; s += 2) {
                    float x = s * 2.2F * 0.0625F;
                    box(out, x - 0.0375F, top, z0, x + 0.0375F, top + 0.05625F, z1, a, null);
                    box(out, x - 0.025F + s * 0.3F * 0.0625F, top + 0.05625F, z0, x + 0.025F + s * 0.3F * 0.0625F, top + 0.10625F, z1, a, null);
                    box(out, x - 0.0125F + s * 0.6F * 0.0625F, top + 0.10625F, z0, x + 0.0125F + s * 0.6F * 0.0625F, top + 0.14375F, z1, b, null);
                }
                break;
            case ANTENNA:
                box(out, 0.1F, top, -0.009375F, 0.11875F, top + 0.21875F, 0.009375F, a, null);
                box(out, 0.0875F, top + 0.21875F, -0.021875F, 0.13125F, top + 0.2625F, 0.021875F, b, null);
                break;
            case HALO:
                float y = top + 0.1F;
                float h = 0.021875F;
                box(out, -0.1375F, y, -0.0625F, 0.1375F, y + h, -0.0375F, a, null);
                box(out, -0.1375F, y, 0.0375F, 0.1375F, y + h, 0.0625F, a, null);
                box(out, -0.1625F, y, -0.0375F, -0.1375F, y + h, 0.0375F, a, null);
                box(out, 0.1375F, y, -0.0375F, 0.1625F, y + h, 0.0375F, a, null);
            case CASE_AURORA:
            case CASE_RAIN:
            case CASE_LAVA:
            case CASE_PULSE:
            case CASE_PORTAL:
            case CASE_SCROLL:
            case CASE_SNOW:
            case CASE_GLINT:
            case XP_ORB:
            case LANTERN:
            case COIN:
            case RAINBOW_HEART:
            default:
                break;
            case PROPELLER:
                box(out, -0.125F, top, z0, 0.125F, top + 0.05625F, z1, a, null);
                box(out, -0.009375F, top + 0.05625F, -0.009375F, 0.009375F, top + 0.1125F, 0.009375F, 0xFF555555, null);
                float w = 2.6F * (float)Math.cos(t * 14.0F) * 0.0625F;
                float d = 2.6F * (float)Math.sin(t * 14.0F) * 0.0625F;
                box(out, -Math.abs(w) - 0.00625F, top + 0.1125F, -Math.abs(d) - 0.00625F, Math.abs(w) + 0.00625F, top + 0.125F, Math.abs(d) + 0.00625F, b, null);
                break;
            case FLAMES:
                for (int i = -2; i <= 2; i++) {
                    float x = i * 1.0F * 0.0625F;
                    float hgt = (1.4F + 0.9F * (float)Math.abs(Math.sin(t * 7.0F + i * 1.7F))) * 0.0625F;
                    box(out, x - 0.028125F, top, -0.01875F, x + 0.028125F, top + hgt, 0.01875F, a, null);
                    box(out, x - 0.015625F, top, 0.01875F, x + 0.015625F, top + hgt * 0.6F, 0.021875F, b, null);
                }
                break;
            case SPROUT:
                float sway = 0.35F * (float)Math.sin(t * 2.2F) * 0.0625F;
                box(out, -0.009375F, top, -0.009375F, 0.009375F, top + 0.1F, 0.009375F, b, null);
                box(out, -0.08125F + sway, top + 0.0875F, -0.0125F, -0.00625F + sway, top + 0.13125F, 0.0125F, a, null);
                box(out, 0.00625F + sway, top + 0.10625F, -0.0125F, 0.08125F + sway, top + 0.15F, 0.0125F, a, null);
                break;
            case BOBBERS:
                for (int s = -1; s <= 1; s += 2) {
                    float bob = 0.4F * (float)Math.sin(t * 4.0F + s) * 0.0625F;
                    float x = s * 1.6F * 0.0625F + s * bob * 0.5F;
                    box(out, x - 0.00625F, top, -0.00625F, x + 0.00625F, top + 0.15F + bob, 0.00625F, a, null);
                    box(out, x - 0.03125F, top + 0.15F + bob, -0.025F, x + 0.03125F, top + 0.2F + bob, 0.025F, b, null);
                }
        }
    }

    private static void head(List<Quad> out, int[] px, float x0, float y0, float z0, float size, int fallback, float[][] r) {
        float x1 = x0 + size;
        float y1 = y0 + size;
        float z1 = z0 + size;
        if (px == null) {
            box(out, x0, y0, z0, x1, y1, z1, fallback, r);
        } else {
            headFace(out, r, px, 0, new float[]{x0, y1, z1}, new float[]{size, 0.0F, 0.0F}, new float[]{0.0F, -size, 0.0F}, 1.0F, 0.0F, 0.0F, 1.0F);
            headFace(out, r, px, 3, new float[]{x1, y1, z0}, new float[]{-size, 0.0F, 0.0F}, new float[]{0.0F, -size, 0.0F}, 0.75F, 0.0F, 0.0F, -1.0F);
            headFace(out, r, px, 1, new float[]{x0, y1, z0}, new float[]{0.0F, 0.0F, size}, new float[]{0.0F, -size, 0.0F}, 0.82F, -1.0F, 0.0F, 0.0F);
            headFace(out, r, px, 2, new float[]{x1, y1, z1}, new float[]{0.0F, 0.0F, -size}, new float[]{0.0F, -size, 0.0F}, 0.82F, 1.0F, 0.0F, 0.0F);
            headFace(out, r, px, 4, new float[]{x0, y1, z0}, new float[]{size, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, size}, 0.95F, 0.0F, 1.0F, 0.0F);
            headFace(out, r, px, 5, new float[]{x0, y0, z1}, new float[]{size, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, -size}, 0.7F, 0.0F, -1.0F, 0.0F);
        }
    }

    private static void headFace(
        List<Quad> out, float[][] r, int[] px, int face, float[] o, float[] uAxis, float[] vAxis, float shadeBy, float nx, float ny, float nz
    ) {
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                float u0 = x / 8.0F;
                float u1 = (x + 1) / 8.0F;
                float v0 = y / 8.0F;
                float v1 = (y + 1) / 8.0F;
                float[] tl = corner(o, uAxis, vAxis, u0, v0);
                float[] tr = corner(o, uAxis, vAxis, u1, v0);
                float[] bl = corner(o, uAxis, vAxis, u0, v1);
                float[] br = corner(o, uAxis, vAxis, u1, v1);
                int col = shade(SignatureSkins.head(px, face, x, y), shadeBy) | 0xFF000000;
                face(out, r, col, nx, ny, nz, bl[0], bl[1], bl[2], br[0], br[1], br[2], tr[0], tr[1], tr[2], tl[0], tl[1], tl[2]);
            }
        }
    }

    private static float[] corner(float[] o, float[] u, float[] v, float fu, float fv) {
        return new float[]{o[0] + u[0] * fu + v[0] * fv, o[1] + u[1] * fu + v[1] * fv, o[2] + u[2] * fu + v[2] * fv};
    }

    private static float[][] rot(float[] pivot, float angle) {
        return new float[][]{pivot, {(float)Math.cos(angle), (float)Math.sin(angle)}};
    }

    static void box(List<Quad> out, float x0, float y0, float z0, float x1, float y1, float z1, int argb, float[][] r) {
        int side = shade(argb, 0.82F);
        int bottom = shade(argb, 0.7F);
        face(out, r, argb, 0.0F, 0.0F, 1.0F, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        face(out, r, shade(argb, 0.75F), 0.0F, 0.0F, -1.0F, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        face(out, r, side, -1.0F, 0.0F, 0.0F, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(out, r, side, 1.0F, 0.0F, 0.0F, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        face(out, r, shade(argb, 0.95F), 0.0F, 1.0F, 0.0F, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        face(out, r, bottom, 0.0F, -1.0F, 0.0F, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
    }

    static void face(List<Quad> out, float[][] r, int argb, float nx, float ny, float nz, float... v) {
        if (r != null) {
            float cx = r[0][0];
            float cy = r[0][1];
            float c = r[1][0];
            float s = r[1][1];

            for (int i = 0; i < 12; i += 3) {
                float x = v[i] - cx;
                float y = v[i + 1] - cy;
                v[i] = cx + x * c - y * s;
                v[i + 1] = cy + x * s + y * c;
            }

            float nnx = nx * c - ny * s;
            float nny = nx * s + ny * c;
            nx = nnx;
            ny = nny;
        }

        out.add(new Quad(v, nx, ny, nz, argb));
    }

    public static int shade(int argb, float f) {
        int r = (int)((argb >> 16 & 0xFF) * f);
        int g = (int)((argb >> 8 & 0xFF) * f);
        int b = (int)((argb & 0xFF) * f);
        return argb & 0xFF000000 | r << 16 | g << 8 | b;
    }

    public record Item(String id, String name, Slot slot, Shape shape, int color, int accent, int price, String goal) {
    }

    public record Quad(float[] xyz, float nx, float ny, float nz, int argb) {
    }

    public enum Shape {
        NONE,
        CASE_PLAIN,
        CASE_STRIPES,
        CASE_DOTS,
        CASE_SPLIT,
        CASE_BUMPER,
        CASE_GRADIENT,
        CASE_WAVES,
        CASE_GLITTER,
        CASE_STARS,
        CASE_WOOD,
        CASE_PRISM,
        CASE_FLAME,
        CASE_CHECKER,
        KEY,
        CUBE,
        HEART,
        STAR,
        DIAMOND,
        SWORD,
        CAT_EARS,
        FOX_EARS,
        BUNNY_EARS,
        CROWN,
        HORNS,
        ANTENNA,
        HALO,
        CASE_AURORA,
        CASE_RAIN,
        CASE_LAVA,
        CASE_PULSE,
        CASE_PORTAL,
        CASE_SCROLL,
        CASE_SNOW,
        CASE_GLINT,
        XP_ORB,
        LANTERN,
        COIN,
        RAINBOW_HEART,
        PROPELLER,
        FLAMES,
        SPROUT,
        BOBBERS,
        CASE_SKIN,
        HEAD,
        CASE_FIFTY,
        CASE_SPACE,
        CASE_HOLO,
        CASE_LIGHTS,
        CASE_GRID,
        PIXEL;
    }

    public enum Slot {
        CASE("Cases"),
        CHARM("Charms"),
        TOPPER("Toppers");

        public final String title;

        Slot(String title) {
            this.title = title;
        }
    }
}
