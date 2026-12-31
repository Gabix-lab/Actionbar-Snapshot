package me.Gabix.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * Pre-baked, anti-aliased edge pieces for {@link UiDraw}: rounded corners and
 * the 45 degree chamfers of the switch.
 *
 * <h2>Why this exists</h2>
 *
 * <p>Rounded rectangles used to be rasterised into one-pixel spans, which is
 * easy to read but costs one {@code fill} call per row. Measured on a 1.20.1
 * client, a full menu of 2,930 spans spent 7.3 ms of the frame, while the same
 * pixels drawn as a single quad cost 0.015 ms - the cost is the call, not the
 * area. A 60 px card was around 100 calls.</p>
 *
 * <p>So the edges are rasterised once into a texture and blitted afterwards.
 * A card becomes three fills plus four texture draws, and a chamfered box the
 * same.</p>
 *
 * <h2>Why the texture is supersampled</h2>
 *
 * <p>Baking at one texel per logical pixel was not enough: the client runs at
 * GUI scale 2, so a texel becomes a 2x2 block on screen and the arc reads as a
 * staircase. Every piece here is therefore baked at {@link #SCALE} times the
 * logical size and sampled with a linear filter, which turns the 4x texture back
 * into a smooth edge at any GUI scale. The pieces also get a transparent gutter,
 * so the linear filter never picks a colour from the neighbouring piece.</p>
 */
final class UiRound {

    /** Texels per logical pixel. Four keeps the arc smooth at GUI scale 2. */
    static final int SCALE = 4;
    /** Transparent gutter around every piece, in texels. */
    private static final int PAD = 2;
    /** Samples per texel side when the coverage is measured. */
    private static final int SAMPLES = 3;
    /** Rows of pieces in one texture: filled corners, rings, chamfers. */
    private static final int ROWS = 6;

    private static final Map<String, Identifier> CACHE = new HashMap<>();

    private UiRound() {
    }

    /** The texture holding the pieces for {@code radius}, baked on first use. */
    static Identifier id(int radius) {
        return texture("r" + radius, radius);
    }

    /** The texture holding the chamfer pieces for {@code size}, baked on first use. */
    static Identifier chamfer(int size) {
        return texture("c" + size, size);
    }

    private static Identifier texture(String key, int size) {
        MinecraftClient client = MinecraftClient.getInstance();
        Identifier known = CACHE.get(key);
        // F3+T clears the texture manager; the baked texture has to be rebuilt
        // or every edge turns into the missing-texture checkerboard.
        if (known != null && client != null && client.getTextureManager().getTexture(known) != null) {
            return known;
        }
        Identifier created = bake(key, size, client);
        CACHE.put(key, created);
        return created;
    }

    /** Texels along one side of a piece, gutter included. */
    private static int piece(int size) {
        return size * SCALE + PAD * 2;
    }

    static int texW(int size) {
        return pow2(2 * piece(size));
    }

    static int texH(int size) {
        return pow2(ROWS * piece(size));
    }

    /** Texel offset of corner {@code corner}; 0 is top-left, 3 bottom-right. */
    static float u(int size, int corner) {
        return (corner & 1) * piece(size) + PAD;
    }

    /**
     * Texel offset of corner {@code corner}. The ring pieces live in the two
     * rows below the filled corners, which is why a ring is shifted down by two
     * pieces.
     */
    static float v(int size, int corner, boolean ring) {
        return ((ring ? 2 : 0) + (corner >> 1)) * piece(size) + PAD;
    }

    /** Texel offset of the chamfer piece of a corner; the two rows at the bottom. */
    static float chamferV(int size, int corner) {
        return (4 + (corner >> 1)) * piece(size) + PAD;
    }

    /** Texels along one side of a piece, gutter excluded; the blit source size. */
    static int src(int size) {
        return size * SCALE;
    }

    private static int pow2(int value) {
        int p = 1;
        while (p < value) p <<= 1;
        return p;
    }

    private static Identifier bake(String key, int size, MinecraftClient client) {
        int width = texW(size);
        int height = texH(size);
        int side = piece(size);
        NativeImage image = new NativeImage(width, height, true);

        for (int corner = 0; corner < 4; corner++) {
            int ox = (corner & 1) * side;
            int oy = (corner >> 1) * side;
            for (int j = 0; j < size * SCALE; j++) {
                for (int i = 0; i < size * SCALE; i++) {
                    image.setColor(ox + PAD + i, oy + PAD + j,
                            argb(coverage(size, corner, i, j, false)));
                    image.setColor(ox + PAD + i, oy + 2 * side + PAD + j,
                            argb(coverage(size, corner, i, j, true)));
                    image.setColor(ox + PAD + i, oy + 4 * side + PAD + j,
                            argb(chamferCoverage(size, corner, i, j)));
                }
            }
        }

        Identifier identifier = new Identifier("mvp", "ui/edge_v3_" + key);
        NativeImageBackedTexture texture = new NativeImageBackedTexture(image);
        if (client == null) {
            texture.close();
            return identifier;
        }
        client.getTextureManager().registerTexture(identifier, texture);
        // Registering only stores the texture; the image reaches the GPU on the
        // first bind, and until then the sampler reads whatever the texture
        // object happens to hold - which showed up as bright garbage blocks in
        // each corner. Uploading here fixes it once, at bake time, instead of
        // paying a bind per blit on every frame.
        texture.upload();
        // Set after the upload so the filter is applied to the real texture.
        // Linear, or the 4x detail baked above would be thrown away again.
        texture.setFilter(true, false);
        return identifier;
    }

    /**
     * Coverage of one baked texel of a corner: the filled quarter disc, or the
     * one-pixel ring hugging its arc.
     *
     * <p>The arc is a circle of the given radius centred on the corner of the
     * square that points at the middle of the shape, so the filled part is the
     * quarter nearest that centre. Everything is measured in logical pixels even
     * though the grid is finer, which is what makes the pieces interchangeable
     * between radii.</p>
     */
    private static double coverage(int radius, int corner, int i, int j, boolean ring) {
        double cx = (corner & 1) == 0 ? radius : 0.0;
        double cy = (corner >> 1) == 0 ? radius : 0.0;
        int hits = 0;
        for (int sy = 0; sy < SAMPLES; sy++) {
            for (int sx = 0; sx < SAMPLES; sx++) {
                double px = (i + (sx + 0.5) / SAMPLES) / SCALE;
                double py = (j + (sy + 0.5) / SAMPLES) / SCALE;
                double d = Math.hypot(px - cx, py - cy);
                if (ring ? (d >= radius - 1.0 && d <= radius) : (d <= radius)) hits++;
            }
        }
        return hits / (double) (SAMPLES * SAMPLES);
    }

    /**
     * Coverage of one baked texel of a chamfer: the part of the square that is
     * inside the 45 degree cut, i.e. on the circular side of the diagonal.
     */
    private static double chamferCoverage(int size, int corner, int i, int j) {
        int hits = 0;
        for (int sy = 0; sy < SAMPLES; sy++) {
            for (int sx = 0; sx < SAMPLES; sx++) {
                double px = (i + (sx + 0.5) / SAMPLES) / SCALE;
                double py = (j + (sy + 0.5) / SAMPLES) / SCALE;
                double ax = (corner & 1) == 0 ? px : size - px;
                double ay = (corner >> 1) == 0 ? py : size - py;
                if (ax + ay >= size) hits++;
            }
        }
        return hits / (double) (SAMPLES * SAMPLES);
    }

    /** White with the sampled coverage in the alpha channel, ready for tinting. */
    private static int argb(double coverage) {
        int alpha = (int) Math.round(Math.max(0.0, Math.min(1.0, coverage)) * 255.0);
        return (alpha << 24) | 0x00FFFFFF;
    }
}
