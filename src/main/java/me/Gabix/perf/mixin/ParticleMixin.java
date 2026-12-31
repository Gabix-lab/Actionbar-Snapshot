package me.Gabix.perf.mixin;

import me.Gabix.perf.ParticlePosition;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Exposes the particle position without allocating.
 *
 * <p>All three fields exist with the same name and type in 1.19.4, 1.20 and
 * 1.20.1, and they are the fields the particle's own {@code buildGeometry}
 * reads, so no state is duplicated.</p>
 */
@Mixin(Particle.class)
public abstract class ParticleMixin implements ParticlePosition {

    @Shadow
    protected double x;

    @Shadow
    protected double y;

    @Shadow
    protected double z;

    @Override
    public double mvp$getX() {
        return this.x;
    }

    @Override
    public double mvp$getY() {
        return this.y;
    }

    @Override
    public double mvp$getZ() {
        return this.z;
    }
}
