package me.Gabix.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class StorageConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final File CONFIG_FILE = FabricLoader.getInstance().getConfigDir().resolve("ab-config.json").toFile();
    private static final StorageConfig DEFAULT_INSTANCE = new StorageConfig();

    public boolean[] hudSlotsEnabled = {true, true, true, true, true, true, true, true, true};
    public transient List<ItemPreset> normalItems;
    public transient List<LeveledItemPreset> leveledItems;
    public transient String selectedBossNotification = "Ki";
    public boolean autoBossDetection = true;
    public boolean showMana = true;
    public boolean showDamage = true;
    public boolean noRenderOnInactive = true;
    public boolean fpsLimitImmediateOnInactive = false;
    public boolean fpsLimitOnInactive = true;
    public int fpsLimitMinutes = 0;
    public int fpsLimitSeconds = 0;
    public int fpsLimitValue = 10;
    public int manaX = 0;
    public int manaY = 194;
    public float manaScale = 1.0f;
    public int damageX = 0;
    public int damageY = 210;
    public float damageScale = 1.0f;
    public int[] hudSlotsX = {0, 0, 0, 0, 0, 0, 0, 0, 0};
    public int[] hudSlotsY = {32, 50, 68, 86, 104, 122, 140, 158, 176};
    public float[] hudSlotsScale = {1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f};
    public boolean hideBlockBreakingParticles = false;
    public boolean hideAllParticles = false;
    /**
     * Fullbright: the vanilla gamma is reported as a value far above its slider.
     *
     * <p>Vanilla clamps gamma to 0..1 and even the maximum leaves caves dark, so
     * the mixer forces the value instead of storing it. The flag lives here
     * rather than in a static because the HUD menu draws it as a toggle row and
     * the G key has to agree with that row across restarts. On by default, which
     * is how the feature behaved while it lived in the optimizer mod.</p>
     */
    public boolean fullbright = true;
    /**
     * Draws the mod's HUD text with a drop shadow.
     *
     * <p>Vanilla's {@code drawWithShadow} renders every string twice: once
     * offset by one pixel in the shadow colour, once normally. On a HUD with a
     * dozen labels that is the largest part of the HUD's vertex work, so
     * turning the shadow off measurably shortens the frame on text-heavy
     * layouts. On by default, because it is what the HUD was designed with.</p>
     */
    public boolean hudTextShadow = true;
    /** Skips the rain/snow pass entirely; a large win in weather while it lasts. */
    public boolean hideWeather = false;
    /** Skips the cloud pass; pure GPU saving, no effect on gameplay. */
    public boolean hideClouds = false;
    /** Skips the sky/fog dome pass. Looks like the void, saves the most in the open. */
    public boolean hideSky = false;
    /**
     * Pulls the terrain fog in so the edge of the rendered chunks disappears
     * into it.
     *
     * <p>Vanilla only renders chunks out to render distance minus one, while
     * its fog only reaches full strength at the full render distance distance.
     * With a low render distance or a wide FOV the terrain therefore ends in a
     * hard silhouette in front of the fog. Ending the fog at the last rendered
     * chunk ring instead hides that edge; the fog colour is the biome sky
     * colour, so the terrain melts into the horizon.</p>
     */
    public boolean hideRenderEdge = true;
    /**
     * Removes the water fog, so the view under water stays clear.
     *
     * <p>Vanilla shortens the fog to a few blocks and tints it blue while the
     * camera is submerged, which hides most of the world and costs a full fog
     * pass. The water itself keeps its colour and the overlay stays; only the
     * fog and its blue tint are skipped. Off by default, because the fog is
     * what makes diving feel like diving.</p>
     */
    public boolean waterFogDisabled = false;
    public boolean hideFireOverlay = false;
    public int fireOverlayHeight = 100;
    public boolean hidePuaInTitle = false;
    public boolean hidePuaInSubtitle = false;
    public boolean muteOnInactive = false;
    public boolean pauseHudOnInactive = true;

    /**
     * Accent colour of the configuration screens, ARGB.
     *
     * <p>Both mods draw the same interface, and both read this one field, so the
     * two menus keep looking like one product. The value is forced opaque when
     * loading, because a transparent accent would make the switches unreadable.</p>
     */
    public int uiAccent = me.Gabix.ui.UiTheme.DEFAULT_ACCENT;
    /** Panel opacity in percent, 40-100. Below 40 the text stops being legible. */
    public int uiPanelOpacity = 86;
    /** Row density: 0 = compact, 1 = normal, 2 = comfortable. */
    public int uiDensity = 1;
    /** Sliding switch knob and hover fades. Off = instant state changes. */
    public boolean uiAnimations = true;
    /** Interface typeface: default, uniform, alt or illageralt. */
    public String uiFont = "default";
    public boolean pauseChunkLoadingOnInactive = false;
    public boolean chunkLoadOptimization = true;
    public int chunkBuildBudget = 2;
    public boolean chunkDistancePriority = true;
    public boolean chunkOcclusionCulling = true;
    public boolean chunkLodEnabled = false;
    public boolean chunkFadeInEnabled = true;
    public int chunkFadeInDurationMs = 200;
    public boolean chunkFadeInUseSkip = false;
    public int chunkFadeInSkipMs = 0;
    public boolean chunkFadeInOnlyNewChunks = true;

    /**
     * Maximum chunk buffers uploaded to the GPU in one frame; 0 = vanilla
     * (drain everything). Spreading the uploads flattens the streaming spikes
     * that happen on world join and while flying fast.
     */
    public int chunkUploadLimit = 0;
    public boolean showFps = true;
    public boolean showCps = true;
    public int fpsX = 0;
    public int fpsY = 0;
    public int cpsX = 0;
    public int cpsY = 16;
    public float fpsScale = 1.0f;
    public float cpsScale = 1.0f;
    public boolean showArrowAps = true;
    public int arrowX = 100;
    public int arrowY = 0;
    public float arrowScale = 1.0f;
    public boolean showTotems = true;
    public boolean showLidercTimer = true;
    public int lidercTimerX = 100;
    public int lidercTimerY = 32;
    public float lidercTimerScale = 1.0f;
    public boolean cooldownReadyText = true;
    public int totemX = 100;
    public int totemY = 16;
    public float totemScale = 1.0f;
    public boolean motionBlurEnabled = false;
    /** Erősség 0.0 - 0.9 között; 0.7 a régi fix érték. */
    public float motionBlurStrength = 0.7f;
    /** Minták száma 4 - 32 között; 7 a régi fix érték. */
    public int motionBlurSamples = 7;
    public boolean offhandSlotEnabled = true;
    public int offhandX = 62;
    public int offhandY = 32;
    public float offhandScale = 1.0f;
    public int maxFps = 260;
    public boolean vsyncEnabled = false;

    /**
     * Sleeps most of the frame interval and then spins for the last fraction
     * of a millisecond, so a frame cap is hit accurately. Vanilla waits the
     * whole remaining time with {@code glfwWaitEventsTimeout}, which overshoots
     * by a millisecond or two and shows up as frame-time jitter.
     */
    public boolean smoothFramePacing = true;

    /**
     * Bumped when a new performance default has to be applied to configs that
     * were written before the field existed. Gson leaves missing fields at
     * their Java default (0/false), so a version marker is the only way to
     * enable new defaults for existing players.
     */
    public int perfDefaultsVersion = 1;
    /** Removes the vanilla 260 FPS cap while the window is focused. */
    public boolean unlimitedFps = true;
    /** Skips rendering entities beyond {@link #entityCullDistance}. */
    public boolean entityCulling = true;
    public int entityCullDistance = 64;

    /**
     * Extends the entity distance rule to other players. Off by default: on a
     * PvP server the position of a distant player is useful information, and
     * their models are cheap in small numbers. On a crowded hub it is the
     * single largest remaining draw cost.
     */
    public boolean playerCulling = false;

    /**
     * Applies the distance rule to entities with a custom name as well.
     *
     * <p>Named entities are exempt from culling by default, because a name is
     * usually a deliberate marker (a boss, a pet, a shop of a server). On a
     * technical server those exemptions add up: holograms, tagged mobs and pet
     * collections are exactly the entities that pile up, and each one costs a
     * model render, a nametag layout and a shadow pass per frame. Off by
     * default; the dragon and the wither stay visible either way.</p>
     */
    public boolean cullNamedEntities = false;
    /** Skips block entity renderers (chests, signs, banners...) far away. */
    public boolean blockEntityCulling = true;
    public int blockEntityCullDistance = 64;

    /**
     * Skips the geometry build of particles beyond {@link #particleCullDistance}.
     * Off by default: distant particles are a visual cue (beacons, boss
     * effects, firework trails), but a farm or a large explosion can list
     * thousands of them per frame.
     */
    public boolean particleCulling = false;
    public int particleCullDistance = 48;

    /**
     * Skips the nametag of entities beyond {@link #nametagCullDistance}.
     *
     * <p>A nametag is not free: vanilla lays the text out, measures it, builds
     * a background quad and draws it as its own batch, for every named entity
     * inside 64 blocks. On a hub or a busy PvP spawn those labels are the
     * second largest text cost after the mod's own HUD. Off by default: the
     * name is gameplay information. Culled labels keep their model; only the
     * floating text disappears.</p>
     */
    public boolean nametagCulling = false;
    public int nametagCullDistance = 32;
    /** Draws the frame-time / culling panel in the top-left corner. */
    public boolean perfDiagnosticsOverlay = false;

    /** Recording: 0 = 480p, 1 = 720p, 2 = 1080p, 3 = native. */
    public int recordingQuality = 2;
    /** Frames per second written to the file, 10..120. */
    public int recordingFps = 60;
    /** H.264 encoder quality, 30..100; higher keeps more detail and larger files. */
    public int recordingJpegQuality = 85;
    /** Show the red REC marker with the elapsed time while recording. */
    public boolean recordingShowIndicator = true;
    /** Folder for the recordings, relative to the game directory when not absolute. */
    public String recordingFolder = "recordings";

    // --- Section master switches -------------------------------------------
    // Every section in the card grid is itself a card with an ON/OFF switch.
    // Turning a section off masks all of its options at runtime (consumer
    // reads are combined with the flag) and disables its cards in the menu.
    // The stored option values are kept, so switching the section back on
    // restores the previous setup. All sections start on.
    public boolean sectionInactiveWindow = true;
    public boolean sectionFpsLimit = true;
    public boolean sectionMaxFps = true;
    public boolean sectionCulling = true;
    public boolean sectionSky = true;
    public boolean sectionDiagnostics = true;
    public boolean sectionChunkOptimization = true;
    public boolean sectionChunkFade = true;
    public boolean sectionParticles = true;
    public boolean sectionWorld = true;
    public boolean sectionMotionBlur = true;
    public boolean sectionHudVisual = true;
    public boolean sectionStats = true;
    public boolean sectionRecording = true;
    public boolean sectionSaving = true;
    public boolean sectionBoss = true;
    public boolean sectionDisplay = true;
    public boolean sectionLighting = true;
    public boolean sectionHudSlots = true;
    public boolean sectionNormalItems = true;
    public boolean sectionLeveledItems = true;

    /** Section keys used by the menu cards; boolean fields stay public for Gson. */
    public enum Section {
        INACTIVE_WINDOW, FPS_LIMIT, MAX_FPS, CULLING, SKY, DIAGNOSTICS,
        CHUNK_OPTIMIZATION, CHUNK_FADE, PARTICLES, WORLD, MOTION_BLUR, HUD_VISUAL, STATS,
        RECORDING, SAVING, BOSS, DISPLAY, LIGHTING, HUD_SLOTS,
        NORMAL_ITEMS, LEVELED_ITEMS
    }

    public boolean isSectionEnabled(Section section) {
        if (section == null) return true;
        switch (section) {
            case INACTIVE_WINDOW: return sectionInactiveWindow;
            case FPS_LIMIT: return sectionFpsLimit;
            case MAX_FPS: return sectionMaxFps;
            case CULLING: return sectionCulling;
            case SKY: return sectionSky;
            case DIAGNOSTICS: return sectionDiagnostics;
            case CHUNK_OPTIMIZATION: return sectionChunkOptimization;
            case CHUNK_FADE: return sectionChunkFade;
            case PARTICLES: return sectionParticles;
            case WORLD: return sectionWorld;
            case MOTION_BLUR: return sectionMotionBlur;
            case HUD_VISUAL: return sectionHudVisual;
            case STATS: return sectionStats;
            case RECORDING: return sectionRecording;
            case SAVING: return sectionSaving;
            case BOSS: return sectionBoss;
            case DISPLAY: return sectionDisplay;
            case LIGHTING: return sectionLighting;
            case HUD_SLOTS: return sectionHudSlots;
            case NORMAL_ITEMS: return sectionNormalItems;
            case LEVELED_ITEMS: return sectionLeveledItems;
            default: return true;
        }
    }

    public void setSectionEnabled(Section section, boolean enabled) {
        if (section == null) return;
        switch (section) {
            case INACTIVE_WINDOW: sectionInactiveWindow = enabled; break;
            case FPS_LIMIT: sectionFpsLimit = enabled; break;
            case MAX_FPS: sectionMaxFps = enabled; break;
            case CULLING: sectionCulling = enabled; break;
            case SKY: sectionSky = enabled; break;
            case DIAGNOSTICS: sectionDiagnostics = enabled; break;
            case CHUNK_OPTIMIZATION: sectionChunkOptimization = enabled; break;
            case CHUNK_FADE: sectionChunkFade = enabled; break;
            case PARTICLES: sectionParticles = enabled; break;
            case WORLD: sectionWorld = enabled; break;
            case MOTION_BLUR: sectionMotionBlur = enabled; break;
            case HUD_VISUAL: sectionHudVisual = enabled; break;
            case STATS: sectionStats = enabled; break;
            case RECORDING: sectionRecording = enabled; break;
            case SAVING: sectionSaving = enabled; break;
            case BOSS: sectionBoss = enabled; break;
            case DISPLAY: sectionDisplay = enabled; break;
            case LIGHTING: sectionLighting = enabled; break;
            case HUD_SLOTS: sectionHudSlots = enabled; break;
            case NORMAL_ITEMS: sectionNormalItems = enabled; break;
            case LEVELED_ITEMS: sectionLeveledItems = enabled; break;
            default: break;
        }
    }

    /** Item preset lists as the runtime should see them (empty when the section is off). */
    public List<ItemPreset> activeNormalItems() { return sectionNormalItems ? normalItems : null; }
    public List<LeveledItemPreset> activeLeveledItems() { return sectionLeveledItems ? leveledItems : null; }
    public StorageConfig() {
        this.selectedBossNotification = "Ki";
        this.normalItems = createDefaultNormalItems();
        this.leveledItems = createDefaultLeveledItems();
        this.motionBlurEnabled = false;
        this.motionBlurStrength = 0.7f;
        this.motionBlurSamples = 7;
    }

    public int getTargetBossDamage() {
        if (selectedBossNotification == null) return Integer.MAX_VALUE;
        switch (selectedBossNotification) {
            case "Jégsárkány": return 6000;
            case "Trex": return 20000;
            case "Endermágus": return 3000;
            case "Warden": return 10000;
            case "RadioPók": return 15000;
            case "Kraken": return 8000;
            case "Nyálkakirály": return 30000;
            default: return Integer.MAX_VALUE;
        }
    }

    private List<ItemPreset> createDefaultNormalItems() {
        List<ItemPreset> list = new ArrayList<>(8);
        list.add(new ItemPreset("Tiger blade", "minecraft:paper", 524, 0, 800, 0, 15, 1, 0));
        list.add(new ItemPreset("Warden staff", "minecraft:paper", 550, 14, 0, 1, 0, 0, 0));
        list.add(new ItemPreset("Kraken gun", "minecraft:paper", 10658, 0, 28, 0, 0, 1, 0));
        list.add(new ItemPreset("Skeleton dragon staff", "minecraft:paper", 10637, 10, 600, 2, 12, 2, 0));
        list.add(new ItemPreset("Lunar horseshoe staff", "minecraft:paper", 10641, 10, 160, 2, 15, 2, 0));
        list.add(new ItemPreset("Easter slingshot", "minecraft:paper", 585, 600, 10, 8, 0, 2, 0));

        ItemPreset lunarSnake = new ItemPreset("Lunar snake staff", "minecraft:paper", 581, 10, 26, 1, 15, 2, 2);
        lunarSnake.spawnsClone = true;
        list.add(lunarSnake);

        list.add(new ItemPreset("Bölcsek Bájitala", "minecraft:paper", 7004, 0, 3600, 0, 0, 1, 0));
        list.add(new ItemPreset("Istenek Bájitala", "minecraft:paper", 7005, 0, 3600, 0, 0, 1, 0));
        list.add(new ItemPreset("Botanikusok Bájitala", "minecraft:paper", 7007, 0, 3600, 0, 0, 1, 0));
        list.add(new ItemPreset("Kalandorok bájitala", "minecraft:paper", 7008, 0, 3600, 0, 0, 1, 0));
        list.add(new ItemPreset("Bestiák Bájitala", "minecraft:paper", 7009, 0, 3600, 0, 0, 1, 0));
        list.add(new ItemPreset("Gyógyítók Bájitala", "minecraft:paper", 7010, 0, 3600, 0, 0, 1, 0));
        list.add(new ItemPreset("☠ Csontváz Gyógyító Pálca", "minecraft:blaze_rod", 11221, 14, 200, 4, 30, 2,  0));
        list.add(new ItemPreset("✦ Kék Allay Pálca ✦", "minecraft:paper", 560, 12, 900, 1, 15, 2 ,0));
        list.add(new ItemPreset("✚ Rózsaszín Allay Pálca ✚", "minecraft:paper", 561, 16, 200, 12, 32, 2 ,0));
        list.add(new ItemPreset("✦ Lila Allay Pálca ✦", "minecraft:blaze_rod", 10832, 0, 0, 1, 15, 2 ,0));
        ItemPreset endStaff = new ItemPreset("End Staff", "minecraft:blaze_rod", 10823, 12, 40, 1, 14, 2, 2);
        endStaff.spawnsClone = true;
        endStaff.cloneExpiryTicks = 200;
        list.add(endStaff);

        list.add(createSneakBowPreset("Halloween Íj - Csontváz", 11228));
        list.add(createSneakBowPreset("Halloween Íj - Denevér", 11229));
        list.add(createSneakBowPreset("Halloween Íj - Tök", 11227));
        return list;
    }

    private static ItemPreset createSneakBowPreset(String name, int customModelData) {
        ItemPreset preset = new ItemPreset(name, "minecraft:bow", customModelData, 0, 600, 0, 0, 0, 0);
        preset.sneakShotOnly = true;
        return preset;
    }

    private List<LeveledItemPreset> createDefaultLeveledItems() {
        List<LeveledItemPreset> list = new ArrayList<>(4);
        LeveledItemPreset amethystSword = new LeveledItemPreset("Amethyst sword", "minecraft:paper", 562, 0, 800, 0, 15, 1, 0);
        amethystSword.levels.add(new ItemLevel("- 2. szint", 0, 700, 0, 14));
        amethystSword.levels.add(new ItemLevel("- 3. szint", 0, 700, 0, 14));
        amethystSword.levels.add(new ItemLevel("- 4. szint", 0, 600, 0, 12));
        amethystSword.levels.add(new ItemLevel("- MAXIMUM SZINT", 0, 600, 0, 12));
        list.add(amethystSword);

        LeveledItemPreset amethystStaff = new LeveledItemPreset("Amethyst staff", "minecraft:paper", 569, 20, 1200, 2, 18, 1, 0);
        amethystStaff.levels.add(new ItemLevel("- 2. szint", 20, 1000, 2, 18));
        amethystStaff.levels.add(new ItemLevel("- 3. szint", 17, 1000, 1, 18));
        amethystStaff.levels.add(new ItemLevel("- 4. szint", 17, 1000, 1, 15));
        amethystStaff.levels.add(new ItemLevel("- MAXIMUM SZINT", 14, 900, 1, 15));
        list.add(amethystStaff);

        LeveledItemPreset healStaff = new LeveledItemPreset("Heal staff", "minecraft:paper", 566, 10, 160, 2, 10, 2, 0);
        healStaff.levels.add(new ItemLevel("- 2. szint", 10, 160, 2, 9));
        healStaff.levels.add(new ItemLevel("- 3. szint", 10, 160, 2, 9));
        healStaff.levels.add(new ItemLevel("- 4. szint", 10, 140, 2, 9));
        healStaff.levels.add(new ItemLevel("- MAXIMUM SZINT", 10, 140, 2, 8));
        list.add(healStaff);

        LeveledItemPreset honeySword = new LeveledItemPreset("Honey Sword", "minecraft:diamond_sword", 567, 0, 40, 0, 5, 1, 0);
        honeySword.levels.add(new ItemLevel("- 2. szint", 0, 40, 0, 5));
        honeySword.levels.add(new ItemLevel("- 3. szint", 0, 40, 0, 5));
        honeySword.levels.add(new ItemLevel("- 4. szint", 0, 40, 0, 4));
        honeySword.levels.add(new ItemLevel("- MAXIMUM SZINT", 0, 40, 0, 4));
        list.add(honeySword);

        LeveledItemPreset radioactiveBow = new LeveledItemPreset("Radioactive Bow", "minecraft:bow", 8, 1200, 0, 10, 0, 0, 0);
        radioactiveBow.levels.add(new ItemLevel("- 2. szint", 1200, 0, 10, 0));
        radioactiveBow.levels.add(new ItemLevel("- 3. szint", 1200, 0, 10, 0));
        radioactiveBow.levels.add(new ItemLevel("- 4. szint", 1200, 0, 10, 0));
        radioactiveBow.levels.add(new ItemLevel("- MAXIMUM SZINT", 1200, 0, 10, 0));
        list.add(radioactiveBow);

        LeveledItemPreset staffInjection = new LeveledItemPreset("✚ Injekciós Pálca", "minecraft:blaze_rod", 10844, 20, 200, 4, 15, 2, 0);
        staffInjection.levels.add(new ItemLevel("- 2. szint", 20, 200, 5, 15));
        staffInjection.levels.add(new ItemLevel("- 3. szint", 16, 200, 6, 20));
        staffInjection.levels.add(new ItemLevel("- 4. szint", 16, 200, 8, 25));
        staffInjection.levels.add(new ItemLevel("- MAXIMUM SZINT", 16, 200, 10, 30));
        list.add(staffInjection);

        LeveledItemPreset healingPotion = new LeveledItemPreset("Gyógyítás Bájitala", "minecraft:paper", 7002, 0, 3600, 0, 0, 1, 0);
        healingPotion.levels.add(new ItemLevel("[II.]", 0, 3600, 0, 0));
        healingPotion.levels.add(new ItemLevel("[III.]", 0, 3600, 0, 0));
        list.add(healingPotion);

        LeveledItemPreset magicansPotion = new LeveledItemPreset("Mágusok Bájitala", "minecraft:paper", 7003, 0, 3600, 0, 0, 1, 0);
        magicansPotion.levels.add(new ItemLevel("[II.]", 0, 3600, 0, 0));
        magicansPotion.levels.add(new ItemLevel("[III.]", 0, 3600, 0, 0));
        list.add(magicansPotion);

        LeveledItemPreset defenseHealthPotion = new LeveledItemPreset("Vitalitás Bájitala", "minecraft:paper", 7000, 0, 3600, 0, 0, 1, 0);
        defenseHealthPotion.levels.add(new ItemLevel("[II.]", 3600, 3600, 0, 0));
        defenseHealthPotion.levels.add(new ItemLevel("[III.]", 3600, 3600, 0, 0));
        list.add(defenseHealthPotion);

        LeveledItemPreset fightersPotion = new LeveledItemPreset("Harcosok Bájitala", "minecraft:paper", 7001, 0, 3600, 0, 0, 1, 0);
        fightersPotion.levels.add(new ItemLevel("[II.]", 0, 3600, 0, 0));
        fightersPotion.levels.add(new ItemLevel("[III.]", 0, 3600, 0, 0));
        list.add(fightersPotion);

        return list;
    }

    /**
     * Read-only default values, used by the config screen to restore single rows.
     *
     * <p>Do not mutate the returned instance: it is the same object the loader
     * falls back to when a field is missing from disk.</p>
     */
    public static StorageConfig defaults() {
        return DEFAULT_INSTANCE;
    }

    public static StorageConfig load() {
        if (!CONFIG_FILE.exists()) {
            StorageConfig defaultConfig = new StorageConfig();
            defaultConfig.save();
            return defaultConfig;
        }
        try (FileReader reader = new FileReader(CONFIG_FILE)) {
            StorageConfig loaded = GSON.fromJson(reader, StorageConfig.class);
            if (loaded != null) {
                if (loaded.hudSlotsX == null || loaded.hudSlotsX.length < 9)
                    loaded.hudSlotsX = new int[]{0, 0, 0, 0, 0, 0, 0, 0, 0};
                if (loaded.hudSlotsY == null || loaded.hudSlotsY.length < 9)
                    loaded.hudSlotsY = new int[]{32, 50, 68, 86, 104, 122, 140, 158, 176};
                if (loaded.hudSlotsScale == null || loaded.hudSlotsScale.length < 9)
                    loaded.hudSlotsScale = new float[]{1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f};
                if (loaded.hudSlotsEnabled == null || loaded.hudSlotsEnabled.length < 9)
                    loaded.hudSlotsEnabled = new boolean[]{true, true, true, true, true, true, true, true, true};

                if (loaded.normalItems == null || loaded.normalItems.isEmpty())
                    loaded.normalItems = DEFAULT_INSTANCE.normalItems;
                if (loaded.leveledItems == null || loaded.leveledItems.isEmpty())
                    loaded.leveledItems = DEFAULT_INSTANCE.leveledItems;

                if (loaded.selectedBossNotification == null)
                    loaded.selectedBossNotification = "Ki";

                if (loaded.offhandScale <= 0.0f) {
                    loaded.offhandSlotEnabled = true;
                    loaded.offhandX = 62;
                    loaded.offhandY = 32;
                    loaded.offhandScale = 1.0f;
                }

                if (loaded.maxFps < 10) loaded.maxFps = 10;
                if (loaded.maxFps > 260) loaded.maxFps = 260;

                // Older configs predate the Max FPS pack. Turn the new
                // performance features on once, then remember that it happened.
                if (loaded.perfDefaultsVersion < 1) {
                    loaded.perfDefaultsVersion = 1;
                    loaded.unlimitedFps = true;
                    loaded.entityCulling = true;
                    loaded.entityCullDistance = 64;
                    loaded.blockEntityCulling = true;
                    loaded.blockEntityCullDistance = 64;
                }
                if (loaded.entityCullDistance < 16) loaded.entityCullDistance = 16;
                if (loaded.entityCullDistance > 128) loaded.entityCullDistance = 128;
                if (loaded.blockEntityCullDistance < 16) loaded.blockEntityCullDistance = 16;
                if (loaded.blockEntityCullDistance > 128) loaded.blockEntityCullDistance = 128;
                if (loaded.particleCullDistance < 16) loaded.particleCullDistance = 16;
                if (loaded.particleCullDistance > 128) loaded.particleCullDistance = 128;
                if (loaded.nametagCullDistance < 16) loaded.nametagCullDistance = 16;
                if (loaded.nametagCullDistance > 128) loaded.nametagCullDistance = 128;

                if (loaded.chunkBuildBudget < 1) loaded.chunkBuildBudget = 1;
                if (loaded.chunkBuildBudget > 8) loaded.chunkBuildBudget = 8;
                if (loaded.chunkUploadLimit < 0) loaded.chunkUploadLimit = 0;
                if (loaded.chunkUploadLimit > 32) loaded.chunkUploadLimit = 32;
                if (loaded.chunkFadeInDurationMs < 50) loaded.chunkFadeInDurationMs = 50;
                if (loaded.chunkFadeInDurationMs > 1000) loaded.chunkFadeInDurationMs = 1000;
                if (loaded.chunkFadeInSkipMs < 0) loaded.chunkFadeInSkipMs = 0;
                if (loaded.chunkFadeInSkipMs > 500) loaded.chunkFadeInSkipMs = 500;

                if (loaded.recordingQuality < 0) loaded.recordingQuality = 0;
                if (loaded.recordingQuality > 3) loaded.recordingQuality = 3;
                if (loaded.recordingFps < 10) loaded.recordingFps = 10;
                if (loaded.recordingFps > 120) loaded.recordingFps = 120;
                if (loaded.recordingJpegQuality < 30) loaded.recordingJpegQuality = 30;
                if (loaded.recordingJpegQuality > 100) loaded.recordingJpegQuality = 100;
                if (loaded.recordingFolder == null || loaded.recordingFolder.trim().isEmpty())
                    loaded.recordingFolder = "recordings";

                // Appearance. A transparent or missing accent would leave the
                // switches invisible, so every value is pulled back into range.
                if ((loaded.uiAccent & 0xFF000000) != 0xFF000000) {
                    loaded.uiAccent = (loaded.uiAccent & 0x00FFFFFF) | 0xFF000000;
                }
                // The old periwinkle was the previous default; move configs that
                // never picked a custom accent onto the icon palette as well.
                if (loaded.uiAccent == 0xFF7C6CFF) loaded.uiAccent = me.Gabix.ui.UiTheme.DEFAULT_ACCENT;
                if (loaded.uiAccent == 0xFF000000) loaded.uiAccent = me.Gabix.ui.UiTheme.DEFAULT_ACCENT;
                if (loaded.uiPanelOpacity < 40) loaded.uiPanelOpacity = 40;
                if (loaded.uiPanelOpacity > 100) loaded.uiPanelOpacity = 100;
                if (loaded.uiDensity < 0) loaded.uiDensity = 0;
                if (loaded.uiDensity > 2) loaded.uiDensity = 2;
                if (loaded.uiFont == null) loaded.uiFont = "default";
                boolean knownFont = false;
                for (String id : me.Gabix.ui.UiFont.IDS) {
                    if (id.equals(loaded.uiFont)) { knownFont = true; break; }
                }
                if (!knownFont) loaded.uiFont = "default";

                return loaded;
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return new StorageConfig();
    }

    public void save() {
        try (FileWriter writer = new FileWriter(CONFIG_FILE)) {
            GSON.toJson(this, writer);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static class ItemLevel {
        public String levelNameIndicator;
        public int leftCD;
        public int rightCD;
        public int leftMana;
        public int rightMana;
        public ItemLevel() {}
        public ItemLevel(String levelNameIndicator, int leftCD, int rightCD, int leftMana, int rightMana) {
            this.levelNameIndicator = levelNameIndicator;
            this.leftCD = leftCD;
            this.rightCD = rightCD;
            this.leftMana = leftMana;
            this.rightMana = rightMana;
        }
    }

    public static class ItemPreset {
        public String name;
        public String itemId;
        public int customModelData;
        public int leftCD;
        public int rightCD;
        public int leftMana;
        public int rightMana;
        public int autoMode;
        public int maxCharges;
        public boolean sneakShotOnly;
        public boolean spawnsClone = false;
        /** Clone lifetime in ticks; 0 means the config default applies. */
        public int cloneExpiryTicks = 0;
        public ItemPreset() {}
        public ItemPreset(String name, String itemId, int customModelData, int leftCD, int rightCD, int leftMana, int rightMana, int autoMode, int maxCharges) {
            this.name = name;
            this.itemId = itemId;
            this.customModelData = customModelData;
            this.leftCD = leftCD;
            this.rightCD = rightCD;
            this.leftMana = leftMana;
            this.rightMana = rightMana;
            this.autoMode = autoMode;
            this.maxCharges = maxCharges;
        }
    }

    public static class LeveledItemPreset extends ItemPreset {
        public List<ItemLevel> levels = new ArrayList<>();
        public LeveledItemPreset() {}
        public LeveledItemPreset(String name, String itemId, int customModelData, int leftCD, int rightCD, int leftMana, int rightMana, int autoMode, int maxCharges) {
            super(name, itemId, customModelData, leftCD, rightCD, leftMana, rightMana, autoMode, maxCharges);
        }
    }

    public boolean isHudSlotEnabled(int slot) { return sectionHudSlots && slot >= 0 && slot < 9 && hudSlotsEnabled[slot]; }
    public int getHudSlotX(int slot) { return slot >= 0 && slot < 9 ? hudSlotsX[slot] : 0; }
    public int getHudSlotY(int slot) { return slot >= 0 && slot < 9 ? hudSlotsY[slot] : 0; }
    public float getHudSlotScale(int slot) { return slot >= 0 && slot < 9 ? hudSlotsScale[slot] : 1.0f; }
    public boolean isOffhandEnabled() { return sectionHudSlots && offhandSlotEnabled; }
    public int getOffhandX() { return offhandX; }
    public int getOffhandY() { return offhandY; }
    public float getOffhandScale() { return offhandScale; }
    public boolean showMana() { return sectionStats && showMana; }
    public boolean showDamage() { return sectionStats && showDamage; }
    public boolean showFps() { return sectionDisplay && showFps; }
    public boolean showCps() { return sectionDisplay && showCps; }
    public int getManaX() { return manaX; }
    public int getManaY() { return manaY; }
    public float getManaScale() { return manaScale; }
    public int getDamageX() { return damageX; }
    public int getDamageY() { return damageY; }
    public float getDamageScale() { return damageScale; }
    public int getFpsX() { return fpsX; }
    public int getFpsY() { return fpsY; }
    public float getFpsScale() { return fpsScale; }
    public int getCpsX() { return cpsX; }
    public int getCpsY() { return cpsY; }
    public float getCpsScale() { return cpsScale; }
    public boolean showArrowAps() { return sectionDisplay && showArrowAps; }
    public int getArrowX() { return arrowX; }
    public int getArrowY() { return arrowY; }
    public float getArrowScale() { return arrowScale; }
    public boolean showTotems() { return sectionDisplay && showTotems; }
    public int getTotemX() { return totemX; }
    public int getTotemY() { return totemY; }
    public float getTotemScale() { return totemScale; }
    public boolean showLidercTimer() { return sectionDisplay && showLidercTimer; }
    public int getLidercTimerX() { return lidercTimerX; }
    public int getLidercTimerY() { return lidercTimerY; }
    public float getLidercTimerScale() { return lidercTimerScale; }
    public boolean noRenderOnInactive() { return sectionInactiveWindow && noRenderOnInactive; }
    public boolean fpsLimitOnInactive() { return sectionFpsLimit && fpsLimitOnInactive; }
    public boolean fpsLimitImmediateOnInactive() { return sectionFpsLimit && fpsLimitImmediateOnInactive; }
    public int fpsLimitMinutes() { return sectionFpsLimit ? fpsLimitMinutes : 0; }
    public int fpsLimitSeconds() { return sectionFpsLimit ? fpsLimitSeconds : 0; }
    public int fpsLimitValue() { return sectionFpsLimit ? fpsLimitValue : 0; }
    public boolean hideBlockBreakingParticles() { return sectionParticles && hideBlockBreakingParticles; }
    public boolean hideAllParticles() { return sectionParticles && hideAllParticles; }
    public boolean hideFireOverlay() { return sectionWorld && hideFireOverlay; }
    public int fireOverlayHeight() { return sectionWorld ? fireOverlayHeight : 100; }
    public boolean hidePuaInTitle() { return sectionHudVisual && hidePuaInTitle; }
    public boolean hidePuaInSubtitle() { return sectionHudVisual && hidePuaInSubtitle; }
    public boolean muteOnInactive() { return sectionInactiveWindow && muteOnInactive; }
    public boolean autoBossDetection() { return sectionBoss && autoBossDetection; }
    public String selectedBossNotification() { return sectionBoss ? selectedBossNotification : "Ki"; }
    public int maxFps() { return sectionMaxFps ? maxFps : 260; }
    public boolean vsyncEnabled() { return sectionMaxFps && vsyncEnabled; }
}