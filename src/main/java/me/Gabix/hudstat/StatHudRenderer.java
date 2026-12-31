package me.Gabix.hudstat;

import me.Gabix.core.ConfigStore;
import me.Gabix.core.GuiCompat;
import me.Gabix.core.StorageConfig;
import me.Gabix.core.WindowFocusState;
import me.Gabix.hud.HudMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?} else {
import net.minecraft.client.util.math.MatrixStack;
//?}

/**
 * Draws the mana and damage boxes.
 *
 * <p>These two rows used to be part of the HUD mod's renderer. They moved here
 * with the rest of the frame pipeline, but the numbers they show are still read
 * from the actionbar by the HUD mod through {@link HudMod#getManaManager()}.</p>
 *
 * <p>The geometry matches the HUD's stat boxes (80&times;16 panel, 8 px
 * padding, text centred both ways) so a mixed setup still looks like one HUD.
 * The size and position come from the shared config, which is why the slider
 * entries in the optimizer menu move exactly these boxes.</p>
 */
public final class StatHudRenderer {

    private static final int BOX_WIDTH = 80;
    private static final int BOX_HEIGHT = 16;
    private static final int BOX_PADDING = 8;

    private static int cachedManaValue = Integer.MIN_VALUE;
    private static String cachedManaText = "§bMana: 0";

    private static int cachedDamageValue = Integer.MIN_VALUE;
    private static int cachedDamageTarget = Integer.MIN_VALUE;
    private static String cachedDamageText = "§fSebzés: §70 §7/ §7-";

    private StatHudRenderer() {
    }

    //? if >=1.20 {
    /*public static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        StorageConfig config = ConfigStore.get();
        if (!shouldDraw(client, config)) return;

        TextRenderer textRenderer = client.textRenderer;
        if (config.showMana()) {
            drawBox(context, textRenderer, manaText(HudMod.getManaManager().getCurrentMana()),
                    config.manaX, config.manaY, config.manaScale);
        }
        if (config.showDamage()) {
            drawBox(context, textRenderer,
                    damageText(HudMod.getManaManager().getCurrentDamage(), config.getTargetBossDamage()),
                    config.damageX, config.damageY, config.damageScale);
        }
    }
    *///?} else {
    public static void render(MatrixStack matrices) {
        MinecraftClient client = MinecraftClient.getInstance();
        StorageConfig config = ConfigStore.get();
        if (!shouldDraw(client, config)) return;

        TextRenderer textRenderer = client.textRenderer;
        if (config.showMana()) {
            drawBox(matrices, textRenderer, manaText(HudMod.getManaManager().getCurrentMana()),
                    config.manaX, config.manaY, config.manaScale);
        }
        if (config.showDamage()) {
            drawBox(matrices, textRenderer,
                    damageText(HudMod.getManaManager().getCurrentDamage(), config.getTargetBossDamage()),
                    config.damageX, config.damageY, config.damageScale);
        }
    }
    //?}

    private static boolean shouldDraw(MinecraftClient client, StorageConfig config) {
        if (client == null || client.player == null || client.textRenderer == null) return false;
        if (config == null) return false;
        if (!config.showMana() && !config.showDamage()) return false;
        if (config.sectionInactiveWindow && config.pauseHudOnInactive && !WindowFocusState.isFocused()) return false;
        return !client.options.hudHidden;
    }

    //? if >=1.20 {
    /*private static void drawBox(DrawContext context, TextRenderer textRenderer, String text,
                                int x, int y, float scale) {
        int panelWidth = panelWidth(textRenderer, text);
        int textWidth = textRenderer.getWidth(text);

        GuiCompat.fill(context, x, y,
                x + Math.round(panelWidth * scale),
                y + Math.round(BOX_HEIGHT * scale),
                0x80000000);

        int textX = Math.max(0, (panelWidth - textWidth) / 2);
        int textY = Math.max(0, (BOX_HEIGHT - textRenderer.fontHeight) / 2);

        context.getMatrices().push();
        context.getMatrices().translate(x + textX * scale, y + textY * scale, 0);
        context.getMatrices().scale(scale, scale, 1.0f);
        GuiCompat.drawText(textRenderer, context, text, 0, 0, 0xFFFFFF);
        context.getMatrices().pop();
    }
    *///?} else {
    private static void drawBox(MatrixStack matrices, TextRenderer textRenderer, String text,
                                int x, int y, float scale) {
        int panelWidth = panelWidth(textRenderer, text);
        int textWidth = textRenderer.getWidth(text);

        GuiCompat.fill(matrices, x, y,
                x + Math.round(panelWidth * scale),
                y + Math.round(BOX_HEIGHT * scale),
                0x80000000);

        int textX = Math.max(0, (panelWidth - textWidth) / 2);
        int textY = Math.max(0, (BOX_HEIGHT - textRenderer.fontHeight) / 2);

        matrices.push();
        matrices.translate(x + textX * scale, y + textY * scale, 0);
        matrices.scale(scale, scale, 1.0f);
        GuiCompat.drawText(textRenderer, matrices, text, 0, 0, 0xFFFFFF);
        matrices.pop();
    }
    //?}

    /** Wide enough for the text, never narrower than the plain HUD box. */
    private static int panelWidth(TextRenderer textRenderer, String text) {
        return Math.max(BOX_WIDTH, textRenderer.getWidth(text) + BOX_PADDING * 2);
    }

    private static String manaText(int mana) {
        if (mana != cachedManaValue) {
            cachedManaValue = mana;
            cachedManaText = "§bMana: " + mana;
        }
        return cachedManaText;
    }

    private static String damageText(int currentDamage, int targetDamage) {
        if (currentDamage != cachedDamageValue || targetDamage != cachedDamageTarget) {
            cachedDamageValue = currentDamage;
            cachedDamageTarget = targetDamage;

            String targetText = targetDamage == Integer.MAX_VALUE
                    ? "§7-"
                    : Integer.toString(targetDamage);

            String damageColor;
            if (currentDamage <= 0) {
                damageColor = "§7";
            } else if (targetDamage != Integer.MAX_VALUE && currentDamage >= targetDamage) {
                damageColor = "§a";
            } else {
                damageColor = "§f";
            }

            cachedDamageText = "§fSebzés: " + damageColor + currentDamage + " §7/ §e" + targetText;
        }
        return cachedDamageText;
    }
}
