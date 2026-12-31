package me.Gabix.ui;

import me.Gabix.core.ConfigStore;
import me.Gabix.core.GuiCompat;
import me.Gabix.core.StorageConfig;
import me.Gabix.core.StorageConfigSaver;
import me.Gabix.core.Translation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?} else {
import net.minecraft.client.util.math.MatrixStack;
//?}

/**
 * Accent colour, panel opacity, row density and animations.
 *
 * <p>One screen, shared by both mods: the values live in the shared config and
 * both menus read them through {@link UiTheme}, so a change made here shows up
 * in the other menu without a restart.</p>
 *
 * <p>The layout is a single centred card whose vertical anchors are computed in
 * {@link #init()}. Two columns on a narrow window was the source of the old
 * screens' overlapping widgets, and one column also keeps the preview, the
 * swatches and the sliders readable on a 320x240 test window — in that case the
 * preview row is dropped rather than squeezed.</p>
 */
public class ThemeScreen extends Screen {

    private static final int SWATCH = 18;
    private static final int SWATCH_GAP = 6;
    private static final int PAD = 16;

    private final Screen parent;
    private final StorageConfig config;

    private int cardX;
    private int cardY;
    private int cardW;
    private int cardH;

    private int previewY;
    private int swatchX;
    private int swatchY;
    private int swatchRows;
    private int perRow;
    private int accentLabelY;
    private int opacityLabelY;
    private int densityLabelY;
    private int densityY;
    private int fontLabelY;
    private int animLabelY;
    private int toggleY;
    private int bottomY;

    /** True when the window is too short for the preview row. */
    private boolean tight;

    /** True once the opening fade has started, so a re-init does not replay it. */
    private boolean opened;

    /** Cursor position of the current frame, so the background pass can see it. */
    private int mouseX;
    private int mouseY;

    private UiButton densityCompact;
    private UiButton densityNormal;
    private UiButton densityComfortable;
    private UiButton[] fontButtons;

    public ThemeScreen(StorageConfig config, Screen parent) {
        super(Text.literal(Translation.tr("Megjelenés")));
        StorageConfig live = config != null ? config : ConfigStore.get();
        this.config = live != null ? live : StorageConfig.defaults();
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (!opened) {
            opened = true;
            UiAnim.beginOpen();
        }

        cardW = Math.min(420, width - 24);
        cardX = (width - cardW) / 2;

        tight = height < 290;
        cardH = Math.min(height - 16, tight ? 232 : 300);
        cardY = Math.max(8, (height - cardH) / 2);

        int y = cardY + (tight ? 40 : 46);

        previewY = y;
        if (!tight) y += 26;

        accentLabelY = y;
        perRow = cardW >= 340 ? 8 : 4;
        int columns = Math.min(perRow, UiTheme.ACCENT_PRESETS.length);
        swatchRows = (UiTheme.ACCENT_PRESETS.length + perRow - 1) / perRow;
        swatchX = cardX + (cardW - (columns * (SWATCH + SWATCH_GAP) - SWATCH_GAP)) / 2;
        swatchY = accentLabelY + 12;

        int swatchBottom = swatchY + swatchRows * (SWATCH + SWATCH_GAP);

        opacityLabelY = swatchBottom + 10;
        int sliderY = opacityLabelY + 11;
        addDrawableChild(new OpacitySlider(cardX + PAD, sliderY, cardW - PAD * 2, 18, config));

        densityLabelY = sliderY + (tight ? 25 : 29);
        densityY = densityLabelY + 11;
        int buttonW = Math.min(96, (cardW - PAD * 2 - 8) / 3);
        int densityX = cardX + (cardW - (buttonW * 3 + 8)) / 2;
        densityCompact = addDrawableChild(UiButton.of(densityX, densityY, buttonW, 18,
                Translation.tr("Tömör"), () -> setDensity(0)));
        densityNormal = addDrawableChild(UiButton.of(densityX + buttonW + 4, densityY, buttonW, 18,
                Translation.tr("Normál"), () -> setDensity(1)));
        densityComfortable = addDrawableChild(UiButton.of(densityX + (buttonW + 4) * 2, densityY, buttonW, 18,
                Translation.tr("Kényelmes"), () -> setDensity(2)));

        fontLabelY = densityY + (tight ? 22 : 26);
        int fontCount = UiFont.count();
        int fontGap = 4;
        int fontRight = cardX + cardW - PAD;
        int fontX = cardX + PAD + 64;
        int fontW = Math.max(40, (fontRight - fontX - fontGap * (fontCount - 1)) / fontCount);
        int fontStartX = fontRight - (fontW * fontCount + fontGap * (fontCount - 1));
        fontButtons = new UiButton[fontCount];
        for (int i = 0; i < fontCount; i++) {
            final int choice = i;
            fontButtons[i] = addDrawableChild(new UiButton(fontStartX + i * (fontW + fontGap),
                    fontLabelY - 5, fontW, 18,
                    UiFont.sample(i, Translation.tr(UiFont.LABELS[i])), () -> setFont(choice)));
        }

        animLabelY = fontLabelY + (tight ? 22 : 26);
        toggleY = animLabelY - 3;
        UiToggle animations = new UiToggle(44,
                () -> config.uiAnimations,
                v -> {
                    config.uiAnimations = v;
                    StorageConfigSaver.requestSave(config);
                });
        animations.setX(cardX + cardW - PAD - UiToggle.WIDTH);
        animations.setY(toggleY);
        addDrawableChild(animations);

        bottomY = Math.min(cardY + cardH - 26, animLabelY + (tight ? 24 : 26));
        int buttonH = 20;
        addDrawableChild(UiButton.of(cardX + PAD, bottomY, 130, buttonH,
                Translation.tr("Alapértelmezett"), this::resetTheme));
        addDrawableChild(UiButton.of(cardX + cardW - PAD - 120, bottomY, 120, buttonH,
                Translation.tr("Kész"), this::close));

        refreshDensityButtons();
        refreshFontButtons();
    }

    private void setDensity(int density) {
        config.uiDensity = density;
        StorageConfigSaver.requestSave(config);
        refreshDensityButtons();
    }

    /** Applies one of the bundled faces; both menus pick it up on the next paint. */
    private void setFont(int idx) {
        if (idx < 0 || idx >= UiFont.count()) return;
        config.uiFont = UiFont.IDS[idx];
        StorageConfigSaver.requestSave(config);
        refreshFontButtons();
    }

    private void refreshFontButtons() {
        if (fontButtons == null) return;
        int active = UiFont.indexOf(config);
        for (int i = 0; i < fontButtons.length; i++) {
            if (fontButtons[i] != null) fontButtons[i].selected(i == active);
        }
    }

    private void refreshDensityButtons() {
        if (densityCompact == null) return;
        densityCompact.selected(config.uiDensity == 0);
        densityNormal.selected(config.uiDensity == 1);
        densityComfortable.selected(config.uiDensity == 2);
    }

    private void resetTheme() {
        StorageConfig defaults = StorageConfig.defaults();
        config.uiAccent = defaults.uiAccent;
        config.uiPanelOpacity = defaults.uiPanelOpacity;
        config.uiDensity = defaults.uiDensity;
        config.uiAnimations = defaults.uiAnimations;
        config.uiFont = defaults.uiFont;
        StorageConfigSaver.requestSave(config);
        this.clearAndInit();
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

    /**
     * The card is painted as part of the background pass.
     *
     * <p>{@code Screen.render} only walks the widgets in every supported
     * version, so this is invoked explicitly at the top of {@link #render}.
     * A plain scrim replaces the vanilla dirt backdrop and then the card goes
     * on top of it, with a single backdrop shared by all versions.</p>
     */
    //? if >=1.20 {
    /*@Override
    public void renderBackground(DrawContext m) {
        RenderSystem.disableScissor();
        UiDraw.gradient(m, 0, 0, width, height, 0x990A0C12, 0xB8000000);
        drawCard(m);
        // The backdrop and the card are buffered quads while the widgets below
        // draw text straight away, so the card has to be submitted before the
        // widgets run or the text would land underneath it.
        GuiCompat.flush(m);
    }
    *///?} else {
    @Override
    public void renderBackground(MatrixStack m) {
        // 1.19.4's Screen.renderBackground paints the dirt texture; a plain
        // scrim keeps the menu looking like the 1.20 build.
        RenderSystem.disableScissor();
        UiDraw.gradient(m, 0, 0, width, height, 0x990A0C12, 0xB8000000);
        drawCard(m);
    }
    //?}

    //? if >=1.20 {
    /*private void drawCard(DrawContext m) {
    *///?} else {
    private void drawCard(MatrixStack m) {
    //?}
        float appear = UiAnim.appear();

        UiDraw.shadow(m, cardX, cardY, cardW, cardH, UiTheme.RADIUS_WINDOW, 3);
        UiDraw.panel(m, cardX, cardY, cardW, cardH, UiTheme.RADIUS_WINDOW,
                UiTheme.withAlpha(UiTheme.window(), (int) ((UiTheme.window() >>> 24) * appear)));
        UiDraw.outline(m, cardX, cardY, cardW, cardH, UiTheme.RADIUS_WINDOW,
                UiTheme.withAlpha(0xFFFFFF, (int) (0x1C * appear)));

        // Accent hairline along the top of the card, the same trick as the
        // active sidebar entry: it ties the card to the chosen colour.
        GuiCompat.fill(m, cardX + UiTheme.RADIUS_WINDOW, cardY, cardX + cardW - UiTheme.RADIUS_WINDOW, cardY + 1,
                UiTheme.fade(UiTheme.accentAlpha(0xCC)));

        if (!tight) renderPreview(m);
        renderSwatches(m);
    }

    //? if >=1.20 {
    /*private void renderPreview(DrawContext m) {
    *///?} else {
    private void renderPreview(MatrixStack m) {
    //?}
        int x = cardX + PAD;
        int w = cardW - PAD * 2;
        int h = 18;

        UiDraw.panel(m, x, previewY, w, h, UiTheme.RADIUS_CARD, UiTheme.fade(UiTheme.row(UiTheme.accent(), 0.25f)));
        UiDraw.panel(m, x, previewY, 3, h, 2, UiTheme.fade(UiTheme.rowStripe(UiTheme.accent(), 1.0f)));

        GuiCompat.drawText(textRenderer, m, Text.literal(Translation.tr("Minta sor")),
                x + 12, previewY + 5, UiTheme.fade(UiTheme.textPrimary()));

        int pillX = x + w - 50;
        int pillY = previewY + 4;
        UiDraw.panel(m, pillX, pillY, 34, 10, 5, UiTheme.fade(UiTheme.accentAlpha(0xCC)));
        UiDraw.panel(m, pillX + 25, pillY + 1, 8, 8, 4, UiTheme.fade(0xFFFFFFFF));
    }

    //? if >=1.20 {
    /*private void renderSwatches(DrawContext m) {
    *///?} else {
    private void renderSwatches(MatrixStack m) {
    //?}
        for (int i = 0; i < UiTheme.ACCENT_PRESETS.length; i++) {
            int col = i % perRow;
            int row = i / perRow;
            int x = swatchX + col * (SWATCH + SWATCH_GAP);
            int y = swatchY + row * (SWATCH + SWATCH_GAP);
            boolean active = (UiTheme.ACCENT_PRESETS[i] & 0xFFFFFF) == (UiTheme.accent() & 0xFFFFFF);

            float hover = UiAnim.towards("swatch:" + i, over(x, y, SWATCH, SWATCH));

            int press = Math.round(1 + 2 * hover);
            UiDraw.panel(m, x + press, y + press, SWATCH - press * 2, SWATCH - press * 2, 4,
                    UiTheme.fade(UiTheme.ACCENT_PRESETS[i]));

            if (active) {
                UiDraw.outline(m, x - 1, y - 1, SWATCH + 2, SWATCH + 2, 5, UiTheme.fade(0xFFFFFFFF));
                UiDraw.panel(m, x + SWATCH / 2 - 3, y + SWATCH / 2 - 3, 6, 6, 3,
                        UiTheme.fade(0xFFFFFFFF));
            } else if (hover > 0.02f) {
                UiDraw.outline(m, x, y, SWATCH, SWATCH, 4,
                        UiTheme.withAlpha(0xFFFFFFFF, (int) (0x80 * hover * UiAnim.appear())));
            }
        }
    }

    //? if >=1.20 {
    /*private void drawLabels(DrawContext m, int mouseX, int mouseY) {
    *///?} else {
    private void drawLabels(MatrixStack m, int mouseX, int mouseY) {
    //?}
        GuiCompat.drawText(textRenderer, m, Text.literal(Translation.tr("Megjelenés")),
                cardX + PAD, cardY + 16, UiTheme.fade(UiTheme.textPrimary()));
        GuiCompat.drawText(textRenderer, m, Text.literal(Translation.tr("Mindkét menüre érvényes")),
                cardX + PAD, cardY + 28, UiTheme.fade(UiTheme.textMuted()));

        GuiCompat.drawText(textRenderer, m, Text.literal(Translation.tr("Akcentus")),
                cardX + PAD, accentLabelY, UiTheme.fade(UiTheme.textSecondary()));
        String hex = UiTheme.hex(UiTheme.accent());
        GuiCompat.drawText(textRenderer, m, Text.literal(hex),
                cardX + cardW - PAD - UiFont.width(textRenderer, hex), accentLabelY, UiTheme.fade(UiTheme.textMuted()));

        GuiCompat.drawText(textRenderer, m, Text.literal(Translation.tr("Panel átlátszósága")),
                cardX + PAD, opacityLabelY, UiTheme.fade(UiTheme.textSecondary()));
        GuiCompat.drawText(textRenderer, m, Text.literal(Translation.tr("Sűrűség")),
                cardX + PAD, densityLabelY, UiTheme.fade(UiTheme.textSecondary()));
        GuiCompat.drawText(textRenderer, m, Text.literal(Translation.tr("Betűtípus")),
                cardX + PAD, fontLabelY, UiTheme.fade(UiTheme.textSecondary()));
        GuiCompat.drawText(textRenderer, m, Text.literal(Translation.tr("Animációk")),
                cardX + PAD, animLabelY, UiTheme.fade(UiTheme.textSecondary()));
    }

    @Override
    //? if >=1.20 {
    /*public void render(DrawContext m, int mouseX, int mouseY, float delta) {
    *///?} else {
    public void render(MatrixStack m, int mouseX, int mouseY, float delta) {
    //?}
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        // Screen.render only draws the widgets; the backdrop and the card are
        // painted by the background pass, which has to be called from here.
        this.renderBackground(m);
        super.render(m, mouseX, mouseY, delta);
        drawLabels(m, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (int i = 0; i < UiTheme.ACCENT_PRESETS.length; i++) {
                int col = i % perRow;
                int row = i / perRow;
                int x = swatchX + col * (SWATCH + SWATCH_GAP);
                int y = swatchY + row * (SWATCH + SWATCH_GAP);
                if (mouseX >= x && mouseX < x + SWATCH && mouseY >= y && mouseY < y + SWATCH) {
                    config.uiAccent = UiTheme.ACCENT_PRESETS[i];
                    StorageConfigSaver.requestSave(config);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean over(int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    /** Opacity slider, 40-100 %. */
    private static class OpacitySlider extends UiSlider {
        private final StorageConfig config;

        OpacitySlider(int x, int y, int w, int h, StorageConfig config) {
            super(x, y, w, h, Text.empty(),
                    (Math.max(40, Math.min(100, config.uiPanelOpacity)) - 40) / 60.0);
            this.config = config;
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            int percent = 40 + (int) Math.round(this.value * 60);
            this.setMessage(Text.literal(percent + " %"));
        }

        @Override
        protected void applyValue() {
            config.uiPanelOpacity = 40 + (int) Math.round(this.value * 60);
            StorageConfigSaver.requestSave(config);
        }
    }
}
