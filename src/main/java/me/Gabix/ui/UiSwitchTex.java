package me.Gabix.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Baked sprites for the chamfered ON / OFF switch.
 *
 * <p>The reference sheet draws the switch in CSS: a 144x40 track with 5 px cut
 * corners and a 3 px padding around a {@code #34383b} well with an inset
 * shadow, plus a 94x40 thumb carrying a 3 px rim and an 88x34 body with 3 px
 * cut corners. The menu draws the same switch at 0.4x that size (58x16): 2 px
 * outer cut, 1 px border, a 38 px thumb and a 36x14 body.</p>
 *
 * <h2>Uniform border</h2>
 *
 * <p>The inner contour is the outer one pushed inwards by exactly the border
 * thickness, corners included: on a 45 degree chamfer a 1 px border needs the
 * inner cut to grow by {@code 2 - sqrt(2)} px, otherwise the diagonal part of
 * the border would only be {@code 1 / sqrt(2)} px thick and the corner would
 * read as a notch. So the shapes are evaluated in floating point logical
 * pixels rather than snapped to the integer grid.</p>
 *
 * <p>Rounding every piece to whole pixels with {@code fill} would lose the
 * edge anti-aliasing, so the shapes are rasterised once at four texels per
 * logical pixel and blitted afterwards: the track with its well and inset
 * shadow in its real colours, the white thumb rim and the white thumb body,
 * the last two tinted per frame so their colours can cross-fade. A whole
 * switch costs three texture draws plus the caption.</p>
 */
final class UiSwitchTex {

    /** Logical size of the switch track. */
    static final int W = 58;
    static final int H = 16;
    /** Cut of the 45 degree corners (5 px on the 144 px reference). */
    static final double CUT = 2.0;
    /** Border thickness between the track frame and the well, and between the thumb rim and body. */
    static final double BORDER = 1.0;
    /**
     * Cut of the inner well and thumb body corners: the outer cut shrunk by
     * {@code BORDER * (2 - sqrt(2))}, so the diagonal border is exactly
     * {@link #BORDER} thick like the straight sides.
     */
    static final double INNER_CUT = CUT - BORDER * (2.0 - Math.sqrt(2.0));
    /** Width of the sliding thumb (94 on the 144 px reference). */
    static final int THUMB_W = 38;
    /** Body sprite size: the thumb minus the border on every side. */
    static final double BODY_W = THUMB_W - 2.0 * BORDER;
    static final double BODY_H = H - 2.0 * BORDER;

    /** Texels per logical pixel. */
    private static final int SCALE = 4;
    /** Transparent gutter in texels around each sprite, so the filter never bleeds. */
    private static final int GUTTER = 2;
    /** Square sprite atlas side, in texels. */
    private static final int TEX = 256;
    /** Samples per texel side when the coverage is measured. */
    private static final int SAMPLES = 3;

    private static final int TRACK_V = GUTTER;
    private static final int THUMB_V = TRACK_V + H * SCALE + GUTTER * 2;
    private static final int BODY_V = THUMB_V + H * SCALE + GUTTER * 2;

    // Reference palette, straight from the sheet's CSS.
    private static final int FRAME = 0xFF5B6063;
    private static final int WELL = 0xFF34383B;
    /** rgba(0, 0, 0, 0.35) of the inset shadow. */
    private static final double SHADOW = 0.35;

    private static Identifier cached;

    private UiSwitchTex() {
    }

    /** The baked atlas, rebuilt when the texture manager has dropped it (F3+T). */
    static Identifier texture() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (cached != null && client != null && client.getTextureManager().getTexture(cached) != null) {
            return cached;
        }
        Identifier created = bake(client);
        cached = created;
        return created;
    }

    static int tex() { return TEX; }
    static float u() { return GUTTER; }
    static float trackV() { return TRACK_V; }
    static float thumbV() { return THUMB_V; }
    static float bodyV() { return BODY_V; }
    static int trackSrcW() { return W * SCALE; }
    static int trackSrcH() { return H * SCALE; }
    static int thumbSrcW() { return THUMB_W * SCALE; }
    static int thumbSrcH() { return H * SCALE; }
    static int bodySrcW() { return THUMB_W * SCALE; }
    static int bodySrcH() { return H * SCALE; }

    private static Identifier bake(MinecraftClient client) {
        NativeImage image = new NativeImage(TEX, TEX, true);
        bakeTrack(image, GUTTER, TRACK_V);
        // Rim: the full thumb outline. Body: the same outline pushed inwards
        // by the border on all sides, drawn in its own full-size sprite so both
        // blit at the same rectangle and only the texture alpha differs.
        bakeShape(image, GUTTER, THUMB_V, 0, 0, THUMB_W, H, CUT);
        bakeShape(image, GUTTER, BODY_V, BORDER, BORDER, BODY_W, BODY_H, INNER_CUT);

        Identifier id = new Identifier("mvp", "ui/switch_v1");
        NativeImageBackedTexture texture = new NativeImageBackedTexture(image);
        if (client == null) {
            texture.close();
            return id;
        }
        client.getTextureManager().registerTexture(id, texture);
        // Upload at bake time: registering only stores the texture, and until
        // the upload the sampler would read uninitialised GPU memory.
        texture.upload();
        texture.setFilter(true, false);
        return id;
    }

    /**
     * The track: {@code #5b6063} frame, {@code #34383b} well and the inset
     * shadow along the top of the well ({@code inset 0 2px 4px rgba(0,0,0,.35)},
     * scaled to 0.4x: about one dark logical pixel fading over the next).
     */
    private static void bakeTrack(NativeImage image, int ox, int oy) {
        final int w = W * SCALE;
        final int h = H * SCALE;
        final int wr = (WELL >> 16) & 0xFF;
        final int wg = (WELL >> 8) & 0xFF;
        final int wb = WELL & 0xFF;
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                double r = 0, g = 0, b = 0, inside = 0;
                for (int sy = 0; sy < SAMPLES; sy++) {
                    for (int sx = 0; sx < SAMPLES; sx++) {
                        double px = (i + (sx + 0.5) / SAMPLES) / SCALE;
                        double py = (j + (sy + 0.5) / SAMPLES) / SCALE;
                        if (!inChamfer(px, py, 0, 0, W, H, CUT)) continue;
                        int cr = (FRAME >> 16) & 0xFF;
                        int cg = (FRAME >> 8) & 0xFF;
                        int cb = FRAME & 0xFF;
                        if (inChamfer(px, py, BORDER, BORDER, W - 2.0 * BORDER, H - 2.0 * BORDER, INNER_CUT)) {
                            double d = py - BORDER;
                            double t = Math.max(0.0, Math.min(1.0, 1.0 - d / 1.8));
                            double shade = SHADOW * t * t;
                            cr = (int) Math.round(wr * (1.0 - shade));
                            cg = (int) Math.round(wg * (1.0 - shade));
                            cb = (int) Math.round(wb * (1.0 - shade));
                        }
                        r += cr;
                        g += cg;
                        b += cb;
                        inside += 1.0;
                    }
                }
                if (inside <= 0) continue;
                int alpha = (int) Math.round(inside / (double) (SAMPLES * SAMPLES) * 255.0);
                int red = (int) Math.round(r / inside);
                int green = (int) Math.round(g / inside);
                int blue = (int) Math.round(b / inside);
                // NativeImage stores colour words as little-endian ABGR, so the
                // red byte goes last.
                image.setColor(ox + i, oy + j,
                        (clamp(alpha) << 24) | (clamp(blue) << 16) | (clamp(green) << 8) | clamp(red));
            }
        }
    }

    /**
     * A white chamfered rectangle whose coverage goes into the alpha channel,
     * ready for tinting. The rectangle may be inset inside the sprite: its
     * logical origin is {@code (x0, y0)} inside a {@code THUMB_W x H} sprite.
     */
    private static void bakeShape(NativeImage image, int ox, int oy,
                                  double x0, double y0, double w, double h, double cut) {
        for (int j = 0; j < H * SCALE; j++) {
            for (int i = 0; i < THUMB_W * SCALE; i++) {
                int hits = 0;
                for (int sy = 0; sy < SAMPLES; sy++) {
                    for (int sx = 0; sx < SAMPLES; sx++) {
                        double px = (i + (sx + 0.5) / SAMPLES) / SCALE;
                        double py = (j + (sy + 0.5) / SAMPLES) / SCALE;
                        if (inChamfer(px, py, x0, y0, w, h, cut)) hits++;
                    }
                }
                if (hits == 0) continue;
                int alpha = (int) Math.round(hits / (double) (SAMPLES * SAMPLES) * 255.0);
                image.setColor(ox + i, oy + j, (clamp(alpha) << 24) | 0x00FFFFFF);
            }
        }
    }

    /** True when the point is inside a rectangle whose four corners are cut at 45 degrees. */
    private static boolean inChamfer(double px, double py, double x, double y,
                                     double w, double h, double cut) {
        double lx = px - x;
        double ly = py - y;
        if (lx < 0 || ly < 0 || lx > w || ly > h) return false;
        if (cut <= 0) return true;
        if (lx + ly < cut) return false;
        if ((w - lx) + ly < cut) return false;
        if (lx + (h - ly) < cut) return false;
        return (w - lx) + (h - ly) >= cut;
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
