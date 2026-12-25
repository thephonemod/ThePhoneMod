package dev.thephonemod.games;

import dev.thephonemod.Config;
import dev.thephonemod.games.CaseDesign.Mix;
import dev.thephonemod.games.CaseDesign.Shape;
import dev.thephonemod.games.CaseDesign.Sticker;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class Cases {
    public static final int MAX_SAVED = 24;

    public record Material(String id, String title, int price) {
    }

    public record Group(String title, List<Material> items) {
    }

    public static final List<Group> BLOCKS = List.of(
        group("Wood", "oak_planks spruce_planks birch_planks jungle_planks acacia_planks dark_oak_planks cherry_planks mangrove_planks bamboo_planks pale_oak_planks crimson_planks warped_planks bamboo_mosaic oak_log birch_log cherry_log stripped_oak_log bookshelf:20 barrel_side crafting_table_side crafting_table_front:10 composter_side bee_nest_front:20 beehive_front_honey:25"),
        group("Stone", "stone cobblestone mossy_cobblestone stone_bricks mossy_stone_bricks chiseled_stone_bricks smooth_stone andesite diorite granite polished_granite calcite tuff_bricks deepslate_bricks deepslate_tiles polished_deepslate bricks mud_bricks sandstone cut_sandstone cut_red_sandstone prismarine_bricks:15 dark_prismarine:15 quartz_bricks:15 purpur_block:15 end_stone_bricks:15 bone_block_side obsidian:30 crying_obsidian:40 bedrock:60"),
        group("Metal and gems", "copper_block:10 cut_copper:10 weathered_copper:10 oxidized_copper:15 oxidized_cut_copper:15 copper_grate:20 iron_block:40 gold_block:80 diamond_block:150 emerald_block:120 netherite_block:200 lapis_block:50 redstone_block:50 amethyst_block:40 coal_block:20 raw_gold_block:50 raw_iron_block:20 raw_copper_block:15 ancient_debris_side:60 diamond_ore:40 emerald_ore:40 gold_ore:25 redstone_ore:25 deepslate_diamond_ore:50"),
        group("Colour", "white_concrete light_gray_concrete gray_concrete black_concrete red_concrete orange_concrete yellow_concrete lime_concrete green_concrete cyan_concrete light_blue_concrete blue_concrete purple_concrete magenta_concrete pink_concrete brown_concrete white_wool black_wool red_wool orange_wool yellow_wool lime_wool light_blue_wool blue_wool purple_wool pink_wool terracotta"),
        group("Patterned", "white_glazed_terracotta:15 light_gray_glazed_terracotta:15 gray_glazed_terracotta:15 black_glazed_terracotta:15 red_glazed_terracotta:15 orange_glazed_terracotta:15 yellow_glazed_terracotta:15 lime_glazed_terracotta:15 green_glazed_terracotta:15 cyan_glazed_terracotta:15 light_blue_glazed_terracotta:15 blue_glazed_terracotta:15 purple_glazed_terracotta:15 magenta_glazed_terracotta:15 pink_glazed_terracotta:15 brown_glazed_terracotta:15"),
        group("Nature", "dirt grass_block_side grass_block_top moss_block podzol_top mycelium_top snow ice:10 blue_ice:20 packed_ice:10 sand red_sand clay oak_leaves cherry_leaves:15 azalea_leaves:10 flowering_azalea_leaves:20 birch_leaves melon_side pumpkin_side cactus_side hay_block_side honeycomb_block:15 honey_block_side:15 slime_block:15 red_mushroom_block brown_mushroom_block mushroom_stem sponge:15 tube_coral_block:10 brain_coral_block:10 bubble_coral_block:10 fire_coral_block:10 horn_coral_block:10"),
        group("Nether and End", "netherrack nether_bricks red_nether_bricks soul_sand soul_soil basalt_side blackstone gilded_blackstone:30 polished_blackstone_bricks nether_wart_block warped_wart_block crimson_nylium warped_nylium end_stone sculk:40 respawn_anchor_side4:40"),
        group("Lit and moving", "glowstone:20 sea_lantern:40 shroomlight:20 redstone_lamp_on:25 jack_o_lantern:25 ochre_froglight_side:25 verdant_froglight_side:25 pearlescent_froglight_side:25 prismarine:40 magma:50 lava_still:120 water_still:60 nether_portal:150 warped_stem:40 crimson_stem:40 creaking_heart_awake:60 copper_bulb_lit:20 beacon:80"),
        group("Clear", "glass:10 tinted_glass:20 white_stained_glass:15 black_stained_glass:15 red_stained_glass:15 orange_stained_glass:15 yellow_stained_glass:15 lime_stained_glass:15 cyan_stained_glass:15 light_blue_stained_glass:15 blue_stained_glass:15 purple_stained_glass:15 pink_stained_glass:15"),
        group("Fun", "tnt_side:30 furnace_front_on:20 loom_front:10 note_block:10 jukebox_side:15 observer_front:20 dispenser_front:15 piston_top:15 target_side:15 command_block_front:200 lodestone_side:20 dried_kelp_side:10 cake_side:15 scaffolding_side:10 enchanting_table_side:30 spawner:60 chiseled_bookshelf_occupied:20")
    );

    public static final List<Material> FINISHES = List.of(
        new Material("netherite_block", "Netherite", 0),
        new Material("iron_block", "Iron", 0),
        new Material("black_concrete", "Midnight", 0),
        new Material("white_concrete", "Snow", 0),
        new Material("copper_block", "Copper", 40),
        new Material("oxidized_copper", "Oxidised", 60),
        new Material("pink_concrete", "Pink", 30),
        new Material("light_blue_concrete", "Sky", 30),
        new Material("lime_concrete", "Lime", 30),
        new Material("purple_concrete", "Purple", 30),
        new Material("quartz_block_top", "Quartz", 60),
        new Material("obsidian", "Obsidian", 80),
        new Material("amethyst_block", "Amethyst", 90),
        new Material("lapis_block", "Lapis", 100),
        new Material("redstone_block", "Redstone", 100),
        new Material("gold_block", "Gold", 200),
        new Material("emerald_block", "Emerald", 250),
        new Material("diamond_block", "Diamond", 300)
    );

    public static final List<CaseDesign> READY = List.of(
        make("Grass block", "dirt", "grass_block_top", Mix.PLAIN, Shape.BLOCK, "grass_block_top", false, "m:pig/pig_temperate~14~28~1"),
        make("Creeper", "lime_concrete", "green_concrete", Mix.SPOTS, Shape.BLOCK, "green_concrete", false, "m:creeper/creeper~14~32~2"),
        make("Cherry grove", "pink_concrete", "white_concrete", Mix.FADE, Shape.SLIM, "cherry_planks", false, "b:cherry_sapling~14~30~1"),
        make("Bookworm", "bookshelf", "oak_planks", Mix.PLAIN, Shape.CRATE, "dark_oak_planks", false, "i:enchanted_book~14~32~1"),
        make("Miner", "stone", "deepslate_diamond_ore", Mix.SPLIT, Shape.RUGGED, "cobbled_deepslate", false, "i:diamond_pickaxe~14~28~2"),
        make("Honey", "honeycomb_block", "honey_block_side", Mix.WAVE, Shape.BLOCK, "oak_planks", false, "m:bee/bee~16~22~1"),
        make("Deep ocean", "dark_prismarine", "prismarine", Mix.FADE, Shape.RIDGED, "prismarine_bricks", false, "i:heart_of_the_sea~14~30~1"),
        make("Portal", "nether_portal", "obsidian", Mix.FRAME, Shape.BLOCK, "obsidian", true, null),
        make("TNT", "red_concrete", "white_concrete", Mix.BAND, Shape.RUGGED, "gray_concrete", false, "i:gunpowder~14~18~1"),
        make("Bee stripes", "yellow_concrete", "black_concrete", Mix.STRIPES, Shape.RIDGED, "black_concrete", false, null),
        make("Lava core", "blackstone", "lava_still", Mix.SPOTS, Shape.BRICK, "polished_blackstone_bricks", true, null),
        make("Clear", "glass", "white_concrete", Mix.PLAIN, Shape.SLIM, "white_concrete", false, null),
        make("Royal", "purple_concrete", "gold_block", Mix.CORNERS, Shape.CRATE, "gold_block", false, "i:totem_of_undying~14~30~1"),
        make("Ender", "end_stone_bricks", "purpur_block", Mix.CHECKER, Shape.BLOCK, "purpur_block", false, "i:ender_eye~14~30~1")
    );

    private static List<CaseDesign> saved;
    private static String savedFrom;
    private static volatile CaseDesign trying;
    private static volatile long tryingAt;

    private Cases() {
    }

    private static CaseDesign make(String name, String main, String second, Mix mix, Shape shape, String trim, boolean glow, String sticker) {
        List<Sticker> s = new ArrayList<>();
        if (sticker != null) {
            String[] q = sticker.split("~");
            s.add(new Sticker(q[0], Integer.parseInt(q[1]), Integer.parseInt(q[2]), Integer.parseInt(q[3])));
        }

        return new CaseDesign(name, main, second, mix, shape, trim, glow, s);
    }

    private static Group group(String title, String ids) {
        List<Material> l = new ArrayList<>();

        for (String s : ids.split(" ")) {
            int c = s.indexOf(':');
            String id = c < 0 ? s : s.substring(0, c);
            l.add(new Material(id, title(id), c < 0 ? 0 : Integer.parseInt(s.substring(c + 1))));
        }

        return new Group(title, List.copyOf(l));
    }

    public static String title(String id) {
        if (id.startsWith("fx:")) {
            Cosmetics.Item i = CaseDesign.fx(id);
            return i == null ? "Finish" : i.name();
        }

        String t = id.substring(id.indexOf(':') + 1).replaceAll("_(side\\d?|top|front|front_on|still|awake|lit)$", "").replace('_', ' ');
        return t.isEmpty() ? id : Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    private static Material material(String id) {
        for (Group g : BLOCKS) {
            for (Material m : g.items()) {
                if (m.id().equals(id)) {
                    return m;
                }
            }
        }

        return null;
    }

    private static int cost(String id) {
        if (id.isEmpty()) {
            return 0;
        }

        if (id.startsWith("fx:")) {
            Cosmetics.Item i = CaseDesign.fx(id);
            return i == null || Cosmetics.owns(i) ? 0 : i.price();
        }

        Material m = material(id);
        int price = m == null ? 10 : m.price();
        return Config.owned.contains("mat_" + id) ? 0 : price;
    }

    public static int price(String materialId) {
        return cost(materialId);
    }

    public static int price(Shape s) {
        return Config.owned.contains("shape_" + s.name()) ? 0 : s.price;
    }

    public static int stickerPrice(String art) {
        CaseDesign.Stickers.Kind k = CaseDesign.Stickers.kind(art);
        return k == null || Config.owned.contains("sticker_" + art) ? 0 : k.price();
    }

    public static int price(CaseDesign d) {
        int sum = price(d.shape());

        for (String m : parts(d)) {
            sum += cost(m);
        }

        Set<String> arts = new LinkedHashSet<>();
        d.stickers().forEach(s -> arts.add(s.art()));

        for (String a : arts) {
            sum += stickerPrice(a);
        }

        return sum;
    }

    public static Cosmetics.Item locked(CaseDesign d) {
        for (String m : parts(d)) {
            if (m.startsWith("fx:")) {
                Cosmetics.Item i = CaseDesign.fx(m);
                if (i != null && i.goal() != null && !Cosmetics.owns(i)) {
                    return i;
                }
            }
        }

        return null;
    }

    private static Set<String> parts(CaseDesign d) {
        Set<String> s = new LinkedHashSet<>();
        s.add(d.main());
        if (d.mix() != Mix.PLAIN) {
            s.add(d.second());
        }

        if (!d.trim().isEmpty()) {
            s.add(d.trim());
        }

        return s;
    }

    public static boolean pay(CaseDesign d) {
        int sum = price(d);
        if (locked(d) != null || Config.coins < sum) {
            return false;
        }

        for (String m : parts(d)) {
            if (cost(m) > 0) {
                Config.owned.add(m.startsWith("fx:") ? CaseDesign.fxId(m) : "mat_" + m);
            }
        }

        if (price(d.shape()) > 0) {
            Config.owned.add("shape_" + d.shape().name());
        }

        for (Sticker s : d.stickers()) {
            if (stickerPrice(s.art()) > 0) {
                Config.owned.add("sticker_" + s.art());
            }
        }

        if (sum > 0) {
            Rewards.spend(sum);
            Rewards.onBought();
        }

        return true;
    }

    public static List<CaseDesign> saved() {
        String now = Config.opt("cases", "");
        if (saved == null || !now.equals(savedFrom)) {
            List<CaseDesign> l = new ArrayList<>();

            for (String s : now.split("\n")) {
                CaseDesign d = s.isEmpty() ? null : CaseDesign.decode(s);
                if (d != null && l.size() < MAX_SAVED) {
                    l.add(d);
                }
            }

            saved = l;
            savedFrom = now;
        }

        return List.copyOf(saved);
    }

    private static void store(List<CaseDesign> l) {
        StringBuilder b = new StringBuilder();

        for (CaseDesign d : l) {
            b.append(b.isEmpty() ? "" : "\n").append(d.encode());
        }

        Config.put("cases", b.toString());
    }

    // at is the place of the case being changed, or -1 for a new one
    public static int save(int at, CaseDesign d) {
        List<CaseDesign> l = new ArrayList<>(saved());
        boolean on = at >= 0 && at < l.size() && l.get(at).encode().equals(Config.opt("case.on", ""));
        if (at >= 0 && at < l.size()) {
            l.set(at, d);
        } else if (l.size() < MAX_SAVED) {
            at = l.size();
            l.add(d);
        } else {
            return -1;
        }

        if (on) {
            Config.hold("case.on", d.encode());
        }

        store(l);
        return at;
    }

    public static void remove(int at) {
        List<CaseDesign> l = new ArrayList<>(saved());
        if (at >= 0 && at < l.size()) {
            CaseDesign d = l.remove(at);
            if (isWorn(d)) {
                wear(null);
            }

            store(l);
        }
    }

    public static void wear(CaseDesign d) {
        Config.equipped.remove(Cosmetics.Slot.CASE.name());
        Config.put("case.on", d == null ? "" : d.encode());
    }

    public static boolean isWorn(CaseDesign d) {
        CaseDesign w = saved(Config.opt("case.on", ""));
        return w != null && w.equals(d);
    }

    private static String lastText;
    private static CaseDesign lastCase;

    private static synchronized CaseDesign saved(String text) {
        if (!text.equals(lastText)) {
            lastCase = text.isEmpty() ? null : CaseDesign.decode(text);
            lastText = text;
        }

        return lastCase;
    }

    public static void tryOn(CaseDesign d) {
        trying = d;
        tryingAt = System.currentTimeMillis();
    }

    public static CaseDesign worn() {
        CaseDesign t = trying;
        if (t != null && System.currentTimeMillis() - tryingAt < 400L) {
            return t;
        }

        Cosmetics.Item old = Cosmetics.equipped(Cosmetics.Slot.CASE);
        if (old != null) {
            CaseDesign d = fromOld(old);
            if (!saved().contains(d)) {
                save(-1, d);
            }

            wear(d);
            return d;
        }

        CaseDesign d = saved(Config.opt("case.on", ""));
        return d != null && locked(d) == null ? d : null;
    }

    public static CaseDesign fromOld(Cosmetics.Item i) {
        String main = Cosmetics.customizable(i) ? CaseDesign.colored(i.id(), i.color(), i.accent(), Config.fadeDirection) : "fx:" + i.id();
        return new CaseDesign(i.name(), main, "dark_oak_planks", Mix.PLAIN, Shape.BLOCK, "", false, List.of());
    }

    public static String finish() {
        return Config.opt("finish", FINISHES.get(0).id());
    }

    public static boolean ownsFinish(Material m) {
        return m.price() == 0 || Config.owned.contains("finish_" + m.id());
    }
}
