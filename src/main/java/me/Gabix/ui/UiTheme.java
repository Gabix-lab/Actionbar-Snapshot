package me.Gabix.ui;

import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;

/**
 * Colours, spacing and radii shared by every configuration screen.
 *
 * <p>Before this class each screen carried its own literals: a dozen different
 * panel alphas, three tab heights and per-row background colours typed at every
 * {@code fillBg} call. The result read as a wall of unrelated stripes. Here the
 * values live in one place and are derived from the shared config, so the HUD
 * menu and the optimizer menu always look like the same program, and the theme
 * screen can repaint both without either of them knowing about it.</p>
 *
 * <p>Surfaces are layered rather than flat: {@link #window()} is the plate
 * everything sits on, {@link #chrome()} is the header/footer strip inside it,
 * {@link #sunken()} is a field cut into it and {@link #row(int, float)} is a
 * card on top. Four levels is enough to give depth without a shader.</p>
 *
 * <p>The class is a pile of static helpers on purpose: rows are drawn inside
 * {@code ElementListWidget} entries that never see a screen instance, so a
 * theme object would have to be threaded through every constructor.</p>
 */
public final class UiTheme {

    /**
     * Fallback accent, also the first swatch on the theme screen. It is the
     * icon gradient's blue-violet midpoint lifted just enough to keep accent
     * text legible on the dark panels.
     */
    public static final int DEFAULT_ACCENT = 0xFF5E6BFF;

    /** Preset swatches offered by the theme screen, led by the icon palette. */
    public static final int[] ACCENT_PRESETS = {
            0xFF5E6BFF, // icon blend (default)
            0xFF4669E1, // icon blue
            0xFF5051CB, // icon midpoint
            0xFF5B38B5, // icon violet
            0xFF2BD9C4, // teal
            0xFF59D96B, // green
            0xFFFFC24B, // amber
            0xFFFF5C7A, // rose
    };

    /** Corner radii. Cards stay sharper than the window so they read as layers. */
    public static final int RADIUS_WINDOW = 8;
    public static final int RADIUS_CARD = 7;
    public static final int RADIUS_CONTROL = 4;

    /**
     * Dimmest and brightest panel alpha, reached at 40 % and 100 % opacity.
     *
     * <p>The floor used to be 0x74, which is 45 %: on a bright biome or a lit
     * build the cards turned into tinted glass and the row text had almost no
     * surface to sit on. 0x9E still lets the world show through - that is the
     * point of the opacity slider - while every surface stays dark enough for
     * white and secondary text to keep its contrast at any setting.</p>
     */
    private static final int ALPHA_MIN = 0x9E;
    private static final int ALPHA_MAX = 0xF4;

    /** Row top that the list widget is currently hovering, or -1. */
    private static int hoverRowTop = -1;

    private UiTheme() {
    }

    private static StorageConfig config() {
        StorageConfig live = ConfigStore.get();
        return live != null ? live : StorageConfig.defaults();
    }

    // ------------------------------------------------------------------
    // Settings
    // ------------------------------------------------------------------

    /** Accent used for switches, sliders and the active sidebar item. */
    public static int accent() {
        int value = config().uiAccent;
        return (value & 0xFF000000) == 0xFF000000 ? value : DEFAULT_ACCENT;
    }

    /** Accent with a custom alpha, for fills and borders. */
    public static int accentAlpha(int alpha) {
        return withAlpha(accent(), alpha);
    }

    /** Accent washed into a surface, used behind the active sidebar entry. */
    public static int accentSoft(int alpha) {
        return withAlpha(accent() & 0xFFFFFF, alpha);
    }

    public static boolean animations() {
        return config().uiAnimations;
    }

    /**
     * Row slot height in pixels, gap included.
     *
     * <p>A row is a free-standing card, so the slot is taller than the card:
     * {@link #cardBody(int)} subtracts the gap. The list widget needs the slot
     * before any row exists, so it is read once per menu build.</p>
     */
    public static int rowHeight() {
        switch (config().uiDensity) {
            case 0:
                return 31;
            case 2:
                return 41;
            default:
                return 36;
        }
    }

    /** Empty space between two cards. */
    public static int cardGap() {
        switch (config().uiDensity) {
            case 0:
                return 5;
            case 2:
                return 9;
            default:
                return 7;
        }
    }

    /** Visible card height inside a row slot. */
    public static int cardBody(int rowHeight) {
        return Math.max(18, rowHeight - cardGap());
    }

    /** Height of the badge on the left of a card. */
    public static int cardBadge() {
        switch (config().uiDensity) {
            case 0:
                return 16;
            case 2:
                return 20;
            default:
                return 18;
        }
    }

    /** Kept for callers that ask for the spacing by the old name. */
    public static int rowSpacing() {
        return cardGap();
    }

    // ------------------------------------------------------------------
    // Surfaces
    // ------------------------------------------------------------------

    /** Alpha of every panel, driven by the opacity slider. */
    private static int panelAlpha() {
        int percent = Math.max(40, Math.min(100, config().uiPanelOpacity));
        return ALPHA_MIN + (ALPHA_MAX - ALPHA_MIN) * (percent - 40) / 60;
    }

    /** The plate the whole menu sits on. */
    public static int window() {
        return withAlpha(0xFF14171F, panelAlpha());
    }

    /** Sidebar strip inside the window, a touch lighter than the base plate. */
    public static int sidebar() {
        return withAlpha(0xFF111420, Math.min(0xFF, panelAlpha() + 0x06));
    }

    /** Header and footer strips. */
    public static int chrome() {
        return withAlpha(0xFF181C25, panelAlpha());
    }

    /** Generic panel, kept for the screens that only need one level. */
    public static int panel() {
        return withAlpha(0xFF14171F, panelAlpha());
    }

    /** Slightly lighter panel for inset areas such as the search bar. */
    public static int panelRaised() {
        return withAlpha(0xFF1E2330, panelAlpha());
    }

    /** A field cut into the surface: darker than the plate it sits on. */
    public static int sunken() {
        return withAlpha(0xFF0E1117, Math.min(0xFF, panelAlpha() + 0x10));
    }

    public static int panelBorder() {
        return 0x33FFFFFF;
    }

    /** Hairline between the sidebar and the content. */
    public static int divider() {
        return 0x1FFFFFFF;
    }

    /** Border of a raised card, brighter than a divider. */
    public static int cardBorder() {
        return 0x24FFFFFF;
    }

    public static int textPrimary() {
        return 0xFFF2F5FA;
    }

    public static int textSecondary() {
        return 0xFF98A2B3;
    }

    public static int textMuted() {
        return 0xFF6B7686;
    }

    public static int textDisabled() {
        return 0xFF4B5462;
    }

    // ------------------------------------------------------------------
    // Rows
    // ------------------------------------------------------------------

    /**
     * Row background: the row's own section colour, heavily darkened and mixed
     * into the panel colour.
     *
     * <p>Rows used to be painted with their section colour at 0x44 alpha, which
     * made a list of forty rows look like a paint chart. Keeping only a trace of
     * the hue in the fill and putting the colour into a 3 px stripe keeps the
     * grouping readable without the noise.</p>
     *
     * <p>{@code hover} is a 0..1 blend rather than a flag so the row can fade in
     * under the cursor instead of switching on.</p>
     */
    public static int row(int tint, float hover) {
        float mix = 0.11f + 0.09f * Math.max(0.0f, Math.min(1.0f, hover));
        int base = blend(0xFF12151C, tint & 0xFFFFFF, mix);
        int alpha = panelAlpha() + (int) (0x0A * hover);
        return withAlpha(base, Math.min(0xFF, alpha));
    }

    /** Backwards-compatible flag form. */
    public static int row(int tint, boolean hovered) {
        return row(tint, hovered ? 1.0f : 0.0f);
    }

    /** The stripe down the left edge of a row. */
    public static int rowStripe(int tint, float hover) {
        return withAlpha(tint & 0xFFFFFF, 0xC0 + (int) (0x3F * Math.max(0.0f, Math.min(1.0f, hover))));
    }

    public static int rowStripe(int tint) {
        return rowStripe(tint, 0.0f);
    }

    /** Row border: barely visible at rest, accent-tinted under the cursor. */
    public static int rowBorder(float hover) {
        if (hover <= 0.01f) return cardBorder();
        return blend(cardBorder(), accent() & 0xFFFFFF, 0.55f * Math.min(1.0f, hover)) | 0x44000000;
    }

    // ------------------------------------------------------------------
    // Cards
    // ------------------------------------------------------------------

    /**
     * Top of a card surface.
     *
     * <p>Cards fall off vertically: the top is lifted towards the card's own
     * section colour and the bottom sinks back into the plate. That is what makes
     * a stack of rows read as separate objects instead of a striped table, and
     * it costs one extra colour per row because the whole surface is still
     * painted with a single rounded gradient.</p>
     */
    public static int cardTop(int tint, float hover) {
        float h = Math.max(0.0f, Math.min(1.0f, hover));
        int base = blend(0xFF252B3A, tint & 0xFFFFFF, 0.09f + 0.07f * h);
        int alpha = panelAlpha() + (int) (0x0C * h);
        return withAlpha(base, Math.min(0xFF, alpha));
    }

    /** Bottom of a card surface: darker than the top, so the edge reads. */
    public static int cardBottom(int tint, float hover) {
        float h = Math.max(0.0f, Math.min(1.0f, hover));
        int base = blend(0xFF171C27, tint & 0xFFFFFF, 0.04f + 0.05f * h);
        int alpha = panelAlpha() + (int) (0x06 * h);
        return withAlpha(base, Math.min(0xFF, alpha));
    }

    /** Hairline around a card: crisp at rest, accent-tinted under the cursor. */
    public static int cardEdge(float hover) {
        float h = Math.max(0.0f, Math.min(1.0f, hover));
        int edge = blend(0xFFFFFFFF, accent() & 0xFFFFFF, 0.55f * h);
        return withAlpha(edge, 0x2A + (int) (0x3E * h));
    }

    /** Plate behind the small glyph badge on the left of a card. */
    public static int cardBadge(int tint, float hover) {
        float h = Math.max(0.0f, Math.min(1.0f, hover));
        int base = blend(0xFF232A36, tint & 0xFFFFFF, 0.45f + 0.20f * h);
        return withAlpha(base, 0x5A + (int) (0x40 * h));
    }

    /** The accent mark drawn inside a card badge. */
    public static int cardBadgeMark(int tint, float hover) {
        float h = Math.max(0.0f, Math.min(1.0f, hover));
        return withAlpha(tint & 0xFFFFFF, 0xB4 + (int) (0x4B * h));
    }

    /** Section header plate: flatter and darker than a row. */
    public static int sectionPlate(int tint) {
        return withAlpha(blend(0xFF0E1117, tint & 0xFFFFFF, 0.08f), panelAlpha());
    }

    /** Hint rows are quieter than settings, so they get no stripe. */
    public static int hintPlate() {
        return withAlpha(blend(0xFF0E1117, 0xFF7C8AA0, 0.06f), panelAlpha());
    }

    // ------------------------------------------------------------------
    // Hover tracking
    // ------------------------------------------------------------------

    /**
     * Tells the rows which one the mouse is over.
     *
     * <p>The list widget knows the hovered row index, but each row draws itself
     * and the shared {@code fillBg} helper has no access to the entry's hover
     * flag. Publishing the row's top coordinate here lets the helper answer the
     * question without changing the signature used by a hundred row classes.</p>
     */
    public static void setHoveredRowTop(int top) {
        hoverRowTop = top;
    }

    public static boolean isHoveredRow(int rowTop) {
        return rowTop == hoverRowTop;
    }

    /**
     * Eased 0..1 hover strength for the row starting at {@code rowTop}.
     *
     * <p>Keyed by the row's own top coordinate, so the row the cursor left fades
     * out while the one it entered fades in, and both animations run at once
     * without any per-entry state.</p>
     */
    public static float hoverStrength(int rowTop) {
        return UiAnim.towards("row:" + rowTop, isHoveredRow(rowTop));
    }

    public static void clearHover() {
        hoverRowTop = -1;
    }

    // ------------------------------------------------------------------
    // Colour maths
    // ------------------------------------------------------------------

    /** Multiplies a colour's alpha by the opening fade, so panels appear. */
    public static int fade(int color) {
        int alpha = (int) ((color >>> 24) * UiAnim.appear());
        return withAlpha(color, alpha);
    }

    public static int blend(int from, int to, float amount) {
        float t = Math.max(0.0f, Math.min(1.0f, amount));
        int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static int withAlpha(int color, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0xFFFFFF);
    }

    /** {@code #RRGGBB}, for the theme screen's swatch tooltips. */
    public static String hex(int color) {
        return String.format(java.util.Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }
}
