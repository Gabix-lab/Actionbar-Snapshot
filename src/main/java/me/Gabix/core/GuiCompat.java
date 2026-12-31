package me.Gabix.core;

import com.mojang.blaze3d.systems.RenderSystem;
import me.Gabix.ui.UiFont;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?} else {
import net.minecraft.client.gui.DrawableHelper;
//?}

/**
 * Small version bridge for the GUI drawing API.
 * 1.19.4 takes a MatrixStack, while 1.20+ takes a DrawContext.
 * Only one overload of each method exists per Minecraft version.
 *
 * <p>Text goes through {@link Translation} here, which is the single place all
 * config labels and hints pass through, so the English translation covers the
 * whole interface without duplicating every screen.</p>
 *
 * <p>Lives in {@code core} because both the HUD mod and the optimizer mod draw
 * text: the diagnostics overlay must be able to translate and draw its labels
 * when only the optimizer is installed.</p>
 */
public final class GuiCompat {
    private GuiCompat() {
    }

    //? if >=1.20 {
    /*public static void fill(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        context.fill(x1, y1, x2, y2, color);
    }

    public static void fillGradient(DrawContext context, int x1, int y1, int x2, int y2, int top, int bottom) {
        context.fillGradient(x1, y1, x2, y2, top, bottom);
    }

    // Blits one region of id tinted with color.
    //
    // The tint is a shader uniform, not a vertex colour, so the quads already
    // sitting in the context would be tinted as well when they are submitted
    // during this blit. That is why the pending batch is flushed first; it is a
    // no-op when nothing is queued.
    public static void tex(DrawContext context, Identifier id, int x, int y, float u, float v,
                           int w, int h, int srcW, int srcH, int texW, int texH, int color) {
        // A blit is submitted at once while the fills around it are buffered, so
        // the pending batch has to go out first to keep the paint order.
        context.draw();
        blit(context.getMatrices(), id, x, y, u, v, w, h, srcW, srcH, texW, texH, color);
    }

    // Rounded rectangle drawn as one quad through the mod's signed-distance
    // shader (see drawRounded). False when the shader is unavailable, so the
    // caller can fall back to the textured corners.
    public static boolean roundedRect(DrawContext context, float x, float y, float w, float h,
                                      float radius, float thickness, int top, int bottom, boolean chamfer) {
        // Like tex(): the context batches its fills while this quad is submitted
        // straight away, so the pending batch goes out first to keep paint order.
        context.draw();
        return drawRounded(context.getMatrices(), x, y, w, h, radius, thickness, top, bottom, chamfer);
    }

    // Rounded rectangle whose colour ramps from left to right instead of top to
    // bottom: the same quad and shader as roundedRect, with the two edge colours
    // on the side vertices.
    public static boolean roundedRectH(DrawContext context, float x, float y, float w, float h,
                                       float radius, int left, int right) {
        context.draw();
        return drawRoundedH(context.getMatrices(), x, y, w, h, radius, left, right);
    }

    // Anti-aliased "reset" glyph (clockwise circular arrow) drawn as one quad
    // through the same signed-distance shader. False when must fall back.
    public static boolean resetGlyph(DrawContext context, float x, float y, float size,
                                     float stroke, int color) {
        context.draw();
        return drawShapeGlyph(context.getMatrices(), x, y, size, stroke, color, 2.0f);
    }

    // Anti-aliased left-pointing back arrow drawn through the same shader.
    public static boolean backGlyph(DrawContext context, float x, float y, float size,
                                    float stroke, int color) {
        context.draw();
        return drawShapeGlyph(context.getMatrices(), x, y, size, stroke, color, 3.0f);
    }

    public static void drawText(TextRenderer textRenderer, DrawContext context, String text, int x, int y, int color) {
        context.drawTextWithShadow(textRenderer, UiFont.apply(Text.literal(Translation.tr(text))), x, y, color);
    }

    public static void drawText(TextRenderer textRenderer, DrawContext context, Text text, int x, int y, int color) {
        context.drawTextWithShadow(textRenderer, UiFont.apply(translate(text)), x, y, color);
    }

    public static void drawCenteredText(TextRenderer textRenderer, DrawContext context, String text, int x, int y, int color) {
        context.drawCenteredTextWithShadow(textRenderer, UiFont.apply(Text.literal(Translation.tr(text))), x, y, color);
    }

    public static void drawCenteredText(TextRenderer textRenderer, DrawContext context, Text text, int x, int y, int color) {
        context.drawCenteredTextWithShadow(textRenderer, UiFont.apply(translate(text)), x, y, color);
    }

    // Left-aligned text without translation, for labels already localised.
    public static void drawTextRaw(TextRenderer textRenderer, DrawContext context, Text text, int x, int y, int color) {
        context.drawTextWithShadow(textRenderer, UiFont.apply(text), x, y, color);
    }

    public static void renderWidget(ClickableWidget widget, DrawContext context, int mouseX, int mouseY, float delta) {
        widget.render(context, mouseX, mouseY, delta);
    }

    // Centred text without translation, for labels that carry their own styling.
    public static void drawCenteredRaw(TextRenderer textRenderer, DrawContext context, Text text, int x, int y, int color) {
        context.drawCenteredTextWithShadow(textRenderer, UiFont.apply(text), x, y, color);
    }

    // Centred, scaled, shadowless text about a point.
    //
    // The shadow is the usual 1 px offset copy in a dark colour. On a 14 px plate
    // that copy is a third of the glyph and, once the text is scaled down to fit,
    // it lands in the padding and reads as a smear beside the letters. So this
    // path draws flat text and lets the plate's own contrast carry it.
    //
    // The scale is applied through the pose matrix, which is where the cost is:
    // the glyph quads are baked with the transform already in their positions, so
    // this costs nothing at submit time. Callers size the text themselves, and
    // pass the centre point rather than a corner, because a scaled glyph box is
    // not centred on the same origin as an unscaled one.
    public static void drawCenteredFlat(TextRenderer textRenderer, DrawContext context, Text text,
                                        float cx, float cy, int color, float scale) {
        MatrixStack matrices = context.getMatrices();
        boolean ttf = !UiFont.isDefault();
        Text styled = UiFont.apply(text);
        int w = textRenderer.getWidth(styled);
        int x = Math.round(-w / 2.0f);
        matrices.push();
        if (ttf) {
            float unit = deviceUnit(scale);
            matrices.translate(snap(cx, unit), snap(cy, unit), 0.0f);
        } else {
            matrices.translate(cx, cy, 0.0f);
        }
        matrices.scale(scale, scale, 1.0f);
        // Glyph caps fill rows 0..7 of the line, so their centre sits 3.5 px below
        // the drawing origin - not at fontHeight / 2, which includes the descender.
        context.drawText(textRenderer, styled, x, -4, color, false);
        if (ttf && text.getStyle().isBold()) {
            // The TTF cut has no bold file and vanilla's fake bold (1 GUI px)
            // leaves a hollow gap, so a bold caption gets one extra pass one
            // device pixel to the right: solid stems, no hole at any GUI scale.
            matrices.push();
            matrices.translate(deviceUnit(scale), 0.0f, 0.0f);
            context.drawText(textRenderer, styled, x, -4, color, false);
            matrices.pop();
        }
        matrices.pop();
    }

    // Centred, scaled text with tracking (letter spacing): each bold glyph is
    // drawn on its own so the reference CSS letter-spacing is exact.
    public static void drawTrackedCentered(TextRenderer textRenderer, DrawContext context,
                                           Text[] chars, float cx, float cy, int color,
                                           float scale, int spacing) {
        MatrixStack matrices = context.getMatrices();
        boolean ttf = !UiFont.isDefault();
        matrices.push();
        if (ttf) {
            float unit = deviceUnit(scale);
            matrices.translate(snap(cx, unit), snap(cy, unit), 0.0f);
        } else {
            matrices.translate(cx, cy, 0.0f);
        }
        matrices.scale(scale, scale, 1.0f);
        if (ttf) {
            // A TTF face carries its own side bearings and kerning: one regular
            // run with thin spaces carrying the tracking, plus one extra pass
            // one device pixel to the right for a solid semi-bold weight.
            Text run = trackedRun(chars);
            int total = textRenderer.getWidth(run);
            int x = -total / 2;
            context.drawText(textRenderer, run, x, -4, color, false);
            matrices.push();
            matrices.translate(deviceUnit(scale), 0.0f, 0.0f);
            context.drawText(textRenderer, run, x, -4, color, false);
            matrices.pop();
        } else {
            int total = trackedWidth(textRenderer, chars, spacing);
            float x = -total / 2.0f;
            for (Text ch : chars) {
                Text styled = UiFont.apply(ch);
                int cw = textRenderer.getWidth(styled);
                context.drawText(textRenderer, styled, Math.round(x), -4, color, false);
                x += cw + spacing;
            }
        }
        matrices.pop();
    }

    public static void enableScissor(DrawContext context, int x1, int y1, int x2, int y2) {
        context.enableScissor(x1, y1, x2, y2);
    }

    public static void disableScissor(DrawContext context) {
        context.disableScissor();
    }

    // Submits everything buffered so far in this context.
    //
    // A 1.20 DrawContext does not draw: fill and the text methods append quads
    // to a shared vertex buffer that Minecraft submits at the end of the frame,
    // while owo-lib's helpers (arcs, rings, gradients) submit immediately.
    // Without flushing, the menu backdrop - drawn through the buffer - would
    // land on top of the panels drawn straight away, and the whole window would
    // disappear behind it. Cheap when nothing is pending.
    public static void flush(DrawContext context) {
        context.draw();
    }
    *///?} else {
    public static void fill(MatrixStack matrices, int x1, int y1, int x2, int y2, int color) {
        DrawableHelper.fill(matrices, x1, y1, x2, y2, color);
    }

    public static void fillGradient(MatrixStack matrices, int x1, int y1, int x2, int y2, int top, int bottom) {
        // Vanilla keeps fillGradient protected on 1.19.4, and a subclass is the
        // only way in. Using it matters: its quad carries both edge colours, so
        // a gradient is one draw call instead of one per row.
        Gradients.draw(matrices, x1, y1, x2, y2, top, bottom);
    }

    // See fillGradient above: a subclass is the only route to the protected
    // vanilla method on 1.19.4.
    private static final class Gradients extends DrawableHelper {
        private static void draw(MatrixStack matrices, int x1, int y1, int x2, int y2, int top, int bottom) {
            fillGradient(matrices, x1, y1, x2, y2, top, bottom);
        }
    }

    public static void tex(MatrixStack matrices, Identifier id, int x, int y, float u, float v,
                           int w, int h, int srcW, int srcH, int texW, int texH, int color) {
        blit(matrices, id, x, y, u, v, w, h, srcW, srcH, texW, texH, color);
    }

    // Rounded rectangle drawn as one quad through the mod's signed-distance
    // shader (see drawRounded). False when the shader is unavailable, so the
    // caller can fall back to the textured corners.
    public static boolean roundedRect(MatrixStack matrices, float x, float y, float w, float h,
                                      float radius, float thickness, int top, int bottom, boolean chamfer) {
        return drawRounded(matrices, x, y, w, h, radius, thickness, top, bottom, chamfer);
    }

    // Rounded rectangle whose colour ramps from left to right instead of top to
    // bottom: the same quad and shader as roundedRect, with the two edge colours
    // on the side vertices.
    public static boolean roundedRectH(MatrixStack matrices, float x, float y, float w, float h,
                                       float radius, int left, int right) {
        return drawRoundedH(matrices, x, y, w, h, radius, left, right);
    }

    // Anti-aliased "reset" glyph (clockwise circular arrow) drawn as one quad
    // through the same signed-distance shader. False when must fall back.
    public static boolean resetGlyph(MatrixStack matrices, float x, float y, float size,
                                     float stroke, int color) {
        return drawShapeGlyph(matrices, x, y, size, stroke, color, 2.0f);
    }

    // Anti-aliased left-pointing back arrow drawn through the same shader.
    public static boolean backGlyph(MatrixStack matrices, float x, float y, float size,
                                    float stroke, int color) {
        return drawShapeGlyph(matrices, x, y, size, stroke, color, 3.0f);
    }


    public static void drawText(TextRenderer textRenderer, MatrixStack matrices, String text, int x, int y, int color) {
        textRenderer.drawWithShadow(matrices, UiFont.apply(Text.literal(Translation.tr(text))), x, y, color);
    }

    public static void drawText(TextRenderer textRenderer, MatrixStack matrices, Text text, int x, int y, int color) {
        textRenderer.drawWithShadow(matrices, UiFont.apply(translate(text)), x, y, color);
    }

    // Left-aligned text without translation, for labels already localised.
    public static void drawTextRaw(TextRenderer textRenderer, MatrixStack matrices, Text text, int x, int y, int color) {
        textRenderer.drawWithShadow(matrices, UiFont.apply(text), x, y, color);
    }

    public static void drawCenteredText(TextRenderer textRenderer, MatrixStack matrices, String text, int x, int y, int color) {
        DrawableHelper.drawCenteredTextWithShadow(matrices, textRenderer, UiFont.apply(Text.literal(Translation.tr(text))), x, y, color);
    }

    public static void drawCenteredText(TextRenderer textRenderer, MatrixStack matrices, Text text, int x, int y, int color) {
        DrawableHelper.drawCenteredTextWithShadow(matrices, textRenderer, UiFont.apply(translate(text)), x, y, color);
    }

    public static void renderWidget(ClickableWidget widget, MatrixStack matrices, int mouseX, int mouseY, float delta) {
        widget.render(matrices, mouseX, mouseY, delta);
    }

    // Centred text without translation, for labels that carry their own styling.
    public static void drawCenteredRaw(TextRenderer textRenderer, MatrixStack matrices, Text text, int x, int y, int color) {
        DrawableHelper.drawCenteredTextWithShadow(matrices, textRenderer, UiFont.apply(text), x, y, color);
    }

    // Centred, scaled, shadowless text about a point. Same contract as the 1.20
    // overload above; see the note there for why the pose matrix carries the
    // scale and why the shadow is dropped.
    public static void drawCenteredFlat(TextRenderer textRenderer, MatrixStack matrices, Text text,
                                        float cx, float cy, int color, float scale) {
        boolean ttf = !UiFont.isDefault();
        Text styled = UiFont.apply(text);
        int w = textRenderer.getWidth(styled);
        int x = Math.round(-w / 2.0f);
        matrices.push();
        if (ttf) {
            float unit = deviceUnit(scale);
            matrices.translate(snap(cx, unit), snap(cy, unit), 0.0f);
        } else {
            matrices.translate(cx, cy, 0.0f);
        }
        matrices.scale(scale, scale, 1.0f);
        textRenderer.draw(matrices, styled, x, -4, color);
        if (ttf && text.getStyle().isBold()) {
            matrices.push();
            matrices.translate(deviceUnit(scale), 0.0f, 0.0f);
            textRenderer.draw(matrices, styled, x, -4, color);
            matrices.pop();
        }
        matrices.pop();
    }

    // Centred, scaled text with tracking (letter spacing). Same contract as the
    // 1.20 overload above.
    public static void drawTrackedCentered(TextRenderer textRenderer, MatrixStack matrices,
                                           Text[] chars, float cx, float cy, int color,
                                           float scale, int spacing) {
        // Same contract as the 1.20 overload above.
        boolean ttf = !UiFont.isDefault();
        matrices.push();
        if (ttf) {
            float unit = deviceUnit(scale);
            matrices.translate(snap(cx, unit), snap(cy, unit), 0.0f);
        } else {
            matrices.translate(cx, cy, 0.0f);
        }
        matrices.scale(scale, scale, 1.0f);
        if (ttf) {
            Text run = trackedRun(chars);
            int total = textRenderer.getWidth(run);
            int x = -total / 2;
            textRenderer.draw(matrices, run, x, -4, color);
            matrices.push();
            matrices.translate(deviceUnit(scale), 0.0f, 0.0f);
            textRenderer.draw(matrices, run, x, -4, color);
            matrices.pop();
        } else {
            int total = trackedWidth(textRenderer, chars, spacing);
            float x = -total / 2.0f;
            for (Text ch : chars) {
                Text styled = UiFont.apply(ch);
                int cw = textRenderer.getWidth(styled);
                textRenderer.draw(matrices, styled, x, -4, color);
                x += cw + spacing;
            }
        }
        matrices.pop();
    }

    public static void enableScissor(MatrixStack matrices, int x1, int y1, int x2, int y2) {
        DrawableHelper.enableScissor(x1, y1, x2, y2);
    }

    public static void disableScissor(MatrixStack matrices) {
        DrawableHelper.disableScissor();
    }

    // Nothing to flush on 1.19.4: DrawableHelper submits each quad as it is
    // drawn, so the screen is already ordered exactly as it was coded. The
    // method exists so the drawing code stays version neutral.
    public static void flush(MatrixStack matrices) {
    }
    //?}

    /**
     * A quad whose colour ramps from {@code left} to {@code right}.
     *
     * <p>Vanilla only offers a vertical gradient, so sideways falloff used to be
     * built from a row of thin vertical gradients - one draw call per band.
     * This submits the ramp as a single quad whatever the width, which is what
     * the hero bloom and the list fades use.</p>
     */
    //? if >=1.20 {
    /*public static void fillGradientH(DrawContext context, int x1, int y1, int x2, int y2,
                                     int left, int right) {
        if (x2 <= x1 || y2 <= y1) return;
        // The context buffers its quads; flushing first keeps the paint order
        // for the shapes already queued behind this ramp.
        context.draw();
        quadH(context.getMatrices(), x1, y1, x2, y2, left, right);
    }
    *///?} else {
    public static void fillGradientH(MatrixStack matrices, int x1, int y1, int x2, int y2,
                                     int left, int right) {
        if (x2 <= x1 || y2 <= y1) return;
        quadH(matrices, x1, y1, x2, y2, left, right);
    }
    //?}

    /** The shared half of {@link #fillGradientH}: one horizontal colour ramp. */
    private static void quadH(MatrixStack matrices, int x1, int y1, int x2, int y2,
                              int left, int right) {
        float la = ((left >>> 24) & 0xFF) / 255f;
        float lr = ((left >> 16) & 0xFF) / 255f;
        float lg = ((left >> 8) & 0xFF) / 255f;
        float lb = (left & 0xFF) / 255f;
        float ra = ((right >>> 24) & 0xFF) / 255f;
        float rr = ((right >> 16) & 0xFF) / 255f;
        float rg = ((right >> 8) & 0xFF) / 255f;
        float rb = (right & 0xFF) / 255f;

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        Matrix4f mat = matrices.peek().getPositionMatrix();
        Tessellator tessellator = Tessellator.getInstance();
        net.minecraft.client.render.BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        buffer.vertex(mat, x1, y2, 0.0f).color(lr, lg, lb, la).next();
        buffer.vertex(mat, x2, y2, 0.0f).color(rr, rg, rb, ra).next();
        buffer.vertex(mat, x2, y1, 0.0f).color(rr, rg, rb, ra).next();
        buffer.vertex(mat, x1, y1, 0.0f).color(lr, lg, lb, la).next();
        tessellator.draw();
    }

    // ------------------------------------------------------------------
    // Signed-distance rounded rectangles.
    //
    // A quad covers the whole shape and the fragment shader cuts the arc out
    // of it: radius, ring and chamfer all come from the distance to the box
    // edge, evaluated per fragment at device resolution. The coverage ramps
    // over one device pixel (aa = 1 / guiScale in logical units), so the arc
    // is anti-aliased and sharp at every GUI scale instead of being sampled
    // from a fixed-resolution corner texture. Low alpha is not discarded, so
    // faint tints keep their corners as well.
    //
    // The program is compiled lazily once and kept for the session: the
    // vanilla shader list only closes its own programs on a resource reload,
    // and this one has no samplers that could go stale.
    // ------------------------------------------------------------------

    private static ShaderProgram roundedProgram;
    private static GlUniform roundedCenter;
    private static GlUniform roundedHalf;
    private static GlUniform roundedShape;
    private static boolean roundedTried;

    private static boolean initRounded() {
        if (roundedTried) return roundedProgram != null;
        roundedTried = true;
        try {
            MinecraftClient client = MinecraftClient.getInstance();
            ShaderProgram program = new ShaderProgram(client.getResourceManager(), "mvp_rounded",
                    VertexFormats.POSITION_COLOR);
            GlUniform center = program.getUniform("RectCenter");
            GlUniform half = program.getUniform("RectHalf");
            GlUniform shape = program.getUniform("ShapeParams");
            if (center == null || half == null || shape == null) {
                program.close();
                return false;
            }
            roundedCenter = center;
            roundedHalf = half;
            roundedShape = shape;
            roundedProgram = program;
        } catch (Throwable t) {
            org.slf4j.LoggerFactory.getLogger("mvp-ui")
                    .warn("mvp_rounded shader unavailable, using fallback corners", t);
            roundedProgram = null;
        }
        return roundedProgram != null;
    }

    /**
     * One rounded rectangle (or ring / chamfered box) in a single quad.
     *
     * <p>The geometry is submitted in the coordinates of the position matrix
     * (the CPU applies that matrix to the vertices), so the centre and half
     * extents handed to the shader are transformed the same way. Under the
     * usual identity GUI matrix that is simply the rectangle itself.</p>
     *
     * @param radius    corner radius or chamfer cut, clamped to half the
     *                  smaller side by both this method and the shader
     * @param thickness ring width in logical pixels; 0 draws a solid shape
     * @param chamfer   true for 45 degree cut corners instead of arcs
     * @return true when drawn; false when the shader is unavailable
     */
    private static boolean drawRounded(MatrixStack matrices, float x, float y, float w, float h,
                                       float radius, float thickness, int top, int bottom, boolean chamfer) {
        return drawRounded(matrices, x, y, w, h, radius, thickness, bottom, bottom, top, top, chamfer);
    }

    /** Same quad with the ramp running left to right instead of top to bottom. */
    private static boolean drawRoundedH(MatrixStack matrices, float x, float y, float w, float h,
                                        float radius, int left, int right) {
        return drawRounded(matrices, x, y, w, h, radius, 0.0f, left, right, right, left, false);
    }

    /**
     * SDF icon (reset ring or back arrow, chosen by {@code mode}) in a single
     * quad through the shape shader. The glyph is evaluated in normalised
     * quadrant space, so it stays razor sharp at every GUI scale.
     *
     * @param size   side of the square quad in logical pixels
     * @param stroke stroke width in logical pixels
     * @param mode   shader mode: 2 reset ring, 3 back arrow
     */
    private static boolean drawShapeGlyph(MatrixStack matrices, float x, float y, float size,
                                          float stroke, int color, float mode) {
        if (size <= 0.0f) return true;
        if (!initRounded()) return false;

        Matrix4f mat = matrices.peek().getPositionMatrix();
        Vector3f a = mat.transformPosition(new Vector3f(x, y, 0.0f));
        Vector3f b = mat.transformPosition(new Vector3f(x + size, y + size, 0.0f));
        float minX = Math.min(a.x, b.x);
        float maxX = Math.max(a.x, b.x);
        float minY = Math.min(a.y, b.y);
        float maxY = Math.max(a.y, b.y);
        float lw = maxX - minX;
        float lh = maxY - minY;
        if (lw <= 0.0f || lh <= 0.0f) return true;
        float unit = Math.max(0.0001f, Math.max(lw / size, lh / size));
        float half = Math.max(0.0001f, Math.min(lw, lh) * 0.5f);

        MinecraftClient client = MinecraftClient.getInstance();
        double gui = client != null && client.getWindow() != null ? client.getWindow().getScaleFactor() : 1.0;
        float aa = (float) (1.0 / (Math.max(1.0, gui) * unit)) / half;
        float thickness = Math.max(0.02f, stroke * unit / half);

        roundedCenter.set((minX + maxX) * 0.5f, (minY + maxY) * 0.5f);
        roundedHalf.set(lw * 0.5f, lh * 0.5f);
        roundedShape.set(0.0f, thickness, aa, mode);

        float[] c = rgba(color);
        RenderSystem.setShader(() -> roundedProgram);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        Tessellator tessellator = Tessellator.getInstance();
        net.minecraft.client.render.BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        buffer.vertex(mat, x, y + size, 0.0f).color(c[1], c[2], c[3], c[0]).next();
        buffer.vertex(mat, x + size, y + size, 0.0f).color(c[1], c[2], c[3], c[0]).next();
        buffer.vertex(mat, x + size, y, 0.0f).color(c[1], c[2], c[3], c[0]).next();
        buffer.vertex(mat, x, y, 0.0f).color(c[1], c[2], c[3], c[0]).next();
        tessellator.draw();
        return true;
    }

    /** ARGB int to the {a, r, g, b} floats the buffer builder takes. */
    private static float[] rgba(int color) {
        return new float[]{
                ((color >>> 24) & 0xFF) / 255f,
                ((color >> 16) & 0xFF) / 255f,
                ((color >> 8) & 0xFF) / 255f,
                (color & 0xFF) / 255f
        };
    }

    /** Corner colours in the quad's own vertex order: bottom-left, bottom-right, top-right, top-left. */
    private static boolean drawRounded(MatrixStack matrices, float x, float y, float w, float h,
                                       float radius, float thickness,
                                       int bl, int br, int tr, int tl, boolean chamfer) {
        if (w <= 0.0f || h <= 0.0f) return true;
        if (!initRounded()) return false;

        Matrix4f mat = matrices.peek().getPositionMatrix();
        Vector3f a = mat.transformPosition(new Vector3f(x, y, 0.0f));
        Vector3f b = mat.transformPosition(new Vector3f(x + w, y + h, 0.0f));
        float minX = Math.min(a.x, b.x);
        float maxX = Math.max(a.x, b.x);
        float minY = Math.min(a.y, b.y);
        float maxY = Math.max(a.y, b.y);
        float lw = maxX - minX;
        float lh = maxY - minY;
        if (lw <= 0.0f || lh <= 0.0f) return true;
        // Local units per logical pixel, for matrices carrying a scale.
        float unit = Math.max(0.0001f, Math.max(lw / w, lh / h));
        float maxR = Math.min(lw, lh) * 0.5f;
        float r = Math.max(0.0f, Math.min(radius * unit, maxR));
        float t = Math.max(0.0f, thickness * unit);

        MinecraftClient client = MinecraftClient.getInstance();
        double gui = client != null && client.getWindow() != null ? client.getWindow().getScaleFactor() : 1.0;
        float aa = (float) (1.0 / (Math.max(1.0, gui) * unit));

        roundedCenter.set((minX + maxX) * 0.5f, (minY + maxY) * 0.5f);
        roundedHalf.set(lw * 0.5f, lh * 0.5f);
        roundedShape.set(r, t, aa, chamfer ? 1.0f : 0.0f);

        float[] cTL = rgba(tl);
        float[] cTR = rgba(tr);
        float[] cBR = rgba(br);
        float[] cBL = rgba(bl);

        RenderSystem.setShader(() -> roundedProgram);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        Tessellator tessellator = Tessellator.getInstance();
        net.minecraft.client.render.BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        buffer.vertex(mat, x, y + h, 0.0f).color(cBL[1], cBL[2], cBL[3], cBL[0]).next();
        buffer.vertex(mat, x + w, y + h, 0.0f).color(cBR[1], cBR[2], cBR[3], cBR[0]).next();
        buffer.vertex(mat, x + w, y, 0.0f).color(cTR[1], cTR[2], cTR[3], cTR[0]).next();
        buffer.vertex(mat, x, y, 0.0f).color(cTL[1], cTL[2], cTL[3], cTL[0]).next();
        tessellator.draw();
        return true;
    }

    /**
     * One textured, tinted quad submitted straight away.
     *
     * <p>The tint is a per-vertex colour rather than the shader's colour
     * modulator. Setting the modulator looked simpler, but the uniform is only
     * uploaded when the bound program changes, so on a run of blits the tint
     * silently kept the value from the previous program and every corner came
     * out white. A vertex colour is part of the quad and cannot go stale.</p>
     */
    private static void blit(MatrixStack matrices, Identifier id, int x, int y, float u, float v,
                             int w, int h, int srcW, int srcH, int texW, int texH, int color) {
        if (w <= 0 || h <= 0) return;
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;
        float a = ((color >>> 24) & 0xFF) / 255f;
        float u0 = u / texW;
        float u1 = (u + srcW) / texW;
        float v0 = v / texH;
        float v1 = (v + srcH) / texH;

        // Identical to vanilla's own textured quad: the sampler is recorded on
        // RenderSystem and pushed when the batch is uploaded, so no manual bind
        // is needed - and a manual bind costs a GL round trip per corner, which
        // measured up to 35 ms per frame when it was tried.
        RenderSystem.setShaderTexture(0, id);
        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        Matrix4f mat = matrices.peek().getPositionMatrix();
        Tessellator tessellator = Tessellator.getInstance();
        net.minecraft.client.render.BufferBuilder buffer = tessellator.getBuffer();
        // The layout has to match the program it is drawn with. The
        // position_tex_color shader reads Position, UV0, Color in that order, so
        // the format is POSITION_TEXTURE_COLOR and the calls go texture then
        // colour. Using POSITION_COLOR_TEXTURE put the colour bytes where the
        // shader expected the UV and vice versa, which is why every corner
        // sampled a random colour from the atlas and showed up as a bright
        // block instead of an arc.
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        buffer.vertex(mat, x, y + h, 0.0f).texture(u0, v1).color(r, g, b, a).next();
        buffer.vertex(mat, x + w, y + h, 0.0f).texture(u1, v1).color(r, g, b, a).next();
        buffer.vertex(mat, x + w, y, 0.0f).texture(u1, v0).color(r, g, b, a).next();
        buffer.vertex(mat, x, y, 0.0f).texture(u0, v0).color(r, g, b, a).next();
        tessellator.draw();
    }

    /** Bold single-glyph nodes for {@link #drawTrackedCentered}, built once. */
    public static Text[] tracked(String text) {
        Text[] out = new Text[text.length()];
        for (int i = 0; i < out.length; i++) {
            out[i] = Text.literal(String.valueOf(text.charAt(i))).formatted(Formatting.BOLD);
        }
        return out;
    }

    /** Thin space that carries the caption tracking between TTF glyphs (see the font JSONs). */
    private static final char TRACKING_SPACE = '\u2009';

    /** One regular run for a TTF caption; the thin spaces carry the tracking. */
    private static Text trackedRun(Text[] chars) {
        StringBuilder sb = new StringBuilder(chars.length * 2);
        for (int i = 0; i < chars.length; i++) {
            if (i > 0) sb.append(TRACKING_SPACE);
            sb.append(chars[i].getString());
        }
        return UiFont.apply(Text.literal(sb.toString()));
    }

    /** Size of one device pixel in the scaled caption space, for a 1:1 glyph sample. */
    private static float deviceUnit(float scale) {
        MinecraftClient client = MinecraftClient.getInstance();
        double gui = client != null && client.getWindow() != null ? client.getWindow().getScaleFactor() : 1.0;
        float s = scale > 0.0f ? scale : 1.0f;
        return (float) (1.0 / (Math.max(1.0, gui) * s));
    }

    /** Snaps a coordinate to the device pixel grid. */
    private static float snap(float value, float unit) {
        return Math.round(value / unit) * unit;
    }

    /** Unscaled width of a tracked run, gaps between glyphs included. */
    public static int trackedWidth(TextRenderer font, Text[] chars, int spacing) {
        if (!UiFont.isDefault()) return font.getWidth(trackedRun(chars));
        int total = 0;
        for (int i = 0; i < chars.length; i++) {
            total += font.getWidth(UiFont.apply(chars[i]));
            if (i + 1 < chars.length) total += spacing;
        }
        return total;
    }

    private static Text translate(Text text) {
        if (text == null) return null;
        String raw = text.getString();
        String translated = Translation.tr(raw);
        return translated.equals(raw) ? text : Text.literal(translated).setStyle(text.getStyle());
    }
}
