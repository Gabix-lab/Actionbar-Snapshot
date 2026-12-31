package me.Gabix.chunk;

import me.Gabix.chunk.mixin.ChunkOcclusionMixin;
import me.Gabix.core.ConfigStore;
import me.Gabix.core.LoadProfiler;
import me.Gabix.core.StorageConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.client.render.chunk.ChunkBuilder.ChunkData;
import net.minecraft.client.render.chunk.ChunkOcclusionData;
import net.minecraft.client.render.chunk.ChunkRendererRegionBuilder;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ChunkLoadOptimizer {

    private static final int MIN_BUDGET = 1;
    private static final int MAX_BUDGET = 8;
    private static final int MAX_PENDING = 512;

    /**
     * {@code Direction.values()} clones the enum array on every call. The
     * occlusion check runs it 36 times per visited chunk, so the clone shows up
     * in profiles; a static copy is free.
     */
    private static final Direction[] DIRECTIONS = Direction.values();

    /**
     * A backlog ennyi várakozó chunk felett kezd el többet engedni frame-enként.
     * Alatta a beállított budget az érvényes, tehát az állandó játék nem lesz
     * kapkodósabb, csak a betöltési csúcs.
     */
    private static final int BACKLOG_RAMP_START = 16;

    /**
     * Ha az átlagos frame idő ennél nagyobb, nincs FPS tartalék, ezért nem
     * emeljük a budgetet a beállított fölé.
     */
    private static final double FRAME_HEADROOM_MS = 20.0;

    private static long lastDispatchNs;
    /**
     * Egy várakozó chunk ennyi idő után mindenképp elindul, akkor is, ha
     * közben occludednek vagy a kamera mögöttinek minősül. Enélkül az ilyen
     * chunk örökre a sorban ragadna: a vanilla rebuildet egyszer már
     * elutasítottuk, és a saját szűrőnk sem engedné át soha, tehát a chunk
     * elavult geometriával maradna a világban.
     */
    private static final long MAX_DEFER_MS = 1500L;

    private static volatile int occlusionAccessorState = 0;
    private static final double OCCLUSION_MIN_DISTANCE_SQ = 24.0 * 24.0;
    private static final double LOD_DISTANCE_SQ = 128.0 * 128.0;
    private static final long LOD_INTERVAL_MS = 200L;
    private static final double BEHIND_MIN_DISTANCE_SQ = 48.0 * 48.0;
    private static final double BEHIND_DOT_THRESHOLD = -0.30;

    /**
     * A nehéz rész (jelöltek szűrése, rendezése, dispatch) legfeljebb ilyen
     * sűrűn fut. Korlátlan FPS mellett a render loop másodpercenként ezerszer
     * hívná, pedig a chunk építési ráta nem lesz jobb: ugyanazt a listát
     * rendeznénk és szűrnénk feleslegesen. 16 ms a 60 FPS-es ütem, tehát a
     * budget beállítás jelentése (chunk / frame) változatlan marad, csak a
     * pazarló ismétlés tűnik el.
     */
    private static final long DISPATCH_INTERVAL_NS = 16_000_000L;

    private static final Map<ChunkBuilder.BuiltChunk, PendingChunk> PENDING = new LinkedHashMap<>();
    private static final List<PendingChunk> CANDIDATES = new ArrayList<>();

    private static volatile boolean dispatching = false;
    private static long nextSequence;
    private static double camX;
    private static double camY;
    private static double camZ;
    private static double fwdX;
    private static double fwdY;
    private static double fwdZ;
    private static boolean initialized;
    private static boolean errorLogged;
    private static boolean pendingOverflowWarned;
    /** Rebuilds dropped because the section was air-only. Diagnostics only. */
    private static volatile long emptySkipped;

    private ChunkLoadOptimizer() {
    }

    public static void init() {
        initialized = true;
        PENDING.clear();
        CANDIDATES.clear();
        camX = camY = camZ = 0.0;
        fwdX = fwdY = fwdZ = 0.0;
        nextSequence = 0L;
        errorLogged = false;
        pendingOverflowWarned = false;
        emptySkipped = 0L;
        occlusionAccessorState = 0;
        dispatching = false;
        lastDispatchNs = 0L;
    }

    public static boolean shouldDefer(ChunkBuilder.BuiltChunk chunk) {
        if (!initialized || chunk == null) return false;
        if (dispatching) return false;
        LoadProfiler.shouldDeferCall();

        StorageConfig config = ConfigStore.get();
        if (config == null) return false;
        if (!config.sectionChunkOptimization
                || (!config.chunkLoadOptimization && !config.chunkOcclusionCulling && !config.chunkLodEnabled)) {
            return false;
        }

        if (chunk.needsImportantRebuild()) return false;

        // An air-only section can only produce an empty mesh. Vanilla still
        // pays a rebuild for it; dropping it here is free and loses nothing.
        if (skipIfEmpty(chunk)) return true;

        if (PENDING.size() >= MAX_PENDING) {
            if (!pendingOverflowWarned) {
                pendingOverflowWarned = true;
                LoadProfiler.noteOverflow(MAX_PENDING);
                System.err.println("[MVP] Chunk optimizer queue overflow (" + MAX_PENDING
                        + "), reverting to vanilla scheduling.");
            }
            return false;
        }

        boolean defer = config.chunkLoadOptimization;
        if (!defer && (config.chunkOcclusionCulling || config.chunkLodEnabled)) {
            double distanceSq = distanceSq(chunk);
            if (config.chunkOcclusionCulling) {
                defer = isOccluded(chunk, distanceSq);
            }
            if (!defer && config.chunkLodEnabled) {
                defer = isLodThrottled(chunk, distanceSq, System.currentTimeMillis());
            }
        }
        if (!defer) return false;

        if (!PENDING.containsKey(chunk)) {
            PENDING.put(chunk, new PendingChunk(chunk, nextSequence++));
        }
        return true;
    }

    public static void beginFrame(ChunkBuilder chunkBuilder) {
        if (!initialized) return;

        if (!LoadProfiler.ENABLED) {
            beginFrameInternal(chunkBuilder);
            return;
        }
        long profileStart = System.nanoTime();
        beginFrameInternal(chunkBuilder);
        LoadProfiler.frameWork(System.nanoTime() - profileStart);
    }

    private static void beginFrameInternal(ChunkBuilder chunkBuilder) {
        int pendingBefore = PENDING.size();
        int dispatched = 0;

        // A kamera pozíció minden frame-ben frissül, mert a shouldDefer()
        // (amit a vanilla updateChunks hív) ebből dönt az occlusion/LOD-ról.
        // Sima double mezőkbe írjuk: a Vec3d allokáció frame-enként felesleges
        // szemét a render threaden, és korlátlan FPS mellett ez másodpercenként
        // több ezer objektumot jelentene.
        updateCamera();
        if (chunkBuilder == null) {
            PENDING.clear();
            LoadProfiler.chunkFrame(pendingBefore, 0, 0, 0);
            return;
        }

        if (PENDING.isEmpty()) {
            LoadProfiler.chunkFrame(0, 0, 0, 0);
            return;
        }

        // A drága rész throttle-olva: lásd DISPATCH_INTERVAL_NS.
        long nowNs = System.nanoTime();
        if (lastDispatchNs != 0L && nowNs - lastDispatchNs < DISPATCH_INTERVAL_NS) {
            LoadProfiler.chunkFrame(pendingBefore, PENDING.size(), 0, 0);
            return;
        }
        lastDispatchNs = nowNs;

        chunkBuilder.setCameraPosition(new Vec3d(camX, camY, camZ));
        updateCameraForward();

        StorageConfig config = ConfigStore.get();
        if (config == null) {
            PENDING.clear();
            LoadProfiler.chunkFrame(pendingBefore, 0, 0, 0);
            return;
        }

        long now = System.currentTimeMillis();
        CANDIDATES.clear();

        for (PendingChunk pending : PENDING.values()) {
            pending.distanceSq = distanceSq(pending.chunk);
            if (!isEligible(pending.chunk, config, now, pending, pending.distanceSq)) continue;
            CANDIDATES.add(pending);
        }

        if (CANDIDATES.isEmpty()) {
            LoadProfiler.chunkFrame(pendingBefore, PENDING.size(), 0, 0);
            return;
        }

        int budget = config.sectionChunkOptimization && config.chunkLoadOptimization
                ? Math.max(MIN_BUDGET, Math.min(MAX_BUDGET, config.chunkBuildBudget))
                : CANDIDATES.size();
        if (config.sectionChunkOptimization && config.chunkLoadOptimization) {
            budget = adaptiveBudget(budget, CANDIDATES.size());
        }
        budget = Math.min(budget, CANDIDATES.size());

        if (config.sectionChunkOptimization && config.chunkDistancePriority && budget < CANDIDATES.size()) {
            CANDIDATES.sort((a, b) -> {
                int byDistance = Double.compare(a.distanceSq, b.distanceSq);
                return byDistance != 0 ? byDistance : Long.compare(a.sequence, b.sequence);
            });
        }

        if (budget <= 0) {
            LoadProfiler.chunkFrame(pendingBefore, PENDING.size(), CANDIDATES.size(), 0);
            return;
        }

        ChunkRendererRegionBuilder regionBuilder = new ChunkRendererRegionBuilder();
        for (int i = 0; i < budget; i++) {
            PendingChunk pending = CANDIDATES.get(i);
            if (!PENDING.containsKey(pending.chunk)) continue;
            if (dispatch(pending, chunkBuilder, regionBuilder)) dispatched++;
        }

        CANDIDATES.clear();
        LoadProfiler.chunkFrame(pendingBefore, PENDING.size(), budget, dispatched);
    }

    /**
     * A beállított budget fölé csak akkor megyünk, ha egyszerre sok chunk vár
     * ÉS van FPS tartalék. A frame időt a vanilla FPS számlálóból vesszük: ez a
     * saját frame-intervallum mérés már nem használható, mert a dispatch
     * throttle-olva fut (lásd DISPATCH_INTERVAL_NS).
     */
    private static int adaptiveBudget(int configured, int waiting) {
        if (waiting < BACKLOG_RAMP_START) return configured;

        MinecraftClient client = MinecraftClient.getInstance();
        int fps = client == null ? 0 : client.getCurrentFps();
        double frameMs = fps > 0 ? 1000.0 / fps : 16.6667;

        // The vanilla number is a one-second average and hides spikes. Take the
        // worse of the two: if the p95 frame is already long, extra rebuilds in
        // this frame would turn a hitch into a stutter.
        double p95 = me.Gabix.diag.PerfDiagnostics.p95Ms();
        if (p95 > frameMs) frameMs = p95;

        if (frameMs > FRAME_HEADROOM_MS) return configured;

        int wanted;
        if (waiting >= BACKLOG_RAMP_START * 4) {
            wanted = MAX_BUDGET;
        } else if (waiting >= BACKLOG_RAMP_START * 2) {
            wanted = 4;
        } else {
            wanted = 3;
        }
        return Math.min(MAX_BUDGET, Math.max(configured, wanted));
    }

    public static void onImmediateRebuild(ChunkBuilder.BuiltChunk chunk) {
        if (chunk == null) return;
        LoadProfiler.immediateRebuild();
        PENDING.remove(chunk);
        ChunkBuildState state = state(chunk);
        if (state != null) state.mvp$setLastBuildAttempt(System.currentTimeMillis());
    }

    public static void onOriginChanged(ChunkBuilder.BuiltChunk chunk) {
        if (chunk == null) return;
        PENDING.remove(chunk);
    }

    public static void clear() {
        PENDING.clear();
        CANDIDATES.clear();
        camX = camY = camZ = 0.0;
        fwdX = fwdY = fwdZ = 0.0;
        pendingOverflowWarned = false;
        emptySkipped = 0L;
        lastDispatchNs = 0L;
    }

    /** Chunks currently waiting for a rebuild, for the diagnostics overlay. */
    public static int pendingCount() {
        return PENDING.size();
    }

    /** Section rebuilds dropped as empty, since the world was loaded. */
    public static long emptySkippedCount() {
        return emptySkipped;
    }

    /**
     * Drops a rebuild that could only produce an empty mesh, and reports
     * whether it did. Safe to call from both the vanilla scheduling path and
     * the optimizer's own dispatch loop.
     */
    public static boolean skipIfEmpty(ChunkBuilder.BuiltChunk chunk) {
        if (!isProvablyEmpty(chunk)) return false;
        ChunkBuildState state = state(chunk);
        if (state != null) state.mvp$markEmptyVisible();
        chunk.cancelRebuild();
        emptySkipped++;
        return true;
    }

    private static volatile ChunkData emptyVisibleData;

    /**
     * Shared empty {@link ChunkData} whose occlusion graph reports visibility
     * in every direction. Vanilla's built-but-empty section gets exactly this
     * from {@code ChunkOcclusionDataBuilder.build()} (fill(true) when no block
     * closed the section). {@code ChunkData.EMPTY} instead returns false from
     * {@code isVisibleThrough}, which makes the renderer's chunk BFS stop at
     * every skipped air section and leaves the chunks behind it unbuilt.
     */
    public static ChunkData emptyVisibleData() {
        ChunkData data = emptyVisibleData;
        if (data == null) {
            ChunkData created = new ChunkData();
            ((ChunkOcclusionMixin) (Object) created).mvp$getOcclusionGraph().fill(true);
            emptyVisibleData = created;
            data = created;
        }
        return data;
    }

    /**
     * Whether this section contains nothing and keeps no geometry either.
     *
     * <p>The client creates a {@link ChunkBuilder.BuiltChunk} for every 16x16x16
     * section inside the render distance, from the world bottom to the build
     * limit: about 24 of them per column, so roughly 15 000 at 12 chunks of
     * render distance. Most of those sections are air - above the surface,
     * inside solid ground, or in the void below the world - yet vanilla
     * schedules one rebuild for each of them just to find out that the mesh is
     * empty. The mesh itself is free; the cost is
     * {@link ChunkRendererRegionBuilder}, which snapshots the 3x3x3 section
     * neighbourhood, and near the player that snapshot runs synchronously on
     * the render thread.</p>
     *
     * <p>This is a live read of the loaded section, and it is only trusted when
     * the built chunk holds nothing to clear. A section that used to contain
     * blocks keeps {@code data.isEmpty() == false}, so its one rebuild - the
     * one that clears the old mesh - is never skipped.</p>
     */
    public static boolean isProvablyEmpty(ChunkBuilder.BuiltChunk chunk) {
        if (chunk == null) return false;

        ChunkData data = chunk.getData();
        if (data != null && !data.isEmpty()) return false;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null) return false;

        try {
            BlockPos origin = chunk.getOrigin();
            // load=false: a two-argument getChunk(x, z) returns the client's
            // EmptyChunk for an unloaded column. Its sections are real but empty
            // ChunkSection instances, so the check below would report "provably
            // empty" and drop the rebuild. The rebuild flag is cleared right
            // after, and nobody schedules it again when the chunk data finally
            // arrives; the column stays invisible until the built chunk object
            // is recycled for another position. Waiting for a loaded column lets
            // vanilla's shouldBuild() retry once the data is there.
            Chunk column = client.world.getChunk(origin.getX() >> 4, origin.getZ() >> 4, ChunkStatus.FULL, false);
            if (column == null) return false;

            ChunkSection[] sections = column.getSectionArray();
            int index = (origin.getY() >> 4) - (client.world.getBottomY() >> 4);
            if (index < 0 || index >= sections.length) return false;

            ChunkSection section = sections[index];
            return section != null && section.isEmpty();
        } catch (Throwable t) {
            // A wrong skip would leave stale geometry on screen; an unknown
            // section therefore counts as "has content".
            return false;
        }
    }

    private static boolean dispatch(PendingChunk pending, ChunkBuilder chunkBuilder,
                                    ChunkRendererRegionBuilder regionBuilder) {
        PENDING.remove(pending.chunk);

        // Empty by the time its turn came (e.g. queued while a block was
        // still there): drop it instead of spending the budget.
        if (skipIfEmpty(pending.chunk)) return false;

        ChunkBuildState state = state(pending.chunk);
        if (state != null) state.mvp$setLastBuildAttempt(System.currentTimeMillis());

        dispatching = true;
        try {
            pending.chunk.scheduleRebuild(chunkBuilder, regionBuilder);
            pending.chunk.cancelRebuild();
        } catch (Throwable throwable) {
            if (!errorLogged) {
                errorLogged = true;
                System.err.println("[MVP] Deferred chunk rebuild failed: " + throwable);
                throwable.printStackTrace();
            }
            return false;
        } finally {
            dispatching = false;
        }
        return true;
    }

    private static boolean isEligible(ChunkBuilder.BuiltChunk chunk, StorageConfig config,
                                      long now, PendingChunk pending, double distanceSq) {
        if (pending.queuedAt > 0L && now - pending.queuedAt > MAX_DEFER_MS) {
            return true;
        }

        if (isBehindCamera(chunk, distanceSq)) {
            return false;
        }

        if (config.sectionChunkOptimization && config.chunkOcclusionCulling && distanceSq > OCCLUSION_MIN_DISTANCE_SQ) {
            ChunkData data = chunk.getData();
            if (data != null && !data.isEmpty() && isFullyOccludedCached(chunk, data)) {
                return false;
            }
        }

        if (config.sectionChunkOptimization && config.chunkLodEnabled && distanceSq > LOD_DISTANCE_SQ) {
            ChunkBuildState state = state(chunk);
            if (state != null) {
                long lastAttempt = state.mvp$getLastBuildAttempt();
                if (lastAttempt == 0L) lastAttempt = state.mvp$getBuiltAt();
                if (lastAttempt != 0L && now >= lastAttempt && now - lastAttempt < LOD_INTERVAL_MS) {
                    return false;
                }
            }
        }

        return true;
    }

    private static boolean isOccluded(ChunkBuilder.BuiltChunk chunk, double distanceSq) {
        if (distanceSq <= OCCLUSION_MIN_DISTANCE_SQ) return false;
        ChunkData data = chunk.getData();
        return data != null && !data.isEmpty() && isFullyOccludedCached(chunk, data);
    }

    /**
     * Whether the chunk was already proven fully occluded at its current build
     * version. The proof is stored on the chunk itself, together with the
     * {@code builtAt} stamp it belongs to: a rebuild changes the stamp, which
     * invalidates the proof. The earlier version kept an
     * {@code IdentityHashMap<BuiltChunk, Long>}, i.e. a hash lookup plus a boxed
     * {@code Long} for every candidate chunk every 16 ms.
     */
    private static boolean isFullyOccludedCached(ChunkBuilder.BuiltChunk chunk, ChunkData data) {
        ChunkBuildState state = state(chunk);
        long builtAt = state != null ? state.mvp$getBuiltAt() : 0L;

        // 0 means "no proof": the stamp is only meaningful once the chunk has
        // completed at least one build at this origin.
        if (state != null && builtAt != 0L && state.mvp$getOcclusionStamp() == builtAt) {
            return true;
        }

        if (isFullyOccluded(data)) {
            if (state != null) state.mvp$setOcclusionStamp(builtAt);
            return true;
        }
        if (state != null) state.mvp$setOcclusionStamp(0L);
        return false;
    }

    private static boolean isFullyOccluded(ChunkData data) {
        if (occlusionAccessorState == 2) {
            return isFullyOccludedFallback(data);
        }
        if (occlusionAccessorState == 1) {
            ChunkOcclusionData graph = ((ChunkOcclusionMixin) (Object) data).mvp$getOcclusionGraph();
            return hasNoVisiblePair(graph);
        }
        try {
            ChunkOcclusionData graph = ((ChunkOcclusionMixin) (Object) data).mvp$getOcclusionGraph();
            occlusionAccessorState = 1;
            return hasNoVisiblePair(graph);
        } catch (Throwable t) {
            occlusionAccessorState = 2;
            return isFullyOccludedFallback(data);
        }
    }

    private static boolean hasNoVisiblePair(ChunkOcclusionData graph) {
        Direction[] directions = DIRECTIONS;
        for (int i = 0; i < directions.length; i++) {
            Direction from = directions[i];
            for (int j = 0; j < directions.length; j++) {
                if (graph.isVisibleThrough(from, directions[j])) return false;
            }
        }
        return true;
    }

    private static boolean isFullyOccludedFallback(ChunkData data) {
        Direction[] directions = DIRECTIONS;
        for (int i = 0; i < directions.length; i++) {
            Direction from = directions[i];
            for (int j = 0; j < directions.length; j++) {
                if (data.isVisibleThrough(from, directions[j])) return false;
            }
        }
        return true;
    }

    private static boolean isLodThrottled(ChunkBuilder.BuiltChunk chunk, double distanceSq, long now) {
        if (distanceSq <= LOD_DISTANCE_SQ) return false;

        ChunkBuildState state = state(chunk);
        if (state == null) return false;
        long lastAttempt = state.mvp$getLastBuildAttempt();
        if (lastAttempt == 0L) lastAttempt = state.mvp$getBuiltAt();
        return lastAttempt != 0L && now >= lastAttempt && now - lastAttempt < LOD_INTERVAL_MS;
    }

    private static boolean isBehindCamera(ChunkBuilder.BuiltChunk chunk, double distanceSq) {
        double forwardLengthSq = fwdX * fwdX + fwdY * fwdY + fwdZ * fwdZ;
        if (forwardLengthSq < 1.0E-6) return false;
        if (distanceSq <= BEHIND_MIN_DISTANCE_SQ) return false;

        BlockPos origin = chunk.getOrigin();
        double dx = origin.getX() + 8.0 - camX;
        double dy = origin.getY() + 8.0 - camY;
        double dz = origin.getZ() + 8.0 - camZ;
        double dot = dx * fwdX + dy * fwdY + dz * fwdZ;
        return dot < BEHIND_DOT_THRESHOLD * Math.sqrt(distanceSq);
    }

    private static ChunkBuildState state(ChunkBuilder.BuiltChunk chunk) {
        return chunk instanceof ChunkBuildState ? (ChunkBuildState) chunk : null;
    }

    private static double distanceSq(ChunkBuilder.BuiltChunk chunk) {
        BlockPos origin = chunk.getOrigin();
        double dx = origin.getX() + 8.0 - camX;
        double dy = origin.getY() + 8.0 - camY;
        double dz = origin.getZ() + 8.0 - camZ;
        return dx * dx + dy * dy + dz * dz;
    }

    /** Fills the camera position fields without allocating a {@code Vec3d}. */
    private static void updateCamera() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        if (client.gameRenderer != null && client.gameRenderer.getCamera() != null) {
            Vec3d pos = client.gameRenderer.getCamera().getPos();
            camX = pos.x;
            camY = pos.y;
            camZ = pos.z;
            return;
        }
        if (client.player != null) {
            camX = client.player.getX();
            camY = client.player.getY();
            camZ = client.player.getZ();
        }
    }

    /** Fills the view direction fields; only needed on the throttled path. */
    private static void updateCameraForward() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.gameRenderer == null || client.gameRenderer.getCamera() == null) {
            fwdX = fwdY = fwdZ = 0.0;
            return;
        }
        double pitch = Math.toRadians(client.gameRenderer.getCamera().getPitch());
        double yaw = Math.toRadians(client.gameRenderer.getCamera().getYaw());
        double cosPitch = Math.cos(pitch);
        fwdX = -Math.sin(yaw) * cosPitch;
        fwdY = -Math.sin(pitch);
        fwdZ = Math.cos(yaw) * cosPitch;
    }

    private static final class PendingChunk {
        private final ChunkBuilder.BuiltChunk chunk;
        private final long sequence;
        private final long queuedAt;
        private double distanceSq;

        private PendingChunk(ChunkBuilder.BuiltChunk chunk, long sequence) {
            this.chunk = chunk;
            this.sequence = sequence;
            this.queuedAt = System.currentTimeMillis();
        }
    }
}