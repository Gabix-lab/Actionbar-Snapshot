package me.Gabix.recording;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayOutputStream;
import java.util.Iterator;

/**
 * JPEG frame encoding through the encoder shipped with the JDK, including the
 * downscale from the captured resolution to the video resolution.
 *
 * <p>Deliberately not a hand-written DCT: ImageIO produces standard baseline
 * JPEG, so the frames play in every ordinary player, and it is the only
 * encoder guaranteed to be present without shipping native code.</p>
 *
 * <p>One instance belongs to one encoder thread; the image and its pixel array
 * are reused, so steady-state encoding allocates only the JPEG bytes.</p>
 */
final class FrameEncoder {

    private final float quality;
    private final ByteArrayOutputStream sink = new ByteArrayOutputStream(256 * 1024);

    private ImageWriter writer;
    private ImageWriteParam params;
    private BufferedImage image;
    private int[] pixels;

    FrameEncoder(int qualityPercent) {
        this.quality = Math.max(1, Math.min(100, qualityPercent)) / 100.0F;
    }

    /**
     * Encodes one frame.
     *
     * @param rgba     tightly packed RGBA bytes as OpenGL returns them: bottom row first
     * @param srcWidth  captured width
     * @param srcHeight captured height
     * @param dstWidth  video width
     * @param dstHeight video height
     */
    byte[] encode(byte[] rgba, int srcWidth, int srcHeight, int dstWidth, int dstHeight) {
        BufferedImage target = imageFor(dstWidth, dstHeight);
        int[] out = pixels;

        if (srcWidth == dstWidth && srcHeight == dstHeight) {
            int stride = srcWidth * 4;
            for (int y = 0; y < dstHeight; y++) {
                int src = (srcHeight - 1 - y) * stride;
                int dst = y * dstWidth;
                for (int x = 0; x < dstWidth; x++, src += 4) {
                    out[dst + x] = ((rgba[src] & 0xFF) << 16)
                            | ((rgba[src + 1] & 0xFF) << 8)
                            | (rgba[src + 2] & 0xFF);
                }
            }
        } else {
            // Box filter, averaging the source pixels that fall into each target
            // pixel. Also flips the frame upright; OpenGL hands rows bottom-up.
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
                    out[dst + tx] = ((r / count) << 16) | ((g / count) << 8) | (b / count);
                }
            }
        }

        return write(target);
    }

    private BufferedImage imageFor(int width, int height) {
        if (image == null || image.getWidth() != width || image.getHeight() != height) {
            image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        }
        return image;
    }

    private byte[] write(BufferedImage target) {
        try {
            if (writer == null) {
                Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
                if (!writers.hasNext()) {
                    throw new IllegalStateException("no JPEG encoder available");
                }
                writer = writers.next();
                params = writer.getDefaultWriteParam();
                params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                params.setCompressionQuality(quality);
            }

            sink.reset();
            try (MemoryCacheImageOutputStream output = new MemoryCacheImageOutputStream(sink)) {
                writer.setOutput(output);
                writer.write(null, new IIOImage(target, null, null), params);
            }
            return sink.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("JPEG encode failed", e);
        }
    }

    void dispose() {
        if (writer != null) {
            writer.dispose();
            writer = null;
        }
        image = null;
        pixels = null;
    }
}
