package me.Gabix.hud;

import me.Gabix.core.DeveloperAddonBridge;
import me.Gabix.core.GuiCompat;
import me.Gabix.core.StorageConfig;
import me.Gabix.core.StorageConfigSaver;
import me.Gabix.core.Translation;
import me.Gabix.optimizer.OptimizerConfigScreen;
import me.Gabix.ui.ConfigScreenBase;
import me.Gabix.ui.ThemeScreen;
import me.Gabix.ui.UiAnim;
import me.Gabix.ui.UiButton;
import me.Gabix.ui.UiCard;
import me.Gabix.ui.UiDraw;
import me.Gabix.ui.UiFont;
import me.Gabix.ui.UiRow;
import me.Gabix.ui.UiTheme;
import me.Gabix.ui.UiToggle;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?}
//? if <1.20 {
import net.minecraft.client.gui.DrawableHelper;
//?}
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.ElementListWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.util.InputUtil;
import net.minecraft.SharedConstants;
import net.minecraft.util.Identifier;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.resource.Resource;
import net.minecraft.client.texture.MissingSprite;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * The HUD settings window, opened with Right Shift.
 *
 * <p>The screen is one rounded window with three zones: a navigation rail on
 * the left, a header and a search field on top of the content, and the list of
 * settings between them. Every rectangle is derived from the window, so the
 * rail gives way first on a narrow screen and the rows keep their width.</p>
 *
 * <p>Rows share a single grid through {@link RowEntry}: title on the left,
 * optional explanation under it, controls right-aligned in one column. A row
 * class only declares its texts and its controls, which is what keeps twenty
 * different settings looking like one list instead of twenty hand-placed
 * widgets.</p>
 */
public class StorageConfigScreen extends ConfigScreenBase {

    private static final String[] BOSS_CHOICES = {
            "Ki", "Jégsárkány", "Trex", "Endermágus", "Warden", "RadioPók", "Kraken", "Nyálkakirály"};

    /** Secret code that unlocks the optional Developer addon. */
    private static final String DEV_CODE = "gabixvagyok";
    private static final int BUFFER_LIMIT = 32;

    // ---- layout metrics -------------------------------------------------
    /** Height of the search well; the field inside only draws text. */
    private static final int SEARCH_H = 22;
    /** Inner padding of a row: where the title starts and the controls end. */
    private static final int ROW_PAD = 13;
    /** Height of the fade that hides a card cut by the list's top or bottom. */
    private static final int EDGE_H = 14;

    /** Cached label nodes for the wordmark, so the hero allocates nothing. */
    private static final Text TXT_MVP = Text.literal("MVP ");
    private static final Text TXT_HUD = Text.literal("HUD");

    /** Navigation glyph shapes, see {@code drawGlyph}. */
    private static final int GLYPH_LIST = 0;
    private static final int GLYPH_SLIDERS = 1;
    private static final int GLYPH_PALETTE = 2;
    private static final int GLYPH_BOLT = 3;
    private static final int GLYPH_METER = 4;
    private static final int GLYPH_DIAMOND = 5;
    private static final int GLYPH_RECORD = 6;

    // ---- section tints --------------------------------------------------
    private static final int TINT_BOSS = 0xFFFF8A8A;
    private static final int TINT_DISPLAY = 0xFF6CC4FF;
    private static final int TINT_LIGHT = 0xFFE8C86A;
    private static final int TINT_SLOTS = 0xFF7BE08A;
    private static final int TINT_ITEM = 0xFF8CE0B0;
    private static final int TINT_LEVELED = 0xFF9BB8FF;

    private enum Category {
        GENERAL("Általános", 0xFF6CC4FF, "Boss, kijelzés, HUD slotok", GLYPH_SLIDERS),
        PERFORMANCE("Teljesítmény", 0xFFFF9040, "FPS, chunk, culling", GLYPH_METER),
        VISUAL("Vizuális", 0xFFD060FF, "Részecskék, világ, motion blur", GLYPH_DIAMOND),
        RECORDING("Felvétel", 0xFFFF5050, "Képernyőfelvétel", GLYPH_RECORD),
        ITEMS("Tárgy presetek", 0xFF8CE0B0, "Normál és fejleszthető item presetek", GLYPH_LIST);

        final String name;
        final String description;
        final int accent;
        final int glyph;

        Category(String name, int accent, String description, int glyph) {
            this.name = name;
            this.accent = accent;
            this.description = description;
            this.glyph = glyph;
        }
    }

    private Category currentCategory = Category.GENERAL;
    /** Section card opened into its own settings view; null on the overview. */
    private StorageConfig.Section openSection;
    private ItemPresetListWidget listWidget;
    /** Embedded optimizer pages: the screen and its list widget, null on HUD pages. */
    private OptimizerConfigScreen optimizerScreen;
    private ElementListWidget<?> optimizerList;
    private TextFieldWidget searchField;
    /** Kept across category switches so the filter is not lost. */
    private String query = "";
    /** True once the opening fade has started, so a re-init does not replay it. */
    private boolean opened;
    /** Recent unhandled key presses, matched against the secret code. */
    private final StringBuilder secretBuffer = new StringBuilder();

    // ---- cached text and hero metrics, see layoutCache() ----------------
    private String metaLine = "";
    private String heroDesc = "";
    private String versionText;
    private String supportedLine = "";
    private Text metaText = Text.literal("");
    private Text heroDescText = Text.literal("");
    private Text pillText = Text.literal("");
    private Text supportedText = Text.literal("");
    private int mvpWidth;
    private int pillLeft;
    private int pillWidth;
    private boolean showPill;

    // ---- header emblem textures, see emblemTexture() --------------------
    /** Pre-filtered emblem textures, one per device-pixel size (scales 1-8). */
    private static final int[] EMBLEM_SIZES = {
            24, 30, 48, 60, 72, 90, 96, 120, 144, 150, 168, 180, 192, 210, 240};
    /** Device-pixel size and id of the currently selected emblem texture. */
    private int emblemTexSize = -1;
    private Identifier emblemTextureId;

    public StorageConfigScreen(StorageConfig config) {
        this(config, null);
    }

    /**
     * @param parent the screen to return to when closed, so the menu can also be
     *               opened from the title screen or the pause menu
     */
    public StorageConfigScreen(StorageConfig config, Screen parent) {
        super(Text.literal("MVP HUD beállítások"), config, parent);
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
            list.add(c);
        }
        return list;
    }

    /** The three pages whose rows come from the optimizer's embedded list. */
    private static boolean isOptimizerCategory(Category c) {
        return c == Category.PERFORMANCE || c == Category.VISUAL || c == Category.RECORDING;
    }

    // ------------------------------------------------------------------
    // Layout
    // ------------------------------------------------------------------

    // Geometry is public so the embedded optimizer screen can read the host's
    // window once its own pages live in this window.
    // Accessors used by an embedded optimizer screen, since Screen's fields are
    // protected and the two screens are siblings rather than one hierarchy.
    public int hostWidth() { return width; }
    public int hostHeight() { return height; }
    public MinecraftClient hostClient() { return client; }
    public net.minecraft.client.font.TextRenderer hostFont() { return textRenderer; }

    public int windowW() { return Math.max(340, Math.min(920, width - 16)); }
    public int windowH() { return Math.max(210, height - 16); }
    public int windowX() { return (width - windowW()) / 2; }
    public int windowY() { return Math.max(4, (height - windowH()) / 2); }

    /**
     * True on a small window, where the chrome has to give way to the rows.
     *
     * <p>GUI scale 4 on a 1080p screen leaves about 480x250 logical pixels,
     * which is the size this menu is most often opened at. In that case the
     * hero loses its description line and the strip shrinks, so the list keeps
     * five visible cards instead of three.</p>
     */
    public boolean tight() { return windowH() < 330; }

    public int contentX() { return windowX() + ROW_INSET + 10; }
    public int contentW() { return windowW() - ROW_INSET - 20; }

    /** The banner card that carries the brand, the version and the status. */
    public int heroY() { return windowY(); }
    public int heroH() { return tight() ? 46 : 58; }
    /** Vertical centre of the hero, used to seat the emblem and the texts. */
    public int heroMid() { return heroY() + heroH() / 2; }

    public int stripY() { return heroY() + heroH() + 6; }
    public int chipY() { return stripY(); }
    public int chipH() { return tight() ? 20 : 24; }
    /** First card slot, below the chip strip. */
    public int listTop() { return chipY() + chipH() + 10; }

    /**
     * Search well, docked to the right end of the chip strip.
     *
     * <p>The hero belongs to the brand, so the search sits on the navigation
     * line instead: the chips take what they need from the left, the well the
     * last few pixels on the right, and neither can overlap the other.</p>
     */
    public int searchW() { return Math.max(128, Math.min(180, contentW() / 3)); }
    public int searchX() { return contentX() + contentW() - searchW(); }
    public int searchY() { return chipY() + (chipH() - 20) / 2; }
    public int searchH() { return 20; }
    /** Left edge of the clear chip inside the search well. */
    private int clearChipX() { return searchX() + searchW() - 20; }

    public int footerH() { return tight() ? 32 : 40; }
    public int footerY() { return windowY() + windowH() - footerH(); }
    public int footerButtonY() { return footerY() + (footerH() - 22) / 2; }

    /** Footer action widths, shared by the buttons and the meta fit. */
    private int footerCloseW() { return Math.min(92, Math.max(56, contentW() / 6)); }
    private int footerResetW() { return Math.min(112, Math.max(72, contentW() / 5)); }
    private int footerMoveW() { return Math.min(128, Math.max(80, contentW() / 5)); }
    public int listBottom() { return Math.max(listTop() + 30, footerY() - 8); }

    private int rowH() { return tight() ? Math.min(31, UiTheme.rowHeight()) : UiTheme.rowHeight(); }

    /**
     * Chips in the strip: every visible category, then the optimizer jump and
     * the appearance entry. The last two are links rather than pages, so they
     * never take the active style.
     */
    /**
     * The strip's geometry, computed once per open instead of per chip.
     *
     * <p>Every query used to walk the strip: {@code chipX(i)} summed the widths
     * of the chips before it, {@code chipWidth(i)} measured a translated string,
     * and each painted chip called {@code chipIcons()}, which measured every
     * label again. That was a few hundred text measurements plus a list
     * allocation per frame for a row that only changes when the screen opens or
     * a page is unlocked. The numbers now live in arrays built by
     * {@link #layoutStrip()}.</p>
     */
    private int[] chipXs = new int[0];
    private int[] chipWs = new int[0];
    private String[] chipLabels = new String[0];
    private String[] chipTexts = new String[0];
    private String[] chipKeys = new String[0];
    private Text[] chipNodes = new Text[0];
    private Category[] chipCats = new Category[0];
    private boolean chipIcons;

    private int chipCount() {
        if (chipCats.length == 0) layoutStrip();
        return chipCats.length;
    }

    /** Cached label of a chip, before fitting. */
    private String chipLabel(int index) {
        if (chipLabels.length == 0) layoutStrip();
        return index >= 0 && index < chipLabels.length ? chipLabels[index] : "";
    }

    private void layoutStrip() {
        List<Category> visible = visibleCategories();
        // Only the appearance link remains: the optimizer pages are chips of
        // this window now, not a jump to a separate screen.
        int links = 1;
        int n = visible.size() + links;
        chipCats = new Category[n];
        chipLabels = new String[n];
        chipTexts = new String[n];
        chipKeys = new String[n];
        chipNodes = new Text[n];
        chipXs = new int[n];
        chipWs = new int[n];

        // A page keeps its category, so the accent and glyph come from one
        // lookup; the two links are filled in with the palette and bolt glyph
        // by the painter.
        for (int i = 0; i < visible.size(); i++) {
            chipCats[i] = visible.get(i);
            chipLabels[i] = Translation.tr(visible.get(i).name);
        }
        for (int i = visible.size(); i < n; i++) {
            chipLabels[i] = Translation.tr("Megjelenés");
        }

        int available = Math.max(60, searchX() - 8 - contentX());
        int per = Math.max(52, (available - (n - 1) * CHIP_GAP) / Math.max(1, n));
        chipIcons = false;
        for (int i = 0; i < n; i++) {
            if (UiFont.width(textRenderer, chipLabels[i]) > per - 36) {
                chipIcons = true;
                break;
            }
        }
        int x = contentX();
        for (int i = 0; i < n; i++) {
            int w = chipIcons ? chipH() + 20
                    : Math.min(UiFont.width(textRenderer, chipLabels[i]) + 40, per);
            chipXs[i] = x;
            chipWs[i] = w;
            chipTexts[i] = chipIcons ? "" : fit(chipLabels[i], w - 36);
            chipKeys[i] = "chip:" + i;
            chipNodes[i] = Text.literal(chipTexts[i]);
            x += w + CHIP_GAP;
        }
    }

    /** Index of the theme chip, which is always the last one. */
    private int chipThemeIndex() { return chipCount() - 1; }

    /** Width of one chip, from the cached strip. */
    private int chipWidth(int index) {
        if (chipWs.length == 0) layoutStrip();
        return index >= 0 && index < chipWs.length ? chipWs[index] : 0;
    }

    private int chipX(int index) {
        if (chipXs.length == 0) layoutStrip();
        return index >= 0 && index < chipXs.length ? chipXs[index] : contentX();
    }

    @Override
    protected void init() {
        if (!opened) {
            opened = true;
            UiAnim.beginOpen();
        }

        // Returning from the theme screen or the position editor calls init on
        // this instance again, so the old widgets have to go first.
        this.clearChildren();

        List<Category> visible = visibleCategories();
        if (!visible.contains(currentCategory)) currentCategory = Category.GENERAL;

        listWidget = null;
        optimizerScreen = null;
        optimizerList = null;
        if (isOptimizerCategory(currentCategory)) {
            // The optimizer pages share this window: its own list widget is
            // embedded and reads its geometry from this screen.
            optimizerScreen = new OptimizerConfigScreen(config, this);
            optimizerList = optimizerScreen.embed(this, currentCategory.name());
            addDrawableChild(optimizerList);
        } else {
            listWidget = new ItemPresetListWidget(config, currentCategory);
            addDrawableChild(listWidget);
        }

        // The well behind the field is drawn by drawWindow, so the widget only
        // contributes the text and the caret. It is inset past the magnifier,
        // and stops short of the clear chip on the right.
        searchField = new TextFieldWidget(textRenderer, searchX() + 23, searchY() + (searchH() - 10) / 2 + 1,
                Math.max(60, searchW() - 46), 10, UiFont.literal(Translation.tr("Keresés")));
        searchField.setDrawsBackground(false);
        searchField.setEditableColor(UiTheme.textPrimary());
        searchField.setUneditableColor(UiTheme.textMuted());
        // The field is a vanilla widget, so its strings are unstyled and would
        // fall back to the bitmap font. Style both the placeholder and the
        // editable text with the selected UI face to keep it crisp at every
        // GUI scale. The provider receives the visible substring only.
        searchField.setPlaceholder(UiFont.literal(Translation.tr("Keresés")));
        searchField.setRenderTextProvider((value, selection) -> UiFont.literal(value).asOrderedText());
        searchField.setMaxLength(48);
        searchField.setChangedListener(text -> {
            query = text == null ? "" : text;
            applyQuery(query);
        });
        addDrawableChild(searchField);
        if (!query.isEmpty()) {
            searchField.setText(query);
            applyQuery(query);
        }

        // Footer: the meta line sits on the left, the two actions on the
        // right. The primary action keeps the accent fill so the eye lands on
        // it, and both shrink with the content width.
        int bottomY = footerButtonY();
        int gap = 8;
        int cw = contentW();
        int closeW = footerCloseW();
        int resetW = footerResetW();
        int moveW = footerMoveW();
        int closeX = contentX() + cw - closeW;
        int resetX = closeX - gap - resetW;
        int moveX = resetX - gap - moveW;

        // The two HUD actions belong to the HUD pages; an embedded optimizer
        // page only keeps the close button.
        if (listWidget != null) {
            addDrawableChild(UiButton.of(moveX, bottomY, moveW, 22,
                            Translation.tr("HUD elemek"),
                            () -> { if (client != null) client.setScreen(new HudPositionEditorScreen(config, this)); })
                    .primary(false));

            addDrawableChild(UiButton.of(resetX, bottomY, resetW, 22,
                            Translation.tr("Alaphelyzet"),
                            () -> { resetAll(); applyQuery(query); })
                    .primary(false));
        }

        addDrawableChild(UiButton.of(closeX, bottomY, closeW, 22,
                        Translation.tr("Bezárás"),
                        () -> { StorageConfigSaver.saveNow(config); close(); })
                .primary(true));

        // Both caches depend on the final window size, and the list has been
        // built above, so this is the one place they are computed.
        layoutStrip();
        layoutCache();
    }

    /**
     * Static strings and positions, measured once.
     *
     * <p>The hero used to rebuild its footer line, its description and the
     * version pill with a handful of {@code getWidth} calls on every frame,
     * including a {@code substring} of the meta line. None of that changes
     * unless the window is resized, which re-runs {@code init} anyway.</p>
     */
    private void layoutCache() {
        int reserve = (isOptimizerCategory(currentCategory)
                ? footerCloseW() : footerCloseW() + footerResetW() + footerMoveW()) + 16;
        String meta = "MVP HUD  " + versionText() + "   " + Translation.tr("támogatott")
                + " " + SUPPORTED_VERSIONS;
        // On a short window the three actions leave little room, so the meta
        // drops the build note and keeps the name and the running version.
        if (tight()) meta = "MVP HUD  " + versionText();
        metaLine = fit(meta, contentW() - 8 - reserve);

        int rightLimit = contentX() + contentW() - 12;
        int emblem = tight() ? 24 : 30;
        int textX = contentX() + 10 + emblem + 9;
        heroDesc = fit(Translation.tr("Kijelzés, HUD slotok és világítás egy helyen."),
                rightLimit - textX - 8);

        int pillW = UiFont.width(textRenderer, versionText()) + 16;
        int pillX = textX + UiFont.width(textRenderer, "MVP ") + UiFont.width(textRenderer, "HUD") + 8;
        showPill = pillX + pillW < rightLimit - 60;
        pillLeft = pillX;
        pillWidth = pillW;
        supportedLine = showPill ? fit(SUPPORTED_VERSIONS, rightLimit - (pillX + pillW + 8) - 8) : "";
        metaText = Text.literal(metaLine);
        heroDescText = Text.literal(heroDesc);
        pillText = Text.literal(versionText());
        supportedText = Text.literal(supportedLine);
        mvpWidth = UiFont.width(textRenderer, TXT_MVP);
    }

    /** Running version, cached: the pill is measured once per screen. */
    private String versionText() {
        if (versionText == null) versionText = "v" + gameVersion();
        return versionText;
    }

    /** Applies the search text to whichever list the current page uses. */
    private void applyQuery(String value) {
        if (listWidget != null) listWidget.setQuery(value);
        if (optimizerScreen != null) optimizerScreen.embedSetQuery(value);
    }

    /** Puts every resettable row back to the shipped default. */
    private void resetAll() {
        if (listWidget == null) return;
        listWidget.resetEveryRow();
        StorageConfigSaver.requestSave(config);
    }

    /**
     * Shows another page without rebuilding the screen.
     *
     * <p>{@code clearAndInit()} threw away the text field, the three footer
     * buttons and the list - losing the caret, the typed query and the scroll
     * position - and ran a full layout pass, all for a click that only changes
     * which rows exist. The list now rebuilds its own entries in place, so the
     * switch costs one entry build and nothing else.</p>
     */
    private void switchCategory(Category cat) {
        boolean same = currentCategory == cat;
        if (same) {
            if (isOptimizerCategory(cat) || openSection == null) return;
            openSection = null;
            if (listWidget != null) listWidget.setCategory();
            return;
        }
        boolean cross = isOptimizerCategory(cat) || isOptimizerCategory(currentCategory);
        currentCategory = cat;
        openSection = null;
        if (cross) {
            // The optimizer pages are embedded widgets with their own list, so
            // entering or leaving them rebuilds the screen's children.
            clearAndInit();
        } else if (listWidget != null) {
            listWidget.setCategory();
        }
    }

    /** Escape leaves an open section card before it closes the screen. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (optimizerScreen != null && optimizerScreen.embedLeaveSection()) return true;
            if (openSection != null && listWidget != null) {
                listWidget.leaveSection();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (!(getFocused() instanceof TextFieldWidget) && !Character.isISOControl(chr)) {
            secretBuffer.append(Character.toLowerCase(chr));
            if (secretBuffer.length() > BUFFER_LIMIT)
                secretBuffer.delete(0, secretBuffer.length() - BUFFER_LIMIT);

            if (secretBuffer.toString().endsWith(DEV_CODE)) {
                secretBuffer.setLength(0);
                boolean unlocked = DeveloperAddonBridge.unlock();
                if (client != null && client.player != null) {
                    String message = unlocked
                            ? "§a§l[✓] §r§a" + Translation.tr("Developer mód feloldva!")
                            : "§c" + Translation.tr("A Developer addon nincs betöltve.");
                    client.player.sendMessage(Text.literal(message), false);
                }
            }
        }
        return super.charTyped(chr, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Shift-click on a row sends the give command, and that has to be seen
        // before the row consumes the click.
        if (button == 0 && isShiftHoveringList(mouseX, mouseY)) {
            var command = buildGiveCommand(listWidget.getHoveredEntry(mouseX, mouseY));
            if (command != null) {
                client.player.networkHandler.sendCommand(command);
                return true;
            }
        }

        // Widgets first: a slider or a button under the cursor has to win over
        // the navigation that happens to be drawn behind it.
        if (super.mouseClicked(mouseX, mouseY, button)) return true;

        if (button == 0) {
            int limit = searchX() - 8;

            // Chips in the strip, in the same order drawStrip paints them. The
            // strip is already laid out, so this reads three arrays and never
            // measures a string.
            int chips = chipCount();
            for (int i = 0; i < chips; i++) {
                int x = chipXs[i];
                int w = chipWs[i];
                if (x + w > limit) break;
                if (!hit(mouseX, mouseY, x, chipY(), w, chipH())) continue;
                Category page = chipCats[i];
                if (page != null) {
                    switchCategory(page);
                } else if (i == chips - 1) {
                    if (client != null) client.setScreen(new ThemeScreen(config, this));
                }
                return true;
            }
            // The clear chip sits inside the well on the right; it has to be
            // seen before the well-wide focus click, or clearing would just
            // focus the field again.
            if (!query.isEmpty() && hit(mouseX, mouseY, clearChipX(), searchY() + (searchH() - 14) / 2, 18, 14)) {
                searchField.setText("");
                query = "";
                applyQuery("");
                return true;
            }
            // Clicking the well outside the text focuses the field; the field
            // itself is only as wide as its text needs.
            if (hit(mouseX, mouseY, searchX(), searchY(), searchW(), searchH()) && searchField != null) {
                searchField.setFocused(true);
                return true;
            }
        }
        return false;
    }

    private boolean isShiftHoveringList(double mouseX, double mouseY) {
        if (client == null || client.player == null || listWidget == null) return false;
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

    // ------------------------------------------------------------------
    // Painting
    // ------------------------------------------------------------------

    /**
     * Hero banner, search well and the footer hairline.
     *
     * <p>There is no window plate any more: the chips, the cards and the hero
     * float directly on the dimmed world, which is what makes the menu read as
     * an overlay instead of a form in a box. The hero is the one panel that
     * carries an identity, so it is painted with the same card surface as the
     * rows below it and an accent bloom behind the emblem. The backdrop and the
     * plate are both painted from {@link #render}, before the list enables its
     * scissor, so neither can be clipped to the list rectangle.</p>
     */
    //? if >=1.20 {
    /*private void drawWindow(DrawContext m) {
    *///?} else {
    private void drawWindow(MatrixStack m) {
    //?}
        drawHeroCard(m);
        drawSearchWell(m, searchField != null && searchField.isFocused());

        // Clear chip: only exists while there is something to clear.
        if (!query.isEmpty()) {
            int chipY = searchY() + (searchH() - 14) / 2;
            float hov = UiAnim.towards("search:clear", hit(lastMouseX, lastMouseY, clearChipX(), chipY, 18, 14));
            UiDraw.panel(m, clearChipX(), chipY, 18, 14, 4,
                    UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, (int) (0x10 + 0x14 * hov))));
            GuiCompat.drawCenteredText(textRenderer, m, Text.literal("×"), clearChipX() + 9, chipY + 3,
                    UiTheme.fade(UiTheme.blend(UiTheme.textSecondary(), 0xFFFFFFFF, hov)));
        }

        drawFooterMeta(m, metaText);
    }

    //? if >=1.20 {
    /*@Override
    public void render(DrawContext m, int mx, int my, float d) {
    *///?} else {
    @Override
    public void render(MatrixStack m, int mx, int my, float d) {
    //?}
        lastMouseX = mx;
        lastMouseY = my;

        // Phase 1 - the scrim and the floating chrome. One flush at the end of
        // the plate: on 1.20 the quads are buffered, and the list enables its
        // scissor inside super.render, which would capture anything still
        // pending and paint it inside the wrong rectangle.
        drawBackdrop(m);
        drawWindow(m);
        GuiCompat.flush(m);

        // Phase 2 - the widgets and the card grid. The grid clips itself to the
        // list band, so nothing here can spill into the footer.
        super.render(m, mx, my, d);
        // The list's own scissor already submitted its quads, but a flush here
        // is a no-op when nothing is pending and guarantees the overlays below
        // land on top of the cards on both versions.
        GuiCompat.flush(m);

        // Phase 3 - overlays that must never be clipped: the scroll fades, the
        // custom scrollbar, the category strip and the hero's own text.
        drawListEdges(m);
        drawScrollbar(m, mx, my);
        drawStrip(m, mx, my);
        drawHeader(m);
        drawInfoTooltip(m);
        if (optimizerScreen != null) optimizerScreen.embedDrawInfoTooltip(m);
    }

    /** Last cursor position, so the background pass can light the clear chip. */
    private int lastMouseX = -1;
    private int lastMouseY = -1;

    /**
     * Fades the list into the header and the footer while it is scrolled.
     *
     * <p>The rows run right up to the search well and the footer divider, and a
     * row cut in half by a hard edge is what makes a scrolled list look broken.
     * A short gradient in the window colour hides the cut, and it is only drawn
     * on the side that actually has content behind it.</p>
     */
    //? if >=1.20 {
    /*private void drawListEdges(DrawContext m) {
    *///?} else {
    private void drawListEdges(MatrixStack m) {
    //?}
        if (listWidget == null || listWidget.maxScroll() <= 0.5) return;
        int top = listTop();
        int bottom = listBottom();
        int x = contentX() - 4;
        int w = contentW() + 8;
        // One pass at a denser alpha instead of two at the plate's own alpha.
        // The old double paint was there because the plate is translucent, but
        // it doubled the cost of both fades; at 0xD8 the card underneath keeps
        // under a tenth of its brightness, which is below the noise of the
        // surface.
        int solid = UiTheme.withAlpha(UiTheme.panel(), 0xD8);
        int clear = UiTheme.withAlpha(UiTheme.panel(), 0);
        double frac = listWidget.scrollFraction();
        if (frac > 0.002) {
            UiDraw.gradient(m, x, top, w, EDGE_H, solid, clear);
        }
        if (frac < 0.998) {
            UiDraw.gradient(m, x, bottom - EDGE_H, w, EDGE_H, clear, solid);
        }
    }

    /**
     * A thin scrollbar of our own.
     *
     * <p>Vanilla's six-pixel grey bar ignores the rounding of the window and
     * sits in its own hard rectangle. The list widget is told to draw its bar
     * off-screen and this one takes its place: a sunken groove, a rounded thumb
     * that lifts into the accent colour under the cursor, and a highlight along
     * the thumb's top edge.</p>
     *
     * <p>The thumb length is the visible fraction of the content, so the bar
     * says how much is left to scroll rather than just where the view is.</p>
     */
    //? if >=1.20 {
    /*private void drawScrollbar(DrawContext m, int mx, int my) {
    *///?} else {
    private void drawScrollbar(MatrixStack m, int mx, int my) {
    //?}
        if (listWidget == null || listWidget.maxScroll() <= 0.5) return;
        int x = listWidget.barX();
        int top = listWidget.barTop();
        int h = listWidget.barHeight();
        if (h < 24) return;
        int thumbH = listWidget.thumbHeight();
        int ty = listWidget.thumbTop();

        boolean over = hit(mx, my, x - 3, top, 12, h);
        float lift = UiAnim.towards("scroll:bar", over);

        UiDraw.panel(m, x, top, 6, h, 3, UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, 0x08)));
        int col = UiTheme.blend(0xFF323A49, UiTheme.accent() & 0xFFFFFF, 0.22f + 0.55f * lift);
        UiDraw.panel(m, x, ty, 6, thumbH, 3,
                UiTheme.fade(UiTheme.withAlpha(col, 0xB8 + (int) (0x40 * lift))));
        UiDraw.panel(m, x + 2, ty + 2, 2, Math.max(2, thumbH - 4), 1,
                UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, 0x2A)));
    }

    /**
     * The category strip under the header.
     *
     * <p>It replaces the old left rail: the window is wider than it is tall,
     * so navigation moves to the top line and the cards take the full width
     * of the plate. Active pages take the accent; the two links to other
     * screens (performance, appearance) keep a quiet outline so they are not
     * mistaken for the page the menu is currently on.</p>
     */
    //? if >=1.20 {
    /*private void drawStrip(DrawContext m, int mx, int my) {
    *///?} else {
    private void drawStrip(MatrixStack m, int mx, int my) {
    //?}
        int limit = searchX() - 8;
        int n = chipCount();
        for (int i = 0; i < n; i++) {
            int x = chipXs[i];
            int w = chipWs[i];
            if (x + w > limit) break;
            Category page = chipCats[i];
            boolean isTheme = i == n - 1;
            boolean active = page != null && page == currentCategory;
            int glyph = page != null ? page.glyph : (isTheme ? GLYPH_PALETTE : GLYPH_BOLT);
            int accent = page != null ? page.accent : UiTheme.accent();
            drawChip(m, x, chipY(), w, chipNodes[i], active,
                    hit(mx, my, x, chipY(), w, chipH()), chipKeys[i], glyph, accent);
        }
    }

    /** One chip in the strip: rounded plate, glyph, label, accent dot. */
    //? if >=1.20 {
    /*private void drawChip(DrawContext m, int x, int y, int w, Text label, boolean active,
                          boolean hovered, String key, int glyph, int accent) {
    *///?} else {
    private void drawChip(MatrixStack m, int x, int y, int w, Text label, boolean active,
                          boolean hovered, String key, int glyph, int accent) {
    //?}
        int h = chipH();
        float hover = UiAnim.towards(key, hovered);

        if (active) {
            UiDraw.panel(m, x, y, w, h, h / 2, UiTheme.fade(UiTheme.accentSoft(0x3C)));
            UiDraw.outline(m, x, y, w, h, h / 2, UiTheme.fade(UiTheme.accentAlpha(0x4A)));
        } else {
            // Inactive tab: a quiet pill from the panel palette. The old 2 %
            // white veil and 5 % hairline vanished over the world background,
            // so the label read as loose text with broken outline fragments.
            int plate = UiTheme.blend(UiTheme.panel(), UiTheme.panelRaised(), hover);
            UiDraw.panel(m, x, y, w, h, h / 2,
                    UiTheme.fade(UiTheme.withAlpha(plate, UiTheme.panel() >>> 24)));
            UiDraw.outline(m, x, y, w, h, h / 2,
                    UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, (int) (0x28 + 0x26 * hover))));
        }

        int iconColor = active ? accent : UiTheme.blend(UiTheme.textSecondary(), UiTheme.textPrimary(), hover);
        boolean icons = chipIcons;
        drawGlyph(m, icons ? x + (w - 8) / 2 : x + 8, y + h / 2 - 4, UiTheme.fade(iconColor), glyph);

        if (icons) return;

        int color = active ? UiTheme.textPrimary()
                : UiTheme.blend(UiTheme.textSecondary(), UiTheme.textPrimary(), hover);
        int tw = UiFont.width(textRenderer, label.getString());
        GuiCompat.drawTextRaw(textRenderer, m, label, x + (w - tw) / 2, y + (h - 9) / 2, UiTheme.fade(color));

        if (active) {
            UiDraw.panel(m, x + w - 10, y + h / 2 - 2, 4, 4, 2, UiTheme.fade(accent));
        }
    }
    /** The category whose accent the header uses. */
    private Category activeCategory() { return currentCategory; }


    /**
     * Small vector glyphs for the rail.
     *
     * <p>They are built from rounded fills rather than a texture: a texture
     * would need a resource pack in both mods and would not follow the accent
     * colour, while a handful of shapes do and stay sharp at any GUI scale.</p>
     */
    //? if >=1.20 {
    /*private void drawGlyph(DrawContext m, int x, int y, int color, int kind) {
    *///?} else {
    private void drawGlyph(MatrixStack m, int x, int y, int color, int kind) {
    //?}
        if (kind == GLYPH_SLIDERS) {
            // Two rails with a knob on each: the settings glyph.
            UiDraw.panel(m, x, y + 1, 8, 1, 1, color);
            UiDraw.panel(m, x + 4, y, 3, 3, 1, color);
            UiDraw.panel(m, x, y + 6, 8, 1, 1, color);
            UiDraw.panel(m, x + 1, y + 5, 3, 3, 1, color);
        } else if (kind == GLYPH_PALETTE) {
            // Four dots: the theme glyph.
            UiDraw.panel(m, x, y, 3, 3, 1, color);
            UiDraw.panel(m, x + 5, y, 3, 3, 1, color);
            UiDraw.panel(m, x, y + 5, 3, 3, 1, color);
            UiDraw.panel(m, x + 5, y + 5, 3, 3, 1, color);
        } else if (kind == GLYPH_BOLT) {
            // Zigzag: the jump to the optimizer menu.
            GuiCompat.fill(m, x + 3, y, x + 6, y + 4, color);
            GuiCompat.fill(m, x + 1, y + 3, x + 5, y + 5, color);
            GuiCompat.fill(m, x + 2, y + 4, x + 5, y + 8, color);
        } else if (kind == GLYPH_METER) {
            // Rising bars: the performance page.
            UiDraw.panel(m, x, y + 5, 2, 3, 1, color);
            UiDraw.panel(m, x + 3, y + 3, 2, 5, 1, color);
            UiDraw.panel(m, x + 6, y, 2, 8, 1, color);
        } else if (kind == GLYPH_DIAMOND) {
            // A diamond: the visuals page.
            GuiCompat.fill(m, x + 3, y, x + 5, y + 1, color);
            GuiCompat.fill(m, x + 2, y + 1, x + 6, y + 2, color);
            GuiCompat.fill(m, x + 1, y + 2, x + 7, y + 4, color);
            GuiCompat.fill(m, x + 2, y + 4, x + 6, y + 5, color);
            GuiCompat.fill(m, x + 3, y + 5, x + 5, y + 6, color);
        } else if (kind == GLYPH_RECORD) {
            // A filled dot: the recording page.
            UiDraw.panel(m, x + 1, y + 1, 6, 6, 3, color);
        } else {
            // Three stacked lines: the list glyph.
            GuiCompat.fill(m, x, y, x + 7, y + 1, color);
            GuiCompat.fill(m, x, y + 3, x + 5, y + 4, color);
            GuiCompat.fill(m, x, y + 6, x + 7, y + 7, color);
        }
    }

    /**
     * Small square reset chip with a clockwise circular arrow. Same look and
     * size as the optimizer's reset chip, so both menus read as one UI.
     */
    //? if >=1.20 {
    /*private void drawResetIcon(DrawContext m, int x, int y, float lift) {
    *///?} else {
    private void drawResetIcon(MatrixStack m, int x, int y, float lift) {
    //?}
        float hover = Math.max(0f, Math.min(1f, lift));
        int plate = UiTheme.blend(0xFF1A1F29, UiTheme.accent() & 0xFFFFFF, 0.85f * hover);
        UiDraw.panel(m, x, y, 16, 16, 4, UiTheme.withAlpha(plate, 0xC8));
        UiDraw.outline(m, x, y, 16, 16, 4,
                UiTheme.withAlpha(0xFFFFFF, (int) (0x16 + 0x30 * hover)));
        int glyph = UiTheme.withAlpha(hover > 0.5f ? 0xFFFFFFFF : UiTheme.textSecondary(),
                (int) (0xFF * (0.55f + 0.45f * hover)));
        // Smooth SDF arrow (same shader as the panels), with a tiny fallback
        // only when the shader program is unavailable.
        if (!GuiCompat.resetGlyph(m, x + 1, y + 1, 14, 2.0f, UiTheme.fade(glyph))) {
            GuiCompat.fill(m, x + 5, y + 5, x + 11, y + 7, UiTheme.fade(glyph));
            GuiCompat.fill(m, x + 5, y + 7, x + 7, y + 11, UiTheme.fade(glyph));
        }
    }

    /**
     * Picks the emblem texture that matches the logical emblem size at the
     * current GUI scale one-to-one.
     *
     * <p>Minecraft uploads every texture with {@code GL_NEAREST}, so drawing a
     * single artwork scaled to 48-120 device pixels would drop or repeat pixel
     * rows and eat the anti-aliased edge. The pre-filtered variants make one
     * texel land on one screen pixel at every scale, and the nearest size is
     * used if a window lands on an unusual factor.</p>
     */
    private Identifier emblemTexture(int em) {
        MinecraftClient client = MinecraftClient.getInstance();
        int scale = client != null ? Math.max(1, (int) Math.round(client.getWindow().getScaleFactor())) : 1;
        int want = em * scale;
        int best = EMBLEM_SIZES[0];
        int bestDelta = Math.abs(best - want);
        for (int i = 1; i < EMBLEM_SIZES.length; i++) {
            int delta = Math.abs(EMBLEM_SIZES[i] - want);
            if (delta < bestDelta) {
                best = EMBLEM_SIZES[i];
                bestDelta = delta;
            }
        }
        Identifier id = new Identifier("mvp", "ui/icon_" + best);
        boolean dropped = emblemTextureId == null || emblemTexSize != best || client == null
                || client.getTextureManager().getTexture(id) == MissingSprite.getMissingSpriteTexture();
        if (dropped && client != null) {
            registerEmblemTexture(client, id, best);
        }
        emblemTexSize = best;
        emblemTextureId = id;
        return id;
    }

    /**
     * Loads one pre-filtered emblem PNG from the mod resources and registers it
     * with the texture manager.
     *
     * <p>The texture is registered directly because the manager resolves a bare
     * {@code mvp:ui/icon_90} id against the resource pack without the
     * {@code textures/} prefix, which shows up as the missing texture checker.
     * Registering it also means the emblem is rebuilt after a resource reload
     * (F3+T), when the manager drops every registered texture.</p>
     */
    private static void registerEmblemTexture(MinecraftClient client, Identifier id, int size) {
        Identifier source = new Identifier("mvp", "textures/ui/icon_" + size + ".png");
        Optional<Resource> resource = client.getResourceManager().getResource(source);
        if (resource.isEmpty()) return;
        try (InputStream in = resource.get().getInputStream()) {
            NativeImage image = NativeImage.read(in);
            NativeImageBackedTexture texture = new NativeImageBackedTexture(image);
            client.getTextureManager().registerTexture(id, texture);
            texture.upload();
        } catch (IOException e) {
            // Keep whatever the manager resolves; the emblem simply stays
            // blank instead of taking the screen down.
        }
    }

    /**
     * Hero banner: emblem, wordmark, running version, supported builds and
     * the live row count.
     *
     * <p>The version pill reads the running game, not the jar: the same jar
     * ships for three builds, so the banner has to say which one is loaded.</p>
     */
    //? if >=1.20 {
    /*private void drawHeader(DrawContext m) {
    *///?} else {
    private void drawHeader(MatrixStack m) {
    //?}
        int hx = contentX();
        int hy = heroY();
        int hw = contentW();
        int hh = heroH();
        int em = tight() ? 24 : 30;
        int ex = hx + 10;
        int ey = hy + (hh - em) / 2;

        // Emblem: the mod icon at its device-pixel size, so the nearest
        // filtered texture stays sharp; the wordmark sits beside it.
        Identifier emblemId = emblemTexture(em);
        int emblemPx = emblemTexSize;
        GuiCompat.tex(m, emblemId, ex, ey, 0, 0, em, em, emblemPx, emblemPx, emblemPx, emblemPx,
                UiTheme.fade(0xFFFFFFFF));

        int tx = ex + em + 9;
        int ty = tight() ? hy + 13 : hy + 15;
        GuiCompat.drawTextRaw(textRenderer, m, TXT_MVP, tx, ty, UiTheme.fade(UiTheme.textPrimary()));
        GuiCompat.drawTextRaw(textRenderer, m, TXT_HUD, tx + mvpWidth, ty,
                UiTheme.fade(UiTheme.accent()));

        // Version pill and supported builds, both placed in layoutCache().
        if (showPill) {
            int pillY = ty - 2;
            UiDraw.panel(m, pillLeft, pillY, pillWidth, 14, 7,
                    UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, 0x0E)));
            UiDraw.outline(m, pillLeft, pillY, pillWidth, 14, 7,
                    UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, 0x12)));
            GuiCompat.drawTextRaw(textRenderer, m, pillText, pillLeft + 8, pillY + 3,
                    UiTheme.fade(UiTheme.textSecondary()));
            if (!supportedLine.isEmpty()) {
                GuiCompat.drawTextRaw(textRenderer, m, supportedText, pillLeft + pillWidth + 8,
                        pillY + 3, UiTheme.fade(UiTheme.textMuted()));
            }
        }

        // Description line, dropped on a short window.
        if (!tight() && !heroDesc.isEmpty()) {
            GuiCompat.drawTextRaw(textRenderer, m, heroDescText, tx, ty + 13,
                    UiTheme.fade(UiTheme.textMuted()));
        }

        // Status on the right: an accent dot for the live mod, then the count.
        // Both the label and its width are owned by the list and refreshed only
        // when the rows are rebuilt.
        int countW = listWidget == null ? 0 : listWidget.rowLabelWidth();
        int cx = hx + hw - 12 - countW;
        int cy = hy + hh / 2 - 4;
        if (countW > 0 && cx > pillLeft + pillWidth + 40) {
            UiDraw.panel(m, cx - 12, cy, 5, 5, 3, UiTheme.fade(UiTheme.accent()));
            GuiCompat.drawTextRaw(textRenderer, m, listWidget.rowLabel(), cx, cy,
                    UiTheme.fade(UiTheme.textSecondary()));
        }
    }

    // ------------------------------------------------------------------
    // List
    // ------------------------------------------------------------------

    private class ItemPresetListWidget extends ElementListWidget<ItemPresetListWidget.Entry> {

        ItemPresetListWidget(StorageConfig config, Category cat) {
            super(StorageConfigScreen.this.client, StorageConfigScreen.this.width,
                    StorageConfigScreen.this.height, listTop(),
                    listBottom(), rowH());
            // The window plate is already behind the rows; the widget's own
            // dark rectangle would cut a hard edge across the rounded window.
            setRenderBackground(false);
            rebuild();
        }

        /** Section currently being filled; emitted on its first visible row. */
        private SectionHeader pending;
        /** Last section header seen while building, even before it is emitted. */
        private SectionHeader latestSection;
        /** Trimmed search text as typed; empty shows everything. */
        private String filter = "";
        /** Folded search words (accent- and case-insensitive); empty shows everything. */
        private String[] filterTerms = new String[0];
        /** True once the current search group label has been added. */
        private boolean searchGroupEmitted;
        /** True while every row is built once for a category-wide reset. */
        private boolean collecting;
        /** True while the custom scrollbar thumb is held by the cursor. */
        private boolean draggingBar;

        // ------------------------------------------------------------------
        // Card grid
        // ------------------------------------------------------------------

        /** Rect of every entry, in screen space before the scroll offset. */
        private int[] gx, gy, gw, gh;
        /** Height of the whole grid, used as the scroll limit. */
        private int gridExtent;
        /** Pixels scrolled inside the grid. */
        private double scrollPx;
        /** Index of the card under the cursor, or -1. */
        private int gridHovered = -1;
        /** Row count and its header label, refreshed by {@link #rebuild()}. */
        private int rowCount;
        private Text rowLabel = Text.literal("");
        private int rowLabelW;

        /**
         * The grid follows the window: cards stay 3:4 portrait, and wider or
         * taller windows seat more of them in a row while short ones shrink the
         * cards until a whole row fits the list area.
         */
        private int columns() {
            int avail = contentW();
            int gap = columnGap();
            int view = listBottom() - (listTop() + 4);
            int target = Math.max(104, Math.min(112, view * 3 / 8));
            int n = Math.max(3, Math.min(8, Math.round((avail + gap) / (float) (target + gap))));
            while (n < 8) {
                int w = (avail - (n - 1) * gap) / n;
                if (w * 4 / 3 <= view) break;
                if ((avail - n * gap) / (n + 1) < 64) break;
                n++;
            }
            return n;
        }

        private int columnGap() { return 10; }

        private int columnW() {
            int n = columns();
            return (contentW() - (n - 1) * columnGap()) / n;
        }

        /** Height of a grid card: 4 units tall for every 3 wide, following the window. */
        private int cardRatioH() { return columnW() * 4 / 3; }

        /** Height of a plain card (info rows, notes); setting rows size themselves. */
        private int cardSlotH() { return 56; }

        /** Height of a section card; like every grid card it follows the 4:3 ratio. */
        private int sectionH() { return cardRatioH(); }

        /** Height of the back bar shown at the top of an open section. */
        private int backH() { return 30; }

        /**
         * Places every entry.
         *
         * <p>Cards form equal columns of 3:4 tiles; a band with fewer cards than
         * columns is centred, so a short row still reads as a deliberate row of
         * tiles. A note or the back bar takes the whole width and starts a new
         * band, which is what keeps the groups visually apart without any extra
         * chrome.</p>
         */
        private void layoutGrid() {
            int n = children().size();
            if (gx == null || gx.length != n) {
                gx = new int[n];
                gy = new int[n];
                gw = new int[n];
                gh = new int[n];
            }
            int cols = columns();
            int cw = columnW();
            int gap = columnGap();
            int ch = cardSlotH();
            int y = listTop() + 4;
            if (openSection != null || !filter.isEmpty()) {
                // Inside a section, and in the search results of the overview,
                // the settings read as a list of full-width rows: back bar
                // first, then one compact row per setting.
                int rh = UiRow.height();
                for (int i = 0; i < n; i++) {
                    Entry e = children().get(i);
                    int eh;
                    int after;
                    if (e instanceof BackEntry) {
                        eh = backH();
                        after = 8;
                    } else if (e instanceof NoteEntry note) {
                        eh = Math.max(20, note.lines.size() * 10 + 10);
                        after = UiRow.GAP;
                    } else if (e instanceof SearchGroupEntry) {
                        if (i > 0) y += 6;
                        eh = 16;
                        after = 2;
                    } else {
                        eh = rh;
                        after = UiRow.GAP;
                    }
                    gx[i] = contentX();
                    gy[i] = y;
                    gw[i] = contentW();
                    gh[i] = eh;
                    y += eh + after;
                }
                gridExtent = y - listTop();
                clampScrollPx();
                return;
            }
            for (int i = 0; i < n; ) {
                Entry e = children().get(i);
                if (e instanceof NoteEntry || e instanceof BackEntry) {
                    gx[i] = contentX();
                    gy[i] = y;
                    gw[i] = contentW();
                    gh[i] = e instanceof BackEntry ? backH() : ch;
                    y += gh[i] + 8;
                    i++;
                    continue;
                }
                int len = 0;
                while (i + len < n) {
                    Entry k = children().get(i + len);
                    if (k instanceof NoteEntry || k instanceof BackEntry) break;
                    len++;
                }
                int rowH = 0;
                for (int c = 0; c < len; c++) {
                    Entry k = children().get(i + c);
                    rowH = Math.max(rowH, k instanceof RowEntry r ? r.cardHeight()
                            : k instanceof SectionHeader ? sectionH() : ch);
                }
                int shift = len < cols ? (cols - len) * (cw + gap) / 2 : 0;
                for (int c = 0; c < len; c++) {
                    int idx = i + c;
                    gx[idx] = contentX() + shift + (c % cols) * (cw + gap);
                    gy[idx] = y + (c / cols) * (rowH + gap);
                    gw[idx] = cw;
                    gh[idx] = rowH;
                }
                y += (len + cols - 1) / cols * (rowH + gap);
                i += len;
            }
            gridExtent = y - listTop();
            clampScrollPx();
        }
        private int maxUsed(int[] used) {
            int m = 0;
            for (int v : used) m = Math.max(m, v);
            return m;
        }

        /** Pixels the grid can scroll before the last card rests on the footer. */
        private int gridMax() {
            return Math.max(0, gridExtent - (listBottom() - listTop()));
        }

        private void clampScrollPx() {
            double max = gridMax();
            if (scrollPx > max) scrollPx = max;
            if (scrollPx < 0) scrollPx = 0;
        }

        /** The card under the cursor, or null between and outside the cards. */
        private Entry gridEntryAt(double mx, double my) {
            if (gx == null || my < listTop() || my >= listBottom()) return null;
            int scroll = (int) Math.round(scrollPx);
            for (int i = 0; i < children().size() && i < gx.length; i++) {
                int y = gy[i] - scroll;
                if (mx >= gx[i] && mx < gx[i] + gw[i] && my >= y && my < y + gh[i]) {
                    return children().get(i);
                }
            }
            return null;
        }

        /**
         * Fills the list for the current category and search text.
         *
         * <p>An empty result still gets a row, otherwise a search with no hits
         * shows a blank rectangle and the window looks broken.</p>
         */
        private void rebuild() {
            clearEntries();
            this.pending = null;
            this.latestSection = null;
            this.searchGroupEmitted = false;
            buildRows(StorageConfigScreen.this.config, StorageConfigScreen.this.currentCategory);
            flushOverviewSection();
            // The header reads the count and its width once per rebuild, not
            // once per frame.
            int rows = 0;
            boolean hasCards = openSection == null && filter.isEmpty();
            if (hasCards) {
                for (Entry e : children()) if (e instanceof SectionHeader) rows++;
            } else {
                for (Entry e : children()) if (e instanceof RowEntry) rows++;
            }
            boolean any = rows > 0;
            if (!any) {
                for (Entry e : children()) {
                    if (e instanceof NoteEntry) { any = true; break; }
                }
            }
            if (!any) {
                super.addEntry(new NoteEntry(filter.isEmpty()
                        ? (openSection != null
                                ? "Ebben a szekcióban nincs beállítás."
                                : "Ebben a kategóriában nincs beállítás.")
                        : "Nincs találat: " + filter, UiTheme.textMuted()));
            }
            rowCount = rows;
            rowLabel = Text.literal(rows + " " + Translation.tr("sor"));
            rowLabelW = UiFont.width(StorageConfigScreen.this.textRenderer, rowLabel);
        }

        /**
         * Swaps the rows to the current page without rebuilding the screen.
         *
         * <p>The scroll offset and the hovered card belong to the old page, so
         * both are reset; everything else - the search field, the footer and
         * its buttons, the strip - is untouched.</p>
         */
        void setCategory() {
            rebuild();
            scrollPx = 0;
            draggingBar = false;
            gridHovered = -1;
        }

        /** Opens a section card, showing only the settings inside it. */
        void enterSection(StorageConfig.Section sec) {
            if (sec == null || sec == openSection) return;
            openSection = sec;
            setCategory();
        }

        /** Leaves the open section and returns to the section overview. */
        void leaveSection() {
            if (openSection == null) return;
            openSection = null;
            setCategory();
        }

        /**
         * Adds a row, dropping it when the search text does not reach it.
         *
         * <p>The match is decided per row: a row is kept when the section title,
         * its own title or its explanation contains the query. The section
         * header is emitted on the first kept row, so a filter never leaves an
         * empty heading behind.</p>
         *
         * <p>Not named {@code addEntry}: {@code EntryListWidget.addEntry} is
         * generic over {@code E}, and an override with our concrete {@code Entry}
         * does not line up with it, so the build calls this helper instead.</p>
         */
        private void addRow(Entry entry) {
            if (collecting) {
                if (entry instanceof SectionHeader header) {
                    this.latestSection = header;
                    this.pending = header;
                    return;
                }
                if (entry instanceof RowEntry row && row.section == null) row.section = this.latestSection;
                super.addEntry(entry);
                return;
            }
            if (entry instanceof SectionHeader header) {
                flushOverviewSection();
                this.latestSection = header;
                if (openSection != null) {
                    // Inside a section the header is replaced by a back bar
                    // and every other section's rows are dropped below.
                    if (header.section == openSection) {
                        super.addEntry(new BackEntry(header));
                        this.pending = header;
                    } else {
                        this.pending = null;
                    }
                    return;
                }
                // The overview lists section cards only; the card is added by
                // flushOverviewSection once the search has kept it.
                this.pending = header;
                header.matched = filter.isEmpty();
                this.searchGroupEmitted = false;
                return;
            }
            if (openSection != null) {
                if (latestSection == null || latestSection.section != openSection) return;
                if (entry instanceof RowEntry row && row.section == null) row.section = this.latestSection;
                boolean sectionHit = pending != null && matchesText(pending.title);
                if (!filter.isEmpty() && !sectionHit && !matches(searchText(entry))) return;
                super.addEntry(entry);
                return;
            }
            if (entry instanceof RowEntry row && row.section == null) row.section = this.latestSection;
            if (!filter.isEmpty()) {
                // Search results are the matching settings themselves, listed
                // under a small section label, so no click through a section
                // card is needed. Notes are shown without a group label.
                if (entry instanceof RowEntry && matches(searchText(entry))) {
                    if (!searchGroupEmitted && latestSection != null) {
                        super.addEntry(new SearchGroupEntry(latestSection));
                        searchGroupEmitted = true;
                    }
                    super.addEntry(entry);
                } else if (entry instanceof NoteEntry && matches(searchText(entry))) {
                    super.addEntry(entry);
                }
                return;
            }
        }

        /** Adds the section card the overview is building, if it has content to show. */
        private void flushOverviewSection() {
            if (openSection != null || pending == null || pending.emitted || !pending.matched) return;
            pending.emitted = true;
            super.addEntry(pending);
        }

        private String searchText(Entry entry) {
            StringBuilder sb = new StringBuilder();
            if (entry instanceof RowEntry row) {
                appendSearch(sb, row.title);
                appendSearch(sb, row.sub);
                for (Ctl c : row.ctls) appendSearch(sb, c.caption);
                SectionHeader sec = row.section != null ? row.section : latestSection;
                if (sec != null) appendSearch(sb, sec.title);
            } else if (entry instanceof NoteEntry note) {
                for (String line : note.lines) appendSearch(sb, line);
            }
            return sb.toString();
        }

        /** Matches a single label against the query, in Hungarian and English. */
        private boolean matchesText(String raw) {
            StringBuilder sb = new StringBuilder();
            appendSearch(sb, raw);
            return matches(sb.toString());
        }

        private boolean matches(String haystack) {
            if (filterTerms.length == 0) return true;
            if (haystack == null) return false;
            String folded = fold(haystack);
            for (String term : filterTerms) {
                if (!folded.contains(term)) return false;
            }
            return true;
        }

        /** Case- and accent-insensitive form: "Kijelzés" and "kijelzes" match. */
        private static String fold(String text) {
            if (text == null || text.isEmpty()) return "";
            String normalized = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD);
            StringBuilder sb = new StringBuilder(normalized.length());
            for (int i = 0; i < normalized.length(); i++) {
                char c = normalized.charAt(i);
                if (c == '\u00a7') { i++; continue; }
                if (Character.getType(c) == Character.NON_SPACING_MARK) continue;
                sb.append(Character.toLowerCase(c));
            }
            return sb.toString().toLowerCase(java.util.Locale.ROOT);
        }

        private static String[] terms(String query) {
            String folded = fold(query).trim();
            if (folded.isEmpty()) return new String[0];
            return folded.split("\\s+");
        }

        /** Adds a label with both its stored and its English text. */
        private static void appendSearch(StringBuilder sb, String text) {
            if (text == null || text.isEmpty()) return;
            sb.append(text).append('\n');
            String en = Translation.english(text);
            if (en != null && !en.equals(text)) sb.append(en).append('\n');
        }

        /** Applies a search query, rebuilding the list so only matching rows stay. */
        void setQuery(String query) {
            String next = query == null ? "" : query.trim();
            if (next.equals(this.filter)) return;
            this.filter = next;
            this.filterTerms = terms(next);
            // A search always spans the whole category, even when a section
            // was open while the first character was typed.
            if (!next.isEmpty()) openSection = null;
            rebuild();
            scrollPx = 0;
            gridHovered = -1;
        }

        /** Rows on screen, without the section headers; kept by rebuild(). */
        int rowCount() { return rowCount; }

        /** The status label, already localised and measured. */
        Text rowLabel() { return rowLabel; }

        int rowLabelWidth() { return rowLabelW; }

        Entry getHoveredEntry(double x, double y) { return gridEntryAt(x, y); }
        int getLeft()   { return left; }
        int getRight()  { return right; }
        int getTop()    { return top; }
        int getBottom() { return bottom; }

        // The vanilla render paints the dirt background around the list and
        // then clips the rows to the list bounds. Neither is wanted: the plate
        // is already behind the rows, and the background came out on top of the
        // plate. Only the cards are drawn here, clipped to the window so they
        // can never spill over the footer.
        //? if >=1.20 {
        /*@Override
        public void render(DrawContext m, int mx, int my, float d) {
            m.enableScissor(windowX(), listTop(), windowX() + windowW(), listBottom());
            renderGrid(m, mx, my, d);
            m.disableScissor();
        }
        *///?} else {
        @Override
        public void render(MatrixStack m, int mx, int my, float d) {
            DrawableHelper.enableScissor(windowX(), listTop(),
                    windowX() + windowW(), listBottom());
            renderGrid(m, mx, my, d);
            DrawableHelper.disableScissor();
        }
        //?}

        //? if >=1.20 {
        /*private void renderGrid(DrawContext m, int mx, int my, float d) {
        *///?} else {
        private void renderGrid(MatrixStack m, int mx, int my, float d) {
        //?}
            StorageConfigScreen.this.infoTipTitle = null;
            StorageConfigScreen.this.infoTipText = null;
            layoutGrid();
            Entry under = gridEntryAt(mx, my);
            gridHovered = under == null ? -1 : children().indexOf(under);
            int scroll = (int) Math.round(scrollPx);
            for (int i = 0; i < children().size(); i++) {
                int y = gy[i] - scroll;
                Entry e = children().get(i);
                if (y + gh[i] < listTop() || y > listBottom()) {
                    // A scrolled-out row must not keep a stale "i" hit box.
                    e.clearInfoHover();
                    continue;
                }
                boolean off = e instanceof RowEntry row && !row.sectionOn();
                e.render(m, i, y, gx[i], gw[i], gh[i], mx, my,
                        i == gridHovered && !off, d);
                if (e instanceof RowEntry re) {
                    re.paintInfoIcon(m, mx, my, y, gh[i], i == gridHovered);
                }
                if (off) GuiCompat.fill(m, gx[i], y, gx[i] + gw[i], y + gh[i], 0x80000000);
            }
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double amount) {
            // The grid scrolls by pixels, so every wheel notch moves the same
            // distance whatever the card height is.
            if (mx < getLeft() || mx >= getRight() || my < getTop() || my >= getBottom()) return false;
            scrollPx -= amount * 40;
            clampScrollPx();
            return true;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int b) {
            // The custom scrollbar sits outside the cards, so it is safe to
            // test before them.
            if (b == 0 && gridMax() > 0 && barHit(mx, my)) {
                draggingBar = true;
                dragBar(my);
                return true;
            }
            Entry card = gridEntryAt(mx, my);
            if (card != null && card.mouseClicked(mx, my, b)) {
                setFocused(true);
                return true;
            }
            return super.mouseClicked(mx, my, b);
        }

        @Override
        public boolean mouseReleased(double mx, double my, int b) {
            if (draggingBar) {
                draggingBar = false;
                return true;
            }
            return super.mouseReleased(mx, my, b);
        }

        @Override
        public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
            if (draggingBar) {
                dragBar(my);
                return true;
            }
            return super.mouseDragged(mx, my, b, dx, dy);
        }

        /** Rebuilds the rows from the config so sliders and buttons show reset values. */
        void refreshRows() {
            rebuild();
            clampScrollPx();
        }

        /**
         * Applies the default of every resettable setting, also from the
         * overview where the rows themselves are not listed.
         */
        void resetEveryRow() {
            if (openSection != null) {
                for (Entry e : children()) {
                    if (e instanceof BaseEntry be && be.hasReset()) be.applyReset();
                }
                return;
            }
            clearEntries();
            collecting = true;
            buildRows(StorageConfigScreen.this.config, StorageConfigScreen.this.currentCategory);
            for (Entry e : children()) {
                if (e instanceof BaseEntry be && be.hasReset()) be.applyReset();
            }
            collecting = false;
            rebuild();
        }

        /**
         * Restores every resettable setting of one section, plus the section's
         * master switch, whether the section is open or only shown as a card.
         */
        void resetSection(StorageConfig.Section sec) {
            if (sec == null) return;
            if (openSection == sec) {
                for (Entry e : children()) {
                    if (e instanceof RowEntry row && row.hasReset()
                            && row.section != null && row.section.section == sec) {
                        row.applyReset();
                    }
                }
            } else {
                clearEntries();
                collecting = true;
                buildRows(StorageConfigScreen.this.config, StorageConfigScreen.this.currentCategory);
                for (Entry e : children()) {
                    if (e instanceof RowEntry row && row.hasReset()
                            && row.section != null && row.section.section == sec) {
                        row.applyReset();
                    }
                }
                collecting = false;
            }
            StorageConfigScreen.this.config.setSectionEnabled(sec,
                    StorageConfig.defaults().isSectionEnabled(sec));
            StorageConfigSaver.requestSave(StorageConfigScreen.this.config);
            rebuild();
        }

        void toggleLevels(LeveledItemHeaderEntry header, StorageConfig.LeveledItemPreset preset) {
            if (preset.levels == null || preset.levels.isEmpty()) return;
            var idx = children().indexOf(header);
            if (idx == -1) return;
            if (header.isExpanded()) {
                int offset = 1;
                for (var level : preset.levels) {
                    LevelSubEntry sub = new LevelSubEntry(level);
                    sub.section = header.section;
                    children().add(idx + offset++, sub);
                }
            } else {
                for (int i = 0; i < preset.levels.size(); i++)
                    if (idx + 1 < children().size() && children().get(idx + 1) instanceof LevelSubEntry)
                        children().remove(idx + 1);
            }
        }

        @Override public int getRowWidth() { return contentW(); }
        @Override public int getRowLeft() { return contentX(); }

        /**
         * Vanilla's scrollbar is pushed off-screen and replaced by
         * {@code drawScrollbar}. Drawing both would show the square ends of the
         * old bar through the rounded groove.
         */
        @Override protected int getScrollbarPositionX() { return StorageConfigScreen.this.width + 200; }

        double maxScroll() { return gridMax(); }

        /** 0 at the top, 1 at the bottom; 0 when nothing scrolls. */
        double scrollFraction() {
            double max = gridMax();
            return max <= 0 ? 0 : Math.max(0, Math.min(1, scrollPx / max));
        }

        // --- Custom scrollbar geometry, shared by the painter and the drag ---

        int barX() { return contentX() + contentW() + 6; }
        int barTop() { return listTop(); }
        int barHeight() { return listBottom() - listTop(); }

        /** Thumb length is the visible fraction, so the bar shows how much is left. */
        int thumbHeight() {
            int h = barHeight();
            double max = gridMax();
            return (int) Math.min(h, Math.max(18, Math.round((double) h * h / (h + max))));
        }

        int thumbTop() {
            int h = barHeight();
            int thumb = thumbHeight();
            return barTop() + (int) Math.round((h - thumb) * scrollFraction());
        }

        private boolean barHit(double mx, double my) {
            return mx >= barX() - 3 && mx < barX() + 9
                    && my >= barTop() && my < barTop() + barHeight();
        }

        /**
         * Jumps the view to where the thumb was grabbed.
         *
         * <p>The thumb centre follows the cursor, which is what makes a small
         * thumb under a fast mouse feel attached instead of lagging behind.</p>
         */
        private void dragBar(double my) {
            int h = barHeight();
            int thumb = thumbHeight();
            double span = h - thumb;
            if (span <= 0) return;
            double frac = (my - barTop() - thumb / 2.0) / span;
            scrollPx = Math.max(0, Math.min(1, frac)) * gridMax();
        }

        /** Category content. Each section sets the tint every following row uses. */
        private void buildRows(StorageConfig c, Category cat) {
            switch (cat) {
                case GENERAL -> {
                    addRow(new SectionHeader("Boss", TINT_BOSS, StorageConfig.Section.BOSS));
                    addRow(new SwitchRow("Auto Boss Felismerés",
                            "A boss sávból ismeri fel, nem kell kiválasztani.", TINT_BOSS,
                            () -> c.autoBossDetection, v -> c.autoBossDetection = v,
                            d -> c.autoBossDetection = d.autoBossDetection));
                    addRow(new BossCycleRow(c));

                    addRow(new SectionHeader("Kijelzés", TINT_DISPLAY, StorageConfig.Section.DISPLAY));
                    addRow(new DualSwitchRow("FPS / CPS",
                            "A két számláló külön kapcsolható.", TINT_DISPLAY,
                            "FPS", () -> c.showFps, v -> c.showFps = v,
                            "CPS", () -> c.showCps, v -> c.showCps = v,
                            d -> { c.showFps = d.showFps; c.showCps = d.showCps; }));
                    addRow(new DualSwitchRow("Nyíl/mp / Totem",
                            "Nyíl- és totemszámláló kapcsolója.", TINT_DISPLAY,
                            "Nyíl", () -> c.showArrowAps, v -> c.showArrowAps = v,
                            "Totem", () -> c.showTotems, v -> c.showTotems = v,
                            d -> { c.showArrowAps = d.showArrowAps; c.showTotems = d.showTotems; }));
                    addRow(new SwitchRow("Lidérc cooldown",
                            "A cooldown idejének kijelzése.", TINT_DISPLAY,
                            () -> c.showLidercTimer, v -> c.showLidercTimer = v,
                            d -> c.showLidercTimer = d.showLidercTimer));

                    addRow(new SectionHeader("Világítás", TINT_LIGHT, StorageConfig.Section.LIGHTING));
                    addRow(new SwitchRow("Fullbright",
                            "A gammát tolja fel; a G billentyű is váltja.", TINT_LIGHT,
                            () -> c.fullbright, v -> c.fullbright = v,
                            d -> c.fullbright = d.fullbright));

                    addRow(new SectionHeader("HUD Slotok", TINT_SLOTS, StorageConfig.Section.HUD_SLOTS));
                    for (int i = 0; i < 9; i++) {
                        final int slot = i;
                        addRow(new SwitchRow("Slot " + (i + 1),
                                "Hotbar " + (i + 1) + ". slot HUD elemének megjelenítése.", TINT_SLOTS,
                                () -> c.hudSlotsEnabled[slot], v -> c.hudSlotsEnabled[slot] = v,
                                d -> c.hudSlotsEnabled[slot] = d.hudSlotsEnabled[slot]));
                    }
                    addRow(new SwitchRow("Offhand",
                            "Az offhand slot HUD elemének megjelenítése.", TINT_SLOTS,
                            () -> c.offhandSlotEnabled, v -> c.offhandSlotEnabled = v,
                            d -> c.offhandSlotEnabled = d.offhandSlotEnabled));
                    addRow(new SwitchRow("Cooldown kész jelzés",
                            "Kész felirat vagy pipa a cooldown végén.", TINT_SLOTS,
                            () -> c.cooldownReadyText, v -> c.cooldownReadyText = v,
                            d -> c.cooldownReadyText = d.cooldownReadyText));
                    addRow(new NoteEntry(List.of(
                            "FPS limit, felbontás, culling és chunk:",
                            "az MVP Optimizer menüben, bal oldalt."), UiTheme.textMuted()));
                }
                case ITEMS -> {
                    boolean hasNormal = c.normalItems != null && !c.normalItems.isEmpty();
                    boolean hasLeveled = c.leveledItems != null && !c.leveledItems.isEmpty();

                    if (hasNormal) {
                        addRow(new SectionHeader("Normál Itemek", TINT_ITEM, StorageConfig.Section.NORMAL_ITEMS));
                        c.normalItems.forEach(p -> addRow(new NormalItemEntry(p)));
                    }
                    if (hasLeveled) {
                        addRow(new SectionHeader("Fejleszthető Itemek", TINT_LEVELED, StorageConfig.Section.LEVELED_ITEMS));
                        c.leveledItems.forEach(p -> addRow(new LeveledItemHeaderEntry(p, this)));
                    }
                    if (!hasNormal && !hasLeveled) {
                        addRow(new NoteEntry("Nincsenek item presetek.", UiTheme.textMuted()));
                    }
                }
            }
        }

        abstract static class Entry extends ElementListWidget.Entry<Entry> {
            /** Clears any remembered "i" hit box when the entry scrolls out of view. */
            void clearInfoHover() {}
        }

        /** Shared control slot: a widget and the caption drawn left of it. */
        private final class Ctl {
            final ButtonWidget widget;
            final String caption;

            Ctl(ButtonWidget widget, String caption) {
                this.widget = widget;
                this.caption = caption;
            }
        }

        /**
         * One settings row on the shared grid.
         *
         * <p>Card, title, optional explanation, then the controls laid out from
         * the right edge inwards, each with an optional caption to its left and
         * a uniform gap. Because the layout lives here, a row class only says
         * what it edits — that is why forty rows line up without a single
         * hand-tuned coordinate.</p>
         */
        abstract class BaseEntry extends Entry {
            protected final List<Element> children = new ArrayList<>();
            protected final List<Selectable> selectables = new ArrayList<>();
            private Runnable resetAction;

            @Override public List<? extends Element> children() { return children; }
            @Override public List<? extends Selectable> selectableChildren() { return selectables; }

            /**
             * Marks the row as resettable. {@code restore} receives the default
             * config and copies the fields this row edits back onto the live one.
             */
            protected void reset(Consumer<StorageConfig> restore) {
                this.resetAction = () -> {
                    restore.accept(StorageConfig.defaults());
                    StorageConfigSaver.requestSave(StorageConfigScreen.this.config);
                };
            }

            boolean hasReset() { return resetAction != null; }

            void applyReset() {
                if (resetAction != null) resetAction.run();
            }
        }

        class RowEntry extends BaseEntry {
            final String title;
            /** Second line, drawn only on cards that have no controls of their own. */
            final String sub;
            final int tint;
            /** Kept for the expanded item levels; the centred header has no left inset. */
            int indent;
            /** Gap inside a packed control strip (the ten slot chips). */
            private int controlGap = 8;
            private final List<Ctl> ctls = new ArrayList<>();
            /** Section card this row belongs to; null outside a section. */
            SectionHeader section;

            /** Plain title and help text shown on hover of the "i" icon. */
            protected String infoKey;
            protected String infoText;
            /** Rect of the "i" icon from the last paint; -1 when the row has no icon. */
            private int infoX = -1, infoY = -1;
            /** Left edge of the control strip (captions included), or MAX_VALUE when empty. */
            private int infoLeft = Integer.MAX_VALUE;
            /** Rect of the reset chip from the last paint; -1 when the row has none. */
            private int resetX = -1, resetY = -1;

            /** False while the owning section card is switched off. */
            boolean sectionOn() {
                return section == null
                        || StorageConfigScreen.this.config.isSectionEnabled(section.section);
            }

            RowEntry(String title, String sub, int tint) {
                this.title = title;
                this.sub = sub;
                this.tint = tint;
                this.infoKey = title;
                this.infoText = HudHelp.find(title);
            }

            /** Overrides the space between packed controls. */
            protected RowEntry gap(int value) {
                this.controlGap = value;
                return this;
            }

            /** Adds a control to the card, with an optional caption. */
            protected <T extends ButtonWidget> T control(T widget, String caption) {
                children.add(widget);
                selectables.add(widget);
                ctls.add(new Ctl(widget, caption == null ? "" : caption));
                return widget;
            }

            /** Card rect from the last paint, used for the row-wide click. */
            private int cardX, cardY, cardW, cardH;

            private boolean isToggle(Ctl c) { return c.widget instanceof UiToggle; }

            private int toggleCount() {
                int n = 0;
                for (Ctl c : ctls) if (isToggle(c)) n++;
                return n;
            }

            /**
             * True when the card has an action band under its header: any plain
             * control, or the caption strip of a two-switch card.
             */
            private boolean hasBand() {
                if (ctls.isEmpty()) return false;
                int togs = toggleCount();
                if (togs == 0) return true;
                return togs != ctls.size() || togs > 1;
            }

            /** Height of this card in the grid: the 4:3 card ratio follows the column width. */
            int cardHeight() {
                return cardRatioH();
            }

            /** Top of the action band: at the bottom of the tall card, above the state band. */
            private int bandTop(int y, int h, boolean state) {
                return y + h - 1 - UiCard.BAND_H - (state ? UiToggle.STATE_H : 0);
            }

            /**
             * A card whose only control is a switch behaves as one big switch.
             *
             * <p>Children get the click first, so the switch keeps working
             * exactly as before; this only catches what they did not take.</p>
             */
            @Override
            public boolean mouseClicked(double mx, double my, int b) {
                if (!sectionOn()) return false;
                // Clicking the reset chip restores this row's default without
                // flipping the switch underneath it.
                if (overReset(mx, my)) {
                    if (Screen.hasShiftDown()) {
                        applyReset();
                        refreshRows();
                    }
                    return true;
                }
                // Clicking the "i" icon must not flip the switch behind it.
                if (overInfo(mx, my)) return true;
                if (super.mouseClicked(mx, my, b)) return true;
                if (b == 0 && ctls.size() == 1 && ctls.get(0).widget instanceof UiToggle t
                        && mx >= cardX && mx < cardX + cardW
                        && my >= cardY && my < cardY + cardH) {
                    t.press();
                    return true;
                }
                return false;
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
                cardX = x;
                cardY = y;
                cardW = w;
                cardH = h;
                float hover = hov && sectionOn() ? 1f : 0f;
                UiRow.frame(m, x, y, w, h, tint, hover);
                UiRow.accent(m, x, y, h, tint);
                // Controls are laid out from the right edge inwards; the title
                // keeps whatever is left, trimmed with dots so it never reaches
                // a switch or a button.
                pendingCaps.clear();
                int right = x + w - UiRow.RIGHT;
                for (int ci = ctls.size() - 1; ci >= 0; ci--) {
                    Ctl c = ctls.get(ci);
                    int cw = c.widget instanceof UiToggle ? UiToggle.WIDTH
                            : Math.min(c.widget.getWidth(), Math.max(24, w - UiRow.LEAD - 70));
                    right -= cw;
                    c.widget.setX(right);
                    c.widget.setY(y + (h - c.widget.getHeight()) / 2);
                    right -= 6;
                    if (c.caption.isEmpty()) continue;
                    String caption = Translation.tr(c.caption);
                    int captionW = UiFont.width(StorageConfigScreen.this.textRenderer, caption);
                    right -= captionW;
                    pendingCaps.add(new Cap(caption, right, y + (h - 8) / 2, false));
                    right -= 5;
                }
                // Left edge of everything in the control strip, captions included.
                int contentLeft = Integer.MAX_VALUE;
                for (Element e : children) {
                    if (e instanceof ClickableWidget cw && cw.visible) contentLeft = Math.min(contentLeft, cw.getX());
                }
                for (Cap cap : pendingCaps) contentLeft = Math.min(contentLeft, cap.x);
                infoLeft = contentLeft;
                // The reset chip sits immediately left of the "i" icon; on rows
                // without controls both use the free right edge of the row.
                resetX = -1;
                if (hasReset() && sectionOn()) {
                    if (infoText != null) {
                        int ix = infoLeft != Integer.MAX_VALUE
                                ? infoLeft - 16
                                : x + w - UiRow.RIGHT - 12;
                        resetX = ix - 4 - 16;
                    } else {
                        resetX = x + w - UiRow.RIGHT - 16;
                    }
                    resetY = y + (h - 16) / 2;
                }
                int textX = x + UiRow.LEAD + indent;
                int textRight = (ctls.isEmpty() ? x + w - UiRow.RIGHT : right + 6) - 8;
                int textMax = Math.max(20, textRight - textX);
                // Keep the title clear of the reset chip and "i" left of the controls.
                if (infoText != null) {
                    textMax = Math.max(20, textMax - (hasReset() && sectionOn() ? 30 : 10));
                } else if (hasReset() && sectionOn()) {
                    textMax = Math.max(20, textMax - 16);
                }
                boolean hasSub = sub != null && !sub.isEmpty();
                int ty = UiRow.titleY(y, h, hasSub);
                GuiCompat.drawTextRaw(StorageConfigScreen.this.textRenderer, m,
                        Text.literal(fit(Translation.tr(title), textMax)), textX, ty,
                        UiTheme.fade(UiTheme.blend(UiTheme.textPrimary(), 0xFFFFFFFF, 0.35f * hover)));
                if (hasSub) {
                    GuiCompat.drawTextRaw(StorageConfigScreen.this.textRenderer, m,
                            Text.literal(fit(Translation.tr(sub), textMax)), textX, ty + 10,
                            UiTheme.fade(UiTheme.textMuted()));
                }
                int capColor = UiTheme.fade(UiTheme.blend(UiTheme.textMuted(), 0xFFFFFFFF, 0.30f * hover));
                for (Cap cap : pendingCaps) {
                    if (cap.centered) {
                        UiCard.centerText(m, StorageConfigScreen.this.textRenderer,
                                cap.text, cap.x, cap.y, capColor);
                    } else {
                        GuiCompat.drawTextRaw(StorageConfigScreen.this.textRenderer, m,
                                Text.literal(cap.text), cap.x, cap.y, capColor);
                    }
                }
                for (Ctl c : ctls) GuiCompat.renderWidget(c.widget, m, mx, my, d);
                if (resetX >= 0) {
                    boolean over = mx >= resetX && mx < resetX + 16 && my >= resetY && my < resetY + 16;
                    float lift = UiAnim.towards("hud:reset:" + System.identityHashCode(this), over);
                    StorageConfigScreen.this.drawResetIcon(m, resetX, resetY, lift);
                    if (over) StorageConfigScreen.this.showInfoTip("Beállítás alaphelyzete",
                            resetTip(false), resetX, resetY);
                }
            }

            /** Draws the row's "i" icon beside its controls and reports the hover. */
            //? if >=1.20 {
            /*void paintInfoIcon(DrawContext m, int mx, int my, int y, int h, boolean lit) {
            *///?} else {
            void paintInfoIcon(MatrixStack m, int mx, int my, int y, int h, boolean lit) {
            //?}
                infoX = -1;
                if (infoText == null) return;
                infoX = infoLeft != Integer.MAX_VALUE
                        ? infoLeft - 16
                        : cardX + cardW - UiRow.RIGHT - 12;
                infoY = y + (h - 12) / 2;
                boolean over = lit && mx >= infoX && mx < infoX + 12 && my >= infoY && my < infoY + 12;
                float lift = UiAnim.towards("hud:info:" + System.identityHashCode(this), over);
                StorageConfigScreen.this.drawInfoIcon(m, infoX, infoY, lift);
                if (over) StorageConfigScreen.this.showInfoTip(infoKey, infoText, infoX, infoY);
            }

            /** True when the cursor sits on this row's "i" icon. */
            boolean overInfo(double mx, double my) {
                return infoX >= 0 && mx >= infoX && mx < infoX + 12 && my >= infoY && my < infoY + 12;
            }

            /** True when the cursor sits on this row's reset chip. */
            boolean overReset(double mx, double my) {
                return resetX >= 0 && mx >= resetX && mx < resetX + 16 && my >= resetY && my < resetY + 16;
            }

            @Override void clearInfoHover() { infoX = -1; resetX = -1; infoLeft = Integer.MAX_VALUE; }

            /** Places every switch as the card's bottom state band. */
            private void placeStates(int x, int y, int w, int h) {
                int n = toggleCount();
                if (n <= 0) return;
                int sy = y + h - 1 - UiToggle.STATE_H;
                if (n == 1) {
                    for (Ctl c : ctls) {
                        if (c.widget instanceof UiToggle t) t.place(x + 1, sy, w - 2);
                    }
                    return;
                }
                int sw = Math.max(24, (w - 4) / 2);
                int idx = 0;
                for (Ctl c : ctls) {
                    if (c.widget instanceof UiToggle t) {
                        t.place(x + 1 + idx * (sw + 2), sy, sw);
                        idx++;
                    }
                }
            }

            /**
             * Lays the action band out: captions of a two-switch card are centred
             * over their half, a strip of more than two chips is packed across
             * the band, and every other control is right-aligned with its caption
             * tucked to its left.
             */
            private void layoutCardBand(int x, int bandY, int w) {
                pendingCaps.clear();
                int n = toggleCount();
                if (n > 1) {
                    int sw = Math.max(24, (w - 4) / 2);
                    int idx = 0;
                    for (Ctl c : ctls) {
                        if (c.widget instanceof UiToggle) {
                            if (!c.caption.isEmpty()) {
                                int tx = x + 1 + idx * (sw + 2);
                                pendingCaps.add(new Cap(Translation.tr(c.caption),
                                        tx + sw / 2, bandY + (UiCard.BAND_H - 8) / 2, true));
                            }
                            idx++;
                        }
                    }
                }

                if (n == 0 && ctls.size() > 2) {
                    boolean anyCaption = false;
                    int total = controlGap * (ctls.size() - 1);
                    for (Ctl c : ctls) {
                        total += c.widget.getWidth();
                        if (!c.caption.isEmpty()) anyCaption = true;
                    }
                    if (!anyCaption) {
                        int px = x + Math.max(4, (w - total) / 2);
                        for (Ctl c : ctls) {
                            c.widget.setX(px);
                            c.widget.setY(bandY + (UiCard.BAND_H - c.widget.getHeight()) / 2);
                            px += c.widget.getWidth() + controlGap;
                        }
                        return;
                    }
                }

                int right = x + w - 8;
                int minLeft = x + 8;
                for (int i = ctls.size() - 1; i >= 0; i--) {
                    Ctl c = ctls.get(i);
                    if (isToggle(c)) continue;
                    int cw = Math.min(c.widget.getWidth(), w - 16);
                    right -= cw;
                    c.widget.setX(right);
                    c.widget.setY(bandY + (UiCard.BAND_H - c.widget.getHeight()) / 2);
                    right -= 6;
                    if (c.caption.isEmpty()) continue;
                    String caption = Translation.tr(c.caption);
                    int natural = UiFont.width(StorageConfigScreen.this.textRenderer, caption);
                    int room = right - 2 - minLeft;
                    if (room < 14 || natural > room) continue;
                    pendingCaps.add(new Cap(caption, right - natural,
                            bandY + (UiCard.BAND_H - 8) / 2, false));
                    right -= natural + 5;
                }
            }

            /** A caption waiting to be drawn, already localised and measured. */
            private final class Cap {
                final String text;
                final int x, y;
                final boolean centered;

                Cap(String text, int x, int y, boolean centered) {
                    this.text = text;
                    this.x = x;
                    this.y = y;
                    this.centered = centered;
                }
            }

            private final List<Cap> pendingCaps = new ArrayList<>();
        }
        /** A plain on/off row. */
        class SwitchRow extends RowEntry {
            SwitchRow(String title, String sub, int tint,
                      BooleanSupplier get, Consumer<Boolean> set, Consumer<StorageConfig> restore) {
                super(title, sub, tint);
                control(new UiToggle(48, get, v -> {
                    set.accept(v);
                    StorageConfigSaver.requestSave(StorageConfigScreen.this.config);
                }), null);
                reset(restore);
            }
        }

        /** Two switches on one line, each with a caption so they cannot be swapped. */
        class DualSwitchRow extends RowEntry {
            DualSwitchRow(String title, String sub, int tint,
                          String captionA, BooleanSupplier getA, Consumer<Boolean> setA,
                          String captionB, BooleanSupplier getB, Consumer<Boolean> setB,
                          Consumer<StorageConfig> restore) {
                super(title, sub, tint);
                control(new UiToggle(48, getA, v -> {
                    setA.accept(v);
                    StorageConfigSaver.requestSave(StorageConfigScreen.this.config);
                }), captionA);
                control(new UiToggle(48, getB, v -> {
                    setB.accept(v);
                    StorageConfigSaver.requestSave(StorageConfigScreen.this.config);
                }), captionB);
                reset(restore);
            }
        }

        /** Section card: the section's name with its master ON/OFF switch. */
        class SectionHeader extends Entry {
            final String title;
            final int color;
            final StorageConfig.Section section;
            final UiToggle toggle;
            boolean emitted;
            /** Set while building the overview: a row inside matches the search. */
            boolean matched;
            private int cardX, cardY, cardW, cardH;
            private String cardKey, optKey, gearKey;
            /** Plain title of the section and its help text, shown by the card's "i". */
            private final String infoKey;
            private final String infoText;
            private int infoX = -1, infoY = -1;
            /** Rect of the section reset chip from the last paint; -1 when absent. */
            private int resetX = -1, resetY = -1;

            SectionHeader(String title, int color, StorageConfig.Section section) {
                this.title = title;
                this.color = color;
                this.section = section;
                this.infoKey = title;
                this.infoText = HudHelp.findSection(title);
                this.toggle = new UiToggle(48,
                        () -> StorageConfigScreen.this.config.isSectionEnabled(section),
                        v -> {
                            StorageConfigScreen.this.config.setSectionEnabled(section, v);
                            StorageConfigSaver.requestSave(StorageConfigScreen.this.config);
                        });
            }

            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                cardX = x;
                cardY = y;
                cardW = w;
                cardH = h;
                if (cardKey == null) {
                    int id = System.identityHashCode(this);
                    cardKey = "card:" + id;
                    optKey = "opt:" + id;
                    gearKey = "gear:" + id;
                }
                int ay = UiCard.actionsY(y, h);
                boolean inBar = hov && mx >= x && mx < x + w && my >= ay && my < ay + UiCard.ACTIONS_H;
                int divX = x + w - 1 - UiCard.GEAR_W;
                float cardHover = UiAnim.towards(cardKey, hov ? 1f : 0f, 55.0);
                float optHover = UiAnim.towards(optKey, inBar && mx < divX ? 1f : 0f, 50.0);
                float gearHover = UiAnim.towards(gearKey, inBar && mx >= divX ? 1f : 0f, 50.0);
                UiCard.frame(m, x, y, w, h, color, cardHover);
                UiCard.header(m, x, y, w, h, color, Translation.tr(title));
                UiCard.actions(m, x, y, w, h, optHover, gearHover);
                toggle.place(x + 1, y + h - 1 - UiToggle.STATE_H, w - 2);
                GuiCompat.renderWidget(toggle, m, mx, my, d);
                // The "i" sits in the top-right corner of the header, clear of
                // the centred glyph/title and of the action bands below.
                infoX = -1;
                if (infoText != null) {
                    infoX = x + w - 12 - 6;
                    infoY = y + 5;
                    boolean over = mx >= infoX && mx < infoX + 12 && my >= infoY && my < infoY + 12;
                    float lift = UiAnim.towards("hud:sec:" + System.identityHashCode(this), over);
                    StorageConfigScreen.this.drawInfoIcon(m, infoX, infoY, lift);
                    if (over) StorageConfigScreen.this.showInfoTip(infoKey, infoText, infoX, infoY);
                }
                // Reset chip immediately left of the "i" in the top-right corner.
                resetX = -1;
                if (infoText != null) {
                    resetX = infoX - 4 - 16;
                    resetY = infoY - 2;
                } else {
                    resetX = x + 5;
                    resetY = y + 4;
                }
                boolean overReset = mx >= resetX && mx < resetX + 16
                        && my >= resetY && my < resetY + 16;
                float resetLift = UiAnim.towards("hud:secrest:" + System.identityHashCode(this), overReset);
                StorageConfigScreen.this.drawResetIcon(m, resetX, resetY, resetLift);
                if (overReset) StorageConfigScreen.this.showInfoTip("Szekció alaphelyzete",
                        resetTip(true), resetX, resetY);
            }

            @Override public List<? extends Element> children() { return List.of(); }
            @Override public List<? extends Selectable> selectableChildren() { return List.of(); }

            /** True when the cursor sits on this card's "i" icon. */
            boolean overInfo(double mx, double my) {
                return infoX >= 0 && mx >= infoX && mx < infoX + 12 && my >= infoY && my < infoY + 12;
            }

            /** True when the cursor sits on this card's reset chip. */
            boolean overReset(double mx, double my) {
                return resetX >= 0 && mx >= resetX && mx < resetX + 16 && my >= resetY && my < resetY + 16;
            }

            @Override void clearInfoHover() { infoX = -1; resetX = -1; }

            @Override
            public boolean mouseClicked(double mx, double my, int b) {
                // Clicking the reset chip resets only with Shift held; it never
                // toggles or opens the section.
                if (overReset(mx, my)) {
                    if (Screen.hasShiftDown()) {
                        playClick();
                        resetSection(section);
                    }
                    return true;
                }
                // Clicking the "i" icon must not toggle or open the section.
                if (overInfo(mx, my)) return true;
                if (b != 0 || mx < cardX || mx >= cardX + cardW
                        || my < cardY || my >= cardY + cardH) {
                    return false;
                }
                // The bottom state band toggles the section; only the OPTIONS
                // label and the gear in the action band open its settings.
                if (my >= cardY + cardH - 3 - UiToggle.STATE_H) {
                    toggle.press();
                    return true;
                }
                int ay = UiCard.actionsY(cardY, cardH);
                if (my >= ay && my < ay + UiCard.ACTIONS_H) {
                    playClick();
                    enterSection(section);
                    return true;
                }
                return false;
            }
        }

        /**
         * Back bar at the top of an open section: arrow, "Back" and the section
         * name on the right. Clicking it returns to the section overview.
         */
        class BackEntry extends Entry {
            final SectionHeader target;
            private final Text backNode;
            private final String backLabel;
            private final int backW;
            private final Text titleNode;
            private final int titleW;
            private int cardX, cardY, cardW, cardH;
            private final String infoKey;
            private final String infoText;
            private int infoX = -1, infoY = -1;
            /** Rect of the section reset chip from the last paint; -1 when absent. */
            private int resetX = -1, resetY = -1;

            BackEntry(SectionHeader target) {
                this.target = target;
                this.backLabel = Translation.tr("Vissza");
                this.backNode = Text.literal(backLabel);
                this.backW = UiFont.width(StorageConfigScreen.this.textRenderer, backLabel);
                String title = Translation.tr(target.title);
                this.titleNode = Text.literal(title);
                this.titleW = UiFont.width(StorageConfigScreen.this.textRenderer, title);
                this.infoKey = target.title;
                this.infoText = HudHelp.findSection(target.title);
            }

            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                cardX = x;
                cardY = y;
                cardW = w;
                cardH = h;
                float hover = hov ? 1f : 0f;
                UiCard.frame(m, x, y, w, h, target.color, hover);

                int ax = x + 12;
                int ay = y + (h - 10) / 2;
                int arrow = UiTheme.fade(UiTheme.blend(UiTheme.blend(0xFFD6DBE0, target.color, 0.30f),
                        0xFFFFFFFF, 0.4f * hover));
                if (!GuiCompat.backGlyph(m, ax - 2, ay - 3, 16, 2.0f, arrow)) {
                    GuiCompat.fill(m, ax + 2, ay + 4, ax + 12, ay + 6, arrow);
                    GuiCompat.fill(m, ax, ay + 4, ax + 2, ay + 6, arrow);
                    GuiCompat.fill(m, ax + 2, ay + 2, ax + 4, ay + 4, arrow);
                    GuiCompat.fill(m, ax + 4, ay, ax + 6, ay + 2, arrow);
                    GuiCompat.fill(m, ax + 2, ay + 6, ax + 4, ay + 8, arrow);
                    GuiCompat.fill(m, ax + 4, ay + 8, ax + 6, ay + 10, arrow);
                }

                int ty = y + (h - 8) / 2;
                int textColor = UiTheme.fade(UiTheme.blend(UiTheme.textSecondary(), 0xFFFFFFFF, 0.55f * hover));
                GuiCompat.drawTextRaw(StorageConfigScreen.this.textRenderer, m, backNode,
                        x + 30, ty, textColor);
                int iconPad = infoText != null ? 36 : 22;
                int avail = w - 30 - backW - 24 - iconPad;
                if (titleW <= avail) {
                    GuiCompat.drawTextRaw(StorageConfigScreen.this.textRenderer, m, titleNode,
                            x + w - 12 - iconPad - titleW, ty,
                            UiTheme.fade(UiTheme.blend(UiTheme.textMuted(), target.color, 0.65f)));
                }
                infoX = -1;
                if (infoText != null) {
                    infoX = x + w - 12 - 10;
                    infoY = y + (h - 12) / 2;
                    boolean over = mx >= infoX && mx < infoX + 12 && my >= infoY && my < infoY + 12;
                    float lift = UiAnim.towards("hud:back:" + System.identityHashCode(this), over);
                    StorageConfigScreen.this.drawInfoIcon(m, infoX, infoY, lift);
                    if (over) StorageConfigScreen.this.showInfoTip(infoKey, infoText, infoX, infoY);
                }
                resetX = infoText != null ? infoX - 4 - 16 : x + w - 12 - 16;
                resetY = y + (h - 16) / 2;
                boolean overReset = mx >= resetX && mx < resetX + 16
                        && my >= resetY && my < resetY + 16;
                float resetLift = UiAnim.towards("hud:backrest:" + System.identityHashCode(this), overReset);
                StorageConfigScreen.this.drawResetIcon(m, resetX, resetY, resetLift);
                if (overReset) StorageConfigScreen.this.showInfoTip("Szekció alaphelyzete",
                        resetTip(true), resetX, resetY);
            }

            @Override public List<? extends Element> children() { return List.of(); }
            @Override public List<? extends Selectable> selectableChildren() { return List.of(); }

            /** True when the cursor sits on this bar's "i" icon. */
            boolean overInfo(double mx, double my) {
                return infoX >= 0 && mx >= infoX && mx < infoX + 12 && my >= infoY && my < infoY + 12;
            }

            /** True when the cursor sits on this bar's reset chip. */
            boolean overReset(double mx, double my) {
                return resetX >= 0 && mx >= resetX && mx < resetX + 16 && my >= resetY && my < resetY + 16;
            }

            @Override void clearInfoHover() { infoX = -1; resetX = -1; }

            @Override
            public boolean mouseClicked(double mx, double my, int b) {
                // Clicking the reset chip resets only with Shift held; it never
                // leaves the section.
                if (overReset(mx, my)) {
                    if (Screen.hasShiftDown()) {
                        playClick();
                        resetSection(target.section);
                    }
                    return true;
                }
                // Clicking the "i" icon must not leave the section.
                if (overInfo(mx, my)) return true;
                if (b == 0 && mx >= cardX && mx < cardX + cardW
                        && my >= cardY && my < cardY + cardH) {
                    playClick();
                    leaveSection();
                    return true;
                }
                return false;
            }
        }

        /**
         * Quiet note under a section: no controls, no hover, no reset.
         *
         * <p>A note is one card even when the sentence needs more than one line.
         * Two notes stacked read as two unrelated remarks; wrapping the same
         * sentence inside one card keeps it one thought, and the list only has
         * one card height, so the extra line lives inside the card instead of
         * asking the widget for a taller slot.</p>
         */
        class NoteEntry extends Entry {
            /** Lines of text, already split; a single-line note has one. */
            final List<String> lines;
            final int accent;

            NoteEntry(String msg, int accent) {
                this(List.of(msg), accent);
            }

            NoteEntry(List<String> lines, int accent) {
                this.lines = lines;
                this.accent = accent;
            }

            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                // Notes are cards too, just quieter: no badge, a thin accent
                // rule on the left and the same rounded edge as a setting.
                // A note may hold two lines, so it takes a smaller inset than a
                // setting row and uses the extra room for the second line.
                int gap = UiTheme.cardGap();
                int top = lines.size() > 1 ? 2 : Math.max(2, gap / 2);
                int body = Math.max(14, h - top * 2);
                UiDraw.card(m, x, y + top, w, body, UiCard.RADIUS,
                        UiTheme.fade(UiTheme.withAlpha(0xFF22262C, 0xD9)),
                        UiTheme.fade(UiTheme.withAlpha(0xFF1C2026, 0xD9)));
                UiDraw.outline(m, x, y + top, w, body, UiCard.RADIUS,
                        UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, 0x24)));
                int ruleH = Math.max(6, Math.min(16, body - 10));
                UiDraw.panel(m, x + 2, y + top + (body - ruleH) / 2, 3, ruleH, 2,
                        UiTheme.fade(UiTheme.withAlpha(accent, 0x80)));
                int lineH = 10;
                int block = lines.size() * lineH - 1;
                int ty = y + (h - block) / 2;
                for (String line : lines) {
                    GuiCompat.drawText(StorageConfigScreen.this.textRenderer, m,
                            Text.literal(fit(Translation.tr(line), w - 30)),
                            x + 13, ty, UiTheme.fade(UiTheme.textMuted()));
                    ty += lineH;
                }
            }

            @Override public List<? extends Element> children() { return List.of(); }
            @Override public List<? extends Selectable> selectableChildren() { return List.of(); }
        }

        /** Small coloured label above the rows of one section in the search results. */
        class SearchGroupEntry extends Entry {
            final SectionHeader target;
            private final Text label;
            private final int labelW;
            private final String infoKey;
            private final String infoText;
            private int infoX = -1, infoY = -1;
            /** Rect of the section reset chip from the last paint; -1 when absent. */
            private int resetX = -1, resetY = -1;

            SearchGroupEntry(SectionHeader target) {
                this.target = target;
                this.label = Text.literal(Translation.tr(target.title));
                this.labelW = UiFont.width(StorageConfigScreen.this.textRenderer, Translation.tr(target.title));
                this.infoKey = target.title;
                this.infoText = HudHelp.findSection(target.title);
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
                int ty = y + (h - 8) / 2;
                UiDraw.panel(m, x + 9, ty, 2, 8, 1,
                        UiTheme.fade(UiTheme.withAlpha(target.color, 0xC0)));
                GuiCompat.drawTextRaw(StorageConfigScreen.this.textRenderer, m, label,
                        x + UiRow.LEAD, ty,
                        UiTheme.fade(UiTheme.blend(UiTheme.textMuted(), target.color, 0.75f)));
                infoX = -1;
                if (infoText != null) {
                    infoX = x + UiRow.LEAD + labelW + 6 + 20;
                    infoY = y + (h - 12) / 2;
                    boolean over = mx >= infoX && mx < infoX + 12 && my >= infoY && my < infoY + 12;
                    float lift = UiAnim.towards("hud:group:" + System.identityHashCode(this), over);
                    StorageConfigScreen.this.drawInfoIcon(m, infoX, infoY, lift);
                    if (over) StorageConfigScreen.this.showInfoTip(infoKey, infoText, infoX, infoY);
                }
                resetX = infoText != null ? infoX - 4 - 16 : x + UiRow.LEAD + labelW + 6;
                resetY = y + (h - 16) / 2;
                boolean overReset = mx >= resetX && mx < resetX + 16
                        && my >= resetY && my < resetY + 16;
                float resetLift = UiAnim.towards("hud:grouprest:" + System.identityHashCode(this), overReset);
                StorageConfigScreen.this.drawResetIcon(m, resetX, resetY, resetLift);
                if (overReset) StorageConfigScreen.this.showInfoTip("Szekció alaphelyzete",
                        resetTip(true), resetX, resetY);
            }

            @Override public List<? extends Element> children() { return List.of(); }
            @Override public List<? extends Selectable> selectableChildren() { return List.of(); }
            @Override void clearInfoHover() { infoX = -1; resetX = -1; }

            /** True when the cursor sits on this group label's reset chip. */
            boolean overReset(double mx, double my) {
                return resetX >= 0 && mx >= resetX && mx < resetX + 16 && my >= resetY && my < resetY + 16;
            }

            @Override
            public boolean mouseClicked(double mx, double my, int b) {
                if (overReset(mx, my)) {
                    if (Screen.hasShiftDown()) {
                        playClick();
                        resetSection(target.section);
                    }
                    return true;
                }
                return false;
            }
        }

        // ---- category rows ----

        /** Cycles through the boss names the notifier watches. */
        class BossCycleRow extends RowEntry {
            private final UiButton cycle;

            BossCycleRow(StorageConfig c) {
                super("Boss Értesítő", "Kattintásra vált a figyelt boss.", TINT_BOSS);
                int bw = Math.max(48, Math.min(120, contentW() / 4));
                cycle = control(new UiButton(0, 0, bw, 18,
                        Text.literal(Translation.tr(c.selectedBossNotification)), () -> advance(c)), null);
                reset(d -> c.selectedBossNotification = d.selectedBossNotification);
            }

            /** Steps to the next boss name; kept out of the lambda so the button
             *  field is only read after it has been assigned. */
            private void advance(StorageConfig c) {
                int cur = 0;
                for (int idx = 0; idx < BOSS_CHOICES.length; idx++)
                    if (BOSS_CHOICES[idx].equals(c.selectedBossNotification)) { cur = idx; break; }
                c.selectedBossNotification = BOSS_CHOICES[(cur + 1) % BOSS_CHOICES.length];
                cycle.label(Translation.tr(c.selectedBossNotification));
                StorageConfigSaver.requestSave(c);
            }
        }

        /**
         * Ten slot chips in one segmented strip.
         *
         * <p>The chips are ordinary buttons so the list can route clicks to
         * them; only the gap is tightened, which is what makes them read as a
         * single control instead of ten separate plates.</p>
         */
        class HudSlotsRow extends RowEntry {
            HudSlotsRow(StorageConfig c) {
                super("HUD Slotok", "0 = offhand", TINT_SLOTS);
                gap(2);
                int chipW = Math.max(11, Math.min(20, (contentW() - 176) / 10));
                for (int i = 0; i < 10; i++) {
                    final int idx = i;
                    UiButton chip = new UiButton(0, 0, chipW, 18,
                            Text.literal(String.valueOf(idx)), () -> write(c, idx, !read(c, idx)));
                    chip.selected(read(c, idx));
                    chip.then(() -> chip.selected(read(c, idx)));
                    control(chip, null);
                }
                reset(d -> {
                    c.offhandSlotEnabled = d.offhandSlotEnabled;
                    if (d.hudSlotsEnabled != null)
                        System.arraycopy(d.hudSlotsEnabled, 0, c.hudSlotsEnabled, 0,
                                Math.min(d.hudSlotsEnabled.length, c.hudSlotsEnabled.length));
                });
            }

            private boolean read(StorageConfig c, int idx) {
                return idx == 0 ? c.offhandSlotEnabled : c.hudSlotsEnabled[idx - 1];
            }

            private void write(StorageConfig c, int idx, boolean value) {
                if (idx == 0) c.offhandSlotEnabled = value;
                else c.hudSlotsEnabled[idx - 1] = value;
                StorageConfigSaver.requestSave(c);
            }
        }

        /** A normal item preset: name, model data and both cooldowns. */
        class NormalItemEntry extends RowEntry {
            final StorageConfig.ItemPreset preset;

            NormalItemEntry(StorageConfig.ItemPreset p) {
                super(p.name, "CMD " + p.customModelData
                        + "  ·  Bal " + seconds(p.leftCD) + "s  ·  Jobb " + seconds(p.rightCD) + "s",
                        TINT_ITEM);
                this.preset = p;
                this.infoText = HudHelp.NORMAL_ITEM;
            }
        }

        /** A leveled preset, with a chevron that expands its levels. */
        class LeveledItemHeaderEntry extends RowEntry {
            final StorageConfig.LeveledItemPreset preset;
            private UiButton toggleBtn;
            private boolean expanded = false;

            LeveledItemHeaderEntry(StorageConfig.LeveledItemPreset p, ItemPresetListWidget parent) {
                super(p.name, "Fejleszthető  ·  CMD " + p.customModelData, TINT_LEVELED);
                this.preset = p;
                this.infoText = HudHelp.LEVELED_ITEM;
                toggleBtn = control(new UiButton(0, 0, 24, 18, Text.literal("►"), () -> {
                    expanded = !expanded;
                    toggleBtn.label(expanded ? "▼" : "►");
                    parent.toggleLevels(this, preset);
                }), null);
            }

            boolean isExpanded() { return expanded; }
        }

        /** One level under an expanded preset. */
        class LevelSubEntry extends RowEntry {
            final StorageConfig.ItemLevel level;

            LevelSubEntry(StorageConfig.ItemLevel l) {
                super("• " + l.levelNameIndicator,
                        "Bal " + seconds(l.leftCD) + "s (" + l.leftMana + "m)"
                                + "  ·  Jobb " + seconds(l.rightCD) + "s (" + l.rightMana + "m)",
                        TINT_LEVELED);
                this.level = l;
                this.infoText = HudHelp.LEVEL_SUB;
                this.indent = 16;
            }
        }
    }

    /** Seconds with one decimal, as the rows print cooldowns. */
    private static String seconds(int ticks) {
        return String.format(java.util.Locale.ROOT, "%.1f", ticks / 20.0f);
    }
}
