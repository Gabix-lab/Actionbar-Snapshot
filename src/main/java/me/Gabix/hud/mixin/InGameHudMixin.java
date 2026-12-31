package me.Gabix.hud.mixin;

import me.Gabix.hud.CustomHudRenderer;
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
 * Draws the custom HUD on top of the vanilla one (1.20+ path).
 *
 * <p>The diagnostics overlay moved to the optimizer mod's own mixin
 * ({@code me.Gabix.diag.mixin.OverlayInGameHudMixin}).</p>
 */
@Mixin(InGameHud.class)
public class InGameHudMixin {

    //? if >=1.20 {
    /*@Inject(method = "render", at = @At("TAIL"))
    private void mvp$renderCustomHud(DrawContext context, float tickDelta, CallbackInfo ci) {
        CustomHudRenderer.render(context, tickDelta);
    }
    *///?}
}
