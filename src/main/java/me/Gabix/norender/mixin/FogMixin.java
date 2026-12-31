package me.Gabix.norender.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;
import me.Gabix.norender.NoRenderEngine;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.CameraSubmersionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fog overrides.
 *
 * <p>Two independent features share this hook, so they are decided in one
 * place instead of two HEAD injections that would fight over the same cancel:
 * the "no 3D rendering while unfocused" mode removes every terrain fog, and the
 * water fog toggle removes only the submerged case.</p>
 *
 * <p>Cancelling skips vanilla's {@code setShaderFogStart/End/Color} calls for
 * this pass. The far fog distance is therefore written explicitly, otherwise
 * the shader would keep the last frame's near water values and the world would
 * stay grey.</p>
 */
@Mixin(BackgroundRenderer.class)
public class FogMixin {

    private static final float FAR_FOG = 200000.0F;

    @Inject(method = "applyFog", at = @At("HEAD"), cancellable = true)
    private static void mvp$overrideFog(Camera camera, BackgroundRenderer.FogType fogType,
                                       float viewDistance, boolean thickFog, float tickDelta,
                                       CallbackInfo ci) {
        if (fogType != BackgroundRenderer.FogType.FOG_TERRAIN) return;

        if (NoRenderEngine.enabled) {
            mv$clearFog();
            ci.cancel();
            return;
        }

        StorageConfig config = ConfigStore.get();
        if (config == null || !config.sectionWorld || !config.waterFogDisabled) return;
        if (camera == null || camera.getSubmersionType() != CameraSubmersionType.WATER) return;

        mv$clearFog();
        ci.cancel();
    }

    /**
     * Ends the terrain fog at the last chunk ring the renderer actually draws.
     *
     * <p>{@code WorldRenderer} only collects chunks whose four horizontal
     * neighbours are loaded, so the visible terrain stops at render distance
     * minus one (176..192 blocks at RD 12), while vanilla's terrain fog only
     * reaches full strength at render distance (192 blocks). The result is a
     * hard cut in front of the fog. Shifting the fog end to
     * {@code (RD - 1) * 16} puts the edge beyond full fog, where the fog colour
     * equals the biome sky colour, so the cut disappears.</p>
     *
     * <p>Only the plain terrain branch is touched: {@code applyFog} is left
     * untouched when it changed the fog end itself (thick fog, blindness,
     * darkness) or when the camera is submerged.</p>
     */
    @Inject(method = "applyFog", at = @At("RETURN"))
    private static void mvp$hideRenderEdge(Camera camera, BackgroundRenderer.FogType fogType,
                                           float viewDistance, boolean thickFog, float tickDelta,
                                           CallbackInfo ci) {
        if (fogType != BackgroundRenderer.FogType.FOG_TERRAIN || thickFog) return;
        if (NoRenderEngine.enabled) return;
        StorageConfig config = ConfigStore.get();
        if (config == null || !config.sectionSky || !config.hideRenderEdge) return;
        if (camera != null && camera.getSubmersionType() != CameraSubmersionType.NONE) return;
        // A changed fog end means vanilla used another branch (status effect,
        // thick fog); leave those distances alone.
        if (RenderSystem.getShaderFogEnd() != viewDistance) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.options == null) return;
        int rd = client.options.getClampedViewDistance();
        float fogEnd = Math.max(16.0F, (rd - 1) * 16.0F);
        if (fogEnd >= viewDistance) return;

        // Same fade band width as vanilla, moved in front of the terrain edge.
        float band = viewDistance / 10.0F;
        if (band < 4.0F) band = 4.0F;
        else if (band > 64.0F) band = 64.0F;
        RenderSystem.setShaderFogStart(Math.max(0.0F, fogEnd - band));
        RenderSystem.setShaderFogEnd(fogEnd);
    }

    private static void mv$clearFog() {
        RenderSystem.setShaderFogStart(FAR_FOG);
        RenderSystem.setShaderFogEnd(FAR_FOG);
    }
}
