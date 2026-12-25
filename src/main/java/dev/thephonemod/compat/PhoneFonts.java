package dev.thephonemod.compat;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.Provider;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FontDescription.Resource;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

public final class PhoneFonts {
    public static final String[] NAMES = new String[]{"Default", "Smooth", "Bold", "Slanted", "Runes", "Illager"};
    private static final String[] FACE = new String[]{null, "uniform", null, null, "alt", "illageralt"};
    private static final String[] STYLE = new String[]{"", "", "§l", "§o", "", ""};
    private static final Font[] made = new Font[NAMES.length];
    private static Font base;
    private static boolean broken;
    private static int forced = -1;

    private PhoneFonts() {
    }

    public static Font get() {
        Font f = Minecraft.getInstance().font;
        int pick = forced >= 0 ? forced : Config.phoneFont;
        if (pick <= 0 || pick >= NAMES.length || broken) {
            return f;
        }

        if (base != f) {
            java.util.Arrays.fill(made, null);
            base = f;
        }

        if (made[pick] == null) {
            Provider p = providerOf(f);
            if (p == null) {
                broken = true;
                return f;
            }

            made[pick] = make(p, FACE[pick], STYLE[pick]);
        }

        return made[pick];
    }

    public static boolean shadow() {
        return Config.flag("font.shadow", false);
    }

    public static void with(int font, Runnable r) {
        int was = forced;
        forced = font;

        try {
            r.run();
        } finally {
            forced = was;
        }
    }

    private static Font make(Provider p, String face, String style) {
        FontDescription to = face == null ? null : new Resource(Identifier.withDefaultNamespace(face));
        Provider q = to == null ? p : new Provider() {
            @Override
            public GlyphSource glyphs(FontDescription d) {
                return p.glyphs(FontDescription.DEFAULT.equals(d) ? to : d);
            }

            @Override
            public EffectGlyph effect() {
                return p.effect();
            }
        };
        return style.isEmpty() ? new Font(q) : new Styled(q, style);
    }

    private static final class Styled extends Font {
        private final String style;

        Styled(Provider p, String style) {
            super(p);
            this.style = style;
        }

        private String styled(String s) {
            return s.isEmpty() ? s : this.style + s.replace("§r", "§r" + this.style);
        }

        @Override
        public int width(String s) {
            return super.width(this.styled(s));
        }

        private FormattedCharSequence styled(FormattedCharSequence s) {
            boolean bold = this.style.equals("§l");
            return sink -> s.accept((i, st, cp) -> sink.accept(i, bold ? st.withBold(true) : st.withItalic(true), cp));
        }

        @Override
        public int width(FormattedCharSequence s) {
            return super.width(this.styled(s));
        }

        @Override
        public Font.PreparedText prepareText(FormattedCharSequence s, float x, float y, int color, boolean shadow, boolean effects, int background) {
            return super.prepareText(this.styled(s), x, y, color, shadow, effects, background);
        }
    }

    private static Provider providerOf(Font f) {
        try {
            for (Field fd : Font.class.getDeclaredFields()) {
                if (fd.getType() == Provider.class) {
                    fd.setAccessible(true);
                    return (Provider)fd.get(f);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            ThePhoneMod.LOG.warn("The Phone Mod: other fonts are unavailable", e);
        }

        return null;
    }
}
