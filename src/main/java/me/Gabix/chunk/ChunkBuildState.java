package me.Gabix.chunk;

/**
 * Per-{@code ChunkBuilder.BuiltChunk} state added by {@code BuiltChunkMixin}.
 *
 * <p>The mixin implements this interface, so every live built chunk can be
 * queried without reflection. Mixin fields are volatile because the build
 * completion callback can be observed from render-thread code while the
 * worker thread is finishing a task.</p>
 */
public interface ChunkBuildState {

    /** Wall-clock time (ms) when the chunk's GPU upload completed, or 0 if never built. */
    long mvp$getBuiltAt();

    void mvp$setBuiltAt(long value);

    /** True until this built chunk has produced its first successful build at its current origin. */
    boolean mvp$isFadeEligible();

    void mvp$setFadeEligible(boolean value);

    /** Wall-clock time (ms) when a rebuild was last dispatched (sync or async), or 0. */
    long mvp$getLastBuildAttempt();

    void mvp$setLastBuildAttempt(long value);

    /**
     * {@code builtAt} value at which this chunk was last proven fully occluded,
     * or 0 when it is not proven occluded. Kept on the chunk so the occlusion
     * check is a field compare instead of a hash map lookup.
     */
    long mvp$getOcclusionStamp();

    void mvp$setOcclusionStamp(long value);

    /**
     * Wall-clock time (ms) when this chunk's fade-in started, or 0 when it is
     * not fading. Stored on the chunk itself so the per-draw alpha lookup is a
     * field read instead of a hash map lookup with Long boxing.
     */
    long mvp$getFadeStart();

    void mvp$setFadeStart(long value);

    /**
     * Marks this chunk as built-but-empty: cancels any in-flight rebuild and
     * installs the shared empty data whose occlusion graph is open in every
     * direction. A skipped air section would otherwise stay at
     * {@code ChunkData.EMPTY}, whose {@code isVisibleThrough} is always false,
     * making the renderer's BFS treat it as an opaque wall and never reach
     * (or rebuild) the chunks behind it.
     */
    void mvp$markEmptyVisible();
}
