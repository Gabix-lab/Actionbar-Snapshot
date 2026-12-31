package me.Gabix.diag.mixin;

import me.Gabix.diag.PerfDiagnostics;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public class FrameTimingMixin {

    @Inject(method = "render", at = @At("HEAD"))
    private void mvp$sampleFrameTime(boolean tick, CallbackInfo ci) {
        PerfDiagnostics.onFrame();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void mvp$endFrame(boolean tick, CallbackInfo ci) {
        PerfDiagnostics.endFrame();
    }
}
