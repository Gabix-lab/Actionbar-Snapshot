package me.Gabix.ui;

import me.Gabix.core.GuiCompat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?} else {
import net.minecraft.client.util.math.MatrixStack;
//?}

/**
 * A slider with a rounded well, an accent-coloured fill and a handle.
 *
 * <p>Vanilla's slider is a bevelled chrome bar that belongs to the 2011
 * interface. Overriding only {@code renderButton} keeps every bit of the
 * interaction — dragging, clicking, keyboard and narration — from
 * {@link SliderWidget}, so the existing slider classes only had to change their
 * {@code extends} clause.</p>
 *
 * <p>The constructor mirrors {@code SliderWidget}'s exactly for that reason:
 * the twenty slider subclasses in the optimizer menu keep calling
 * {@code super(x, y, w, h, Text.empty(), value)} and do not need to know that
 * the look changed.</p>
 */
public abstract class UiSlider extends SliderWidget {

    protected UiSlider(int x, int y, int width, int height, Text message, double value) {
        super(x, y, width, height, message, value);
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
        float hover = UiAnim.towards("slider:" + System.identityHashCode(this), over || isFocused() ? 1.0f : 0.0f);
        float appear = UiAnim.appear();
        float fill = (float) Math.max(0.0, Math.min(1.0, this.value));

        // No dark well around the slider any more: a black rectangle inside a
        // card is what made these read as separate pixel-art widgets. The track
        // and the handle float on the card surface instead.
        int trackH = 5;
        int trackX = x + 2;
        int trackW = Math.max(6, w - 4);
        int trackY = y + h - trackH - 5;

        UiDraw.panel(m, trackX, trackY, trackW, trackH, trackH / 2,
                UiTheme.withAlpha(0xFF000000, (int) ((0x52 + 0x14 * hover) * appear)));

        int filled = Math.round(trackW * fill);
        if (filled > 0) {
            int len = Math.max(trackH, filled);
            UiDraw.card(m, trackX, trackY, len, trackH, trackH / 2,
                    UiTheme.withAlpha(UiTheme.blend(UiTheme.accent(), 0xFFFFFFFF, 0.28f), (int) (0xF0 * appear)),
                    UiTheme.withAlpha(UiTheme.blend(UiTheme.accent(), 0xFF000000, 0.12f), (int) (0xF0 * appear)));
        }

        // Handle: a round knob with a contact shadow so it sits above the track.
        int handle = 9;
        int hx = trackX + filled - handle / 2;
        hx = Math.max(trackX - 1, Math.min(trackX + trackW - handle + 1, hx));
        int hy = trackY + (trackH - handle) / 2;

        UiDraw.panel(m, hx + 1, hy + 1, handle, handle, handle / 2,
                UiTheme.withAlpha(0xFF000000, (int) (0x3A * appear)));
        UiDraw.card(m, hx, hy, handle, handle, handle / 2,
                UiTheme.withAlpha(0xFFFFFFFF, (int) (0xFA * appear)),
                UiTheme.withAlpha(0xFFDCE2EC, (int) (0xFA * appear)));

        Text message = getMessage();
        if (message != null && !message.getString().isEmpty()) {
            TextRenderer textRenderer = MinecraftClient.getInstance().textRenderer;
            int color = UiTheme.blend(0xFFCBD3DF, 0xFFFFFFFF, hover);
            GuiCompat.drawCenteredText(textRenderer, m, message, x + w / 2, y + 1,
                    UiTheme.withAlpha(color, (int) ((color >>> 24) * appear)));
        }
    }
}
