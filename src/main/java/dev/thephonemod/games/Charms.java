package dev.thephonemod.games;

import java.util.List;

public final class Charms {
    private Charms() {}

    public record Vox(float x0, float y0, float z0, float x1, float y1, float z1, int color) {}

    public record Charm(String name, String[] rows, List<Vox> model) {
        public Charm(String name, String[] rows) { this(name, rows, null); }

        public boolean is3d() { return model != null; }

        public int width() {
            if (model == null) return rows[0].length();
            float max = 0;
            for (Vox v : model) max = Math.max(max, v.x1());
            return Math.round(max);
        }

        public int height() {
            if (model == null) return rows.length;
            float max = 0;
            for (Vox v : model) max = Math.max(max, v.y1());
            return Math.round(max);
        }

        public int color(int x, int y) {
            char ch = rows[y].charAt(x);
            return palette(ch);
        }
    }

    public static int palette(char ch) {
        return switch (ch) {
            case 'o' -> 0xFF1A1A22;
            case 'R' -> 0xFFE0384A;
            case 'h' -> 0xFFFF9AA8;
            case 'Y' -> 0xFFFFD23F;
            case 'C' -> 0xFF4FD8E8;
            case 'B' -> 0xFF2F8FD8;
            case 'W' -> 0xFFF4F4F8;
            case 'G' -> 0xFF46B04A;
            case 'd' -> 0xFF2C7A30;
            case 'S' -> 0xFFEADBB8;
            case 'O' -> 0xFFF29E38;
            case 'K' -> 0xFF15151A;
            case 'p' -> 0xFFFF8FB1;
            case 'P' -> 0xFF9B6BE0;
            default -> 0;
        };
    }

    public static final List<Charm> ALL = List.of(
            new Charm("HEART", new String[]{
                    ".oo...oo.",
                    "oRRo.oRRo",
                    "oRhRoRRRo",
                    "oRRRRRRRo",
                    "oRRRRRRRo",
                    ".oRRRRRo.",
                    "..oRRRo..",
                    "...oRo...",
                    "....o...."}),
            new Charm("STAR", new String[]{
                    "....o....",
                    "...oYo...",
                    "...oYo...",
                    "ooooYoooo",
                    "oYYYYYYYo",
                    ".oYYYYYo.",
                    ".oYYoYYo.",
                    "oYYo.oYYo",
                    "oo.....oo"}),
            new Charm("GEM", new String[]{
                    "..ooooo..",
                    ".oCWCCCo.",
                    "oCWCCCCCo",
                    "ooooooooo",
                    ".oCCCBCo.",
                    "..oCBCo..",
                    "...oBo...",
                    "....o....",
                    "........."}),
            new Charm("CHERRY", new String[]{
                    ".....dd..",
                    "....d.d..",
                    "...d...d.",
                    "..d....d.",
                    ".oRo..oRo",
                    "oRhRooRhR",
                    "oRRRooRRR",
                    ".oRo..oRo",
                    "........."}),
            new Charm("SHROOM", new String[]{
                    "..ooooo..",
                    ".oRWRRRo.",
                    "oRRRRWRRo",
                    "oWRRRRRWo",
                    "ooooooooo",
                    "..oSSSo..",
                    "..oSSSo..",
                    "..oSSSo..",
                    "..ooooo.."}),
            new Charm("KITTY", new String[]{
                    ".o.....o.",
                    "oOo...oOo",
                    "oOOoooOOo",
                    "oOOOOOOOo",
                    "oOKOOOKOo",
                    "oOOOpOOOo",
                    "oOOOOOOOo",
                    ".oOOOOOo.",
                    "..ooooo.."}),
            new Charm("MOON", new String[]{
                    "...ooo...",
                    "..oYYo...",
                    ".oYYo....",
                    ".oYo.....",
                    ".oYo.....",
                    ".oYYo....",
                    "..oYYo...",
                    "...ooo...",
                    "........."}),
            new Charm("CLOVER", new String[]{
                    ".oo...oo.",
                    "oGGo.oGGo",
                    "oGGGoGGGo",
                    ".ooGGGoo.",
                    ".oGGoGGo.",
                    "oGGGoGGGo",
                    "oGGo.oGGo",
                    ".oo.d.oo.",
                    "....d...."}),
            new Charm("GHOST", new String[]{
                    "..ooooo..",
                    ".oWWWWWo.",
                    "oWWWWWWWo",
                    "oWKWWWKWo",
                    "oWWWWWWWo",
                    "oWWpWpWWo",
                    "oWWWWWWWo",
                    "oWoWoWoWo",
                    ".o.o.o.o."}),
            new Charm("DICE", new String[]{
                    "ooooooooo",
                    "oWWWWWWWo",
                    "oWKWWWKWo",
                    "oWWWWWWWo",
                    "oWWWKWWWo",
                    "oWWWWWWWo",
                    "oWKWWWKWo",
                    "oWWWWWWWo",
                    "ooooooooo"}),
            new Charm("DUCK", new String[]{
                    "...ooo...",
                    "..oYYYo..",
                    "..oYKYoo.",
                    "..oYYYOOo",
                    ".ooYYYoo.",
                    "oYYYYYYo.",
                    "oYYYYYYYo",
                    ".oYYYYYo.",
                    "..ooooo.."}),
            new Charm("POTION", new String[]{
                    "...ooo...",
                    "...oSo...",
                    "...oWo...",
                    "..oWPWo..",
                    ".oPPhPPo.",
                    "oPPPPPhPo",
                    "oPPPPPPPo",
                    ".oPPPPPo.",
                    "..ooooo.."}),
            new Charm("BOBA", new String[]{
                    "....Ko...",
                    "....K....",
                    ".ooooooo.",
                    ".oWWWWWo.",
                    ".oSSSSSo.",
                    ".oSSSSSo.",
                    ".oSKSKSo.",
                    ".oKSKSKo.",
                    "..ooooo.."}),
            new Charm("COW HEAD", new String[]{"."}, cowHead()),
            new Charm("CROWN", new String[]{
                    "Y...Y...Y",
                    "Yo.oYo.oY",
                    "YYoYYYoYY",
                    "YYYYYYYYY",
                    "YRYYCYYRY",
                    "YYYYYYYYY",
                    "ooooooooo",
                    ".........",
                    "........."}),
            new Charm("BOLT", new String[]{
                    "....ooo..",
                    "...oYYo..",
                    "..oYYo...",
                    ".oYYYooo.",
                    ".oYYYYYYo",
                    "..oooYYo.",
                    "....oYo..",
                    "...oYo...",
                    "...oo...."}),
            new Charm("SNOWFLAKE", new String[]{
                    "....C....",
                    ".C..C..C.",
                    "..C.C.C..",
                    "...CWC...",
                    "CCCWWWCCC",
                    "...CWC...",
                    "..C.C.C..",
                    ".C..C..C.",
                    "....C...."}),
            new Charm("RAINBOW", new String[]{
                    "..RRRRR..",
                    ".ROOOOOR.",
                    "ROYYYYYOR",
                    "ROYGGGYOR",
                    "ROYG.GYOR",
                    "ROYG.GYOR",
                    "WWW...WWW",
                    "WWW...WWW",
                    "........."}),
            new Charm("JELLY", new String[]{
                    "ooooooooo",
                    "oGGGGGGGo",
                    "oGddGddGo",
                    "oGddGddGo",
                    "oGGGGGGGo",
                    "oGGGGdGGo",
                    "oGGGGGGGo",
                    "oGGGGGGGo",
                    "ooooooooo"}),
            new Charm("PIZZA", new String[]{
                    "ooooooooo",
                    "oOOOOOOOo",
                    ".oYRYYRo.",
                    ".oYYYYYo.",
                    "..oRYYo..",
                    "..oYYRo..",
                    "...oYo...",
                    "...oYo...",
                    "....o...."}));

    private static List<Vox> cowHead() {
        java.util.ArrayList<Vox> v = new java.util.ArrayList<>();
        v.add(new Vox(0, 2, -3, 8, 10, 3, COW_BROWN));
        String[] face = {
                "dBBBBBBd",
                "BBWWBBBB",
                "BWWWWBBW",
                "WWWWWWWW",
                "EKWWWWKE",
                "WWWWWWWW",
                "BW....WB",
                "BB....BB"};
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 8; x++) {
                int c = cowColor(face[y].charAt(x));
                if (c != 0) v.add(new Vox(x, 2 + y, 3f, x + 1, 3 + y, 3.06f, c));
            }
        v.add(new Vox(2, 7, 3f, 6, 10, 4f, COW_SNOUT));
        v.add(new Vox(2, 8, 4f, 3, 9, 4.06f, COW_NOSTRIL));
        v.add(new Vox(5, 8, 4f, 6, 9, 4.06f, COW_NOSTRIL));
        String[] right = {"BBBBBB", "BBBWWB", "BBWWWB", "BBBWBB", "BBBBBB", "BWWBBB", "BWBBBB", "BBBBBB"};
        String[] left = {"BBBBBB", "BWWBBB", "BWWWBB", "BBWBBB", "BBBBBB", "BBBBWB", "BBBWWB", "BBBBBB"};
        for (int y = 0; y < 8; y++)
            for (int z = 0; z < 6; z++) {
                if (right[y].charAt(z) == 'W') v.add(new Vox(8f, 2 + y, -3 + z, 8.06f, 3 + y, -2 + z, COW_WHITE));
                if (left[y].charAt(z) == 'W') v.add(new Vox(-0.06f, 2 + y, -3 + z, 0f, 3 + y, -2 + z, COW_WHITE));
            }
        v.add(new Vox(2, 4, -3.06f, 5, 7, -3f, COW_WHITE));
        v.add(new Vox(5, 6, -3.06f, 7, 8, -3f, COW_WHITE));
        v.add(new Vox(0, 0, 0, 1, 2, 1, COW_HORN));
        v.add(new Vox(7, 0, 0, 8, 2, 1, COW_HORN));
        v.add(new Vox(3.6f, 0.8f, -0.4f, 4.4f, 2f, 0.4f, 0xFF8A8F9C));
        return List.copyOf(v);
    }

    private static final int COW_BROWN = 0xFF4B3524, COW_DARK = 0xFF33241A, COW_WHITE = 0xFFE2DED6,
            COW_SNOUT = 0xFFCDB8A0, COW_NOSTRIL = 0xFF2A2018, COW_HORN = 0xFFD8D2C2;

    private static int cowColor(char ch) {
        return switch (ch) {
            case 'W' -> COW_WHITE;
            case 'd' -> COW_DARK;
            case 'E' -> 0xFFF4F4F4;
            case 'K' -> 0xFF101012;
            default -> 0;
        };
    }

    public static Charm of(String id) {
        for (Charm c : ALL) {
            if (id(c).equals(id)) {
                return c;
            }
        }

        return null;
    }

    public static String id(Charm c) {
        return "pix_" + c.name().toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
    }

    public static String title(Charm c) {
        String t = c.name().toLowerCase(java.util.Locale.ROOT);
        return Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    public static int tint(Charm c) {
        if (c.is3d()) {
            return c.model().get(0).color();
        }

        java.util.Map<Integer, Integer> n = new java.util.HashMap<>();

        for (int y = 0; y < c.rows().length; y++) {
            for (int x = 0; x < c.rows()[y].length(); x++) {
                int k = c.color(x, y);
                if (k != 0 && k != 0xFF1A1A22) {
                    n.merge(k, 1, Integer::sum);
                }
            }
        }

        return n.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).map(java.util.Map.Entry::getKey).orElse(-1);
    }
}
