package me.Gabix.recording;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.util.Window;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Records the finished game frame into an MJPEG AVI file.
 *
 * <p>The capture point is the end of {@code GameRenderer.render}, after the
 * world, the HUD and any open screen have been drawn and while the client
 * framebuffer is still the render target. That is the only point identical
 * across 1.19.4, 1.20 and 1.20.1.</p>
 *
 * <p>Pixels are read back the way the vanilla screenshot code does it (bind
 * the framebuffer colour texture, {@code glGetTexImage}), so nothing is left
 * bound behind. The render thread pays only for that readback: scaling, JPEG
 * encoding and file writing run on worker threads. Encoders work in parallel
 * but every frame carries a sequence number, so the file keeps capture order.</p>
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

    /** Frames captured but not yet written, after which new captures are dropped. */
    private static final int MAX_IN_FLIGHT = 16;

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
                File video = new File(directory, base + ".avi");
                int suffix = 1;
                while (video.exists()) {
                    video = new File(directory, base + "-" + suffix++ + ".avi");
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
    public static File stop() {
        Session current;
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

    private static final class Frame {
        final long seq;
        final byte[] pixels;

        Frame(long seq, byte[] pixels) {
            this.seq = seq;
            this.pixels = pixels;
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

        private final RandomAccessFile raf;
        private final AviMjpegWriter avi;
        private final ByteBuffer readBuffer;

        private final ArrayDeque<byte[]> pool = new ArrayDeque<>();
        private final ArrayDeque<Frame> rawQueue = new ArrayDeque<>();
        private final TreeMap<Long, byte[]> encoded = new TreeMap<>();
        private final AtomicInteger encodersAlive = new AtomicInteger();

        private Thread writerThread;
        private Thread[] encoderThreads;

        private long nextAssign;
        private long nextWrite;
        private long startNs;
        volatile boolean active;
        volatile long framesWritten;
        volatile long framesDropped;

        Session(File file, int srcWidth, int srcHeight, int dstWidth, int dstHeight,
                int fps, int jpegQuality) throws Exception {
            this.file = file;
            this.srcWidth = srcWidth;
            this.srcHeight = srcHeight;
            this.dstWidth = dstWidth;
            this.dstHeight = dstHeight;
            this.fps = fps;

            this.raf = new RandomAccessFile(file, "rw");
            this.avi = new AviMjpegWriter(raf, dstWidth, dstHeight, fps);
            this.readBuffer = ByteBuffer.allocateDirect(srcWidth * srcHeight * 4);
            this.jpegQuality = jpegQuality;
        }

        private final int jpegQuality;

        long elapsedMs() {
            long started = startNs;
            if (started == 0L) return 0L;
            long end = endNs != 0L ? endNs : System.nanoTime();
            return (end - started) / 1_000_000L;
        }

        private volatile long endNs;

        void begin() {
            int cores = Runtime.getRuntime().availableProcessors();
            int encoderCount = cores >= 8 ? Math.min(4, cores / 3) : 1;

            synchronized (this) {
                for (int i = 0; i < encoderCount + 2; i++) {
                    pool.addLast(new byte[srcWidth * srcHeight * 4]);
                }
                startNs = System.nanoTime();
                active = true;
            }

            encoderThreads = new Thread[encoderCount];
            for (int i = 0; i < encoderCount; i++) {
                FrameEncoder encoder = new FrameEncoder(jpegQuality);
                Thread thread = new Thread(() -> encodeLoop(encoder), "MVP-Recorder-Enc" + i);
                thread.setDaemon(true);
                thread.setPriority(Thread.NORM_PRIORITY - 1);
                encoderThreads[i] = thread;
            }

            writerThread = new Thread(this::writeLoop, "MVP-Recorder-Writer");
            writerThread.setDaemon(true);
            writerThread.setPriority(Thread.NORM_PRIORITY - 1);

            encodersAlive.set(encoderCount);
            for (Thread thread : encoderThreads) thread.start();
            writerThread.start();
        }

        /** Reads the framebuffer on the render thread and queues the pixels. */
        void capture() {
            long now = System.nanoTime();
            long interval = 1_000_000_000L / fps;
            if (lastCaptureNs != 0L && now - lastCaptureNs < interval) return;

            MinecraftClient client = MinecraftClient.getInstance();
            if (client == null) return;
            Framebuffer framebuffer = client.getFramebuffer();
            if (framebuffer == null) return;

            if (framebuffer.textureWidth != srcWidth || framebuffer.textureHeight != srcHeight) {
                // The video header is fixed, so a resize ends the recording
                // instead of producing frames of the wrong size.
                stoppedByResize = true;
                active = false;
                synchronized (this) {
                    notifyAll();
                }
                return;
            }

            byte[] buffer;
            synchronized (this) {
                buffer = pool.pollFirst();
            }
            if (buffer == null) {
                framesDropped++;
                return;
            }

            lastCaptureNs = now;

            try {
                RenderSystem.assertOnRenderThread();
                readBuffer.clear();
                framebuffer.beginRead();
                try {
                    GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0,
                            GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, readBuffer);
                } finally {
                    framebuffer.endRead();
                }
                readBuffer.get(buffer);
            } catch (Throwable t) {
                synchronized (this) {
                    pool.addLast(buffer);
                }
                active = false;
                synchronized (this) {
                    notifyAll();
                }
                return;
            }

            synchronized (this) {
                if (!active || nextAssign - nextWrite >= MAX_IN_FLIGHT) {
                    framesDropped++;
                    pool.addLast(buffer);
                    return;
                }
                rawQueue.addLast(new Frame(nextAssign++, buffer));
                notifyAll();
            }
        }

        private long lastCaptureNs;

        private void encodeLoop(FrameEncoder encoder) {
            try {
                while (true) {
                    Frame frame;
                    synchronized (this) {
                        while (active && rawQueue.isEmpty()) {
                            try {
                                wait(200L);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                return;
                            }
                        }
                        if (rawQueue.isEmpty()) return;
                        frame = rawQueue.pollFirst();
                    }

                    byte[] jpeg = encoder.encode(frame.pixels, srcWidth, srcHeight,
                            dstWidth, dstHeight);

                    synchronized (this) {
                        pool.addLast(frame.pixels);
                        encoded.put(frame.seq, jpeg);
                        notifyAll();
                    }
                }
            } catch (Throwable t) {
                // Keep the file usable: whatever was written stays playable.
                synchronized (this) {
                    active = false;
                    notifyAll();
                }
            } finally {
                encoder.dispose();
                encodersAlive.decrementAndGet();
                synchronized (this) {
                    notifyAll();
                }
            }
        }

        private void writeLoop() {
            try {
                while (true) {
                    byte[] jpeg = null;
                    synchronized (this) {
                        while (true) {
                            jpeg = encoded.remove(nextWrite);
                            if (jpeg != null) break;

                            if (!active && encodersAlive.get() == 0) {
                                if (encoded.isEmpty()) return;
                                // A frame was lost to an encoder error; skip it
                                // rather than waiting for it forever.
                                nextWrite = encoded.firstKey();
                                continue;
                            }
                            try {
                                wait(150L);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                return;
                            }
                        }
                        nextWrite++;
                    }

                    avi.writeFrame(jpeg);
                    framesWritten++;
                }
            } catch (Throwable t) {
                // Broken disk or similar: stop, but still finalise the header.
            } finally {
                active = false;
                finish();
            }
        }

        /** Signals the workers and waits for the file to be finalised. */
        void finish() {
            synchronized (this) {
                active = false;
                if (endNs == 0L) endNs = System.nanoTime();
                notifyAll();
            }

            Thread[] threads = encoderThreads;
            if (threads != null) {
                for (Thread thread : threads) joinQuietly(thread);
            }
            joinQuietly(writerThread);
            abort();
        }

        private void abort() {
            synchronized (this) {
                rawQueue.clear();
                encoded.clear();
                pool.clear();
            }
            try {
                avi.close();
            } catch (Throwable ignored) {
            }
            try {
                if (raf.getChannel().isOpen()) raf.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void joinQuietly(Thread thread) {
        if (thread == null || thread == Thread.currentThread()) return;
        try {
            thread.join(20_000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
