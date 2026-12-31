package me.Gabix.diag;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.lang.management.ManagementFactory;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/**
 * Runtime frame timing and culling counters.
 *
 * <p>Records the interval between rendered frames into a ring buffer, then
 * turns the buffer into average / p50 / p95 / p99 / max once per second. The
 * percentiles are what makes a stutter visible: an average FPS number hides
 * the single 90 ms frames that players actually feel.</p>
 *
 * <p>Recording costs one {@link System#nanoTime()} and one array write per
 * frame, so it stays enabled permanently. The aggregation allocates a copy
 * once per second.</p>
 */
public final class PerfDiagnostics {

    /** About 20 seconds of frames at 60 FPS. */
    private static final int WINDOW = 1200;
    /** A frame slower than this is a visible stutter (30 FPS equivalent). */
    private static final long SPIKE_NS = 33_400_000L;
    private static final long RECOMPUTE_NS = 1_000_000_000L;

    /**
     * Percentiles come from a frame-time histogram instead of a sort.
     *
     * <p>The previous version copied the ring buffer into a new {@code long[]}
     * and sorted it once per second on the render thread: a 9.6 KB allocation,
     * a write barrier and a ~30 µs dual-pivot sort. At high frame rates that is
     * a guaranteed hitch once per second, i.e. exactly the kind of regular
     * micro-stutter the diagnostics are supposed to reveal rather than cause.</p>
     *
     * <p>The histogram is a fixed 1024-entry array of counters: one increment
     * per frame, and one 1024-entry scan per second. No allocation, no sorting,
     * and the result is accurate to 0.1 ms, which is finer than a player can
     * perceive.</p>
     */
    private static final long BUCKET_NS = 100_000L;
    private static final int BUCKETS = 1024;
    private static final int[] HISTOGRAM = new int[BUCKETS];

    private static final long[] FRAME_NS = new long[WINDOW];
    private static final long START_NS = System.nanoTime();

    private static int index;
    private static int count;
    private static long lastFrameNs;
    private static long lastRecomputeNs = START_NS;
    private static long framesTotal;

    private static volatile double avgMs;
    private static volatile double p50Ms;
    private static volatile double p95Ms;
    private static volatile double p99Ms;
    private static volatile double maxMs;
    private static volatile double measuredFps;
    private static volatile int spikes;
    private static volatile int sampledFrames;

    /** Per-frame counters: reset at the start of each entity pass. */
    private static long entitiesDrawn;
    private static long entitiesCulled;
    private static long frameEntitiesDrawn;
    private static long frameEntitiesCulled;

    /** Per-frame counters for block entities. */
    private static long blockEntitiesCulled;
    private static long frameBlockEntitiesCulled;
    private static long nametagsCulled;
    private static long frameNametagsCulled;

    /** Section timings, summed per recompute window. */
    private static long worldStartNs;
    private static long worldNsSum;
    private static long hudStartNs;
    private static long hudNsSum;
    private static int sectionSamples;

    private static volatile double worldMs;
    private static volatile double hudMs;

    private PerfDiagnostics() {
    }

    // ------------------------------------------------------------- recording

    /** Called from the render loop, once per attempted frame. */
    public static void onFrame() {
        long now = System.nanoTime();
        long previous = lastFrameNs;
        lastFrameNs = now;
        if (previous == 0L) return;

        long delta = now - previous;
        // Loading screens, alt-tab and debug pauses produce meaningless gaps.
        if (delta <= 0L || delta > 2_000_000_000L) return;

        FRAME_NS[index] = delta;
        index = (index + 1) % WINDOW;
        if (count < WINDOW) count++;
        framesTotal++;

        if (now - lastRecomputeNs >= RECOMPUTE_NS) {
            lastRecomputeNs = now;
            recompute();
        }
    }

    /** Counted by the entity filter; called per entity, render thread only. */
    public static void countEntityDrawn() {
        entitiesDrawn++;
        frameEntitiesDrawn++;
    }

    /** Counted by the entity filter; called per entity, render thread only. */
    public static void countEntityCulled() {
        entitiesCulled++;
        frameEntitiesCulled++;
    }

    /** Counted by the entity filter; called per entity, render thread only. */
    public static void countBlockEntityCulled() {
        blockEntitiesCulled++;
        frameBlockEntitiesCulled++;
    }

    /** Counted by the nametag cull; called per skipped label, render thread only. */
    public static void countNametagCulled() {
        nametagsCulled++;
        frameNametagsCulled++;
    }

    /** Starts the per-frame entity counters; called once per entity pass. */
    public static void beginEntityFrame() {
        frameEntitiesDrawn = 0L;
        frameEntitiesCulled = 0L;
        frameBlockEntitiesCulled = 0L;
        frameNametagsCulled = 0L;
    }

    /** Wraps {@code WorldRenderer.render} so the world share of a frame is known. */
    public static void beginWorld() {
        worldStartNs = System.nanoTime();
    }

    public static void endWorld() {
        if (worldStartNs == 0L) return;
        worldNsSum += System.nanoTime() - worldStartNs;
        worldStartNs = 0L;
    }

    /** Wraps the custom HUD draw so its cost is separated from the world. */
    public static void beginHud() {
        hudStartNs = System.nanoTime();
    }

    public static void endHud() {
        if (hudStartNs == 0L) return;
        hudNsSum += System.nanoTime() - hudStartNs;
        hudStartNs = 0L;
    }

    private static void recompute() {
        int n = Math.min(count, WINDOW);
        if (n == 0) return;

        Arrays.fill(HISTOGRAM, 0);

        long sum = 0L;
        long max = 0L;
        int overflow = 0;
        for (int i = 0; i < n; i++) {
            long value = FRAME_NS[i];
            sum += value;
            if (value > max) max = value;
            int bucket = (int) (value / BUCKET_NS);
            if (bucket < BUCKETS) {
                HISTOGRAM[bucket]++;
            } else {
                overflow++;
            }
        }

        int spikeBucket = (int) (SPIKE_NS / BUCKET_NS);
        int slow = overflow;
        for (int i = spikeBucket; i < BUCKETS; i++) {
            slow += HISTOGRAM[i];
        }

        avgMs = sum / (double) n / 1_000_000.0;
        p50Ms = percentile(n, 0.50);
        p95Ms = percentile(n, 0.95);
        p99Ms = percentile(n, 0.99);
        maxMs = max / 1_000_000.0;
        measuredFps = avgMs <= 0.0 ? 0.0 : 1000.0 / avgMs;
        spikes = slow;
        sampledFrames = n;

        if (sectionSamples > 0) {
            worldMs = worldNsSum / (double) sectionSamples / 1_000_000.0;
            hudMs = hudNsSum / (double) sectionSamples / 1_000_000.0;
            sectionSamples = 0;
            worldNsSum = 0L;
            hudNsSum = 0L;
        }
    }

    /**
     * Percentile from {@link #HISTOGRAM}, already filled with {@code n} samples.
     * Returns the middle of the bucket that contains the requested rank.
     */
    private static double percentile(int n, double quantile) {
        int target = (int) Math.round(quantile * (n - 1));
        int seen = 0;
        for (int i = 0; i < BUCKETS; i++) {
            seen += HISTOGRAM[i];
            if (seen > target) {
                return (i * BUCKET_NS + BUCKET_NS / 2) / 1_000_000.0;
            }
        }
        // Only reachable when the requested rank sits in the overflow bucket.
        return BUCKETS * BUCKET_NS / 1_000_000.0;
    }

    /** Counted once per frame at the end of {@code MinecraftClient.render}. */
    public static void endFrame() {
        sectionSamples++;
    }

    public static void reset() {
        index = 0;
        count = 0;
        lastFrameNs = 0L;
        framesTotal = 0L;
        avgMs = p50Ms = p95Ms = p99Ms = maxMs = measuredFps = 0.0;
        spikes = 0;
        sampledFrames = 0;
        entitiesDrawn = 0L;
        entitiesCulled = 0L;
        blockEntitiesCulled = 0L;
        nametagsCulled = 0L;
        frameEntitiesDrawn = 0L;
        frameEntitiesCulled = 0L;
        frameBlockEntitiesCulled = 0L;
        frameNametagsCulled = 0L;
        worldNsSum = 0L;
        hudNsSum = 0L;
        sectionSamples = 0;
        worldStartNs = 0L;
        hudStartNs = 0L;
        worldMs = 0.0;
        hudMs = 0.0;
    }

    // ---------------------------------------------------------------- report

    /**
     * p95 frame time of the current window, in milliseconds, or 0 while no
     * window has been aggregated yet. Used by the chunk optimizer to decide
     * whether there is frame-time headroom for extra rebuilds: an average FPS
     * number hides the stutters that the player actually feels.
     */
    public static double p95Ms() {
        return p95Ms;
    }

    /**
     * Reusable line buffer for {@link #overlayLines()}.
     *
     * <p>{@code String.format} builds a {@code Formatter}, a
     * {@code StringBuilder} and boxes every argument, and it ran seven times
     * per refresh. The refresh is only five times a second, but this is a
     * permanent, diagnostic-only feature: it must not add garbage that the
     * collector turns into a hitch later. Appending numbers directly needs no
     * allocation beyond the resulting strings.</p>
     */
    private static final StringBuilder OVERLAY_BUILDER = new StringBuilder(256);
    private static final String[] OVERLAY_LINES = new String[7];

    /** Compact lines for the on-screen overlay. */
    public static String[] overlayLines() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return new String[0];

        String[] lines = OVERLAY_LINES;

        StringBuilder sb = OVERLAY_BUILDER;
        sb.setLength(0);
        sb.append("MVP diag  fps ").append(Math.round(measuredFps))
                .append("  avg ");
        appendTenths(sb, avgMs);
        sb.append("ms");
        lines[0] = sb.toString();

        sb.setLength(0);
        sb.append("p50 ");
        appendTenths(sb, p50Ms);
        sb.append("  p95 ");
        appendTenths(sb, p95Ms);
        sb.append("  p99 ");
        appendTenths(sb, p99Ms);
        sb.append("  max ");
        appendTenths(sb, maxMs);
        sb.append("ms");
        lines[1] = sb.toString();

        sb.setLength(0);
        sb.append("spikes>33ms ").append(spikes).append(" / ").append(sampledFrames).append(" frames");
        lines[2] = sb.toString();

        sb.setLength(0);
        sb.append("entities ").append(frameEntitiesDrawn).append(" drawn  ")
                .append(frameEntitiesCulled).append(" culled");
        lines[3] = sb.toString();

        sb.setLength(0);
        sb.append("block entities culled ").append(frameBlockEntitiesCulled)
                .append("  |  world ");
        appendTenths(sb, worldMs);
        sb.append("ms  hud ");
        appendTenths(sb, hudMs);
        sb.append("ms");
        lines[4] = sb.toString();

        sb.setLength(0);
        sb.append("chunk queue ").append(me.Gabix.chunk.ChunkLoadOptimizer.pendingCount())
                .append("  empty ").append(me.Gabix.chunk.ChunkLoadOptimizer.emptySkippedCount())
                .append("  heap ").append(usedHeapMb()).append('/').append(maxHeapMb()).append("MB");
        lines[5] = sb.toString();

        me.Gabix.core.StorageConfig config = me.Gabix.core.ConfigStore.get();
        sb.setLength(0);
        sb.append("rd ").append(client.options == null ? 0 : client.options.getViewDistance().getValue())
                .append("  unlimitedFps ").append(config != null && config.unlimitedFps ? "ON" : "OFF");
        lines[6] = sb.toString();

        return lines;
    }

    /** Appends a non-negative millisecond value with one decimal, no allocation. */
    private static void appendTenths(StringBuilder sb, double value) {
        if (!(value > 0.0)) {
            sb.append("0.0");
            return;
        }
        long scaled = Math.round(value * 10.0);
        sb.append(scaled / 10L).append('.');
        long tenth = Math.abs(scaled % 10L);
        if (tenth < 0L) tenth = 0L;
        sb.append(tenth);
    }

    /** Full report, written to {@code logs/mvp-diag.txt} and summarised in chat. */
    public static String dump(MinecraftClient client) {
        recompute();
        StringBuilder report = new StringBuilder(1024);
        String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date());

        report.append("===== MVP diagnostics ").append(stamp).append(" =====\n");
        appendEnvironment(report, client);
        appendView(report, client);
        appendFrameStats(report);
        appendCounters(report);
        appendConfig(report);

        File file = FabricLoader.getInstance().getGameDir().resolve("logs").resolve("mvp-diag.txt").toFile();
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            try (PrintWriter out = new PrintWriter(new FileWriter(file, true))) {
                out.print(report);
                out.println();
            }
        } catch (IOException e) {
            return "MVP diag: file write failed (" + e.getMessage() + ")";
        }

        if (client != null) {
            ClientPlayerEntity player = client.player;
            if (player != null) {
                player.sendMessage(Text.literal("MVP diag saved: logs/mvp-diag.txt"), false);
            }
        }
        return report.toString();
    }

    private static void appendEnvironment(StringBuilder report, MinecraftClient client) {
        report.append("minecraft: ").append(versionName(client)).append('\n');
        report.append("mod: ").append(modVersion()).append('\n');
        report.append("java: ").append(System.getProperty("java.version"))
                .append(" / ").append(System.getProperty("os.name")).append('\n');
        report.append("jvm args: ").append(ManagementFactory.getRuntimeMXBean().getInputArguments()).append('\n');
        report.append("sodium: ").append(FabricLoader.getInstance().isModLoaded("sodium"))
                .append(", iris: ").append(FabricLoader.getInstance().isModLoaded("iris"))
                .append(", lithium: ").append(FabricLoader.getInstance().isModLoaded("lithium"))
                .append('\n');
        if (client != null && client.options != null) {
            report.append("render distance: ").append(client.options.getViewDistance().getValue())
                    .append(", simulation: ").append(client.options.getSimulationDistance().getValue())
                    .append(", graphics: ").append(client.options.getGraphicsMode().getValue())
                    .append(", particles: ").append(client.options.getParticles().getValue())
                    .append(", clouds: ").append(client.options.getCloudRenderMode().getValue())
                    .append(", vsync: ").append(client.options.getEnableVsync().getValue())
                    .append(", maxFps option: ").append(client.options.getMaxFps().getValue())
                    .append('\n');
        }
        report.append("sampling: ").append(framesTotal).append(" frames since start, window ")
                .append(sampledFrames).append('\n');
    }

    /**
     * Current camera/fog/render-distance state. Added to tell a real chunk
     * hole apart from the vanilla render-distance edge, where the terrain
     * ring ends before the terrain fog reaches full strength.
     */
    private static void appendView(StringBuilder report, MinecraftClient client) {
        try {
            report.append(String.format(Locale.ROOT, "fog: start %.2f end %.2f shape %s color %s%n",
                    com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart(),
                    com.mojang.blaze3d.systems.RenderSystem.getShaderFogEnd(),
                    com.mojang.blaze3d.systems.RenderSystem.getShaderFogShape(),
                    Arrays.toString(com.mojang.blaze3d.systems.RenderSystem.getShaderFogColor())));
            if (client == null) return;
            report.append("noRender: ").append(me.Gabix.norender.NoRenderEngine.enabled)
                    .append(", focused: ").append(client.isWindowFocused())
                    .append(", gameRenderer viewDistance: ")
                    .append(client.gameRenderer == null ? "?" : client.gameRenderer.getViewDistance())
                    .append('\n');
            if (client.options != null) {
                report.append("clamped rd: ").append(client.options.getClampedViewDistance()).append('\n');
            }
            if (client.gameRenderer == null || client.gameRenderer.getCamera() == null) return;
            net.minecraft.client.render.Camera camera = client.gameRenderer.getCamera();
            net.minecraft.util.math.Vec3d pos = camera.getPos();
            int cx = camera.getBlockPos().getX() >> 4;
            int cz = camera.getBlockPos().getZ() >> 4;
            report.append(String.format(Locale.ROOT, "camera: %.2f %.2f %.2f yaw %.2f pitch %.2f chunk %d %d%n",
                    pos.x, pos.y, pos.z, camera.getYaw(), camera.getPitch(), cx, cz));
            if (client.world != null) {
                StringBuilder rings = new StringBuilder();
                for (int r = 0; r <= 14; r++) {
                    int n = 0;
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                            if (client.world.getChunk(cx + dx, cz + dz,
                                    net.minecraft.world.chunk.ChunkStatus.FULL, false) != null) n++;
                        }
                    }
                    rings.append(r).append(':').append(n).append(' ');
                }
                report.append("loaded columns/ring (Chebyshev): ").append(rings).append('\n');
            }
        } catch (Throwable t) {
            report.append("view: unavailable (").append(t).append(")\n");
        }
    }

    private static void appendFrameStats(StringBuilder report) {
        report.append(String.format(Locale.ROOT,
                "frames: avg %.2fms (%.0f fps)  p50 %.2f  p95 %.2f  p99 %.2f  max %.2f  spikes %.2f%%%n",
                avgMs, measuredFps, p50Ms, p95Ms, p99Ms, maxMs,
                sampledFrames == 0 ? 0.0 : spikes * 100.0 / sampledFrames));
    }

    private static void appendCounters(StringBuilder report) {
        report.append(String.format(Locale.ROOT,
                "culling total: entities drawn %d, culled %d, block entities culled %d, nametags culled %d, chunk queue %d%n",
                entitiesDrawn, entitiesCulled, blockEntitiesCulled, nametagsCulled,
                me.Gabix.chunk.ChunkLoadOptimizer.pendingCount()));
        report.append(String.format(Locale.ROOT,
                "culling last frame: entities drawn %d, culled %d, block entities culled %d, nametags culled %d%n",
                frameEntitiesDrawn, frameEntitiesCulled, frameBlockEntitiesCulled, frameNametagsCulled));
        report.append(String.format(Locale.ROOT,
                "chunk sections: empty rebuilds skipped %d, queue %d%n",
                me.Gabix.chunk.ChunkLoadOptimizer.emptySkippedCount(),
                me.Gabix.chunk.ChunkLoadOptimizer.pendingCount()));
        report.append(String.format(Locale.ROOT,
                "sections per frame: world %.2fms, custom hud %.2fms, other %.2fms%n",
                worldMs, hudMs, Math.max(0.0, avgMs - worldMs - hudMs)));
        report.append(String.format(Locale.ROOT,
                "heap: %d/%d MB used%n", usedHeapMb(), maxHeapMb()));
    }

    private static void appendConfig(StringBuilder report) {
        me.Gabix.core.StorageConfig config = me.Gabix.core.ConfigStore.get();
        if (config == null) {
            report.append("config: not loaded\n");
            return;
        }
        report.append("config: unlimitedFps=").append(config.unlimitedFps)
                .append(" maxFps=").append(config.maxFps)
                .append(" smoothPacing=").append(config.smoothFramePacing)
                .append(" entityCulling=").append(config.entityCulling)
                .append(" entityCullDistance=").append(config.entityCullDistance)
                .append(" blockEntityCulling=").append(config.blockEntityCulling)
                .append(" blockEntityCullDistance=").append(config.blockEntityCullDistance)
                .append('\n');
        report.append("config: chunkOptimization=").append(config.chunkLoadOptimization)
                .append(" budget=").append(config.chunkBuildBudget)
                .append(" uploadLimit=").append(config.chunkUploadLimit)
                .append(" occlusion=").append(config.chunkOcclusionCulling)
                .append(" lod=").append(config.chunkLodEnabled)
                .append(" fadeIn=").append(config.chunkFadeInEnabled)
                .append(" hideAllParticles=").append(config.hideAllParticles)
                .append(" hideWeather=").append(config.hideWeather)
                .append(" hideClouds=").append(config.hideClouds)
                .append(" hideSky=").append(config.hideSky)
                .append(" waterFogDisabled=").append(config.waterFogDisabled)
                .append(" hideRenderEdge=").append(config.hideRenderEdge)
                .append(" playerCulling=").append(config.playerCulling)
                .append(" namedCulling=").append(config.cullNamedEntities)
                .append(" nametagCulling=").append(config.nametagCulling)
                .append(" nametagCullDistance=").append(config.nametagCullDistance)
                .append(" hudTextShadow=").append(config.hudTextShadow)
                .append(" particleCulling=").append(config.particleCulling)
                .append('\n');
    }

    private static String versionName(MinecraftClient client) {
        try {
            return client == null
                    ? net.minecraft.SharedConstants.getGameVersion().getName()
                    : client.getGameVersion();
        } catch (Throwable t) {
            return "unknown";
        }
    }

    private static String modVersion() {
        try {
            return FabricLoader.getInstance().getModContainer("mvp")
                    .map(container -> container.getMetadata().getVersion().getFriendlyString())
                    .orElse("unknown");
        } catch (Throwable t) {
            return "unknown";
        }
    }

    private static long usedHeapMb() {
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
    }

    private static long maxHeapMb() {
        return Runtime.getRuntime().maxMemory() / (1024L * 1024L);
    }
}
