package dev.thephonemod.ui;

import dev.thephonemod.chat.CustomEmoji;
import dev.thephonemod.compat.PhoneFonts;
import dev.thephonemod.media.Images;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class RichText {
    static final int EMOJI_W = 9;
    private static final Pattern TOKEN = Pattern.compile(":([a-z0-9_]{2,20}|c[0-9a-f]{12}):");

    private RichText() {
    }

    static boolean isEmojiName(String n) {
        return Emoji.ALL.containsKey(n) || n.matches("c[0-9a-f]{12}");
    }

    private static List<Piece> pieces(String s) {
        List<Piece> out = new ArrayList<>();
        Matcher m = TOKEN.matcher(s);
        int at = 0;

        while (m.find()) {
            if (isEmojiName(m.group(1))) {
                if (m.start() > at) {
                    out.add(new Piece(s.substring(at, m.start()), null));
                }

                out.add(new Piece(null, m.group(1)));
                at = m.end();
            }
        }

        if (at < s.length()) {
            out.add(new Piece(s.substring(at), null));
        }

        return out;
    }

    static boolean hasEmoji(String s) {
        Matcher m = TOKEN.matcher(s);

        while (m.find()) {
            if (isEmojiName(m.group(1))) {
                return true;
            }
        }

        return false;
    }

    private static int w(String s) {
        return PhoneFonts.get().width(s);
    }

    static int width(List<Piece> line) {
        int x = 0;

        for (Piece p : line) {
            x += p.isEmoji() ? 9 : w(p.text());
        }

        return x;
    }

    static List<List<Piece>> wrap(String s, int maxW) {
        List<List<Piece>> lines = new ArrayList<>();

        for (String para : s.split("\n", -1)) {
            List<Piece> line = new ArrayList<>();
            int x = 0;
            List<Piece> words = new ArrayList<>();

            for (Piece p : pieces(para)) {
                if (p.isEmoji()) {
                    words.add(p);
                } else {
                    Matcher m = Pattern.compile("\\S*\\s*").matcher(p.text());

                    while (m.find()) {
                        if (!m.group().isEmpty()) {
                            words.add(new Piece(m.group(), null));
                        }
                    }
                }
            }

            for (Piece word : words) {
                int ww = word.isEmoji() ? 9 : w(word.text().stripTrailing());
                if (x > 0 && x + ww > maxW) {
                    lines.add(line);
                    line = new ArrayList<>();
                    x = 0;
                }

                if (!word.isEmoji() && ww > maxW) {
                    String t = word.text();
                    StringBuilder b = new StringBuilder();

                    for (char c : t.toCharArray()) {
                        if (x + w(b.toString() + c) > maxW && b.length() > 0) {
                            line.add(new Piece(b.toString(), null));
                            lines.add(line);
                            line = new ArrayList<>();
                            x = 0;
                            b.setLength(0);
                        }

                        b.append(c);
                    }

                    line.add(new Piece(b.toString(), null));
                    x += w(b.toString());
                } else {
                    line.add(word);
                    x += word.isEmoji() ? 9 : w(word.text());
                }
            }

            lines.add(line);
        }

        return lines;
    }

    static void draw(Gfx g, List<Piece> line, float x, float y, float scale, int color) {
        float cx = x;

        for (Piece p : line) {
            if (p.isEmoji()) {
                drawEmoji(g, p.emoji(), cx, y - 0.5F * scale, 8.0F * scale);
                cx += 9.0F * scale;
            } else {
                if (scale == 1.0F) {
                    g.text(p.text(), Math.round(cx), Math.round(y), color);
                } else {
                    g.textScaled(p.text(), cx, y, scale, color);
                }

                cx += w(p.text()) * scale;
            }
        }
    }

    static void drawEmoji(Gfx g, String name, float x, float y, float size) {
        if (name.startsWith("c") && name.length() == 13) {
            Images.LiveTexture t = CustomEmoji.texture(name.substring(1));
            if (t != null && t.prepare()) {
                g.image(t.id, Math.round(x), Math.round(y), Math.round(size), Math.round(size), 0, 0, t.width, t.height, t.width, t.height);
            } else {
                g.fill(Math.round(x), Math.round(y), Math.round(x + size), Math.round(y + size), 872415231);
            }
        } else {
            Emoji.draw(g, name, x, y, size / 8.0F);
        }
    }

    record Piece(String text, String emoji) {
        boolean isEmoji() {
            return this.emoji != null;
        }
    }
}
