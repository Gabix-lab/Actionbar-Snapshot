package me.Gabix.ui;

import me.Gabix.core.GuiCompat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?} else {
import net.minecraft.client.util.math.MatrixStack;
//?}

/**
 * A flat, rounded button for the configuration screens.
 *
 * <p>Vanilla's button is a bevelled grey slab with a 1 px outline, drawn from a
 * texture that predates flat interfaces. Next to the rows and the pill switches
 * it looked like a piece of another program, and a screen with twenty of them
 * (small {@code -}/{@code +} steppers, presets, "Kész") read as a wall of grey
 * rectangles.</p>
 *
 * <p>Only {@code renderButton} is overridden, so pressed, focused, hovered,
 * keyboard and narration behaviour still come from {@link ButtonWidget}. The
 * message stays a {@link Text}, which keeps {@code setMessage} working for the
 * steppers that display a live value.</p>
 *
 * <p>The hover state is eased, not switched: a cursor moving across a row of
 * buttons leaves a short trail of half-lit plates behind it, which is what makes
 * the grid feel responsive instead of twitchy.</p>
 */
public final class UiButton extends ButtonWidget {

    private final Runnable action;
    /** Draws the button as the current choice in a group of options. */
    private boolean selected;
    /** Draws the button as the screen's main action (accent filled). */
    private boolean primary;
    /** Runs after the click action, for widgets that refresh their own state. */
    private Runnable afterAction;
    /** Distinguishes this button's animation from every other one. */
    private String animKey;

    public UiButton(int x, int y, int width, int height, Text message, Runnable action) {
        super(x, y, width, height, message, b -> action.run(), DEFAULT_NARRATION_SUPPLIER);
        this.action = action;
    }

    /** Runs the extra hook after the press action; see {@link #then}. */
    @Override
    public void onPress() {
        super.onPress();
        if (afterAction != null) afterAction.run();
    }

    /** Convenience for the many one-line actions in the menus. */
    public static UiButton of(int x, int y, int width, int height, String label, Runnable action) {
        return new UiButton(x, y, width, height, Text.literal(label), action);
    }

    /** Marks this as the screen's main action: accent plate, white label. */
    public UiButton primary(boolean value) {
        this.primary = value;
        return this;
    }

    /** Runs {@code hook} after every press, for self-refreshing widgets. */
    public UiButton then(Runnable hook) {
        this.afterAction = hook;
        return this;
    }

    /** Replaces the label without recreating the widget. */
    public void label(String text) {
        setMessage(Text.literal(text));
    }

    /**
     * Marks the button as the chosen option of a group.
     *
     * <p>Three density buttons used to grey out the active one, which reads as
     * "disabled" rather than "selected". The chosen one now gets the accent
     * plate and a bright label, and the other two stay clickable.</p>
     */
    public UiButton selected(boolean value) {
        this.selected = value;
        return this;
    }

    //? if >=1.20 {
    /*@Override
    public void renderButton(DrawContext m, int mouseX, int mouseY, float delta) {
        paint(m, mouseX, mouseY);
    }
    *///?} else {
    @Override
    public void renderButton(MatrixStack m, int mouseX, int mouseY, float delta) {
        paint(m, mouseX, mouseY);
    }
    //?}

    //? if >=1.20 {
    /*private void paint(DrawContext m, int mouseX, int mouseY) {
    *///?} else {
    private void paint(MatrixStack m, int mouseX, int mouseY) {
    //?}
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        boolean over = active && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;

        if (animKey == null) animKey = "btn:" + System.identityHashCode(this);
        float hover = UiAnim.towards(animKey, over ? 1.0f : 0.0f);
        float appear = UiAnim.appear();

        int radius = Math.min(UiTheme.RADIUS_CONTROL, h / 2);

        int base = selected
                ? UiTheme.blend(0xFF141922, UiTheme.accent() & 0xFFFFFF, 0.34f)
                : UiTheme.blend(0xFF141922, 0xFF202733, hover);
        if (primary) {
            base = UiTheme.blend(UiTheme.accent() & 0xFFFFFF, 0xFFFFFFFF, 0.10f * hover);
        }
        if (!active) base = 0xFF0E1116;

        int surface = UiTheme.withAlpha(base, (int) ((primary ? 0xF4 : 0xE8) * appear));
        int shine = UiTheme.withAlpha(0xFFFFFFFF, (int) ((primary ? 0x1E : 0x0C) * appear));

        UiDraw.panel(m, x, y, w, h, radius, surface);
        // A one-pixel highlight along the top edge gives the plate an edge
        // without the outline that made the old buttons look like dialogs.
        GuiCompat.fill(m, x + 1, y, x + w - 1, y + 1, shine);

        int border = primary
                ? UiTheme.withAlpha(0xFFFFFF, (int) ((0x26 + 0x18 * hover) * appear))
                : selected ? UiTheme.withAlpha(UiTheme.accent(), (int) (0xCC * appear))
                : UiTheme.withAlpha(0xFFFFFF, (int) ((0x14 + 0x1A * hover) * appear));
        UiDraw.outline(m, x, y, w, h, radius, border);

        if (!primary && (selected || hover > 0.02f)) {
            int line = selected ? UiTheme.accent() : UiTheme.accentAlpha((int) (0x99 * hover));
            GuiCompat.fill(m, x + 3, y + h - 1, x + w - 3, y + h, UiTheme.withAlpha(line, (int) ((line >>> 24) * appear)));
        }

        int color = !active ? UiTheme.textMuted()
                : primary ? 0xFFFFFFFF
                : (selected ? 0xFFFFFFFF : UiTheme.blend(0xFFB9C2D0, 0xFFFFFFFF, hover));

        Text message = getMessage();
        if (message != null) {
            TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
            GuiCompat.drawCenteredText(renderer, m, message, x + w / 2, y + (h - 8) / 2,
                    UiTheme.withAlpha(color, (int) ((color >>> 24) * appear)));
        }
    }

    /** Kept for symmetry with the other widgets; the action is already wired. */
    public Runnable action() {
        return action;
    }
}
