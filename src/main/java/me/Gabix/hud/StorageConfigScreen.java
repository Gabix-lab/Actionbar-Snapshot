package me.Gabix.hud;

import me.Gabix.core.MinecraftSettingsApplier;
import me.Gabix.core.StorageConfig;
import me.Gabix.core.StorageConfigSaver;
import me.Gabix.core.Translation;
import me.Gabix.developer.DevAccess;
import me.Gabix.fireoverlay.screen.FireOverlayConfigScreen;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?}
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ElementListWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class StorageConfigScreen extends Screen {
    private static final String[] BOSS_CHOICES = {"Ki", "Jégsárkány", "Trex", "Endermágus", "Warden", "RadioPók", "Kraken", "Nyálkakirály"};

    private static final String DEV_CODE   = "gabixvagyok";
    private static final String MC_CODE    = "marcsi";
    private static final String BLOCK_CODE = "seged";

    private static final int BUFFER_LIMIT = 32;
    private static final int TAB_WIDTH = 120;
    private static final int TAB_HEIGHT = 22;
    private static final int TAB_Y = 30;

    private static boolean developerUnlocked    = false;
    private static boolean mcButtonUnlocked      = false;
    private static boolean blockTexturesUnlocked = false;

    private enum Category {
        GENERAL("Általános", 0xFFFFD060),
        PERFORMANCE("Teljesítmény", 0xFFFF9040),
        VISUAL("Vizuális", 0xFFD060FF),
        RECORDING("Felvétel", 0xFFFF5050),
        DEVELOPER("Developer", 0xFFFF4040);

        final String name;
        final int accent;
        Category(String name, int accent) { this.name = name; this.accent = accent; }
    }

    private final StorageConfig config;
    private final Screen parent;
    private final StringBuilder secretBuffer = new StringBuilder();
    private Category currentCategory = Category.GENERAL;
    private ItemPresetListWidget listWidget;

    public StorageConfigScreen(StorageConfig config) {
        this(config, null);
    }

    /**
     * @param parent the screen to return to when closed, so the menu can also be
     *               opened from the title screen or the pause menu
     */
    public StorageConfigScreen(StorageConfig config, Screen parent) {
        super(Text.literal("Actionbar Storage Beállítások"));
        this.config = config;
        this.parent = parent;
    }

    @Override
    public void close() {
        if (client != null && parent != null) {
            client.setScreen(parent);
        } else {
            super.close();
        }
    }

    private static List<Category> visibleCategories() {
        List<Category> list = new ArrayList<>();
        for (Category c : Category.values()) {
            if (c == Category.DEVELOPER && !developerUnlocked) continue;
            list.add(c);
        }
        return list;
    }

    /** Tabs share the width, so five of them still fit a narrow window. */
    private int tabWidth(int count) {
        int available = Math.max(60, width - 24);
        return Math.min(TAB_WIDTH, available / Math.max(1, count));
    }

    @Override
    protected void init() {
        if (config.hideBlockTextures) blockTexturesUnlocked = true;

        List<Category> visible = visibleCategories();
        if (!visible.contains(currentCategory)) currentCategory = Category.GENERAL;

        listWidget = new ItemPresetListWidget(config, currentCategory);
        addDrawableChild(listWidget);

        int bottomY = height - 26;
        addDrawableChild(ButtonWidget.builder(
                Text.literal(Translation.tr("§bHUD Elemek Áthelyezése")),
                b -> { if (client != null) client.setScreen(new HudPositionEditorScreen(config, this)); }
        ).dimensions(width / 2 - 155, bottomY, 150, 20).build());

        addDrawableChild(ButtonWidget.builder(
                Text.literal(Translation.tr("§cBezárás")),
                b -> { StorageConfigSaver.saveNow(config); close(); }
        ).dimensions(width / 2 + 5, bottomY, 150, 20).build());
    }

    private void switchCategory(Category cat) {
        if (currentCategory == cat) return;
        currentCategory = cat;
        this.clearAndInit();
    }

    private void applyMcSettings() {
        if (client != null) MinecraftSettingsApplier.applyPreset(client);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (!(getFocused() instanceof TextFieldWidget) && !Character.isISOControl(chr)) {
            secretBuffer.append(Character.toLowerCase(chr));
            if (secretBuffer.length() > BUFFER_LIMIT)
                secretBuffer.delete(0, secretBuffer.length() - BUFFER_LIMIT);

            String buf = secretBuffer.toString();
            boolean matched = false;

            if (!developerUnlocked && buf.endsWith(DEV_CODE)) {
                developerUnlocked = true;
                DevAccess.setToolsEnabled(true);
                currentCategory = Category.DEVELOPER;
                matched = true;
                notifyUnlock("Developer mód");
            } else if (DevAccess.isToolsEnabled()) {
                if (!mcButtonUnlocked && buf.endsWith(MC_CODE)) {
                    mcButtonUnlocked = true;
                    matched = true;
                    notifyUnlock("MC Beállítások");
                } else if (!blockTexturesUnlocked && buf.endsWith(BLOCK_CODE)) {
                    blockTexturesUnlocked = true;
                    matched = true;
                    notifyUnlock("Block Textúrák");
                }
            }

            if (matched) {
                secretBuffer.setLength(0);
                clearAndInit();
            }
        }
        return super.charTyped(chr, modifiers);
    }

    private void notifyUnlock(String what) {
        if (client != null && client.player != null) {
            client.player.sendMessage(
                    Text.literal("§a§l[✓] §r§a" + what + " feloldva!"), false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        List<Category> visible = visibleCategories();
        int tw = tabWidth(visible.size());
        int total = tw * visible.size();
        int startX = (width - total) / 2;

        if (button == 0 && mouseY >= TAB_Y && mouseY <= TAB_Y + TAB_HEIGHT) {
            for (int i = 0; i < visible.size(); i++) {
                int tx = startX + i * tw;
                if (mouseX >= tx && mouseX <= tx + tw - 2) {
                    switchCategory(visible.get(i));
                    return true;
                }
            }
        }

        if (button == 0 && isShiftHoveringList(mouseX, mouseY)
                && listWidget.resetAt(mouseX, mouseY) == null) {
            var command = buildGiveCommand(listWidget.getHoveredEntry(mouseX, mouseY));
            if (command != null) {
                client.player.networkHandler.sendCommand(command);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean isShiftHoveringList(double mouseX, double mouseY) {
        if (client == null || client.player == null) return false;
        if (!InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_RIGHT_SHIFT)) return false;
        return mouseY >= listWidget.getTop() && mouseY <= listWidget.getBottom()
                && mouseX >= listWidget.getLeft() && mouseX <= listWidget.getRight();
    }

    private String buildGiveCommand(ItemPresetListWidget.Entry entry) {
        if (entry instanceof ItemPresetListWidget.NormalItemEntry e)
            return giveCommand(e.preset.itemId, e.preset.customModelData, e.preset.name);
        if (entry instanceof ItemPresetListWidget.LevelSubEntry e) {
            var parent = findParent(e.level);
            return parent == null ? null
                    : giveCommand(parent.itemId, parent.customModelData, parent.name + " " + e.level.levelNameIndicator);
        }
        if (entry instanceof ItemPresetListWidget.LeveledItemHeaderEntry e)
            return giveCommand(e.preset.itemId, e.preset.customModelData, e.preset.name);
        return null;
    }

    private StorageConfig.LeveledItemPreset findParent(StorageConfig.ItemLevel level) {
        if (config.leveledItems == null) return null;
        for (var preset : config.leveledItems)
            if (preset.levels != null && preset.levels.contains(level)) return preset;
        return null;
    }

    private static String giveCommand(String itemId, int cmd, String name) {
        String escaped = name
                .replace("\\", "\\\\").replace("'", "\\'")
                .replace("\"", "\\\"").replace("§", "\\u00A7");
        return "give @s " + itemId + "{CustomModelData:" + cmd
                + ",display:{Name:'{\"text\":\"" + escaped + "\",\"italic\":false}'}}";
    }

    private static ButtonWidget toggleButton(int w, BooleanSupplier getter,
                                             Consumer<Boolean> setter,
                                             String onLabel, String offLabel) {
        return ButtonWidget.builder(
                Text.literal(getter.getAsBoolean() ? onLabel : offLabel),
                b -> {
                    boolean next = !getter.getAsBoolean();
                    setter.accept(next);
                    b.setMessage(Text.literal(next ? onLabel : offLabel));
                }
        ).dimensions(0, 0, w, 18).build();
    }

    private static ButtonWidget actionButton(int w, String label, Runnable action) {
        return ButtonWidget.builder(Text.literal(label), b -> action.run())
                .dimensions(0, 0, w, 18).build();
    }

    /** Recording key name and start/stop access for the config tab. */
    public static final class RecordingKeyNames {
        private RecordingKeyNames() {
        }

        public static String primary() {
            try {
                var binding = me.Gabix.recording.RecordingMod.getRecordKey();
                if (binding != null) {
                    String name = binding.getBoundKeyLocalizedText().getString();
                    if (name != null && !name.isEmpty()) return name;
                }
            } catch (Throwable ignored) {
            }
            return "F9";
        }

        public static void toggle() {
            me.Gabix.recording.RecordingMod.toggleNow();
        }
    }

    //? if >=1.20 {
    /*@Override
    public void render(DrawContext m, int mx, int my, float d) {
    *///?} else {
    @Override
    public void render(MatrixStack m, int mx, int my, float d) {
    //?}
        super.render(m, mx, my, d);
        GuiCompat.drawCenteredText(textRenderer, m, title, width / 2, 8, 0xFFFFFF);

        List<Category> visible = visibleCategories();
        int tw = tabWidth(visible.size());
        int total = tw * visible.size();
        int startX = (width - total) / 2;

        for (int i = 0; i < visible.size(); i++) {
            Category cat = visible.get(i);
            boolean active = (cat == currentCategory);
            boolean hovered = !active && mx >= startX + i * tw && mx <= startX + (i + 1) * tw - 2
                    && my >= TAB_Y && my <= TAB_Y + TAB_HEIGHT;
            int tx = startX + i * tw;

            int bgColor = active ? 0x66000000 : (hovered ? 0x44FFFFFF : 0x22000000);
            GuiCompat.fill(m, tx, TAB_Y, tx + tw - 2, TAB_Y + TAB_HEIGHT, bgColor);
            GuiCompat.fill(m, tx, TAB_Y, tx + tw - 2, TAB_Y + 1, 0x44FFFFFF);

            String text = (active ? "§l" : "") + cat.name;
            int color = active ? cat.accent : (hovered ? 0xFFFFFF : 0xAAAAAA);
            int textWidth = textRenderer.getWidth(text);
            GuiCompat.drawText(textRenderer, m, Text.literal(text), tx + (tw - 2 - textWidth) / 2, TAB_Y + (TAB_HEIGHT - 8) / 2, color);

            if (active) {
                GuiCompat.fill(m, tx, TAB_Y + TAB_HEIGHT, tx + tw - 2, TAB_Y + TAB_HEIGHT + 2, cat.accent | 0xFF000000);
            }
        }
    }

    private class ItemPresetListWidget extends ElementListWidget<ItemPresetListWidget.Entry> {

        ItemPresetListWidget(StorageConfig config, Category cat) {
            super(StorageConfigScreen.this.client, StorageConfigScreen.this.width,
                    StorageConfigScreen.this.height, 55,
                    StorageConfigScreen.this.height - 34, 24);
            buildEntries(config, cat);
        }

        private void buildEntries(StorageConfig config, Category cat) {
            switch (cat) {
                case GENERAL -> {
                    addEntry(new SectionHeader("Boss", 0xFFFF8080));
                    addEntry(new AutoBossDetectionEntry(config));
                    addEntry(new BossNotificationEntry(config));
                    addEntry(new SectionHeader("Kijelzés", 0xFF60C0FF));
                    addEntry(new DisplayTogglesEntry(config));
                    addEntry(new CooldownReadyEntry(config));
                    addEntry(new FpsCpsToggleEntry(config));
                    addEntry(new ArrowTotemToggleEntry(config));
                    addEntry(new LidercTimerEntry(config));            // ← ez az új sor
                    addEntry(new SectionHeader("HUD Slotok", 0xFF80FF80));
                    addEntry(new HudSlotsToggleEntry(config));
                }
                case PERFORMANCE -> {
                    addEntry(new SectionHeader("Inaktív ablak", 0xFFFFA040));
                    addEntry(new NoRenderInactiveEntry(config));
                    addEntry(new MuteOnInactiveEntry(config));
                    addEntry(new PauseHudOnInactiveEntry(config));
                    addEntry(new PauseBossMonitorOnInactiveEntry(config));
                    addEntry(new PauseChunkLoadingOnInactiveEntry(config));
                    addEntry(new DownscaleOnInactiveEntry(config));
                    addEntry(new SectionHeader("FPS Limit", 0xFFFF6060));
                    addEntry(new FpsLimitEntry(config));
                    addEntry(new FpsLimitImmediateEntry(config));
                    addEntry(new SectionHeader("Chunk optimalizálás", 0xFF60FF60));
                    addEntry(new ChunkOptimizeEntry(config));
                    addEntry(new ChunkBudgetEntry(config));
                    addEntry(new ChunkDistancePriorityEntry(config));
                    addEntry(new ChunkOcclusionEntry(config));
                    addEntry(new ChunkLodEntry(config));
                    addEntry(new SectionHeader("Chunk fade-in", 0xFF80FFFF));
                    addEntry(new ChunkFadeEntry(config));
                    addEntry(new ChunkFadeDurationEntry(config));
                    addEntry(new ChunkFadeSkipToggleEntry(config));
                    addEntry(new ChunkFadeSkipEntry(config));
                }
                case VISUAL -> {
                    addEntry(new SectionHeader("Részecskék", 0xFFD060FF));
                    addEntry(new HideBlockBreakingParticlesEntry(config));
                    addEntry(new HideAllParticlesEntry(config));
                    addEntry(new SectionHeader("Egyéb", 0xFFFF8040));
                    addEntry(new FireOverlayEntry(config));
                    addEntry(new MotionBlurEntry(config));
                    addEntry(new MotionBlurStrengthEntry(config));
                    addEntry(new HintEntry("§8Erősség: kisebb = alig látszik, nagyobb = erősebben elkenődik. Alap: 0.70 (közepes)."));
                    addEntry(new MotionBlurSamplesEntry(config));
                    addEntry(new HintEntry("§8Minták: több = simább, de lassabb. kevesebb = gyorsabb, szaggatottabb. Alap: 7."));
                    addEntry(new SectionHeader("Title / HUD effektek", 0xFF60C0FF));
                    addEntry(new HidePuaTitleSubtitleEntry(config));
                }
                case RECORDING -> {
                    addEntry(new SectionHeader("Felvétel", 0xFFFF5050));
                    addEntry(new RecordingKeyHintEntry());
                    addEntry(new RecordingQualityEntry(config));
                    addEntry(new RecordingFpsEntry(config));
                    addEntry(new RecordingJpegEntry(config));
                    addEntry(new RecordingIndicatorEntry(config));
                    addEntry(new SectionHeader("Mentés", 0xFFFFA040));
                    addEntry(new RecordingFolderEntry(config));
                    addEntry(new RecordingOpenFolderEntry(config));
                    addEntry(new RecordingStatusEntry(config));
                }
        case DEVELOPER -> {
                    addEntry(new SectionHeader("Fejlesztői eszközök", 0xFFFF4040));
                    addEntry(new DevToolsMasterEntry(config));

                    if (DevAccess.isToolsEnabled()) {
                        if (mcButtonUnlocked) addEntry(new McSettingsApplyEntry(config));
                        if (blockTexturesUnlocked) addEntry(new HideBlockTexturesEntry(config));
                        if (!mcButtonUnlocked && !blockTexturesUnlocked) {
                            addEntry(new HintEntry("Gépeld be: §emarcsi §7/ §eseged §7a funkciókéhoz"));
                        }
                        addEntry(new DebugInfoEntry(config));
                    } else {
                        addEntry(new HintEntry("§cDev eszközök kikapcsolva. §7A H/J/I/O/U billentyűk inaktívak."));
                    }
                    addEntry(new HintEntry("Vidd az egeret egy tárgyra egy konténerben: az adatai a vágólapra kerülnek."));

                    boolean hasNormal = config.normalItems != null && !config.normalItems.isEmpty();
                    boolean hasLeveled = config.leveledItems != null && !config.leveledItems.isEmpty();

                    if (hasNormal) {
                        addEntry(new SectionHeader("Normál Itemek", 0xFF60FF60));
                        config.normalItems.forEach(p -> addEntry(new NormalItemEntry(p)));
                    }
                    if (hasLeveled) {
                        addEntry(new SectionHeader("Fejleszthető Itemek", 0xFF60C0FF));
                        config.leveledItems.forEach(p -> addEntry(new LeveledItemHeaderEntry(p, this)));
                    }
                    if (!hasNormal && !hasLeveled) {
                        addEntry(new EmptyEntry("Nincsenek item presetek"));
                    }
                }
            }
        }

        private class RecordingKeyHintEntry extends BaseEntry {
            RecordingKeyHintEntry() {
            }

            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA2222);
                label(m, "§c§lREC §r§7- §f" + RecordingKeyNames.primary(), x + 10, y + 5);
                label(m, "§8start / stop", x + w - 96, y + 5);
            }
        }

        private class RecordingQualityEntry extends BaseEntry {
            private final RecordingQualitySlider slider;
            RecordingQualityEntry(StorageConfig c) {
                slider = new RecordingQualitySlider(0, 0, 140, 18, c);
                children.add(slider); selectables.add(slider);
                reset(d -> c.recordingQuality = d.recordingQuality);
            }
            @Override public boolean mouseClicked(double mx, double my, int b) { return slider.mouseClicked(mx, my, b); }
            @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { return slider.mouseDragged(mx, my, b, dx, dy); }
            @Override public boolean mouseReleased(double mx, double my, int b) {
                boolean r = slider.mouseReleased(mx, my, b); StorageConfigSaver.requestSave(config); return r;
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA2222);
                label(m, "§cMinőség", x + 10, y + 5);
                slider.setX(x + w - 148); slider.setY(y + 1); GuiCompat.renderWidget(slider, m, mx, my, d);
            }
        }

        private class RecordingFpsEntry extends BaseEntry {
            private final RecordingFpsSlider slider;
            RecordingFpsEntry(StorageConfig c) {
                slider = new RecordingFpsSlider(0, 0, 140, 18, c);
                children.add(slider); selectables.add(slider);
                reset(d -> c.recordingFps = d.recordingFps);
            }
            @Override public boolean mouseClicked(double mx, double my, int b) { return slider.mouseClicked(mx, my, b); }
            @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { return slider.mouseDragged(mx, my, b, dx, dy); }
            @Override public boolean mouseReleased(double mx, double my, int b) {
                boolean r = slider.mouseReleased(mx, my, b); StorageConfigSaver.requestSave(config); return r;
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA2222);
                label(m, "§cKocka / másodperc", x + 10, y + 5);
                slider.setX(x + w - 148); slider.setY(y + 1); GuiCompat.renderWidget(slider, m, mx, my, d);
            }
        }

        private class RecordingJpegEntry extends BaseEntry {
            private final RecordingJpegSlider slider;
            RecordingJpegEntry(StorageConfig c) {
                slider = new RecordingJpegSlider(0, 0, 140, 18, c);
                children.add(slider); selectables.add(slider);
                reset(d -> c.recordingJpegQuality = d.recordingJpegQuality);
            }
            @Override public boolean mouseClicked(double mx, double my, int b) { return slider.mouseClicked(mx, my, b); }
            @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { return slider.mouseDragged(mx, my, b, dx, dy); }
            @Override public boolean mouseReleased(double mx, double my, int b) {
                boolean r = slider.mouseReleased(mx, my, b); StorageConfigSaver.requestSave(config); return r;
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA2222);
                label(m, "§cKépminőség", x + 10, y + 5);
                slider.setX(x + w - 148); slider.setY(y + 1); GuiCompat.renderWidget(slider, m, mx, my, d);
            }
        }

        private class RecordingIndicatorEntry extends BaseEntry {
            private final ButtonWidget toggle;
            RecordingIndicatorEntry(StorageConfig c) {
                toggle = track(toggleButton(50,
                        () -> c.recordingShowIndicator,
                        v -> { c.recordingShowIndicator = v; StorageConfigSaver.requestSave(c); },
                        "§aON", "§cOFF"));
                reset(d -> c.recordingShowIndicator = d.recordingShowIndicator);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA2222);
                label(m, "§cREC jelzés mutatása", x + 10, y + 5);
                toggle.setX(x + w - 60); toggle.setY(y + 1); GuiCompat.renderWidget(toggle, m, mx, my, d);
            }
        }

        private class RecordingFolderEntry extends BaseEntry {
            private final TextFieldWidget field;
            RecordingFolderEntry(StorageConfig c) {
                field = new TextFieldWidget(StorageConfigScreen.this.textRenderer, 0, 0, 200, 16,
                        Text.literal("Mappa"));
                field.setMaxLength(200);
                field.setText(c.recordingFolder == null ? "recordings" : c.recordingFolder);
                field.setChangedListener(t -> {
                    String value = t == null ? "" : t.trim();
                    c.recordingFolder = value.isEmpty() ? "recordings" : value;
                    StorageConfigSaver.requestSave(c);
                });
                children.add(field);
                reset(d -> c.recordingFolder = d.recordingFolder);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA2222);
                label(m, "§cMappa", x + 10, y + 5);
                field.setX(x + 70); field.setY(y + 1); GuiCompat.renderWidget(field, m, mx, my, d);
            }
            @Override public boolean mouseClicked(double mx, double my, int b) {
                return field.mouseClicked(mx, my, b) || super.mouseClicked(mx, my, b);
            }
            @Override public boolean keyPressed(int k, int s, int mo) {
                return field.keyPressed(k, s, mo) || super.keyPressed(k, s, mo);
            }
            @Override public boolean charTyped(char ch, int mo) {
                return field.charTyped(ch, mo) || super.charTyped(ch, mo);
            }
        }

        private class RecordingOpenFolderEntry extends BaseEntry {
            private final ButtonWidget open;
            RecordingOpenFolderEntry(StorageConfig c) {
                open = track(ButtonWidget.builder(Text.literal("§aMappa megnyitása"), b -> {
                    java.io.File folder = me.Gabix.recording.RecordingMod.resolveFolder(c);
                    if (!folder.exists()) folder.mkdirs();
                    me.Gabix.recording.RecordingMod.openFolder(folder);
                }).dimensions(0, 0, 130, 18).build());
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA2222);
                label(m, "§cFelvételek", x + 10, y + 5);
                open.setX(x + w - 140); open.setY(y + 1); GuiCompat.renderWidget(open, m, mx, my, d);
            }
        }

        private class RecordingStatusEntry extends BaseEntry {
            private final ButtonWidget toggleBtn;
            RecordingStatusEntry(StorageConfig c) {
                toggleBtn = track(ButtonWidget.builder(Text.literal("§cIndítás / leállítás"), b ->
                        RecordingKeyNames.toggle()).dimensions(0, 0, 130, 18).build());
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA2222);
                boolean active = me.Gabix.recording.ScreenRecorder.isActive();
                String status = active
                        ? "§c● Recording §7" + (me.Gabix.recording.ScreenRecorder.getElapsedMs() / 1000L) + "s"
                        : "§7Idle";
                label(m, status, x + 10, y + 5);
                toggleBtn.setX(x + w - 140); toggleBtn.setY(y + 1); GuiCompat.renderWidget(toggleBtn, m, mx, my, d);
            }
        }

        Entry getHoveredEntry(double x, double y) { return getEntryAtPosition(x, y); }
        int getLeft()   { return left; }
        int getRight()  { return right; }
        int getTop()    { return top; }
        int getBottom() { return bottom; }

        /** Small ↺ chip that sits in the gutter left of a row. */
        private int resetX(int rowX) {
            return Math.max(left + 2, rowX - 22);
        }

        private BaseEntry resetAt(double mx, double my) {
            for (int i = 0; i < children().size(); i++) {
                var e = children().get(i);
                if (!(e instanceof BaseEntry be) || !be.hasReset()) continue;
                int cx = resetX(getRowLeft());
                int cy = getRowTop(i);
                if (cy < top || cy + 18 > bottom) continue;
                if (mx >= cx && mx < cx + 18 && my >= cy && my < cy + 18) return be;
            }
            return null;
        }

        //? if >=1.20 {
        /*@Override
        public void render(DrawContext m, int mx, int my, float d) {
            super.render(m, mx, my, d);
            renderResetChips(m, mx, my);
        }
        *///?} else {
        @Override
        public void render(MatrixStack m, int mx, int my, float d) {
            super.render(m, mx, my, d);
            renderResetChips(m, mx, my);
        }
        //?}

        //? if >=1.20 {
        /*private void renderResetChips(DrawContext m, int mx, int my) {
        *///?} else {
        private void renderResetChips(MatrixStack m, int mx, int my) {
        //?}
            int rowX = getRowLeft();
            for (int i = 0; i < children().size(); i++) {
                var e = children().get(i);
                if (!(e instanceof BaseEntry be) || !be.hasReset()) continue;
                int y = getRowTop(i);
                if (y < top || y + 18 > bottom) continue;
                int x = resetX(rowX);
                boolean hov = mx >= x && mx < x + 18 && my >= y && my < y + 18;
                GuiCompat.fill(m, x, y, x + 18, y + 16, hov ? 0xCCAA2222 : 0x88000000);
                GuiCompat.drawCenteredText(StorageConfigScreen.this.textRenderer, m,
                        Text.literal(hov ? "§f↺" : "§7↺"), x + 9, y + 4, 0xFFFFFF);
            }
        }

        @Override
        public boolean mouseClicked(double mx, double my, int b) {
            if (b == 0) {
                BaseEntry target = resetAt(mx, my);
                if (target != null) {
                    target.applyReset();
                    refreshRows();
                    return true;
                }
            }
            return super.mouseClicked(mx, my, b);
        }

        /** Rebuilds the rows from the config so sliders and buttons show reset values. */
        void refreshRows() {
            double scroll = getScrollAmount();
            clearEntries();
            buildEntries(StorageConfigScreen.this.config, StorageConfigScreen.this.currentCategory);
            setScrollAmount(scroll);
        }

        void toggleLevels(LeveledItemHeaderEntry header, StorageConfig.LeveledItemPreset preset) {
            if (preset.levels == null || preset.levels.isEmpty()) return;
            var idx = children().indexOf(header);
            if (idx == -1) return;
            if (header.isExpanded()) {
                int offset = 1;
                for (var level : preset.levels)
                    children().add(idx + offset++, new LevelSubEntry(level));
            } else {
                for (int i = 0; i < preset.levels.size(); i++)
                    if (idx + 1 < children().size() && children().get(idx + 1) instanceof LevelSubEntry)
                        children().remove(idx + 1);
            }
        }

        @Override public int getRowWidth() { return 380; }
        @Override protected int getScrollbarPositionX() { return width / 2 + 200; }

        abstract static class Entry extends ElementListWidget.Entry<Entry> {}

        abstract class BaseEntry extends Entry {
            protected final List<Element> children = new ArrayList<>();
            protected final List<Selectable> selectables = new ArrayList<>();
            /** Restores this row's config fields to their defaults; null = no reset chip. */
            private Runnable resetAction;

            @Override public List<? extends Element> children() { return children; }
            @Override public List<? extends Selectable> selectableChildren() { return selectables; }

            /**
             * Marks the row as resettable. {@code restore} receives the default config
             * and copies the fields this row edits back onto the live config.
             */
            protected void reset(Consumer<StorageConfig> restore) {
                reset(restore, null);
            }

            /** Same as {@link #reset(Consumer)}, plus a hook for runtime side effects. */
            protected void reset(Consumer<StorageConfig> restore, Runnable afterReset) {
                this.resetAction = () -> {
                    restore.accept(StorageConfig.defaults());
                    StorageConfigSaver.requestSave(StorageConfigScreen.this.config);
                    if (afterReset != null) afterReset.run();
                };
            }

            boolean hasReset() { return resetAction != null; }

            void applyReset() {
                if (resetAction != null) resetAction.run();
            }

            protected <T extends ButtonWidget> T track(T b) {
                children.add(b); selectables.add(b); return b;
            }

            //? if >=1.20 {
            /*protected void fillBg(DrawContext m, int x, int y, int w, int h, int color) {
            *///?} else {
            protected void fillBg(MatrixStack m, int x, int y, int w, int h, int color) {
            //?}
                GuiCompat.fill(m, x, y, x + w, y + h - 2, color);
                GuiCompat.fill(m, x, y, x + w, y + 1, (color & 0x00FFFFFF) | 0x66000000);
                GuiCompat.fill(m, x, y + h - 3, x + w, y + h - 2, 0x55000000);
            }

            //? if >=1.20 {
            /*protected void label(DrawContext m, String t, int x, int y, int c) {
            *///?} else {
            protected void label(MatrixStack m, String t, int x, int y, int c) {
            //?}
                GuiCompat.drawText(StorageConfigScreen.this.textRenderer, m, Text.literal(t), x, y, c);
            }
            //? if >=1.20 {
            /*protected void label(DrawContext m, String t, int x, int y) { label(m, t, x, y, 0xFFFFFF); }
            *///?} else {
            protected void label(MatrixStack m, String t, int x, int y) { label(m, t, x, y, 0xFFFFFF); }
            //?}
        }

        class SectionHeader extends Entry {
            final String title; final int color;
            SectionHeader(String title, int color) { this.title = title; this.color = color; }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                GuiCompat.fill(m, x, y + 4, x + w, y + h - 6, 0x33000000);
                GuiCompat.fill(m, x, y + 4, x + 4, y + h - 6, color | 0xFF000000);
                GuiCompat.drawText(StorageConfigScreen.this.textRenderer, m,
                        Text.literal("§l" + title), x + 12, y + 8, 0xFFFFFF);
            }
            @Override public List<? extends Element> children() { return List.of(); }
            @Override public List<? extends Selectable> selectableChildren() { return List.of(); }
        }

        class EmptyEntry extends Entry {
            final String msg;
            EmptyEntry(String msg) { this.msg = msg; }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                GuiCompat.drawCenteredText(StorageConfigScreen.this.textRenderer, m,
                        Text.literal("§7" + msg), x + w / 2, y + h / 2 - 4, 0xAAAAAA);
            }
            @Override public List<? extends Element> children() { return List.of(); }
            @Override public List<? extends Selectable> selectableChildren() { return List.of(); }
        }

        class HintEntry extends Entry {
            final String msg;
            HintEntry(String msg) { this.msg = msg; }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                GuiCompat.fill(m, x, y, x + w, y + h - 2, 0x33000000);
                GuiCompat.drawText(StorageConfigScreen.this.textRenderer, m,
                        Text.literal("§7§o" + msg), x + 10, y + 6, 0xAAAAAA);
            }
            @Override public List<? extends Element> children() { return List.of(); }
            @Override public List<? extends Selectable> selectableChildren() { return List.of(); }
        }

        class DevToolsMasterEntry extends BaseEntry {
            private final ButtonWidget toggleBtn;
            DevToolsMasterEntry(StorageConfig c) {
                toggleBtn = track(toggleButton(60,
                        () -> DevAccess.isToolsEnabled(),
                        v -> {
                            DevAccess.setToolsEnabled(v);
                            StorageConfigScreen.this.clearAndInit();
                        },
                        "§aBE", "§cKI"));
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, DevAccess.isToolsEnabled() ? 0x5540FF40 : 0x55FF4040);
                label(m, "§e§lDev Eszközök használata", x + 10, y + 5);
                toggleBtn.setX(x + w - 70);
                toggleBtn.setY(y + 1);
                GuiCompat.renderWidget(toggleBtn, m, mx, my, d);
            }
        }

        private class AutoBossDetectionEntry extends BaseEntry {
            private final ButtonWidget btn;
            AutoBossDetectionEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.autoBossDetection,
                        v -> { c.autoBossDetection = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                reset(d -> c.autoBossDetection = d.autoBossDetection);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4400AAAA);
                label(m, "§bAuto Boss Felismerés", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class BossNotificationEntry extends BaseEntry {
            private final ButtonWidget cycle;
            BossNotificationEntry(StorageConfig c) {
                cycle = track(ButtonWidget.builder(Text.literal(c.selectedBossNotification), b -> {
                    int cur = 0;
                    for (int idx = 0; idx < BOSS_CHOICES.length; idx++)
                        if (BOSS_CHOICES[idx].equals(c.selectedBossNotification)) { cur = idx; break; }
                    c.selectedBossNotification = BOSS_CHOICES[(cur + 1) % BOSS_CHOICES.length];
                    b.setMessage(Text.literal(c.selectedBossNotification));
                    StorageConfigSaver.requestSave(c);
                }).dimensions(0, 0, 110, 18).build());
                reset(d -> c.selectedBossNotification = d.selectedBossNotification);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4400AAAA);
                label(m, "§bBoss Értesítő", x + 10, y + 5);
                cycle.setX(x + w - 116); cycle.setY(y + 1); GuiCompat.renderWidget(cycle, m, mx, my, d);
            }
        }

        private class DisplayTogglesEntry extends BaseEntry {
            private final ButtonWidget mana, dmg;
            DisplayTogglesEntry(StorageConfig c) {
                mana = track(toggleButton(50,
                        () -> c.showMana, v -> { c.showMana = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                dmg  = track(toggleButton(50,
                        () -> c.showDamage, v -> { c.showDamage = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> { c.showMana = d.showMana; c.showDamage = d.showDamage; });
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x445555AA);
                label(m, "§bMana", x + 10, y + 5);
                mana.setX(x + 60); mana.setY(y + 1); GuiCompat.renderWidget(mana, m, mx, my, d);
                label(m, "§cSebzés", x + 190, y + 5);
                dmg.setX(x + 240); dmg.setY(y + 1); GuiCompat.renderWidget(dmg, m, mx, my, d);
            }
        }

        private class CooldownReadyEntry extends BaseEntry {
            private final ButtonWidget btn;
            CooldownReadyEntry(StorageConfig c) {
                btn = track(toggleButton(110,
                        () -> c.cooldownReadyText,
                        v -> { c.cooldownReadyText = v; StorageConfigSaver.requestSave(c); },
                        "§eKész felirat", "§a✔ Pipa"));
                reset(d -> c.cooldownReadyText = d.cooldownReadyText);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AAAA55);
                label(m, "§eCooldown kész jelzés", x + 10, y + 5);
                btn.setX(x + w - 120); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class FpsCpsToggleEntry extends BaseEntry {
            private final ButtonWidget fps, cps;
            FpsCpsToggleEntry(StorageConfig c) {
                fps = track(toggleButton(80,
                        () -> c.showFps, v -> { c.showFps = v; StorageConfigSaver.requestSave(c); }, "§aFPS BE", "§cFPS KI"));
                cps = track(toggleButton(80,
                        () -> c.showCps, v -> { c.showCps = v; StorageConfigSaver.requestSave(c); }, "§aCPS BE", "§cCPS KI"));
                reset(d -> { c.showFps = d.showFps; c.showCps = d.showCps; });
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                var cfg = StorageConfigScreen.this.config;
                fillBg(m, x, y, w, h, 0x44AA88AA);
                label(m, "§dFPS / CPS", x + 10, y + 5);
                fps.setX(x + 90); fps.setY(y + 1); GuiCompat.renderWidget(fps, m, mx, my, d);
                cps.setX(x + 175); cps.setY(y + 1); GuiCompat.renderWidget(cps, m, mx, my, d);
                label(m, "§7(" + cfg.fpsX + "," + cfg.fpsY + " | " + cfg.cpsX + "," + cfg.cpsY + ")",
                        x + 260, y + 5, 0xAAAAAA);
            }
        }

        private class ArrowTotemToggleEntry extends BaseEntry {
            private final ButtonWidget arrows, totems;
            ArrowTotemToggleEntry(StorageConfig c) {
                arrows = track(toggleButton(80,
                        () -> c.showArrowAps, v -> { c.showArrowAps = v; StorageConfigSaver.requestSave(c); }, "§aNYÍL BE", "§cNYÍL KI"));
                totems = track(toggleButton(80,
                        () -> c.showTotems, v -> { c.showTotems = v; StorageConfigSaver.requestSave(c); }, "§aTOTEM BE", "§cTOTEM KI"));
                reset(d -> { c.showArrowAps = d.showArrowAps; c.showTotems = d.showTotems; });
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                var cfg = StorageConfigScreen.this.config;
                fillBg(m, x, y, w, h, 0x44AAAA88);
                label(m, "§eNyíl/mp / Totem", x + 10, y + 5);
                arrows.setX(x + 90); arrows.setY(y + 1); GuiCompat.renderWidget(arrows, m, mx, my, d);
                totems.setX(x + 175); totems.setY(y + 1); GuiCompat.renderWidget(totems, m, mx, my, d);
                label(m, "§7(" + cfg.arrowX + "," + cfg.arrowY + " | " + cfg.totemX + "," + cfg.totemY + ")",
                        x + 260, y + 5, 0xAAAAAA);
            }
        }
        private class LidercTimerEntry extends BaseEntry {
            private final ButtonWidget toggle;

            LidercTimerEntry(StorageConfig c) {
                toggle = track(toggleButton(50,
                        () -> c.showLidercTimer,
                        v -> { c.showLidercTimer = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                reset(d -> c.showLidercTimer = d.showLidercTimer);
            }

            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h,
                               int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h,
                               int mx, int my, boolean hov, float d) {
            //?}
                var cfg = StorageConfigScreen.this.config;
                fillBg(m, x, y, w, h, 0x44AA55AA);
                label(m, "§dLidérc cooldown láthatóság", x + 10, y + 5);
                toggle.setX(x + w - 60);
                toggle.setY(y + 1);
                GuiCompat.renderWidget(toggle, m, mx, my, d);
                label(m, "§7(" + cfg.lidercTimerX + "," + cfg.lidercTimerY + ")",
                        x + w - 160, y + 5, 0xAAAAAA);
            }
        }
        private class HudSlotsToggleEntry extends BaseEntry {
            private final List<ButtonWidget> slots = new ArrayList<>();
            HudSlotsToggleEntry(StorageConfig c) {
                for (int i = 0; i < 10; i++) {
                    final int idx = i;
                    ButtonWidget b = (i == 0)
                            ? toggleButton(18,
                            () -> c.offhandSlotEnabled,
                            v -> { c.offhandSlotEnabled = v; StorageConfigSaver.requestSave(c); },
                            "§a0", "§c0")
                            : toggleButton(18,
                            () -> c.hudSlotsEnabled[idx - 1],
                            v -> { c.hudSlotsEnabled[idx - 1] = v; StorageConfigSaver.requestSave(c); },
                            "§a" + idx, "§c" + idx);
                    slots.add(b); track(b);
                }
                reset(d -> {
                    c.offhandSlotEnabled = d.offhandSlotEnabled;
                    if (d.hudSlotsEnabled != null)
                        System.arraycopy(d.hudSlotsEnabled, 0,
                                c.hudSlotsEnabled, 0,
                                Math.min(d.hudSlotsEnabled.length, c.hudSlotsEnabled.length));
                });
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4422AAAA);
                label(m, "§eHUD Slotok (0 = offhand)", x + 10, y + 5);
                int sx = x + w - 200;
                for (int j = 0; j < slots.size(); j++) {
                    var b = slots.get(j);
                    b.setX(sx + j * 20); b.setY(y + 1); GuiCompat.renderWidget(b, m, mx, my, d);
                }
            }
        }

        private class NoRenderInactiveEntry extends BaseEntry {
            private final ButtonWidget btn;
            NoRenderInactiveEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.noRenderOnInactive, v -> { c.noRenderOnInactive = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.noRenderOnInactive = d.noRenderOnInactive);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA5500);
                label(m, "§6NoRender inaktív ablaknál", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class MuteOnInactiveEntry extends BaseEntry {
            private final ButtonWidget btn;
            MuteOnInactiveEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.muteOnInactive, v -> { c.muteOnInactive = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.muteOnInactive = d.muteOnInactive);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA5500);
                label(m, "§6Némítás inaktív ablaknál", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class PauseHudOnInactiveEntry extends BaseEntry {
            private final ButtonWidget btn;
            PauseHudOnInactiveEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.pauseHudOnInactive,
                        v -> { c.pauseHudOnInactive = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.pauseHudOnInactive = d.pauseHudOnInactive);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA5500);
                label(m, "§6HUD renderelés szüneteltetése inaktívkor", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class PauseBossMonitorOnInactiveEntry extends BaseEntry {
            private final ButtonWidget btn;
            PauseBossMonitorOnInactiveEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.pauseBossMonitorOnInactive,
                        v -> { c.pauseBossMonitorOnInactive = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.pauseBossMonitorOnInactive = d.pauseBossMonitorOnInactive);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA5500);
                label(m, "§6BossMonitor tick szüneteltetése inaktívkor", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class PauseChunkLoadingOnInactiveEntry extends BaseEntry {
            private final ButtonWidget btn;
            PauseChunkLoadingOnInactiveEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.pauseChunkLoadingOnInactive,
                        v -> { c.pauseChunkLoadingOnInactive = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.pauseChunkLoadingOnInactive = d.pauseChunkLoadingOnInactive);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA5500);
                label(m, "§6Chunk mesh építés szüneteltetése inaktívkor", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class DownscaleOnInactiveEntry extends BaseEntry {
            private final ButtonWidget toggleBtn;
            private final RenderScaleSlider slider;

            DownscaleOnInactiveEntry(StorageConfig c) {
                toggleBtn = track(toggleButton(50,
                        () -> c.downscaleOnInactive,
                        v -> { c.downscaleOnInactive = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                slider = new RenderScaleSlider(0, 0, 130, 18, c);
                children.add(slider);
                selectables.add(slider);
                reset(d -> { c.downscaleOnInactive = d.downscaleOnInactive; c.inactiveResolutionScale = d.inactiveResolutionScale; });
            }

            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA5500);
                label(m, "§6Render felbontás csökkentés inaktívkor", x + 10, y + 5);
                toggleBtn.setX(x + w - 200);
                toggleBtn.setY(y + 1);
                GuiCompat.renderWidget(toggleBtn, m, mx, my, d);
                slider.setX(x + w - 140);
                slider.setY(y + 1);
                GuiCompat.renderWidget(slider, m, mx, my, d);
            }

            @Override public boolean mouseClicked(double mx, double my, int b) {
                return slider.mouseClicked(mx, my, b) || super.mouseClicked(mx, my, b);
            }
            @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
                return slider.mouseDragged(mx, my, b, dx, dy);
            }
            @Override public boolean mouseReleased(double mx, double my, int b) {
                boolean r = slider.mouseReleased(mx, my, b);
                StorageConfigSaver.requestSave(config);
                return r;
            }
        }

        private class FpsLimitEntry extends BaseEntry {
            private final ButtonWidget toggle, minM, minP, secM, secP;
            private final TextFieldWidget field;
            FpsLimitEntry(StorageConfig c) {
                toggle = track(toggleButton(36,
                        () -> c.fpsLimitOnInactive, v -> { c.fpsLimitOnInactive = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                minM = track(actionButton(16, "-", () -> { if (c.fpsLimitMinutes > 0) c.fpsLimitMinutes--; StorageConfigSaver.requestSave(c); }));
                minP = track(actionButton(16, "+", () -> { if (c.fpsLimitMinutes < 60) c.fpsLimitMinutes++; StorageConfigSaver.requestSave(c); }));
                secM = track(actionButton(16, "-", () -> { if (c.fpsLimitSeconds >= 5) c.fpsLimitSeconds -= 5; StorageConfigSaver.requestSave(c); }));
                secP = track(actionButton(16, "+", () -> { if (c.fpsLimitSeconds < 55) c.fpsLimitSeconds += 55; StorageConfigSaver.requestSave(c); }));

                field = new TextFieldWidget(StorageConfigScreen.this.textRenderer, 0, 0, 44, 16, Text.literal("FPS"));
                field.setText(String.valueOf(c.fpsLimitValue));
                field.setChangedListener(t -> {
                    try {
                        int v = Integer.parseInt(t);
                        boolean ok = v >= 1 && v <= 260;
                        if (ok) { c.fpsLimitValue = v; StorageConfigSaver.requestSave(c); }
                        field.setEditableColor(ok ? 0xFFFFFF : 0xFF5555);
                    } catch (NumberFormatException e) { field.setEditableColor(0xFF5555); }
                });
                children.add(field);
                reset(d -> {
                    c.fpsLimitOnInactive = d.fpsLimitOnInactive;
                    c.fpsLimitMinutes = d.fpsLimitMinutes;
                    c.fpsLimitSeconds = d.fpsLimitSeconds;
                    c.fpsLimitValue = d.fpsLimitValue;
                });
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                var cfg = StorageConfigScreen.this.config;
                fillBg(m, x, y, w, h, 0x44AA5500);
                label(m, "§6Auto FPS Limit idle", x + 10, y + 5);
                toggle.setX(x + 140); toggle.setY(y + 1); GuiCompat.renderWidget(toggle, m, mx, my, d);
                minM.setX(x + 180); minM.setY(y + 1); GuiCompat.renderWidget(minM, m, mx, my, d);
                label(m, cfg.fpsLimitMinutes + "m", x + 200, y + 5, 0xFFFF55);
                minP.setX(x + 224); minP.setY(y + 1); GuiCompat.renderWidget(minP, m, mx, my, d);
                secM.setX(x + 248); secM.setY(y + 1); GuiCompat.renderWidget(secM, m, mx, my, d);
                label(m, cfg.fpsLimitSeconds + "s", x + 268, y + 5, 0xFFFF55);
                secP.setX(x + 292); secP.setY(y + 1); GuiCompat.renderWidget(secP, m, mx, my, d);
                field.setX(x + 316); field.setY(y + 1); GuiCompat.renderWidget(field, m, mx, my, d);
            }
            @Override public boolean mouseClicked(double mx, double my, int b) {
                return field.mouseClicked(mx, my, b) || super.mouseClicked(mx, my, b);
            }
            @Override public boolean keyPressed(int k, int s, int mo) {
                return field.keyPressed(k, s, mo) || super.keyPressed(k, s, mo);
            }
            @Override public boolean charTyped(char c, int mo) {
                return field.charTyped(c, mo) || super.charTyped(c, mo);
            }
        }

        private class FpsLimitImmediateEntry extends BaseEntry {
            private final ButtonWidget btn;
            FpsLimitImmediateEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.fpsLimitImmediateOnInactive,
                        v -> { c.fpsLimitImmediateOnInactive = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.fpsLimitImmediateOnInactive = d.fpsLimitImmediateOnInactive);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA5500);
                label(m, "§6FPS Limit azonnal inaktívkor", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class ChunkOptimizeEntry extends BaseEntry {
            private final ButtonWidget btn;
            ChunkOptimizeEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.chunkLoadOptimization,
                        v -> { c.chunkLoadOptimization = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.chunkLoadOptimization = d.chunkLoadOptimization);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4455AA55);
                label(m, "§aChunk betöltés optimalizálás", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class ChunkBudgetEntry extends BaseEntry {
            private final ChunkBudgetSlider slider;
            ChunkBudgetEntry(StorageConfig c) {
                slider = new ChunkBudgetSlider(0, 0, 220, 18, c);
                children.add(slider); selectables.add(slider);
                reset(d -> c.chunkBuildBudget = d.chunkBuildBudget);
            }
            @Override public boolean mouseClicked(double mx, double my, int b) { return slider.mouseClicked(mx, my, b); }
            @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { return slider.mouseDragged(mx, my, b, dx, dy); }
            @Override public boolean mouseReleased(double mx, double my, int b) {
                boolean r = slider.mouseReleased(mx, my, b); StorageConfigSaver.requestSave(config); return r;
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4455AA55);
                label(m, "§eChunk build budget / frame", x + 10, y + 5);
                slider.setX(x + 120); slider.setY(y + 1); GuiCompat.renderWidget(slider, m, mx, my, d);
            }
        }

        private class ChunkDistancePriorityEntry extends BaseEntry {
            private final ButtonWidget btn;
            ChunkDistancePriorityEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.chunkDistancePriority,
                        v -> { c.chunkDistancePriority = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.chunkDistancePriority = d.chunkDistancePriority);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4455AA55);
                label(m, "§eTávolság prioritás (közeli chunk előbb)", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class ChunkOcclusionEntry extends BaseEntry {
            private final ButtonWidget btn;
            ChunkOcclusionEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.chunkOcclusionCulling,
                        v -> { c.chunkOcclusionCulling = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.chunkOcclusionCulling = d.chunkOcclusionCulling);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4455AA55);
                label(m, "§eOcclusion culling (teljesen takart chunkok)", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class ChunkLodEntry extends BaseEntry {
            private final ButtonWidget btn;
            ChunkLodEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.chunkLodEnabled,
                        v -> { c.chunkLodEnabled = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.chunkLodEnabled = d.chunkLodEnabled);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4455AA55);
                label(m, "§eLOD: távoli chunk rebuild ritkítás", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class ChunkFadeEntry extends BaseEntry {
            private final ButtonWidget btn;
            ChunkFadeEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.chunkFadeInEnabled,
                        v -> { c.chunkFadeInEnabled = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.chunkFadeInEnabled = d.chunkFadeInEnabled);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4460C0FF);
                label(m, "§bChunk fade-in", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class ChunkFadeDurationEntry extends BaseEntry {
            private final ChunkFadeSlider slider;
            ChunkFadeDurationEntry(StorageConfig c) {
                slider = new ChunkFadeSlider(0, 0, 220, 18, c);
                children.add(slider); selectables.add(slider);
                reset(d -> c.chunkFadeInDurationMs = d.chunkFadeInDurationMs);
            }
            @Override public boolean mouseClicked(double mx, double my, int b) { return slider.mouseClicked(mx, my, b); }
            @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { return slider.mouseDragged(mx, my, b, dx, dy); }
            @Override public boolean mouseReleased(double mx, double my, int b) {
                boolean r = slider.mouseReleased(mx, my, b); StorageConfigSaver.requestSave(config); return r;
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4460C0FF);
                label(m, "§bFade időtartam", x + 10, y + 5);
                slider.setX(x + 120); slider.setY(y + 1); GuiCompat.renderWidget(slider, m, mx, my, d);
            }
        }

        private class ChunkFadeSkipToggleEntry extends BaseEntry {
            private final ButtonWidget btn;
            ChunkFadeSkipToggleEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.chunkFadeInUseSkip,
                        v -> { c.chunkFadeInUseSkip = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.chunkFadeInUseSkip = d.chunkFadeInUseSkip);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4460C0FF);
                label(m, "§bKezdeti fade kihagyása", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class ChunkFadeSkipEntry extends BaseEntry {
            private final ChunkFadeSkipSlider slider;
            ChunkFadeSkipEntry(StorageConfig c) {
                slider = new ChunkFadeSkipSlider(0, 0, 220, 18, c);
                children.add(slider); selectables.add(slider);
                reset(d -> c.chunkFadeInSkipMs = d.chunkFadeInSkipMs);
            }
            @Override public boolean mouseClicked(double mx, double my, int b) { return slider.mouseClicked(mx, my, b); }
            @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { return slider.mouseDragged(mx, my, b, dx, dy); }
            @Override public boolean mouseReleased(double mx, double my, int b) {
                boolean r = slider.mouseReleased(mx, my, b); StorageConfigSaver.requestSave(config); return r;
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4460C0FF);
                label(m, "§bKihagyás hossza", x + 10, y + 5);
                slider.setX(x + 120); slider.setY(y + 1); GuiCompat.renderWidget(slider, m, mx, my, d);
            }
        }

        private class HideBlockBreakingParticlesEntry extends BaseEntry {
            private final ButtonWidget btn;
            HideBlockBreakingParticlesEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.hideBlockBreakingParticles,
                        v -> { c.hideBlockBreakingParticles = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.hideBlockBreakingParticles = d.hideBlockBreakingParticles);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA5500);
                label(m, "§6Block Break részecskék", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class HideAllParticlesEntry extends BaseEntry {
            private final ButtonWidget btn;
            HideAllParticlesEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.hideAllParticles,
                        v -> { c.hideAllParticles = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.hideAllParticles = d.hideAllParticles);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x55CC0000);
                label(m, "§c§lMINDEN PARTICLE KIKAPCSOLÁSA", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class FireOverlayEntry extends BaseEntry {
            private final ButtonWidget toggle, cfgBtn;
            FireOverlayEntry(StorageConfig c) {
                toggle = track(toggleButton(36,
                        () -> c.hideFireOverlay, v -> { c.hideFireOverlay = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                cfgBtn = track(ButtonWidget.builder(Text.literal(Translation.tr("§eBeállítás")), b -> {
                    if (StorageConfigScreen.this.client != null)
                        StorageConfigScreen.this.client.setScreen(
                                new FireOverlayConfigScreen(c, StorageConfigScreen.this));
                }).dimensions(0, 0, 80, 18).build());
                reset(d -> {
                    c.hideFireOverlay = d.hideFireOverlay;
                    c.fireOverlayHeight = d.fireOverlayHeight;
                });
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44CC5500);
                label(m, "§cTűz Overlay", x + 10, y + 5);
                toggle.setX(x + 120); toggle.setY(y + 1); GuiCompat.renderWidget(toggle, m, mx, my, d);
                cfgBtn.setX(x + 162); cfgBtn.setY(y + 1); GuiCompat.renderWidget(cfgBtn, m, mx, my, d);
            }
        }

        private class MotionBlurEntry extends BaseEntry {
            private final ButtonWidget toggle;
            MotionBlurEntry(StorageConfig c) {
                toggle = track(toggleButton(50,
                        () -> c.motionBlurEnabled,
                        v -> {
                            c.motionBlurEnabled = v;
                            StorageConfigSaver.requestSave(c);
                            me.Gabix.motionblur.MotionBlurMod.setEnabled(v);
                        },
                        "§aBE", "§cKI"));
                reset(d -> {
                    c.motionBlurEnabled = d.motionBlurEnabled;
                    me.Gabix.motionblur.MotionBlurMod.setEnabled(c.motionBlurEnabled);
                });
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44704090);
                label(m, "§5Motion Blur", x + 10, y + 5);
                label(m, "§7(K)", x + w - 92, y + 5, 0xAAAAAA);
                toggle.setX(x + w - 60); toggle.setY(y + 1); GuiCompat.renderWidget(toggle, m, mx, my, d);
            }
        }

        private class MotionBlurStrengthEntry extends BaseEntry {
            private final MotionBlurStrengthSlider slider;
            MotionBlurStrengthEntry(StorageConfig c) {
                slider = new MotionBlurStrengthSlider(0, 0, 140, 18, c);
                children.add(slider); selectables.add(slider);
                reset(d -> c.motionBlurStrength = d.motionBlurStrength);
            }
            @Override public boolean mouseClicked(double mx, double my, int b) { return slider.mouseClicked(mx, my, b); }
            @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { return slider.mouseDragged(mx, my, b, dx, dy); }
            @Override public boolean mouseReleased(double mx, double my, int b) {
                boolean r = slider.mouseReleased(mx, my, b); StorageConfigSaver.requestSave(config); return r;
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44704090);
                label(m, "§5Erősség", x + 10, y + 5);
                slider.setX(x + w - 148); slider.setY(y + 1); GuiCompat.renderWidget(slider, m, mx, my, d);
            }
        }

        private class MotionBlurSamplesEntry extends BaseEntry {
            private final MotionBlurSamplesSlider slider;
            MotionBlurSamplesEntry(StorageConfig c) {
                slider = new MotionBlurSamplesSlider(0, 0, 140, 18, c);
                children.add(slider); selectables.add(slider);
                reset(d -> c.motionBlurSamples = d.motionBlurSamples);
            }
            @Override public boolean mouseClicked(double mx, double my, int b) { return slider.mouseClicked(mx, my, b); }
            @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { return slider.mouseDragged(mx, my, b, dx, dy); }
            @Override public boolean mouseReleased(double mx, double my, int b) {
                boolean r = slider.mouseReleased(mx, my, b); StorageConfigSaver.requestSave(config); return r;
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44704090);
                label(m, "§5Minták száma", x + 10, y + 5);
                slider.setX(x + w - 148); slider.setY(y + 1); GuiCompat.renderWidget(slider, m, mx, my, d);
            }
        }

        private class HidePuaTitleSubtitleEntry extends BaseEntry {
            private final ButtonWidget btn;
            HidePuaTitleSubtitleEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> (c.hidePuaInTitle || c.hidePuaInSubtitle),
                        v -> { 
                            if (v) { c.hidePuaInTitle = true; c.hidePuaInSubtitle = true; }
                            else { c.hidePuaInTitle = false; c.hidePuaInSubtitle = false; }
                            StorageConfigSaver.requestSave(c); 
                        }, 
                        "§aBE", "§cKI"));
                reset(d -> { c.hidePuaInTitle = d.hidePuaInTitle; c.hidePuaInSubtitle = d.hidePuaInSubtitle; });
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA88AA);
                label(m, "§dSzerver HUD effektek (PUA) elrejtése a title-ből és subtitle-ből", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class McSettingsApplyEntry extends BaseEntry {
            private final ButtonWidget applyBtn;
            McSettingsApplyEntry(StorageConfig c) {
                applyBtn = track(ButtonWidget.builder(
                        Text.literal(Translation.tr("§aAlkalmazás")),
                        b -> StorageConfigScreen.this.applyMcSettings()
                ).dimensions(0, 0, 130, 18).build());
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44404040);
                label(m, "§eMC Beállítások Alkalmazása", x + 10, y + 5);
                applyBtn.setX(x + w - 140); applyBtn.setY(y + 1); GuiCompat.renderWidget(applyBtn, m, mx, my, d);
            }
        }

        private class HideBlockTexturesEntry extends BaseEntry {
            private final ButtonWidget btn;
            HideBlockTexturesEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.hideBlockTextures,
                        v -> { c.hideBlockTextures = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(d -> c.hideBlockTextures = d.hideBlockTextures);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x55FF00FF);
                label(m, "§d§lBLOKK TEXTÚRÁK ELREJTÉSE", x + 10, y + 5);
                btn.setX(x + w - 60); btn.setY(y + 1); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class DebugInfoEntry extends BaseEntry {
            DebugInfoEntry(StorageConfig c) {}
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x22808080);
                var cfg = StorageConfigScreen.this.config;
                String info = "§7Items: §f" + (cfg.normalItems == null ? 0 : cfg.normalItems.size())
                        + "  §7Leveled: §f" + (cfg.leveledItems == null ? 0 : cfg.leveledItems.size())
                        + "  §7MaxFPS: §f" + cfg.maxFps;
                label(m, info, x + 10, y + 5);
            }
        }

        class NormalItemEntry extends BaseEntry {
            final StorageConfig.ItemPreset preset;
            NormalItemEntry(StorageConfig.ItemPreset p) { this.preset = p; }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, hov ? 0x44FFFFFF : 0x22FFFFFF);
                label(m, "§f" + preset.name + " §7(CMD: " + preset.customModelData + ")", x + 10, y + 6, 0xE0E0E0);
                String info = "§7B: §e" + (preset.leftCD / 20.0f) + "s §7| J: §d" + (preset.rightCD / 20.0f) + "s";
                int iw = StorageConfigScreen.this.textRenderer.getWidth(info);
                label(m, info, x + w - iw - 8, y + 6);
            }
        }

        class LeveledItemHeaderEntry extends BaseEntry {
            final StorageConfig.LeveledItemPreset preset;
            private final ButtonWidget toggleBtn;
            private boolean expanded = false;
            LeveledItemHeaderEntry(StorageConfig.LeveledItemPreset p, ItemPresetListWidget parent) {
                this.preset = p;
                toggleBtn = track(ButtonWidget.builder(Text.literal("►"), b -> {
                    expanded = !expanded;
                    b.setMessage(Text.literal(expanded ? "▼" : "►"));
                    parent.toggleLevels(this, preset);
                }).dimensions(0, 0, 22, 18).build());
            }
            boolean isExpanded() { return expanded; }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA00AA);
                toggleBtn.setX(x + 4); toggleBtn.setY(y + 1); GuiCompat.renderWidget(toggleBtn, m, mx, my, d);
                label(m, "§6" + preset.name + " §7(CMD: " + preset.customModelData + ") §d[Fejleszthető]",
                        x + 32, y + 5);
            }
        }

        class LevelSubEntry extends BaseEntry {
            final StorageConfig.ItemLevel level;
            LevelSubEntry(StorageConfig.ItemLevel l) { this.level = l; }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                GuiCompat.fill(m, x + 15, y, x + w, y + h - 2, hov ? 0x44000000 : 0x22000000);
                GuiCompat.fill(m, x + 8, y, x + 9, y + h, 0x44FFFFFF);
                GuiCompat.fill(m, x + 8, y + (h / 2), x + 14, y + (h / 2) + 1, 0x44FFFFFF);
                label(m, "§b• " + level.levelNameIndicator, x + 20, y + 6, 0xE0E0E0);
                String stats = "§7B: §e" + (level.leftCD / 20.0f) + "s (" + level.leftMana + "m)"
                        + " §7| J: §d" + (level.rightCD / 20.0f) + "s (" + level.rightMana + "m)";
                int sw = StorageConfigScreen.this.textRenderer.getWidth(stats);
                label(m, stats, x + w - sw - 8, y + 6, 0xCCCCCC);
            }
        }
    }

    private static class MotionBlurStrengthSlider extends SliderWidget {
        private final StorageConfig config;
        MotionBlurStrengthSlider(int x, int y, int w, int h, StorageConfig c) {
            super(x, y, w, h, Text.empty(), (Math.max(0.0f, Math.min(0.9f, c.motionBlurStrength))) / 0.9);
            this.config = c;
            this.updateMessage();
        }
        @Override protected void updateMessage() {
            float v = (float) (this.value * 0.9);
            this.setMessage(Text.literal("§e" + String.format(java.util.Locale.ROOT, "%.2f", v)
                    + " §7(" + strengthLabel(v) + ")"));
        }
        @Override protected void applyValue() {
            float v = (float) Math.max(0.0, Math.min(0.9, this.value * 0.9));
            config.motionBlurStrength = v;
        }
    }

    /** A csúszka mellé írt rövid besorolás, hogy lásd, merre erősödik. */
    private static String strengthLabel(float v) {
        if (v < 0.15f) return "alig látszik";
        if (v < 0.35f) return "gyenge";
        if (v < 0.55f) return "közepes";
        if (v < 0.75f) return "erős";
        return "nagyon erős";
    }

    private static class MotionBlurSamplesSlider extends SliderWidget {
        private final StorageConfig config;
        MotionBlurSamplesSlider(int x, int y, int w, int h, StorageConfig c) {
            super(x, y, w, h, Text.empty(), (Math.max(4, Math.min(32, c.motionBlurSamples)) - 4) / 28.0);
            this.config = c;
            this.updateMessage();
        }
        @Override protected void updateMessage() {
            int v = 4 + (int) Math.round(this.value * 28);
            this.setMessage(Text.literal("§e" + v + " §7(" + samplesLabel(v) + ")"));
        }
        @Override protected void applyValue() {
            config.motionBlurSamples = Math.max(4, Math.min(32, 4 + (int) Math.round(this.value * 28)));
        }
    }

    /** A mintaszám besorolása: kevés = gyorsabb, de szaggatottabb. */
    private static String samplesLabel(int v) {
        if (v <= 6) return "gyors, szaggatott";
        if (v <= 12) return "kiegyensúlyozott";
        if (v <= 20) return "sima";
        return "nagyon sima, lassabb";
    }

    /** Recording resolution preset: 480p, 720p, 1080p, native, plus the resulting pixels. */
    private static class RecordingQualitySlider extends SliderWidget {
        private final StorageConfig config;
        RecordingQualitySlider(int x, int y, int w, int h, StorageConfig c) {
            super(x, y, w, h, Text.empty(), Math.max(0, Math.min(3, c.recordingQuality)) / 3.0);
            this.config = c;
            this.updateMessage();
        }
        @Override protected void updateMessage() {
            int idx = (int) Math.round(this.value * 3);
            String size = "";
            try {
                var client = net.minecraft.client.MinecraftClient.getInstance();
                if (client != null && client.getWindow() != null) {
                    size = " §7" + me.Gabix.recording.ScreenRecorder.describeTarget(idx,
                            client.getWindow().getFramebufferWidth(), client.getWindow().getFramebufferHeight());
                }
            } catch (Throwable ignored) {
            }
            this.setMessage(Text.literal("§e" + me.Gabix.recording.ScreenRecorder.qualityName(idx) + size));
        }
        @Override protected void applyValue() {
            config.recordingQuality = Math.max(0, Math.min(3, (int) Math.round(this.value * 3)));
        }
    }

    private static class RecordingFpsSlider extends SliderWidget {
        private final StorageConfig config;
        RecordingFpsSlider(int x, int y, int w, int h, StorageConfig c) {
            super(x, y, w, h, Text.empty(), (Math.max(10, Math.min(120, c.recordingFps)) - 10) / 110.0);
            this.config = c;
            this.updateMessage();
        }
        @Override protected void updateMessage() {
            int fps = 10 + (int) Math.round(this.value * 110);
            this.setMessage(Text.literal("§e" + fps + " §7fps"));
        }
        @Override protected void applyValue() {
            config.recordingFps = Math.max(10, Math.min(120, 10 + (int) Math.round(this.value * 110)));
        }
    }

    private static class RecordingJpegSlider extends SliderWidget {
        private final StorageConfig config;
        RecordingJpegSlider(int x, int y, int w, int h, StorageConfig c) {
            super(x, y, w, h, Text.empty(), (Math.max(30, Math.min(100, c.recordingJpegQuality)) - 30) / 70.0);
            this.config = c;
            this.updateMessage();
        }
        @Override protected void updateMessage() {
            int q = 30 + (int) Math.round(this.value * 70);
            this.setMessage(Text.literal("§e" + q + "%"));
        }
        @Override protected void applyValue() {
            config.recordingJpegQuality = Math.max(30, Math.min(100, 30 + (int) Math.round(this.value * 70)));
        }
    }

    private static class RenderScaleSlider extends SliderWidget {
        private final StorageConfig config;
        RenderScaleSlider(int x, int y, int w, int h, StorageConfig c) {
            super(x, y, w, h, Text.empty(), (c.inactiveResolutionScale - 10) / 90.0);
            this.config = c;
            this.updateMessage();
        }
        @Override protected void updateMessage() {
            int v = 10 + (int) Math.round(this.value * 90);
            this.setMessage(Text.literal("§e" + String.format(java.util.Locale.ROOT, "%.1fx", v / 100.0f)));
        }
        @Override protected void applyValue() {
            int value = Math.max(10, Math.min(100, 10 + (int) Math.round(this.value * 90)));
            config.inactiveResolutionScale = value;
        }
    }

    private static class ChunkBudgetSlider extends SliderWidget {
        private final StorageConfig config;
        ChunkBudgetSlider(int x, int y, int w, int h, StorageConfig c) {
            super(x, y, w, h, Text.empty(), (Math.max(1, Math.min(8, c.chunkBuildBudget)) - 1) / 7.0);
            this.config = c;
            this.updateMessage();
        }
        @Override protected void updateMessage() {
            int value = 1 + (int) Math.round(this.value * 7);
            this.setMessage(Text.literal("§e" + value + " chunk/frame"));
        }
        @Override protected void applyValue() {
            config.chunkBuildBudget = Math.max(1, Math.min(8, 1 + (int) Math.round(this.value * 7)));
        }
    }

    private static class ChunkFadeSlider extends SliderWidget {
        private final StorageConfig config;
        ChunkFadeSlider(int x, int y, int w, int h, StorageConfig c) {
            super(x, y, w, h, Text.empty(), (Math.max(50, Math.min(1000, c.chunkFadeInDurationMs)) - 50) / 950.0);
            this.config = c;
            this.updateMessage();
        }
        @Override protected void updateMessage() {
            int value = 50 + (int) Math.round(this.value * 950);
            this.setMessage(Text.literal("§e" + value + " ms"));
        }
        @Override protected void applyValue() {
            config.chunkFadeInDurationMs = Math.max(50, Math.min(1000, 50 + (int) Math.round(this.value * 950)));
        }
    }

    private static class ChunkFadeSkipSlider extends SliderWidget {
        private final StorageConfig config;
        ChunkFadeSkipSlider(int x, int y, int w, int h, StorageConfig c) {
            super(x, y, w, h, Text.empty(), Math.max(0, Math.min(500, c.chunkFadeInSkipMs)) / 500.0);
            this.config = c;
            this.updateMessage();
        }
        @Override protected void updateMessage() {
            int value = (int) Math.round(this.value * 500);
            this.setMessage(Text.literal("§e" + value + " ms"));
        }
        @Override protected void applyValue() {
            config.chunkFadeInSkipMs = Math.max(0, Math.min(500, (int) Math.round(this.value * 500)));
        }
    }
}
