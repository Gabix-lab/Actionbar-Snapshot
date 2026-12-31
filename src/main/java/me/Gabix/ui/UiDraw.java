package me.Gabix.ui;

import me.Gabix.core.GuiCompat;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?} else {
import net.minecraft.client.util.math.MatrixStack;
//?}

/**
 * Rounded rectangles, soft shadows and gradients, drawn as three bands plus
 * four pre-baked corners.
 *
 * <h2>Why the shape is split up</h2>
 *
 * <p>A rounded box has a flat middle and four corner arcs. The middle is a
 * rectangle, so it can be filled directly; only the arcs need curve work. The
 * arcs are rasterised once into a small texture ({@link UiRound}) and then
 * blitted, one call per corner. A whole card is therefore about seven draw
 * calls instead of one call per row of the corner.</p>
 *
 * <h2>Why that matters</h2>
 *
 * <p>An earlier version walked every row of every shape and emitted one fill
 * each. Measured on a 1.20.1 client, a menu of 2,930 fills took 7.3 ms of the
 * frame, and a control experiment showed the cost is the call, not the area:
 * 360 full-width strips cost 0.54 ms while one full-screen fill cost 0.015 ms.
 * Baking the arcs and cutting the row walk is what took the menu from ~2,900
 * calls and 7.3 ms to a few hundred calls and about 1 ms.</p>
 *
 * <h2>Where the flush goes</h2>
 *
 * <p>On 1.20 the context buffers quads and submits them on request. A blit is
 * drawn immediately, so {@link GuiCompat#tex} submits the pending batch first;
 * otherwise the tint that belongs to the blit would also colour the shapes
 * queued before it. Everything painted before the widgets is submitted by one
 * explicit {@code draw()} at the end of the background pass, which happens
 * before the list enables its scissor.</p>
 */
public final class UiDraw {
    private UiDraw() {
    }

    private static int clampRadius(int w, int h, int radius) {
        return Math.max(0, Math.min(radius, Math.min(w, h) / 2));
    }

    /** Straight RGBA blend; the menu only mixes opaque and fully transparent. */
    private static int mix(int a, int b, float f) {
        int aa = (a >>> 24) & 0xFF;
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int ca = Math.round(aa + (ba - aa) * f);
        int cr = Math.round(ar + (br - ar) * f);
        int cg = Math.round(ag + (bg - ag) * f);
        int cb = Math.round(ab + (bb - ab) * f);
        return (ca << 24) | (cr << 16) | (cg << 8) | cb;
    }

    /** Left or right edge of corner {@code c}: 0 and 2 are left, 1 and 3 right. */
    private static int cornerX(int c, int x, int w, int r) {
        return (c & 1) == 0 ? x : x + w - r;
    }

    /** Top or bottom edge of corner {@code c}: 0 and 1 are top, 2 and 3 bottom. */
    private static int cornerY(int c, int y, int h, int r) {
        return (c >> 1) == 0 ? y : y + h - r;
    }

    /**
     * Alpha below which a corner is no longer blitted from the baked texture.
     *
     * <p>The vanilla {@code position_tex_color} shader multiplies the baked
     * coverage by the vertex tint and discards every fragment whose result is
     * below 0.1. With a translucent tint that is the whole corner: a panel
     * drawn at 6 % white keeps its three rectangular body bands and loses the
     * four arcs, which reads as a plus sign (the search clear chip), and faint
     * outlines lose their corners too. Vanilla shaders are left untouched so
     * shader packs keep working; below this alpha the corners are rasterised
     * as one fill per row instead, and {@code position_color} discards only at
     * alpha == 0, so the tint survives intact.</p>
     */
    private static final int TEX_ALPHA_MIN = 0x80;

    private static boolean soft(int color) {
        return (color >>> 24) < TEX_ALPHA_MIN;
    }

    /**
     * Coverage of logical pixel (i, j) in a corner piece, measured inward from
     * the piece's outer edges: kind 0 filled quarter disc, 1 one-pixel ring,
     * 2 chamfer. Mirrors the bake in {@link UiRound} in logical pixels.
     */
    private static double cornerCoverage(int radius, int i, int j, int kind) {
        int hits = 0;
        for (int sy = 0; sy < 3; sy++) {
            for (int sx = 0; sx < 3; sx++) {
                double px = i + (sx + 0.5) / 3.0;
                double py = j + (sy + 0.5) / 3.0;
                double d = Math.hypot(px - radius, py - radius);
                boolean inside = kind == 0 ? d <= radius
                        : kind == 1 ? d >= radius - 1.0 && d <= radius
                        : px + py >= radius;
                if (inside) hits++;
            }
        }
        return hits / 9.0;
    }

    private static void softCorner(int radius, int corner, int x, int y, int color, int kind) {
        for (int j = 0; j < radius; j++) {
            int sy = (corner >> 1) == 0 ? y + j : y + radius - 1 - j;
            softRow(radius, corner, x, sy, j, color, kind);
        }
    }

    /** Gradient variant: each corner row takes the body colour at its height. */
    private static void softCardCorner(int radius, int corner, int x, int y, int shapeY,
                                       int top, int bottom, float span) {
        for (int j = 0; j < radius; j++) {
            int sy = (corner >> 1) == 0 ? y + j : y + radius - 1 - j;
            int rowColor = mix(top, bottom, (sy - shapeY + 0.5f) / span);
            softRow(radius, corner, x, sy, j, rowColor, 0);
        }
    }

    private static void softRow(int radius, int corner, int x, int sy, int j, int color, int kind) {
        boolean ring = kind == 1;
        int first = 0;
        while (first < radius && cornerCoverage(radius, first, j, kind) < (ring ? 0.03 : 0.5)) {
            first++;
        }
        if (first >= radius) return;
        int last = radius - 1;
        if (ring) {
            while (last > first && cornerCoverage(radius, last, j, kind) <= 0.03) {
                last--;
            }
        }
        // Mean coverage over the span: keeps the row's total weight close to
        // the baked piece while still drawing it in a single fill.
        double sum = 0.0;
        for (int i = first; i <= last; i++) {
            sum += cornerCoverage(radius, i, j, kind);
        }
        int alpha = (int) Math.round((color >>> 24) * sum / (last - first + 1));
        if (alpha <= 0) return;
        int tint = (Math.min(255, alpha) << 24) | (color & 0xFFFFFF);
        int sx0 = (corner & 1) == 0 ? x + first : x + radius - 1 - last;
        int sx1 = (corner & 1) == 0 ? x + last + 1 : x + radius - first;
        fill(sx0, sy, sx1, sy + 1, tint);
    }

    // ------------------------------------------------------------------
    // Shapes. Written once; the primitives below carry the version split.
    // ------------------------------------------------------------------

    private static void panel(int x, int y, int w, int h, int radius, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        int r = clampRadius(w, h, radius);
        if (r <= 1) {
            fill(x, y, x + w, y + h, color);
            return;
        }
        // Preferred path: one quad, arc cut by the signed-distance shader.
        if (sdf(x, y, w, h, r, 0, color, color, false)) return;
        // Fallback: middle band full height, then the two side bands between the
        // corner rows. The four corners are the only curved pixels.
        fill(x + r, y, x + w - r, y + h, color);
        fill(x, y + r, x + r, y + h - r, color);
        fill(x + w - r, y + r, x + w, y + h - r, color);
        boolean soft = soft(color);
        for (int c = 0; c < 4; c++) {
            int cx = cornerX(c, x, w, r);
            int cy = cornerY(c, y, h, r);
            if (soft) softCorner(r, c, cx, cy, color, 0);
            else tex(r, c, false, cx, cy, color);
        }
    }

    /**
     * A card: a vertical gradient body plus four rounded corners.
     *
     * <p>A blit carries one flat tint, so a corner painted with a single colour
     * cannot follow the body's gradient. With a 7 px radius that is a visible
     * step: the top of the arc stays too bright while its bottom goes too dark.
     * A corner is therefore blitted in two halves - the upper half of the piece
     * at the gradient value of the upper band, the lower half at its own - which
     * halves the error and makes the arc read as part of one surface.</p>
     *
     * <p>Both halves come from the same baked texture, so this costs two extra
     * blits per card and only when the gradient is actually strong enough to
     * see. A near-flat card keeps the single blit.</p>
     */
    private static void card(int x, int y, int w, int h, int radius, int top, int bottom) {
        if (w <= 0 || h <= 0) return;
        int r = clampRadius(w, h, radius);
        if (r <= 1) {
            grad(x, y, x + w, y + h, top, bottom);
            return;
        }
        // One SDF quad: the vertex colours carry the gradient through the arc.
        if (sdf(x, y, w, h, r, 0, top, bottom, false)) return;
        float span = Math.max(1, h - 1);
        grad(x + r, y, x + w - r, y + h, top, bottom);
        // The side bands only cover the rows between the corners, so they get
        // the colours the full gradient has at those two heights.
        int bandTop = mix(top, bottom, r / span);
        int bandBottom = mix(top, bottom, (h - r) / span);
        grad(x, y + r, x + r, y + h - r, bandTop, bandBottom);
        grad(x + w - r, y + r, x + w, y + h - r, bandTop, bandBottom);

        // A difference below this is under one colour step per half and cannot
        // be seen, so the cheaper single blit is used.
        boolean split = Math.abs((top >>> 16 & 0xFF) - (bottom >>> 16 & 0xFF)) > 10
                || Math.abs((top >>> 8 & 0xFF) - (bottom >>> 8 & 0xFF)) > 10
                || Math.abs((top & 0xFF) - (bottom & 0xFF)) > 10;
        boolean soft = soft(top) || soft(bottom);
        int half = r / 2;
        for (int c = 0; c < 4; c++) {
            int cx = cornerX(c, x, w, r);
            int cy = cornerY(c, y, h, r);
            if (soft) {
                softCardCorner(r, c, cx, cy, y, top, bottom, span);
                continue;
            }
            if (!split || half <= 0) {
                tex(r, c, false, cx, cy, mix(top, bottom, (cy - y + r * 0.5f) / span));
                continue;
            }
            int upperRows = half;
            int lowerRows = r - half;
            int upper = mix(top, bottom, (cy - y + upperRows * 0.5f) / span);
            int lower = mix(top, bottom, (cy - y + upperRows + lowerRows * 0.5f) / span);
            texPart(r, c, cx, cy, 0, upperRows, upper);
            texPart(r, c, cx, cy + upperRows, upperRows, lowerRows, lower);
        }
    }

    private static void outline(int x, int y, int w, int h, int radius, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        int r = clampRadius(w, h, radius);
        if (r <= 1) {
            fill(x, y, x + w, y + 1, color);
            fill(x, y + h - 1, x + w, y + h, color);
            fill(x, y + 1, x + 1, y + h - 1, color);
            fill(x + w - 1, y + 1, x + w, y + h - 1, color);
            return;
        }
        if (sdf(x, y, w, h, r, 1, color, color, false)) return;
        // Four straight edges, then the four ring pieces of the arcs.
        fill(x + r, y, x + w - r, y + 1, color);
        fill(x + r, y + h - 1, x + w - r, y + h, color);
        fill(x, y + r, x + 1, y + h - r, color);
        fill(x + w - 1, y + r, x + w, y + h - r, color);
        boolean soft = soft(color);
        for (int c = 0; c < 4; c++) {
            int cx = cornerX(c, x, w, r);
            int cy = cornerY(c, y, h, r);
            if (soft) softCorner(r, c, cx, cy, color, 1);
            else tex(r, c, true, cx, cy, color);
        }
    }

    /**
     * A rectangle with 45 degree cut corners: the shape of the reference
     * switch. Same three bands plus four baked pieces as {@link #panel}.
     */
    private static void chamferShape(int x, int y, int w, int h, int cut, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        int c = Math.max(0, Math.min(cut, Math.min(w, h) / 2));
        if (c <= 1) {
            fill(x, y, x + w, y + h, color);
            return;
        }
        if (sdf(x, y, w, h, c, 0, color, color, true)) return;
        fill(x + c, y, x + w - c, y + h, color);
        fill(x, y + c, x + c, y + h - c, color);
        fill(x + w - c, y + c, x + w, y + h - c, color);
        boolean soft = soft(color);
        for (int k = 0; k < 4; k++) {
            int cx = cornerX(k, x, w, c);
            int cy = cornerY(k, y, h, c);
            if (soft) softCorner(c, k, cx, cy, color, 2);
            else texChamfer(c, k, cx, cy, color);
        }
    }

    private static void shadowShape(int x, int y, int w, int h, int radius, int strength) {
        // Three offset plates instead of a blur: one spread outwards, two
        // stacked under the panel. A real blur would need a framebuffer pass
        // per frame, and the menu has to stay cheap.
        int spread = Math.max(1, strength);
        panel(x - spread, y - spread + 2, w + spread * 2, h + spread * 2, radius + spread,
                (0x0A + strength * 2) << 24);
        panel(x - 1, y + 1, w + 2, h + 2, radius + 1, 0x1E000000);
        panel(x, y + 2, w, h, radius, 0x3A000000);
    }

    // ------------------------------------------------------------------
    // Public entry points and the three drawing primitives, per version.
    // ------------------------------------------------------------------

    //? if >=1.20 {
    /*private static DrawContext ctx;

    public static void panel(DrawContext m, int x, int y, int w, int h, int radius, int color) {
        ctx = m;
        panel(x, y, w, h, radius, color);
    }

    public static void card(DrawContext m, int x, int y, int w, int h, int radius, int top, int bottom) {
        ctx = m;
        card(x, y, w, h, radius, top, bottom);
    }

    public static void chamfer(DrawContext m, int x, int y, int w, int h, int cut, int color) {
        ctx = m;
        chamferShape(x, y, w, h, cut, color);
    }

    private static void texChamfer(int size, int corner, int x, int y, int color) {
        GuiCompat.tex(ctx, UiRound.chamfer(size), x, y,
                UiRound.u(size, corner), UiRound.chamferV(size, corner),
                size, size, UiRound.src(size), UiRound.src(size),
                UiRound.texW(size), UiRound.texH(size), color);
    }

    public static void outline(DrawContext m, int x, int y, int w, int h, int radius, int color) {
        ctx = m;
        outline(x, y, w, h, radius, color);
    }

    public static void shadow(DrawContext m, int x, int y, int w, int h, int radius, int strength) {
        if (w <= 0 || h <= 0 || strength <= 0) return;
        ctx = m;
        shadowShape(x, y, w, h, radius, strength);
    }

    public static void gradient(DrawContext m, int x, int y, int w, int h, int top, int bottom) {
        if (w <= 0 || h <= 0) return;
        ctx = m;
        grad(x, y, x + w, y + h, top, bottom);
    }

    // Sideways ramp in one quad: the hero bloom and the list fades use it.
    public static void hgradient(DrawContext m, int x, int y, int w, int h, int left, int right) {
        if (w <= 0 || h <= 0) return;
        ctx = m;
        GuiCompat.fillGradientH(ctx, x, y, x + w, y + h, left, right);
    }
    // Sideways ramp clipped to a rounded box: the hero bloom then follows the
    // card's arcs and edges instead of leaving square seams inside them.
    public static void hgradientRounded(DrawContext m, int x, int y, int w, int h, int radius,
                                        int left, int right) {
        if (w <= 0 || h <= 0) return;
        ctx = m;
        hgradientRoundedShape(x, y, w, h, radius, left, right);
    }

    private static void hgradientRoundedShape(int x, int y, int w, int h, int radius,
                                              int left, int right) {
        if ((left >>> 24) == 0 && (right >>> 24) == 0) return;
        int r = clampRadius(w, h, radius);
        if (r <= 1) {
            GuiCompat.fillGradientH(ctx, x, y, x + w, y + h, left, right);
            return;
        }
        if (sdfH(x, y, w, h, r, left, right)) return;
        // Fallback without the shader: keep clear of the left-hand arcs.
        GuiCompat.fillGradientH(ctx, x + r, y, x + w, y + h, left, right);
    }

    private static boolean sdfH(int x, int y, int w, int h, float radius, int left, int right) {
        return GuiCompat.roundedRectH(ctx, x, y, w, h, radius, left, right);
    }

    private static void fill(int x1, int y1, int x2, int y2, int color) {
        GuiCompat.fill(ctx, x1, y1, x2, y2, color);
    }

    private static void grad(int x1, int y1, int x2, int y2, int top, int bottom) {
        GuiCompat.fillGradient(ctx, x1, y1, x2, y2, top, bottom);
    }

    // Shader-accurate rounded shape; false when the program is unavailable.
    private static boolean sdf(int x, int y, int w, int h, float radius, float thickness,
                               int top, int bottom, boolean chamfer) {
        return GuiCompat.roundedRect(ctx, x, y, w, h, radius, thickness, top, bottom, chamfer);
    }

    private static void tex(int radius, int corner, boolean ring, int x, int y, int color) {
        GuiCompat.tex(ctx, UiRound.id(radius), x, y,
                UiRound.u(radius, corner), UiRound.v(radius, corner, ring),
                radius, radius, UiRound.src(radius), UiRound.src(radius),
                UiRound.texW(radius), UiRound.texH(radius), color);
    }

    // Part of a corner piece: rows logical pixels starting rowOffset down
    // the baked piece, drawn at x/y. Both the destination size and the source
    // rect are logical pixels and scaled back up to texels here, so the caller
    // never deals with the baked resolution.
    private static void texPart(int radius, int corner, int x, int y,
                                int rowOffset, int rows, int color) {
        if (rows <= 0) return;
        GuiCompat.tex(ctx, UiRound.id(radius), x, y,
                UiRound.u(radius, corner),
                UiRound.v(radius, corner, false) + rowOffset * UiRound.SCALE,
                radius, rows, UiRound.src(radius), rows * UiRound.SCALE,
                UiRound.texW(radius), UiRound.texH(radius), color);
    }
    *///?} else {
    private static MatrixStack ctx;

    public static void panel(MatrixStack m, int x, int y, int w, int h, int radius, int color) {
        ctx = m;
        panel(x, y, w, h, radius, color);
    }

    // A rounded card whose surface falls off from top to bottom.
    public static void card(MatrixStack m, int x, int y, int w, int h, int radius, int top, int bottom) {
        ctx = m;
        card(x, y, w, h, radius, top, bottom);
    }

    public static void chamfer(MatrixStack m, int x, int y, int w, int h, int cut, int color) {
        ctx = m;
        chamferShape(x, y, w, h, cut, color);
    }

    private static void texChamfer(int size, int corner, int x, int y, int color) {
        GuiCompat.tex(ctx, UiRound.chamfer(size), x, y,
                UiRound.u(size, corner), UiRound.chamferV(size, corner),
                size, size, UiRound.src(size), UiRound.src(size),
                UiRound.texW(size), UiRound.texH(size), color);
    }

    public static void outline(MatrixStack m, int x, int y, int w, int h, int radius, int color) {
        ctx = m;
        outline(x, y, w, h, radius, color);
    }

    public static void shadow(MatrixStack m, int x, int y, int w, int h, int radius, int strength) {
        if (w <= 0 || h <= 0 || strength <= 0) return;
        ctx = m;
        shadowShape(x, y, w, h, radius, strength);
    }

    public static void gradient(MatrixStack m, int x, int y, int w, int h, int top, int bottom) {
        if (w <= 0 || h <= 0) return;
        ctx = m;
        grad(x, y, x + w, y + h, top, bottom);
    }

    // Sideways ramp in one quad: the hero bloom and the list fades use it.
    public static void hgradient(MatrixStack m, int x, int y, int w, int h, int left, int right) {
        if (w <= 0 || h <= 0) return;
        ctx = m;
        GuiCompat.fillGradientH(ctx, x, y, x + w, y + h, left, right);
    }
    // Sideways ramp clipped to a rounded box: the hero bloom then follows the
    // card's arcs and edges instead of leaving square seams inside them.
    public static void hgradientRounded(MatrixStack m, int x, int y, int w, int h, int radius,
                                        int left, int right) {
        if (w <= 0 || h <= 0) return;
        ctx = m;
        hgradientRoundedShape(x, y, w, h, radius, left, right);
    }

    private static void hgradientRoundedShape(int x, int y, int w, int h, int radius,
                                              int left, int right) {
        if ((left >>> 24) == 0 && (right >>> 24) == 0) return;
        int r = clampRadius(w, h, radius);
        if (r <= 1) {
            GuiCompat.fillGradientH(ctx, x, y, x + w, y + h, left, right);
            return;
        }
        if (sdfH(x, y, w, h, r, left, right)) return;
        // Fallback without the shader: keep clear of the left-hand arcs.
        GuiCompat.fillGradientH(ctx, x + r, y, x + w, y + h, left, right);
    }

    private static boolean sdfH(int x, int y, int w, int h, float radius, int left, int right) {
        return GuiCompat.roundedRectH(ctx, x, y, w, h, radius, left, right);
    }

    private static void fill(int x1, int y1, int x2, int y2, int color) {
        GuiCompat.fill(ctx, x1, y1, x2, y2, color);
    }

    private static void grad(int x1, int y1, int x2, int y2, int top, int bottom) {
        GuiCompat.fillGradient(ctx, x1, y1, x2, y2, top, bottom);
    }

    // Shader-accurate rounded shape; false when the program is unavailable.
    private static boolean sdf(int x, int y, int w, int h, float radius, float thickness,
                               int top, int bottom, boolean chamfer) {
        return GuiCompat.roundedRect(ctx, x, y, w, h, radius, thickness, top, bottom, chamfer);
    }

    private static void tex(int radius, int corner, boolean ring, int x, int y, int color) {
        GuiCompat.tex(ctx, UiRound.id(radius), x, y,
                UiRound.u(radius, corner), UiRound.v(radius, corner, ring),
                radius, radius, UiRound.src(radius), UiRound.src(radius),
                UiRound.texW(radius), UiRound.texH(radius), color);
    }

    // Part of a corner piece: rows logical pixels starting rowOffset down
    // the baked piece, drawn at x/y. Both the destination size and the source
    // rect are logical pixels and scaled back up to texels here, so the caller
    // never deals with the baked resolution.
    private static void texPart(int radius, int corner, int x, int y,
                                int rowOffset, int rows, int color) {
        if (rows <= 0) return;
        GuiCompat.tex(ctx, UiRound.id(radius), x, y,
                UiRound.u(radius, corner),
                UiRound.v(radius, corner, false) + rowOffset * UiRound.SCALE,
                radius, rows, UiRound.src(radius), rows * UiRound.SCALE,
                UiRound.texW(radius), UiRound.texH(radius), color);
    }
    //?}
}
