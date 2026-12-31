package me.Gabix.perf;

/**
 * Position reader for {@code net.minecraft.client.particle.Particle}.
 *
 * <p>Vanilla keeps the particle position in three protected fields and only
 * exposes them through {@code getBoundingBox()}; reading the box centre would
 * allocate a {@link net.minecraft.util.math.Vec3d} per particle per frame.
 * {@code ParticleMixin} implements this interface with direct field reads.</p>
 */
public interface ParticlePosition {

    double mvp$getX();

    double mvp$getY();

    double mvp$getZ();
}
