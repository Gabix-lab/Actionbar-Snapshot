package me.Gabix.chunk;

import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;

/**
 * Caps how many chunk buffers are uploaded to the GPU in a single frame.
 *
 * <p>Vanilla's {@code ChunkBuilder.upload()} drains its whole queue in one
 * frame. While flying or on world join that queue can hold dozens of finished
 * chunk meshes, and each upload copies vertex data to the driver. The result is
 * a single frame that is far longer than the rest — the classic "chunk pop-in"
 * hitch. Spreading the same work over a few frames keeps the frame time flat
 * and the chunks still appear within a fraction of a second.</p>
 *
 * <p>Off by default ({@code limit <= 0}): plain vanilla behaviour. When the
 * limit is reached the remaining entries stay queued and are picked up by the
 * next frame's call, which is exactly how vanilla handles a backlog that is
 * larger than its queue anyway.</p>
 */
public final class ChunkUploadLimiter {

    /** Remaining uploads for this frame, or -1 when unlimited. */
    private static int budget = -1;

    private ChunkUploadLimiter() {
    }

    /** Called once per frame, before {@code updateChunks}/{@code upload}. */
    public static void beginFrame() {
        StorageConfig config = ConfigStore.get();
        int limit = config == null || !config.sectionChunkOptimization ? 0 : config.chunkUploadLimit;
        budget = limit > 0 ? limit : -1;
    }

    /** True while this frame may still upload another chunk buffer. */
    public static boolean allow() {
        int remaining = budget;
        if (remaining < 0) return true;
        if (remaining == 0) return false;
        budget = remaining - 1;
        return true;
    }

    public static void reset() {
        budget = -1;
    }

    /**
     * Drains the whole upload queue right now, ignoring the budget.
     *
     * <p>Needed before a world change or renderer reload: the queued runnables
     * upload into vertex buffers that are about to be deleted, so leaving them
     * for the next frame would run them against closed buffers. Vanilla never
     * has a backlog at that point (it drains every frame), so this only exists
     * because of the budget.</p>
     */
    public static void drainNow(net.minecraft.client.render.chunk.ChunkBuilder builder) {
        if (builder == null) return;
        int previous = budget;
        budget = -1;
        try {
            builder.upload();
        } finally {
            budget = previous;
        }
    }
}
