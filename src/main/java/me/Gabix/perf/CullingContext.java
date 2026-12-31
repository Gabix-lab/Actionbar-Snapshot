package me.Gabix.perf;

import me.Gabix.core.ConfigStore;
import me.Gabix.core.StorageConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;

/**
 * The culling values that used to be re-read for every single entity and block
 * entity, cached once per rendered frame.
 *
 * <p>Before this class, {@code BlockEntityRenderDispatcher.render} did five
 * lookups (config, client, camera, camera position, distance clamp) for every
 * block entity of every frame. A base with a few hundred chests and signs paid
 * that a few hundred times per frame, which is real render-thread time at high
 * frame rates.</p>
 *
 * <p>Freshness is tracked with a frame counter, not with timestamps. The
 * previous version called {@link System#nanoTime()} once per entity and once
 * per block entity to decide whether the cache was still young enough; that is
 * a few tens of nanoseconds each, but it ran hundreds or thousands of times per
 * frame. The client render loop bumps {@link #onClientFrame()}, so one integer
 * comparison per entity is enough and the cache is exactly as fresh as the
 * vanilla frame — no staleness window at all.</p>
 *
 * <p>The owner of {@link #beginFrame()} is still {@code WorldRenderer.render}
 * (which matches vanilla's own per-frame work), but it is no longer required
 * for correctness: any caller that arrives before that hook refreshes the
 * cache once for the frame.</p>
 */
public final class CullingContext {

    private static final double MIN_DISTANCE = 16.0;
    private static final double MAX_DISTANCE = 128.0;

    private static double cameraX;
    private static double cameraY;
    private static double cameraZ;

    private static double entityMaxDistanceSq;
    private static double blockEntityMaxDistanceSq;
    private static double particleMaxDistanceSq;
    private static double nametagMaxDistanceSq;

    private static boolean entityCulling;
    private static boolean blockEntityCulling;
    private static boolean particleCulling;

    /** Incremented by the client render loop, once per rendered frame. */
    private static volatile long frameEpoch;
    /** Frame the cached values belong to; {@link Long#MIN_VALUE} before the first refresh. */
    private static long primedEpoch = Long.MIN_VALUE;

    private CullingContext() {
    }

    /** Called at the start of every client frame, before any renderer runs. */
    public static void onClientFrame() {
        frameEpoch++;
    }

    /** Called once at the start of the world render pass. */
    public static void beginFrame() {
        refresh();
    }

    /** Cheap guard for callers that are not inside the cached frame. */
    public static void ensureFresh() {
        if (primedEpoch != frameEpoch) {
            refresh();
        }
    }

    private static void refresh() {
        primedEpoch = frameEpoch;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.gameRenderer == null) {
            disable();
            return;
        }
        Camera camera = client.gameRenderer.getCamera();
        if (camera == null) {
            disable();
            return;
        }
        Vec3d position = camera.getPos();
        cameraX = position.x;
        cameraY = position.y;
        cameraZ = position.z;

        StorageConfig config = ConfigStore.get();
        if (config == null) {
            disable();
            return;
        }

        boolean cullSection = config.sectionCulling;
        entityCulling = cullSection && config.entityCulling;
        blockEntityCulling = cullSection && config.blockEntityCulling;
        entityMaxDistanceSq = squared(clamp(config.entityCullDistance));
        blockEntityMaxDistanceSq = squared(clamp(config.blockEntityCullDistance));

        // 0 is the "off" marker: the particle hook then does a single compare.
        particleCulling = cullSection && config.particleCulling;
        particleMaxDistanceSq = particleCulling
                ? squared(clamp(config.particleCullDistance))
                : 0.0;

        nametagMaxDistanceSq = cullSection && config.nametagCulling
                ? squared(clamp(config.nametagCullDistance))
                : 0.0;
    }

    private static void disable() {
        entityCulling = false;
        blockEntityCulling = false;
        particleCulling = false;
        particleMaxDistanceSq = 0.0;
        nametagMaxDistanceSq = 0.0;
    }

    private static double clamp(int value) {
        return Math.max(MIN_DISTANCE, Math.min(MAX_DISTANCE, value));
    }

    private static double squared(double value) {
        return value * value;
    }

    /** Squared distance from the cached camera position. */
    public static double distanceSq(double x, double y, double z) {
        double dx = x - cameraX;
        double dy = y - cameraY;
        double dz = z - cameraZ;
        return dx * dx + dy * dy + dz * dz;
    }

    public static double cameraX() {
        return cameraX;
    }

    public static double cameraY() {
        return cameraY;
    }

    public static double cameraZ() {
        return cameraZ;
    }

    public static boolean entityCulling() {
        return entityCulling;
    }

    public static boolean blockEntityCulling() {
        return blockEntityCulling;
    }

    public static double entityMaxDistanceSq() {
        return entityMaxDistanceSq;
    }

    public static double blockEntityMaxDistanceSq() {
        return blockEntityMaxDistanceSq;
    }

    public static boolean particleCulling() {
        return particleCulling;
    }

    /** Squared distance limit for particles, or 0 when particle culling is off. */
    public static double particleMaxDistanceSq() {
        return particleMaxDistanceSq;
    }

    /** Squared distance limit for nametags, or 0 when nametag culling is off. */
    public static double nametagMaxDistanceSq() {
        return nametagMaxDistanceSq;
    }
}
