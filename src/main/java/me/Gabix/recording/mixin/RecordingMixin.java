package me.Gabix.recording.mixin;

import me.Gabix.recording.ScreenRecorder;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures the completed frame.
 *
 * <p>The tail of {@code GameRenderer.render} runs after the world, the HUD and
 * any open screen, and it is the same on 1.19.4, 1.20 and 1.20.1, so one
 * mixin serves all three. The client framebuffer is still the render target at
 * that point, which is what the readback needs.</p>
 */
@Mixin(GameRenderer.class)
public class RecordingMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void mvp$captureFrame(float tickDelta, long startTime, boolean tick, CallbackInfo ci) {
        ScreenRecorder.captureIfDue();
    }
}
