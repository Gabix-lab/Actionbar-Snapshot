package me.Gabix.cooldown;

/**
 * Cooldown values that are baked into the mod.
 *
 * <p>These used to be part of the config screen. They are now fixed constants,
 * kept in one place so the HUD, the clone manager and the cooldown tracker all
 * read the same numbers instead of repeating them.</p>
 */
public final class Cooldowns {
    /** Lidérc set swap cooldown, in ticks (2400 = 2 minutes). */
    public static final int LIDERC_TICKS = 2400;

    /** Default clone lifetime in ticks, used when an item preset does not set one. */
    public static final int CLONE_EXPIRY_TICKS = 227;

    /** Default simultaneous clone limit, used when an item preset does not set one. */
    public static final int CLONE_MAX_CHARGES = 2;

    private Cooldowns() {
    }
}
