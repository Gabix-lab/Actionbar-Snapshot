package me.Gabix.diag;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Wires the diagnostics up: one key to write a report, and a tick handler that
 * notices the key edge.
 *
 * <p>The report only contains timings and settings the player already sees,
 * and it is the fastest way for a player to hand over useful data.</p>
 *
 * <p><b>Key choice.</b> The key used to be F9, but F9 is the recording toggle
 * of the HUD mod. Since the two features now live in separate mods and both
 * read the same key, pressing it would start a recording and write a report at
 * the same time. The dump therefore defaults to F8, and a stored F9 binding is
 * moved to F8 once so existing installations do not keep the clash.</p>
 */
public class DiagnosticsMod implements ClientModInitializer {

    /** The recording toggle of the HUD mod; never claim this key. */
    private static final String RECORDING_KEY = "key.keyboard.f9";

    private static KeyBinding dumpKeyBinding;
    private boolean dumpPressed;

    @Override
    public void onInitializeClient() {
        dumpKeyBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mvp.diag.dump", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F8, "MVP Mod"));

        avoidRecordingKey();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (dumpKeyBinding == null) return;
            if (dumpKeyBinding.isPressed()) {
                if (!dumpPressed) {
                    dumpPressed = true;
                    PerfDiagnostics.dump(client);
                }
            } else {
                dumpPressed = false;
            }
        });
    }

    /**
     * Both mods can be installed, and only then is the F9 clash real. The
     * rebind is applied on every launch rather than written back to the options
     * file: it is idempotent, and it also repairs a stored F9 without needing to
     * know whether the player ever changed the key on purpose.
     */
    private static void avoidRecordingKey() {
        if (!FabricLoader.getInstance().isModLoaded("mvp")) return;
        try {
            if (!RECORDING_KEY.equals(dumpKeyBinding.getBoundKeyTranslationKey())) return;
            dumpKeyBinding.setBoundKey(InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_F8));
            KeyBinding.updateKeysByCode();
        } catch (Throwable ignored) {
            // A key clash is a cosmetic problem; never fail the launch over it.
        }
    }

    /** Used by the config screen button so it shares the dump path. */
    public static void dump(MinecraftClient client) {
        PerfDiagnostics.dump(client);
    }
}
