package me.Gabix.recording;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.util.Window;
import org.jcodec.common.model.Picture;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL32;

import java.io.File;
import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Records the finished game frame into an H.264 MP4 file.
 *
 * <p>The capture point is the end of {@code GameRenderer.render}, after the
 * world, the HUD and an open screen have been drawn and while the client
 * framebuffer is still the render target. That is the only point identical
 * across 1.19.4, 1.20 and 1.20.1.</p>
 *
 * <p>Pixels are read back the way the vanilla screenshot code does it (bind
 * the framebuffer colour texture, {@code glGetTexImage}), but into a pool of
 * pixel-pack buffers instead of client memory. The call then only queues the
 * copy on the GPU; the pixels are collected from an older buffer a few frames
 * later, when the transfer has long finished. Waiting for the graphics card
 * would otherwise cost several milliseconds of every game frame.</p>
 *
 * <p>The render thread therefore does nothing but queue a read and copy one
 * finished buffer, while scaling, the RGB to YUV conversion, encoding and file
 * writing all run on worker threads.</p>
 *
 * <p>Every frame keeps the {@link System#nanoTime()} it was captured at, and
 * the writer turns those into sample durations. That is what keeps playback at
 * real speed: a frame the game was too slow to capture leaves a gap in the
 * file instead of compressing the time line.</p>
 *
 * <p>H.264 frames depend on the ones before them, so encoding happens in
 * groups of pictures, each starting with a key frame. Groups are independent
 * and are encoded in parallel, then written in order. Because the last group
 * of a recording ends without a following key frame, it is encoded one frame
 * short and the leftover is carried over.</p>
 *
 * <p>Frames that cannot be queued are dropped rather than stalling the game,
 * and raw buffers are pooled, so a running recording does not allocate per
 * frame.</p>
 *
 * <p>Video only: game audio is not captured.</p>
 */
public final class ScreenRecorder {

    private static final DateTimeFormatter NAME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    /** Frames captured but not yet encoded, after which new captures are dropped. */
    private static final int MAX_IN_FLIGHT = 24;

    /**
     * Frames per group of pictures; also the distance between key frames.
     *
     * <p>Short groups matter for two reasons. Each encoder thread holds one
     * whole group, and every picture in it stays in memory until the group is
     * written, so the group length multiplies the recorder's memory use. And
     * groups are the unit of parallelism, so short groups keep all threads busy
     * even when the game drops frames.</p>
     */
    private static final int GOP_SIZE = 10;

    /** Budget for the pictures held by the encoder threads. */
    private static final long PICTURE_BUDGET_BYTES = 256L * 1024 * 1024;

    /**
     * Pixel-pack buffers used for the framebuffer readback.
     *
     * <p>With three buffers a frame is read two frames after it was captured.
     * The GPU has that much time to fill the buffer, so mapping it costs a
     * memory copy instead of a wait, and the render thread never blocks on the
     * graphics card.</p>
     */
    private static final int READBACK_BUFFERS = 3;

    /** Preset resolutions; index 3 (or out of range) means the window size. */
    private static final int[][] PRESETS = {
            {854, 480},
            {1280, 720},
            {1920, 1080}
    };

    private static final Object LOCK = new Object();
    private static volatile Session session;
    private static volatile File lastFile;
    private static volatile boolean stoppedByResize;
    private static volatile long lastFramesWritten;
    private static volatile long lastFramesDropped;
    private static volatile long lastElapsedMs;

    private ScreenRecorder() {
    }

    public static boolean isActive() {
        Session current = session;
        return current != null && current.active;
    }

    public static long getFramesWritten() {
        Session current = session;
        return current != null ? current.framesWritten : lastFramesWritten;
    }

    public static long getFramesDropped() {
        Session current = session;
        return current != null ? current.framesDropped : lastFramesDropped;
    }

    public static long getElapsedMs() {
        Session current = session;
        return current != null ? current.elapsedMs() : lastElapsedMs;
    }

    public static File getCurrentFile() {
        Session current = session;
        return current != null ? current.file : lastFile;
    }

    /** True once, when a window resize ended the recording. */
    public static boolean consumeResizeStop() {
        if (!stoppedByResize) return false;
        stoppedByResize = false;
        return true;
    }

    /** Video dimensions for the given quality preset at a given window size. */
    public static int[] targetSize(int qualityIndex, int windowWidth, int windowHeight) {
        int width = Math.max(2, windowWidth & ~1);
        int height = Math.max(2, windowHeight & ~1);

        if (qualityIndex < 0 || qualityIndex >= PRESETS.length) {
            return new int[]{width, height};
        }

        int maxWidth = PRESETS[qualityIndex][0];
        int maxHeight = PRESETS[qualityIndex][1];
        double scale = Math.min(maxWidth / (double) width, maxHeight / (double) height);
        if (scale > 1.0) scale = 1.0;

        return new int[]{
                Math.max(2, ((int) Math.round(width * scale)) & ~1),
                Math.max(2, ((int) Math.round(height * scale)) & ~1)
        };
    }

    public static String describeTarget(int qualityIndex, int windowWidth, int windowHeight) {
        int[] size = targetSize(qualityIndex, windowWidth, windowHeight);
        return size[0] + "x" + size[1];
    }

    public static String qualityName(int qualityIndex) {
        switch (qualityIndex) {
            case 0: return "480p";
            case 1: return "720p";
            case 2: return "1080p";
            default: return "Native";
        }
    }

    /**
     * Starts recording.
     *
     * @param directory   output folder, created when missing
     * @param quality     preset index: 0 = 480p, 1 = 720p, 2 = 1080p, 3 = native
     * @param fps         capture rate, clamped to 10..120
     * @param jpegQuality encoder quality, clamped to 30..100
     * @return the file being written, or null when recording could not start
     */
    public static File start(File directory, int quality, int fps, int jpegQuality) {
        synchronized (LOCK) {
            if (session != null && session.active) return session.file;

            MinecraftClient client = MinecraftClient.getInstance();
            if (client == null) return null;
            Window window = client.getWindow();
            if (window == null) return null;

            int width = window.getFramebufferWidth();
            int height = window.getFramebufferHeight();
            if (width < 16 || height < 16) return null;
            if (directory == null) return null;

            try {
                if (!directory.exists() && !directory.mkdirs()) return null;

                String base = "record-" + LocalDateTime.now().format(NAME_FORMAT);
                File video = new File(directory, base + ".mp4");
                int suffix = 1;
                while (video.exists()) {
                    video = new File(directory, base + "-" + suffix++ + ".mp4");
                }

                int[] size = targetSize(quality, width, height);
                Session started = new Session(video, width, height, size[0], size[1],
                        Math.max(10, Math.min(120, fps)),
                        Math.max(30, Math.min(100, jpegQuality)));
                started.begin();
                session = started;
                lastFile = video;
                stoppedByResize = false;
                return video;
            } catch (Throwable t) {
                if (session != null) {
                    session.abort();
                    session = null;
                }
                return null;
            }
        }
    }

    /** Stops recording, waits for the file to be finished, and returns it. */
    public static File stop() {        Session current;
        synchronized (LOCK) {
            current = session;
            if (current == null) return lastFile;
            session = null;
            lastFile = current.file;
        }
        current.finish();
        lastFramesWritten = current.framesWritten;
        lastFramesDropped = current.framesDropped;
        lastElapsedMs = current.elapsedMs();
        return current.file;
    }

    /**
     * Called from the render thread once the frame is complete: reads the
     * framebuffer and hands the pixels to the encoders.
     */
    public static void captureIfDue() {
        Session current = session;
        if (current == null || !current.active) return;
        current.capture();
    }


    /** One captured frame: its picture and the moment it was captured. */
    private static final class PreparedFrame {
        final Picture picture;
        final long captureNs;

        PreparedFrame(Picture picture, long captureNs) {
            this.picture = picture;
            this.captureNs = captureNs;
        }
    }

    /** Pixels read back from the GPU, waiting for the colour conversion. */
    private static final class RawFrame {
        final byte[] rgba;
        final long captureNs;

        RawFrame(byte[] rgba, long captureNs) {
            this.rgba = rgba;
            this.captureNs = captureNs;
        }
    }

    /** A finished group of pictures, ready to be written in order. */
    private static final class Group {
        final List<H264FrameEncoder.Encoded> samples;
        final List<Long> captureNs;

        Group(List<H264FrameEncoder.Encoded> samples, List<Long> captureNs) {
            this.samples = samples;
            this.captureNs = captureNs;
        }
    }

    /** One recording. All mutable state lives here so sessions never mix. */
    private static final class Session {

        final File file;
        final int srcWidth;
        final int srcHeight;
        final int dstWidth;
        final int dstHeight;
        final int fps;
        final int quality;

        private final Mp4VideoWriter writer;

        /** Pixel-pack buffers; the GPU fills these while the game keeps drawing. */
        private final int[] pboIds = new int[READBACK_BUFFERS];
        private final long[] fences = new long[READBACK_BUFFERS];
        private final long[] pendingCaptureNs = new long[READBACK_BUFFERS];
        /** Slots that hold a transfer not yet collected, oldest first. */
        private final ArrayDeque<Integer> inFlightSlots = new ArrayDeque<>();
        /** Slots no transfer is using. */
        private final ArrayDeque<Integer> freeSlots = new ArrayDeque<>();
        /** Size of {@link #inFlightSlots}, readable from any thread. */
        private final AtomicInteger readbacks = new AtomicInteger();

        private final ArrayDeque<byte[]> pool = new ArrayDeque<>();
        private final ArrayDeque<Picture> picturePool = new ArrayDeque<>();
        private final ArrayDeque<PreparedFrame> queue = new ArrayDeque<>();
        private final YuvFrameConverter converter;
        private final ArrayDeque<Future<Group>> pending = new ArrayDeque<>();

        /** Frames captured but not yet handed to an encoder. */
        private final AtomicInteger inFlight = new AtomicInteger();
        /** Frames that are still being converted on the worker thread. */
        private final AtomicInteger converting = new AtomicInteger();

        private final ExecutorService encoders;
        private ExecutorService conversion;
        private final int threads;
        private final int pictures;

        private Thread writerThread;
        private long startNs;
        /** True once the pixel-pack buffers exist for this GL context. */
        private boolean glReady;
        private volatile long endNs;
        /** When the stop was requested, used to bound the final wait. */
        private volatile long stopNs;
        /** Capture budget, in frames, at the requested rate. */
        private double captureCredit;
        private long creditNs;
        private volatile boolean accepting = true;

        volatile boolean active;
        volatile long framesWritten;
        volatile long framesDropped;

        Session(File file, int srcWidth, int srcHeight, int dstWidth, int dstHeight,
                int fps, int quality) throws Exception {
            this.file = file;
            this.srcWidth = srcWidth;
            this.srcHeight = srcHeight;
            this.dstWidth = dstWidth;
            this.dstHeight = dstHeight;
            this.fps = fps;
            this.quality = quality;

            this.writer = new Mp4VideoWriter(file, dstWidth, dstHeight);
            this.converter = new YuvFrameConverter(srcWidth, srcHeight, dstWidth, dstHeight);

            int cores = Runtime.getRuntime().availableProcessors();
            // Encoding is CPU bound, so the pool scales with the cores but
            // never takes them all: the game, the conversion thread and the
            // driver need room too. Six encoders already cover 1080p60 on a
            // many-core machine.
            threads = Math.max(2, Math.min(6, cores / 3 + 1));
            // Each thread holds a group, plus one waiting to be written, but
            // never more than the memory budget allows.
            int wanted = threads * GOP_SIZE + GOP_SIZE;
            long perPicture = (long) dstWidth * dstHeight * 3 / 2;
            long byBudget = PICTURE_BUDGET_BYTES / Math.max(1L, perPicture);
            this.pictures = (int) Math.max(threads + 2, Math.min(wanted, byBudget));
            this.encoders = Executors.newFixedThreadPool(threads, runnable -> {
                Thread thread = new Thread(runnable, "MVP-Recorder-Enc");
                thread.setDaemon(true);
                thread.setPriority(Thread.NORM_PRIORITY - 1);
                return thread;
            });
        }

        long elapsedMs() {
            long started = startNs;
            if (started == 0L) return 0L;
            long end = endNs != 0L ? endNs : System.nanoTime();
            return (end - started) / 1_000_000L;
        }

        void begin() {
            synchronized (this) {
                // Raw buffers are reused the moment a frame is converted, so a
                // handful covers the render thread's own pipeline. Pictures are
                // held until written, which is why the queue size matters.
                for (int i = 0; i < 6; i++) {
                    pool.addLast(new byte[srcWidth * srcHeight * 4]);
                }
                for (int i = 0; i < pictures; i++) {
                    picturePool.addLast(converter.createPicture());
                }
                startNs = System.nanoTime();
                // The first frame is due immediately.
                creditNs = startNs;
                captureCredit = 1.0;
                active = true;
            }

            conversion = Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "MVP-Recorder-Conv");
                thread.setDaemon(true);
                thread.setPriority(Thread.NORM_PRIORITY - 1);
                return thread;
            });

            writerThread = new Thread(this::writeLoop, "MVP-Recorder-Writer");
            writerThread.setDaemon(true);
            writerThread.setPriority(Thread.NORM_PRIORITY - 1);
            writerThread.start();
        }

        /**
         * Creates the pixel-pack buffers. They belong to the GL context, so
         * this can only run on the render thread, which is why it happens on
         * the first capture rather than when the recording is started.
         */
        private void createReadbackBuffers() {
            RenderSystem.assertOnRenderThread();
            int bytes = srcWidth * srcHeight * 4;
            for (int i = 0; i < READBACK_BUFFERS; i++) {
                pboIds[i] = GL15.glGenBuffers();
                GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pboIds[i]);
                GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, bytes, GL15.GL_STREAM_READ);
                GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
                freeSlots.addLast(i);
            }
            glReady = true;
        }

        /**
         * Queues one framebuffer readback on the render thread.
         *
         * <p>The read goes into a pixel-pack buffer, which is a copy the GPU
         * performs on its own. The render thread never waits for the transfer:
         * the oldest buffer is collected while a newer one is still being
         * filled, so a capture costs a memory copy instead of a stall on the
         * graphics card.</p>
         */
        void capture() {
            long now = System.nanoTime();

            MinecraftClient client = MinecraftClient.getInstance();
            if (client == null) return;
            Framebuffer framebuffer = client.getFramebuffer();
            if (framebuffer == null) return;

            if (framebuffer.textureWidth != srcWidth || framebuffer.textureHeight != srcHeight) {
                // The video size is fixed, so a resize ends the recording
                // instead of producing frames of the wrong size.
                stoppedByResize = true;
                stopAccepting();
                return;
            }

            // Credit grows with real time at the requested rate, and one
            // capture spends one credit. Skipping the frames in between spreads
            // the gaps evenly: on a 75 fps game a 60 fps recording drops every
            // fifth frame instead of every other one, which would halve the
            // rate and make the video visibly choppier.
            long previous = creditNs;
            creditNs = now;
            if (previous != 0L) {
                captureCredit += (now - previous) * (double) fps / 1_000_000_000.0;
                // A long stall must not queue a burst of near-identical frames.
                if (captureCredit > 1.5) captureCredit = 1.5;
            }
            if (captureCredit < 1.0) return;

            if (inFlight.get() >= MAX_IN_FLIGHT) {
                framesDropped++;
                return;
            }

            Integer slot = null;
            try {
                RenderSystem.assertOnRenderThread();

                if (!glReady) createReadbackBuffers();

                // Three buffers mean two readbacks can be in flight while the
                // third is being filled, so a slot only has to be collected
                // when the pool is actually empty. By then the oldest read is
                // two whole frames old and the card is long done with it.
                while (freeSlots.isEmpty()) {
                    if (!collectOldest()) {
                        // The card is still behind; dropping one frame is much
                        // cheaper than stalling the game on a fence.
                        framesDropped++;
                        return;
                    }
                }

                slot = freeSlots.pollFirst();
                if (slot == null) {
                    framesDropped++;
                    return;
                }

                // The credit is only spent by a read that actually happened,
                // so a dropped frame is retried on the next one.
                framebuffer.beginRead();
                try {
                    GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pboIds[slot]);
                    GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0,
                            GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
                } finally {
                    GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
                    framebuffer.endRead();
                }

                fences[slot] = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
                pendingCaptureNs[slot] = now;
                inFlightSlots.addLast(slot);
                readbacks.incrementAndGet();
                captureCredit -= 1.0;
            } catch (Throwable t) {
                // With three buffers a leaked slot would stall every later
                // capture, so a failed read gives its slot back first.
                if (slot != null && !inFlightSlots.contains(slot)) {
                    freeSlots.addLast(slot);
                }
                stopAccepting();
            }
        }

        /**
         * Collects the oldest finished readback, if the GPU is done with it.
         *
         * @return true when a slot was collected or dropped
         */
        private boolean collectOldest() {
            Integer slot = inFlightSlots.peekFirst();
            if (slot == null) return true;

            long fence = fences[slot];
            if (fence != 0L) {
                // A tiny non-zero wait makes the driver flush the command
                // stream; a pure poll can sit on an unsubmitted readback and
                // report "not ready" forever.
                int status = GL32.glClientWaitSync(fence, GL32.GL_SYNC_FLUSH_COMMANDS_BIT,
                        1_000L);
                if (status != GL32.GL_ALREADY_SIGNALED && status != GL32.GL_CONDITION_SATISFIED) {
                    return false;
                }
                GL32.glDeleteSync(fence);
                fences[slot] = 0L;
            }

            try {
                byte[] pixels;
                synchronized (this) {
                    pixels = pool.pollFirst();
                }
                if (pixels == null) {
                    // Conversion is behind; dropping beats growing the pool
                    // without a bound.
                    framesDropped++;
                    return true;
                }

                long captureNs = pendingCaptureNs[slot];
                boolean copied = false;
                GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pboIds[slot]);
                try {
                    ByteBuffer mapped = GL15.glMapBuffer(GL21.GL_PIXEL_PACK_BUFFER, GL15.GL_READ_ONLY);
                    if (mapped != null) {
                        try {
                            mapped.get(pixels);
                            copied = true;
                        } finally {
                            GL15.glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER);
                        }
                    }
                } finally {
                    GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
                }

                if (!copied) {
                    synchronized (this) {
                        pool.addLast(pixels);
                    }
                    framesDropped++;
                    return true;
                }

                // The conversion is queued first: it holds the pipeline counter
                // up, so the slot can leave the list without a chance of the
                // writer deciding the recording is drained.
                submitConversion(pixels, captureNs);
                return true;
            } finally {
                releaseSlot(slot);
            }
        }

        /** Retires one readback slot, whatever happened to its pixels. */
        private void releaseSlot(int slot) {
            if (!inFlightSlots.isEmpty() && inFlightSlots.peekFirst() == slot) {
                inFlightSlots.pollFirst();
            } else {
                inFlightSlots.remove(slot);
            }
            readbacks.decrementAndGet();
            freeSlots.addLast(slot);
        }

        /** Runs the RGB to YUV conversion off the render thread. */
        private void submitConversion(byte[] pixels, long captureNs) {
            converting.incrementAndGet();
            try {
                conversion.execute(() -> {
                    try {
                        Picture picture;
                        synchronized (this) {
                            picture = picturePool.pollFirst();
                        }
                        if (picture == null) {
                            synchronized (this) {
                                pool.addLast(pixels);
                            }
                            framesDropped++;
                            return;
                        }

                        try {
                            converter.convert(pixels, picture);
                        } catch (Throwable t) {
                            synchronized (this) {
                                pool.addLast(pixels);
                                picturePool.addLast(picture);
                            }
                            stopAccepting();
                            return;
                        }

                        synchronized (this) {
                            pool.addLast(pixels);
                            // Queued even when the stop has been signalled:
                            // the writer only finishes once this counter drops,
                            // so a frame in conversion still reaches the file.
                            inFlight.incrementAndGet();
                            queue.addLast(new PreparedFrame(picture, captureNs));
                            notifyAll();
                        }
                    } finally {
                        converting.decrementAndGet();
                    }
                });
            } catch (Throwable t) {
                converting.decrementAndGet();
                synchronized (this) {
                    pool.addLast(pixels);
                }
                stopAccepting();
            }
        }

        /**
         * Stops taking new frames but keeps everything already captured, so
         * the recording keeps its last seconds instead of losing them.
         */
        private void stopAccepting() {
            accepting = false;
            active = false;
            if (stopNs == 0L) stopNs = System.nanoTime();
            synchronized (this) {
                notifyAll();
            }
        }

        /**
         * Feeds groups of pictures to the encoder pool and writes the finished
         * ones in capture order.
         *
         * <p>One thread does both, which is what keeps the file ordered while
         * the encoding itself runs in parallel: groups finish out of order, but
         * only this thread ever touches the muxer.</p>
         *
         * <p>Nothing here ever waits: a group that is still encoding is skipped
         * this round, so a slow group never stops frames from being handed to
         * the free encoders.</p>
         */
        private void writeLoop() {
            try {
                List<PreparedFrame> group = new ArrayList<>(GOP_SIZE);

                while (true) {
                    PreparedFrame frame = pollFrame();
                    if (frame != null) {
                        group.add(frame);

                        // A full group is encoded right away. The last,
                        // incomplete one waits for the stop, so it can be
                        // closed with the right key frame interval.
                        if (group.size() == GOP_SIZE) {
                            submit(group);
                            group = new ArrayList<>(GOP_SIZE);
                        }
                    } else if (!accepting && !group.isEmpty()) {
                        submit(group);
                        group = new ArrayList<>(GOP_SIZE);
                    }

                    // Write whatever has finished, in order. Finished groups
                    // leave the queue, so a long recording does not keep every
                    // sample it ever encoded in memory.
                    while (true) {
                        Future<Group> future;
                        synchronized (this) {
                            future = pending.peekFirst();
                        }
                        if (future == null || !future.isDone()) break;

                        synchronized (this) {
                            pending.pollFirst();
                        }
                        Group done = await(future);
                        if (done != null) {
                            for (int i = 0; i < done.samples.size(); i++) {
                                writeSample(done.samples.get(i), done.captureNs.get(i));
                            }
                        }
                    }

                    if (frame == null && !accepting && isDrained()) break;
                }
            } catch (Throwable t) {
                // A broken disk or encoder must still leave a readable file.
            } finally {
                stopAccepting();
                try {
                    writer.finish();
                } catch (Throwable ignored) {
                    // A half-written index still leaves the samples playable.
                }
                try {
                    writer.close();
                } catch (Throwable ignored) {
                    // Closing after a failed finish must not throw again.
                }
            }
        }

        /** Next captured frame, or null when nothing is queued right now. */
        private PreparedFrame pollFrame() {
            synchronized (this) {
                if (queue.isEmpty()) {
                    // A short wait keeps the thread from spinning while the
                    // game is between frames, without holding anything up.
                    try {
                        wait(2L);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        accepting = false;
                    }
                    return null;
                }
                PreparedFrame frame = queue.pollFirst();
                inFlight.decrementAndGet();
                return frame;
            }
        }

        /**
         * True when no more frames can arrive and no submitted group is left.
         * The writer only stops after this, so nothing queued is lost.
         */
        private boolean isDrained() {
            synchronized (this) {
                if (!queue.isEmpty()) return false;
                if (!pending.isEmpty()) return false;
            }
            // A frame can still be on its way here from the GPU or from the
            // conversion thread, and stopping earlier would lose it.
            if (converting.get() > 0) return false;
            if (readbacks.get() == 0) return true;

            // Readbacks can only be collected on the render thread. When the
            // stop came from elsewhere that may never happen, so the wait is
            // bounded instead of keeping the file open forever.
            long stopped = stopNs;
            return stopped != 0L && System.nanoTime() - stopped > 1_000_000_000L;
        }

        private void submit(List<PreparedFrame> frames) {
            List<PreparedFrame> handed = new ArrayList<>(frames);
            Future<Group> future = encoders.submit(() -> encodeGroup(handed));
            synchronized (this) {
                pending.addLast(future);
            }
        }

        /** Encodes one group; each group starts with its own key frame. */
        private Group encodeGroup(List<PreparedFrame> frames) {
            int size = frames.size();
            Picture reference = frames.get(0).picture;
            H264FrameEncoder encoder = new H264FrameEncoder(quality, size, reference);

            List<H264FrameEncoder.Encoded> samples = new ArrayList<>(size);
            List<Long> captureNs = new ArrayList<>(size);

            for (PreparedFrame frame : frames) {
                H264FrameEncoder.Encoded sample = encoder.encode(frame.picture);
                samples.add(sample);
                captureNs.add(frame.captureNs);
                synchronized (this) {
                    picturePool.addLast(frame.picture);
                }
            }
            return new Group(samples, captureNs);
        }



        /** Writes the groups in order and finalises the MP4. */
        private Group await(Future<Group> future) {
            try {
                return future.get();
            } catch (Throwable t) {
                return null;
            }
        }

        private void writeSample(H264FrameEncoder.Encoded sample, long captureNs) {
            if (sample == null || sample.data.length == 0) {
                // An encoder hiccup costs one frame, not the whole group.
                framesDropped++;
                return;
            }
            try {
                writer.addFrame(sample.data, sample.keyFrame, captureNs);
                framesWritten++;
            } catch (Throwable t) {
                stopAccepting();
            }
        }

        /** Signals the writer and waits for the file to be finalised. */
        void finish() {
            // Frames that were read back but not collected yet would be lost,
            // so they are taken off the GPU before the pipeline is closed.
            if (glReady && RenderSystem.isOnRenderThread()) {
                try {
                    drainReadbacks();
                } catch (Throwable ignored) {
                    // Losing the last frames beats failing to finish the file.
                }
            }

            synchronized (this) {
                stopAccepting();
                if (endNs == 0L) endNs = System.nanoTime();
            }

            // The writer thread owns the file: it drains the queue, lets the
            // encoders finish, writes the samples and closes the container.
            joinQuietly(writerThread);
            shutdownQuietly(conversion);
            shutdownQuietly(encoders);

            if (glReady && RenderSystem.isOnRenderThread()) deleteReadbackBuffers();
        }

        /**
         * Collects every readback still in flight, waiting for the fence.
         *
         * <p>Only the render thread can touch the buffers, and the wait is
         * bounded: a recording that stops must not hang on a graphics card.</p>
         */
        private void drainReadbacks() {
            RenderSystem.assertOnRenderThread();
            long deadline = System.nanoTime() + 500_000_000L;

            while (readbacks.get() > 0 && System.nanoTime() < deadline) {
                Integer slot = inFlightSlots.peekFirst();
                if (slot == null) break;

                long fence = fences[slot];
                if (fence != 0L) {
                    int status = GL32.glClientWaitSync(fence, GL32.GL_SYNC_FLUSH_COMMANDS_BIT,
                            50_000_000L);
                    if (status == GL32.GL_TIMEOUT_EXPIRED) continue;
                    GL32.glDeleteSync(fence);
                    fences[slot] = 0L;
                }

                try {
                    collectMapped(slot);
                } finally {
                    releaseSlot(slot);
                }
            }
        }

        /** Copies one finished buffer out, with no waiting and no ordering. */
        private void collectMapped(int slot) {
            byte[] pixels;
            synchronized (this) {
                pixels = pool.pollFirst();
            }
            if (pixels == null) {
                framesDropped++;
                return;
            }

            long captureNs = pendingCaptureNs[slot];
            boolean copied = false;
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pboIds[slot]);
            try {
                ByteBuffer mapped = GL15.glMapBuffer(GL21.GL_PIXEL_PACK_BUFFER, GL15.GL_READ_ONLY);
                if (mapped != null) {
                    try {
                        mapped.get(pixels);
                        copied = true;
                    } finally {
                        GL15.glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER);
                    }
                }
            } finally {
                GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            }

            if (!copied) {
                synchronized (this) {
                    pool.addLast(pixels);
                }
                framesDropped++;
                return;
            }

            submitConversion(pixels, captureNs);
        }

        private void abort() {
            // Buffers live in the GL context; the caller may not be on the
            // render thread here, so they are only freed when that is safe.
            if (glReady && RenderSystem.isOnRenderThread()) {
                deleteReadbackBuffers();
            }

            synchronized (this) {
                queue.clear();
                pool.clear();
            }
            encoders.shutdownNow();
            shutdownQuietly(conversion);
            try {
                writer.close();
            } catch (Throwable ignored) {
                // Already closing.
            }
        }

        private void deleteReadbackBuffers() {
            for (int i = 0; i < READBACK_BUFFERS; i++) {
                if (fences[i] != 0L) {
                    GL32.glDeleteSync(fences[i]);
                    fences[i] = 0L;
                }
                if (pboIds[i] != 0) {
                    GL15.glDeleteBuffers(pboIds[i]);
                    pboIds[i] = 0;
                }
            }
            glReady = false;
        }
    }

    private static void shutdownQuietly(ExecutorService executor) {
        if (executor == null) return;
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) executor.shutdownNow();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        }
    }

    private static void joinQuietly(Thread thread) {
        if (thread == null || thread == Thread.currentThread()) return;
        try {
            thread.join(60_000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
