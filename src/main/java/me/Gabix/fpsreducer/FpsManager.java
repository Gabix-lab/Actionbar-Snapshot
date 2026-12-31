package me.Gabix.fpsreducer;

import me.Gabix.api.WindowFocusEvent;
import me.Gabix.api.WindowFocusListener;
import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;
import net.minecraft.client.MinecraftClient;

import java.util.concurrent.atomic.AtomicBoolean;

public class FpsManager implements WindowFocusListener {
    private static final AtomicBoolean initialized = new AtomicBoolean(false);
    private static boolean isFocused = true;
    private static long fpsIdleStartTime = 0;
    private static boolean vsyncPolicyApplied = false;

    public static void init() {
        if (initialized.compareAndSet(false, true)) {
            WindowFocusEvent.register(new FpsManager());
        }
    }

    @Override
    public void onFocusGained() {
        FpsReducerLogic.reset();
        fpsIdleStartTime = 0;
        isFocused = true;
    }

    @Override
    public void onFocusLost() {
        isFocused = false;
        StorageConfig config = ConfigStore.get();
        if (config == null) return;
        if (!config.fpsLimitOnInactive()) return;

        if (config.fpsLimitImmediateOnInactive()) {
            FpsReducerLogic.setTargetFps(config.fpsLimitValue());
        } else {
            fpsIdleStartTime = System.currentTimeMillis();
        }
    }

    public static void tick() {
        applyVsyncPolicyOnce();

        if (isFocused) return;
        StorageConfig config = ConfigStore.get();
        if (config == null) return;
        if (config.fpsLimitOnInactive() && !config.fpsLimitImmediateOnInactive()
                && fpsIdleStartTime > 0) {
            long waitMillis = (config.fpsLimitMinutes() * 60L + config.fpsLimitSeconds()) * 1000L;
            if (waitMillis == 0 || System.currentTimeMillis() - fpsIdleStartTime >= waitMillis) {
                FpsReducerLogic.setTargetFps(config.fpsLimitValue());
            }
        }
    }

    /**
     * With VSync on the driver caps the frame rate at the monitor refresh, so
     * the unlimited option would silently do nothing. Turn it off once when
     * the player has unlimited FPS enabled and has not asked for VSync.
     */
    private static void applyVsyncPolicyOnce() {
        if (vsyncPolicyApplied) return;
        vsyncPolicyApplied = true;

        StorageConfig config = ConfigStore.get();
        if (config == null || !config.sectionMaxFps || !config.unlimitedFps || config.vsyncEnabled()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.options == null) return;
        try {
            if (client.options.getEnableVsync().getValue()) {
                client.options.getEnableVsync().setValue(false);
                client.options.write();
            }
            if (client.getWindow() != null) {
                client.getWindow().setVsync(false);
            }
        } catch (Throwable ignored) {
            // Older/newer versions may expose a different accessor; the frame
            // cap bypass still works when VSync happens to be off already.
        }
    }
}