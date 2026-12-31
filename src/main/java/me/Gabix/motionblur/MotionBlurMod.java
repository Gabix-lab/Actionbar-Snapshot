package me.Gabix.motionblur;

import com.mojang.blaze3d.systems.RenderSystem;
import ladysnake.satin.api.event.PostWorldRenderCallback;
import ladysnake.satin.api.managed.ManagedShaderEffect;
import ladysnake.satin.api.managed.ShaderEffectManager;
import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;
import me.Gabix.core.StorageConfigSaver;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

public class MotionBlurMod implements ClientModInitializer {
    private static ManagedShaderEffect motionBlurEffect;
    private static boolean enabled = false;
    private static boolean needReset = false;
    private static KeyBinding toggleKey;
    private static Vec3d prevCameraPos = Vec3d.ZERO;

    /** A config képernyő állította át a kapcsolót; a következő tickben vesszük át. */
    private static boolean configDriven = false;

    private static final Matrix4f prevModelView = new Matrix4f();
    private static final Matrix4f prevProjection = new Matrix4f();
    private static final Matrix4f tempModelView = new Matrix4f();
    private static final Matrix4f tempProjection = new Matrix4f();
    private static final Matrix4f tempMvInverse = new Matrix4f();
    private static final Matrix4f tempProjInverse = new Matrix4f();

    /**
     * A config képernyő hívja, amikor a motion blur kapcsolót átállítja.
     * Az érték a configba is bekerül, így újraindítás után is megmarad.
     */
    public static void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        configDriven = true;
        if (enabled) needReset = true;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    @Override
    public void onInitializeClient() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mvp.motionBlur",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                "MotionBlur"
        ));

        // A config a keybindnél később is betöltődhet, ezért az első tickben is átvesszük.
        enabled = readConfigEnabled();

        motionBlurEffect = ShaderEffectManager.getInstance()
                .manage(new Identifier("mvp", "shaders/post/motion_blur.json"));

        PostWorldRenderCallback.EVENT.register((camera, tickDelta, nanoTime) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.world == null) return;

            if (enabled && motionBlurEffect != null) {
                Vec3d currentCameraPos = camera.getPos();

                tempModelView.set(RenderSystem.getModelViewMatrix());
                tempProjection.set(RenderSystem.getProjectionMatrix());
                tempMvInverse.set(tempModelView).invert();
                tempProjInverse.set(tempProjection).invert();

                if (needReset) {
                    prevCameraPos = currentCameraPos;
                    prevModelView.set(tempModelView);
                    prevProjection.set(tempProjection);
                    needReset = false;
                }

                motionBlurEffect.setUniformValue("BlendFactor", currentStrength());
                motionBlurEffect.setUniformValue("motionBlurSamples", currentSamples());
                motionBlurEffect.setUniformValue("useDepth", 1);
                motionBlurEffect.setUniformValue("blurAlgorithm", 0);

                motionBlurEffect.setUniformValue("cameraPos",
                        (float) currentCameraPos.x, (float) currentCameraPos.y, (float) currentCameraPos.z);
                motionBlurEffect.setUniformValue("prevCameraPos",
                        (float) prevCameraPos.x, (float) prevCameraPos.y, (float) prevCameraPos.z);

                motionBlurEffect.setUniformValue("mvInverse", tempMvInverse);
                motionBlurEffect.setUniformValue("projInverse", tempProjInverse);
                motionBlurEffect.setUniformValue("prevModelView", prevModelView);
                motionBlurEffect.setUniformValue("prevProjection", prevProjection);

                motionBlurEffect.render(tickDelta);

                prevCameraPos = currentCameraPos;
                prevModelView.set(tempModelView);
                prevProjection.set(tempProjection);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            syncFromConfig();

            while (toggleKey.wasPressed()) {
                enabled = !enabled;
                configDriven = false;

                if (enabled) {
                    needReset = true;
                }

                persistConfigEnabled();

                if (client.player != null) {
                    Text statusText = enabled
                            ? Text.literal("ON").formatted(Formatting.GREEN)
                            : Text.literal("OFF").formatted(Formatting.RED);

                    Text message = Text.literal("\u00a77[GabixMod] \u00a7fMotionBlur: ").append(statusText);
                    client.player.sendMessage(message, true);
                }
            }
        });
    }

    /**
     * Ha a config képernyőn billentették át a kapcsolót, itt vesszük át.
     * A keybinddal beállított állapotot ez nem írja felül.
     */
    private static void syncFromConfig() {
        if (!configDriven) return;

        boolean fromConfig = readConfigEnabled();
        if (fromConfig != enabled) {
            enabled = fromConfig;
            if (enabled) needReset = true;
        }
        configDriven = false;
    }

    private static boolean readConfigEnabled() {
        try {
            StorageConfig config = ConfigStore.get();
            return config != null && config.sectionMotionBlur && config.motionBlurEnabled;
        } catch (Exception e) {
            return false;
        }
    }

    private static float currentStrength() {
        float fallback = 0.7f;
        try {
            StorageConfig config = ConfigStore.get();
            if (config == null || !config.sectionMotionBlur) return fallback;
            return clamp(config.motionBlurStrength, 0.0f, 0.9f);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static int currentSamples() {
        int fallback = 7;
        try {
            StorageConfig config = ConfigStore.get();
            if (config == null || !config.sectionMotionBlur) return fallback;
            return Math.max(4, Math.min(32, config.motionBlurSamples));
        } catch (Exception e) {
            return fallback;
        }
    }

    private static float clamp(float value, float min, float max) {
        if (Float.isNaN(value)) return min;
        return Math.max(min, Math.min(max, value));
    }

    /** Keybinddal átállított állapot mentése, hogy újraindítás után is megmaradjon. */
    private static void persistConfigEnabled() {
        try {
            StorageConfig config = ConfigStore.get();
            if (config == null || config.motionBlurEnabled == enabled) return;
            config.motionBlurEnabled = enabled;
            StorageConfigSaver.requestSave(config);
        } catch (Exception ignored) {
        }
    }
}
