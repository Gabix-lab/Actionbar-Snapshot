package me.Gabix.ui;

import me.Gabix.core.GuiCompat;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?} else {
import net.minecraft.client.util.math.MatrixStack;
//?}

/**
 * One full-width setting row, used inside an opened section.
 *
 * <p>The grid keeps its 4:3 section cards, but once a section is open its
 * settings read as a list: a compact surface per row, a tinted lead pill on
 * the left, the title (and optional explanation) beside it and the controls
 * right-aligned. Same surface, border and hover treatment as {@link UiCard},
 * scaled down so a whole section fits on screen without scrolling.</p>
 */
public final class UiRow {

    /** Corner radius of a row plate. */
    public static final int RADIUS = 5;
    /** Left inset of the title, leaving room for the lead pill and reset chip. */
    public static final int LEAD = 22;
    /** Right inset of the control strip. */
    public static final int RIGHT = 8;
    /** Gap between two rows. */
    public static final int GAP = 3;

    private static final int SURFACE_TOP = 0xFF22262C;
    private static final int SURFACE_BOTTOM = 0xFF1C2026;

    private UiRow() {
    }

    /** Height of a setting row, following the density setting. */
    public static int height() {
        return Math.max(24, UiTheme.rowHeight() - 5);
    }

    /** Top of the row title; centred alone or above the explanation line. */
    public static int titleY(int y, int h, boolean sub) {
        return y + (h - (sub ? 18 : 8)) / 2;
    }

    /** Top of the explanation line under the title. */
    public static int subY(int y, int h, boolean sub) {
        return titleY(y, h, sub) + 10;
    }

    //? if >=1.20 {
    /*private static DrawContext ctx;

    public static void frame(DrawContext m, int x, int y, int w, int h, int tint, float hover) {
        ctx = m;
        drawFrame(x, y, w, h, tint, hover);
    }

    public static void accent(DrawContext m, int x, int y, int h, int tint) {
        ctx = m;
        drawAccent(x, y, h, tint);
    }
    *///?} else {
    private static MatrixStack ctx;

    public static void frame(MatrixStack m, int x, int y, int w, int h, int tint, float hover) {
        ctx = m;
        drawFrame(x, y, w, h, tint, hover);
    }

    public static void accent(MatrixStack m, int x, int y, int h, int tint) {
        ctx = m;
        drawAccent(x, y, h, tint);
    }
    //?}

    private static void drawFrame(int x, int y, int w, int h, int tint, float hover) {
        float hov = Math.max(0f, Math.min(1f, hover));
        int top = UiTheme.blend(SURFACE_TOP, tint & 0xFFFFFF, 0.05f + 0.04f * hov);
        int bottom = UiTheme.blend(SURFACE_BOTTOM, tint & 0xFFFFFF, 0.03f + 0.04f * hov);
        UiDraw.card(ctx, x, y, w, h, RADIUS,
                UiTheme.fade(UiTheme.withAlpha(top, 0xEB)),
                UiTheme.fade(UiTheme.withAlpha(bottom, 0xEB)));
        UiDraw.outline(ctx, x, y, w, h, RADIUS,
                UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, (int) (0x24 + 0x19 * hov))));
    }

    private static void drawAccent(int x, int y, int h, int tint) {
        int ph = Math.max(8, Math.min(14, h - 12));
        int col = UiTheme.withAlpha(UiTheme.blend(tint, 0xFFFFFFFF, 0.15f), 0xC0);
        UiDraw.panel(ctx, x + 9, y + (h - ph) / 2, 2, ph, 1, UiTheme.fade(col));
    }
}
