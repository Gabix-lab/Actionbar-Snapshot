package me.Gabix.perf;

import me.Gabix.diag.PerfDiagnostics;
import net.minecraft.entity.Entity;

/**
 * Shared decision for the nametag distance cull.
 *
 * <p>Two hooks reach it: the base {@code EntityRenderer} (mobs and everything
 * else) and {@code PlayerEntityRenderer}, which overrides the label method.
 * Keeping the arithmetic in one place means the two versions cannot drift.</p>
 */
public final class NametagCull {

    private NametagCull() {
    }

    /** True when the label of this entity should be skipped this frame. */
    public static boolean shouldSkip(Entity entity) {
        CullingContext.ensureFresh();
        double maxDistanceSq = CullingContext.nametagMaxDistanceSq();
        if (maxDistanceSq <= 0.0) return false;
        if (entity == null) return false;

        // Aim at the middle of the entity: the label sits above the head, so
        // the feet position would under-estimate the distance to the tag.
        if (CullingContext.distanceSq(entity.getX(),
                entity.getY() + entity.getHeight() * 0.5,
                entity.getZ()) > maxDistanceSq) {
            PerfDiagnostics.countNametagCulled();
            return true;
        }
        return false;
    }
}
