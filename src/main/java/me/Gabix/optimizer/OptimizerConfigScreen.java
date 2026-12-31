package me.Gabix.optimizer;

import me.Gabix.core.ConfigStore;
import me.Gabix.core.GuiCompat;
import me.Gabix.core.StorageConfig;
import me.Gabix.core.StorageConfigSaver;
import me.Gabix.core.Translation;
import me.Gabix.fireoverlay.screen.FireOverlayConfigScreen;
import me.Gabix.hud.StorageConfigScreen;
import me.Gabix.ui.ConfigScreenBase;
import me.Gabix.ui.ThemeScreen;
import me.Gabix.ui.UiAnim;
import me.Gabix.ui.UiButton;
import me.Gabix.ui.UiCard;
import me.Gabix.ui.UiDraw;
import me.Gabix.ui.UiFont;
import me.Gabix.ui.UiRow;
import me.Gabix.ui.UiSlider;
import me.Gabix.ui.UiTheme;
import me.Gabix.ui.UiToggle;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?}
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Element;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.ElementListWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * The optimizer's own settings screen: performance, visual effects and the
 * recorder.
 *
 * <p>These three tabs used to be part of the HUD mod's config screen. They now
 * live here because the settings only make sense next to the code that applies
 * them: the frame limiter, the culling, the chunk scheduler,
 * the motion blur shader and the H.264 encoder are all in this jar.</p>
 *
 * <p>The screen is opened two ways: with the optimizer's own key bind, or from
 * the HUD menu, which hands over its screen as {@code parent} so closing this
 * one returns there. The HUD opens {@link #open(Screen)} directly (both live in
 * the same jar).</p>
 */
public class OptimizerConfigScreen extends ConfigScreenBase {

    private enum Category {
        PERFORMANCE("Teljesítmény", 0xFFFF9040, "FPS, chunk, culling"),
        VISUAL("Vizuális", 0xFFD060FF, "Részecskék, világ, motion blur"),
        RECORDING("Felvétel", 0xFFFF5050, "Képernyőfelvétel");

        final String name;
        final int accent;
        final String description;

        Category(String name, int accent, String description) {
            this.name = name;
            this.accent = accent;
            this.description = description;
        }
    }

    /** Host HUD menu when these pages are embedded in its window; null standalone. */
    private StorageConfigScreen host;
    private Category currentCategory = Category.PERFORMANCE;
    /** Section card opened into its own settings view; null on the overview. */
    private StorageConfig.Section openSection;
    private ItemPresetListWidget listWidget;
    private TextFieldWidget searchField;
    /** Kept across category switches so the filter is not lost. */
    private String query = "";
    /** True once the opening fade has started, so a re-init does not replay it. */
    private boolean opened;
    public OptimizerConfigScreen(StorageConfig config, Screen parent) {
        super(Text.literal("MVP Optimizer"), config, parent);
    }

    /**
     * Opens the screen. Called reflectively from the HUD menu's jump button, so
     * the signature has to stay exactly {@code (Screen)}.
     */
    public static void open(Screen parent) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        client.setScreen(new OptimizerConfigScreen(ConfigStore.get(), parent));
    }

    @Override
    public void close() {
        StorageConfigSaver.saveNow(config);
        if (client != null && parent != null) {
            client.setScreen(parent);
        } else {
            super.close();
        }
    }

    // ------------------------------------------------------------------
    // Layout
    // ------------------------------------------------------------------
    // One rounded window holds a brand bar, a strip of category chips and the
    // list of cards. The HUD menu uses the same geometry, so the two screens
    // read as one program rather than two mods.

    protected int windowW() { return host != null ? host.windowW() : Math.max(340, Math.min(860, width - 16)); }
    protected int windowH() { return host != null ? host.windowH() : Math.max(180, height - 16); }
    protected int windowX() { return host != null ? host.windowX() : (width - windowW()) / 2; }
    protected int windowY() { return host != null ? host.windowY() : Math.max(4, (height - windowH()) / 2); }

    /** True on a short window, where the chrome gives way to the cards. */
    protected boolean tight() { return host != null ? host.tight() : windowH() < 330; }

    protected int contentX() { return host != null ? host.contentX() : windowX() + ROW_INSET + 10; }
    protected int contentW() { return host != null ? host.contentW() : windowW() - ROW_INSET - 20; }

    /** The banner card that carries the brand, the version and the status. */
    protected int heroY() { return host != null ? host.heroY() : windowY(); }
    protected int heroH() { return host != null ? host.heroH() : (tight() ? 46 : 58); }
    /** Vertical centre of the hero, used to seat the emblem and the texts. */
    protected int heroMid() { return host != null ? host.heroMid() : heroY() + heroH() / 2; }

    protected int stripY() { return host != null ? host.stripY() : heroY() + heroH() + 6; }
    protected int chipY() { return host != null ? host.chipY() : stripY(); }
    protected int chipH() { return host != null ? host.chipH() : (tight() ? 20 : 24); }
    /** First card slot, below the chip strip. */
    protected int listTop() { return host != null ? host.listTop() : chipY() + chipH() + 10; }

    /**
     * Search well, docked to the right end of the chip strip.
     *
     * <p>The hero belongs to the brand, so the search sits on the navigation
     * line instead: the chips take what they need from the left, the well the
     * last few pixels on the right, and neither can overlap the other.</p>
     */
    protected int searchW() { return host != null ? host.searchW() : Math.max(96, Math.min(170, contentW() / 4)); }
    protected int searchX() { return host != null ? host.searchX() : contentX() + contentW() - searchW(); }
    protected int searchY() { return host != null ? host.searchY() : chipY() + (chipH() - 20) / 2; }
    protected int searchH() { return host != null ? host.searchH() : 20; }

    protected int footerH() { return host != null ? host.footerH() : (tight() ? 32 : 40); }
    protected int footerY() { return host != null ? host.footerY() : windowY() + windowH() - footerH(); }
    protected int footerButtonY() { return host != null ? host.footerButtonY() : footerY() + (footerH() - 22) / 2; }
    protected int listBottom() { return host != null ? host.listBottom() : Math.max(listTop() + 50, footerY() - 8); }

    /**
     * Chips in the strip: the three pages, then the appearance link.
     *
     * <p>The appearance entry is a jump to another screen rather than a page
     * of this one, so it never takes the active style - the same rule as the
     * HUD menu, which also links to a theme screen.</p>
     */
    private int chipCount() { return Category.values().length + 1; }
    private int chipThemeIndex() { return chipCount() - 1; }

    private String chipLabel(int index) {
        Category[] cats = Category.values();
        return index < cats.length ? Translation.tr(cats[index].name) : Translation.tr("Megjelenés");
    }

    /**
     * Width of one chip.
     *
     * <p>The strip stops short of the search well, and on a small window that
     * is not enough room for every label at its natural size. The budget is
     * shared evenly instead, so the last chip never falls off the end - a
     * hidden navigation target is worse than a shortened label.</p>
     */
    private int chipWidth(int index) {
        if (chipIcons()) return chipH() + 20;
        int n = Math.max(1, chipCount());
        int available = Math.max(60, searchX() - 8 - contentX());
        int per = Math.max(52, (available - (n - 1) * CHIP_GAP) / n);
        return Math.min(UiFont.width(textRenderer, chipLabel(index)) + 40, per);
    }

    /**
     * True when the strip is too narrow for the labels.
     *
     * <p>Every page has to stay reachable, so once the fair share of the strip
     * cannot hold the longest label the chips become square icon plates: a
     * column of half-words reads as a bug, a row of icons reads as a choice.</p>
     */
    private boolean chipIcons() {
        int n = Math.max(1, chipCount());
        int available = Math.max(60, searchX() - 8 - contentX());
        int per = Math.max(52, (available - (n - 1) * CHIP_GAP) / n);
        for (int i = 0; i < n; i++) {
            if (UiFont.width(textRenderer, chipLabel(i)) > per - 36) return true;
        }
        return false;
    }

    private int chipX(int index) {
        int x = contentX();
        for (int i = 0; i < index; i++) x += chipWidth(i) + CHIP_GAP;
        return x;
    }

    @Override
    protected void init() {
        // Embedded in the HUD menu the host owns the widgets; a preset button
        // calling clearAndInit() only has to refresh these rows.
        if (host != null) {
            if (listWidget != null) listWidget.refreshRows();
            return;
        }
        if (!opened) {
            opened = true;
            UiAnim.beginOpen();
        }

        // Re-entering this screen from the theme screen calls init again on the
        // same instance, so the previous widgets have to go or they would be
        // drawn and clicked twice.
        this.clearChildren();

        listWidget = new ItemPresetListWidget(config, currentCategory);
        addDrawableChild(listWidget);

        // The well behind the field is painted by drawWindow, so the widget only
        // contributes the text and the caret, inset past the magnifier.
        searchField = new TextFieldWidget(textRenderer, searchX() + 22, searchY() + 6, searchW() - 32, 10,
                Text.literal(Translation.tr("Keresés")));
        searchField.setDrawsBackground(false);
        searchField.setEditableColor(UiTheme.textPrimary());
        searchField.setUneditableColor(UiTheme.textMuted());
        searchField.setPlaceholder(Text.literal(Translation.tr("Keresés a beállítások között…")));
        searchField.setMaxLength(48);
        searchField.setChangedListener(text -> {
            query = text == null ? "" : text;
            if (listWidget != null) listWidget.setQuery(query);
        });
        addDrawableChild(searchField);
        if (!query.isEmpty()) {
            searchField.setText(query);
            listWidget.setQuery(query);
        }

        int closeW = Math.min(112, Math.max(72, contentW() / 5));
        addDrawableChild(UiButton.of(contentX() + contentW() - closeW, footerButtonY(), closeW, 22, "Bezárás",
                () -> { StorageConfigSaver.saveNow(config); close(); }).primary(true));
    }

    // ------------------------------------------------------------------
    // Embedded mode: the HUD menu shows these pages in its own window
    // ------------------------------------------------------------------

    /**
     * Builds this screen's list for the HUD menu and returns the widget so the
     * host can register it as a child. Geometry methods delegate to the host,
     * which owns the window chrome (hero, strip, search, footer).
     */
    public ElementListWidget<?> embed(StorageConfigScreen host, String category) {
        this.host = host;
        this.width = host.hostWidth();
        this.height = host.hostHeight();
        this.client = host.hostClient();
        this.textRenderer = host.hostFont();
        this.currentCategory = Category.valueOf(category);
        this.opened = true;
        this.listWidget = new ItemPresetListWidget(config, this.currentCategory);
        return this.listWidget;
    }

    /** Applies the host's search field text to the embedded list. */
    public void embedSetQuery(String value) {
        query = value == null ? "" : value;
        if (listWidget != null) listWidget.setQuery(query);
    }

    /** Leaves an open section; false when the overview is already showing. */
    public boolean embedLeaveSection() {
        if (listWidget == null || openSection == null) return false;
        listWidget.leaveSection();
        return true;
    }

    public boolean embedHasOpenSection() { return openSection != null; }

    //? if >=1.20 {
    /*public void embedDrawInfoTooltip(DrawContext m) {
        drawInfoTooltip(m);
    }
    *///?} else {
    public void embedDrawInfoTooltip(MatrixStack m) {
        drawInfoTooltip(m);
    }
    //?}

    private void switchCategory(Category cat) {
        boolean same = currentCategory == cat;
        if (same && openSection == null) return;
        currentCategory = cat;
        openSection = null;
        this.clearAndInit();
    }

    /** Escape leaves an open section card before it closes the screen. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && openSection != null && listWidget != null) {
            listWidget.leaveSection();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /**
     * Hero banner, search well and the footer hairline.
     *
     * <p>There is no window plate any more: the chips, the cards and the hero
     * float directly on the dimmed world, which is what makes the menu read as
     * an overlay instead of a form in a box. The hero is the one panel that
     * carries an identity, so it is painted with the same card surface as the
     * rows below it and an accent bloom behind the emblem.</p>
     */
    //? if >=1.20 {
    /*private void drawWindow(DrawContext m) {
    *///?} else {
    private void drawWindow(MatrixStack m) {
    //?}
        drawHeroCard(m);
        drawSearchWell(m, searchField != null && searchField.isFocused());

        // Footer meta: the build and the three supported versions, small and
        // quiet, the way a version string sits under a settings window.
        String meta = "MVP Optimizer  v" + gameVersion() + "   " + SUPPORTED_VERSIONS;
        int closeW = Math.min(112, Math.max(72, contentW() / 5));
        drawFooterMeta(m, Text.literal(fit(meta, contentW() - 8 - closeW - 16)));

        // Submit the background pass before the widgets are drawn. The list
        // enables its scissor at the start of its own render, and on 1.20
        // anything still buffered at that moment would be submitted inside
        // that rectangle.
        GuiCompat.flush(m);
    }

    //? if >=1.20 {
    /*@Override
    public void render(DrawContext m, int mx, int my, float d) {
    *///?} else {
    @Override
    public void render(MatrixStack m, int mx, int my, float d) {
    //?}
        // Screen.render only draws the widgets; the scrim, the window plate and
        // the chrome are painted here so the plate sits under the widgets and
        // vanilla's textured backdrop never shines through it.
        drawBackdrop(m);
        drawWindow(m);
        super.render(m, mx, my, d);
        drawStrip(m, mx, my);
        drawHeader(m);
        drawInfoTooltip(m);
    }

    /**
     * The category strip under the header.
     *
     * <p>It replaces the old left rail: the window is wider than it is tall, so
     * navigation moves to the top line and the cards get the full width of the
     * plate. The appearance entry is a jump to the theme screen, so it keeps a
     * quiet outline instead of the active fill.</p>
     */
    //? if >=1.20 {
    /*private void drawStrip(DrawContext m, int mx, int my) {
    *///?} else {
    private void drawStrip(MatrixStack m, int mx, int my) {
    //?}
        Category[] cats = Category.values();
        int limit = searchX() - 8;
        int drawn = 0;
        for (int i = 0; i < chipCount(); i++) {
            int x = chipX(i);
            int w = chipWidth(i);
            if (x + w > limit) break;
            drawn++;
            boolean active = i < cats.length && cats[i] == currentCategory;
            drawChip(m, x, chipY(), w, chipLabel(i), active,
                    hit(mx, my, x, chipY(), w, chipH()), "chip:" + i,
                    i < cats.length ? cats[i].accent : UiTheme.accent(), i);
        }

    }

    /** One chip in the strip: rounded plate, glyph, label and an accent dot. */
    //? if >=1.20 {
    /*private void drawChip(DrawContext m, int x, int y, int w, String label, boolean active,
                          boolean hovered, String key, int accent, int kind) {
    *///?} else {
    private void drawChip(MatrixStack m, int x, int y, int w, String label, boolean active,
                          boolean hovered, String key, int accent, int kind) {
    //?}
        int h = chipH();
        float hover = UiAnim.towards(key, hovered);

        if (active) {
            UiDraw.panel(m, x, y, w, h, h / 2, UiTheme.fade(UiTheme.accentSoft(0x3C)));
            UiDraw.outline(m, x, y, w, h, h / 2, UiTheme.fade(UiTheme.accentAlpha(0x4A)));
        } else if (hover > 0.01f) {
            UiDraw.panel(m, x, y, w, h, h / 2,
                    UiTheme.withAlpha(0xFFFFFF, (int) (0x0E * hover * UiAnim.appear())));
            UiDraw.outline(m, x, y, w, h, h / 2,
                    UiTheme.withAlpha(0xFFFFFF, (int) (0x14 * hover * UiAnim.appear())));
        } else {
            UiDraw.panel(m, x, y, w, h, h / 2, UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, 0x06)));
            UiDraw.outline(m, x, y, w, h, h / 2, UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, 0x0C)));
        }

        int iconColor = active ? accent : UiTheme.blend(UiTheme.textMuted(), UiTheme.textPrimary(), hover);
        boolean icons = chipIcons();
        drawChipIcon(m, icons ? x + (w - 8) / 2 : x + 8, y + h / 2 - 4, kind, UiTheme.fade(iconColor));
        if (icons) return;

        int color = active ? UiTheme.textPrimary()
                : UiTheme.blend(UiTheme.textSecondary(), UiTheme.textPrimary(), hover);
        String shown = fit(Translation.tr(label), w - 36);
        int tw = UiFont.width(textRenderer, shown);
        GuiCompat.drawText(textRenderer, m, Text.literal(shown),
                x + (w - tw) / 2, y + (h - 9) / 2, UiTheme.fade(color));

        if (active) {
            UiDraw.panel(m, x + w - 10, y + h / 2 - 2, 4, 4, 2, UiTheme.fade(accent));
        }
    }

    /**
     * Icons for the strip, one per page: a meter, a sparkle, a record dot and
     * the four-dot theme mark.
     */
    //? if >=1.20 {
    /*private void drawChipIcon(DrawContext m, int x, int y, int kind, int color) {
    *///?} else {
    private void drawChipIcon(MatrixStack m, int x, int y, int kind, int color) {
    //?}
        if (kind == 0) {
            // Rising bars: the performance page.
            UiDraw.panel(m, x, y + 5, 2, 3, 1, color);
            UiDraw.panel(m, x + 3, y + 3, 2, 5, 1, color);
            UiDraw.panel(m, x + 6, y, 2, 8, 1, color);
        } else if (kind == 1) {
            // A diamond: the visuals page.
            GuiCompat.fill(m, x + 3, y, x + 5, y + 1, color);
            GuiCompat.fill(m, x + 2, y + 1, x + 6, y + 2, color);
            GuiCompat.fill(m, x + 1, y + 2, x + 7, y + 4, color);
            GuiCompat.fill(m, x + 2, y + 4, x + 6, y + 5, color);
            GuiCompat.fill(m, x + 3, y + 5, x + 5, y + 6, color);
        } else if (kind == 2) {
            // A filled dot: the recording page.
            UiDraw.panel(m, x + 1, y + 1, 6, 6, 3, color);
        } else {
            // Four dots: the appearance page.
            UiDraw.panel(m, x, y, 3, 3, 1, color);
            UiDraw.panel(m, x + 5, y, 3, 3, 1, color);
            UiDraw.panel(m, x, y + 5, 3, 3, 1, color);
            UiDraw.panel(m, x + 5, y + 5, 3, 3, 1, color);
        }
    }

    /** Three stacked lines: the "list of settings" glyph used by both menus. */
    //? if >=1.20 {
    /*private void drawGlyph(DrawContext m, int x, int y, int color) {
    *///?} else {
    private void drawGlyph(MatrixStack m, int x, int y, int color) {
    //?}
        GuiCompat.fill(m, x, y, x + 7, y + 1, color);
        GuiCompat.fill(m, x, y + 3, x + 5, y + 4, color);
        GuiCompat.fill(m, x, y + 6, x + 7, y + 7, color);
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

        // Emblem: an accent plate with the initial, the wordmark beside it.
        UiDraw.panel(m, ex, ey, em, em, 8, UiTheme.fade(UiTheme.accentSoft(0x44)));
        UiDraw.outline(m, ex, ey, em, em, 8, UiTheme.fade(UiTheme.accentAlpha(0x70)));
        GuiCompat.drawCenteredText(textRenderer, m, Text.literal("M"), ex + em / 2, ey + em / 2 - 4,
                UiTheme.fade(0xFFFFFFFF));

        int tx = ex + em + 9;
        int ty = tight() ? hy + 13 : hy + 15;
        GuiCompat.drawText(textRenderer, m, Text.literal("MVP "), tx, ty,
                UiTheme.fade(UiTheme.textPrimary()));
        int mvpW = UiFont.width(textRenderer, "MVP ");
        GuiCompat.drawText(textRenderer, m, Text.literal("Optimizer"), tx + mvpW, ty,
                UiTheme.fade(UiTheme.accent()));

        // Version pill, then the supported builds beside it: both describe the
        // build, so they belong on the same line.
        String version = "v" + gameVersion();
        int pillW = UiFont.width(textRenderer, version) + 16;
        int pillX = tx + mvpW + UiFont.width(textRenderer, "Optimizer") + 8;
        int pillY = ty - 2;
        int rightLimit = hx + hw - 12;
        if (pillX + pillW < rightLimit - 60) {
            UiDraw.panel(m, pillX, pillY, pillW, 14, 7,
                    UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, 0x0E)));
            UiDraw.outline(m, pillX, pillY, pillW, 14, 7,
                    UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, 0x12)));
            GuiCompat.drawText(textRenderer, m, Text.literal(version), pillX + 8, pillY + 3,
                    UiTheme.fade(UiTheme.textSecondary()));

            int supX = pillX + pillW + 8;
            GuiCompat.drawText(textRenderer, m,
                    Text.literal(fit(SUPPORTED_VERSIONS, rightLimit - supX - 8)), supX, pillY + 3,
                    UiTheme.fade(UiTheme.textMuted()));
        }

        // Status on the right: an accent dot for the live mod, then the count.
        String count = (listWidget == null ? 0 : listWidget.entryCount()) + " " + Translation.tr("sor");
        int cw = UiFont.width(textRenderer, count);
        int cx = hx + hw - 12 - cw;
        int cy = hy + hh / 2 - 4;
        if (cx > pillX + pillW + 40) {
            UiDraw.panel(m, cx - 12, cy, 5, 5, 3, UiTheme.fade(UiTheme.accent()));
            GuiCompat.drawText(textRenderer, m, Text.literal(count), cx, cy,
                    UiTheme.fade(UiTheme.textSecondary()));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Widgets first: a slider or a button under the cursor has to win over
        // the navigation that happens to be drawn behind it.
        if (super.mouseClicked(mouseX, mouseY, button)) return true;

        if (button == 0) {
            Category[] cats = Category.values();
            int limit = searchX() - 8;

            // Chips in the strip, in the same order drawStrip paints them.
            for (int i = 0; i < chipCount(); i++) {
                int x = chipX(i);
                int w = chipWidth(i);
                if (x + w > limit) break;
                if (!hit(mouseX, mouseY, x, chipY(), w, chipH())) continue;
                if (i < cats.length) {
                    switchCategory(cats[i]);
                } else {
                    if (client != null) client.setScreen(new ThemeScreen(config, this));
                }
                return true;
            }
            // Clicking the well outside the text focuses the field.
            if (hit(mouseX, mouseY, searchX(), searchY(), searchW(), searchH()) && searchField != null) {
                searchField.setFocused(true);
                return true;
            }
        }
        return false;
    }

    /** Recording key name and start/stop access for the recording tab. */
    static final class RecordingKeyNames {
        private RecordingKeyNames() {
        }

        static String primary() {
            var binding = me.Gabix.recording.RecordingMod.getRecordKey();
            if (binding != null) {
                String name = binding.getBoundKeyLocalizedText().getString();
                if (name != null && !name.isEmpty()) return name;
            }
            return "F9";
        }

        static void toggle() {
            me.Gabix.recording.RecordingMod.toggleNow();
        }
    }
    private void applyMaxPerformance(StorageConfig c) {
        applyMaxPerformanceValues(c);
        notifyPreset("§b§l[MVP] §r§aMax teljesítmény beállítás alkalmazva.");
        clearAndInit();
    }

    /**
     * Everything the safe preset does, plus the settings that change what the
     * player sees.
     *
     * <p>This is the "I want the number, whatever it costs" button: the sky is
     * skipped, distant players and named entities disappear, nametags stop at
     * 24 blocks, the HUD loses its text shadow and the post-process motion blur
     * is switched off. Every value has its own entry and its own reset, so it
     * is one click back.</p>
     */
    private void applyExtremePerformance(StorageConfig c) {
        applyMaxPerformanceValues(c);

        c.entityCullDistance = 48;
        c.blockEntityCullDistance = 48;
        c.playerCulling = true;
        c.cullNamedEntities = true;
        c.nametagCulling = true;
        c.nametagCullDistance = 24;
        c.particleCullDistance = 32;
        c.hideSky = true;
        c.hideBlockBreakingParticles = true;
        c.hudTextShadow = false;
        c.waterFogDisabled = true;

        // A full-screen post pass costs a full-screen read and write per frame.
        // It is also the only thing in the mod that can smear a moving frame.
        c.motionBlurEnabled = false;
        me.Gabix.motionblur.MotionBlurMod.setEnabled(false);

        notifyPreset("§b§l[MVP] §r§cExtrém beállítás: a látvány jelentősen változik.");
        clearAndInit();
    }

    private void notifyPreset(String message) {
        if (client != null && client.player != null) {
            client.player.sendMessage(Text.literal(message), false);
        }
    }

    private void applyMaxPerformanceValues(StorageConfig c) {
        c.unlimitedFps = true;
        c.vsyncEnabled = false;

        c.entityCulling = true;
        c.entityCullDistance = 64;
        c.blockEntityCulling = true;
        c.blockEntityCullDistance = 64;
        c.particleCulling = true;
        c.particleCullDistance = 48;

        c.chunkLoadOptimization = true;
        c.chunkOcclusionCulling = true;
        c.chunkDistancePriority = true;
        c.chunkLodEnabled = false;
        c.chunkUploadLimit = 8;
        c.smoothFramePacing = true;

        // Cosmetic only, but it forces per-chunk colour and blend state changes
        // while chunks stream in, which is exactly when frames are tightest.
        c.chunkFadeInEnabled = false;

        c.hideWeather = true;
        c.hideClouds = true;
    }

    /**
     * A row switch. The two label arguments are kept so the hundred call sites do
     * not have to change, but the switch now draws its own state as a slider pill
     * instead of the words {@code BE}/{@code KI}.
     */
    private static ButtonWidget toggleButton(int w, BooleanSupplier getter,
                                             Consumer<Boolean> setter,
                                             String onLabel, String offLabel) {
        return new UiToggle(w, getter, setter);
    }

    private static ButtonWidget actionButton(int w, String label, Runnable action) {
        return UiButton.of(0, 0, w, 18, label, action);
    }

    private class ItemPresetListWidget extends ElementListWidget<ItemPresetListWidget.Entry> {

        ItemPresetListWidget(StorageConfig config, Category cat) {
            super(OptimizerConfigScreen.this.client, OptimizerConfigScreen.this.width,
                    OptimizerConfigScreen.this.height, listTop(),
                    listBottom(), UiTheme.rowHeight());
            // The window plate is already behind the rows; the widget's own
            // dark rectangle would cut a hard edge across the rounded window.
            setRenderBackground(false);
            // The widget also paints the dirt texture above and below itself,
            // which covered the header, the footer and the rail of the plate.
            setRenderHorizontalShadows(false);
            rebuild();
        }

        /**
         * Fills the list for the current category and search text.
         *
         * <p>An empty result still gets a row, otherwise a search with no hits
         * shows a blank rectangle and the window looks broken.</p>
         */
        private void rebuild() {
            clearEntries();
            this.section = null;
            buildEntries(OptimizerConfigScreen.this.config, OptimizerConfigScreen.this.currentCategory);
            boolean anyContent = false;
            for (Entry e : children()) {
                if (openSection == null) {
                    if (e instanceof SectionHeader) { anyContent = true; break; }
                } else if (!(e instanceof SectionHeader) && !(e instanceof BackEntry)) {
                    anyContent = true; break;
                }
            }
            if (!anyContent) {
                super.addEntry(new EmptyEntry(filter.isEmpty()
                        ? (openSection != null
                                ? "Ebben a szekcióban nincs beállítás."
                                : "Ebben a kategóriában nincs beállítás.")
                        : "Nincs találat: " + filter));
            }
        }

        /** Row label of the section currently being filled, used by the search filter. */
        private SectionHeader section;
        /** True while every row is built once for a section-wide reset. */
        private boolean collecting;
        /** Lower-cased search text; empty shows everything. */
        private String filter = "";

        /**
         * Adds a row, dropping it when its section does not match the search.
         *
         * <p>Filtering here rather than after the build keeps section headers
         * honest: a header whose rows were all filtered out would otherwise sit
         * alone on an empty list. The check runs on the header itself, and every
         * following row inherits the decision.</p>
         *
         * <p>Not named {@code addEntry}: {@code EntryListWidget.addEntry} is
         * generic over {@code E}, and an override with our concrete {@code Entry}
         * does not line up with it, so the build calls this helper instead.</p>
         */
        private void addRow(Entry entry) {
            if (collecting) {
                if (entry instanceof SectionHeader header) {
                    this.section = header;
                    return;
                }
                if (entry instanceof BaseEntry be) {
                    if (be.section == null) be.section = this.section;
                    super.addEntry(entry);
                }
                return;
            }
            if (entry instanceof SectionHeader header) {
                this.section = header;
                if (openSection != null) {
                    // Inside a section the header is replaced by a back bar
                    // and every other section's rows are dropped below.
                    if (header.section == openSection) super.addEntry(new BackEntry(header));
                    return;
                }
                // The overview lists section cards only; clicking one opens
                // its settings.
                if (!sectionMatches(header.title)) return;
                super.addEntry(entry);
                return;
            }
            if (openSection == null) return;
            if (this.section == null || this.section.section != openSection) return;
            if (!sectionMatches(this.section.title)) return;
            if (entry instanceof BaseEntry be && be.section == null) be.section = this.section;
            super.addEntry(entry);
        }

        private boolean sectionMatches(String title) {
            if (filter.isEmpty()) return true;
            Category cat = OptimizerConfigScreen.this.currentCategory;
            return contains(cat.name, filter)
                    || contains(cat.description, filter)
                    || contains(title, filter);
        }

        private static boolean contains(String haystack, String needle) {
            return haystack != null && haystack.toLowerCase(java.util.Locale.ROOT)
                    .contains(needle.toLowerCase(java.util.Locale.ROOT));
        }

        /** Applies a search query, rebuilding the list so only matching sections stay. */
        void setQuery(String query) {
            String next = query == null ? "" : query.trim();
            if (next.equals(this.filter)) return;
            this.filter = next;
            rebuild();
            scrollPx = 0;
        }

        /** Opens a section card, showing only the settings inside it. */
        void enterSection(StorageConfig.Section sec) {
            if (sec == null || sec == openSection) return;
            openSection = sec;
            resetGrid();
        }

        /** Leaves the open section and returns to the section overview. */
        void leaveSection() {
            if (openSection == null) return;
            openSection = null;
            resetGrid();
        }

        private void resetGrid() {
            rebuild();
            scrollPx = 0;
            draggingBar = false;
            gridHovered = -1;
        }

        int entryCount() {
            return children().size();
        }

        private void buildEntries(StorageConfig config, Category cat) {
            switch (cat) {
                case PERFORMANCE -> {
                    addRow(new SectionHeader("Inaktív ablak", 0xFFFFA040, StorageConfig.Section.INACTIVE_WINDOW));
                    addRow(new NoRenderInactiveEntry(config));
                    addRow(new MuteOnInactiveEntry(config));
                    addRow(new PauseChunkLoadingOnInactiveEntry(config));
                    if (hudPresent()) {
                        addRow(new PauseHudOnInactiveEntry(config));
                    }
                    addRow(new SectionHeader("FPS Limit", 0xFFFF6060, StorageConfig.Section.FPS_LIMIT));
                    addRow(new FpsLimitEntry(config));
                    addRow(new FpsLimitImmediateEntry(config));
                    addRow(new PerfPresetEntry(config));
                    addRow(new SectionHeader("Culling", 0xFF55AA55, StorageConfig.Section.CULLING));
                    addRow(new EntityCullingEntry(config));
                    addRow(new PlayerCullingEntry(config));
                    addRow(new CullNamedEntry(config));
                    addRow(new NametagCullingEntry(config));
                    addRow(new BlockEntityCullingEntry(config));
                    addRow(new ParticleCullingEntry(config));
                    addRow(new HintEntry("§8A távoli entitások kimaradnak a renderelésből."));
                    addRow(new SectionHeader("Ég", 0xFFE8C86A, StorageConfig.Section.SKY));
                    addRow(new HideWeatherEntry(config));
                    addRow(new HideCloudsEntry(config));
                    addRow(new HideSkyEntry(config));
                    addRow(new HideRenderEdgeEntry(config));
                    addRow(new SectionHeader("Chunk optimalizálás", 0xFF60FF60, StorageConfig.Section.CHUNK_OPTIMIZATION));
                    addRow(new ChunkOptimizeEntry(config));
                    addRow(new ChunkBudgetEntry(config));
                    addRow(new ChunkUploadLimitEntry(config));
                    addRow(new ChunkDistancePriorityEntry(config));
                    addRow(new ChunkOcclusionEntry(config));
                    addRow(new ChunkLodEntry(config));
                    addRow(new SectionHeader("Chunk fade-in", 0xFF80FFFF, StorageConfig.Section.CHUNK_FADE));
                    addRow(new ChunkFadeEntry(config));
                    addRow(new ChunkFadeDurationEntry(config));
                    addRow(new ChunkFadeSkipToggleEntry(config));
                    addRow(new ChunkFadeSkipEntry(config));
                }
                case VISUAL -> {
                    addRow(new SectionHeader("Részecskék", 0xFFD060FF, StorageConfig.Section.PARTICLES));
                    addRow(new HideBlockBreakingParticlesEntry(config));
                    addRow(new HideAllParticlesEntry(config));
                    addRow(new SectionHeader("Világ", 0xFFFF8040, StorageConfig.Section.WORLD));
                    addRow(new WaterFogEntry(config));
                    addRow(new FireOverlayEntry(config));
                    addRow(new SectionHeader("Motion blur", 0xFF60C0FF, StorageConfig.Section.MOTION_BLUR));
                    addRow(new MotionBlurEntry(config));
                    addRow(new MotionBlurStrengthEntry(config));
                    addRow(new HintEntry("§8Erősség: kisebb = alig látszik, nagyobb = erősebben elkenődik. Alap: 0.70 (közepes)."));
                    addRow(new MotionBlurSamplesEntry(config));
                    addRow(new HintEntry("§8Minták: több = simább, de lassabb. kevesebb = gyorsabb, szaggatottabb. Alap: 7."));
                    if (hudPresent()) {
                        addRow(new SectionHeader("HUD", 0xFF60C0FF, StorageConfig.Section.HUD_VISUAL));
                        addRow(new HudTextShadowEntry(config));
                        addRow(new HidePuaTitleSubtitleEntry(config));
                        addRow(new SectionHeader("Mana és sebzés", 0xFF40C0FF, StorageConfig.Section.STATS));
                        addRow(new BoxToggleEntry(config, "§bMana kijelzés",
                                () -> config.showMana, v -> config.showMana = v,
                                d -> config.showMana = d.showMana));
                        addRow(new BoxSliderEntry(config, "§bMana X", " px", 0, boxMaxX(),
                                c -> c.manaX, (c, v) -> c.manaX = v, d -> config.manaX = d.manaX));
                        addRow(new BoxSliderEntry(config, "§bMana Y", " px", 0, boxMaxY(),
                                c -> c.manaY, (c, v) -> c.manaY = v, d -> config.manaY = d.manaY));
                        addRow(new BoxSliderEntry(config, "§bMana méret", " %", 50, 300,
                                c -> Math.round(c.manaScale * 100.0f),
                                (c, v) -> c.manaScale = v / 100.0f,
                                d -> config.manaScale = d.manaScale));
                        addRow(new BoxToggleEntry(config, "§cSebzés kijelzés",
                                () -> config.showDamage, v -> config.showDamage = v,
                                d -> config.showDamage = d.showDamage));
                        addRow(new BoxSliderEntry(config, "§cSebzés X", " px", 0, boxMaxX(),
                                c -> c.damageX, (c, v) -> c.damageX = v, d -> config.damageX = d.damageX));
                        addRow(new BoxSliderEntry(config, "§cSebzés Y", " px", 0, boxMaxY(),
                                c -> c.damageY, (c, v) -> c.damageY = v, d -> config.damageY = d.damageY));
                        addRow(new BoxSliderEntry(config, "§cSebzés méret", " %", 50, 300,
                                c -> Math.round(c.damageScale * 100.0f),
                                (c, v) -> c.damageScale = v / 100.0f,
                                d -> config.damageScale = d.damageScale));
                        addRow(new HintEntry("§8A két boxot ez a mod rajzolja; az értékeket a HUD olvassa az actionbarról."));
                    }
                }
                case RECORDING -> {
                    addRow(new SectionHeader("Felvétel", 0xFFFF5050, StorageConfig.Section.RECORDING));
                    addRow(new RecordingKeyHintEntry());
                    addRow(new RecordingQualityEntry(config));
                    addRow(new RecordingFpsEntry(config));
                    addRow(new RecordingJpegEntry(config));
                    addRow(new RecordingIndicatorEntry(config));
                    addRow(new SectionHeader("Mentés", 0xFFFFA040, StorageConfig.Section.SAVING));
                    addRow(new RecordingFolderEntry(config));
                    addRow(new RecordingOpenFolderEntry(config));
                    addRow(new RecordingStatusEntry(config));
                }
            }
        }
        private class RecordingKeyHintEntry extends BaseEntry {
            @Override boolean hasSubtitle() { return true; }
            RecordingKeyHintEntry() {
                setHelp("REC - ", OptimizerHelp.find("REC - "));
            }

            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA2222);
                label(m, "§c§lREC §r§7- §f" + RecordingKeyNames.primary(), x + 10, labelY(y, h));
                centerLabel(m, "start / stop", x + w / 2, y + UiCard.SUB_Y);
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
                label(m, "§cMinőség", x + 10, labelY(y, h));
                placeSlider(slider, x, y, w, h, 140, true); GuiCompat.renderWidget(slider, m, mx, my, d);
            }
        }

        private class RecordingFpsEntry extends BaseEntry {
            private final BoxSlider slider;
            RecordingFpsEntry(StorageConfig c) {
                slider = new BoxSlider(0, 0, 140, 18, c, " fps", 10, 120,
                        cc -> cc.recordingFps, (cc, v) -> cc.recordingFps = v);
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
                label(m, "§cKocka / másodperc", x + 10, labelY(y, h));
                placeSlider(slider, x, y, w, h, 140, true); GuiCompat.renderWidget(slider, m, mx, my, d);
            }
        }

        private class RecordingJpegEntry extends BaseEntry {
            private final BoxSlider slider;
            RecordingJpegEntry(StorageConfig c) {
                slider = new BoxSlider(0, 0, 140, 18, c, "%", 30, 100,
                        cc -> cc.recordingJpegQuality, (cc, v) -> cc.recordingJpegQuality = v);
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
                label(m, "§cKépminőség", x + 10, labelY(y, h));
                placeSlider(slider, x, y, w, h, 140, true); GuiCompat.renderWidget(slider, m, mx, my, d);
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
                label(m, "§cREC jelzés mutatása", x + 10, labelY(y, h));
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
            }
        }

        private class RecordingFolderEntry extends BaseEntry {
            private final TextFieldWidget field;
            RecordingFolderEntry(StorageConfig c) {
                field = new TextFieldWidget(OptimizerConfigScreen.this.textRenderer, 0, 0, 220, 16,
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
                label(m, "§cMappa", x + 10, labelY(y, h));
                int fw = Math.max(80, Math.min(220, w - 200));
                field.setWidth(fw);
                field.setX(takeRight(fw)); field.setY(controlY(y, h, field)); GuiCompat.renderWidget(field, m, mx, my, d);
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
                open = track(UiButton.of(0, 0, 130, 18, "§aMappa megnyitása", () -> {
                    java.io.File folder = me.Gabix.recording.RecordingMod.resolveFolder(c);
                    if (!folder.exists()) folder.mkdirs();
                    me.Gabix.recording.RecordingMod.openFolder(folder);
                }));
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA2222);
                label(m, "§cFelvételek", x + 10, labelY(y, h));
                int bw = Math.max(24, Math.min(130, w - 140));
                open.setWidth(bw); open.setX(takeRight(bw)); open.setY(controlY(y, h, open)); GuiCompat.renderWidget(open, m, mx, my, d);
            }
        }

        private class RecordingStatusEntry extends BaseEntry {
            private final ButtonWidget toggleBtn;
            RecordingStatusEntry(StorageConfig c) {
                toggleBtn = track(UiButton.of(0, 0, 130, 18, "§cIndítás / leállítás", () ->
                        RecordingKeyNames.toggle()));
                setHelp("Felvétel állapota", OptimizerHelp.find("Felvétel állapota"));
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
                label(m, status, x + 10, labelY(y, h));
                int bw = Math.max(24, Math.min(130, w - 140));
                toggleBtn.setWidth(bw); toggleBtn.setX(takeRight(bw)); toggleBtn.setY(controlY(y, h, toggleBtn)); GuiCompat.renderWidget(toggleBtn, m, mx, my, d);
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
                label(m, "§6NoRender inaktív ablaknál", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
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
                label(m, "§6Némítás inaktív ablaknál", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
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
                label(m, "§6Chunk mesh építés szüneteltetése inaktívkor", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class FpsLimitEntry extends BaseEntry {
            @Override boolean wide() { return true; }
            private final ButtonWidget toggle, minM, minP, secM, secP;
            private final TextFieldWidget field;
            FpsLimitEntry(StorageConfig c) {
                toggle = track(toggleButton(36,
                        () -> c.fpsLimitOnInactive, v -> { c.fpsLimitOnInactive = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                minM = track(actionButton(16, "-", () -> { if (c.fpsLimitMinutes > 0) c.fpsLimitMinutes--; StorageConfigSaver.requestSave(c); }));
                minP = track(actionButton(16, "+", () -> { if (c.fpsLimitMinutes < 60) c.fpsLimitMinutes++; StorageConfigSaver.requestSave(c); }));
                secM = track(actionButton(16, "-", () -> { if (c.fpsLimitSeconds >= 5) c.fpsLimitSeconds -= 5; StorageConfigSaver.requestSave(c); }));
                secP = track(actionButton(16, "+", () -> { if (c.fpsLimitSeconds < 55) c.fpsLimitSeconds += 55; StorageConfigSaver.requestSave(c); }));

                field = new TextFieldWidget(OptimizerConfigScreen.this.textRenderer, 0, 0, 44, 16, Text.literal("FPS"));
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
                var cfg = OptimizerConfigScreen.this.config;
                fillBg(m, x, y, w, h, 0x44AA5500);
                label(m, "§6Auto FPS Limit idle", x + 10, labelY(y, h));
                // Only the narrowest rows lose the steppers: a full-width row
                // has room for the minutes, the seconds and the field.
                boolean compact = w < 300;
                minM.visible = !compact; minP.visible = !compact;
                secM.visible = !compact; secP.visible = !compact;
                if (compact) {
                    int fw = Math.max(24, Math.min(60, w - 180));
                    field.setWidth(fw);
                    field.setX(takeRight(fw));
                    field.setY(controlY(y, h, field));
                    GuiCompat.renderWidget(field, m, mx, my, d);
                } else {
                    field.setWidth(44);
                    int by = controlY(y, h, minM);
                    int bx = takeRight(172);
                    minM.setX(bx); minM.setY(by); GuiCompat.renderWidget(minM, m, mx, my, d);
                    GuiCompat.drawText(OptimizerConfigScreen.this.textRenderer, m, Text.literal(cfg.fpsLimitMinutes + "m"), bx + 19, by + 5, UiTheme.fade(0xFFFFFF55));
                    minP.setX(bx + 40); minP.setY(by); GuiCompat.renderWidget(minP, m, mx, my, d);
                    secM.setX(bx + 62); secM.setY(by); GuiCompat.renderWidget(secM, m, mx, my, d);
                    GuiCompat.drawText(OptimizerConfigScreen.this.textRenderer, m, Text.literal(cfg.fpsLimitSeconds + "s"), bx + 81, by + 5, UiTheme.fade(0xFFFFFF55));
                    secP.setX(bx + 104); secP.setY(by); GuiCompat.renderWidget(secP, m, mx, my, d);
                    field.setX(bx + 128); field.setY(by); GuiCompat.renderWidget(field, m, mx, my, d);
                }
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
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
                label(m, "§6FPS Limit azonnal inaktívkor", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class EntityCullingEntry extends BaseEntry {
            private final ButtonWidget toggle;
            private final BoxSlider slider;

            EntityCullingEntry(StorageConfig c) {
                toggle = track(toggleButton(50,
                        () -> c.entityCulling,
                        v -> { c.entityCulling = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                slider = new BoxSlider(0, 0, 120, 18, c, " blokk", 16, 128,
                        cc -> cc.entityCullDistance, (cc, v) -> cc.entityCullDistance = v);
                children.add(slider);
                selectables.add(slider);
                reset(d -> { c.entityCulling = d.entityCulling; c.entityCullDistance = d.entityCullDistance; });
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AAAA00);
                label(m, "§eTávoli entitások", x + 10, labelY(y, h));
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
                placeSlider(slider, x, y, w, h, 120, true); GuiCompat.renderWidget(slider, m, mx, my, d);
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

        private class ChunkUploadLimitEntry extends BaseEntry {
            private final ChunkUploadLimitSlider slider;

            ChunkUploadLimitEntry(StorageConfig c) {
                slider = new ChunkUploadLimitSlider(0, 0, 140, 18, c);
                children.add(slider);
                selectables.add(slider);
                reset(d -> c.chunkUploadLimit = d.chunkUploadLimit);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4460FF60);
                label(m, "§aChunk buffer feltöltés / frame", x + 10, labelY(y, h));
                placeSlider(slider, x, y, w, h, 140, true); GuiCompat.renderWidget(slider, m, mx, my, d);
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

        private class PlayerCullingEntry extends BaseEntry {
            private final ButtonWidget toggle;

            PlayerCullingEntry(StorageConfig c) {
                toggle = track(toggleButton(50,
                        () -> c.playerCulling,
                        v -> { c.playerCulling = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                reset(d -> c.playerCulling = d.playerCulling);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AAAA00);
                label(m, "§eTávoli játékosok is", x + 10, labelY(y, h));
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
            }
        }

        private class ParticleCullingEntry extends BaseEntry {
            private final ButtonWidget toggle;
            private final BoxSlider slider;

            ParticleCullingEntry(StorageConfig c) {
                toggle = track(toggleButton(50,
                        () -> c.particleCulling,
                        v -> { c.particleCulling = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                slider = new BoxSlider(0, 0, 120, 18, c, " blokk", 16, 128,
                        cc -> cc.particleCullDistance, (cc, v) -> cc.particleCullDistance = v);
                children.add(slider);
                selectables.add(slider);
                reset(d -> { c.particleCulling = d.particleCulling; c.particleCullDistance = d.particleCullDistance; });
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AAAA00);
                label(m, "§eTávoli részecskék", x + 10, labelY(y, h));
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
                placeSlider(slider, x, y, w, h, 120, true); GuiCompat.renderWidget(slider, m, mx, my, d);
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

        private class CullNamedEntry extends BaseEntry {
            private final ButtonWidget toggle;

            CullNamedEntry(StorageConfig c) {
                toggle = track(toggleButton(50,
                        () -> c.cullNamedEntities,
                        v -> { c.cullNamedEntities = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                reset(d -> c.cullNamedEntities = d.cullNamedEntities);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AAAA00);
                label(m, "§eMegnevezett entitások is", x + 10, labelY(y, h));
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
            }
        }

        private class NametagCullingEntry extends BaseEntry {
            private final ButtonWidget toggle;
            private final BoxSlider slider;

            NametagCullingEntry(StorageConfig c) {
                toggle = track(toggleButton(50,
                        () -> c.nametagCulling,
                        v -> { c.nametagCulling = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                slider = new BoxSlider(0, 0, 120, 18, c, " blokk", 16, 128,
                        cc -> cc.nametagCullDistance, (cc, v) -> cc.nametagCullDistance = v);
                children.add(slider);
                selectables.add(slider);
                reset(d -> { c.nametagCulling = d.nametagCulling; c.nametagCullDistance = d.nametagCullDistance; });
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AAAA00);
                label(m, "§eTávoli névtáblák", x + 10, labelY(y, h));
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
                placeSlider(slider, x, y, w, h, 120, true); GuiCompat.renderWidget(slider, m, mx, my, d);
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

        private class BlockEntityCullingEntry extends BaseEntry {
            private final ButtonWidget toggle;
            private final BoxSlider slider;

            BlockEntityCullingEntry(StorageConfig c) {
                toggle = track(toggleButton(50,
                        () -> c.blockEntityCulling,
                        v -> { c.blockEntityCulling = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                slider = new BoxSlider(0, 0, 120, 18, c, " blokk", 16, 128,
                        cc -> cc.blockEntityCullDistance, (cc, v) -> cc.blockEntityCullDistance = v);
                children.add(slider);
                selectables.add(slider);
                reset(d -> { c.blockEntityCulling = d.blockEntityCulling; c.blockEntityCullDistance = d.blockEntityCullDistance; });
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AAAA00);
                label(m, "§eTávoli blokk entitások", x + 10, labelY(y, h));
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
                placeSlider(slider, x, y, w, h, 120, true); GuiCompat.renderWidget(slider, m, mx, my, d);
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

        private class HideWeatherEntry extends BaseEntry {
            private final ButtonWidget toggle;

            HideWeatherEntry(StorageConfig c) {
                toggle = track(toggleButton(50,
                        () -> c.hideWeather,
                        v -> { c.hideWeather = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                reset(d -> c.hideWeather = d.hideWeather);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AAAA00);
                label(m, "§eEső / hó kikapcsolása", x + 10, labelY(y, h));
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
            }
        }

        private class PerfPresetEntry extends BaseEntry {
            private final ButtonWidget apply;
            private final ButtonWidget extreme;

            @Override protected boolean hasBar() { return false; }

            PerfPresetEntry(StorageConfig c) {
                apply = track(UiButton.of(0, 0, 150, 18, Translation.tr("§a§lMax teljesítmény"), () -> {
                    applyMaxPerformance(c);
                    StorageConfigSaver.saveNow(c);
                }));
                extreme = track(UiButton.of(0, 0, 90, 18, Translation.tr("§c§lExtrém"), () -> {
                    applyExtremePerformance(c);
                    StorageConfigSaver.saveNow(c);
                }));
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x5530C060);
                label(m, "§aElőbeállítás: a legnagyobb FPS-hez", x + 10, labelY(y, h));
                int total = Math.min(246, Math.max(90, w - 160));
                int ew = Math.max(36, Math.min(90, total * 90 / 246));
                int aw = Math.max(40, total - ew - 6);
                int bx = takeRight(ew + 6 + aw);
                extreme.setWidth(ew); extreme.setX(bx); extreme.setY(controlY(y, h, extreme));
                GuiCompat.renderWidget(extreme, m, mx, my, d);
                apply.setWidth(aw); apply.setX(bx + ew + 6); apply.setY(controlY(y, h, apply));
                GuiCompat.renderWidget(apply, m, mx, my, d);
            }
        }

        private class WaterFogEntry extends BaseEntry {
            private final ButtonWidget btn;

            WaterFogEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.waterFogDisabled,
                        v -> { c.waterFogDisabled = v; StorageConfigSaver.requestSave(c); },
                        "§aKI", "§cBE"));
                reset(d -> c.waterFogDisabled = d.waterFogDisabled);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4400AACC);
                label(m, "§bVíz alatti köd kikapcsolása", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class HideCloudsEntry extends BaseEntry {
            private final ButtonWidget toggle;

            HideCloudsEntry(StorageConfig c) {
                toggle = track(toggleButton(50,
                        () -> c.hideClouds,
                        v -> { c.hideClouds = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                reset(d -> c.hideClouds = d.hideClouds);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AAAA00);
                label(m, "§eFelhők kikapcsolása", x + 10, labelY(y, h));
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
            }
        }

        private class HideSkyEntry extends BaseEntry {
            private final ButtonWidget toggle;

            HideSkyEntry(StorageConfig c) {
                toggle = track(toggleButton(50,
                        () -> c.hideSky,
                        v -> { c.hideSky = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                reset(d -> c.hideSky = d.hideSky);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AAAA00);
                label(m, "§eÉg kikapcsolása (üres látkép)", x + 10, labelY(y, h));
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
            }
        }

        private class HideRenderEdgeEntry extends BaseEntry {
            private final ButtonWidget toggle;

            HideRenderEdgeEntry(StorageConfig c) {
                toggle = track(toggleButton(50,
                        () -> c.hideRenderEdge,
                        v -> { c.hideRenderEdge = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                reset(d -> c.hideRenderEdge = d.hideRenderEdge);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x4430B0C0);
                label(m, "§bLátótávolság-határ ködbe olvasztása", x + 10, labelY(y, h));
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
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
                label(m, "§aChunk betöltés optimalizálás", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class ChunkBudgetEntry extends BaseEntry {
            @Override boolean wide() { return true; }
            private final BoxSlider slider;
            ChunkBudgetEntry(StorageConfig c) {
                slider = new BoxSlider(0, 0, 220, 18, c, " chunk/frame", 1, 8,
                        cc -> cc.chunkBuildBudget, (cc, v) -> cc.chunkBuildBudget = v);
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
                label(m, "§eChunk build budget / frame", x + 10, labelY(y, h));
                placeSlider(slider, x, y, w, h, 220, false); GuiCompat.renderWidget(slider, m, mx, my, d);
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
                label(m, "§eTávolság prioritás (közeli chunk előbb)", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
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
                label(m, "§eOcclusion culling (teljesen takart chunkok)", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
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
                label(m, "§eLOD: távoli chunk rebuild ritkítás", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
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
                label(m, "§bChunk fade-in", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class ChunkFadeDurationEntry extends BaseEntry {
            @Override boolean wide() { return true; }
            private final BoxSlider slider;
            ChunkFadeDurationEntry(StorageConfig c) {
                slider = new BoxSlider(0, 0, 220, 18, c, " ms", 50, 1000,
                        cc -> cc.chunkFadeInDurationMs, (cc, v) -> cc.chunkFadeInDurationMs = v);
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
                label(m, "§bFade időtartam", x + 10, labelY(y, h));
                placeSlider(slider, x, y, w, h, 220, false); GuiCompat.renderWidget(slider, m, mx, my, d);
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
                label(m, "§bKezdeti fade kihagyása", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class ChunkFadeSkipEntry extends BaseEntry {
            @Override boolean wide() { return true; }
            private final BoxSlider slider;
            ChunkFadeSkipEntry(StorageConfig c) {
                slider = new BoxSlider(0, 0, 220, 18, c, " ms", 0, 500,
                        cc -> cc.chunkFadeInSkipMs, (cc, v) -> cc.chunkFadeInSkipMs = v);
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
                label(m, "§bKihagyás hossza", x + 10, labelY(y, h));
                placeSlider(slider, x, y, w, h, 220, false); GuiCompat.renderWidget(slider, m, mx, my, d);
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
                label(m, "§6Block Break részecskék", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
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
                label(m, "§c§lMINDEN PARTICLE KIKAPCSOLÁSA", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class FireOverlayEntry extends BaseEntry {
            private final ButtonWidget toggle, cfgBtn;
            FireOverlayEntry(StorageConfig c) {
                toggle = track(toggleButton(36,
                        () -> c.hideFireOverlay, v -> { c.hideFireOverlay = v; StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                cfgBtn = track(UiButton.of(0, 0, 80, 18, Translation.tr("§eBeállítás"), () -> {
                    if (OptimizerConfigScreen.this.client != null)
                        OptimizerConfigScreen.this.client.setScreen(
                                new FireOverlayConfigScreen(c, OptimizerConfigScreen.this));
                }));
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
                label(m, "§cTűz Overlay", x + 10, labelY(y, h));
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
                int bw = Math.max(24, Math.min(80, w - 160));
                cfgBtn.setWidth(bw); cfgBtn.setX(takeRight(bw)); cfgBtn.setY(controlY(y, h, cfgBtn)); GuiCompat.renderWidget(cfgBtn, m, mx, my, d);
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
                label(m, "§5Motion Blur", x + 10, labelY(y, h));
                stateButton(toggle, x, y, w, h); GuiCompat.renderWidget(toggle, m, mx, my, d);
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
                label(m, "§5Erősség", x + 10, labelY(y, h));
                placeSlider(slider, x, y, w, h, 140, true); GuiCompat.renderWidget(slider, m, mx, my, d);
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
                label(m, "§5Minták száma", x + 10, labelY(y, h));
                placeSlider(slider, x, y, w, h, 140, true); GuiCompat.renderWidget(slider, m, mx, my, d);
            }
        }

        abstract static class Entry extends ElementListWidget.Entry<Entry> {
            /** Clears any remembered "i" hit box when the entry scrolls out of view. */
            void clearInfoHover() {}
        }

        abstract class BaseEntry extends Entry {
            protected final List<Element> children = new ArrayList<>();
            protected final List<Selectable> selectables = new ArrayList<>();
            /** Restores this row's config fields to their defaults; null = no reset chip. */
            private Runnable resetAction;

            /** Eased hover this row sees, set by the list widget before it is painted. */
            protected float hover;

            /** Section tint of the row, remembered for the accent pill. */
            private int cardTint;

            /** Section card this row belongs to; null outside a section. */
            SectionHeader section;

            /** Plain title of this row and its help text, refreshed on every paint. */
            private String infoKey;
            private String infoText;
            /** True when the row supplies its own help (dynamic titles). */
            private boolean helpFixed;

            /** Pins the row's help so a dynamic label does not clear it. */
            protected void setHelp(String key, String text) {
                this.infoKey = key;
                this.infoText = text;
                this.helpFixed = true;
            }
            /** Rect of the "i" icon from the last paint; -1 when the row has no icon. */
            private int infoX = -1, infoY = -1;

            /** Right edge of the next control in the row's control strip. */
            private int rowRight;

            /** False while the owning section card is switched off. */
            protected boolean sectionOn() {
                return section == null
                        || OptimizerConfigScreen.this.config.isSectionEnabled(section.section);
            }

            /** True when the row owns a switch. */
            protected boolean hasState() {
                for (Element e : children) if (e instanceof UiToggle) return true;
                return false;
            }

            /** True when anything besides a switch lives in the row. */
            protected boolean hasBar() {
                for (Element e : children) if (!(e instanceof UiToggle)) return true;
                return false;
            }

            /** True when the row carries a second, muted line under its title. */
            boolean hasSubtitle() { return false; }

            /** Height of the card's header in the old grid layout. */
            protected int headerH() { return hasSubtitle() ? UiCard.HEADER_SUB_H : UiCard.HEADER_H; }

            /** Height of this card in the grid; unused inside an open section. */
            int cardHeight() {
                return cardRatioH();
            }

            /** Top of the action band in the old card layout. */
            protected int bandTop(int y, int h, boolean state) {
                return y + h - 1 - UiCard.BAND_H - (state ? UiToggle.STATE_H : 0);
            }

            /** Vertical centre of a control of the given height inside the row. */
            protected int controlY(int y, int h, net.minecraft.client.gui.widget.ClickableWidget widget) {
                return y + (h - widget.getHeight()) / 2;
            }

            /** Vertical position of small text in the row's second line. */
            protected int bandTextY(int y, int h) {
                return UiRow.subY(y, h, hasSubtitle());
            }

            /** Vertical position of a row's title. */
            protected int labelY(int y, int h) {
                return UiRow.titleY(y, h, hasSubtitle());
            }

            /** Reserves space at the right of the row and returns the left edge of the slot. */
            protected int takeRight(int width) {
                int x = rowRight - width;
                rowRight = x - 6;
                return x;
            }

            /** Places a switch compactly on the right; other buttons right-align too. */
            protected void stateButton(ButtonWidget b, int x, int y, int w, int h) {
                if (b instanceof UiToggle t) {
                    t.setWidth(UiToggle.WIDTH);
                    t.setX(takeRight(UiToggle.WIDTH));
                    t.setY(y + (h - t.getHeight()) / 2);
                } else {
                    b.setX(takeRight(b.getWidth()));
                    b.setY(controlY(y, h, b));
                }
            }

            /** True when the row needs the whole width; every row has it now. */
            boolean wide() { return false; }

            /** Sizes a slider to the row and places it in the right-aligned control strip. */
            protected void placeSlider(net.minecraft.client.gui.widget.ClickableWidget sl,
                                       int x, int y, int w, int h, int natural, boolean right) {
                int sw = Math.max(24, Math.min(natural, w - UiRow.LEAD - 90));
                sl.setWidth(sw);
                sl.setX(takeRight(sw));
                sl.setY(controlY(y, h, sl));
            }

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
                    StorageConfigSaver.requestSave(OptimizerConfigScreen.this.config);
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

            /** Row rect from the last paint, for the row-wide click. */
            private int rowX, rowY, rowW, rowH;

            /** A row with a single switch can be clicked anywhere. */
            @Override
            public boolean mouseClicked(double mx, double my, int b) {
                if (!sectionOn()) return false;
                // Clicking the "i" icon must not flip the switch behind it.
                if (overInfo(mx, my)) return true;
                if (super.mouseClicked(mx, my, b)) return true;
                if (b == 0 && children.size() == 1 && children.get(0) instanceof UiToggle t
                        && mx >= rowX && mx < rowX + rowW
                        && my >= rowY && my < rowY + rowH) {
                    t.press();
                    return true;
                }
                return false;
            }

            //? if >=1.20 {
            /*protected void fillBg(DrawContext m, int x, int y, int w, int h, int color) {
            *///?} else {
            protected void fillBg(MatrixStack m, int x, int y, int w, int h, int color) {
            //?}
                rowX = x;
                rowY = y;
                rowW = w;
                rowH = h;
                rowRight = x + w - UiRow.RIGHT;
                cardTint = color;
                UiRow.frame(m, x, y, w, h, color, hover);
                UiRow.accent(m, x, y, h, color);
            }

            /** Space taken by the controls, so the title stops before them. */
            private int controlReserve() {
                int total = 0;
                for (Element e : children) {
                    int cw;
                    if (e instanceof UiToggle) cw = UiToggle.WIDTH;
                    else if (e instanceof net.minecraft.client.gui.widget.ClickableWidget c) cw = c.getWidth();
                    else continue;
                    total += cw + 6;
                }
                return total;
            }

            /** Draws a row text line, trimmed with dots to the row's text area. */
            //? if >=1.20 {
            /*private void rowText(DrawContext m, String text, int x, int y, int color) {
            *///?} else {
            private void rowText(MatrixStack m, String text, int x, int y, int color) {
            //?}
                int avail = rowX + rowW - UiRow.RIGHT - controlReserve() - 8 - x;
                // Keep the title clear of the reset chip and "i" icon left of the controls.
                if (infoText != null) avail -= hasReset() && sectionOn() ? 30 : 10;
                if (avail <= 4) return;
                String shown = UiFont.fit(OptimizerConfigScreen.this.textRenderer, text, avail);
                GuiCompat.drawTextRaw(OptimizerConfigScreen.this.textRenderer, m,
                        Text.literal(shown), x, y, color);
            }

            //? if >=1.20 {
            /*protected void label(DrawContext m, String t, int x, int y, int c) {
            *///?} else {
            protected void label(MatrixStack m, String t, int x, int y, int c) {
            //?}
                int titleY = UiRow.titleY(rowY, rowH, hasSubtitle());
                int subY = UiRow.subY(rowY, rowH, hasSubtitle());
                if (rowW > 0 && x <= rowX + 12 && y == titleY) {
                    if (!helpFixed) {
                        infoKey = soften(t);
                        infoText = OptimizerHelp.find(infoKey);
                    }
                    int col = UiTheme.fade(UiTheme.blend(UiTheme.textPrimary(), 0xFFFFFFFF, 0.35f * hover));
                    rowText(m, soften(Translation.tr(t)), rowX + UiRow.LEAD, titleY, col);
                    return;
                }
                if (rowW > 0 && x <= rowX + 12 && y == subY) {
                    rowText(m, soften(Translation.tr(t)), rowX + UiRow.LEAD, subY,
                            UiTheme.fade(c));
                    return;
                }
                GuiCompat.drawText(OptimizerConfigScreen.this.textRenderer, m,
                        Text.literal(trim(soften(t), x)), x, y, c);
            }

            //? if >=1.20 {
            /*protected void centerLabel(DrawContext m, String t, int cx, int y) {
            *///?} else {
            protected void centerLabel(MatrixStack m, String t, int cx, int y) {
            //?}
                int subY = UiRow.subY(rowY, rowH, hasSubtitle());
                rowText(m, soften(Translation.tr(t)), rowX + UiRow.LEAD, subY,
                        UiTheme.fade(UiTheme.textMuted()));
            }

            /** Trims a label so it can never run past the row edge. */
            private String trim(String text, int x) {
                if (rowW <= 0) return text;
                int width = rowX + rowW - 8 - x;
                if (width <= 0) return "";
                if (UiFont.width(OptimizerConfigScreen.this.textRenderer, text) <= width) return text;
                return UiFont.trim(OptimizerConfigScreen.this.textRenderer, text, Math.max(0, width - 10)) + "...";
            }
            //? if >=1.20 {
            /*protected void label(DrawContext m, String t, int x, int y) { label(m, t, x, y, UiTheme.textPrimary()); }
            *///?} else {
            protected void label(MatrixStack m, String t, int x, int y) { label(m, t, x, y, UiTheme.textPrimary()); }
            //?}

            /**
             * Drops the loud legacy colour codes from a row label.
             *
             * <p>Rows used to carry their own colours so each one could be picked
             * out of a wall of stripes. The row's accent pill and frame do that
             * job now, and the Minecraft palette next to the theme colours looked
             * borrowed from another program.</p>
             */
            protected static String soften(String text) {
                if (text == null) return "";
                StringBuilder sb = new StringBuilder(text.length());
                for (int i = 0; i < text.length(); i++) {
                    char ch = text.charAt(i);
                    if (ch == '\u00a7') { i++; continue; }
                    sb.append(ch);
                }
                return sb.toString();
            }

            /** Draws the row's "i" icon beside its controls and reports the hover. */
            //? if >=1.20 {
            /*void paintInfoIcon(DrawContext m, int mx, int my, int y, int h, boolean lit) {
            *///?} else {
            void paintInfoIcon(MatrixStack m, int mx, int my, int y, int h, boolean lit) {
            //?}
                infoX = -1;
                if (infoText == null) return;
                int left = Integer.MAX_VALUE;
                for (Element e : children) {
                    if (e instanceof ClickableWidget cw && cw.visible) left = Math.min(left, cw.getX());
                }
                infoX = left != Integer.MAX_VALUE
                        ? left - 16
                        : rowX + rowW - UiRow.RIGHT - 12;
                infoY = y + (h - 12) / 2;
                boolean over = lit && mx >= infoX && mx < infoX + 12 && my >= infoY && my < infoY + 12;
                float lift = UiAnim.towards("opt:info:" + System.identityHashCode(this), over);
                OptimizerConfigScreen.this.drawInfoIcon(m, infoX, infoY, lift);
                if (over) OptimizerConfigScreen.this.showInfoTip(infoKey, infoText, infoX, infoY);
            }

            /** True when the cursor sits on this row's "i" icon. */
            boolean overInfo(double mx, double my) {
                return infoX >= 0 && mx >= infoX && mx < infoX + 12 && my >= infoY && my < infoY + 12;
            }

            @Override void clearInfoHover() { infoX = -1; }
        }
        /** Section card: the section's name with its master ON/OFF switch. */
        class SectionHeader extends Entry {
            final String title;
            final int color;
            final StorageConfig.Section section;
            final UiToggle toggle;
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
                this.infoText = OptimizerHelp.find(title);
                this.toggle = new UiToggle(48,
                        () -> OptimizerConfigScreen.this.config.isSectionEnabled(section),
                        v -> {
                            OptimizerConfigScreen.this.config.setSectionEnabled(section, v);
                            StorageConfigSaver.requestSave(OptimizerConfigScreen.this.config);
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
                    float lift = UiAnim.towards("opt:sec:" + System.identityHashCode(this), over);
                    OptimizerConfigScreen.this.drawInfoIcon(m, infoX, infoY, lift);
                    if (over) OptimizerConfigScreen.this.showInfoTip(infoKey, infoText, infoX, infoY);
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
                paintResetChip(m, resetX, resetY, "opt:secrest:" + System.identityHashCode(this),
                        overReset, "Szekció alaphelyzete", resetTip(true));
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
                this.backNode = Text.literal(Translation.tr("Vissza"));
                this.backW = UiFont.width(OptimizerConfigScreen.this.textRenderer, Translation.tr("Vissza"));
                String title = Translation.tr(target.title);
                this.titleNode = Text.literal(title);
                this.titleW = UiFont.width(OptimizerConfigScreen.this.textRenderer, title);
                this.infoKey = target.title;
                this.infoText = OptimizerHelp.find(target.title);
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
                GuiCompat.drawTextRaw(OptimizerConfigScreen.this.textRenderer, m, backNode,
                        x + 30, ty, textColor);
                int iconPad = infoText != null ? 36 : 22;
                int avail = w - 30 - backW - 24 - iconPad;
                if (titleW <= avail) {
                    GuiCompat.drawTextRaw(OptimizerConfigScreen.this.textRenderer, m, titleNode,
                            x + w - 12 - iconPad - titleW, ty,
                            UiTheme.fade(UiTheme.blend(UiTheme.textMuted(), target.color, 0.65f)));
                }
                infoX = -1;
                if (infoText != null) {
                    infoX = x + w - 12 - 10;
                    infoY = y + (h - 12) / 2;
                    boolean over = mx >= infoX && mx < infoX + 12 && my >= infoY && my < infoY + 12;
                    float lift = UiAnim.towards("opt:back:" + System.identityHashCode(this), over);
                    OptimizerConfigScreen.this.drawInfoIcon(m, infoX, infoY, lift);
                    if (over) OptimizerConfigScreen.this.showInfoTip(infoKey, infoText, infoX, infoY);
                }
                resetX = infoText != null ? infoX - 4 - 16 : x + w - 12 - 16;
                resetY = y + (h - 16) / 2;
                boolean overReset = mx >= resetX && mx < resetX + 16
                        && my >= resetY && my < resetY + 16;
                paintResetChip(m, resetX, resetY, "opt:backrest:" + System.identityHashCode(this),
                        overReset, "Szekció alaphelyzete", resetTip(true));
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
                GuiCompat.drawCenteredText(OptimizerConfigScreen.this.textRenderer, m,
                        Text.literal(Translation.tr(msg)), x + w / 2, y + h / 2 - 4, UiTheme.textMuted());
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
                UiDraw.panel(m, x, y, w, Math.max(6, h - 2), UiTheme.RADIUS_CARD,
                        UiTheme.fade(UiTheme.hintPlate()));
                UiDraw.panel(m, x, y, 2, Math.max(2, h - 2), 1,
                        UiTheme.fade(UiTheme.withAlpha(UiTheme.textMuted(), 0x55)));
                String hint = msg.replace("§8", "").replace("§7", "").replace("§o", "");                 GuiCompat.drawText(OptimizerConfigScreen.this.textRenderer, m,                         Text.literal(OptimizerConfigScreen.this.fit(hint, w - 20)),                         x + 10, y + (h - 9) / 2, UiTheme.fade(UiTheme.textMuted()));
            }
            @Override public List<? extends Element> children() { return List.of(); }
            @Override public List<? extends Selectable> selectableChildren() { return List.of(); }
        }

        /** Slider range: the whole window, so either box can be parked anywhere. */
        private int boxMaxX() { return Math.max(200, OptimizerConfigScreen.this.width - 80); }

        private int boxMaxY() { return Math.max(120, OptimizerConfigScreen.this.height - 16); }

        /** The HUD mod keeps these four switches, so they only show when it is there. */
        private boolean hudPresent() {
            try {
                return net.fabricmc.loader.api.FabricLoader.getInstance()
                        .isModLoaded("mvp");
            } catch (Throwable ignored) {
                return false;
            }
        }

        // ---------------------------------------------------------------
        // Mana and damage boxes
        // ---------------------------------------------------------------
        // The boxes themselves are drawn by me.Gabix.hudstat.StatHudRenderer;
        // these rows only move and resize them. The values arrive from the HUD
        // mod, so the whole section is hidden without it.

        /** A switch for one of the two boxes. */
        private class BoxToggleEntry extends BaseEntry {
            private final String text;
            private final ButtonWidget btn;

            BoxToggleEntry(StorageConfig c, String text,
                           BooleanSupplier getter, Consumer<Boolean> setter,
                           Consumer<StorageConfig> restore) {
                this.text = text;
                btn = track(toggleButton(50, getter,
                        v -> { setter.accept(v); StorageConfigSaver.requestSave(c); }, "§aBE", "§cKI"));
                reset(restore);
            }

            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44226C8F);
                label(m, text, x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        /** One row for an X, Y or size slider of either box. */
        private class BoxSliderEntry extends BaseEntry {
            private final String text;
            private final BoxSlider slider;

            BoxSliderEntry(StorageConfig c, String text, String unit, int min, int max,
                           BoxSlider.Getter getter, BoxSlider.Setter setter,
                           Consumer<StorageConfig> restore) {
                this.text = text;
                slider = new BoxSlider(0, 0, 140, 18, c, unit, min, max, getter, setter);
                children.add(slider);
                selectables.add(slider);
                reset(restore);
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
                fillBg(m, x, y, w, h, 0x44226C8F);
                label(m, text, x + 10, labelY(y, h));
                placeSlider(slider, x, y, w, h, 140, true); GuiCompat.renderWidget(slider, m, mx, my, d);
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
                label(m, "§6HUD renderelés szüneteltetése inaktívkor", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        private class HudTextShadowEntry extends BaseEntry {
            private final ButtonWidget btn;

            HudTextShadowEntry(StorageConfig c) {
                btn = track(toggleButton(50,
                        () -> c.hudTextShadow,
                        v -> { c.hudTextShadow = v; StorageConfigSaver.requestSave(c); },
                        "§aBE", "§cKI"));
                reset(d -> c.hudTextShadow = d.hudTextShadow);
            }
            //? if >=1.20 {
            /*@Override
            public void render(DrawContext m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            *///?} else {
            @Override
            public void render(MatrixStack m, int i, int y, int x, int w, int h, int mx, int my, boolean hov, float d) {
            //?}
                fillBg(m, x, y, w, h, 0x44AA5500);
                label(m, "§6HUD szöveg árnyék", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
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
                label(m, "§dSzerver HUD effektek (PUA) elrejtése a title-ből és subtitle-ből", x + 10, labelY(y, h));
                stateButton(btn, x, y, w, h); GuiCompat.renderWidget(btn, m, mx, my, d);
            }
        }

        Entry getHoveredEntry(double x, double y) { return getEntryAtPosition(x, y); }
        int getLeft()   { return left; }
        int getRight()  { return right; }
        int getTop()    { return top; }
        int getBottom() { return bottom; }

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
        /** True while the custom scrollbar thumb is held by the cursor. */
        private boolean draggingBar;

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

        /** Height of one card. */
        private int cardSlotH() { return tight() ? 50 : 56; }

        /** Height of a section card; like every grid card it follows the 4:3 ratio. */
        private int sectionH() { return cardRatioH(); }

        /** Height of the back bar shown at the top of an open section. */
        private int backH() { return 30; }

        /** Height of a full-width row that is not a card, like a hint. */
        private int bandH(Entry e) {
            if (e instanceof HintEntry) return tight() ? 24 : 28;
            if (e instanceof EmptyEntry) return 34;
            if (e instanceof BaseEntry be) return be.cardHeight();
            return cardSlotH();
        }

        /**
         * Places every entry.
         *
         * <p>Cards form equal columns of 3:4 tiles; a band with fewer cards than
         * columns is centred, so a short row still reads as a deliberate row of
         * tiles. A hint, an empty notice or the back bar takes the whole width
         * and starts a new band, which is what keeps the groups visually apart
         * without any extra chrome.</p>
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
            if (openSection != null) {
                // Inside a section the settings read as a list of full-width
                // rows: back bar first, then one compact row per setting.
                int rh = UiRow.height();
                for (int i = 0; i < n; i++) {
                    Entry e = children().get(i);
                    int eh;
                    if (e instanceof BackEntry) {
                        eh = backH();
                    } else if (e instanceof HintEntry || e instanceof EmptyEntry) {
                        eh = bandH(e);
                    } else {
                        eh = rh;
                    }
                    gx[i] = contentX();
                    gy[i] = y;
                    gw[i] = contentW();
                    gh[i] = eh;
                    y += eh + (e instanceof BackEntry ? 8 : UiRow.GAP);
                }
                gridExtent = y - listTop();
                clampScrollPx();
                return;
            }
            for (int i = 0; i < n; ) {
                Entry e = children().get(i);
                boolean full = e instanceof HintEntry || e instanceof EmptyEntry
                        || e instanceof BackEntry;
                if (full) {
                    gx[i] = contentX();
                    gy[i] = y;
                    gw[i] = contentW();
                    gh[i] = e instanceof BackEntry ? backH() : bandH(e);
                    y += gh[i] + 8;
                    i++;
                    continue;
                }
                int len = 0;
                while (i + len < n) {
                    Entry k = children().get(i + len);
                    if (k instanceof HintEntry || k instanceof EmptyEntry || k instanceof BackEntry) break;
                    len++;
                }
                int rowH = 0;
                for (int c = 0; c < len; c++) {
                    Entry k = children().get(i + c);
                    rowH = Math.max(rowH, k instanceof BaseEntry be ? be.cardHeight()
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

        /** Reset chip immediately left of the card's info icon, or in the left gutter. */
        private int[] resetRect(int index) {
            int y = gy[index] - (int) Math.round(scrollPx);
            Entry e = index >= 0 && index < children().size() ? children().get(index) : null;
            if (e instanceof BaseEntry be && be.infoX >= 0) {
                return new int[]{be.infoX - 4 - 16, be.infoY - 2};
            }
            return new int[]{gx[index] + gw[index] - UiRow.RIGHT - 16, y + (gh[index] - 16) / 2};
        }

        private BaseEntry resetAt(double mx, double my) {
            Entry e = gridEntryAt(mx, my);
            if (!(e instanceof BaseEntry be) || !be.hasReset() || !be.sectionOn()) return null;
            int[] r = resetRect(children().indexOf(e));
            return mx >= r[0] && mx < r[0] + 16 && my >= r[1] && my < r[1] + 16 ? be : null;
        }

        // ------------------------------------------------------------------
        // Scrollbar
        // ------------------------------------------------------------------

        private int barX() { return contentX() + contentW() + 8; }

        private int barTop() { return listTop() + 2; }

        private int barHeight() { return Math.max(0, listBottom() - listTop() - 4); }

        private int thumbHeight() {
            int h = barHeight();
            double max = gridMax();
            return (int) Math.min(h, Math.max(18, Math.round((double) h * h / (h + max))));
        }

        private int thumbTop() {
            int h = barHeight();
            return barTop() + (int) Math.round((h - thumbHeight()) * scrollFraction());
        }

        /** 0 at the top, 1 at the bottom; 0 when nothing scrolls. */
        private double scrollFraction() {
            double max = gridMax();
            return max <= 0 ? 0 : Math.max(0, Math.min(1, scrollPx / max));
        }

        private boolean barHit(double mx, double my) {
            return mx >= barX() - 3 && mx < barX() + 9
                    && my >= barTop() && my < barTop() + barHeight();
        }

        /** Puts the thumb under the cursor while it is dragged. */
        private void dragBar(double my) {
            int h = barHeight();
            int thumb = thumbHeight();
            double frac = (my - barTop() - thumb / 2.0) / Math.max(1, h - thumb);
            scrollPx = Math.max(0, Math.min(1, frac)) * gridMax();
        }

        //? if >=1.20 {
        /*private void drawBar(DrawContext m, int mx, int my) {
        *///?} else {
        private void drawBar(MatrixStack m, int mx, int my) {
        //?}
            if (gridMax() <= 0.5) return;
            int h = barHeight();
            if (h < 24) return;
            int x = barX();
            int thumbH = thumbHeight();
            int ty = thumbTop();
            float lift = UiAnim.towards("opt:bar", barHit(mx, my));

            UiDraw.panel(m, x, barTop(), 6, h, 3, UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, 0x08)));
            int col = UiTheme.blend(0xFF323A49, UiTheme.accent() & 0xFFFFFF, 0.22f + 0.55f * lift);
            UiDraw.panel(m, x, ty, 6, thumbH, 3,
                    UiTheme.fade(UiTheme.withAlpha(col, 0xB8 + (int) (0x40 * lift))));
            UiDraw.panel(m, x + 2, ty + 2, 2, Math.max(2, thumbH - 4), 1,
                    UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, 0x2A)));
        }

        // The vanilla render paints the dirt background around the list and then
        // clips the rows to the list bounds. Neither is wanted: the plate is
        // already behind the rows. Only the cards are drawn here, clipped to the
        // window so they can never spill over the footer.
        //? if >=1.20 {
        /*@Override
        public void render(DrawContext m, int mx, int my, float d) {
            GuiCompat.enableScissor(m, windowX(), listTop(), windowX() + windowW(), listBottom());
            renderGrid(m, mx, my, d);
            GuiCompat.disableScissor(m);
        }
        *///?} else {
        @Override
        public void render(MatrixStack m, int mx, int my, float d) {
            GuiCompat.enableScissor(m, windowX(), listTop(), windowX() + windowW(), listBottom());
            renderGrid(m, mx, my, d);
            GuiCompat.disableScissor(m);
        }
        //?}

        //? if >=1.20 {
        /*private void renderGrid(DrawContext m, int mx, int my, float d) {
        *///?} else {
        private void renderGrid(MatrixStack m, int mx, int my, float d) {
        //?}
            OptimizerConfigScreen.this.infoTipTitle = null;
            OptimizerConfigScreen.this.infoTipText = null;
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
                boolean off = e instanceof BaseEntry be && !be.sectionOn();
                if (e instanceof BaseEntry be) be.hover = i == gridHovered && !off ? 1f : 0f;
                e.render(m, i, y, gx[i], gw[i], gh[i], mx, my, i == gridHovered && !off, d);
                if (e instanceof BaseEntry be) {
                    be.paintInfoIcon(m, mx, my, y, gh[i], i == gridHovered);
                }
                if (off) GuiCompat.fill(m, gx[i], y, gx[i] + gw[i], y + gh[i], 0x80000000);
            }
            drawBar(m, mx, my);
            renderResetChips(m, mx, my);
        }

        /**
         * Shared reset chip: a 16x16 rounded plate with a clockwise circular
         * arrow, used on setting rows, section cards and the back bar.
         */
        //? if >=1.20 {
        /*private void paintResetChip(DrawContext m, int x, int y, String key, boolean over,
                String tipTitle, String tipText) {
        *///?} else {
        private void paintResetChip(MatrixStack m, int x, int y, String key, boolean over,
                String tipTitle, String tipText) {
        //?}
            float hover = UiAnim.towards(key, over);
            float lift = hover;
            int plate = UiTheme.blend(0xFF1A1F29, UiTheme.accent() & 0xFFFFFF, 0.85f * lift);
            UiDraw.panel(m, x, y, 16, 16, 4, UiTheme.withAlpha(plate, 0xC8));
            UiDraw.outline(m, x, y, 16, 16, 4,
                    UiTheme.withAlpha(0xFFFFFF, (int) (0x16 + 0x30 * lift)));
            int glyph = UiTheme.withAlpha(lift > 0.5f ? 0xFFFFFFFF : UiTheme.textSecondary(),
                    (int) (0xFF * (0.55f + 0.45f * hover)));
            // Smooth SDF clockwise arrow, identical to the HUD reset chip.
            if (!GuiCompat.resetGlyph(m, x + 1, y + 1, 14, 2.0f, UiTheme.fade(glyph))) {
                GuiCompat.fill(m, x + 5, y + 5, x + 11, y + 7, UiTheme.fade(glyph));
                GuiCompat.fill(m, x + 5, y + 7, x + 7, y + 11, UiTheme.fade(glyph));
            }
            if (over) {
                OptimizerConfigScreen.this.showInfoTip(tipTitle, tipText, x, y);
            }
        }

        //? if >=1.20 {
        /*private void renderResetChips(DrawContext m, int mx, int my) {
        *///?} else {
        private void renderResetChips(MatrixStack m, int mx, int my) {
        //?}
            // Every visible resettable card carries its chip, matching the HUD.
            int scroll = (int) Math.round(scrollPx);
            for (int i = 0; i < children().size() && i < gx.length; i++) {
                Entry e = children().get(i);
                if (!(e instanceof BaseEntry be) || !be.hasReset() || !be.sectionOn()) continue;
                int[] r = resetRect(i);
                int x = r[0], y = r[1];
                if (y + 16 < listTop() || y >= listBottom()) continue;
                boolean overChip = mx >= x && mx < x + 16 && my >= y && my < y + 16;
                paintResetChip(m, x, y, "opt:reset:" + System.identityHashCode(be), overChip,
                        "Beállítás alaphelyzete", resetTip(false));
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
            if (b == 0 && gridMax() > 0 && barHit(mx, my)) {
                draggingBar = true;
                dragBar(my);
                return true;
            }
            if (b == 0) {
                BaseEntry target = resetAt(mx, my);
                if (target != null) {
                    if (Screen.hasShiftDown()) {
                        target.applyReset();
                        refreshRows();
                    }
                    return true;
                }
            }
            Entry card = gridEntryAt(mx, my);
            if (card instanceof BaseEntry be && !be.sectionOn()) return true;
            if (card != null && card.mouseClicked(mx, my, b)) {
                setFocused(true);
                return true;
            }
            return super.mouseClicked(mx, my, b);
        }

        @Override
        public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
            if (draggingBar) {
                dragBar(my);
                return true;
            }
            return super.mouseDragged(mx, my, b, dx, dy);
        }

        @Override
        public boolean mouseReleased(double mx, double my, int b) {
            if (draggingBar && b == 0) {
                draggingBar = false;
                return true;
            }
            return super.mouseReleased(mx, my, b);
        }

        /** Rebuilds the rows from the config so sliders and buttons show reset values. */
        void refreshRows() {
            rebuild();
            clampScrollPx();
        }

        /**
         * Restores every resettable setting of one section, plus the section's
         * master switch, whether the section is open or only shown as a card.
         */
        void resetSection(StorageConfig.Section sec) {
            if (sec == null) return;
            if (openSection == sec) {
                for (Entry e : children()) {
                    if (e instanceof BaseEntry be && be.hasReset()
                            && be.section != null && be.section.section == sec) {
                        be.applyReset();
                    }
                }
            } else {
                clearEntries();
                this.section = null;
                collecting = true;
                buildEntries(OptimizerConfigScreen.this.config, OptimizerConfigScreen.this.currentCategory);
                for (Entry e : children()) {
                    if (e instanceof BaseEntry be && be.hasReset()
                            && be.section != null && be.section.section == sec) {
                        be.applyReset();
                    }
                }
                collecting = false;
                this.section = null;
            }
            OptimizerConfigScreen.this.config.setSectionEnabled(sec,
                    StorageConfig.defaults().isSectionEnabled(sec));
            StorageConfigSaver.requestSave(OptimizerConfigScreen.this.config);
            refreshRows();
        }

        @Override public int getRowWidth() { return contentW(); }
        @Override public int getRowLeft() { return contentX(); }
        @Override protected int getScrollbarPositionX() { return contentX() + contentW() + 200; }
    }

    /** Integer slider over a config field; one class covers every box setting. */
    private static class BoxSlider extends UiSlider {
        interface Getter { int get(StorageConfig c); }
        interface Setter { void set(StorageConfig c, int value); }

        private final StorageConfig config;
        private final String unit;
        private final int min;
        private final int max;
        private final Getter getter;
        private final Setter setter;

        BoxSlider(int x, int y, int w, int h, StorageConfig c, String unit,
                  int min, int max, Getter getter, Setter setter) {
            super(x, y, w, h, Text.empty(),
                    (Math.max(min, Math.min(max, getter.get(c))) - min) / (double) (max - min));
            this.config = c;
            this.unit = unit;
            this.min = min;
            this.max = max;
            this.getter = getter;
            this.setter = setter;
            this.updateMessage();
        }

        @Override protected void updateMessage() {
            this.setMessage(Text.literal("§e" + current() + unit));
        }

        @Override protected void applyValue() {
            setter.set(config, current());
        }

        private int current() {
            return min + (int) Math.round(this.value * (max - min));
        }
    }

    private static class MotionBlurStrengthSlider extends UiSlider {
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

    private static class MotionBlurSamplesSlider extends UiSlider {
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
    private static class RecordingQualitySlider extends UiSlider {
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

    private static class ChunkUploadLimitSlider extends UiSlider {
        private static final int MAX = 32;
        private final StorageConfig config;
        ChunkUploadLimitSlider(int x, int y, int w, int h, StorageConfig c) {
            super(x, y, w, h, Text.empty(), Math.max(0, Math.min(MAX, c.chunkUploadLimit)) / (double) MAX);
            this.config = c;
            this.updateMessage();
        }
        @Override protected void updateMessage() {
            int value = (int) Math.round(this.value * MAX);
            this.setMessage(Text.literal(value <= 0 ? "§7ki (vanilla)" : "§e" + value + " / frame"));
        }
        @Override protected void applyValue() {
            config.chunkUploadLimit = (int) Math.round(this.value * MAX);
        }
    }

}
