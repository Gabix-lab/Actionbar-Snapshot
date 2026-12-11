package me.Gabix.developer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A szerver MOTD-jét MiniMessage formátumban másolja a vágólapra, a színekkel
 * és stílusokkal együtt, pl.
 * {@code <bold><#55ffff>ᴡᴏᴏᴅ<#00a8a8>ᴄʀᴀꜰᴛ }.
 *
 * <p>A színek hex kódok ({@code <#rrggbb>}), a stílusok a MiniMessage tagek
 * ({@code <bold>}, {@code <italic>}, {@code <strikethrough>},
 * {@code <underlined>}, {@code <obfuscated>}). Ha egy szakasz színe megszűnik,
 * {@code <reset>} állítja vissza az alapszínt, majd újra megnyitja a még
 * aktív stílusokat.</p>
 *
 * <p>Fejlesztői eszköz: csak a developer settings bekapcsolásakor érhető el.</p>
 */
public final class MotdClipboard {
    private MotdClipboard() {
    }

    /** Egy szövegdarab a rá érvényes stílussal. */
    private record Segment(String text, Style style) {
    }

    /** A szerver MOTD-jét másolja a vágólapra, és visszaadja a másolt szöveget. */
    public static String copy(MinecraftClient client, ServerInfo server) {
        Text motd = server.label != null ? server.label : Text.literal(server.name);
        String mini = miniMessageString(motd);
        client.keyboard.setClipboard(mini);
        return mini;
    }

    /** A formázott szöveget MiniMessage stringgé alakítja. */
    public static String miniMessageString(Text text) {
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
            if (!sameStyle(previous, style)) {
                appendTransition(out, previous, style);
                previous = style;
            }
            out.append(escape(segment.text()));
        }

        return out.toString();
    }

    private static boolean sameStyle(Style a, Style b) {
        return sameColor(a.getColor(), b.getColor())
                && a.isBold() == b.isBold()
                && a.isItalic() == b.isItalic()
                && a.isStrikethrough() == b.isStrikethrough()
                && a.isUnderlined() == b.isUnderlined()
                && a.isObfuscated() == b.isObfuscated();
    }

    private static boolean sameColor(TextColor a, TextColor b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        return a.getRgb() == b.getRgb();
    }

    /**
     * Átmenetet ír ki az előző és az új stílus között: előbb lezárja a
     * megszűnő stílusokat, színtelenedésnél {@code <reset>}-et és az aktív
     * stílusok újranyitását használja, különben megnyitja az új stílusokat
     * és kiírja az új hex színt.
     */
    private static void appendTransition(StringBuilder out, Style from, Style to) {
        // Megszűnő stílusok lezárása (fordított sorrendben).
        if (from.isObfuscated() && !to.isObfuscated()) out.append("</obfuscated>");
        if (from.isUnderlined() && !to.isUnderlined()) out.append("</underlined>");
        if (from.isStrikethrough() && !to.isStrikethrough()) out.append("</strikethrough>");
        if (from.isItalic() && !to.isItalic()) out.append("</italic>");
        if (from.isBold() && !to.isBold()) out.append("</bold>");

        TextColor fromColor = from.getColor();
        TextColor toColor = to.getColor();

        if (toColor == null && fromColor != null) {
            // A <reset> mindent töröl, ezért az aktív stílusokat újra kell nyitni.
            out.append("<reset>");
            appendOpenings(out, to, true, Style.EMPTY);
            return;
        }

        String openings = styleOpenings(to, from);
        String colorTag = toColor != null && !sameColor(fromColor, toColor)
                ? "<#" + String.format("%06x", toColor.getRgb()) + ">"
                : "";

        // Színváltásnál a szín áll elöl (pl. <#555555><strikethrough>), egyébként
        // a stílusok (pl. <bold><#55ffff>), ahogy a szerver MOTD-ja is kinéz.
        if (!colorTag.isEmpty() && fromColor != null) {
            out.append(colorTag).append(openings);
        } else {
            out.append(openings).append(colorTag);
        }
    }

    /** A {@code to}-ban aktív, de a {@code from}-ban még nem aktív stílusok nyitó tagjei. */
    private static String styleOpenings(Style to, Style from) {
        StringBuilder out = new StringBuilder();
        if (to.isBold() && !from.isBold()) out.append("<bold>");
        if (to.isItalic() && !from.isItalic()) out.append("<italic>");
        if (to.isStrikethrough() && !from.isStrikethrough()) out.append("<strikethrough>");
        if (to.isUnderlined() && !from.isUnderlined()) out.append("<underlined>");
        if (to.isObfuscated() && !from.isObfuscated()) out.append("<obfuscated>");
        return out.toString();
    }

    private static void appendOpenings(StringBuilder out, Style style, boolean all, Style from) {
        if (style.isBold() && (all || !from.isBold())) out.append("<bold>");
        if (style.isItalic() && (all || !from.isItalic())) out.append("<italic>");
        if (style.isStrikethrough() && (all || !from.isStrikethrough())) out.append("<strikethrough>");
        if (style.isUnderlined() && (all || !from.isUnderlined())) out.append("<underlined>");
        if (style.isObfuscated() && (all || !from.isObfuscated())) out.append("<obfuscated>");
    }

    /** A MiniMessageben a {@code <} és a {@code \} speciális karakter, escape-eljük. */
    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("<", "\\<");
    }
}
