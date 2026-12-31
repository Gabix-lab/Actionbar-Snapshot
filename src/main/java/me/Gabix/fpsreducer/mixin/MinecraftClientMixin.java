package me.Gabix.fpsreducer.mixin;

import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;
import me.Gabix.fpsreducer.FpsReducerLogic;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {

    @Shadow
    private native int getFramerateLimit();

    @Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/MinecraftClient;getFramerateLimit()I"
            )
    )
    private int overrideFramerateLimit(MinecraftClient instance) {
        // The idle reducer always wins: when the window is in the background
        // we still want the low FPS cap.
        if (FpsReducerLogic.isActive()) {
            return FpsReducerLogic.getTargetFps();
        }

        StorageConfig config = ConfigStore.get();
        if (config != null && config.sectionMaxFps && config.unlimitedFps) {
            // Effectively no cap. RenderSystem.limitDisplayFPS is skipped too.
            return 1_000_000;
        }
        return this.getFramerateLimit();
    }
}