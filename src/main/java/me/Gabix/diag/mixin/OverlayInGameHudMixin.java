package me.Gabix.diag.mixin;

//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?}
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.20 {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/**
 * Draws the diagnostics overlay after the HUD (1.20+ path).
 *
 * <p>Only the 1.20+ branch has an injector, but the class must still be a valid
 * mixin on 1.19.4: every class listed in a mixin config is loaded and checked,
 * and a class without {@code @Mixin} would abort the launch.</p>
 */
@Mixin(InGameHud.class)
public class OverlayInGameHudMixin {

    //? if >=1.20 {
    /*@Inject(method = "render", at = @At("TAIL"))
    private void mvp$renderDiagnosticsOverlay(DrawContext context, float tickDelta, CallbackInfo ci) {
        me.Gabix.diag.PerfDiagnostics.beginHud();
        try {
            me.Gabix.diag.DiagnosticsOverlay.render(context);
        } finally {
            me.Gabix.diag.PerfDiagnostics.endHud();
        }
    }
    *///?}
}
