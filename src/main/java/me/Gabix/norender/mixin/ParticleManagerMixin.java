package me.Gabix.norender.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;
import me.Gabix.perf.CullingContext;
import me.Gabix.perf.ParticlePosition;
import net.minecraft.block.BlockState;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleManager.class)
public class ParticleManagerMixin {

    @Inject(method = "addBlockBreakParticles", at = @At("HEAD"), cancellable = true)
    private void onAddBlockBreakParticles(BlockPos pos, BlockState state, CallbackInfo ci) {
        StorageConfig config = ConfigStore.get();
        if (config != null && config.hideBlockBreakingParticles()) {
            ci.cancel();
        }
    }

    @Inject(method = "addBlockBreakingParticles", at = @At("HEAD"), cancellable = true)
    private void onAddBlockBreakingParticles(BlockPos pos, Direction direction, CallbackInfo ci) {
        StorageConfig config = ConfigStore.get();
        if (config != null && config.hideBlockBreakingParticles()) {
            ci.cancel();
        }
    }

    /**
     * Skips the geometry build for particles beyond the configured distance.
     *
     * <p>Vanilla builds the vertex data of every live particle, however far
     * away it is; a farm or an explosion easily puts several thousand particles
     * on that list. The check reads the cached camera position from
     * {@link CullingContext} and the particle position through
     * {@link ParticlePosition}, so it is three subtractions and a compare.</p>
     *
     * <p>Optional and off by default: distant particles are a visual cue
     * (beacons, boss effects, firework trails). {@code require = 0} means a
     * renderer that changes this method just loses the optimization.</p>
     */
    @WrapWithCondition(
            method = "renderParticles",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/particle/Particle;buildGeometry(Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/client/render/Camera;F)V"
            ),
            require = 0
    )
    private boolean mvp$cullDistantParticle(Particle particle, VertexConsumer vertexConsumer,
                                            Camera camera, float tickDelta) {
        CullingContext.ensureFresh();
        double maxDistanceSq = CullingContext.particleMaxDistanceSq();
        if (maxDistanceSq <= 0.0) return true;
        if (!(particle instanceof ParticlePosition position)) return true;

        return CullingContext.distanceSq(position.mvp$getX(), position.mvp$getY(), position.mvp$getZ())
                <= maxDistanceSq;
    }
}
