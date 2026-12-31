package me.Gabix.ui;

import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Interface typeface, picked on the theme screen and applied to every menu text.
 *
 * <p>Besides the vanilla font there are four bundled TrueType faces (Barlow,
 * Barlow Semi Condensed, IBM Plex Mono and Carlito, a Calibri lookalike for a
 * Word-like face), shipped as font definitions under the {@code mvp} namespace. The chosen font is applied by styling the
 * {@link Text} node with its identifier, so the vanilla text renderer draws the
 * right glyphs and every width measurement follows the same face.</p>
 */
public final class UiFont {

    /** Config values; index 0 is the bundled vanilla font (no styling at all). */
    public static final String[] IDS = {"default", "modern", "condensed", "mono", "word"};
    /** Names shown on the theme screen. */
    public static final String[] LABELS = {"Alap", "Modern", "Keskeny", "G\u00e9pi", "Calibri"};

    /**
     * Font identifiers for the non-default faces; entry 0 has no identifier.
     * Each row holds one variant per GUI scale tier: the base definition
     * (oversample 2), the _s3 variant (oversample 3) and the _s4 variant
     * (oversample 4). A TrueType raster is size * oversample pixels, so
     * matching oversample to the GUI scale keeps the glyph quad at 1:1 device
     * pixels instead of magnifying a 24 px raster on GUI scale 3 and 4.
     */
    private static final Identifier[][] FONTS = {
            {null, null, null},
            {
                    new Identifier("mvp", "ui_modern"),
                    new Identifier("mvp", "ui_modern_s3"),
                    new Identifier("mvp", "ui_modern_s4"),
            },
            {
                    new Identifier("mvp", "ui_condensed"),
                    new Identifier("mvp", "ui_condensed_s3"),
                    new Identifier("mvp", "ui_condensed_s4"),
            },
            {
                    new Identifier("mvp", "ui_mono"),
                    new Identifier("mvp", "ui_mono_s3"),
                    new Identifier("mvp", "ui_mono_s4"),
            },
            {
                    new Identifier("mvp", "ui_word"),
                    new Identifier("mvp", "ui_word_s3"),
                    new Identifier("mvp", "ui_word_s4"),
            },
    };

    /** Last GUI scale seen and its tier, so the per-text path only compares a double. */
    private static double cachedScale = -1.0;
    private static int cachedTier;

    private UiFont() {
    }

    /**
     * GUI scale tier: 0 = 2x raster (scale 1-2), 1 = 3x raster (scale 3),
     * 2 = 4x raster (scale 4 and above). Measured once per frame path through
     * the cached window scale, so nothing is allocated or reloaded at runtime.
     */
    private static int tier() {
        MinecraftClient client = MinecraftClient.getInstance();
        double scale = client != null && client.getWindow() != null
                ? client.getWindow().getScaleFactor() : 2.0;
        if (scale != cachedScale) {
            cachedScale = scale;
            cachedTier = scale >= 3.5 ? 2 : scale >= 2.5 ? 1 : 0;
        }
        return cachedTier;
    }

    /** Identifier of face {@code idx} for the current GUI scale tier. */
    private static Identifier fontId(int idx) {
        return FONTS[idx][tier()];
    }

    /** Identifier of the vanilla font, the implicit font of every unstyled text. */
    private static final Identifier VANILLA = new Identifier("minecraft", "default");

    /**
     * Alias font that renders the vanilla glyphs, used for the "Alap" preview
     * label. {@code Style#getFont()} reports {@code minecraft:default} for
     * unstyled text as well, so the preview needs a distinct identifier to stay
     * untouched by {@link #apply(Text)}.
     */
    private static final Identifier SAMPLE_VANILLA = new Identifier("mvp", "ui_default");

    /** Number of selectable fonts. */
    public static int count() {
        return IDS.length;
    }

    /** Index of the chosen font in {@link #IDS}. */
    public static int index() {
        return indexOf(ConfigStore.get());
    }

    /** Index of the font chosen in {@code config}, falling back to 0. */
    public static int indexOf(StorageConfig config) {
        String value = config != null ? config.uiFont : null;
        if (value != null) {
            for (int i = 0; i < IDS.length; i++) {
                if (IDS[i].equals(value)) return i;
            }
        }
        return 0;
    }

    /** Config value of the chosen font. */
    public static String id() {
        return IDS[index()];
    }

    /** Display name of the chosen font. */
    public static String label() {
        return LABELS[index()];
    }

    /**
     * Text drawn in the face at {@code idx}.
     *
     * <p>The style carries an explicit font, so the picker buttons show every
     * option in its own typeface regardless of which one is currently active.</p>
     */
    public static Text sample(int idx, String text) {
        MutableText node = Text.literal(text == null ? "" : text);
        if (idx >= 0 && idx < FONTS.length) {
            node.setStyle(Style.EMPTY.withFont(idx == 0 ? SAMPLE_VANILLA : fontId(idx)));
        }
        return node;
    }

    /** True when the vanilla font is active and nothing has to be styled. */
    public static boolean isDefault() {
        return index() == 0;
    }

    /**
     * Applies the chosen font to a text node.
     *
     * <p>Default leaves the node untouched. A node that already carries an
     * explicit font keeps it, which is how the theme screen previews each face
     * in its own picker button, whatever is selected.</p>
     */
    public static Text apply(Text text) {
        if (text == null) return null;
        // Style#getFont() returns minecraft:default instead of null for unstyled
        // text, so only a different identifier counts as an explicit choice.
        Identifier current = text.getStyle().getFont();
        if (current != null && !VANILLA.equals(current)) return text;
        int idx = index();
        if (idx == 0) return text;
        MutableText copy = text.copy();
        Style style = copy.getStyle();
        if (style.isBold()) {
            // The bundled TTF faces ship one cut only. Vanilla's fake bold
            // draws every glyph twice, 1 px apart; on the small captions the
            // two passes show as a hollow, outlined letter, so bold is dropped
            // for TTF text and the regular cut is drawn solid.
            style = style.withBold(false);
        }
        copy.setStyle(style.withFont(fontId(idx)));
        return copy;
    }

    /** Styled node for a plain string. */
    public static Text literal(String text) {
        return apply(Text.literal(text == null ? "" : text));
    }

    /** Width of a string in the chosen font. */
    public static int width(TextRenderer font, String text) {
        return font.getWidth(literal(text));
    }

    /** Width of a text node in the chosen font. */
    public static int width(TextRenderer font, Text text) {
        return font.getWidth(apply(text));
    }

    /** Longest prefix of {@code text} that fits {@code maxWidth} in the chosen font. */
    public static String trim(TextRenderer font, String text, int maxWidth) {
        if (text == null || maxWidth <= 0) return "";
        if (width(font, text) <= maxWidth) return text;
        int lo = 0, hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (width(font, text.substring(0, mid)) <= maxWidth) lo = mid;
            else hi = mid - 1;
        }
        return text.substring(0, lo);
    }

    /** Fits a string to a pixel width in the chosen font, ending in dots. */
    public static String fit(TextRenderer font, String text, int maxWidth) {
        if (text == null || maxWidth <= 0) return "";
        if (width(font, text) <= maxWidth) return text;
        int dots = width(font, "...");
        if (maxWidth <= dots + 4) return trim(font, text, maxWidth);
        String head = trim(font, text, maxWidth - dots);
        int end = head.length();
        while (end > 0 && head.charAt(end - 1) == 32) end--;
        return head.substring(0, end) + "...";
    }
}
