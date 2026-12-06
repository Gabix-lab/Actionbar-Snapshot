package me.Gabix.recording;

import org.jcodec.common.model.ColorSpace;
import org.jcodec.common.model.Picture;

/**
 * Converts a captured frame to the YUV420J picture the H.264 encoder wants.
 *
 * <p>Frames are converted as soon as they leave the capture queue, because the
 * raw RGBA buffer is four bytes per pixel while the picture is one and a half.
 * Holding a whole group of pictures for the parallel encoders is what costs
 * memory, so converting early roughly halves it, and the RGBA buffer goes back
 * to the pool at once.</p>
 *
 * <p>Rows arrive bottom-up from OpenGL; when the sizes differ a box filter
 * averages the source pixels that fall into each target pixel, so the result is
 * both upright and downscaled in a single pass.</p>
 *
 * <h2>Colour range</h2>
 *
 * <p>This is the part that decides whether the recording looks right in a
 * player. The H.264 encoder adds 128 to every plane byte before writing it, so
 * a value of {@code v} here ends up in the bitstream as {@code v + 128}. The
 * bitstream carries no colour range flag (JCodec writes no VUI), and every
 * standard player then assumes <em>limited</em> range: luma 16..235 and chroma
 * 16..240, stretched back to 0..255 for display.</p>
 *
 * <p>Writing full-range planes, which is what a plain RGB conversion produces,
 * therefore gets stretched a second time and the picture comes out washed or,
 * with saturated colours, visibly shifted. The values below are computed so
 * that after the encoder's {@code +128} the bitstream holds proper limited-range
 * samples, which the player expands back to exactly the original colours.</p>
 *
 * <p>The matrix follows the resolution, matching what players assume when the
 * bitstream says nothing: BT.601 below 720 lines, BT.709 from 720 up. Using the
 * wrong one does not change brightness but shifts hues, which is why a 1080p
 * capture needs BT.709 even though the same code is right for 480p.</p>
 *
 * <p>One instance belongs to one thread and reuses its scratch pixel array.</p>
 */
final class YuvFrameConverter {

    // Fixed point, 16 fractional bits.
    private static final int ONE = 1 << 16;

    private final int srcWidth;
    private final int srcHeight;
    private final int dstWidth;
    private final int dstHeight;
    private final int[] rgb;

    /**
     * Luma and chroma weights. The luma sum is 219/255 of the RGB weights, so a
     * white pixel maps to 219, and {@link #lumaOffset} moves that to 16..235.
     * Chroma weights sum to zero, so the offset alone lands grey on 128.
     */
    private final int lumaR;
    private final int lumaG;
    private final int lumaB;
    private final int lumaOffset;
    private final int cbR;
    private final int cbG;
    private final int cbB;
    private final int crR;
    private final int crG;
    private final int crB;

    YuvFrameConverter(int srcWidth, int srcHeight, int dstWidth, int dstHeight) {
        this.srcWidth = srcWidth;
        this.srcHeight = srcHeight;
        this.dstWidth = dstWidth;
        this.dstHeight = dstHeight;
        this.rgb = new int[dstWidth * dstHeight];

        // HD and up uses BT.709, everything smaller BT.601, which is the split
        // players apply when the stream does not say.
        boolean hd = dstHeight >= 720;

        int lr, lg, lb;
        int ur, ug, ub;
        int vr, vg, vb;
        if (hd) {
            // BT.709: Y = 0.2126 R + 0.7152 G + 0.0722 B
            lr = 11966;
            lg = 40254;
            lb = 4064;
            ur = -6596;
            ug = -22189;
            ub = 28784;
            vr = 28784;
            vg = -26145;
            vb = -2639;
        } else {
            // BT.601: Y = 0.299 R + 0.587 G + 0.114 B
            lr = 16829;
            lg = 33039;
            lb = 6416;
            ur = -9714;
            ug = -19071;
            ub = 28784;
            vr = 28784;
            vg = -24103;
            vb = -4681;
        }

        this.lumaR = lr;
        this.lumaG = lg;
        this.lumaB = lb;
        // Limited range starts at 16, and the encoder adds 128 afterwards, so
        // 16 - 128 is what has to be written here.
        this.lumaOffset = 16 - 128;
        this.cbR = ur;
        this.cbG = ug;
        this.cbB = ub;
        this.crR = vr;
        this.crG = vg;
        this.crB = vb;
    }

    /** A picture of the video size in the encoder's colour layout. */
    Picture createPicture() {
        return Picture.create(dstWidth, dstHeight, ColorSpace.YUV420J);
    }

    /** Fills {@code target} from one captured frame. */
    void convert(byte[] rgba, Picture target) {
        if (srcWidth == dstWidth && srcHeight == dstHeight) {
            // Same size is the normal case: read straight from the captured
            // bytes into the planes, with no intermediate pixel array.
            convertDirect(rgba, target);
            return;
        }
        samplePixelGrid(rgba);
        convertToYuv(target);
    }

    /**
     * One-pass conversion for the unscaled case.
     *
     * <p>Going through an int array first would mean writing and reading about
     * eight megabytes per 1080p frame, on the render thread, and the game pays
     * for it in its own frame time. Here the captured rows are walked once:
     * luma per pixel, chroma per 2x2 block. Rows arrive bottom-up, so the
     * source row is mirrored while the output stays upright.</p>
     */
    private void convertDirect(byte[] rgba, Picture target) {
        byte[][] planes = target.getData();
        byte[] yPlane = planes[0];
        byte[] uPlane = planes[1];
        byte[] vPlane = planes[2];
        int yStride = target.getPlaneWidth(0);
        int uStride = target.getPlaneWidth(1);
        int vStride = target.getPlaneWidth(2);

        int stride = srcWidth * 4;
        for (int y = 0; y < dstHeight; y++) {
            int row = (srcHeight - 1 - y) * stride;
            int out = y * yStride;
            for (int x = 0; x < dstWidth; x++) {
                int p = row + x * 4;
                int r = rgba[p] & 0xFF;
                int g = rgba[p + 1] & 0xFF;
                int b = rgba[p + 2] & 0xFF;
                yPlane[out + x] = (byte) (((lumaR * r + lumaG * g + lumaB * b) >> 16) + lumaOffset);
            }
        }

        int halfWidth = dstWidth / 2;
        int halfHeight = dstHeight / 2;
        for (int y = 0; y < halfHeight; y++) {
            int first = (srcHeight - 1 - (y * 2)) * stride;
            int second = first - stride;
            int uOut = y * uStride;
            int vOut = y * vStride;

            for (int x = 0; x < halfWidth; x++) {
                int a = first + x * 8;
                int b = second + x * 8;

                int r = ((rgba[a] & 0xFF) + (rgba[a + 4] & 0xFF)
                        + (rgba[b] & 0xFF) + (rgba[b + 4] & 0xFF)) >> 2;
                int g = ((rgba[a + 1] & 0xFF) + (rgba[a + 5] & 0xFF)
                        + (rgba[b + 1] & 0xFF) + (rgba[b + 5] & 0xFF)) >> 2;
                int bl = ((rgba[a + 2] & 0xFF) + (rgba[a + 6] & 0xFF)
                        + (rgba[b + 2] & 0xFF) + (rgba[b + 6] & 0xFF)) >> 2;

                uPlane[uOut + x] = (byte) ((cbR * r + cbG * g + cbB * bl) >> 16);
                vPlane[vOut + x] = (byte) ((crR * r + crG * g + crB * bl) >> 16);
            }
        }
    }

    /** Reads the captured RGBA bytes into {@link #rgb}, upright and scaled. */
    private void samplePixelGrid(byte[] rgba) {
        if (srcWidth == dstWidth && srcHeight == dstHeight) {
            int stride = srcWidth * 4;
            for (int y = 0; y < dstHeight; y++) {
                int src = (srcHeight - 1 - y) * stride;
                int dst = y * dstWidth;
                for (int x = 0; x < dstWidth; x++, src += 4) {
                    rgb[dst + x] = ((rgba[src] & 0xFF) << 16)
                            | ((rgba[src + 1] & 0xFF) << 8)
                            | (rgba[src + 2] & 0xFF);
                }
            }
            return;
        }

        for (int ty = 0; ty < dstHeight; ty++) {
            int y0 = ty * srcHeight / dstHeight;
            int y1 = Math.max(y0 + 1, (ty + 1) * srcHeight / dstHeight);
            int dst = ty * dstWidth;

            for (int tx = 0; tx < dstWidth; tx++) {
                int x0 = tx * srcWidth / dstWidth;
                int x1 = Math.max(x0 + 1, (tx + 1) * srcWidth / dstWidth);

                int r = 0, g = 0, b = 0, count = 0;
                for (int sy = y0; sy < y1; sy++) {
                    int row = (srcHeight - 1 - sy) * srcWidth * 4;
                    for (int sx = x0; sx < x1; sx++) {
                        int p = row + sx * 4;
                        r += rgba[p] & 0xFF;
                        g += rgba[p + 1] & 0xFF;
                        b += rgba[p + 2] & 0xFF;
                        count++;
                    }
                }
                rgb[dst + tx] = ((r / count) << 16) | ((g / count) << 8) | (b / count);
            }
        }
    }

    /** RGB ints to the luma and half-size chroma planes. */
    private void convertToYuv(Picture target) {
        byte[][] planes = target.getData();
        byte[] yPlane = planes[0];
        byte[] uPlane = planes[1];
        byte[] vPlane = planes[2];
        int yStride = target.getPlaneWidth(0);
        int uStride = target.getPlaneWidth(1);
        int vStride = target.getPlaneWidth(2);

        for (int y = 0; y < dstHeight; y++) {
            int row = y * dstWidth;
            int out = y * yStride;
            for (int x = 0; x < dstWidth; x++) {
                int c = rgb[row + x];
                int r = (c >> 16) & 0xFF;
                int g = (c >> 8) & 0xFF;
                int b = c & 0xFF;
                yPlane[out + x] = (byte) (((lumaR * r + lumaG * g + lumaB * b) >> 16) + lumaOffset);
            }
        }

        int halfWidth = dstWidth / 2;
        int halfHeight = dstHeight / 2;
        for (int y = 0; y < halfHeight; y++) {
            int top = (y * 2) * dstWidth;
            int bottom = top + dstWidth;
            int uOut = y * uStride;
            int vOut = y * vStride;

            for (int x = 0; x < halfWidth; x++) {
                int i0 = top + x * 2;
                int i1 = i0 + 1;
                int i2 = bottom + x * 2;
                int i3 = i2 + 1;

                int r = ((rgb[i0] >> 16 & 0xFF) + (rgb[i1] >> 16 & 0xFF)
                        + (rgb[i2] >> 16 & 0xFF) + (rgb[i3] >> 16 & 0xFF)) >> 2;
                int g = ((rgb[i0] >> 8 & 0xFF) + (rgb[i1] >> 8 & 0xFF)
                        + (rgb[i2] >> 8 & 0xFF) + (rgb[i3] >> 8 & 0xFF)) >> 2;
                int b = ((rgb[i0] & 0xFF) + (rgb[i1] & 0xFF)
                        + (rgb[i2] & 0xFF) + (rgb[i3] & 0xFF)) >> 2;

                uPlane[uOut + x] = (byte) ((cbR * r + cbG * g + cbB * b) >> 16);
                vPlane[vOut + x] = (byte) ((crR * r + crG * g + crB * b) >> 16);
            }
        }
    }
}
