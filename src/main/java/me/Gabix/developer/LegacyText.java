package me.Gabix.developer;

import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Minecraft {@link Text} átalakítása klasszikus színkódos stringgé, pl.
 * {@code &b&lTéli Event kupon} vagy {@code &#a8a8a8Csak a téli event alatt}.
 *
 * <p>A névvel ellátott színek a saját kódjukat kapják ({@code &a}, {@code &b},
 * ...), a többi szín {@code &#rrggbb} alakban. A stílusok {@code &l} (félkövér),
 * {@code &o} (dőlt), {@code &n} (aláhúzott), {@code &m} (áthúzott) és
 * {@code &k} (kódolt).</p>
 *
 * <p>A klasszikus kódolásban nincs záró tag, és egy színkód lenullázza a
 * stílusokat, ezért stílus megszűnésekor {@code &r} áll, majd újra kiírjuk a
 * még érvényes színt és stílusokat.</p>
 */
public final class LegacyText {
    /** A kimenetben használt jelölő; a játékban {@code §} is elfogadott. */
    public static final char MARKER = '&';

    private LegacyText() {
    }

    private record Segment(String text, Style style) {
    }

    /** A formázott szöveget {@code &} kódos stringgé alakítja. */
    public static String of(Text text) {
        return of(text, MARKER);
    }

    /** A formázott szöveget a megadott jelölővel ({@code &} vagy {@code §}) írja ki. */
    public static String of(Text text, char marker) {
        if (text == null) return "";

        List<Segment> segments = new ArrayList<>();
        text.visit((style, asString) -> {
            if (!asString.isEmpty()) segments.add(new Segment(asString, style));
            return Optional.empty();
        }, Style.EMPTY);

        StringBuilder out = new StringBuilder();
        Style previous = Style.EMPTY;

        for (Segment segment : segments) {
            Style style = segment.style();
            out.append(transition(previous, style, marker));
            out.append(segment.text());
            previous = style;
        }

        return out.toString();
    }

    /**
     * Az előző stílusból az újba váltáshoz szükséges kódok. Üres string, ha a
     * stílus nem változott.
     */
    private static String transition(Style from, Style to, char marker) {
        boolean stylesChanged = from.isBold() != to.isBold()
                || from.isItalic() != to.isItalic()
                || from.isStrikethrough() != to.isStrikethrough()
                || from.isUnderlined() != to.isUnderlined()
                || from.isObfuscated() != to.isObfuscated();
        boolean colorChanged = !sameColor(from.getColor(), to.getColor());

        // Nincs változás: nem kell kód.
        if (!stylesChanged && !colorChanged) return "";

        StringBuilder out = new StringBuilder();
        boolean hadFormatting = from.getColor() != null || hasStyle(from);

        // A stílusokat csak a &r tudja levenni, utána a színt és a maradó
        // stílusokat újra ki kell írni. Az első szakasznál nincs mit törölni.
        if (stylesChanged && hadFormatting) {
            out.append(marker).append('r');
        }

        textColor(out, to.getColor(), marker);
        styleCodes(out, to, marker);
        return out.toString();
    }

    private static boolean hasStyle(Style style) {
        return style.isBold() || style.isItalic() || style.isStrikethrough()
                || style.isUnderlined() || style.isObfuscated();
    }

    /** A szín kódja: névvel ellátott színnél a saját kód, különben {@code &#rrggbb}. */
    private static void textColor(StringBuilder out, TextColor color, char marker) {
        if (color == null) return;

        Formatting named = namedFormatting(color);
        if (named != null) {
            out.append(marker).append(named.getCode());
            return;
        }

        out.append(marker).append('#').append(String.format("%06X", color.getRgb()));
    }

    /** A szín kódja akkor is, ha a szín nem változott (a {@code &r} után kell). */
    private static void styleCodes(StringBuilder out, Style style, char marker) {
        if (style.isObfuscated()) out.append(marker).append('k');
        if (style.isBold()) out.append(marker).append('l');
        if (style.isStrikethrough()) out.append(marker).append('m');
        if (style.isUnderlined()) out.append(marker).append('n');
        if (style.isItalic()) out.append(marker).append('o');
    }

    /** A színhez tartozó névvel ellátott {@link Formatting}, vagy null. */
    private static Formatting namedFormatting(TextColor color) {
        String name = color.getName();
        if (name != null) {
            Formatting formatting = Formatting.byName(name);
            if (formatting != null && formatting.getColorValue() != null) return formatting;
        }

        // A RGB-ből készült színeknek nincs nevük, ezért a vanilla palettán
        // visszakeressük: a #55FFFF inkább &b legyen, mint &#55FFFF, mert a
        // régebbi pluginok csak a paletta kódjait ismerik.
        int rgb = color.getRgb();
        for (Formatting formatting : Formatting.values()) {
            Integer value = formatting.getColorValue();
            if (value != null && value == rgb) return formatting;
        }
        return null;
    }

    private static boolean sameColor(TextColor a, TextColor b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        return a.getRgb() == b.getRgb();
    }
}
