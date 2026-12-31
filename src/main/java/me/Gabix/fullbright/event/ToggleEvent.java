package me.Gabix.fullbright.event;

import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;
import me.Gabix.core.StorageConfigSaver;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

/**
 * Fullbright: forces the vanilla gamma option to a value the slider cannot reach.
 *
 * <p>Vanilla clamps gamma to 0..1, and even 1 leaves the caves dark because the
 * brightness slider only lifts the ambient term a little. Raising the stored
 * value does not work either: the option class clamps it again on the way in and
 * on the way out. So the state lives here as a flag, and the two mixins in
 * {@code me.Gabix.fullbright.mixin} make the option report a much larger value
 * while it is set, without ever writing that value to {@code options.txt}.</p>
 *
 * <p>The flag is a normal config field, so it survives a restart and the HUD
 * menu can draw it as an ordinary toggle row. When the optimizer mod was the
 * owner of this feature the state was a static that reset on every world join;
 * sharing it through {@link StorageConfig} keeps the toggle and the keybind in
 * step even though both mods read the same file.</p>
 */
public final class ToggleEvent {

    /** Gamma reported while fullbright is on. Well above vanilla's 0..1 range. */
    public static final double MAX_GAMMA = 100.0;

    /**
     * True while {@code options.txt} is being written.
     *
     * <p>The write path reads every option, so without this flag the forced
     * value would be saved to disk as the player's brightness, and switching
     * fullbright off later would leave the world washed out.</p>
     */
    public static volatile boolean isSaving;

    private ToggleEvent() {
    }

    private static StorageConfig config() {
        return ConfigStore.get();
    }

    public static boolean isFullbrightEnabled() {
        StorageConfig live = config();
        return live == null || (live.sectionLighting && live.fullbright);
    }

    /** Writes the state to the shared config; used by the menu row and the key. */
    public static void setEnabled(boolean enabled) {
        StorageConfig live = config();
        if (live == null || live.fullbright == enabled) return;
        live.fullbright = enabled;
        StorageConfigSaver.requestSave(live);
    }

    /** Flips the state and reports it on the action bar. */
    public static void toggle() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.options == null) return;

        boolean next = !isFullbrightEnabled();
        setEnabled(next);
        client.player.sendMessage(
                Text.literal("§7[GabixMod] §fFullbright: " + (next ? "§aON" : "§cOFF")), true);
    }
}
