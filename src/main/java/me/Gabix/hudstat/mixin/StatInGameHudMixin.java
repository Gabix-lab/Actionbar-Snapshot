package me.Gabix.hudstat.mixin;

import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/**
 * Draws the mana and damage boxes after the HUD (1.20+ path).
 *
 * <p>They used to be drawn by the HUD mod's renderer on the same injection
 * point. Only the 1.20+ branch has an injector; the class must still be a valid
 * mixin on 1.19.4, because every class listed in a mixin config is loaded and
 * checked at launch.</p>
 */
@Mixin(InGameHud.class)
public class StatInGameHudMixin {

    //? if >=1.20 {
    /*@Inject(method = "render", at = @At("TAIL"))
    private void mvp$renderStatBoxes(DrawContext context, float tickDelta, CallbackInfo ci) {
        me.Gabix.hudstat.StatHudRenderer.render(context);
    }
    *///?}
}
