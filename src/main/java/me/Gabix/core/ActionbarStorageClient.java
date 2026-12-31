package me.Gabix.core;

import me.Gabix.badge.ModPlayerTracker;
import me.Gabix.badge.ModServerClient;
import me.Gabix.boss.BossMod;
import me.Gabix.cooldown.CloneManager;
import me.Gabix.cooldown.CooldownMod;
import me.Gabix.cooldown.CooldownTracker;
import me.Gabix.cooldown.LidercSetTracker;
import me.Gabix.fullbright.FullbrightMod;
import me.Gabix.hud.HudMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.BowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ActionbarStorageClient implements ClientModInitializer {
    private static ActionbarStorageClient instance;
    private static net.minecraft.client.option.KeyBinding configKeyBinding;
    private int globalTickCounter = 0;
    private int heartbeatCounter = 0;
    private int fetchCounter = 0;
    private boolean wasAttackKeyPressedLastTick = false;
    private boolean wasUseKeyPressedLastTick = false;

    public static ActionbarStorageClient getInstance() {
        if (instance == null) {
            instance = new ActionbarStorageClient();
        }
        return instance;
    }

    /** A beallitasok menujet nyito billentyu (a jatekban es a fomenuben is). */
    public static net.minecraft.client.option.KeyBinding getConfigKeyBinding() {
        return configKeyBinding;
    }

    /**
     * The shared config instance.
     *
     * <p>Delegates to {@link ConfigStore}, which owns the single
     * {@link StorageConfig} object. When the MVP Optimizer mod is installed next
     * to this one, both mods resolve to the same class and therefore the same
     * object, so a setting changed in one mod is visible in the other.</p>
     */
    public static StorageConfig getConfig() {
        return ConfigStore.get();
    }

    public int getGlobalTickCounter() {
        return globalTickCounter;
    }

    @Override
    public void onInitializeClient() {
        instance = this;
        LoadProfiler.phaseStart("config");
        // Loads on first use; if the optimizer mod initialised first, this call
        // adopts the instance it already loaded instead of reading the file again.
        ConfigStore.get();
        LoadProfiler.phaseEnd();

        LoadProfiler.phaseStart("resource-pack");
        ResourceManagerHelper.registerBuiltinResourcePack(
                new Identifier("mvp", "mvp_resources"),
                FabricLoader.getInstance().getModContainer("mvp").orElseThrow(),
                Text.literal("MVP Font"),
                ResourcePackActivationType.ALWAYS_ENABLED
        );
        LoadProfiler.phaseEnd();

        safeInit(() -> phaseInit(() -> new HudMod().onInitializeClient(), "HudMod"), "HudMod");
        safeInit(() -> phaseInit(() -> new CooldownMod().onInitializeClient(), "CooldownMod"), "CooldownMod");
        safeInit(() -> phaseInit(() -> new BossMod().onInitializeClient(), "BossMod"), "BossMod");
        // Fullbright belongs to the HUD mod: it changes what the game draws, and
        // its row and its key share the same config flag.
        safeInit(() -> phaseInit(() -> new FullbrightMod().onInitializeClient(), "FullbrightMod"), "FullbrightMod");
        safeInit(() -> phaseInit(WindowFocusState::init, "WindowFocusState"), "WindowFocusState");
        if ("1".equals(System.getenv("MVP_RUNTIME_TEST"))) {
            safeInit(HotPathRuntimeSelfTest::register, "HotPathRuntimeSelfTest");
        }
        LoadProfiler.initDone();

        // Everything that only raises the frame rate lives in the MVP Optimizer
        // mod: it is a separate jar with its own entrypoint, so it is not started
        // from here. Players may install either mod, or both together.

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            LoadProfiler.join();
            if (client.getSession() != null) {
                UUID selfUuid = getSelfUuid(client);
                if (selfUuid != null) {
                    ModServerClient.sendHeartbeatAsync(selfUuid);
                    ModServerClient.fetchUsersAsync();
                }
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            if (client.getSession() != null) {
                UUID selfUuid = getSelfUuid(client);
                if (selfUuid != null) {
                    ModServerClient.sendLogoutAsync(selfUuid);
                }
            }
            ModPlayerTracker.clear();
            HudMod.getArrowCounter().reset();
            LidercSetTracker.INSTANCE.reset();
            CloneManager.INSTANCE.reset();
        });

        configKeyBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mvp.openConfig", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "MVP Mod"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;

            globalTickCounter++;
            CloneManager.INSTANCE.tick(globalTickCounter);
            LoadProfiler.clientTick(true);
            if (LoadProfiler.ENABLED
                    && !(client.currentScreen instanceof net.minecraft.client.gui.screen.DownloadingTerrainScreen)) {
                LoadProfiler.worldReady();
            }
            HudMod.getFpsCpsCounter().tick(client);
            HudMod.getArrowCounter().tick(client);
            LidercSetTracker.INSTANCE.tick(client, globalTickCounter);

            heartbeatCounter++;
            fetchCounter++;
            if (client.getSession() != null && heartbeatCounter >= 400) {
                heartbeatCounter = 0;
                UUID selfUuid = getSelfUuid(client);
                if (selfUuid != null) ModServerClient.sendHeartbeatAsync(selfUuid);
            }
            if (client.getSession() != null && fetchCounter >= 600) {
                fetchCounter = 0;
                ModServerClient.fetchUsersAsync();
            }

            int activeSlot = client.player.getInventory().selectedSlot;
            boolean slotEnabled = activeSlot >= 0 && activeSlot < 9 && getConfig().isHudSlotEnabled(activeSlot);

            boolean isAttackPressedNow = client.options.attackKey.isPressed();
            boolean isLeftClicked = isAttackPressedNow && !wasAttackKeyPressedLastTick;

            boolean isUsePressedNow = client.options.useKey.isPressed();
            boolean isUsePressedEdge = isUsePressedNow && !wasUseKeyPressedLastTick;

            boolean hasBowInOffhand = isOffhandBow(client);

            boolean isRightClicked = hasBowInOffhand
                    ? isUsePressedEdge
                    : isUsePressedNow;

            if (slotEnabled) {
                while (CooldownMod.resetCooldownKeyBinding.wasPressed()) {
                    SlotSettings settings = getSlotSettings(activeSlot);
                    if (settings != null && settings.cooldownKey() != null) {
                        CooldownTracker.INSTANCE.resetCooldowns(settings.cooldownKey());
                        CloneManager.INSTANCE.resetKey(settings.cooldownKey());
                    }
                }
                if (isLeftClicked) handleLeftClick(client, activeSlot);
                if (isRightClicked) handleRightClick(client, activeSlot, isUsePressedEdge);
            } else {
                while (CooldownMod.resetCooldownKeyBinding.wasPressed()) {}
            }

            wasAttackKeyPressedLastTick = isAttackPressedNow;
            wasUseKeyPressedLastTick = isUsePressedNow;
        });
    }

    private boolean isOffhandBow(MinecraftClient client) {
        if (client.player == null) return false;
        ItemStack offhandStack = client.player.getOffHandStack();
        return !offhandStack.isEmpty() && offhandStack.getItem() instanceof BowItem;
    }

    private void handleLeftClick(MinecraftClient client, int activeSlot) {
        if (isOffhandBow(client) && client.options.useKey.isPressed()) {
            return;
        }

        ItemStack mainhandStack = client.player.getMainHandStack();
        if (!mainhandStack.isEmpty()) {
            SlotSettings settings = getSlotSettings(activeSlot);
            if (settings != null && settings.cooldownKey() != null && settings.leftCD() > 0) {
                if (CooldownTracker.INSTANCE.isReady(settings.cooldownKey(), settings, globalTickCounter, HudMod.getManaManager().getCurrentMana(), false)) {
                    CooldownTracker.INSTANCE.registerLeftClick(settings.cooldownKey(), globalTickCounter, settings.leftCD());
                }
            }
        }

        ItemStack offhandStack = client.player.getOffHandStack();
        if (isOffhandLeftClickable(offhandStack)) {
            SlotSettings offhandSettings = getSettingsForItem(offhandStack);
            if (offhandSettings != null && offhandSettings.cooldownKey() != null && offhandSettings.leftCD() > 0) {
                if (CooldownTracker.INSTANCE.isReady(offhandSettings.cooldownKey(), offhandSettings, globalTickCounter, HudMod.getManaManager().getCurrentMana(), false)) {
                    CooldownTracker.INSTANCE.registerLeftClick(offhandSettings.cooldownKey(), globalTickCounter, offhandSettings.leftCD());
                }
            }
        }
    }

    private void handleRightClick(MinecraftClient client, int activeSlot, boolean isUsePressedEdge) {
        boolean sneaking = client.player.isSneaking();

        ItemStack offhandStack = client.player.getOffHandStack();
        SlotSettings offhandSettings = getSettingsForItem(offhandStack);
        boolean offhandReady = false;
        if (offhandSettings != null && offhandSettings.cooldownKey() != null && offhandSettings.rightCD() > 0
                && isRightClickAllowed(offhandSettings, sneaking, isUsePressedEdge)) {
            if (CooldownTracker.INSTANCE.isReady(offhandSettings.cooldownKey(), offhandSettings, globalTickCounter, HudMod.getManaManager().getCurrentMana(), true)) {
                offhandReady = true;
            }
        }

        SlotSettings mainhandSettings = getSlotSettings(activeSlot);
        boolean mainhandReady = false;
        if (mainhandSettings != null && mainhandSettings.cooldownKey() != null && mainhandSettings.rightCD() > 0
                && isRightClickAllowed(mainhandSettings, sneaking, isUsePressedEdge)) {
            if (CooldownTracker.INSTANCE.isReady(mainhandSettings.cooldownKey(), mainhandSettings,
                    globalTickCounter, HudMod.getManaManager().getCurrentMana(), true)) {
                mainhandReady = true;
            }
        }

        if (offhandReady && offhandSettings != null && offhandSettings.cooldownKey() != null) {
            CooldownTracker.INSTANCE.registerRightClick(offhandSettings.cooldownKey(), globalTickCounter,
                    offhandSettings.rightCD());
            if (offhandSettings.spawnsClone()) {
                CloneManager.INSTANCE.spawnClone(offhandSettings.cooldownKey(), globalTickCounter,
                        offhandSettings.maxCharges(), offhandSettings.cloneExpiryTicks());
            }
        }

        if (mainhandReady && mainhandSettings != null && mainhandSettings.cooldownKey() != null) {
            CooldownTracker.INSTANCE.registerRightClick(mainhandSettings.cooldownKey(), globalTickCounter,
                    mainhandSettings.rightCD());
            if (mainhandSettings.spawnsClone()) {
                CloneManager.INSTANCE.spawnClone(mainhandSettings.cooldownKey(), globalTickCounter,
                        mainhandSettings.maxCharges(), mainhandSettings.cloneExpiryTicks());
            }
        }
    }

    private static boolean isRightClickAllowed(SlotSettings settings, boolean sneaking, boolean isUsePressedEdge) {
        if (!settings.sneakShotOnly()) return true;
        return sneaking && isUsePressedEdge;
    }

    private boolean isOffhandLeftClickable(ItemStack offhandStack) {
        if (offhandStack.isEmpty()) return false;
        if (offhandStack.getItem() instanceof BowItem) {
            return true;
        }
        String offhandId = Registries.ITEM.getId(offhandStack.getItem()).toString();
        if (offhandId.equals("minecraft:paper") && offhandStack.hasNbt() && offhandStack.getNbt().contains("CustomModelData")) {
            return offhandStack.getNbt().getInt("CustomModelData") == 585;
        }
        return false;
    }

    private static void phaseInit(Runnable init, String name) {
        LoadProfiler.phaseStart(name);
        try {
            init.run();
        } finally {
            LoadProfiler.phaseEnd();
        }
    }

    private static void safeInit(Runnable init, String name) {
        try {
            init.run();
        } catch (Exception e) {
            System.err.println("[MVP] Hiba a " + name + " inicializálásakor:");
            e.printStackTrace();
        }
    }

    private static UUID getSelfUuid(MinecraftClient client) {
        if (client.getSession() == null) return null;
        UUID uuid = client.getSession().getUuidOrNull();
        if (uuid == null) {
            String username = client.getSession().getUsername();
            if (username != null && !username.isEmpty()) {
                uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8));
            }
        }
        return uuid;
    }

    public static SlotSettings getSlotSettings(int slot) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || slot < 0 || slot > 8) return null;
        return getSettingsForItem(client.player.getInventory().getStack(slot));
    }

    // ------------------------------------------------------------------
    // Preset index
    //
    // The HUD asks for the settings of every visible slot once per second
    // and after every inventory change, and the click handlers ask on every
    // use. The old lookup flattened the item id into a string and walked
    // both preset lists, allocating a key and the item name on every call,
    // even when the item had no preset at all. This index resolves each
    // preset's item once and groups the presets by it. The preset objects
    // are kept by reference, so cooldown/mana edits are still read live;
    // only structural changes (reloaded config, replaced/resized list, or a
    // preset whose item id / custom model data changed in place) rebuild it.
    // ------------------------------------------------------------------

    /** One indexed preset plus the key fields it was indexed under. */
    private static final class PresetEntry {
        final StorageConfig.ItemPreset preset;
        final String itemId;
        final int customModelData;
        final String globalKey;
        /** Non-null only for the leveled items that keep a per-level key. */
        final String levelKeyPrefix;

        PresetEntry(StorageConfig.ItemPreset preset, String itemId, int customModelData) {
            this.preset = preset;
            this.itemId = itemId;
            this.customModelData = customModelData;
            String key = itemId + ":" + customModelData;
            this.globalKey = key;
            boolean perLevelKey = customModelData == 7000 || customModelData == 7001
                    || customModelData == 7002 || customModelData == 7003;
            this.levelKeyPrefix = perLevelKey ? key + ":" : null;
        }

        boolean stillMatches(StorageConfig.ItemPreset live) {
            return live.itemId == itemId && live.customModelData == customModelData;
        }
    }

    private static StorageConfig presetIndexConfig;
    private static List<StorageConfig.ItemPreset> presetIndexNormal;
    private static int presetIndexNormalSize = -1;
    private static List<StorageConfig.LeveledItemPreset> presetIndexLeveled;
    private static int presetIndexLeveledSize = -1;
    private static Map<Item, List<PresetEntry>> presetNormalIndex = java.util.Collections.emptyMap();
    private static Map<Item, List<PresetEntry>> presetLeveledIndex = java.util.Collections.emptyMap();

    private static void ensurePresetIndex(StorageConfig config) {
        List<StorageConfig.ItemPreset> normal = config.activeNormalItems();
        List<StorageConfig.LeveledItemPreset> leveled = config.activeLeveledItems();
        int normalSize = normal == null ? -1 : normal.size();
        int leveledSize = leveled == null ? -1 : leveled.size();
        if (config == presetIndexConfig && normal == presetIndexNormal && leveled == presetIndexLeveled
                && normalSize == presetIndexNormalSize && leveledSize == presetIndexLeveledSize) {
            return;
        }
        rebuildPresetIndex(config, normal, leveled, normalSize, leveledSize);
    }

    private static void invalidatePresetIndex() {
        presetIndexConfig = null;
        presetIndexNormal = null;
        presetIndexNormalSize = -1;
        presetIndexLeveled = null;
        presetIndexLeveledSize = -1;
    }

    private static void rebuildPresetIndex(StorageConfig config,
                                           List<StorageConfig.ItemPreset> normal,
                                           List<StorageConfig.LeveledItemPreset> leveled,
                                           int normalSize, int leveledSize) {
        Map<Item, List<PresetEntry>> normalMap = new IdentityHashMap<>();
        if (normal != null) {
            for (int i = 0; i < normal.size(); i++) {
                StorageConfig.ItemPreset preset = normal.get(i);
                if (preset == null) continue;
                Item item = resolvePresetItem(preset.itemId);
                if (item == null) continue;
                List<PresetEntry> bucket = normalMap.get(item);
                if (bucket == null) {
                    bucket = new ArrayList<>(2);
                    normalMap.put(item, bucket);
                }
                bucket.add(new PresetEntry(preset, preset.itemId, preset.customModelData));
            }
        }
        Map<Item, List<PresetEntry>> leveledMap = new IdentityHashMap<>();
        if (leveled != null) {
            for (int i = 0; i < leveled.size(); i++) {
                StorageConfig.LeveledItemPreset preset = leveled.get(i);
                if (preset == null) continue;
                Item item = resolvePresetItem(preset.itemId);
                if (item == null) continue;
                List<PresetEntry> bucket = leveledMap.get(item);
                if (bucket == null) {
                    bucket = new ArrayList<>(2);
                    leveledMap.put(item, bucket);
                }
                bucket.add(new PresetEntry(preset, preset.itemId, preset.customModelData));
            }
        }
        presetNormalIndex = normalMap;
        presetLeveledIndex = leveledMap;
        presetIndexConfig = config;
        presetIndexNormal = normal;
        presetIndexNormalSize = normalSize;
        presetIndexLeveled = leveled;
        presetIndexLeveledSize = leveledSize;
    }

    /** Resolves a preset item id with the exact-string semantics of the old compare. */
    private static Item resolvePresetItem(String itemId) {
        if (itemId == null) return null;
        Identifier id = Identifier.tryParse(itemId);
        if (id == null) return null;
        Item item = Registries.ITEM.get(id);
        if (item == null) return null;
        return Registries.ITEM.getId(item).toString().equals(itemId) ? item : null;
    }

    public static SlotSettings getSettingsForItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        StorageConfig config = getConfig();
        if (config == null) return null;

        int customModelData = 0;
        if (stack.hasNbt() && stack.getNbt().contains("CustomModelData")) {
            customModelData = stack.getNbt().getInt("CustomModelData");
        }
        Item item = stack.getItem();

        // Second pass only runs when an in-place edit was seen and the index
        // had to be dropped and rebuilt.
        for (int attempt = 0; attempt < 2; attempt++) {
            ensurePresetIndex(config);

            List<PresetEntry> normalEntries = presetNormalIndex.get(item);
            if (normalEntries != null) {
                boolean stale = false;
                for (int i = 0; i < normalEntries.size(); i++) {
                    PresetEntry entry = normalEntries.get(i);
                    if (!entry.stillMatches(entry.preset)) {
                        stale = true;
                        break;
                    }
                    if (entry.customModelData != customModelData) continue;
                    StorageConfig.ItemPreset preset = entry.preset;
                    String displayName = stack.getName().getString();
                    return new SlotSettings(entry.globalKey, displayName,
                            preset.leftCD, preset.rightCD, preset.leftMana, preset.rightMana,
                            preset.autoMode, preset.maxCharges, preset.sneakShotOnly,
                            preset.spawnsClone, preset.cloneExpiryTicks);
                }
                if (stale) {
                    invalidatePresetIndex();
                    continue;
                }
            }

            List<PresetEntry> leveledEntries = presetLeveledIndex.get(item);
            if (leveledEntries != null) {
                boolean stale = false;
                for (int i = 0; i < leveledEntries.size(); i++) {
                    PresetEntry entry = leveledEntries.get(i);
                    if (!entry.stillMatches(entry.preset)) {
                        stale = true;
                        break;
                    }
                    if (entry.customModelData != customModelData) continue;
                    StorageConfig.LeveledItemPreset preset = (StorageConfig.LeveledItemPreset) entry.preset;
                    String displayName = stack.getName().getString();
                    int leftCd = preset.leftCD, rightCd = preset.rightCD;
                    int leftMana = preset.leftMana, rightMana = preset.rightMana;
                    String levelKey = entry.globalKey;
                    if (preset.levels != null && displayName != null) {
                        for (StorageConfig.ItemLevel lvl : preset.levels) {
                            if (displayName.contains(lvl.levelNameIndicator)) {
                                leftCd = lvl.leftCD;
                                rightCd = lvl.rightCD;
                                leftMana = lvl.leftMana;
                                rightMana = lvl.rightMana;
                                if (entry.levelKeyPrefix != null) {
                                    levelKey = entry.levelKeyPrefix + lvl.levelNameIndicator;
                                }
                                break;
                            }
                        }
                    }
                    return new SlotSettings(levelKey, displayName, leftCd, rightCd,
                            leftMana, rightMana, preset.autoMode, preset.maxCharges,
                            preset.sneakShotOnly, preset.spawnsClone, preset.cloneExpiryTicks);
                }
                if (stale) {
                    invalidatePresetIndex();
                    continue;
                }
            }

            return null;
        }
        return null;
    }

    public record SlotSettings(String cooldownKey, String displayName, int leftCD, int rightCD, int leftMana, int rightMana, int autoMode, int maxCharges, boolean sneakShotOnly, boolean spawnsClone, int cloneExpiryTicks) {}
}