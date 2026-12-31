package me.Gabix.diag;

import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;
import me.Gabix.core.GuiCompat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
//? if >=1.20 {
/*import net.minecraft.client.gui.DrawContext;
*///?} else {
import net.minecraft.client.util.math.MatrixStack;
//?}

/**
 * Optional on-screen diagnostics panel.
 *
 * <p>Plain ASCII only: {@link me.Gabix.core.Translation} rewrites accented
 * strings, and these numbers must never be touched. The panel goes to the
 * top-left corner, under the vanilla F3 text position, and is only drawn when
 * the config toggle is on.</p>
 *
 * <p>The numbers are refreshed a few times per second rather than every frame.
 * At high frame rates the render loop runs over a thousand times per second,
 * and formatting seven strings plus measuring their width that often would
 * cost more than the diagnostics panel is worth. A 200 ms refresh is still
 * readable, because the eye cannot follow faster updates than that anyway.</p>
 */
public final class DiagnosticsOverlay {

    private static final long REFRESH_NS = 200_000_000L;

    private static String[] lines = new String[0];
    private static int widest;
    private static long lastRefreshNs;

    private DiagnosticsOverlay() {
    }

    public static boolean enabled() {
        StorageConfig config = ConfigStore.get();
        return config != null && config.sectionDiagnostics && config.perfDiagnosticsOverlay;
    }

    private static void refresh(TextRenderer textRenderer) {
        long now = System.nanoTime();
        if (now - lastRefreshNs < REFRESH_NS && lines.length > 0) return;
        lastRefreshNs = now;

        lines = PerfDiagnostics.overlayLines();
        int max = 0;
        for (String line : lines) {
            max = Math.max(max, textRenderer.getWidth(line));
        }
        widest = max;
    }

    //? if >=1.20 {
    /*public static void render(DrawContext context) {
        if (!enabled()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) return;

        TextRenderer textRenderer = client.textRenderer;
        refresh(textRenderer);
        if (lines.length == 0) return;

        GuiCompat.fill(context, 2, 2, widest + 14, lines.length * 10 + 10, 0x99000000);
        int y = 7;
        for (String line : lines) {
            GuiCompat.drawText(textRenderer, context, line, 7, y, 0xFFFFFFFF);
            y += 10;
        }
    }
    *///?} else {
    public static void render(MatrixStack matrices) {
        if (!enabled()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) return;

        TextRenderer textRenderer = client.textRenderer;
        refresh(textRenderer);
        if (lines.length == 0) return;

        GuiCompat.fill(matrices, 2, 2, widest + 14, lines.length * 10 + 10, 0x99000000);
        int y = 7;
        for (String line : lines) {
            GuiCompat.drawText(textRenderer, matrices, line, 7, y, 0xFFFFFFFF);
            y += 10;
        }
    }
    //?}
}
