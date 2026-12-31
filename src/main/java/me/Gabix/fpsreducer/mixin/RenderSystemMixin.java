package me.Gabix.fpsreducer.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;
import me.Gabix.fpsreducer.FpsReducerLogic;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderSystem.class, remap = false)
public class RenderSystemMixin {

    @Shadow
    private static double lastDrawTime;

    /**
     * Upper bound on how much of the wait is spent spinning instead of
     * sleeping.
     *
     * <p>{@code glfwWaitEventsTimeout} is a blocking OS wait and routinely
     * overshoots by up to a millisecond, which is exactly the frame-time
     * jitter a frame cap is supposed to remove. Sleeping only down to this
     * budget and then polling the clock keeps the frame interval tight. The
     * window is capped at a fifth of the frame interval so the busy wait never
     * costs a noticeable share of a CPU core at high refresh rates.</p>
     */
    private static final double MAX_SPIN_SECONDS = 0.0015;
    private static final double SPIN_FRACTION = 0.2;

    @Inject(
            method = "limitDisplayFPS",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void overrideLimitDisplayFPS(int fps, CallbackInfo ci) {
        if (FpsReducerLogic.isActive()) {
            double wakeupTime = lastDrawTime + (1.0 / (double) fps);
            double curTime = GLFW.glfwGetTime();

            while (curTime < wakeupTime) {
                if (!FpsReducerLogic.isActive()) {
                    break;
                }

                double remaining = wakeupTime - curTime;
                GLFW.glfwWaitEventsTimeout(remaining);
                curTime = GLFW.glfwGetTime();
            }

            lastDrawTime = curTime;
            ci.cancel();
            return;
        }

        StorageConfig config = ConfigStore.get();
        if (config == null) return;

        // Unlimited FPS: skip the vanilla wait loop, which costs a GLFW call
        // per frame. 260 is the "no cap" value the mod writes into the vanilla
        // setting, so a lower number was chosen on purpose (vanilla options or
        // the config) and has to be respected: that is the only way the player
        // can trade frames for power while the downscale is on.
        if (config.sectionMaxFps && config.unlimitedFps) {
            if (fps >= 260) {
                ci.cancel();
                return;
            }
            if (!config.sectionMaxFps || !config.smoothFramePacing || fps <= 0) return;
        } else if (!config.sectionMaxFps || !config.smoothFramePacing || fps <= 0) {
            return;
        }

        // Same bookkeeping as vanilla, but the end of the wait is a short
        // spin, so the frame starts on time every frame.
        double interval = 1.0 / (double) fps;
        double spinWindow = Math.min(MAX_SPIN_SECONDS, interval * SPIN_FRACTION);
        double wakeupTime = lastDrawTime + interval;
        double curTime = GLFW.glfwGetTime();

        while (curTime < wakeupTime) {
            double remaining = wakeupTime - curTime;
            if (remaining > spinWindow) {
                GLFW.glfwWaitEventsTimeout(remaining - spinWindow);
            } else {
                Thread.onSpinWait();
            }
            curTime = GLFW.glfwGetTime();
        }

        lastDrawTime = curTime;
        ci.cancel();
    }
}