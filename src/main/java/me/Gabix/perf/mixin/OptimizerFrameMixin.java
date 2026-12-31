package me.Gabix.perf.mixin;

import me.Gabix.perf.CullingContext;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Per-frame bookkeeping for the optimizer mod.
 *
 * <p>{@link CullingContext#onClientFrame()} bumps the frame epoch the culling
 * checks depend on.</p>
 *
 * <p>This hook lives in the optimizer mod because the feature does. The HUD mod
 * alone does not need it, so it must not reference that class.</p>
 */
@Mixin(MinecraftClient.class)
public class OptimizerFrameMixin {

    @Inject(method = "render", at = @At("HEAD"))
    private void mvp$beginClientFrame(boolean tick, CallbackInfo ci) {
        CullingContext.onClientFrame();
    }
}
