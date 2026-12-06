package me.Gabix.recording;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * MJPEG-in-AVI writer.
 *
 * <p>AVI is used instead of MP4 because it needs no muxing library, and because
 * every frame is a standalone JPEG: if the game crashes mid-recording the file
 * still plays up to the last written frame. The index goes at the end; without
 * it the file still plays, only seeking is lost.</p>
 *
 * <p>Header sizes are computed from the byte counts, and the values that are
 * only known at the end (total frames, movi size, RIFF size) are patched by
 * remembered file positions instead of fragile hard-coded offsets.</p>
 *
 * <p>Not thread safe: the recorder feeds it from a single writer thread.</p>
 */
final class AviMjpegWriter implements AutoCloseable {

    private static final int AVIF_HASINDEX = 0x10;
    private static final int AVIIF_KEYFRAME = 0x10;

    /** Bytes of a chunk header: fourcc plus size. */
    private static final int CHUNK_HEADER = 8;

    private final RandomAccessFile file;
    private final int width;
    private final int height;
    private final int fps;

    private final List<Integer> frameOffsets = new ArrayList<>();
    private final List<Integer> frameSizes = new ArrayList<>();

    private long riffSizePos;
    private long avihMaxBytesPerSecPos;
    private long avihFrameCountPos;
    private long strhLengthPos;
    private long moviSizePos;
    /** File position of the "movi" fourcc: frame offsets are relative to this. */
    private long moviBase;

    private int moviBytes;
    private int frameCount;
    private int maxFrameBytes;
    private boolean closed;

    AviMjpegWriter(RandomAccessFile file, int width, int height, int fps) throws IOException {
        this.file = file;
        this.width = Math.max(16, width & ~1);
        this.height = Math.max(16, height & ~1);
        this.fps = Math.max(1, Math.min(240, fps));
        writeHeader();
    }

    int getWidth() {
        return width;
    }

    int getHeight() {
        return height;
    }

    int getFps() {
        return fps;
    }

    private void writeHeader() throws IOException {
        file.setLength(0);

        writeBytes("RIFF");
        riffSizePos = file.getFilePointer();
        writeInt(0);                        // patched on close
        writeBytes("AVI ");

        // LIST hdrl
        writeBytes("LIST");
        writeInt(4 + (CHUNK_HEADER + 56) + (CHUNK_HEADER + 116));
        writeBytes("hdrl");

        // avih
        writeBytes("avih");
        writeInt(56);
        writeInt(1_000_000 / fps);          // dwMicroSecPerFrame
        avihMaxBytesPerSecPos = file.getFilePointer();
        writeInt(0);                        // dwMaxBytesPerSec, patched
        writeInt(0);                        // dwPaddingGranularity
        writeInt(AVIF_HASINDEX);            // dwFlags
        avihFrameCountPos = file.getFilePointer();
        writeInt(0);                        // dwTotalFrames, patched
        writeInt(0);                        // dwInitialFrames
        writeInt(1);                        // dwStreams
        writeInt(0);                        // dwSuggestedBufferSize, patched
        writeInt(width);
        writeInt(height);
        writeInt(0);
        writeInt(0);
        writeInt(0);
        writeInt(0);

        // LIST strl
        writeBytes("LIST");
        writeInt(4 + (CHUNK_HEADER + 56) + (CHUNK_HEADER + 40));
        writeBytes("strl");

        // strh
        writeBytes("strh");
        writeInt(56);
        writeBytes("vids");
        writeBytes("MJPG");
        writeInt(0);                        // dwFlags
        writeShort(0);                      // wPriority
        writeShort(0);                      // wLanguage
        writeInt(0);                        // dwInitialFrames
        writeInt(1);                        // dwScale
        writeInt(fps);                      // dwRate
        writeInt(0);                        // dwStart
        strhLengthPos = file.getFilePointer();
        writeInt(0);                        // dwLength, patched
        writeInt(0);                        // dwSuggestedBufferSize
        writeInt(-1);                       // dwQuality (0xFFFFFFFF)
        writeInt(0);                        // dwSampleSize
        writeShort(0);                      // rcFrame.left
        writeShort(0);                      // rcFrame.top
        writeShort(width);                  // rcFrame.right
        writeShort(height);                 // rcFrame.bottom

        // strf
        writeBytes("strf");
        writeInt(40);
        writeInt(40);                       // biSize
        writeInt(width);
        writeInt(height);
        writeShort(1);                      // biPlanes
        writeShort(24);                     // biBitCount
        writeBytes("MJPG");                 // biCompression
        writeInt(width * height * 3);       // biSizeImage
        writeInt(0);                        // biXPelsPerMeter
        writeInt(0);                        // biYPelsPerMeter
        writeInt(0);                        // biClrUsed
        writeInt(0);                        // biClrImportant

        // LIST movi
        writeBytes("LIST");
        moviSizePos = file.getFilePointer();
        writeInt(0);                        // patched on close
        moviBase = file.getFilePointer();
        writeBytes("movi");
        moviBytes = 0;
    }

    void writeFrame(byte[] jpeg) throws IOException {
        if (jpeg == null || jpeg.length == 0) return;

        int pad = jpeg.length & 1;
        long chunkPos = file.getFilePointer();
        frameOffsets.add((int) (chunkPos - moviBase));
        frameSizes.add(jpeg.length);

        writeBytes("00dc");
        writeInt(jpeg.length);
        file.write(jpeg);
        if (pad == 1) file.write(0);

        moviBytes += CHUNK_HEADER + jpeg.length + pad;
        frameCount++;
        if (jpeg.length > maxFrameBytes) maxFrameBytes = jpeg.length;
    }

    @Override
    public void close() throws IOException {
        if (closed) return;
        closed = true;

        long moviEnd = file.getFilePointer();
        // The LIST size covers the "movi" fourcc plus everything after it.
        int moviSize = (int) (moviEnd - moviBase);

        writeBytes("idx1");
        writeInt(16 * frameCount);
        for (int i = 0; i < frameCount; i++) {
            writeBytes("00dc");
            writeInt(AVIIF_KEYFRAME);
            writeInt(frameOffsets.get(i));
            writeInt(frameSizes.get(i));
        }

        long end = file.getFilePointer();

        patch(riffSizePos, (int) (end - 8));
        patch(moviSizePos, moviSize);
        patch(avihFrameCountPos, frameCount);
        patch(strhLengthPos, frameCount);
        patch(avihMaxBytesPerSecPos, maxFrameBytes * fps);

        file.seek(end);
        file.getFD().sync();
        file.close();
    }

    private void patch(long position, int value) throws IOException {
        long current = file.getFilePointer();
        file.seek(position);
        writeInt(value);
        file.seek(current);
    }

    private void writeInt(int value) throws IOException {
        file.write(value & 0xFF);
        file.write((value >>> 8) & 0xFF);
        file.write((value >>> 16) & 0xFF);
        file.write((value >>> 24) & 0xFF);
    }

    private void writeShort(int value) throws IOException {
        file.write(value & 0xFF);
        file.write((value >>> 8) & 0xFF);
    }

    private void writeBytes(String value) throws IOException {
        file.write(value.getBytes(StandardCharsets.US_ASCII));
    }
}
