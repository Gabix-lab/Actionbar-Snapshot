package me.Gabix.cooldown;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Keeps track of the clones that are currently alive.
 *
 * <p>This is the only place that stores clone lifetimes, so the HUD and the
 * readiness check always agree. A preset may set its own charge limit and
 * lifetime; when it does not, {@link Cooldowns} supplies the baked-in values.</p>
 */
public class CloneManager {
    public static final CloneManager INSTANCE = new CloneManager();

    private final Map<String, List<Integer>> cloneExpiryTicks = new HashMap<>(4);

    public void tick(int currentGlobalTick) {
        for (List<Integer> timers : cloneExpiryTicks.values()) {
            timers.removeIf(expiryTick -> currentGlobalTick >= expiryTick);
        }
    }

    /**
     * Registers a new clone for an item.
     *
     * @param maxCharges  limit from the preset, or 0 to use the config default
     * @param expiryTicks lifetime from the preset, or 0 to use the config default
     * @return true when a clone was actually added
     */
    public boolean spawnClone(String key, int currentGlobalTick, int maxCharges, int expiryTicks) {
        if (key == null) return false;

        int limit = maxCharges > 0 ? maxCharges : Cooldowns.CLONE_MAX_CHARGES;
        int expiry = expiryTicks > 0 ? expiryTicks : Cooldowns.CLONE_EXPIRY_TICKS;

        List<Integer> timers = cloneExpiryTicks.computeIfAbsent(key, k -> new ArrayList<>(2));
        if (timers.size() >= limit) return false;

        timers.add(currentGlobalTick + expiry);
        return true;
    }

    /** True when the item still has a free clone slot. */
    public boolean hasFreeCharge(String key, int maxCharges) {
        int limit = maxCharges > 0 ? maxCharges : Cooldowns.CLONE_MAX_CHARGES;
        return getActiveClonesCount(key) < limit;
    }

    public int getActiveClonesCount(String key) {
        if (key == null) return 0;
        List<Integer> timers = cloneExpiryTicks.get(key);
        return timers == null ? 0 : timers.size();
    }

    public int getActiveClonesCount() {
        int total = 0;
        for (List<Integer> timers : cloneExpiryTicks.values()) {
            total += timers.size();
        }
        return total;
    }

    public int getNextExpiryTick(String key) {
        if (key == null) return 0;
        List<Integer> timers = cloneExpiryTicks.get(key);
        if (timers == null || timers.isEmpty()) return 0;
        int earliest = Integer.MAX_VALUE;
        for (int expiry : timers) {
            if (expiry < earliest) earliest = expiry;
        }
        return earliest;
    }

    public int getNextExpiryTick() {
        int earliest = Integer.MAX_VALUE;
        boolean found = false;
        for (List<Integer> timers : cloneExpiryTicks.values()) {
            for (int expiry : timers) {
                if (expiry < earliest) {
                    earliest = expiry;
                    found = true;
                }
            }
        }
        return found ? earliest : 0;
    }

    public void resetKey(String key) {
        if (key == null) return;
        cloneExpiryTicks.remove(key);
    }

    public void reset() {
        cloneExpiryTicks.clear();
    }
}
