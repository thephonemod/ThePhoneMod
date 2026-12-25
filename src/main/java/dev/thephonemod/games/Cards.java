package dev.thephonemod.games;

import dev.thephonemod.Config;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class Cards {
    public static final List<Card> ALL = List.of(
        new Card(
            "zombies",
            "Zombie Pack",
            Rarity.COMMON,
            Kind.UNIT,
            3,
            3,
            190,
            45,
            1.1F,
            0.6F,
            1.0F,
            0.0F,
            false,
            Targets.GROUND,
            0.0F,
            0.0F,
            "Three shamblers that hit things up close",
            "",
            a("..aaaa..", "..abba..", "..aaaa..", ".cccccc.", "a.cccc.a", "..cccc..", "..d..d..", "..d..d.."),
            p(0xFF5DA03A, 0xFF1B3A12, 0xFF2E7DA8, 0xFF3A3A6E)
        ),
        new Card(
            "archers",
            "Bone Archers",
            Rarity.COMMON,
            Kind.UNIT,
            3,
            2,
            130,
            40,
            1.0F,
            4.5F,
            1.1F,
            0.0F,
            false,
            Targets.ANY,
            0.0F,
            0.0F,
            "Two archers that shoot from afar, up into the sky too",
            "",
            a("..aaaa..", "..abba..", "..aaaa..", "...aa..c", "..aaaacc", "...aa..c", "..a..a..", "..a..a.."),
            p(0xFFE0E0D8, 0xFF303030, 0xFF8D6E43)
        ),
        new Card(
            "guardian",
            "Iron Guardian",
            Rarity.COMMON,
            Kind.UNIT,
            5,
            1,
            1500,
            120,
            1.6F,
            0.8F,
            0.7F,
            0.0F,
            false,
            Targets.GROUND,
            0.0F,
            0.0F,
            "A slow, sturdy brawler",
            "",
            a(".aaaaaa.", ".abaaba.", ".aaccaa.", "aaaaaaaa", "aaaaaaaa", ".aaaaaa.", ".aa..aa.", ".aa..aa."),
            p(0xFFD8D8D0, 0xFF8B1A1A, 0xFF9E9E92)
        ),
        new Card(
            "bees",
            "Hive Swarm",
            Rarity.COMMON,
            Kind.UNIT,
            2,
            5,
            55,
            22,
            0.7F,
            0.5F,
            1.8F,
            0.0F,
            true,
            Targets.ANY,
            0.0F,
            0.0F,
            "Five quick bees from a busy apiary",
            "beekeeping mods",
            a("........", "..bb.bb.", "...bbb..", ".aacaaca", "aacaacaa", ".aacaaca", "........", "........"),
            p(0xFFFFC928, 0xFFE3F1FF, 0xFF2B2B2B)
        ),
        new Card(
            "blaze_bolt",
            "Blaze Bolt",
            Rarity.COMMON,
            Kind.SPELL,
            4,
            0,
            0,
            330,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            false,
            Targets.ANY,
            2.2F,
            0.0F,
            "A fireball: damage in a circle (less to towers)",
            "",
            a("...aa...", "..abba..", ".abccba.", ".abccba.", "..abba..", "...aa...", "..a..a..", "...a...."),
            p(0xFFFF6B1A, 0xFFFFB13B, -2659)
        ),
        new Card(
            "courier",
            "Void Courier",
            Rarity.COMMON,
            Kind.UNIT,
            3,
            1,
            420,
            95,
            1.0F,
            0.7F,
            2.1F,
            0.0F,
            false,
            Targets.GROUND,
            0.0F,
            0.0F,
            "A fast runner from a mod full of ender pockets",
            "ender storage mods",
            a("..aaaa..", "..bccb..", "..aaaa..", "..aaaa..", "..aaaa..", "..a..a..", "..a..a..", "..a..a.."),
            p(0xFF1E1028, 0xFFB65CFF, 0xFFE0B0FF)
        ),
        new Card(
            "bloom",
            "Bloom Burst",
            Rarity.COMMON,
            Kind.SPELL,
            3,
            0,
            0,
            -420,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            false,
            Targets.ANY,
            2.6F,
            0.0F,
            "Heals your own troops in a circle",
            "flower magic mods",
            a("...a....", "..aba...", "...a.a..", "....aba.", "..c..a..", "..cc....", "...c....", "...c...."),
            p(0xFFFF8FB8, -8090, 0xFF4CAF50)
        ),
        new Card(
            "drill",
            "Quarry Drill",
            Rarity.COMMON,
            Kind.UNIT,
            4,
            1,
            900,
            170,
            1.4F,
            0.7F,
            1.0F,
            0.0F,
            false,
            Targets.BUILDINGS,
            0.0F,
            0.0F,
            "Bores straight for towers and ignores troops",
            "pipes-and-quarry mods",
            a("..aaaa..", ".aabbaa.", ".abbbba.", "..cccc..", "..cccc..", "...cc...", "...cc...", "....c..."),
            p(0xFFE0A030, 0xFF7A5030, 0xFFB0BEC5)
        ),
        new Card(
            "slimes",
            "Slime Splitters",
            Rarity.COMMON,
            Kind.UNIT,
            2,
            4,
            95,
            28,
            0.9F,
            0.5F,
            1.3F,
            0.0F,
            false,
            Targets.GROUND,
            0.0F,
            0.0F,
            "Four bouncy slimes that swarm whatever is close",
            "slime mods",
            a("........", "..aaaa..", ".abaaba.", ".aaaaaa.", ".aacaaa.", ".aaaaaa.", "..aaaa..", "........"),
            p(0xFF7FD45A, 0xFF1B3A12, 0xFF4E9A35)
        ),
        new Card(
            "spark",
            "Circuit Spark",
            Rarity.COMMON,
            Kind.SPELL,
            2,
            0,
            0,
            170,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            false,
            Targets.ANY,
            1.6F,
            0.0F,
            "A quick zap of circuit power in a small circle",
            "redstone circuitry mods",
            a("...a....", "...aa...", "..aba...", ".abbba..", "..aba...", "...aa...", "....a...", "....a..."),
            p(0xFFE53935, 0xFFFF8A80)
        ),
        new Card(
            "flower_mage",
            "Petal Mage",
            Rarity.RARE,
            Kind.UNIT,
            4,
            1,
            340,
            110,
            1.3F,
            4.5F,
            1.0F,
            1.2F,
            false,
            Targets.ANY,
            0.0F,
            0.0F,
            "Throws bursts of petals that hit a small crowd",
            "flower magic mods",
            a("..b.b...", ".bcbcb..", "..aaaa..", "..adda..", "..aaaa..", ".eeeeee.", "..eeee..", "..e..e.."),
            p(0xFFF2D0B0, 0xFFFF8FB8, -8090, 0xFF2B2B2B, 0xFF4CAF50)
        ),
        new Card(
            "forged",
            "Forged Blademaster",
            Rarity.RARE,
            Kind.UNIT,
            4,
            1,
            780,
            210,
            1.2F,
            0.8F,
            1.1F,
            0.0F,
            false,
            Targets.GROUND,
            0.0F,
            0.0F,
            "Hits very hard with a tool built part by part",
            "tool-forging mods",
            a(".....c..", "....c...", "..aac...", "..aba...", "..aaaa..", "..dddd..", "..d..d..", "..d..d.."),
            p(0xFFF2D0B0, 0xFF2B2B2B, 0xFF9AD0FF, 0xFF8D2E2E)
        ),
        new Card(
            "jetpack",
            "Jetpack Trooper",
            Rarity.RARE,
            Kind.UNIT,
            4,
            1,
            400,
            85,
            0.9F,
            4.0F,
            1.4F,
            0.0F,
            true,
            Targets.ANY,
            0.0F,
            0.0F,
            "Flies over the river and shoots",
            "jetpack mods",
            a("..aaaa..", "..abba..", "c.aaaa.c", "cddddddc", "c.dddd.c", "e.d..d.e", "f......f", "........"),
            p(0xFFF2D0B0, 0xFF2B2B2B, 0xFF607D8B, 0xFF3A6EA5, 0xFFFF6B1A, -8090)
        ),
        new Card(
            "tesla",
            "Tesla Zap",
            Rarity.RARE,
            Kind.SPELL,
            2,
            0,
            0,
            120,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            false,
            Targets.ANY,
            2.0F,
            1.0F,
            "A quick jolt that stuns for a moment",
            "industrial engineering mods",
            a("....aa..", "...aa...", "..aaaa..", "....aa..", "...aa...", "..aa....", ".aa.....", "........"),
            p(0xFF9EF0FF)
        ),
        new Card(
            "drones",
            "Crystal Drones",
            Rarity.RARE,
            Kind.UNIT,
            4,
            3,
            150,
            40,
            0.85F,
            3.0F,
            1.6F,
            0.0F,
            true,
            Targets.ANY,
            0.0F,
            0.0F,
            "Three hovering drones from a storage network",
            "networked storage mods",
            a("........", "...aa...", "..abba..", ".abccba.", "..abba..", "...aa...", "..d..d..", "........"),
            p(0xFF7B4FE0, 0xFFB388FF, -1, 0xFF4A3A70)
        ),
        new Card(
            "brewer",
            "Potion Brewer",
            Rarity.RARE,
            Kind.UNIT,
            4,
            1,
            360,
            95,
            1.6F,
            3.5F,
            0.95F,
            1.4F,
            false,
            Targets.ANY,
            0.0F,
            0.0F,
            "Lobs splash potions over a crowd",
            "alchemy mods",
            a("...bb...", "..aaaa..", "..acca..", "..aaaa..", ".dddddd.", "e.dddd..", "e.d..d..", "..d..d.."),
            p(0xFFF2D0B0, 0xFF5D4037, 0xFF2B2B2B, 0xFF6A3FA0, 0xFF66FF99)
        ),
        new Card(
            "spider",
            "Clockwork Spider",
            Rarity.RARE,
            Kind.UNIT,
            4,
            1,
            680,
            55,
            0.55F,
            0.6F,
            1.6F,
            0.0F,
            false,
            Targets.GROUND,
            0.0F,
            0.0F,
            "Scuttles in fast and bites again and again",
            "steampunk automaton mods",
            a("a......a", ".a.bb.a.", "..bccb..", "abbbbbba", "..bbbb..", ".a.bb.a.", "a......a", "........"),
            p(0xFF5A4630, 0xFFB0884C, 0xFFFF3D3D)
        ),
        new Card(
            "gliders",
            "Glider Raiders",
            Rarity.RARE,
            Kind.UNIT,
            4,
            3,
            170,
            70,
            1.1F,
            0.6F,
            1.7F,
            0.0F,
            true,
            Targets.BUILDINGS,
            0.0F,
            0.0F,
            "Three gliders that sail over everything to dive at towers",
            "hang glider mods",
            a("aaaaaaaa", ".aabbaa.", "...cc...", "...cc...", "..dddd..", "...dd...", "..d..d..", "........"),
            p(0xFFE57373, -1, 0xFF5D4037, 0xFF3A6EA5)
        ),
        new Card(
            "brass_golem",
            "Brass Clockwork",
            Rarity.EPIC,
            Kind.UNIT,
            7,
            1,
            3200,
            260,
            1.5F,
            0.8F,
            0.55F,
            0.0F,
            false,
            Targets.BUILDINGS,
            0.0F,
            0.0F,
            "A great walking machine of cogs that only wants towers",
            "brass machinery mods",
            a(".bbbbbb.", "baaaaaab", "baccacab", "baaaaaab", ".bdbbdb.", ".bbbbbb.", ".bb..bb.", ".aa..aa."),
            p(0xFFD4A24C, 0xFF8A6022, 0xFF3A2A10, 0xFFE0C080)
        ),
        new Card(
            "wisps",
            "Arcane Wisps",
            Rarity.EPIC,
            Kind.UNIT,
            3,
            4,
            70,
            30,
            0.75F,
            2.5F,
            2.0F,
            0.0F,
            true,
            Targets.ANY,
            0.0F,
            0.0F,
            "Four flickering wisps of research magic",
            "thaumaturgy mods",
            a("........", "..a..a..", ".aba.ab.", "..a..a..", "...a....", "..aba...", "...a....", "........"),
            p(0xFF9EF0FF, -1)
        ),
        new Card(
            "serpent",
            "Forest Serpent",
            Rarity.EPIC,
            Kind.UNIT,
            6,
            1,
            1900,
            150,
            1.3F,
            1.2F,
            0.85F,
            1.5F,
            false,
            Targets.GROUND,
            0.0F,
            0.0F,
            "A long snake from a twilight world; hits all around it",
            "twilight dimension mods",
            a("....aaa.", "...abaa.", "...aaa..", "..aa....", ".aa.....", ".aaa....", "..aaaa..", "....aaa."),
            p(0xFF2E7D32, -8090)
        ),
        new Card(
            "frost",
            "Blizz Frost",
            Rarity.EPIC,
            Kind.SPELL,
            4,
            0,
            0,
            90,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            false,
            Targets.ANY,
            2.8F,
            3.0F,
            "Freezes everything in a circle",
            "thermal machinery mods",
            a("...a....", ".a.a.a..", "..aaa...", "aaabaaa.", "..aaa...", ".a.a.a..", "...a....", "........"),
            p(0xFFB3E5FC, -1)
        ),
        new Card(
            "mimic",
            "Chest Mimic",
            Rarity.EPIC,
            Kind.UNIT,
            5,
            1,
            1100,
            340,
            1.8F,
            0.8F,
            0.9F,
            1.0F,
            false,
            Targets.GROUND,
            0.0F,
            0.0F,
            "Looks like loot. Isn't. Big bite, small crowd",
            "storage chest mods",
            a("........", ".aaaaaa.", ".abbbba.", ".cdcdcd.", ".dcdcdc.", ".abbbba.", ".aaaaaa.", "........"),
            p(0xFF7A5030, 0xFFB07A45, -1, 0xFF8B1A1A)
        ),
        new Card(
            "storm",
            "Storm Caller",
            Rarity.EPIC,
            Kind.SPELL,
            5,
            0,
            0,
            260,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            false,
            Targets.ANY,
            2.4F,
            2.0F,
            "Calls lightning down on a circle and stuns it",
            "weather mods",
            a(".aaaaa..", "aaaaaaa.", ".aaaaa..", "...bb...", "..bb....", "...bb...", "..b.....", "........"),
            p(0xFF78909C, -5317)
        ),
        new Card(
            "wraith",
            "Frost Wraith",
            Rarity.EPIC,
            Kind.UNIT,
            5,
            1,
            720,
            105,
            1.4F,
            2.0F,
            1.0F,
            1.2F,
            true,
            Targets.ANY,
            0.0F,
            0.0F,
            "A floating spirit of ice that chills a small crowd",
            "frozen realm mods",
            a("..aaaa..", ".abaaba.", ".aaaaaa.", "..aaaa..", ".aaaaaa.", "a.aaaa.a", "..a..a..", ".a....a."),
            p(0xFFB3E5FC, 0xFF0D47A1)
        ),
        new Card(
            "reactor",
            "Overheated Reactor",
            Rarity.LEGENDARY,
            Kind.SPELL,
            6,
            0,
            0,
            720,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            false,
            Targets.ANY,
            3.0F,
            0.5F,
            "Melts down in a huge blast (less to towers)",
            "nuclear tech mods",
            a(".aaaaaa.", "abbbbbba", "abccccba", "abcddcba", "abcddcba", "abccccba", "abbbbbba", ".aaaaaa."),
            p(0xFF607D8B, 0xFF39FF14, 0xFFB2FF59, -1)
        ),
        new Card(
            "starfall",
            "Starfall",
            Rarity.LEGENDARY,
            Kind.SPELL,
            5,
            0,
            0,
            480,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            false,
            Targets.ANY,
            3.4F,
            1.5F,
            "Stars rain down from the constellations",
            "starlight sorcery mods",
            a("a.....a.", "..b.....", ".....a..", "...bcb..", "..bcccb.", "...bcb..", ".a...b..", "......a."),
            p(-1, 0xFF9EC9FF, -8090)
        ),
        new Card(
            "dragon",
            "Elder Drake",
            Rarity.LEGENDARY,
            Kind.UNIT,
            8,
            1,
            2500,
            190,
            1.6F,
            2.8F,
            0.8F,
            1.6F,
            true,
            Targets.ANY,
            0.0F,
            0.0F,
            "A huge flying drake that breathes fire on crowds",
            "dragon mods",
            a("a......a", "aa.bb.aa", "aaabbaaa", ".abccba.", "..bbbb..", "..bddb..", "...bb...", "....b..."),
            p(0xFF4A148C, 0xFF7B1FA2, -5317, 0xFFFF6B1A)
        )
    );
    public static final List<String> STARTERS = List.of("zombies", "archers", "guardian", "bees", "blaze_bolt", "courier", "bloom", "drill");
    public static final int DECK = 8;
    public static final int PACK_PRICE = 60;
    public static final int PACK_SIZE = 3;
    public static final int MAX_LEVEL = 5;
    private static final int[] LEVEL_AT = new int[]{1, 3, 7, 15, 31};

    private Cards() {
    }

    private static String[] a(String... rows) {
        return rows;
    }

    private static int[] p(int... colors) {
        return colors;
    }

    public static Card card(String id) {
        for (Card c : ALL) {
            if (c.id().equals(id)) {
                return c;
            }
        }

        return null;
    }

    public static Map<String, Integer> copies() {
        Map<String, Integer> m = new LinkedHashMap<>();

        for (String s : STARTERS) {
            m.put(s, 1);
        }

        String v = Config.games.getOrDefault("cards.copies", "");

        for (String part : v.split(",")) {
            int c = part.indexOf(':');
            if (c > 0) {
                String id = part.substring(0, c);
                if (card(id) != null) {
                    try {
                        m.put(id, Math.max(m.getOrDefault(id, 0), Math.min(9999, Integer.parseInt(part.substring(c + 1).trim()))));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }

        return m;
    }

    private static void saveCopies(Map<String, Integer> m) {
        StringBuilder sb = new StringBuilder();
        m.forEach((k, v) -> sb.append(sb.isEmpty() ? "" : ",").append(k).append(':').append(v));
        Config.games.put("cards.copies", sb.toString());
    }

    public static boolean owns(String id) {
        return copies().getOrDefault(id, 0) > 0;
    }

    public static int level(String id) {
        return levelFor(copies().getOrDefault(id, 0));
    }

    public static int levelFor(int copies) {
        int l = 0;

        for (int i = 0; i < LEVEL_AT.length; i++) {
            if (copies >= LEVEL_AT[i]) {
                l = i + 1;
            }
        }

        return l;
    }

    public static int nextLevelAt(int copies) {
        for (int at : LEVEL_AT) {
            if (copies < at) {
                return at;
            }
        }

        return 0;
    }

    public static float scale(int level) {
        return 1.0F + 0.1F * (Math.max(1, level) - 1);
    }

    public static List<String> deck() {
        List<String> d = new ArrayList<>();

        for (String id : Config.games.getOrDefault("cards.deck", String.join(",", STARTERS)).split(",")) {
            if (card(id) != null && owns(id) && !d.contains(id) && d.size() < 8) {
                d.add(id);
            }
        }

        for (String id : copies().keySet()) {
            if (d.size() < 8 && !d.contains(id)) {
                d.add(id);
            }
        }

        return d;
    }

    public static void setDeck(List<String> d) {
        Config.games.put("cards.deck", String.join(",", d));
        Config.save();
    }

    public static void swapInto(int slot, String id) {
        List<String> d = deck();
        if (slot >= 0 && slot < d.size() && owns(id)) {
            int at = d.indexOf(id);
            if (at >= 0) {
                d.set(at, d.get(slot));
            }

            d.set(slot, id);
            setDeck(d);
        }
    }

    static Card pull(Random r) {
        int total = 0;

        for (Rarity x : Rarity.values()) {
            total += x.weight;
        }

        int roll = r.nextInt(total);
        Rarity got = Rarity.COMMON;

        for (Rarity x : Rarity.values()) {
            if (roll < x.weight) {
                got = x;
                break;
            }

            roll -= x.weight;
        }

        List<Card> pool = new ArrayList<>();

        for (Card c : ALL) {
            if (c.rarity() == got) {
                pool.add(c);
            }
        }

        return pool.get(r.nextInt(pool.size()));
    }

    public static List<Pull> openPack(Random r) {
        if (Config.coins < 60) {
            return null;
        }

        Rewards.spend(60);
        Map<String, Integer> m = copies();
        List<Pull> out = new ArrayList<>();

        for (int i = 0; i < 3; i++) {
            Card c = pull(r);
            int before = m.getOrDefault(c.id(), 0);
            int refund = 0;
            if (levelFor(before) >= 5 && before >= LEVEL_AT[LEVEL_AT.length - 1]) {
                refund = 5 + c.rarity().ordinal() * 10;
            } else {
                m.put(c.id(), before + 1);
            }

            out.add(new Pull(c, before == 0, levelFor(before), levelFor(m.getOrDefault(c.id(), 0)), refund));
            if (refund > 0) {
                Rewards.earn(refund);
            }
        }

        saveCopies(m);
        Config.setGameInt("cards.packs", Config.gameInt("cards.packs", 0) + 1);
        Config.save();
        return out;
    }

    public static int ownedCount() {
        int n = 0;

        for (int v : copies().values()) {
            if (v > 0) {
                n++;
            }
        }

        return n;
    }

    public static void debugGive(String id, int n) {
        Map<String, Integer> m = copies();
        m.put(id, m.getOrDefault(id, 0) + n);
        saveCopies(m);
    }

    public record Card(
        String id,
        String name,
        Rarity rarity,
        Kind kind,
        int cost,
        int count,
        int hp,
        int damage,
        float hitEvery,
        float range,
        float speed,
        float splash,
        boolean flying,
        Targets targets,
        float radius,
        float stun,
        String text,
        String nod,
        String[] art,
        int[] palette
    ) {
    }

    public enum Kind {
        UNIT,
        SPELL;
    }

    public record Pull(Card card, boolean isNew, int levelBefore, int levelAfter, int refund) {
    }

    public enum Rarity {
        COMMON("Common", 0xFFB0BEC5, 70),
        RARE("Rare", 0xFFFFA94D, 22),
        EPIC("Epic", 0xFFB388FF, 7),
        LEGENDARY("Legendary", -8090, 1);

        public final String label;
        public final int color;
        public final int weight;

        Rarity(String label, int color, int weight) {
            this.label = label;
            this.color = color;
            this.weight = weight;
        }
    }

    public enum Targets {
        ANY,
        GROUND,
        BUILDINGS;
    }
}
