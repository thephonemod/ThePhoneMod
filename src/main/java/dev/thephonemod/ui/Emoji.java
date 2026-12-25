package dev.thephonemod.ui;

import java.util.LinkedHashMap;
import java.util.Map;

final class Emoji {
    static final Map<String, String[]> ALL = new LinkedHashMap<>();
    private static final Map<Character, Integer> COLORS = Map.ofEntries(
        Map.entry('y', 0xFFFFD43B),
        Map.entry('o', 0xFF8A5A00),
        Map.entry('k', 0xFF1A1A1A),
        Map.entry('w', -1),
        Map.entry('r', 0xFFFF3B30),
        Map.entry('R', 0xFFB81D1D),
        Map.entry('p', 0xFFFF8FB0),
        Map.entry('b', 0xFF4FC3F7),
        Map.entry('B', 0xFF1E6FD9),
        Map.entry('g', 0xFF5BD15B),
        Map.entry('G', 0xFF1E7A2E),
        Map.entry('n', 0xFF8B5A2B),
        Map.entry('s', 0xFFB0B0B8),
        Map.entry('S', 0xFF5A5A64),
        Map.entry('O', 0xFFFF9F0A),
        Map.entry('c', 0xFF5FF5E5),
        Map.entry('v', 0xFFB388FF),
        Map.entry('t', 0xFFE8C9A0)
    );

    private Emoji() {
    }

    private static void add(String name, String... rows) {
        ALL.put(name, rows);
    }

    static void draw(Gfx g, String name, float x, float y, float scale) {
        String[] rows = ALL.get(name);
        if (rows != null) {
            for (int r = 0; r < rows.length; r++) {
                String row = rows[r];

                for (int c = 0; c < row.length(); c++) {
                    Integer col = COLORS.get(row.charAt(c));
                    if (col != null) {
                        int x1 = Math.round(x + c * scale);
                        int y1 = Math.round(y + r * scale);
                        int x2 = Math.round(x + (c + 1) * scale);
                        int y2 = Math.round(y + (r + 1) * scale);
                        g.fill(x1, y1, Math.max(x1 + 1, x2), Math.max(y1 + 1, y2), col);
                    }
                }
            }
        }
    }

    static {
        add("smile", "..oooo..", ".oyyyyo.", "oykyykyo", "oyyyyyyo", "okyyyyko", "oykkkkyo", ".oyyyyo.", "..oooo..");
        add("grin", "..oooo..", ".oyyyyo.", "oykyykyo", "oyyyyyyo", "okkkkkko", "okwwwwko", ".okkkko.", "..oooo..");
        add("wink", "..oooo..", ".oyyyyo.", "oykyyyyo", "oyyykkyo", "okyyyyko", "oykkkkyo", ".oyyyyo.", "..oooo..");
        add("joy", "..oooo..", ".oyyyyo.", "okkyykko", "byyyyyyb", "bkkkkkkb", "okwwwwko", ".okkkko.", "..oooo..");
        add("sad", "..oooo..", ".oyyyyo.", "oykyykyo", "oyyyyyyo", "oyykkyyo", "oykyykyo", ".oyyyyo.", "..oooo..");
        add("cry", "..oooo..", ".oyyyyo.", "oykyykyo", "obyyyyyo", "obykkyyo", "oykyykyo", ".oyyyyo.", "..oooo..");
        add("angry", "..RRRR..", ".RrrrrR.", "RkrrrrkR", "RrkrrkrR", "RrrrrrrR", "RrkkkkrR", ".RrrrrR.", "..RRRR..");
        add("cool", "..oooo..", ".oyyyyo.", "okkkkkko", "okkykkko", "oyyyyyyo", "oykkkkyo", ".oyyyyo.", "..oooo..");
        add("love", "..oooo..", ".oyyyyo.", "orryyrro", "orryyrro", "oyyyyyyo", "oykkkkyo", ".oyyyyo.", "..oooo..");
        add("wow", "..oooo..", ".oyyyyo.", "oykyykyo", "oyyyyyyo", "oyykkyyo", "oyykkyyo", ".oyyyyo.", "..oooo..");
        add("thinking", "..oooo..", ".oyyyyo.", "oykyyyko", "oyyyykyo", "oyykkkyo", "ttyyyyyo", "tttyyyo.", ".ttooo..");
        add("skull", ".wwwwww.", "wwwwwwww", "wkkwwkkw", "wkkwwkkw", "wwwkkwww", ".wwwwww.", "..wkwk..", "..wwww..");
        add("heart", ".rr..rr.", "rrrrrrrr", "rrrrrrrr", "rrrrrrrr", ".rrrrrr.", "..rrrr..", "...rr...", "........");
        add("thumbsup", "...tt...", "...tt...", "..ttt...", "tttttttt", "tttttttt", "ttttttt.", "tttttt..", "........");
        add("fire", "...r....", "..rr..r.", ".rrOr.r.", ".rOOrrr.", "rrOyOrrr", "rOyyyOrr", "rOyyyyOr", ".rOOOOr.");
        add("star", "...yy...", "...yy...", "yyyyyyyy", ".yyyyyy.", "..yyyy..", ".yyyyyy.", ".yy..yy.", "y......y");
        add("sparkles", "..y.....", ".yyy..y.", "..y..yyy", ".....yy.", "...y....", "..yyy..y", "...y..yy", ".......y");
        add("eyes", "........", ".ww..ww.", "wwww.wwww".substring(0, 8), "wkkw.wkk", "wkkw.wkk", ".ww..ww.", "........", "........");
        add("party", ".......v", "......vy", ".....Oy.", "....Oyp.", "...Oyy..", "..Oyy...", ".Oyy..b.", "OOO.....");
        add("creeper", "gggggggg", "gGgggGgg", "gkkggkkg", "gkkggkkg", "gggkkggg", "ggkkkkgg", "ggkggkgg", "gggggggg");
        add("diamond", "........", "..cccc..", ".cwccccc".substring(0, 8), "cccccccc", ".cccccc.", "..cccc..", "...cc...", "........");
        add("sword", "......ss", ".....sws", "....sws.", ".n.sws..", "..nss...", "..nn....", ".n..n...", "n.......");
        add("pickaxe", ".cccccc.", "c..nn..c", "...nn...", "...nn...", "...nn...", "...nn...", "...nn...", "...nn...");
        add("cake", "...r....", "..www...", ".wrwrww.", "wwwwwwww", "tttttttt", "pppppppp", "tttttttt", "........");
        add("check", "........", ".......g", "......gg", ".....gg.", "g...gg..", "gg.gg...", ".ggg....", "..g.....");
        add("cross", "r......r", "rr....rr", ".rr..rr.", "..rrrr..", "..rrrr..", ".rr..rr.", "rr....rr", "r......r");
        add("wave", "..t.t...", ".tt.t.t.", ".tttt.t.", "ttttttt.", "tttttt..", ".ttttt..", "..ttt...", "........");
    }
}
