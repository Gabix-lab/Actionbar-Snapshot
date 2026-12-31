package me.Gabix.hudstat.mixin;

import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the mana and damage boxes after the HUD (1.19.4 path).
 *
 * <p>1.19.4 has no {@code DrawContext}, so the boxes are drawn from
 * {@code GameRenderer} right after the toast draw, which is the same point the
 * HUD mod uses for its own boxes. That keeps both sets on the same layer.</p>
 *
 * <p>Only the 1.19.4 branch has an injector, but the class must still be a valid
 * mixin on 1.20+: every class listed in a mixin config is loaded and checked,
 * and a class without {@code @Mixin} would abort the launch.</p>
 */
@Mixin(GameRenderer.class)
public class StatGameRendererMixin {

    //? if <1.20 {
    private static final MatrixStack STAT_MATRIX = new MatrixStack();

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/toast/ToastManager;draw(Lnet/minecraft/client/util/math/MatrixStack;)V",
            shift = At.Shift.AFTER))
    private void mvp$renderStatBoxes(float tickDelta, long startTime, boolean tick, CallbackInfo ci) {
        while (!STAT_MATRIX.isEmpty()) STAT_MATRIX.pop();
        STAT_MATRIX.push();
        try {
            me.Gabix.hudstat.StatHudRenderer.render(STAT_MATRIX);
        } finally {
            while (!STAT_MATRIX.isEmpty()) STAT_MATRIX.pop();
        }
    }
    //?}
}
