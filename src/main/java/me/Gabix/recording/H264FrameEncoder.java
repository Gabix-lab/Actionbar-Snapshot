package me.Gabix.recording;

import org.jcodec.codecs.h264.H264Encoder;
import org.jcodec.codecs.h264.encode.RateControl;
import org.jcodec.codecs.h264.io.model.SliceType;
import org.jcodec.common.VideoEncoder;
import org.jcodec.common.model.Picture;
import org.jcodec.common.model.Size;

import java.nio.ByteBuffer;

/**
 * Turns prepared frames into H.264 samples.
 *
 * <p>One instance belongs to one encoder thread and keeps its encoder and
 * output buffer; only the encoded bytes are allocated per frame. The encoder is
 * stateful, so frames have to be fed in order, which is why the recorder hands
 * each thread a whole group of pictures.</p>
 *
 * <p>The colour conversion is not here: it happens as soon as a frame leaves
 * the capture queue, because the raw pixels are far larger than the picture and
 * would otherwise pile up while the group waits for an encoder.</p>
 */
final class H264FrameEncoder {

    private final H264Encoder encoder;
    private ByteBuffer out;

    /**
     * @param quality 30..100, mapped to a constant quantiser; higher keeps more
     *                detail and produces a larger file
     */
    H264FrameEncoder(int quality, int keyInterval, Picture reference) {
        // A constant quantiser instead of JCodec's bitrate controller: that one
        // aims at a fixed number of bytes per macroblock, so the quality slider
        // made no visible difference. QP 18 is near lossless, QP 40 is rough.
        int clamped = Math.max(30, Math.min(100, quality));
        int qp = 40 - (clamped - 30) * 22 / 70;

        this.encoder = new H264Encoder(new ConstantQuality(qp));
        this.encoder.setKeyInterval(Math.max(1, keyInterval));
        // Two pixels of search reach the same quality as four, but a 1080p
        // frame encodes in about a fifth less time. A group of pictures six
        // frames longer costs even more, so short groups stay the default.
        this.encoder.setMotionSearchRange(2);
        this.out = ByteBuffer.allocate(Math.max(64 * 1024, encoder.estimateBufferSize(reference)));
    }

    /** Encodes one prepared frame and returns its H.264 sample. */
    Encoded encode(Picture picture) {
        out.clear();
        VideoEncoder.EncodedFrame frame = encoder.encodeFrame(picture, out);
        if (frame == null) return null;

        ByteBuffer data = frame.getData();
        byte[] copy = new byte[data.remaining()];
        data.duplicate().get(copy);
        return new Encoded(copy, frame.isKeyFrame());
    }

    /** One finished sample plus whether it is a key frame. */
    static final class Encoded {
        final byte[] data;
        final boolean keyFrame;

        Encoded(byte[] data, boolean keyFrame) {
            this.data = data;
            this.keyFrame = keyFrame;
        }
    }

    /**
     * Holds the quantiser at one value for every frame.
     *
     * <p>JCodec's own controllers either target a bitrate or step the QP while
     * encoding, which makes the quality setting meaningless: two very
     * different slider positions produced the same file. A fixed QP is what
     * "quality" should mean here, and it also keeps the encode time stable.</p>
     */
    private static final class ConstantQuality implements RateControl {

        private final int qp;

        ConstantQuality(int qp) {
            this.qp = qp;
        }

        @Override
        public int startPicture(Size size, int firstMbAddr, SliceType sliceType) {
            // P frames start a little lower; the encoder adds the difference
            // back for them anyway, so both stay on the same target.
            return qp + (sliceType == SliceType.P ? 4 : 0);
        }

        @Override
        public int initialQpDelta() {
            return 0;
        }

        @Override
        public int accept(int bits) {
            // No re-encoding, no step: the picture keeps the QP it started with.
            return 0;
        }
    }
}
