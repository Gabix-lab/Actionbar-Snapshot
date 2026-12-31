package me.Gabix.core;

/**
 * The one owner of the shared {@link StorageConfig} instance.
 *
 * <p>The mod is split into two Fabric mods that ship from this repository: the
 * HUD mod ({@code mvp}) and the optimizer mod ({@code mvp_optimizer}). Both read
 * the same {@code ab-config.json}, and when both are installed they must see the
 * <em>same object</em>; otherwise a toggle in the settings screen would only
 * reach the mod that happened to save it.</p>
 *
 * <p>Each jar carries its own copy of this class, but the copies are byte
 * identical and share one class name, so the class loader resolves both mods to
 * this single class and therefore to this single static field.</p>
 */
public final class ConfigStore {

    private static volatile StorageConfig config;

    private ConfigStore() {
    }

    /**
     * Returns the active config, loading it from disk on first use.
     *
     * <p>Whichever mod initialises first loads the file; the second one adopts
     * the already loaded instance, so there is exactly one object and no
     * half-saved duplicate state.</p>
     */
    public static StorageConfig get() {
        StorageConfig local = config;
        if (local == null) {
            synchronized (ConfigStore.class) {
                local = config;
                if (local == null) {
                    local = StorageConfig.load();
                    config = local;
                }
            }
        }
        return local;
    }

    /** Adopts an already loaded config, keeping a single instance. */
    public static void set(StorageConfig loaded) {
        if (loaded != null) {
            config = loaded;
        }
    }

    /** Drops the cached instance (used by tests and on config reset). */
    public static void clear() {
        config = null;
    }
}
