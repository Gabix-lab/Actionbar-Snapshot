package me.Gabix.recording;

import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;
import me.Gabix.core.Translation;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Starts and stops screen recording from a keybind.
 *
 * <p>The recording itself lives in {@link ScreenRecorder}; this class only
 * handles the key, the folder from the config, and the chat feedback.</p>
 */
public class RecordingMod implements ClientModInitializer {

    private static KeyBinding recordKey;

    @Override
    public void onInitializeClient() {
        recordKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mvp.record", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F9, "MVP Mod"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (recordKey == null) return;
            while (recordKey.wasPressed()) {
                toggle(client);
            }
        });
    }

    public static KeyBinding getRecordKey() {
        return recordKey;
    }

    /** Start or stop, used by the button on the Recording tab. */
    public static void toggleNow() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        // Chat feedback is fine with a screen open, the recording is not.
        toggle(client);
    }

    private static void toggle(MinecraftClient client) {
        StorageConfig config = ConfigStore.get();

        if (ScreenRecorder.isActive()) {
            File file = ScreenRecorder.stop();
            long frames = ScreenRecorder.getFramesWritten();
            if (file != null) {
                client.inGameHud.getChatHud().addMessage(Text.literal(
                        Translation.tr("§c§l[REC] §r§7Elmentve: §f" + file.getName()
                                + " §7(" + frames + " kocka)")));
            } else {
                client.inGameHud.getChatHud().addMessage(Text.literal(Translation.tr("§c[REC] A felvétel leállt.")));
            }
            return;
        }

        File folder = resolveFolder(config);
        File file = ScreenRecorder.start(
                folder,
                config == null || !config.sectionRecording ? 2 : config.recordingQuality,
                config == null || !config.sectionRecording ? 60 : config.recordingFps,
                config == null || !config.sectionRecording ? 85 : config.recordingJpegQuality);

        if (file == null) {
            client.inGameHud.getChatHud().addMessage(Text.literal(
                    Translation.tr("§c[REC] A felvétel nem indult el. Ellenőrizd a mappát a beállításokban.")));
            return;
        }

        client.inGameHud.getChatHud().addMessage(Text.literal(
                Translation.tr("§c§l[REC] §r§7Felvétel → §f" + file.getName()
                        + " §7(" + ScreenRecorder.qualityName(config == null || !config.sectionRecording ? 2 : config.recordingQuality)
                        + ", " + (config == null || !config.sectionRecording ? 60 : config.recordingFps) + " fps)")));
    }

    /** Turns the configured folder into an absolute directory. */
    public static File resolveFolder(StorageConfig config) {
        String configured = config == null || !config.sectionSaving ? null : config.recordingFolder;
        if (configured == null || configured.trim().isEmpty()) configured = "recordings";

        File gameDir = FabricLoader.getInstance().getGameDir().toFile();
        try {
            Path path = Paths.get(configured.trim());
            File dir = path.isAbsolute() ? path.toFile() : new File(gameDir, configured.trim());
            return dir.getAbsoluteFile();
        } catch (InvalidPathException e) {
            return new File(gameDir, "recordings").getAbsoluteFile();
        }
    }

    /** Records once and opens the folder, used by the config screen button. */
    public static void openFolder(File folder) {
        try {
            if (folder != null && folder.exists()) {
                Util.getOperatingSystem().open(folder);
            }
        } catch (Throwable ignored) {
            // Opening a folder is a convenience; failing it must not break anything.
        }
    }
}
