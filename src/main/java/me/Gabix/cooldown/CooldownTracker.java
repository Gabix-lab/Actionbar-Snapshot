package me.Gabix.cooldown;

import me.Gabix.core.ActionbarStorageClient;
import me.Gabix.hud.HudMod;

import java.util.HashMap;
import java.util.Map;

/**
 * Stores when the left and right click cooldowns of an item expire.
 *
 * <p>Only the expiry ticks live here; every duration comes from the config.
 * Clone counts are kept by {@link CloneManager}, which is also where the clone
 * lifetime is decided, so there is a single source for both.</p>
 */
public class CooldownTracker {
    public static final CooldownTracker INSTANCE = new CooldownTracker();

    private final Map<String, Integer> leftExpiryTicks = new HashMap<>(16);
    private final Map<String, Integer> rightExpiryTicks = new HashMap<>(16);

    public int getLeftExpiry(String key) {
        return leftExpiryTicks.getOrDefault(key, 0);
    }

    public int getRightExpiry(String key) {
        return rightExpiryTicks.getOrDefault(key, 0);
    }

    public void registerLeftClick(String key, int currentTick, int cooldownTicks) {
        if (key == null || cooldownTicks <= 0) return;
        leftExpiryTicks.put(key, currentTick + cooldownTicks);
    }

    public void registerRightClick(String key, int currentTick, int cooldownTicks) {
        if (key == null || cooldownTicks <= 0) return;
        rightExpiryTicks.put(key, currentTick + cooldownTicks);
    }

    public void resetCooldowns(String key) {
        leftExpiryTicks.put(key, 0);
        rightExpiryTicks.put(key, 0);
        CloneManager.INSTANCE.resetKey(key);
    }

    public boolean isReady(String key, ActionbarStorageClient.SlotSettings settings, int currentTick, int currentMana, boolean isRightCheck) {
        if (key == null || settings == null) return false;

        int maxMana = HudMod.getManaManager().getMaxMana();
        int tolerance = (int) (maxMana * 0.025);
        int effectiveMana = currentMana + tolerance;

        if (!isRightCheck) {
            return currentTick >= getLeftExpiry(key) && effectiveMana >= settings.leftMana();
        }

        return currentTick >= getRightExpiry(key)
                && effectiveMana >= settings.rightMana()
                && CloneManager.INSTANCE.hasFreeCharge(key, settings.maxCharges());
    }
}
