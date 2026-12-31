package me.Gabix.chunk;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.chunk.ChunkBuilder;

/**
 * Per-chunk fade-in alpha.
 *
 * <p>The fade start time lives on the chunk itself ({@link ChunkBuildState}),
 * so the per-draw lookup is a field read. The previous version kept a
 * {@code ConcurrentHashMap<BuiltChunk, Long>} and read it for every chunk of
 * every render layer, which meant a hash lookup plus a boxed {@code Long} per
 * chunk per frame while chunks were streaming in.</p>
 *
 * <p>{@link #activeFades} is only a hint that lets the draw path skip the work
 * entirely when nothing is fading. It may over-count (a chunk rebuilt while it
 * is fading), which costs one extra check and is corrected by the timeout in
 * {@link #beginFrame()}; it never under-counts, which would skip a real
 * fade.</p>
 */
public final class ChunkFadeManager {

    private static final boolean SODIUM_LOADED = FabricLoader.getInstance().isModLoaded("sodium");

    /** The chunk whose buffer was requested last. Render thread only. */
    private static ChunkBuilder.BuiltChunk currentChunk;

    private static boolean fadeApplied = false;
    private static boolean initialized;

    private static long skipWindowStart = System.currentTimeMillis();

    /** Number of chunks that may still be fading; see the class comment. */
    private static int activeFades;
    private static long lastFadeStartMs;

    /** Per-frame copies of the fade settings; see {@link #beginFrame()}. */
    private static boolean fadeEnabled;
    private static long fadeDurationMs = 200L;

    private ChunkFadeManager() {
    }

    public static void init() {
        initialized = true;
        currentChunk = null;
        fadeApplied = false;
        skipWindowStart = System.currentTimeMillis();
        activeFades = 0;
        lastFadeStartMs = 0L;
        fadeEnabled = false;
        fadeDurationMs = 200L;

        if (SODIUM_LOADED) {
            System.out.println("[MVP] Sodium detected: vanilla chunk fade-in is disabled.");
        }
    }

    public static void beginFrame() {
        currentChunk = null;
        fadeApplied = false;

        if (SODIUM_LOADED || !initialized) {
            activeFades = 0;
            fadeEnabled = false;
            return;
        }

        StorageConfig config = ConfigStore.get();
        if (config == null || !config.sectionChunkFade || !config.chunkFadeInEnabled) {
            activeFades = 0;
            fadeEnabled = false;
            return;
        }

        // Read once per frame: the per-chunk draw path then uses two plain
        // fields instead of a config lookup and two clamps per chunk.
        fadeEnabled = true;
        fadeDurationMs = Math.max(50, Math.min(1000, config.chunkFadeInDurationMs));

        if (activeFades <= 0) return;

        // Self-healing: if no new fade started for longer than the longest
        // possible fade, the counter can only be stale (e.g. after a resource
        // reload that reset the per-chunk timestamps).
        long maxLife = fadeDurationMs + 1000L;
        if (System.currentTimeMillis() - lastFadeStartMs > maxLife) {
            activeFades = 0;
        }
    }

    public static void onChunkBuilt(ChunkBuilder.BuiltChunk chunk) {
        if (chunk == null) return;

        ChunkBuildState state = state(chunk);
        if (state == null) return;

        long now = System.currentTimeMillis();
        state.mvp$setBuiltAt(now);

        if (SODIUM_LOADED || !initialized) return;

        StorageConfig config = ConfigStore.get();
        if (config == null || !config.sectionChunkFade || !config.chunkFadeInEnabled) {
            state.mvp$setFadeStart(0L);
            state.mvp$setFadeEligible(false);
            return;
        }

        boolean eligible = !config.chunkFadeInOnlyNewChunks || state.mvp$isFadeEligible();
        boolean skipInitial = config.chunkFadeInUseSkip
                && config.chunkFadeInSkipMs > 0
                && now - skipWindowStart < config.chunkFadeInSkipMs;

        if (eligible && !skipInitial) {
            state.mvp$setFadeStart(now);
            lastFadeStartMs = now;
            activeFades++;
        } else {
            state.mvp$setFadeStart(0L);
        }

        state.mvp$setFadeEligible(false);
    }

    public static void onRendererReload() {
        currentChunk = null;
        fadeApplied = false;
        skipWindowStart = System.currentTimeMillis();
        // Chunk objects survive a reload; their timestamps are left in place and
        // the timeout in beginFrame() retires the counter.
        activeFades = 0;
        lastFadeStartMs = 0L;
    }

    public static void onOriginChanged(ChunkBuilder.BuiltChunk chunk) {
        if (chunk == null) return;
        ChunkBuildState state = state(chunk);
        if (state != null) state.mvp$setFadeStart(0L);
        if (currentChunk == chunk) currentChunk = null;
    }

    public static void onBufferRequested(ChunkBuilder.BuiltChunk chunk, RenderLayer layer) {
        if (activeFades <= 0) return;
        if (SODIUM_LOADED || !initialized || chunk == null) return;
        if (!isFadeLayer(layer)) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || !client.isOnThread()) return;

        currentChunk = chunk;
    }

    public static void beforeChunkDraw(RenderLayer layer) {
        if (activeFades <= 0) return;
        if (SODIUM_LOADED || !initialized) return;
        if (!isFadeLayer(layer)) return;

        ChunkBuilder.BuiltChunk chunk = currentChunk;
        if (chunk == null) return;

        float alpha = getFadeAlpha(chunk);
        if (alpha >= 0.999F) return;

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
        applyColorModulator(1.0F, 1.0F, 1.0F, alpha);

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SrcFactor.SRC_ALPHA,
                GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SrcFactor.ONE,
                GlStateManager.DstFactor.ZERO);

        fadeApplied = true;
    }

    public static void afterChunkDraw() {
        if (!fadeApplied) return;

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        applyColorModulator(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
        fadeApplied = false;
        currentChunk = null;
    }

    private static float getFadeAlpha(ChunkBuilder.BuiltChunk chunk) {
        ChunkBuildState state = state(chunk);
        if (state == null) return 1.0F;

        long start = state.mvp$getFadeStart();
        if (start == 0L) return 1.0F;

        if (!fadeEnabled) {
            state.mvp$setFadeStart(0L);
            if (activeFades > 0) activeFades--;
            return 1.0F;
        }

        long duration = fadeDurationMs;
        long elapsed = System.currentTimeMillis() - start;
        if (elapsed >= duration) {
            state.mvp$setFadeStart(0L);
            if (activeFades > 0) activeFades--;
            return 1.0F;
        }
        if (elapsed <= 0L) return 0.0F;

        float t = Math.min(1.0F, elapsed / (float) duration);
        return t * t * (3.0F - 2.0F * t);
    }

    private static void applyColorModulator(float red, float green, float blue, float alpha) {
        ShaderProgram shader = RenderSystem.getShader();
        if (shader != null && shader.colorModulator != null) {
            shader.colorModulator.set(red, green, blue, alpha);
            shader.colorModulator.upload();
        }
    }

    private static boolean isFadeLayer(RenderLayer layer) {
        return layer == RenderLayer.getSolid()
                || layer == RenderLayer.getCutoutMipped()
                || layer == RenderLayer.getCutout();
    }

    private static ChunkBuildState state(ChunkBuilder.BuiltChunk chunk) {
        return chunk instanceof ChunkBuildState ? (ChunkBuildState) chunk : null;
    }
}
