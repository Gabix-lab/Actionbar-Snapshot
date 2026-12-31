package me.Gabix.ui;

import me.Gabix.core.GuiCompat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?} else {
import net.minecraft.client.util.math.MatrixStack;
//?}

import java.util.ArrayList;

/**
 * Vector icons for the setting cards: the four stroke SVG icons of the
 * reference card grid (crown, speedometer, mouse, clock) plus matching icons
 * for the remaining section tints and the card's settings gear.
 *
 * <p>The HTML draws each icon as a 24x24 viewBox SVG with {@code fill: none},
 * {@code stroke: currentColor}, round caps and joins. The game has no SVG
 * pipeline, so the same path data is baked once into a small texture: every
 * texel stores the anti-aliased coverage of the stroke distance field. Each
 * icon is then a single tinted blit, and its colour - including hover
 * brightening and the menu's opening fade - is the vertex colour.</p>
 */
public final class UiGlyph {

    public static final int CROWN = 0;
    public static final int GAUGE = 1;
    public static final int SUN = 2;
    public static final int GRID = 3;
    public static final int TERMINAL = 4;
    public static final int CUBE = 5;
    public static final int LAYERS = 6;
    public static final int BOLT = 7;
    public static final int SCREEN = 8;
    public static final int FLAME = 9;
    public static final int DROP = 10;
    public static final int EYE = 11;
    public static final int PULSE = 12;
    public static final int DOT = 13;
    public static final int MOUSE = 14;
    public static final int CLOCK = 15;
    public static final int GEAR = 16;
    private static final int COUNT = 17;

    /** Texels per baked icon; the 24 unit viewBox is sampled onto this grid. */
    private static final int RES = 64;
    /** The reference SVG viewBox side. */
    private static final float VIEW = 24.0f;

    private static final String[] NAME = {
            "crown", "gauge", "sun", "grid", "terminal", "cube", "layers",
            "bolt", "screen", "flame", "drop", "eye", "pulse", "dot",
            "mouse", "clock", "gear"};

    /** Path data, copied from the reference SVG icons (lucide/feather style). */
    private static final String[] PATH = {
            // crown
            "M3 18h18l-2-9-4.5 4L12 7l-2.5 6L5 9l-2 9zM3 20h18",
            // gauge
            "M4.5 17.5A9 9 0 1 1 19.5 17.5M12 13l4-4",
            // sun
            "M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41"
                    + "M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41",
            // grid (rounded rectangles below)
            null,
            // terminal
            "M4 17l6-6-6-6M12 19h8",
            // cube / box
            "M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8"
                    + "a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z"
                    + "M3.27 6.96L12 12.01l8.73-5.05M12 22.08V12",
            // layers
            "M12 2L2 7l10 5 10-5-10-5zM2 17l10 5 10-5M2 12l10 5 10-5",
            // bolt
            "M13 2L3 14h9l-1 8 10-12h-9l1-8z",
            // screen
            "M8 21h8M12 18v3",
            // flame
            "M12 2a6 6 0 0 0-6 6l1 6a5 5 0 0 0 10 0l1-6a6 6 0 0 0-6-6z",
            // drop
            "M12 2.69l5.66 5.66a8 8 0 1 1-11.31 0z",
            // eye
            "M2 12A10 6.5 0 0 1 22 12A10 6.5 0 0 1 2 12z",
            // pulse
            "M22 12h-4l-3 9L9 3l-3 9H2",
            // dot
            null,
            // mouse
            "M12 3v7",
            // clock
            "M12 9v4l2.5 2.5M9.5 2h5M12 2v3",
            // gear (reference lucide settings icon)
            "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06"
                    + "a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09"
                    + "A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06"
                    + "a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3"
                    + "a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06"
                    + "a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3"
                    + "a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06"
                    + "a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21"
                    + "a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"};

    /** Stroked circles per icon, as cx, cy, r triples. */
    private static final float[][] CIRCLES = {
            null,
            {12, 13, 1.5f},
            {12, 12, 4},
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            {12, 12, 3},
            null,
            {12, 12, 8, 12, 12, 2.5f},
            null,
            {12, 13, 8},
            {12, 12, 3}};

    /** Stroked rounded rectangles per icon, as x, y, w, h, rx rows of five. */
    private static final float[][] RECTS = {
            null, null, null,
            {3, 3, 7, 7, 1, 14, 3, 7, 7, 1, 14, 14, 7, 7, 1, 3, 14, 7, 7, 1},
            null, null, null, null,
            {2, 4, 20, 14, 2},
            null, null, null, null, null, null,
            {6, 3, 12, 18, 6},
            null, null};

    /** Stroke width in viewBox units; the reference uses 2.1 and 2 for the gear. */
    private static final float STROKE = 2.1f;
    private static final float GEAR_STROKE = 2.0f;

    private static final Identifier[] CACHE = new Identifier[COUNT];

    private UiGlyph() {
    }

    /** Picks the glyph that suits a card's section tint. */
    public static int forTint(int tint) {
        switch (tint & 0xFFFFFF) {
            case 0xFF8A8A: case 0xCC0000: return CROWN;
            case 0xAAAA00: case 0xFF6060: case 0xFFD040: return GAUGE;
            case 0xE8C86A: return SUN;
            case 0x7BE08A: case 0x226C8F: return GRID;
            case 0xFF7A7A: return TERMINAL;
            case 0x8CE0B0: case 0x55AA55: case 0x60FF60: return CUBE;
            case 0x9BB8FF: case 0x60C0FF: case 0x80FFFF: return LAYERS;
            case 0xAA2222: case 0xFF5050: case 0xD060FF: return DOT;
            case 0x6CC4FF: case 0x40FFC0: case 0xFFA040: return SCREEN;
            case 0x30C060: case 0xAA5500: case 0xFF8040: return BOLT;
            case 0x00AACC: return DROP;
            case 0xCC5500: return FLAME;
            case 0x704090: case 0xAA88AA: return EYE;
            case 0x20A0C0: case 0x40C0FF: return PULSE;
            default: return BOLT;
        }
    }

    //? if >=1.20 {
    /*private static DrawContext ctx;

    public static void draw(DrawContext m, int kind, int x, int y, int size, int color) {
        ctx = m;
        paint(kind, x, y, size, color);
    }
    *///?} else {
    private static MatrixStack ctx;

    public static void draw(MatrixStack m, int kind, int x, int y, int size, int color) {
        ctx = m;
        paint(kind, x, y, size, color);
    }
    //?}

    private static void paint(int kind, int x, int y, int size, int color) {
        if (size <= 0 || (color >>> 24) == 0) return;
        if (kind < 0 || kind >= COUNT) kind = BOLT;
        Identifier id = texture(kind);
        GuiCompat.tex(ctx, id, x, y, 0, 0, size, size, RES, RES, RES, RES, color);
    }

    /** Baked texture for an icon, rebuilt when the texture manager drops it (F3+T). */
    private static Identifier texture(int kind) {
        MinecraftClient client = MinecraftClient.getInstance();
        Identifier known = CACHE[kind];
        if (known != null && client != null && client.getTextureManager().getTexture(known) != null) {
            return known;
        }
        Identifier created = bake(kind, client);
        CACHE[kind] = created;
        return created;
    }

    private static Identifier bake(int kind, MinecraftClient client) {
        ArrayList<float[]> segs = new ArrayList<>();
        if (PATH[kind] != null) parsePath(PATH[kind], segs);
        float[] rects = RECTS[kind];
        if (rects != null) {
            for (int i = 0; i + 4 < rects.length; i += 5) {
                roundedRect(segs, rects[i], rects[i + 1], rects[i + 2], rects[i + 3], rects[i + 4]);
            }
        }
        float[] circles = CIRCLES[kind];
        float half = (kind == GEAR ? GEAR_STROKE : STROKE) / 2.0f;
        float pix = VIEW / RES;

        NativeImage image = new NativeImage(RES, RES, true);
        for (int j = 0; j < RES; j++) {
            float py = (j + 0.5f) * pix;
            for (int i = 0; i < RES; i++) {
                float px = (i + 0.5f) * pix;
                float d = Float.MAX_VALUE;
                for (int s = 0; s < segs.size(); s++) {
                    float[] l = segs.get(s);
                    float v = distSeg(px, py, l[0], l[1], l[2], l[3]);
                    if (v < d) d = v;
                }
                if (circles != null) {
                    for (int c = 0; c + 2 < circles.length; c += 3) {
                        float dx = px - circles[c];
                        float dy = py - circles[c + 1];
                        float v = Math.abs((float) Math.sqrt(dx * dx + dy * dy) - circles[c + 2]);
                        if (v < d) d = v;
                    }
                }
                float cov = (half - d) / pix + 0.5f;
                if (cov < 0f) cov = 0f;
                if (cov > 1f) cov = 1f;
                int alpha = Math.round(cov * 255.0f);
                image.setColor(i, j, (alpha << 24) | 0x00FFFFFF);
            }
        }

        Identifier identifier = new Identifier("mvp", "ui/icon_v1_" + NAME[kind]);
        NativeImageBackedTexture texture = new NativeImageBackedTexture(image);
        if (client == null) {
            texture.close();
            return identifier;
        }
        client.getTextureManager().registerTexture(identifier, texture);
        // Upload once and enable linear filtering, like the rounded-edge pieces.
        texture.upload();
        texture.setFilter(true, false);
        return identifier;
    }

    // ------------------------------------------------------------------
    // Geometry helpers (bake time only)
    // ------------------------------------------------------------------

    private static float distSeg(float px, float py, float x1, float y1, float x2, float y2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float l2 = dx * dx + dy * dy;
        if (l2 <= 1e-12f) {
            float ex = px - x1;
            float ey = py - y1;
            return (float) Math.sqrt(ex * ex + ey * ey);
        }
        float t = ((px - x1) * dx + (py - y1) * dy) / l2;
        if (t < 0f) t = 0f;
        if (t > 1f) t = 1f;
        float ex = px - (x1 + t * dx);
        float ey = py - (y1 + t * dy);
        return (float) Math.sqrt(ex * ex + ey * ey);
    }

    /**
     * A tiny SVG path reader: absolute and relative M/L/H/V/A/Z, which is all
     * the icon paths above use. Arcs are flattened into short segments; round
     * caps and joins then come for free from the capsule distance field.
     */
    private static final class Cursor {
        final String d;
        int i;

        Cursor(String d) {
            this.d = d;
        }

        void ws() {
            while (i < d.length()) {
                char ch = d.charAt(i);
                if (ch == ' ' || ch == ',' || ch == '\t' || ch == '\r' || ch == '\n') i++;
                else break;
            }
        }

        boolean end() {
            ws();
            return i >= d.length();
        }

        boolean letter() {
            ws();
            return i < d.length() && Character.isLetter(d.charAt(i));
        }

        char take() {
            return d.charAt(i++);
        }

        float num() {
            ws();
            int start = i;
            if (i < d.length() && (d.charAt(i) == '+' || d.charAt(i) == '-')) i++;
            boolean seen = false;
            while (i < d.length() && Character.isDigit(d.charAt(i))) { i++; seen = true; }
            if (i < d.length() && d.charAt(i) == '.') {
                i++;
                while (i < d.length() && Character.isDigit(d.charAt(i))) { i++; seen = true; }
            }
            return seen ? Float.parseFloat(d.substring(start, i)) : 0f;
        }
    }

    private static void parsePath(String d, ArrayList<float[]> out) {
        Cursor cur = new Cursor(d);
        char cmd = 0;
        float cx = 0, cy = 0, sx = 0, sy = 0;
        while (!cur.end()) {
            if (cur.letter()) {
                cmd = cur.take();
                if (cmd == 'Z' || cmd == 'z') {
                    if (cx != sx || cy != sy) out.add(new float[]{cx, cy, sx, sy});
                    cx = sx;
                    cy = sy;
                    cmd = 0;
                    continue;
                }
            } else if (cmd == 0) {
                break;
            } else if (cmd == 'M') {
                cmd = 'L';
            } else if (cmd == 'm') {
                cmd = 'l';
            }
            boolean rel = Character.isLowerCase(cmd);
            char c = Character.toUpperCase(cmd);
            switch (c) {
                case 'M': {
                    float x = cur.num();
                    float y = cur.num();
                    if (rel) { x += cx; y += cy; }
                    cx = x; cy = y; sx = cx; sy = cy;
                    cmd = rel ? 'l' : 'L';
                    break;
                }
                case 'L': {
                    float x = cur.num();
                    float y = cur.num();
                    if (rel) { x += cx; y += cy; }
                    out.add(new float[]{cx, cy, x, y});
                    cx = x; cy = y;
                    break;
                }
                case 'H': {
                    float x = cur.num();
                    if (rel) x += cx;
                    out.add(new float[]{cx, cy, x, cy});
                    cx = x;
                    break;
                }
                case 'V': {
                    float y = cur.num();
                    if (rel) y += cy;
                    out.add(new float[]{cx, cy, cx, y});
                    cy = y;
                    break;
                }
                case 'A': {
                    float rx = cur.num();
                    float ry = cur.num();
                    float phi = cur.num();
                    boolean large = cur.num() != 0;
                    boolean sweep = cur.num() != 0;
                    float x = cur.num();
                    float y = cur.num();
                    if (rel) { x += cx; y += cy; }
                    arc(out, cx, cy, rx, ry, phi, large, sweep, x, y);
                    cx = x; cy = y;
                    break;
                }
                default:
                    return;
            }
        }
    }

    /** Flattens an SVG endpoint arc from (x1,y1) to (x2,y2) into segments. */
    private static void arc(ArrayList<float[]> out, float x1, float y1, float rx, float ry,
                            float phiDeg, boolean large, boolean sweep, float x2, float y2) {
        if (rx == 0f || ry == 0f || (x1 == x2 && y1 == y2)) {
            if (x1 != x2 || y1 != y2) out.add(new float[]{x1, y1, x2, y2});
            return;
        }
        double rxa = Math.abs(rx);
        double rya = Math.abs(ry);
        double phi = Math.toRadians(((phiDeg % 360.0) + 360.0) % 360.0);
        double cp = Math.cos(phi);
        double sp = Math.sin(phi);
        double dx = (x1 - x2) / 2.0;
        double dy = (y1 - y2) / 2.0;
        double x1p = cp * dx + sp * dy;
        double y1p = -sp * dx + cp * dy;
        double lam = x1p * x1p / (rxa * rxa) + y1p * y1p / (rya * rya);
        if (lam > 1.0) {
            double s = Math.sqrt(lam);
            rxa *= s;
            rya *= s;
        }
        double num = rxa * rxa * rya * rya - rxa * rxa * y1p * y1p - rya * rya * x1p * x1p;
        double den = rxa * rxa * y1p * y1p + rya * rya * x1p * x1p;
        double co = den > 0 ? Math.sqrt(Math.max(0.0, num / den)) : 0.0;
        if (large == sweep) co = -co;
        double cxp = co * rxa * y1p / rya;
        double cyp = -co * rya * x1p / rxa;
        double cx = cp * cxp - sp * cyp + (x1 + x2) / 2.0;
        double cy = sp * cxp + cp * cyp + (y1 + y2) / 2.0;

        double ux = (x1p - cxp) / rxa;
        double uy = (y1p - cyp) / rya;
        double vx = (-x1p - cxp) / rxa;
        double vy = (-y1p - cyp) / rya;
        double t1 = angle(1, 0, ux, uy);
        double dt = angle(ux, uy, vx, vy);
        if (!sweep && dt > 0) dt -= 2 * Math.PI;
        if (sweep && dt < 0) dt += 2 * Math.PI;
        int steps = Math.max(2, (int) Math.ceil(Math.abs(dt) / (Math.PI / 12.0)));
        float px = x1, py = y1;
        for (int k = 1; k <= steps; k++) {
            double a = t1 + dt * k / steps;
            double ex = rxa * Math.cos(a);
            double ey = rya * Math.sin(a);
            float qx = (float) (cp * ex - sp * ey + cx);
            float qy = (float) (sp * ex + cp * ey + cy);
            if (k == steps) { qx = x2; qy = y2; }
            out.add(new float[]{px, py, qx, qy});
            px = qx; py = qy;
        }
    }

    private static double angle(double ux, double uy, double vx, double vy) {
        double dot = ux * vx + uy * vy;
        double len = Math.sqrt((ux * ux + uy * uy) * (vx * vx + vy * vy));
        double a = len > 0 ? Math.acos(Math.max(-1.0, Math.min(1.0, dot / len))) : 0.0;
        if (ux * vy - uy * vx < 0) a = -a;
        return a;
    }

    /** Stroked rounded rectangle, as four lines and four quarter arcs. */
    private static void roundedRect(ArrayList<float[]> out, float x, float y,
                                    float w, float h, float r) {
        r = Math.max(0f, Math.min(r, Math.min(w / 2f, h / 2f)));
        if (r <= 0f) {
            out.add(new float[]{x, y, x + w, y});
            out.add(new float[]{x + w, y, x + w, y + h});
            out.add(new float[]{x + w, y + h, x, y + h});
            out.add(new float[]{x, y + h, x, y});
            return;
        }
        out.add(new float[]{x + r, y, x + w - r, y});
        arc(out, x + w - r, y, r, r, 0, false, true, x + w, y + r);
        out.add(new float[]{x + w, y + r, x + w, y + h - r});
        arc(out, x + w, y + h - r, r, r, 0, false, true, x + w - r, y + h);
        out.add(new float[]{x + w - r, y + h, x + r, y + h});
        arc(out, x + r, y + h, r, r, 0, false, true, x, y + h - r);
        out.add(new float[]{x, y + h - r, x, y + r});
        arc(out, x, y + r, r, r, 0, false, true, x + r, y);
    }
}
