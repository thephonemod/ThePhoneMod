package dev.thephonemod.chat;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Rich {
    private static final char MARK = '\ue000';
    private static final char SEP = '\ue001';
    public static final int MAX_SNIPPET = 60;
    private static final String FORWARD = "\ue000f\ue000";
    private static final Pattern LINK = Pattern.compile("https?://[^\\s<>\"\ue000\ue001]+");
    public static final String VIDEO_WORDS = "Sent a video";

    private Rich() {
    }

    public static Reply reply(String body) {
        if (body != null && body.length() >= 4 && body.charAt(0) == '\ue000' && body.charAt(1) == 'r') {
            int end = body.indexOf('\uE000', 2);
            if (end < 0) {
                return null;
            }

            String[] p = body.substring(2, end).split(String.valueOf('\ue001'), 3);
            if (p.length < 3) {
                return null;
            }

            try {
                return new Reply(Long.parseLong(p[0]), p[1], p[2]);
            } catch (NumberFormatException e) {
                return null;
            }
        } else {
            return null;
        }
    }

    public static String rest(String body) {
        if (body != null && body.startsWith("\ue000f\ue000")) {
            return body.substring("\ue000f\ue000".length());
        } else {
            return reply(body) == null ? body : body.substring(body.indexOf('\uE000', 2) + 1);
        }
    }

    public static boolean forwarded(String body) {
        return body != null && body.startsWith("\ue000f\ue000");
    }

    public static String forwardText(String body) {
        return "\ue000f\ue000" + rest(body);
    }

    public static Control control(String body) {
        if (body != null && body.length() >= 4 && body.charAt(0) == '\ue000' && (body.charAt(1) == 'x' || body.charAt(1) == 'p')) {
            int end = body.indexOf('\uE000', 2);
            if (end < 0) {
                return null;
            }

            String[] p = body.substring(2, end).split(String.valueOf('\ue001'), -1);

            try {
                long id = Long.parseLong(p[0]);
                if (body.charAt(1) == 'x' && p.length >= 2) {
                    return new Control('x', id, p[1].length() > 40 ? "" : p[1], "");
                }

                if (body.charAt(1) == 'p' && p.length >= 3) {
                    return new Control('p', id, "1".equals(p[1]) ? "1" : "0", p[2]);
                }
            } catch (NumberFormatException ignored) {
            }

            return null;
        } else {
            return null;
        }
    }

    public static String reactionText(long target, String emoji) {
        String e = emoji.replace('\ue000', ' ').replace('\ue001', ' ');
        return "\ue000x" + target + "\ue001" + e + "\ue000" + (e.isEmpty() ? "Removed a reaction" : "Reacted " + e);
    }

    public static String pinText(long target, boolean pin, String quoted) {
        String snip = preview(quoted).replace('\ue000', ' ').replace('\ue001', ' ');
        if (snip.length() > 60) {
            snip = snip.substring(0, 59) + "…";
        }

        return "\ue000p" + target + "\ue001" + (pin ? "1" : "0") + "\ue001" + snip + "\ue000" + (pin ? "Pinned a message: " + snip : "Unpinned a message");
    }

    public static String withReply(long id, String name, String quoted, String text) {
        String snip = preview(quoted).replace('\ue000', ' ').replace('\ue001', ' ');
        if (snip.length() > 60) {
            snip = snip.substring(0, 59) + "…";
        }

        return "\ue000r" + id + "\ue001" + name.replace('\ue001', ' ') + "\ue001" + snip + "\ue000" + text;
    }

    public static String gifText(String url) {
        return "\ue000g" + url + "\ue000";
    }

    public static String gif(String body) {
        String r = rest(body);
        if (r != null && r.length() >= 4 && r.charAt(0) == '\ue000' && r.charAt(1) == 'g' && r.charAt(r.length() - 1) == '\ue000') {
            String url = r.substring(2, r.length() - 1);
            return allowedGif(url) ? url : null;
        } else {
            return null;
        }
    }

    public static boolean allowedGif(String url) {
        try {
            URI u = URI.create(url);
            String h = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            return "https".equals(u.getScheme()) && (h.equals("klipy.com") || h.endsWith(".klipy.com") || h.equals("klipy.co") || h.endsWith(".klipy.co"));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static String shareText(char kind, String id, String title, String subtitle) {
        return "\ue000s" + kind + "\ue001" + clip(id, 300) + "\ue001" + clip(title, 120) + "\ue001" + clip(subtitle, 80) + "\ue000";
    }

    private static String clip(String s, int max) {
        s = (s == null ? "" : s).replace('\ue000', ' ').replace('\ue001', ' ');
        return s.length() > max ? s.substring(0, max - 1) + "…" : s;
    }

    public static Shared shared(String body) {
        String r = rest(body);
        if (r != null && r.length() >= 6 && r.charAt(0) == '\ue000' && r.charAt(1) == 's' && r.charAt(r.length() - 1) == '\ue000') {
            char kind = r.charAt(2);
            String[] p = r.substring(4, r.length() - 1).split(String.valueOf('\ue001'), -1);
            if (r.charAt(3) == '\ue001' && p.length >= 3) {
                String id = p[0];

                boolean ok = switch (kind) {
                    case 'c' -> id.matches("https://soundcloud\\.com/[A-Za-z0-9_\\-/]{1,200}");
                    case 'm' -> id.matches("[A-Za-z0-9_-]{11}");
                    case 'v' -> id.matches("[A-Za-z0-9_-]{11}") || id.matches("twitch:[a-z0-9_]{2,25}");
                    default -> false;
                };
                return ok ? new Shared(kind, id, p[1], p[2]) : null;
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    public static String link(String body) {
        if (body == null) {
            return null;
        }

        Matcher m = LINK.matcher(rest(body));
        if (!m.find()) {
            return null;
        }

        String url = m.group().replaceAll("[.,!?)\\]]+$", "");

        try {
            URI u = URI.create(url);
            return u.getHost() == null ? null : url;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static String videoText(float seconds) {
        return "\ue000v" + Math.max(0, Math.min(6000, Math.round(seconds * 10.0F))) + "\ue000Sent a video";
    }

    public static Video video(String body) {
        String r = rest(body);
        if (r != null && r.length() >= 4 && r.charAt(0) == '\ue000' && r.charAt(1) == 'v') {
            int end = r.indexOf('\uE000', 2);
            if (end >= 3 && end <= 8) {
                try {
                    int tenths = Integer.parseInt(r.substring(2, end));
                    return tenths >= 0 && tenths <= 6000 ? new Video(tenths / 10.0F) : null;
                } catch (NumberFormatException e) {
                    return null;
                }
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    public static String preview(String body) {
        if (body == null) {
            return "";
        }

        if (video(body) != null) {
            return "Video";
        }

        if (gif(body) != null) {
            return "GIF";
        }

        Shared s = shared(body);
        if (s != null) {
            return s.label() + ": " + s.title();
        }

        String r = rest(body);
        return r.length() > 1 && r.charAt(0) == '\ue000' ? "GIF" : r.replaceAll(":c[0-9a-f]{12}:", ":emoji:");
    }

    public record Control(char kind, long target, String value, String snippet) {
    }

    public record Reply(long id, String name, String snippet) {
    }

    public record Shared(char kind, String id, String title, String subtitle) {
        public String thumb() {
            if ((this.kind == 'v' || this.kind == 'm') && this.id.matches("[A-Za-z0-9_-]{11}")) {
                return "https://i.ytimg.com/vi/" + this.id + "/mqdefault.jpg";
            } else {
                return this.kind == 'v' && this.id.matches("twitch:[a-z0-9_]{2,25}")
                    ? "https://static-cdn.jtvnw.net/previews-ttv/live_user_" + this.id.substring(7) + "-320x180.jpg"
                    : "";
            }
        }

        public String label() {
            return switch (this.kind) {
                case 'c' -> "SoundCloud";
                case 'm' -> "Song";
                default -> this.id.startsWith("twitch:") ? "Twitch stream" : "Video";
            };
        }
    }

    public record Video(float seconds) {
    }
}
