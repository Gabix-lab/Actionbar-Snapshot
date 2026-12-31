package me.Gabix.optimizer;

import me.Gabix.chunk.ChunkFadeManager;
import me.Gabix.chunk.ChunkLoadOptimizer;
import me.Gabix.core.ConfigStore;
import me.Gabix.core.WindowFocusState;
import me.Gabix.diag.DiagnosticsMod;
import me.Gabix.fpsreducer.FpsReducerMod;
import me.Gabix.motionblur.MotionBlurMod;
import me.Gabix.norender.NoRenderMod;
import me.Gabix.recording.RecordingMod;
import me.Gabix.soundreducer.SoundReducerMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Client entrypoint of the MVP Optimizer mod.
 *
 * <p>The mod used to be one jar with the HUD mod. Everything that only exists to
 * raise the frame rate now lives here: entity/particle culling, chunk loading,
 * the FPS limiter, no-render and sound reduction,
 * plus the diagnostics that measure them.</p>
 *
 * <p>Every step is wrapped, because a single failure must not stop the others.
 * A missing feature is annoying; a half-initialised optimizer that also takes
 * the HUD down with it would be much worse.</p>
 */
public final class OptimizerInit implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // Both mods read ab-config.json; ConfigStore hands out the one shared
        // instance so a toggle reaches whichever mod owns the feature.
        safeInit(ConfigStore::get, "ConfigStore");

        safeInit(new NoRenderMod()::onInitializeClient, "NoRenderMod");
        safeInit(new FpsReducerMod()::onInitializeClient, "FpsReducerMod");
        safeInit(new DiagnosticsMod()::onInitializeClient, "DiagnosticsMod");
        safeInit(new SoundReducerMod()::onInitializeClient, "SoundReducerMod");

        // Visual features that change what the game draws belong here; fullbright
        // moved back to the HUD mod, where its toggle row lives.
        safeInit(new MotionBlurMod()::onInitializeClient, "MotionBlurMod");

        // The recorder is a performance feature: it reads the frame back and
        // encodes it on background threads, which is why it lives with the rest
        // of the frame pipeline.
        safeInit(new RecordingMod()::onInitializeClient, "RecordingMod");

        safeInit(ChunkLoadOptimizer::init, "ChunkLoadOptimizer");
        safeInit(ChunkFadeManager::init, "ChunkFadeManager");
        safeInit(WindowFocusState::init, "WindowFocusState");

        // The optimizer has its own settings screen now, so it needs its own key.
        // The HUD menu's jump button is the other way in; this one works without
        // the HUD installed at all.
        safeInit(OptimizerInit::registerMenuKey, "MenuKey");
    }

    /** Opens the optimizer menu; bound to right Ctrl by default, rebindable. */
    private static void registerMenuKey() {
        KeyBinding menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mvp.optimizer.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_CONTROL, "MVP Optimizer"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new OptimizerConfigScreen(ConfigStore.get(), null));
                }
            }
        });
    }

    private static void safeInit(Runnable init, String name) {
        try {
            init.run();
        } catch (Throwable error) {
            System.err.println("[MVP Optimizer] Hiba a " + name + " inicializálásakor:");
            error.printStackTrace();
        }
    }
}
