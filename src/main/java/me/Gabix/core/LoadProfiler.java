package me.Gabix.core;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Opt-in load profiler.
 *
 * <p>Turn it on with {@code -Dmvp.loadProfile=1} or the environment variable
 * {@code MVP_LOAD_PROFILE=1}. While disabled every method is a single boolean
 * check, so the calls can stay on the hot path permanently.</p>
 *
 * <p>What it measures:</p>
 * <ul>
 *   <li>init phases (config load, resource pack, each module)</li>
 *   <li>JOIN -&gt; first world tick -&gt; first rendered frame</li>
 *   <li>chunk queue depth, dispatch rate and time until the backlog drains</li>
 * </ul>
 *
 * <p>Output goes to stdout with the {@code [MVP-PROFILE]} prefix, so it ends
 * up in the same log as everything else.</p>
 */
public final class LoadProfiler {

    private static final String RAW_FLAG =
            System.getProperty("mvp.loadProfile", System.getenv("MVP_LOAD_PROFILE"));

    public static final boolean ENABLED = RAW_FLAG != null && !RAW_FLAG.isBlank()
            && !"0".equals(RAW_FLAG) && !"false".equalsIgnoreCase(RAW_FLAG);

    private static final long START_NS = System.nanoTime();
    private static final Map<String, Long> PHASES = new LinkedHashMap<>();

    private static String openPhase;
    private static long openPhaseStart;

    private static long initEndNs = -1L;
    private static long joinNs = -1L;
    private static long firstTickNs = -1L;
    private static long firstRenderNs = -1L;
    private static long worldReadyNs = -1L;

    private static long ticksSinceJoin;

    private static boolean firstChunkFrameLogged;
    private static long lastFrameNs;
    private static long frameIntervalSumNs;
    private static long frameIntervalCount;

    private static long chunkFrames;
    private static long chunkPendingSum;
    private static int chunkMaxPending;
    private static long chunkDispatched;
    private static long chunkImmediate;
    private static long backlogClearedNs = -1L;

    private static long lastLogNs;
    private static long loggedDispatched;
    private static long loggedImmediate;

    private static long frameWorkNs;
    private static long frameWorkMaxNs;
    private static long beginFrameCalls;
    private static long shouldDeferCalls;
    private static long loggedFrameWorkNs;

    private LoadProfiler() {
    }

    // ---------------------------------------------------------------- init

    public static void phaseStart(String name) {
        if (!ENABLED) return;
        if (openPhase != null) phaseEnd();
        openPhase = name;
        openPhaseStart = System.nanoTime();
    }

    public static void phaseEnd() {
        if (!ENABLED || openPhase == null) return;
        PHASES.merge(openPhase, System.nanoTime() - openPhaseStart, Long::sum);
        openPhase = null;
    }

    public static void initDone() {
        if (!ENABLED) return;
        phaseEnd();
        initEndNs = System.nanoTime();
        log("init total=" + fmt(initEndNs - START_NS) + "ms");
        for (Map.Entry<String, Long> entry : PHASES.entrySet()) {
            log("  " + pad(entry.getKey()) + fmt(entry.getValue()) + "ms");
        }
    }

    // ------------------------------------------------------- world loading

    public static void join() {
        if (!ENABLED) return;
        joinNs = System.nanoTime();
        firstTickNs = -1L;
        firstRenderNs = -1L;
        worldReadyNs = -1L;
        lastFrameNs = 0L;
        backlogClearedNs = -1L;
        ticksSinceJoin = 0L;
        log("JOIN");
    }

    public static void clientTick(boolean inWorld) {
        if (!ENABLED || joinNs < 0L) return;
        ticksSinceJoin++;
        if (inWorld && firstTickNs < 0L) {
            firstTickNs = System.nanoTime();
            log("first world tick +" + msSince(joinNs) + "ms after join (tick #" + ticksSinceJoin + ")");
        }
    }

    /** Called once the "Loading terrain" overlay is gone, i.e. the world is playable. */
    public static void worldReady() {
        if (!ENABLED || joinNs < 0L || worldReadyNs >= 0L) return;
        worldReadyNs = System.nanoTime();
        log("world playable +" + msSince(joinNs) + "ms after join");
    }

    public static void firstRender() {
        if (!ENABLED || joinNs < 0L || firstRenderNs >= 0L) return;
        firstRenderNs = System.nanoTime();
        log("first rendered frame +" + msSince(joinNs) + "ms after join");
    }

    // -------------------------------------------------------- chunk queue

    public static void chunkFrame(int pendingBefore, int pendingAfter, int candidates, int dispatched) {
        if (!ENABLED) return;

        long now = System.nanoTime();
        if (lastFrameNs != 0L) {
            frameIntervalSumNs += now - lastFrameNs;
            frameIntervalCount++;
        }
        lastFrameNs = now;

        chunkFrames++;
        chunkPendingSum += pendingBefore;
        if (pendingBefore > chunkMaxPending) chunkMaxPending = pendingBefore;
        chunkDispatched += dispatched;

        if (!firstChunkFrameLogged) {
            firstChunkFrameLogged = true;
            lastLogNs = now;
            if (joinNs >= 0L) {
                log("first chunk frame +" + msSince(joinNs) + "ms after join, queue=" + pendingAfter);
            }
            return;
        }

        if (pendingBefore > 0 && pendingAfter == 0 && backlogClearedNs < 0L && joinNs >= 0L) {
            backlogClearedNs = now;
            log(String.format(Locale.ROOT,
                    "chunk backlog cleared +%dms after join (frames=%d maxQueue=%d dispatched=%d immediate=%d avgQueue=%.1f)",
                    msSince(joinNs), chunkFrames, chunkMaxPending, chunkDispatched, chunkImmediate,
                    chunkFrames == 0 ? 0.0 : (double) chunkPendingSum / chunkFrames));
            return;
        }

        if (pendingAfter > 0 && now - lastLogNs >= 5_000_000_000L) {
            long windowNs = now - lastLogNs;
            log(String.format(Locale.ROOT,
                    "queue=%d (max %d) dispatched=%d/s immediate=%d/s frame=%.1fms avgQueue=%.1f "
                            + "beginFrame=%.3fms peak=%.3fms deferCalls=%d/s",
                    pendingAfter, chunkMaxPending,
                    perSecond(chunkDispatched - loggedDispatched, windowNs),
                    perSecond(chunkImmediate - loggedImmediate, windowNs),
                    frameIntervalCount == 0 ? 0.0
                            : (double) frameIntervalSumNs / frameIntervalCount / 1_000_000.0,
                    chunkFrames == 0 ? 0.0 : (double) chunkPendingSum / chunkFrames,
                    beginFrameCalls == 0 ? 0.0
                            : (frameWorkNs - loggedFrameWorkNs) / (double) beginFrameCalls / 1_000_000.0,
                    frameWorkMaxNs / 1_000_000.0,
                    perSecond(shouldDeferCalls, windowNs)));
            loggedDispatched = chunkDispatched;
            loggedImmediate = chunkImmediate;
            loggedFrameWorkNs = frameWorkNs;
            frameWorkMaxNs = 0L;
            frameIntervalSumNs = 0L;
            frameIntervalCount = 0L;
            lastLogNs = now;
        }
    }

    /** Chunks that bypassed the queue and were rebuilt synchronously. */
    public static void immediateRebuild() {
        if (!ENABLED) return;
        chunkImmediate++;
    }

    /** Time spent inside the optimizer's per-frame bookkeeping. */
    public static void frameWork(long nanos) {
        if (!ENABLED) return;
        beginFrameCalls++;
        frameWorkNs += nanos;
        if (nanos > frameWorkMaxNs) frameWorkMaxNs = nanos;
    }

    public static void shouldDeferCall() {
        if (!ENABLED) return;
        shouldDeferCalls++;
    }

    public static void noteOverflow(int maxPending) {
        if (!ENABLED) return;
        log("chunk queue overflow at " + maxPending + ", reverting to vanilla scheduling");
    }

    // ------------------------------------------------------------ helpers

    private static long perSecond(long count, long windowNs) {
        if (windowNs <= 0L) return 0L;
        return Math.round(count * 1_000_000_000.0 / windowNs);
    }

    private static long msSince(long sinceNs) {
        if (sinceNs <= 0L) return 0L;
        return (System.nanoTime() - sinceNs) / 1_000_000L;
    }

    private static String fmt(long nanos) {
        return String.format(Locale.ROOT, "%.1f", nanos / 1_000_000.0);
    }

    private static String pad(String name) {
        StringBuilder sb = new StringBuilder(name);
        while (sb.length() < 30) sb.append(' ');
        return sb.toString();
    }

    private static void log(String message) {
        System.out.println("[MVP-PROFILE] " + message);
    }
}
