package me.Gabix.perf.mixin;

import me.Gabix.perf.NametagCull;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Nametag cull for players.
 *
 * <p>{@code PlayerEntityRenderer} overrides {@code renderLabelIfPresent}, so
 * the injection in {@link EntityRendererMixin} never sees a player's label.
 * On a PvP or hub server that is exactly the label that matters: each one is a
 * text layout plus the name and the scoreboard line below it, for every player
 * inside 64 blocks.</p>
 */
@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {

    @Inject(method = "renderLabelIfPresent", at = @At("HEAD"), cancellable = true, require = 0)
    private void mvp$cullDistantPlayerLabel(AbstractClientPlayerEntity player, Text text,
                                            MatrixStack matrices,
                                            VertexConsumerProvider vertexConsumers, int light,
                                            CallbackInfo ci) {
        if (NametagCull.shouldSkip(player)) {
            ci.cancel();
        }
    }
}
