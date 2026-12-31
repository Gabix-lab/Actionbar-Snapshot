package me.Gabix.core;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Connects the MVP mod to the optional Developer addon.
 *
 * <p>The Developer mod is a separate jar whose classes are relocated under a
 * per-Minecraft-version prefix, so the main mod cannot link against them at
 * compile time. The bridge checks that the addon is loaded and calls its
 * {@code DevAccess.setToolsEnabled(true)} through reflection.</p>
 */
public final class DeveloperAddonBridge {
    private static final String MOD_ID = "developer";
    /**
     * Built from separate parts so the jar relocator does not prefix the
     * string with the main mod's own package relocation.
     */
    private static final String DEV_ACCESS = String.join(".",
            "me", "Gabix", "developer", "DevAccess");

    private DeveloperAddonBridge() {
    }

    /** True when the Developer addon is loaded alongside this mod. */
    public static boolean isLoaded() {
        try {
            return FabricLoader.getInstance().isModLoaded(MOD_ID);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Unlocks the developer tools of the loaded Developer addon.
     *
     * @return true when the addon was loaded and the switch was called
     */
    public static boolean unlock() {
        if (!isLoaded()) return false;

        String prefix = currentPrefix();
        if (prefix != null) {
            if (invokeUnlock(prefix)) return true;
        }
        for (String candidate : new String[]{"dev_1201", "dev_120", "dev_1194"}) {
            if (candidate.equals(prefix)) continue;
            if (invokeUnlock(candidate)) return true;
        }
        // Fallback for a development build where the addon is not relocated.
        return invokeUnlock("");
    }

    private static boolean invokeUnlock(String prefix) {
        String className = prefix.isEmpty()
                ? DEV_ACCESS
                : prefix + "." + DEV_ACCESS;
        try {
            Class<?> access = Class.forName(className, true, DeveloperAddonBridge.class.getClassLoader());
            access.getMethod("setToolsEnabled", boolean.class).invoke(null, true);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String currentPrefix() {
        try {
            String minecraft = FabricLoader.getInstance()
                    .getModContainer("minecraft")
                    .map(container -> container.getMetadata().getVersion().getFriendlyString())
                    .orElse("");
            // Check 1.20.1 before 1.20 because both strings share a prefix.
            if (minecraft.startsWith("1.20.1")) return "dev_1201";
            if (minecraft.startsWith("1.20")) return "dev_120";
            if (minecraft.startsWith("1.19.4")) return "dev_1194";
        } catch (Throwable ignored) {
        }
        return null;
    }
}
