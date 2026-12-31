package me.Gabix.core;

import me.Gabix.api.WindowFocusEvent;
import me.Gabix.api.WindowFocusListener;

/**
 * Whether the game window currently has the keyboard focus.
 *
 * <p>The event-driven flag is updated by the focus hook; the HUD's
 * "pause when the window is inactive" option reads it through this class.</p>
 */
public final class WindowFocusState implements WindowFocusListener {
    private static volatile boolean focused = true;
    private static boolean registered = false;

    private WindowFocusState() {
    }

    public static synchronized void init() {
        if (registered) return;
        registered = true;
        WindowFocusEvent.register(new WindowFocusState());
    }

    public static boolean isFocused() {
        return focused;
    }

    @Override
    public void onFocusGained() {
        focused = true;
    }

    @Override
    public void onFocusLost() {
        focused = false;
    }
}
