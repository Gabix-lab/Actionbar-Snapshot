package me.Gabix.ui;

import java.util.HashMap;
import java.util.Map;

/**
 * Time-based easing for hover states and the opening fade.
 *
 * <p>The screens get a {@code delta} argument, but it is the tick partial, not
 * the frame time, and rows are drawn from inside a list widget that has no
 * delta of its own. Animating against the wall clock instead makes the motion
 * identical at 30, 60 or 240 fps and needs no plumbing.</p>
 *
 * <p>Every value is looked up by a string key. The map is small (one entry per
 * hovered row at most) and is pruned when it grows, so scrolling through a long
 * list for a while cannot leak.</p>
 */
public final class UiAnim {

    /** Hover fade time constant, in milliseconds. */
    private static final double HOVER_TAU = 45.0;
    /** Opening fade duration, in milliseconds. */
    private static final double OPEN_MS = 170.0;

    private static final Map<String, Node> NODES = new HashMap<>(64);
    private static long openedAt = 0L;

    private UiAnim() {
    }

    private static final class Node {
        float value;
        long stamp;
    }

    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    /** Starts the opening fade. Called from each screen's {@code init}. */
    public static void beginOpen() {
        openedAt = now();
        NODES.clear();
    }

    /**
     * Opening fade, 0 to 1.
     *
     * <p>Used as an alpha multiplier so the window appears instead of popping.
     * When animations are switched off in the theme it is simply 1.</p>
     */
    public static float appear() {
        if (!UiTheme.animations()) return 1.0f;
        long elapsed = now() - openedAt;
        if (elapsed <= 0) return 0.0f;
        return ease(Math.min(1.0f, (float) (elapsed / OPEN_MS)));
    }

    /**
     * Moves a named value towards {@code target}, frame-rate independently.
     *
     * <p>Returns the eased position, so a caller can go straight from a boolean
     * hover to a 0..1 blend without keeping state of its own.</p>
     */
    public static float towards(String key, boolean target) {
        return towards(key, target ? 1.0f : 0.0f);
    }

    public static float towards(String key, float target) {
        return towards(key, target, HOVER_TAU);
    }

    /**
     * Same as {@link #towards(String, float)}, with a custom time constant.
     *
     * <p>Small controls need a longer fade than a hover highlight: a switch
     * knob that jumps in 45 ms reads as a glitch, while a row highlight that
     * took 120 ms would lag behind the cursor.</p>
     */
    public static float towards(String key, float target, double tauMs) {
        if (!UiTheme.animations()) return target;

        long time = now();
        Node node = NODES.get(key);
        if (node == null) {
            // First sight of this key: start where the target is, otherwise
            // the first frame of every row would animate in from zero.
            node = new Node();
            node.value = target;
            node.stamp = time;
            NODES.put(key, node);
            return target;
        }

        long elapsed = time - node.stamp;
        node.stamp = time;
        if (elapsed > 0) {
            double factor = 1.0 - Math.exp(-elapsed / Math.max(1.0, tauMs));
            node.value += (target - node.value) * (float) factor;
            if (Math.abs(target - node.value) < 0.004f) node.value = target;
        }

        if (NODES.size() > 256) {
            // Scrolling a long list and rebuilding rows on a category switch
            // both mint fresh keys, so the map has to stay bounded. It used to
            // be cleared outright, which reset every other control's position
            // mid-travel - a switch that was sliding snapped to its target and
            // every hover highlight jumped. Only entries nobody has touched for
            // a while are dropped instead; the node in hand is always kept.
            long cutoff = time - 1000L;
            NODES.entrySet().removeIf(e -> e.getValue().stamp < cutoff);
            if (NODES.size() > 256) {
                NODES.clear();
                NODES.put(key, node);
            }
        }
        return node.value;
    }

    /**
     * Eases a raw 0..1 progress: fast start, gentle landing.
     */
    public static float ease(float t) {
        float x = Math.max(0.0f, Math.min(1.0f, t));
        return 1.0f - (1.0f - x) * (1.0f - x) * (1.0f - x);
    }

    /**
     * Smoothstep: zero speed at both ends.
     *
     * <p>Applied on top of {@link #towards} for controls that should settle
     * rather than decelerate into the target, which is what makes a switch
     * knob look physical instead of damped.</p>
     */
    public static float smooth(float t) {
        float x = Math.max(0.0f, Math.min(1.0f, t));
        return x * x * (3.0f - 2.0f * x);
    }
}
