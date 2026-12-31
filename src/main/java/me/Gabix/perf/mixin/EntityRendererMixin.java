package me.Gabix.perf.mixin;

import me.Gabix.perf.NametagCull;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Distance culling for the floating nametag above an entity.
 *
 * <p>The label is drawn separately from the model: vanilla lays the text out,
 * measures it, builds a background quad and submits it as its own draw, for
 * every labelled entity inside 64 blocks. The cull runs before that work, so a
 * culled label costs three subtractions and a compare.</p>
 *
 * <p>The method exists with the same signature in 1.19.4, 1.20 and 1.20.1, but
 * {@code require = 0} keeps the mod loading if another renderer changes it.</p>
 */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    @Inject(method = "renderLabelIfPresent", at = @At("HEAD"), cancellable = true, require = 0)
    private void mvp$cullDistantLabel(Entity entity, Text text, MatrixStack matrices,
                                      VertexConsumerProvider vertexConsumers, int light,
                                      CallbackInfo ci) {
        if (NametagCull.shouldSkip(entity)) {
            ci.cancel();
        }
    }
}
