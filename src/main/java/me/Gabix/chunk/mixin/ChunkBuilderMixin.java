package me.Gabix.chunk.mixin;

import me.Gabix.chunk.ChunkLoadOptimizer;
import me.Gabix.chunk.ChunkUploadLimiter;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.client.render.chunk.ChunkRendererRegionBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Queue;

/**
 * Bookkeeping for the synchronous rebuild path.
 *
 * <p>Important rebuilds and chunks close to the camera are compiled
 * immediately by {@code WorldRenderer.updateChunks} via
 * {@code ChunkBuilder.rebuild(...)}. They must never wait in the optimizer
 * queue, so any pending entry is removed here and the LOD timestamp updated.</p>
 */
@Mixin(ChunkBuilder.class)
public abstract class ChunkBuilderMixin {

    @Inject(method = "rebuild", at = @At("HEAD"), cancellable = true, require = 0)
    private void mvp$onImmediateRebuild(ChunkBuilder.BuiltChunk chunk,
                                        ChunkRendererRegionBuilder regionBuilder,
                                        CallbackInfo ci) {
        ChunkLoadOptimizer.onImmediateRebuild(chunk);

        // WorldRenderer.updateChunks builds chunks near the camera
        // synchronously. An air-only section would only produce an empty mesh
        // there, at the cost of a region snapshot on the render thread, so drop
        // it before the snapshot is taken. Vanilla clears the dirty flags right
        // after this call, exactly as it does after a real build.
        if (ChunkLoadOptimizer.skipIfEmpty(chunk)) ci.cancel();
    }

    /**
     * Stops the vanilla drain loop after the per-frame budget, leaving the rest
     * queued for the next frame. Returning {@code null} is exactly what the
     * loop treats as "queue empty", so no other behaviour changes.
     */
    @Redirect(
            method = "upload",
            at = @At(value = "INVOKE", target = "Ljava/util/Queue;poll()Ljava/lang/Object;"),
            require = 0
    )
    private Object mvp$limitUploads(Queue<Runnable> queue) {
        if (!ChunkUploadLimiter.allow()) return null;
        return queue.poll();
    }
}
