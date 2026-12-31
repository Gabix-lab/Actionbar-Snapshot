package me.Gabix.perf;

import me.Gabix.core.StorageConfig;
import me.Gabix.diag.PerfDiagnostics;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Skips drawing entities that are too far away to be worth their draw call.
 *
 * <p>The vanilla entity loop still visits every loaded entity, so this wraps
 * the world's entity iterable in a lazy filter. No per-frame list is
 * allocated and the entities that survive are handed to the vanilla renderer
 * unchanged.</p>
 *
 * <p>Distance is computed from {@link CullingContext}, which is refreshed once
 * per frame. The previous version called {@code entity.getPos()} for every
 * entity, and that allocates a new {@link net.minecraft.util.math.Vec3d} each
 * time: hundreds of short-lived objects per frame, on the render thread.</p>
 *
 * <p>Players and named entities (custom bosses, nametagged mobs) are never
 * culled by default: they are exactly the entities a player still wants to see
 * at range. The same goes for the dragon and the wither. On crowded servers the
 * player models and their nametags are the largest remaining cost, so the
 * "player culling" option extends the distance rule to players too; self and
 * the camera entity are still always drawn.</p>
 */
public final class EntityCulling {

    private EntityCulling() {
    }

    public static Iterable<Entity> filter(Iterable<Entity> original, StorageConfig config) {
        if (original == null) return null;
        if (config == null || !config.sectionCulling || !config.entityCulling) return original;

        CullingContext.ensureFresh();
        if (!CullingContext.entityCulling()) return original;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return original;

        PerfDiagnostics.beginEntityFrame();
        return new CullingIterable(original, CullingContext.entityMaxDistanceSq(),
                client.player, client.getCameraEntity(),
                config.sectionCulling && config.playerCulling,
                config.sectionCulling && config.cullNamedEntities);
    }

    private static boolean keep(Entity entity, double maxDistanceSq, Entity self, Entity cameraEntity,
                                boolean cullPlayers, boolean cullNamed) {
        if (entity == null) return false;
        if (entity == self || entity == cameraEntity) {
            PerfDiagnostics.countEntityDrawn();
            return true;
        }
        if (!cullPlayers && entity instanceof PlayerEntity) {
            PerfDiagnostics.countEntityDrawn();
            return true;
        }
        if (!cullNamed && entity.hasCustomName()) {
            PerfDiagnostics.countEntityDrawn();
            return true;
        }

        EntityType<?> type = entity.getType();
        if (type == EntityType.ENDER_DRAGON || type == EntityType.WITHER) {
            PerfDiagnostics.countEntityDrawn();
            return true;
        }

        if (CullingContext.distanceSq(entity.getX(), entity.getY(), entity.getZ()) <= maxDistanceSq) {
            PerfDiagnostics.countEntityDrawn();
            return true;
        }
        PerfDiagnostics.countEntityCulled();
        return false;
    }

    private static final class CullingIterable implements Iterable<Entity> {
        private final Iterable<Entity> delegate;
        private final double maxDistanceSq;
        private final Entity self;
        private final Entity cameraEntity;
        private final boolean cullPlayers;
        private final boolean cullNamed;

        private CullingIterable(Iterable<Entity> delegate, double maxDistanceSq,
                                Entity self, Entity cameraEntity, boolean cullPlayers,
                                boolean cullNamed) {
            this.delegate = delegate;
            this.maxDistanceSq = maxDistanceSq;
            this.self = self;
            this.cameraEntity = cameraEntity;
            this.cullPlayers = cullPlayers;
            this.cullNamed = cullNamed;
        }

        @Override
        public Iterator<Entity> iterator() {
            return new CullingIterator(delegate.iterator(), maxDistanceSq, self, cameraEntity,
                    cullPlayers, cullNamed);
        }
    }

    private static final class CullingIterator implements Iterator<Entity> {
        private final Iterator<Entity> delegate;
        private final double maxDistanceSq;
        private final Entity self;
        private final Entity cameraEntity;
        private final boolean cullPlayers;
        private final boolean cullNamed;

        private Entity pending;
        private boolean hasPending;
        private boolean exhausted;

        private CullingIterator(Iterator<Entity> delegate, double maxDistanceSq,
                                Entity self, Entity cameraEntity, boolean cullPlayers,
                                boolean cullNamed) {
            this.delegate = delegate;
            this.maxDistanceSq = maxDistanceSq;
            this.self = self;
            this.cameraEntity = cameraEntity;
            this.cullPlayers = cullPlayers;
            this.cullNamed = cullNamed;
        }

        @Override
        public boolean hasNext() {
            if (hasPending) return true;
            while (!exhausted && delegate.hasNext()) {
                Entity entity = delegate.next();
                if (keep(entity, maxDistanceSq, self, cameraEntity, cullPlayers, cullNamed)) {
                    pending = entity;
                    hasPending = true;
                    return true;
                }
            }
            exhausted = true;
            return false;
        }

        @Override
        public Entity next() {
            if (!hasNext()) throw new NoSuchElementException();
            Entity entity = pending;
            pending = null;
            hasPending = false;
            return entity;
        }
    }
}
