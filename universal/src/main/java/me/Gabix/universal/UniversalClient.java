package me.Gabix.universal;

import net.fabricmc.api.ClientModInitializer;

/**
 * Client entrypoint of the merged MVP mod.
 *
 * <p>Both halves live in this jar now: the HUD mod starts first, then the
 * optimizer half (culling, chunk loading, FPS limiter, motion
 * blur, recorder and diagnostics). Each half is invoked reflectively so the
 * version-specific prefix is applied once.</p>
 */
public final class UniversalClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        UniversalBootstrap.invoke("me.Gabix.core.ActionbarStorageClient", "onInitializeClient");
        UniversalBootstrap.invoke("me.Gabix.optimizer.OptimizerInit", "onInitializeClient");
    }
}
