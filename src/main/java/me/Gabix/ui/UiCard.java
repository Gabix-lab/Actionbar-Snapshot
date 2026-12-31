package me.Gabix.ui;

import me.Gabix.core.GuiCompat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Text;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
*///?} else {
import net.minecraft.client.util.math.MatrixStack;
//?}

/**
 * The card from the reference "Mod Cards Grid", scaled to the GUI grid.
 *
 * <p>Flat surface {@code rgba(34,38,44,.92)}, 1 px border
 * {@code rgba(255,255,255,.14)} (brighter on hover), a soft drop shadow, a
 * centred stroke icon with the muted title under it, an action band
 * {@code rgba(45,50,58,.85)} between hairline separators carrying the tracked
 * {@code OPTIONS} label and the settings gear, and the full-width state band
 * along the bottom (drawn by {@link UiToggle#place(int, int, int)}).</p>
 *
 * <p>The drawing surface is stored in one field, like {@link UiDraw}, so the
 * implementation has a single copy while the public signatures carry the
 * version's context type.</p>
 */
public final class UiCard {

    /** Corner radius of a card (9 px in the reference; 4 px on the GUI grid). */
    public static final int RADIUS = 4;
    /** Reference height of the centred icon + title header. */
    public static final int HEADER_H = 45;
    /** Height of the caption band used by the compact setting rows. */
    public static final int BAND_H = 19;
    /** Side of the centred vector icon (38 px in the reference, at 0.4x). */
    public static final int ICON = 16;
    /** Scale of the card title. */
    public static final float TITLE_SCALE = 1.0f;
    /** Top of the title text inside the header (legacy constant). */
    public static final int TITLE_Y = 31;
    /** Height of a header that carries a subtitle under the title. */
    public static final int HEADER_SUB_H = 54;
    /** Top of the title in a tall header (legacy constant). */
    public static final int SUB_TITLE_Y = 28;
    /** Top of the subtitle line in a tall header. */
    public static final int SUB_Y = 41;
    /** Horizontal padding inside the card. */
    public static final int PAD = 8;
    /** Height of the OPTIONS + gear band (34 px in the reference; enlarged for readability). */
    public static final int ACTIONS_H = 20;
    /** Width of the gear column (48 px in the reference; enlarged along with the band). */
    public static final int GEAR_W = 26;
    /** Side of the gear icon inside the action band (16 px in the reference; enlarged along with the band). */
    public static final int GEAR_ICON = 12;

    /** Gap between the header icon and the title (12 px in the reference, at 0.4x). */
    private static final int ICON_GAP = 5;
    /** Horizontal header padding (16 px in the reference, at 0.4x). */
    private static final int HEADER_PAD_X = 6;
    /** Height of one text line at scale 1. */
    private static final int LINE_H = 8;

    // Reference palette: surface rgba(34,38,44,.92), bar rgba(45,50,58,.85),
    // title #9ba3ab, icon #d6dbe0, buttons #cfd5dc, hairline rgba(255,255,255,.08).
    private static final int SURFACE = 0x0022262C;
    private static final int BAR_COLOR = 0x002D323A;
    private static final int TITLE_COLOR = 0xFF9BA3AB;
    private static final int ICON_COLOR = 0xFFD6DBE0;
    private static final int BUTTON_COLOR = 0xFFCFD5DC;
    private static final int HAIRLINE = 0x14FFFFFF;
    /** 11 px CSS bold OPTIONS caption in the reference, scaled up with the taller band. */
    private static final float OPTIONS_SCALE = 0.75f;
    private static final int OPTIONS_TRACKING = 2;

    /** Bold single-glyph OPTIONS nodes, built once. */
    private static final Text[] OPTIONS = GuiCompat.tracked("OPTIONS");

    private UiCard() {
    }

    /** Top row of the action band inside a card of height {@code h} at {@code y}. */
    public static int actionsY(int y, int h) {
        return y + h - 1 - UiToggle.STATE_H - ACTIONS_H;
    }

    //? if >=1.20 {
    /*private static DrawContext ctx;

    public static void frame(DrawContext m, int x, int y, int w, int h, int tint, float hover) {
        ctx = m;
        drawFrame(x, y, w, h, hover);
    }

    public static void header(DrawContext m, int x, int y, int w, int h, int tint, String title) {
        ctx = m;
        drawHeader(x, y, w, h, tint, title);
    }

    public static void actions(DrawContext m, int x, int y, int w, int h,
                               float optionsHover, float gearHover) {
        ctx = m;
        drawActions(x, y, w, h, optionsHover, gearHover);
    }

    public static void centerText(DrawContext m, TextRenderer font, String text, int cx, int y, int color) {
        Text node = UiFont.literal(text);
        m.drawTextWithShadow(font, node, cx - font.getWidth(node) / 2, y, color);
    }

    public static void text(DrawContext m, TextRenderer font, String text, int x, int y, int color) {
        m.drawTextWithShadow(font, UiFont.literal(text), x, y, color);
    }
    *///?} else {
    private static MatrixStack ctx;

    public static void frame(MatrixStack m, int x, int y, int w, int h, int tint, float hover) {
        ctx = m;
        drawFrame(x, y, w, h, hover);
    }

    public static void header(MatrixStack m, int x, int y, int w, int h, int tint, String title) {
        ctx = m;
        drawHeader(x, y, w, h, tint, title);
    }

    public static void actions(MatrixStack m, int x, int y, int w, int h,
                               float optionsHover, float gearHover) {
        ctx = m;
        drawActions(x, y, w, h, optionsHover, gearHover);
    }

    public static void centerText(MatrixStack m, TextRenderer font, String text, int cx, int y, int color) {
        Text node = UiFont.literal(text);
        font.drawWithShadow(m, node, cx - font.getWidth(node) / 2, y, color);
    }

    public static void text(MatrixStack m, TextRenderer font, String text, int x, int y, int color) {
        font.drawWithShadow(m, UiFont.literal(text), x, y, color);
    }
    //?}

    private static void drawFrame(int x, int y, int w, int h, float hover) {
        float hov = Math.max(0f, Math.min(1f, hover));
        // box-shadow: 0 8px 24px rgba(0,0,0,.35) becomes the cheap plate shadow.
        UiDraw.shadow(ctx, x, y + 2, w, h, RADIUS, 2);
        UiDraw.panel(ctx, x, y, w, h, RADIUS,
                UiTheme.fade(UiTheme.withAlpha(SURFACE, 0xEB)));
        UiDraw.outline(ctx, x, y, w, h, RADIUS,
                UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, (int) (0x24 + 0x19 * hov))));
    }

    private static void drawHeader(int x, int y, int w, int h, int tint, String title) {
        int areaTop = y + 1;
        int areaBottom = actionsY(y, h);
        int areaH = Math.max(0, areaBottom - areaTop);
        int contentH = ICON + ICON_GAP + LINE_H;
        int top = areaTop + Math.max(0, (areaH - contentH) / 2);

        int side = w >= 44 ? ICON : Math.max(10, w - 16);
        int ix = x + (w - side) / 2;
        UiGlyph.draw(ctx, UiGlyph.forTint(tint), ix, top + (ICON - side) / 2,
                side, UiTheme.fade(ICON_COLOR));
        if (title == null || title.isEmpty()) return;

        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        float scale = TITLE_SCALE;
        int avail = Math.max(8, w - 2 - HEADER_PAD_X * 2);
        int maxLabel = Math.max(4, (int) (avail / scale));
        String label = title;
        if (UiFont.width(font, label) > maxLabel) {
            int dots = UiFont.width(font, "..");
            int budget = Math.max(0, maxLabel - dots);
            label = UiFont.trim(font, label, budget) + "..";
        }
        int cy = top + ICON + ICON_GAP + 4;
        GuiCompat.drawCenteredFlat(font, ctx, UiFont.literal(label),
                x + w / 2.0f, cy, UiTheme.fade(TITLE_COLOR), scale);
    }

    private static void drawActions(int x, int y, int w, int h,
                                    float optionsHover, float gearHover) {
        if (w <= 2) return;
        int x1 = x + 1;
        int x2 = x + w - 1;
        int y1 = actionsY(y, h);
        int y2 = y1 + ACTIONS_H;

        int line = UiTheme.fade(HAIRLINE);
        GuiCompat.fill(ctx, x1, y1, x2, y2, UiTheme.fade(UiTheme.withAlpha(BAR_COLOR, 0xD9)));
        GuiCompat.fill(ctx, x1, y1, x2, y1 + 1, line);
        GuiCompat.fill(ctx, x1, y2 - 1, x2, y2, line);

        int divX = x + w - 1 - GEAR_W;
        int innerTop = y1 + 1;
        int innerBottom = y2 - 1;
        if (divX > x1) GuiCompat.fill(ctx, divX, innerTop, divX + 1, innerBottom, line);

        float oh = Math.max(0f, Math.min(1f, optionsHover));
        float gh = Math.max(0f, Math.min(1f, gearHover));
        if (oh > 0.004f) {
            GuiCompat.fill(ctx, x1, innerTop, divX, innerBottom,
                    UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, (int) (0x0F * oh))));
        }
        if (gh > 0.004f) {
            GuiCompat.fill(ctx, divX + 1, innerTop, x2, innerBottom,
                    UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, (int) (0x0F * gh))));
        }

        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        int span = divX - x1;
        if (span > 4) {
            int natural = GuiCompat.trackedWidth(font, OPTIONS, OPTIONS_TRACKING);
            // The bundled TTF faces are 12 px already (the reference caption is
            // ~11.5 px): draw them at natural size so the glyph raster maps 1:1
            // to the framebuffer at GUI scale 2, and only shrink when the band
            // is too narrow. The vanilla bitmap keeps the reference scale.
            float scale = UiFont.isDefault() ? OPTIONS_SCALE : 1.0f;
            float maxW = span - 4;
            if (natural > 0 && natural * scale > maxW) scale = Math.max(0.25f, maxW / natural);
            int col = UiTheme.blend(BUTTON_COLOR, 0xFFFFFFFF, oh);
            GuiCompat.drawTrackedCentered(font, ctx, OPTIONS,
                    (x1 + divX) / 2.0f, y1 + ACTIONS_H / 2.0f,
                    UiTheme.fade(col), scale, OPTIONS_TRACKING);
        }

        int gearSpan = x2 - (divX + 1);
        int gear = Math.max(4, Math.min(GEAR_ICON, Math.min(ACTIONS_H - 4, gearSpan - 2)));
        int gx = divX + 1 + (gearSpan - gear) / 2;
        int gy = y1 + (ACTIONS_H - gear) / 2;
        int gearCol = UiTheme.blend(BUTTON_COLOR, 0xFFFFFFFF, gh);
        UiGlyph.draw(ctx, UiGlyph.GEAR, gx, gy, gear, UiTheme.fade(gearCol));
    }
}
