package me.Gabix.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import me.Gabix.core.GuiCompat;
import me.Gabix.core.StorageConfig;
import me.Gabix.core.Translation;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?}
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared skeleton of the two configuration screens (HUD and optimizer).
 *
 * <p>Both windows are one product, so the pieces that must look and behave
 * identically live here: the layout constants they share, the running version,
 * the click sound, the "i" info icon with its hovering tooltip, the reset-chip
 * tooltip and the two small geometry helpers.</p>
 *
 * <p>The layout itself stays in each screen: the HUD menu has its own hero and
 * category strip, the optimizer pages can be embedded into the HUD window.</p>
 */
public abstract class ConfigScreenBase extends Screen {

    /** Height of the brand bar that carries the search well. */
    protected static final int HEADER_H = 46;
    /** Height of a category chip in the strip under the header. */
    protected static final int CHIP_H = 22;
    /** Gap between two category chips. */
    protected static final int CHIP_GAP = 6;

    /** Gutter inside the plate that holds the per-row reset chip. */
    protected static final int ROW_INSET = 18;
    /** The three builds this jar ships for, spelled out in the header. */
    protected static final String SUPPORTED_VERSIONS = "1.19.4  •  1.20  •  1.20.1";

    protected final StorageConfig config;
    protected final Screen parent;

    /** Hovered "i" icon of the last pass, drawn as a tooltip above the window. */
    protected String infoTipTitle;
    protected String infoTipText;
    protected int infoTipX, infoTipY;

    protected ConfigScreenBase(Text title, StorageConfig config, Screen parent) {
        super(title);
        this.config = config;
        this.parent = parent;
    }

    /** Running Minecraft version, shown in the header pill. */
    protected static String gameVersion() {
        try {
            return SharedConstants.getGameVersion().getName();
        } catch (Throwable ignored) {
            return "1.20.1";
        }
    }

    /** Same click as a vanilla button press, for the section navigation. */
    protected static void playClick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.getSoundManager() != null) {
            client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        }
    }

    /**
     * Small round "i" icon beside a setting's control. At rest it is a quiet
     * disc with a clearly readable "i"; on hover the plate lifts towards the
     * accent colour and the ring brightens.
     */
    //? if >=1.20 {
    /*protected void drawInfoIcon(DrawContext m, int x, int y, float lift) {
    *///?} else {
    protected void drawInfoIcon(MatrixStack m, int x, int y, float lift) {
    //?}
        float l = Math.max(0f, Math.min(1f, lift));
        // blend() forces an opaque result, so the alpha is applied on top.
        int fillRgb = UiTheme.blend(0xFFFFFFFF, UiTheme.accent() & 0xFFFFFF, l * 0.9f);
        int fill = UiTheme.withAlpha(fillRgb, (int) (0x28 + (0x70 - 0x28) * l));
        int edgeRgb = UiTheme.blend(0xFFD0D6E0, 0xFFFFFFFF, l);
        int edge = UiTheme.withAlpha(edgeRgb, (int) (0x8C + (0xFF - 0x8C) * l));
        int glyph = UiTheme.withAlpha(UiTheme.blend(UiTheme.textSecondary(), 0xFFFFFFFF, l), 0xFF);
        UiDraw.panel(m, x, y, 12, 12, 6, UiTheme.fade(fill));
        UiDraw.outline(m, x, y, 12, 12, 6, UiTheme.fade(edge));
        GuiCompat.fill(m, x + 5, y + 2, x + 7, y + 4, UiTheme.fade(glyph));
        GuiCompat.fill(m, x + 5, y + 5, x + 7, y + 10, UiTheme.fade(glyph));
    }

    /** Remembers the hovered "i" icon so the tooltip is drawn over the whole window. */
    protected void showInfoTip(String title, String text, int iconX, int iconY) {
        infoTipTitle = title;
        infoTipText = text;
        infoTipX = iconX;
        infoTipY = iconY;
    }

    /** Reset-chip tooltip body; changes while Shift is held. */
    protected static String resetTip(boolean section) {
        boolean shift = Screen.hasShiftDown();
        if (section) {
            return shift
                    ? "Shift lenyomva: kattintásra visszaállítja a szekció összes beállítását az alapértékre."
                    : "Visszaállítja a szekció összes beállítását az alapértékre. Nyomd le a Shiftet a kattintáshoz.";
        }
        return shift
                ? "Shift lenyomva: kattintásra visszaállítja ezt a beállítást az alapértékre."
                : "Visszaállítja ezt a beállítást az alapértékre. Nyomd le a Shiftet a kattintáshoz.";
    }

    /** Plain-language tooltip of the hovered "i" icon, painted above the menu. */
    //? if >=1.20 {
    /*protected void drawInfoTooltip(DrawContext m) {
    *///?} else {
    protected void drawInfoTooltip(MatrixStack m) {
    //?}
        if (infoTipTitle == null || infoTipText == null) return;
        String title = Translation.tr(infoTipTitle);
        String body = Translation.tr(infoTipText);
        int maxW = Math.max(150, Math.min(260, width - 48));
        List<String> lines = wrapInfoText(body, maxW);
        int bodyW = 0;
        for (String line : lines) bodyW = Math.max(bodyW, UiFont.width(textRenderer, line));
        int titleW = UiFont.width(textRenderer, title);
        int pad = 8;
        int lineH = 10;
        int boxW = Math.min(width - 8, Math.max(titleW, bodyW) + pad * 2);
        int boxH = pad * 2 + 11 + 2 + lines.size() * lineH;
        int bx = infoTipX + 12 + 6;
        if (bx + boxW > width - 4) bx = infoTipX - 6 - boxW;
        bx = Math.max(4, Math.min(width - 4 - boxW, bx));
        int by = infoTipY + 6 - boxH / 2;
        by = Math.max(4, Math.min(height - 4 - boxH, by));

        UiDraw.panel(m, bx, by, boxW, boxH, UiTheme.RADIUS_CARD, UiTheme.fade(0xF51A1F2A));
        UiDraw.outline(m, bx, by, boxW, boxH, UiTheme.RADIUS_CARD,
                UiTheme.fade(UiTheme.withAlpha(UiTheme.accent(), 0xAA)));
        int tx = bx + pad;
        int ty = by + pad;
        GuiCompat.drawTextRaw(textRenderer, m, Text.literal(fit(title, boxW - pad * 2)), tx, ty,
                UiTheme.fade(UiTheme.accent()));
        ty += 11;
        GuiCompat.fill(m, tx, ty, bx + boxW - pad, ty + 1,
                UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, 0x22)));
        ty += 3;
        for (String line : lines) {
            GuiCompat.drawTextRaw(textRenderer, m, Text.literal(line), tx, ty,
                    UiTheme.fade(UiTheme.textPrimary()));
            ty += lineH;
        }
    }

    /** Splits a sentence at spaces so it fits the tooltip's text width. */
    protected List<String> wrapInfoText(String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            lines.add("");
            return lines;
        }
        if (maxWidth <= 8) {
            lines.add(text);
            return lines;
        }
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty()) continue;
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (UiFont.width(textRenderer, candidate) <= maxWidth) {
                line.setLength(0);
                line.append(candidate);
            } else {
                if (line.length() > 0) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                String rest = word;
                while (UiFont.width(textRenderer, rest) > maxWidth) {
                    int cut = rest.length();
                    while (cut > 1 && UiFont.width(textRenderer, rest.substring(0, cut)) > maxWidth) cut--;
                    lines.add(rest.substring(0, cut));
                    rest = rest.substring(cut);
                }
                line.append(rest);
            }
        }
        if (line.length() > 0) lines.add(line.toString());
        if (lines.isEmpty()) lines.add("");
        return lines;
    }

    /** Geometry of the shared hero, search well and footer band. */
    protected abstract int contentX();
    protected abstract int contentW();
    protected abstract int heroY();
    protected abstract int heroH();
    protected abstract int searchX();
    protected abstract int searchY();
    protected abstract int searchW();
    protected abstract int searchH();
    protected abstract int footerY();
    protected abstract int footerH();

    /**
     * Painted from {@code render}: vanilla's background would land under a
     * translucent plate and show its texture through the whole window.
     */
    //? if >=1.20 {
    /*@Override
    public void renderBackground(DrawContext m) {
        // Painted from render(); nothing to draw here.
    }
    *///?} else {
    @Override
    public void renderBackground(MatrixStack m) {
        // Painted from render(); nothing to draw here.
    }
    //?}

    /** Dims whatever is behind the window before the plate goes down. */
    //? if >=1.20 {
    /*protected void drawBackdrop(DrawContext m) {
        // A scissor left on from the previous frame clipped the plate to the
        // list band, so the header and footer showed the world behind them.
        RenderSystem.disableScissor();
        UiDraw.gradient(m, 0, 0, width, height, 0x990A0C12, 0xB8000000);
    }
    *///?} else {
    protected void drawBackdrop(MatrixStack m) {
        // 1.19.4's background is a dirt texture; a plain scrim reads better and
        // matches the 1.20 build.
        RenderSystem.disableScissor();
        UiDraw.gradient(m, 0, 0, width, height, 0x990A0C12, 0xB8000000);
    }
    //?}

    /**
     * Hero card behind the emblem: the one panel that carries the identity of
     * the window, with an accent bloom dying out to the right.
     */
    //? if >=1.20 {
    /*protected void drawHeroCard(DrawContext m) {
    *///?} else {
    protected void drawHeroCard(MatrixStack m) {
    //?}
        int hx = contentX();
        int hy = heroY();
        int hw = contentW();
        int hh = heroH();

        UiDraw.card(m, hx, hy, hw, hh, UiTheme.RADIUS_CARD,
                UiTheme.fade(UiTheme.cardTop(0, 0f)), UiTheme.fade(UiTheme.cardBottom(0, 0f)));
        UiDraw.outline(m, hx, hy, hw, hh, UiTheme.RADIUS_CARD, UiTheme.fade(UiTheme.cardEdge(0f)));
        GuiCompat.fill(m, hx + 10, hy + 1, hx + hw - 10, hy + 2,
                UiTheme.fade(UiTheme.withAlpha(0xFFFFFF, 0x0E)));

        int bloomW = Math.min(240, hw);
        if (bloomW > 0) {
            UiDraw.hgradientRounded(m, hx, hy, bloomW, hh, UiTheme.RADIUS_CARD,
                    UiTheme.accentSoft(0x26), UiTheme.accentSoft(0));
        }
    }

    /** Sunken search well with the focus ring and the magnifier glyph. */
    //? if >=1.20 {
    /*protected void drawSearchWell(DrawContext m, boolean focused) {
    *///?} else {
    protected void drawSearchWell(MatrixStack m, boolean focused) {
    //?}
        float focus = UiAnim.towards("search:focus", focused);
        UiDraw.panel(m, searchX(), searchY(), searchW(), searchH(), UiTheme.RADIUS_CONTROL,
                UiTheme.fade(UiTheme.sunken()));
        UiDraw.outline(m, searchX(), searchY(), searchW(), searchH(), UiTheme.RADIUS_CONTROL,
                UiTheme.withAlpha(UiTheme.blend(0xFFFFFF, UiTheme.accent() & 0xFFFFFF, 0.6f),
                        (int) ((0x16 + 0x34 * focus) * UiAnim.appear())));

        // Magnifier: a ring with a handle that steps away diagonally. A single
        // horizontal stub at the ring's corner reads as the letter Q.
        int ix = searchX() + 7;
        int iy = searchY() + (searchH() - 7) / 2;
        int iconColor = focused ? UiTheme.accent() : UiTheme.textMuted();
        UiDraw.outline(m, ix, iy, 7, 7, 3, UiTheme.fade(iconColor));
        GuiCompat.fill(m, ix + 6, iy + 6, ix + 8, iy + 7, UiTheme.fade(iconColor));
        GuiCompat.fill(m, ix + 7, iy + 7, ix + 9, iy + 8, UiTheme.fade(iconColor));
    }

    /** Build/version meta line and the hairline above the footer band. */
    //? if >=1.20 {
    /*protected void drawFooterMeta(DrawContext m, Text meta) {
    *///?} else {
    protected void drawFooterMeta(MatrixStack m, Text meta) {
    //?}
        GuiCompat.drawText(textRenderer, m, meta,
                contentX(), footerY() + footerH() / 2 - 4, UiTheme.fade(UiTheme.textMuted()));
        GuiCompat.fill(m, contentX(), footerY() - 4, contentX() + contentW(), footerY() - 3,
                UiTheme.fade(UiTheme.divider()));
    }

    protected static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /**
     * Trims a label to the available width so it cannot spill out of its box.
     *
     * <p>The ellipsis is measured rather than guessed: the old version reserved
     * ten pixels for three dots, which is more than they need on this font and
     * cut words that would have fitted. A word that only just misses is now
     * shortened by exactly the dots' width and nothing more.</p>
     */
    protected String fit(String text, int maxWidth) {
        return UiFont.fit(textRenderer, text, maxWidth);
    }
}
