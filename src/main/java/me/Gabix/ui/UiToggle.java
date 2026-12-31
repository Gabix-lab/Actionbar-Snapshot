package me.Gabix.ui;

import me.Gabix.core.GuiCompat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?} else {
import net.minecraft.client.util.math.MatrixStack;
//?}

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * A two-state switch.
 *
 * <h2>Compact form: the chamfered slider</h2>
 *
 * <p>On a setting row the switch is the "Narrower Chamfer Switch" from the
 * reference sheet, drawn at 0.4x the CSS size: a {@code #5b6063} track with
 * 45 degree cut corners, a sunken {@code #34383b} well with an inset shadow,
 * and a full-height thumb that covers the frame on its side. The thumb carries
 * a 1 px rim in the state colour and a body with the caption, sitting at the
 * left in red ({@code #dc6880} rim, {@code #a82844} body) when off and at the
 * right in green ({@code #5ec788} rim, {@code #278c52} body) when on. The
 * caption is {@code #f4f7f5}; it switches at once, while the thumb eases to
 * the other end in 0.2 s (cubic-bezier 0.22, 1, 0.36, 1) and its colours
 * cross-fade in 0.2 s ease, exactly like the sheet's transition. With
 * animations switched off in the theme the thumb simply sits at its end.</p>
 *
 * <h2>Band form: the card's state bar</h2>
 *
 * <p>A section card keeps its full-width state band along the bottom edge,
 * placed by {@link #place(int, int, int)}: flat green {@code #369e62} when on
 * and red {@code #b32d48} when off, white bold caption, switching at once.</p>
 *
 * <p>The switch extends {@link ButtonWidget}, so rows keep calling
 * {@code setX}/{@code setY} and the click still goes through {@code onPress}.</p>
 */
public final class UiToggle extends ButtonWidget {

    /** Width of the compact slider. */
    public static final int WIDTH = 58;
    /** Height of the compact slider. */
    public static final int COMPACT_H = 16;
    /** Height of the full-width state band at the bottom of a card (enlarged for readability). */
    public static final int STATE_H = 22;

    /** Horizontal click slack of the compact form. */
    private static final int HIT_PAD = 4;
    /** Vertical click slack of the compact form. */
    private static final int HIT_PAD_Y = 2;

    /** Reference palette. */
    private static final int ON_EDGE = 0xFF5EC788;
    private static final int ON_BASE = 0xFF278C52;
    private static final int OFF_EDGE = 0xFFDC6880;
    private static final int OFF_BASE = 0xFFA82844;
    private static final int LABEL_COLOR = 0xFFF4F7F5;

    /** Length of the slide and colour transition, in milliseconds. */
    private static final float TRANSITION_MS = 200.0f;
    /** 16 px caption on the 40 px reference thumb, scaled to 0.4x. */
    private static final float LABEL_SCALE = 0.8f;

    /** Compact captions, built once. */
    private static final Text LABEL_ON = Text.literal("ON").formatted(Formatting.BOLD);
    private static final Text LABEL_OFF = Text.literal("OFF").formatted(Formatting.BOLD);
    /** State band captions as tracked glyph runs (11.5 px bold, 2.6 px tracking in the reference). */
    private static final Text[] LABEL_ENABLED = GuiCompat.tracked("ENABLED");
    private static final Text[] LABEL_DISABLED = GuiCompat.tracked("DISABLED");
    /** Band caption scale, grown along with the taller state band. */
    private static final float BAND_LABEL_SCALE = 0.85f;
    private static final int BAND_TRACKING = 2;

    private final BooleanSupplier state;
    /** True once placed as a card's bottom state band. */
    private boolean band;
    /** Cached hover animation key for the band form, so lookups allocate nothing per frame. */
    private String animKey;

    // Slide animation, kept per instance: no map, no per-frame allocation.
    private boolean animInit;
    private boolean animTarget;
    private long animStart;
    private float posFrom;
    private float colorFrom;
    /** Current thumb position: 0 at the off end, 1 at the on end. */
    private float pos;
    /** Current rim / body colour mix: 0 off, 1 on. */
    private float colorMix;

    // The draw surface, typed for the running game version.
    //? if >=1.20 {
    /*private DrawContext ctx;
    *///?} else {
    private MatrixStack ctx;
    //?}

    public UiToggle(int width, BooleanSupplier state, Consumer<Boolean> setter) {
        // The requested width is ignored on purpose: cards place the switch
        // themselves, and the compact form always has one size.
        super(0, 0, WIDTH, COMPACT_H, Text.empty(),
                button -> setter.accept(!state.getAsBoolean()),
                DEFAULT_NARRATION_SUPPLIER);
        this.state = state;
    }

    public UiToggle(BooleanSupplier state, Consumer<Boolean> setter) {
        this(WIDTH, state, setter);
    }

    private boolean on() {
        return state.getAsBoolean();
    }

    /** Places the switch as the full-width state band at the bottom of a card. */
    public void place(int x, int y, int w) {
        this.band = true;
        this.height = STATE_H;
        setWidth(Math.max(24, w));
        setX(x);
        setY(y);
    }

    /**
     * Click target: the band itself (with two pixels of slack above and below)
     * on a card, or the compact track plus {@link #HIT_PAD} on each side and
     * {@link #HIT_PAD_Y} above and below.
     */
    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        boolean inX = band
                ? mouseX >= getX() && mouseX < getX() + getWidth()
                : mouseX >= getX() - HIT_PAD && mouseX < getX() + getWidth() + HIT_PAD;
        int padY = band ? 2 : HIT_PAD_Y;
        return active && visible && inX
                && mouseY >= getY() - padY && mouseY < getY() + getHeight() + padY;
    }

    /**
     * Presses the switch from outside, for rows whose whole card is clickable.
     * Plays the same click as a real press so the feedback matches.
     */
    public void press() {
        if (!active) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) playDownSound(client.getSoundManager());
        onPress();
    }

    //? if >=1.20 {
    /*@Override
    public void renderButton(DrawContext m, int mouseX, int mouseY, float delta) {
        ctx = m;
        paint();
    }
    *///?} else {
    @Override
    public void renderButton(MatrixStack m, int mouseX, int mouseY, float delta) {
        ctx = m;
        paint();
    }
    //?}

    private void paint() {
        float app = UiAnim.appear();
        boolean lit = on();
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        if (band) {
            if (animKey == null) animKey = "toggle:" + System.identityHashCode(this);
            float hover = UiTheme.animations()
                    ? UiAnim.towards(animKey, active && isHovered() ? 1f : 0f, 50.0)
                    : 0f;
            paintBand(x, y, w, h, lit, hover, app);
        } else {
            paintSwitch(x, y, w, h, lit, app);
        }
    }

    /** Flat state band along the bottom of a section card. */
    private void paintBand(int x, int y, int w, int h, boolean lit, float hover, float app) {
        int base = lit ? 0xFF369E62 : 0xFFB32D48;
        // Reference hover is filter: brightness(1.08); multiply the channels.
        int col = brightness(base, 1.0f + 0.08f * hover);
        int fill = UiTheme.withAlpha(col, (int) (0xFF * app));
        int r = Math.min(3, h / 2);
        UiDraw.panel(ctx, x, y, w, h, r, fill);
        // Square the top corners: the band sits flush under the hairline.
        GuiCompat.fill(ctx, x, y, x + r, y + r, fill);
        GuiCompat.fill(ctx, x + w - r, y, x + w, y + r, fill);

        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        Text[] label = lit ? LABEL_ENABLED : LABEL_DISABLED;
        int natural = GuiCompat.trackedWidth(font, label, BAND_TRACKING);
        // TTF captions stay at their natural 12 px instead of shrinking them
        // through the matrix, which blurred the 24 px raster to ~18 px.
        float scale = UiFont.isDefault() ? BAND_LABEL_SCALE : 1.0f;
        float maxW = Math.max(8, w - 6);
        if (natural > 0 && natural * scale > maxW) scale = Math.max(0.25f, maxW / natural);
        GuiCompat.drawTrackedCentered(font, ctx, label,
                x + w / 2.0f, y + h / 2.0f,
                UiTheme.withAlpha(0xFFFFFFFF, (int) (0xFF * app)), scale, BAND_TRACKING);
    }

    /** Multiplies the colour channels, like the CSS brightness() filter. */
    private static int brightness(int color, float factor) {
        int r = Math.min(255, Math.round(((color >> 16) & 0xFF) * factor));
        int g = Math.min(255, Math.round(((color >> 8) & 0xFF) * factor));
        int b = Math.min(255, Math.round((color & 0xFF) * factor));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Chamfered slider on a setting row, following the reference sheet's CSS. */
    private void paintSwitch(int x, int y, int w, int h, boolean lit, float app) {
        advance(lit);
        int alpha = (int) (0xFF * app);
        Identifier tex = UiSwitchTex.texture();
        int texSize = UiSwitchTex.tex();

        // Track: frame, sunken well and inset shadow, in one baked sprite.
        GuiCompat.tex(ctx, tex, x, y, UiSwitchTex.u(), UiSwitchTex.trackV(),
                w, h, UiSwitchTex.trackSrcW(), UiSwitchTex.trackSrcH(),
                texSize, texSize, UiTheme.withAlpha(0xFFFFFF, alpha));

        // Thumb: full track height, its rim covers the frame on its side; the
        // body sits on the same inset as the well, like the CSS padding.
        int thumbW = UiSwitchTex.THUMB_W;
        int travel = Math.max(0, w - thumbW);
        int tx = x + Math.round(travel * pos);
        int edge = UiTheme.blend(OFF_EDGE, ON_EDGE, colorMix);
        int base = UiTheme.blend(OFF_BASE, ON_BASE, colorMix);
        GuiCompat.tex(ctx, tex, tx, y, UiSwitchTex.u(), UiSwitchTex.thumbV(),
                thumbW, h, UiSwitchTex.thumbSrcW(), UiSwitchTex.thumbSrcH(),
                texSize, texSize, UiTheme.withAlpha(edge, alpha));
        GuiCompat.tex(ctx, tex, tx, y, UiSwitchTex.u(), UiSwitchTex.bodyV(),
                thumbW, h, UiSwitchTex.bodySrcW(), UiSwitchTex.bodySrcH(),
                texSize, texSize, UiTheme.withAlpha(base, alpha));

        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        Text label = lit ? LABEL_ON : LABEL_OFF;
        int labelW = UiFont.width(font, label);
        float baseScale = UiFont.isDefault() ? LABEL_SCALE : 1.0f;
        float scale = Math.min(baseScale, (thumbW - 6) / (float) Math.max(1, labelW));
        GuiCompat.drawCenteredFlat(font, ctx, label,
                tx + thumbW / 2.0f, y + h / 2.0f + 0.5f,
                UiTheme.withAlpha(LABEL_COLOR, alpha), scale);
    }

    /**
     * Advances the thumb slide and colour fade. The CSS transitions are
     * {@code transform 0.2s cubic-bezier(0.22, 1, 0.36, 1)} and
     * {@code background-color 0.2s ease}; both are evaluated against the wall
     * clock so the motion is frame-rate independent.
     */
    private void advance(boolean lit) {
        float target = lit ? 1f : 0f;
        if (!UiTheme.animations()) {
            pos = target;
            colorMix = target;
            animTarget = lit;
            animInit = true;
            return;
        }
        long now = System.nanoTime() / 1_000_000L;
        if (!animInit) {
            animInit = true;
            animTarget = lit;
            pos = target;
            colorMix = target;
            posFrom = pos;
            colorFrom = colorMix;
            animStart = now;
            return;
        }
        if (animTarget != lit) {
            animTarget = lit;
            posFrom = pos;
            colorFrom = colorMix;
            animStart = now;
        }
        float t = Math.min(1f, (now - animStart) / TRANSITION_MS);
        if (t >= 1f) {
            pos = target;
            colorMix = target;
            return;
        }
        pos = posFrom + (target - posFrom) * cubicBezier(t, 0.22f, 1f, 0.36f, 1f);
        colorMix = colorFrom + (target - colorFrom) * cubicBezier(t, 0.25f, 0.1f, 0.25f, 1f);
    }

    /** CSS cubic-bezier(x1, y1, x2, y2) evaluated at progress {@code x}. */
    private static float cubicBezier(float x, float x1, float y1, float x2, float y2) {
        float s = x;
        for (int i = 0; i < 4; i++) {
            float u = 1f - s;
            float fx = 3f * u * u * s * x1 + 3f * u * s * s * x2 + s * s * s - x;
            float dx = 3f * u * u * x1 + 6f * u * s * (x2 - x1) + 3f * s * s * (1f - x2);
            if (Math.abs(dx) < 1e-4f) break;
            s = Math.max(0f, Math.min(1f, s - fx / dx));
        }
        float u = 1f - s;
        return 3f * u * u * s * y1 + 3f * u * s * s * y2 + s * s * s;
    }

    /** Shortcut used where a row has two switches. */
    public static UiToggle compact(BooleanSupplier state, Consumer<Boolean> setter) {
        return new UiToggle(WIDTH, state, setter);
    }
}
