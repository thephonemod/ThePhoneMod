package dev.thephonemod.proto;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class ChatFilter {
    private static final Set<String> HATE_EXACT = words(
        "avttre",
        "avttn",
        "avttnu",
        "avtthu",
        "avtt3e",
        "snttbg",
        "snt",
        "sntf",
        "snttl",
        "qlxr",
        "qlxrf",
        "genaal",
        "genaavrf",
        "furznyr",
        "ergneq",
        "ergneqf",
        "ergneqrq",
        "puvax",
        "puvaxf",
        "tbbx",
        "tbbxf",
        "fcvp",
        "fcvpf",
        "fcvpx",
        "jrgonpx",
        "jrgonpxf",
        "xvxr",
        "xvxrf",
        "pbba",
        "pbbaf",
        "ornare",
        "ornaref",
        "gbjryurnq",
        "enturnq",
        "fnaqavttre",
        "wvtnobb",
        "cbepuzbaxrl",
        "tbyyvjbt",
        "cnxv",
        "cnxvf",
        "mvccreurnq",
        "xlf",
        "zbatbybvq",
        "pevccyr",
        "gebba",
        "gebbaf",
        "urro",
        "xenhg",
        "pnzrywbpxrl",
        "whatyrohaal"
    );
    private static final Set<String> HATE_STRONG = words("avttre", "avttn", "snttbg", "genaal", "fnaqavttre");
    private static final Set<String> HATE_PHRASES = words("xvyy lbhefrys", "xvyy hefrys", "tb qvr", "unat lbhefrys", "tnf gur", "urvy uvgyre", "fvrt urvy");
    public static final Map<String, Set<String>> PRESETS = new LinkedHashMap<>();
    private static final Set<String> COLLAPSED = new HashSet<>();
    private static final Set<String> extra = ConcurrentHashMap.newKeySet();
    private static final List<Pattern> PHRASES = new ArrayList<>();
    private static final Map<String, Pattern> compiled;

    private ChatFilter() {
    }

    private static Set<String> words(String... rot) {
        Set<String> s = new LinkedHashSet<>();

        for (String w : rot) {
            s.add(rot13(w));
        }

        return s;
    }

    private static String rot13(String s) {
        StringBuilder b = new StringBuilder(s.length());

        for (char c : s.toCharArray()) {
            if (c >= 'a' && c <= 'z') {
                c = (char)(97 + (c - 'a' + 13) % 26);
            } else if (c >= 'A' && c <= 'Z') {
                c = (char)(65 + (c - 'A' + 13) % 26);
            }

            b.append(c);
        }

        return b.toString();
    }

    public static void setExtra(Collection<String> words) {
        extra.clear();

        for (String w : words) {
            String t = w.strip().toLowerCase(Locale.ROOT);
            if (!t.isEmpty() && !t.startsWith("#")) {
                extra.add(t);
            }
        }
    }

    private static boolean tokenChar(char c) {
        return Character.isLetter(c) || "013457@$".indexOf(c) >= 0;
    }

    private static char unleet(char c) {
        return switch (c) {
            case '$', '5' -> 's';
            default -> Character.toLowerCase(c);
            case '0' -> 'o';
            case '1' -> 'i';
            case '3' -> 'e';
            case '4', '@' -> 'a';
            case '7' -> 't';
        };
    }

    private static List<Token> tokens(String text) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        int n = text.length();

        while (i < n) {
            if (!tokenChar(text.charAt(i))) {
                i++;
            } else {
                int s = i;
                StringBuilder b = new StringBuilder();

                while (i < n && tokenChar(text.charAt(i))) {
                    b.append(unleet(text.charAt(i++)));
                }

                out.add(new Token(b.toString(), s, i));
            }
        }

        List<Token> joined = new ArrayList<>();

        for (int a = 0; a < out.size(); a++) {
            if (out.get(a).norm.length() == 1) {
                int z = a;
                StringBuilder b = new StringBuilder(out.get(a).norm);

                while (z + 1 < out.size() && out.get(z + 1).norm.length() == 1 && out.get(z + 1).start - out.get(z).end <= 2) {
                    b.append(out.get(++z).norm);
                }

                if (z - a >= 2) {
                    joined.add(new Token(b.toString(), out.get(a).start, out.get(z).end));
                }

                a = z;
            }
        }

        out.addAll(joined);
        return out;
    }

    private static String collapse(String s) {
        StringBuilder b = new StringBuilder();

        for (int i = 0; i < s.length(); i++) {
            if (i == 0 || s.charAt(i) != s.charAt(i - 1)) {
                b.append(s.charAt(i));
            }
        }

        return b.toString();
    }

    private static boolean hateful(String t) {
        if (t.length() < 3) {
            return false;
        }

        String sing = t.endsWith("es") ? t.substring(0, t.length() - 2) : (t.endsWith("s") ? t.substring(0, t.length() - 1) : t);
        if (!HATE_EXACT.contains(t) && !HATE_EXACT.contains(sing) && !extra.contains(t) && !extra.contains(sing)) {
            String c = collapse(t);
            if (c.equals(t) || !COLLAPSED.contains(c) && !COLLAPSED.contains(collapse(sing))) {
                for (String s : HATE_STRONG) {
                    if (t.contains(s) && !t.contains("s" + s)) {
                        return true;
                    }
                }

                return false;
            } else {
                return true;
            }
        } else {
            return true;
        }
    }

    public static boolean hasHate(String text) {
        return !mask(text).equals(text);
    }

    public static String mask(String text) {
        if (text != null && !text.isEmpty()) {
            char[] out = null;

            for (Token t : tokens(text)) {
                if (hateful(t.norm)) {
                    if (out == null) {
                        out = text.toCharArray();
                    }

                    star(out, t.start, t.end);
                }
            }

            for (Pattern p : PHRASES) {
                for (Matcher m = p.matcher(text); m.find(); star(out, m.start(), m.end())) {
                    if (out == null) {
                        out = text.toCharArray();
                    }
                }
            }

            return out == null ? text : new String(out);
        } else {
            return text;
        }
    }

    private static void star(char[] c, int from, int to) {
        for (int i = from; i < to; i++) {
            if (!Character.isWhitespace(c[i])) {
                c[i] = '*';
            }
        }
    }

    public static String problem(String entry) {
        String e = entry == null ? "" : entry.strip();
        if (e.isEmpty()) {
            return "It's empty";
        }

        if (e.length() > 100) {
            return "Keep it under 100 characters";
        }

        if (isRegex(e)) {
            try {
                Pattern.compile(e.substring(1, e.length() - 1));
            } catch (PatternSyntaxException x) {
                return "That regex doesn't work: " + x.getDescription();
            }
        }

        return null;
    }

    public static boolean isRegex(String e) {
        return e.length() >= 3 && e.startsWith("/") && e.endsWith("/");
    }

    private static Pattern pattern(String entry) {
        return compiled.computeIfAbsent(
            entry,
            e -> {
                int flags = 66;

                try {
                    if (isRegex(e)) {
                        return Pattern.compile(e.substring(1, e.length() - 1), flags);
                    }
                } catch (PatternSyntaxException x) {
                    return null;
                }

                boolean prefix = e.endsWith("*") && e.length() > 1;
                String w = prefix ? e.substring(0, e.length() - 1) : e;
                return Pattern.compile(
                    "(?<![\\p{L}\\p{N}])" + Pattern.quote(w).replace(" ", "\\E\\s+\\Q") + (prefix ? "[\\p{L}\\p{N}]*" : "(?![\\p{L}\\p{N}])"), flags
                );
            }
        );
    }

    public static boolean matchesAny(String text, Collection<String> entries) {
        if (text != null && !text.isEmpty()) {
            for (String e : entries) {
                Pattern p = pattern(e);
                if (p != null && find(p.matcher(timed(text)))) {
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    public static String maskAny(String text, Collection<String> entries) {
        if (text != null && !text.isEmpty() && !entries.isEmpty()) {
            char[] out = null;

            for (String e : entries) {
                Pattern p = pattern(e);
                if (p != null) {
                    Matcher m = p.matcher(timed(text));

                    try {
                        while (m.find()) {
                            if (m.end() != m.start()) {
                                if (out == null) {
                                    out = text.toCharArray();
                                }

                                star(out, m.start(), m.end());
                            }
                        }
                    } catch (TooSlow ignored) {
                    }
                }
            }

            return out == null ? text : new String(out);
        } else {
            return text;
        }
    }

    private static boolean find(Matcher m) {
        try {
            return m.find();
        } catch (TooSlow e) {
            return false;
        }
    }

    private static CharSequence timed(final String s) {
        final long until = System.nanoTime() + 30000000L;
        return new CharSequence() {
            int n;

            @Override
            public int length() {
                return s.length();
            }

            @Override
            public char charAt(int i) {
                if ((++this.n & 1023) == 0 && System.nanoTime() > until) {
                    throw new TooSlow();
                } else {
                    return s.charAt(i);
                }
            }

            @Override
            public CharSequence subSequence(int a, int b) {
                return s.subSequence(a, b);
            }

            @Override
            public String toString() {
                return s;
            }
        };
    }

    static {
        PRESETS.put(
            "Swearing",
            words(
                "shpx",
                "shpxvat",
                "shpxre",
                "shpxrq",
                "zbgureshpxre",
                "fuvg",
                "fuvggl",
                "ohyyfuvg",
                "ovgpu",
                "ovgpurf",
                "onfgneq",
                "qnza",
                "qnzzvg",
                "nffubyr",
                "nff",
                "penc",
                "cvff",
                "cvffrq",
                "qvpx",
                "cevpx",
                "phag",
                "gjng",
                "jnaxre",
                "obyybpxf"
            )
        );
        PRESETS.put(
            "Crude and sexual",
            words(
                "frk",
                "frkl",
                "cbea",
                "cbeab",
                "ahqr",
                "ahqrf",
                "anxrq",
                "obbof",
                "gvgf",
                "gvggvrf",
                "cravf",
                "intvan",
                "pbpx",
                "chffl",
                "ubeal",
                "phz",
                "wvmm",
                "qvyqb",
                "fyhg",
                "juber",
                "gubg",
                "uragnv",
                "zvys",
                "baylsnaf"
            )
        );
        PRESETS.put(
            "Insults",
            words("vqvbg", "fghcvq", "qhzo", "zbeba", "ybfre", "abbo", "genfu", "cngurgvp", "htyl", "sngnff", "pybja", "pevatr", "qhzonff", "oenvaqrnq")
        );
        PRESETS.put(
            "Drugs and alcohol",
            words("jrrq", "pbpnvar", "pbxr", "zrgu", "urebva", "penpx", "qehax", "ibqxn", "orre", "fgbarq", "uvtu", "yfq", "fuebbzf", "incr")
        );

        for (String w : HATE_EXACT) {
            COLLAPSED.add(collapse(w));
        }

        for (String p : HATE_PHRASES) {
            PHRASES.add(Pattern.compile("(?<![\\p{L}])" + p.replace(" ", "\\s+") + "(?![\\p{L}])", 66));
        }

        compiled = new ConcurrentHashMap<>();
    }

    private record Token(String norm, int start, int end) {
    }

    private static final class TooSlow extends RuntimeException {
        TooSlow() {
            super(null, null, false, false);
        }
    }
}
