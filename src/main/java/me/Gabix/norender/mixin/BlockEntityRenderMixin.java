package me.Gabix.norender.mixin;

import me.Gabix.diag.PerfDiagnostics;
import me.Gabix.norender.NoRenderEngine;
import me.Gabix.perf.CullingContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Distance culling for block entities.
 *
 * <p>All the per-frame state (camera position, configured distance, enabled
 * flags) comes from {@link CullingContext}, so the hot path here is three
 * subtractions, one square root free comparison and a counter. The earlier
 * version looked up the config, the client, the game renderer and the camera
 * for every single block entity.</p>
 */
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityRenderMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private <E extends BlockEntity> void hideBlockEntities(E blockEntity, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers, CallbackInfo ci) {
        if (NoRenderEngine.enabled) {
            ci.cancel();
            return;
        }

        if (blockEntity == null) return;

        CullingContext.ensureFresh();
        if (!CullingContext.blockEntityCulling()) return;

        BlockPos pos = blockEntity.getPos();
        if (CullingContext.distanceSq(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)
                > CullingContext.blockEntityMaxDistanceSq()) {
            PerfDiagnostics.countBlockEntityCulled();
            ci.cancel();
        }
    }
}
