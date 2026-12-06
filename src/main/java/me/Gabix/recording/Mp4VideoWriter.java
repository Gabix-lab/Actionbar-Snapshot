package me.Gabix.recording;

import org.jcodec.common.Codec;
import org.jcodec.common.MuxerTrack;
import org.jcodec.common.VideoCodecMeta;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.common.io.SeekableByteChannel;
import org.jcodec.common.model.ColorSpace;
import org.jcodec.common.model.Packet;
import org.jcodec.common.model.Size;
import org.jcodec.containers.mp4.Brand;
import org.jcodec.containers.mp4.muxer.MP4Muxer;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * Writes H.264 samples into an MP4 file using the real capture timing.
 *
 * <p>This is what keeps recordings at natural speed. A fixed frame rate in the
 * header is only correct when every frame really is captured; when the game or
 * the encoder cannot keep up, frames are dropped and a fixed rate would make
 * the file play faster than reality. Here every sample carries the duration
 * measured between two captures, so a player shows a gap where a frame is
 * missing instead of shortening the whole video.</p>
 *
 * <p>Timestamps are counted in ticks of a 90 kHz clock, the MP4 convention.
 * The presentation time of each frame is the running sum of the durations it
 * reports, so the sample table and the time line can never disagree.</p>
 *
 * <p>Not thread safe: only the recorder's writer thread feeds it.</p>
 */
final class Mp4VideoWriter implements AutoCloseable {

    /** MP4 timescale; 90 kHz divides evenly by 24, 25, 30, 50 and 60 fps. */
    private static final int TIMESCALE = 90_000;
    private static final double NANOS_PER_TICK = 1_000_000_000.0 / TIMESCALE;

    private final SeekableByteChannel channel;
    private final MP4Muxer muxer;
    private final MuxerTrack track;

    /**
     * The frame that is waiting for the next capture, because only then is its
     * on-screen duration known.
     */
    private byte[] pending;
    private boolean pendingKey;
    private long pendingCaptureNs;

    private long lastCaptureNs;
    private long lastDuration = TIMESCALE / 60;
    private long pts;
    private int displayOrder;

    Mp4VideoWriter(File file, int width, int height) throws IOException {
        this.channel = NIOUtils.writableChannel(file);
        try {
            this.muxer = MP4Muxer.createMP4Muxer(channel, Brand.MP4);
            this.track = muxer.addVideoTrack(Codec.H264,
                    VideoCodecMeta.createSimpleVideoCodecMeta(
                            new Size(width, height), ColorSpace.YUV420J));
        } catch (Throwable t) {
            try {
                channel.close();
            } catch (IOException ignored) {
                // Already failing; the original error is the useful one.
            }
            if (t instanceof IOException) throw (IOException) t;
            throw new IOException(t);
        }
    }

    /**
     * Adds one encoded sample.
     *
     * <p>The sample is written when the following one arrives, because only
     * then is its duration known.</p>
     *
     * @param data      H.264 sample as the encoder produced it
     * @param keyFrame  true for an IDR frame, i.e. the first of a GOP
     * @param captureNs capture timestamp from {@link System#nanoTime()}
     */
    void addFrame(byte[] data, boolean keyFrame, long captureNs) throws IOException {
        if (pending != null) {
            writeLast(captureNs - pendingCaptureNs);
        }
        pending = data;
        pendingKey = keyFrame;
        pendingCaptureNs = captureNs;
    }

    /** Flushes the last frame and writes the MP4 index. */
    void finish() throws IOException {
        if (pending != null) {
            // No later capture exists, so the final frame reuses the previous
            // duration: the video ends where the recording ended.
            writeLast(lastCaptureNs == 0L
                    ? Math.round(lastDuration * NANOS_PER_TICK)
                    : pendingCaptureNs - lastCaptureNs);
            pending = null;
        }
        muxer.finish();
    }

    private void writeLast(long durationNs) throws IOException {
        long duration = Math.max(1L, Math.round(durationNs / NANOS_PER_TICK));
        track.addFrame(Packet.createPacket(
                ByteBuffer.wrap(pending),
                pts,
                TIMESCALE,
                duration,
                displayOrder++,
                pendingKey ? Packet.FrameType.KEY : Packet.FrameType.INTER,
                null));
        pts += duration;
        lastDuration = duration;
        lastCaptureNs = pendingCaptureNs;
        pending = null;
    }

    @Override
    public void close() throws IOException {
        try {
            channel.close();
        } catch (IOException ignored) {
            // Closing twice must not mask a successful finish.
        }
    }
}
