package dev.phonelink.games;

import dev.phonelink.compat.BlockArt;
import dev.phonelink.compat.BlockArt.Tex;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record CaseDesign(String name, String main, String second, Mix mix, Shape shape, String trim, boolean glow, List<Sticker> stickers) {
    public static final int W = 14;
    public static final int H = 26;
    public static final int MAX_STICKERS = 4;
    // A picture from the Pixel app is sent along with the case, so only one fits
    public static final int MAX_DRAWINGS = 1;

    public enum Shape {
        SLIM("Slim", 0),
        BLOCK("Block", 0),
        BUMPER("Bumper", 60),
        RUGGED("Rugged", 80),
        RIDGED("Ridged", 90),
        CRATE("Crate", 100),
        BRICK("Brick", 120);

        public final String title;
        public final int price;

        Shape(String title, int price) {
            this.title = title;
            this.price = price;
        }
    }

    public enum Mix {
        PLAIN("Plain"),
        FADE("Fade"),
        SPLIT("Split"),
        STRIPES("Stripes"),
        SLANT("Slant"),
        CHECKER("Checker"),
        FRAME("Frame"),
        BAND("Band"),
        CORNERS("Corners"),
        SPOTS("Spots"),
        WAVE("Wave");

        public final String title;

        Mix(String title) {
            this.title = title;
        }
    }

    // x and y are the middle of the sticker in half voxels from the top left of the back; size is 0, 1 or 2
    public record Sticker(String art, int x, int y, int size) {
        public Sticker {
            x = clamp(x, 0, 2 * W);
            y = clamp(y, 0, 2 * H);
            size = clamp(size, 0, 2);
        }

        public boolean drawing() {
            return this.art.startsWith("d:");
        }
    }

    public static final CaseDesign PLAIN = new CaseDesign("New case", "oak_planks", "dark_oak_planks", Mix.PLAIN, Shape.BLOCK, "", false, List.of());

    public CaseDesign {
        name = clean(name);
        main = material(main) ? main : "oak_planks";
        second = material(second) ? second : "dark_oak_planks";
        trim = trim.isEmpty() || BlockArt.okName(trim) ? trim : "";
        stickers = List.copyOf(stickers);
    }

    private static boolean material(String s) {
        return s != null && (s.startsWith("fx:") ? s.length() < 64 : BlockArt.okName(s));
    }

    private static String clean(String s) {
        StringBuilder b = new StringBuilder();

        for (char c : (s == null ? "" : s).toCharArray()) {
            if (c >= ' ' && c != ';' && c != '|' && c != '~' && c != 167 && b.length() < 16) {
                b.append(c);
            }
        }

        String t = b.toString().strip();
        return t.isEmpty() ? "Case" : t;
    }

    static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public CaseDesign withName(String v) {
        return new CaseDesign(v, this.main, this.second, this.mix, this.shape, this.trim, this.glow, this.stickers);
    }

    public CaseDesign withMain(String v) {
        return new CaseDesign(this.name, v, this.second, this.mix, this.shape, this.trim, this.glow, this.stickers);
    }

    public CaseDesign withSecond(String v) {
        return new CaseDesign(this.name, this.main, v, this.mix, this.shape, this.trim, this.glow, this.stickers);
    }

    public CaseDesign withMix(Mix v) {
        return new CaseDesign(this.name, this.main, this.second, v, this.shape, this.trim, this.glow, this.stickers);
    }

    public CaseDesign withShape(Shape v) {
        return new CaseDesign(this.name, this.main, this.second, this.mix, v, this.trim, this.glow, this.stickers);
    }

    public CaseDesign withTrim(String v) {
        return new CaseDesign(this.name, this.main, this.second, this.mix, this.shape, v, this.glow, this.stickers);
    }

    public CaseDesign withGlow(boolean v) {
        return new CaseDesign(this.name, this.main, this.second, this.mix, this.shape, this.trim, v, this.stickers);
    }

    public CaseDesign withStickers(List<Sticker> v) {
        return new CaseDesign(this.name, this.main, this.second, this.mix, this.shape, this.trim, this.glow, v);
    }

    public String encode() {
        StringBuilder b = new StringBuilder("1;").append(this.name).append(';').append(this.main).append(';').append(this.second).append(';').append(this.mix.name());
        b.append(';').append(this.shape.name()).append(';').append(this.trim).append(';').append(this.glow ? '1' : '0').append(';');

        for (int i = 0; i < this.stickers.size(); i++) {
            Sticker s = this.stickers.get(i);
            b.append(i == 0 ? "" : "|").append(s.art()).append('~').append(s.x()).append('~').append(s.y()).append('~').append(s.size());
        }

        return b.toString();
    }

    public static CaseDesign decode(String text) {
        try {
            String[] p = text.split(";", -1);
            if (text.length() > 2200 || p.length < 9 || !p[0].equals("1")) {
                return null;
            }

            List<Sticker> list = new ArrayList<>();
            int drawings = 0;

            for (String s : p[8].split("\\|")) {
                String[] q = s.split("~");
                if (q.length == 4 && list.size() < MAX_STICKERS && Stickers.known(q[0]) && (!q[0].startsWith("d:") || ++drawings <= MAX_DRAWINGS)) {
                    list.add(new Sticker(q[0], Integer.parseInt(q[1]), Integer.parseInt(q[2]), Integer.parseInt(q[3])));
                }
            }

            return new CaseDesign(p[1], p[2], p[3], Mix.valueOf(p[4]), Shape.valueOf(p[5]), p[6], p[7].equals("1"), list);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public boolean animated() {
        return moving(this.main) || this.mix != Mix.PLAIN && moving(this.second) || !this.trim.isEmpty() && moving(this.trim);
    }

    // "fx:id" or "fx:id,rrggbb,rrggbb,direction"
    public static String fxId(String material) {
        int c = material.indexOf(',');
        return material.substring(3, c < 0 ? material.length() : c);
    }

    public static Cosmetics.Item fx(String material) {
        Cosmetics.Item i = Cosmetics.original(fxId(material));
        if (i == null || i.slot() != Cosmetics.Slot.CASE) {
            return null;
        }

        String[] p = material.split(",");
        if (p.length >= 3 && Cosmetics.customizable(i)) {
            try {
                return new Cosmetics.Item(i.id(), i.name(), i.slot(), i.shape(), 0xFF000000 | Integer.parseInt(p[1], 16), 0xFF000000 | Integer.parseInt(p[2], 16), i.price(), i.goal());
            } catch (NumberFormatException e) {
                return i;
            }
        }

        return i;
    }

    public static int fade(String material) {
        String[] p = material.split(",");
        return p.length >= 4 && p[3].length() == 1 ? Math.floorMod(p[3].charAt(0) - '0', 3) : 0;
    }

    public static String colored(String id, int a, int b, int fade) {
        return "fx:" + id + String.format(",%06x,%06x,%d", a & 0xFFFFFF, b & 0xFFFFFF, fade);
    }

    static boolean moving(String material) {
        if (material.startsWith("fx:")) {
            Cosmetics.Item i = fx(material);
            return i != null && Cosmetics.animated(i);
        }

        return BlockArt.block(material).moving();
    }

    public int color(int x, int y, long ms) {
        return pixel(this.useSecond(x, y) ? this.second : this.main, x, y, ms);
    }

    public int trimColor(int x, int y, long ms) {
        return this.trim.isEmpty() ? Cosmetics.shade(pixel(this.mix == Mix.PLAIN ? this.main : this.second, x, y, ms), 0.82F) : pixel(this.trim, x, y, ms);
    }

    public static int pixel(String material, int x, int y, long ms) {
        if (material.startsWith("fx:")) {
            Cosmetics.Item i = fx(material);
            return i == null
                ? 0xFF4F5560
                : Cosmetics.caseColor(i, (x + 0.5F) * 6.0F / W, (y + 0.5F) * 12.0F / H, ms % 1_000_000L / 1000.0F, fade(material)) | 0xFF000000;
        }

        Tex t = BlockArt.block(material);
        return t.at(x + 1, y + 3, ms);
    }

    public static int average(String material) {
        if (material.startsWith("fx:")) {
            Cosmetics.Item i = fx(material);
            return i == null ? 0xFF4F5560 : i.color() | 0xFF000000;
        }

        return BlockArt.block(material).average();
    }

    private static final int[] BAYER = new int[]{0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

    private boolean useSecond(int x, int y) {
        return switch (this.mix) {
            case PLAIN -> false;
            case FADE -> (y + 0.5F) / H * 1.3F - 0.15F > (BAYER[(y & 3) * 4 + (x & 3)] + 0.5F) / 16.0F;
            case SPLIT -> y >= H / 2;
            case STRIPES -> Math.floorMod(y, 6) >= 3;
            case SLANT -> Math.floorMod(x + y, 8) >= 4;
            case CHECKER -> (Math.floorDiv(x + 1, 4) + Math.floorDiv(y + 1, 4) & 1) == 1;
            case FRAME -> x < 2 || x >= W - 2 || y < 2 || y >= H - 2;
            case BAND -> y >= 15 && y < 21;
            case CORNERS -> Math.min(x, W - 1 - x) + Math.min(y, H - 1 - y) < 5;
            case SPOTS -> {
                int cx = Math.floorMod(x + 1, 5);
                int cy = Math.floorMod(y + 1, 5);
                yield cx >= 1 && cx <= 2 && cy >= 1 && cy <= 2;
            }
            case WAVE -> y + Math.round(2.2F * Math.sin((x + 0.5F) * Math.PI / 5.0)) >= 14;
        };
    }

    // What older versions of PhoneLink see in place of a case they can't draw
    public String oldId() {
        return this.main.startsWith("fx:") && Cosmetics.inOldVersions(fxId(this.main))
            ? fxId(this.main)
            : this.mix == Mix.PLAIN ? "case_custom" : "case_custom_fade";
    }

    public static final class Stickers {
        public record Kind(String art, String title, int price) {
        }

        private static final Map<String, Tex> DRAWINGS = new HashMap<>();
        private static final Map<String, int[]> FACES = new HashMap<>();
        public static final List<Kind> ALL = list();

        private Stickers() {
        }

        private static List<Kind> list() {
            List<Kind> l = new ArrayList<>();
            face(l, "creeper/creeper", "Creeper", 0, 8, 8, 8, 8);
            face(l, "pig/pig_temperate", "Pig", 0, 8, 8, 8, 8);
            face(l, "cow/cow_temperate", "Cow", 0, 6, 6, 8, 8);
            face(l, "sheep/sheep", "Sheep", 15, 8, 8, 6, 6);
            face(l, "chicken/chicken_temperate", "Chicken", 15, 3, 3, 4, 6);
            face(l, "zombie/zombie", "Zombie", 20, 8, 8, 8, 8);
            face(l, "skeleton/skeleton", "Skeleton", 20, 8, 8, 8, 8);
            face(l, "spider/spider", "Spider", 20, 40, 12, 8, 8);
            face(l, "enderman/enderman", "Enderman", 25, 8, 8, 8, 8);
            face(l, "slime/slime", "Slime", 25, 6, 22, 6, 6);
            face(l, "villager/villager", "Villager", 25, 8, 8, 8, 10);
            face(l, "piglin/piglin", "Piglin", 30, 8, 8, 10, 8);
            face(l, "fox/fox", "Fox", 30, 7, 11, 8, 6);
            face(l, "bee/bee", "Bee", 30, 10, 10, 7, 7);
            face(l, "ghast/ghast", "Ghast", 30, 16, 16, 16, 16);
            face(l, "blaze/blaze", "Blaze", 30, 8, 8, 8, 8);
            face(l, "player/wide/steve", "Steve", 10, 8, 8, 8, 8);
            face(l, "player/slim/alex", "Alex", 10, 8, 8, 8, 8);
            String[] items = {
                "apple:0", "diamond:20", "emerald:20", "golden_apple:25", "totem_of_undying:40", "ender_pearl:20", "ender_eye:25", "nether_star:40",
                "heart_of_the_sea:35", "amethyst_shard:15", "echo_shard:30", "diamond_sword:25", "netherite_sword:35", "diamond_pickaxe:25", "mace:35",
                "trident:30", "bow:15", "elytra:40", "cookie:0", "cake:10", "bread:0", "melon_slice:0", "sweet_berries:10", "glow_berries:10",
                "carrot:0", "honeycomb:10", "honey_bottle:15", "milk_bucket:10", "lava_bucket:15", "axolotl_bucket:30", "tropical_fish:10",
                "pufferfish:15", "salmon:5", "bone:5", "slime_ball:10", "magma_cream:15", "blaze_powder:15", "redstone:10", "lapis_lazuli:10",
                "gold_ingot:15", "iron_ingot:5", "netherite_ingot:35", "copper_ingot:5", "experience_bottle:20", "enchanted_book:20", "book:5",
                "gunpowder:5", "painting:10", "name_tag:15", "bell:20", "lantern:10", "campfire:10", "candle:5", "clock_00:15", "compass_16:15", "spyglass:15",
                "goat_horn:20", "music_disc_cat:20", "music_disc_pigstep:30", "firework_rocket:15", "snowball:0", "egg:0", "feather:0", "turtle_egg:15",
                "nautilus_shell:20", "phantom_membrane:15", "rabbit_foot:10", "saddle:15", "wheat:0", "sugar_cane:0", "pink_petals:10", "sea_pickle:10",
                "popped_chorus_fruit:10", "wind_charge:25", "trial_key:25", "bundle:10", "shears:5", "bucket:5", "flint_and_steel:10", "arrow:5"
            };

            for (String s : items) {
                int c = s.indexOf(':');
                String id = s.substring(0, c);
                l.add(new Kind("i:" + id, title(id), Integer.parseInt(s.substring(c + 1))));
            }

            String[] flowers = {"poppy:0", "dandelion:0", "blue_orchid:5", "allium:5", "azure_bluet:5", "red_tulip:5", "pink_tulip:5", "oxeye_daisy:5",
                "cherry_sapling:5", "cornflower:5", "lily_of_the_valley:5", "wither_rose:20", "torchflower:20", "open_eyeblossom:15", "sunflower_front:10", "red_mushroom:5",
                "brown_mushroom:5", "cactus_flower:10", "amethyst_cluster:15", "torch:5", "redstone_torch:10", "soul_torch:10", "fire_0:20"};

            for (String s : flowers) {
                int c = s.indexOf(':');
                String id = s.substring(0, c);
                l.add(new Kind("b:" + id, title(id), Integer.parseInt(s.substring(c + 1))));
            }

            return List.copyOf(l);
        }

        private static void face(List<Kind> l, String path, String title, int price, int x, int y, int w, int h) {
            FACES.put(path, new int[]{x, y, w, h});
            l.add(new Kind("m:" + path, title, price));
        }

        static String title(String id) {
            String t = id.replaceAll("_(00|16|0|front)$", "").replace('_', ' ');
            return Character.toUpperCase(t.charAt(0)) + t.substring(1);
        }

        public static Kind kind(String art) {
            for (Kind k : ALL) {
                if (k.art().equals(art)) {
                    return k;
                }
            }

            return null;
        }

        static boolean known(String art) {
            return art.startsWith("d:") ? art.length() < 700 && drawing(art).found() : kind(art) != null;
        }

        public static Tex art(String art) {
            String a = art.substring(2);

            return switch (art.charAt(0)) {
                case 'i' -> BlockArt.item(a);
                case 'b' -> BlockArt.block(a);
                case 'm' -> {
                    int[] f = FACES.get(a);
                    yield f == null ? BlockArt.block("") : BlockArt.mob(a, f[0], f[1], f[2], f[3]);
                }
                default -> drawing(art);
            };
        }

        // Packs a 16 x 16 picture into text: up to 15 colours and one nibble per pixel
        public static String pack(int[] px) {
            List<Integer> colors = new ArrayList<>();
            byte[] idx = new byte[256];

            for (int step = 1; ; step *= 2) {
                colors.clear();
                boolean ok = true;

                for (int i = 0; i < 256 && ok; i++) {
                    if (px[i] >>> 24 < 128) {
                        idx[i] = 0;
                        continue;
                    }

                    int c = round(px[i] >> 16 & 0xFF, step) << 16 | round(px[i] >> 8 & 0xFF, step) << 8 | round(px[i] & 0xFF, step);
                    int at = colors.indexOf(c);
                    if (at < 0) {
                        at = colors.size();
                        colors.add(c);
                        ok = colors.size() <= 15;
                    }

                    idx[i] = (byte)(at + 1);
                }

                if (ok) {
                    break;
                }
            }

            byte[] out = new byte[1 + colors.size() * 3 + 128];
            out[0] = (byte)colors.size();

            for (int i = 0; i < colors.size(); i++) {
                out[1 + i * 3] = (byte)(colors.get(i) >> 16);
                out[2 + i * 3] = (byte)(colors.get(i) >> 8);
                out[3 + i * 3] = (byte)(int)colors.get(i);
            }

            int o = 1 + colors.size() * 3;

            for (int i = 0; i < 128; i++) {
                out[o + i] = (byte)(idx[i * 2] << 4 | idx[i * 2 + 1]);
            }

            return "d:" + Base64.getUrlEncoder().withoutPadding().encodeToString(out);
        }

        private static int round(int v, int step) {
            return Math.min(255, (v + step / 2) / step * step);
        }

        private static Tex drawing(String art) {
            Tex t = DRAWINGS.get(art);
            if (t == null) {
                if (DRAWINGS.size() > 100) {
                    DRAWINGS.clear();
                }

                int[] px = new int[256];
                boolean ok = false;

                try {
                    byte[] b = Base64.getUrlDecoder().decode(art.substring(2));
                    int n = b[0];
                    if (n >= 1 && n <= 15 && b.length == 1 + n * 3 + 128) {
                        for (int i = 0; i < 256; i++) {
                            int k = b[1 + n * 3 + i / 2] >> ((i & 1) == 0 ? 4 : 0) & 15;
                            if (k > 0 && k <= n) {
                                px[i] = 0xFF000000 | (b[k * 3 - 2] & 0xFF) << 16 | (b[k * 3 - 1] & 0xFF) << 8 | b[k * 3] & 0xFF;
                            }
                        }

                        ok = true;
                    }
                } catch (RuntimeException e) {
                    ok = false;
                }

                t = new Tex(16, 16, new int[][]{px}, 1, 0xFF808080, 1.0F, ok, Long.MAX_VALUE);
                DRAWINGS.put(art, t);
            }

            return t;
        }
    }
}
