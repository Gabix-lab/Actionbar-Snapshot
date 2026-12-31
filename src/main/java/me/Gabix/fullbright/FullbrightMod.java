package me.Gabix.fullbright;

import me.Gabix.fullbright.event.ToggleEvent;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Registers the fullbright key. The actual brightness change is done by the
 * mixins; this class only owns the binding.
 *
 * <p>The key is bound to {@code G} by default and is rebindable from
 * Options → Controls → Key Binds under {@code MVP Mod}, like every other key of
 * this mod. Pressing it also flips the menu row, because both read the same
 * config field.</p>
 */
public final class FullbrightMod implements ClientModInitializer {

    private static KeyBinding fullbrightKeyBinding;

    @Override
    public void onInitializeClient() {
        fullbrightKeyBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mvp.fullbright",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_G,
                "MVP Mod"
        ));

        // wasPressed() instead of a manual isPressed() edge: it already filters
        // key repeat and key presses while a screen is open.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (fullbrightKeyBinding.wasPressed()) {
                ToggleEvent.toggle();
            }
        });
    }

    public static KeyBinding getKeyBinding() {
        return fullbrightKeyBinding;
    }
}
