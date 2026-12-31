package me.Gabix.diag.mixin;

import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the diagnostics overlay after the HUD (1.19.4 path).
 *
 * <p>It lives in the optimizer mod because the overlay, its timing counters and
 * the whole diagnostics stack are part of it; the HUD mod must keep working
 * without ever touching these classes.</p>
 */
@Mixin(GameRenderer.class)
public class OverlayGameRendererMixin {

    //? if <1.20 {
    private static final MatrixStack OVERLAY_MATRIX = new MatrixStack();

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/toast/ToastManager;draw(Lnet/minecraft/client/util/math/MatrixStack;)V",
            shift = At.Shift.AFTER))
    private void mvp$renderDiagnosticsOverlay(float tickDelta, long startTime, boolean tick, CallbackInfo ci) {
        while (!OVERLAY_MATRIX.isEmpty()) OVERLAY_MATRIX.pop();
        OVERLAY_MATRIX.push();
        try {
            me.Gabix.diag.PerfDiagnostics.beginHud();
            me.Gabix.diag.DiagnosticsOverlay.render(OVERLAY_MATRIX);
        } finally {
            me.Gabix.diag.PerfDiagnostics.endHud();
            while (!OVERLAY_MATRIX.isEmpty()) OVERLAY_MATRIX.pop();
        }
    }
    //?}
}
