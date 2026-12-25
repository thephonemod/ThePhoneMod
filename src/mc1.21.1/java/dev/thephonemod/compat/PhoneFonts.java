package dev.thephonemod.compat;

import dev.thephonemod.Config;
import dev.thephonemod.mixin.FontAccessor;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

public final class PhoneFonts {
    public static final String[] NAMES = new String[]{"Default", "Smooth", "Bold", "Slanted", "Runes", "Illager"};
    private static final String[] FACE = new String[]{null, "uniform", null, null, "alt", "illageralt"};
    private static final String[] STYLE = new String[]{"", "", "§l", "§o", "", ""};
    private static final Font[] made = new Font[NAMES.length];
    private static Font base;
    private static int forced = -1;

    private PhoneFonts() {
    }

    public static Font get() {
        Font f = Minecraft.getInstance().font;
        int pick = forced >= 0 ? forced : Config.phoneFont;
        if (pick <= 0 || pick >= NAMES.length) {
            return f;
        }

        if (base != f) {
            java.util.Arrays.fill(made, null);
            base = f;
        }

        if (made[pick] == null) {
            made[pick] = make(((FontAccessor)f).thephonemod$fonts(), FACE[pick], STYLE[pick]);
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

    private static Font make(Function<ResourceLocation, FontSet> fonts, String face, String style) {
        ResourceLocation to = face == null ? null : ResourceLocation.withDefaultNamespace(face);
        Function<ResourceLocation, FontSet> f = to == null ? fonts : id -> fonts.apply(Style.DEFAULT_FONT.equals(id) ? to : id);
        return style.isEmpty() ? new Font(f, false) : new Styled(f, style);
    }

    private static final class Styled extends Font {
        private final String style;

        Styled(Function<ResourceLocation, FontSet> fonts, String style) {
            super(fonts, false);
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
        public int drawInBatch(
            String s, float x, float y, int color, boolean shadow, Matrix4f m, MultiBufferSource to, DisplayMode mode, int background, int light, boolean rtl
        ) {
            return super.drawInBatch(this.styled(s), x, y, color, shadow, m, to, mode, background, light, rtl);
        }
    }
}
