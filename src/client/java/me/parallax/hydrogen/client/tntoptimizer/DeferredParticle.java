package me.parallax.hydrogen.client.tntoptimizer;

import net.minecraft.particle.ParticleEffect;

/**
 * Lightweight value type used by TNTOptimizer to queue particle spawns
 * that exceeded the per-tick budget.
 *
 * Must live outside the @Mixin class — Mixin does not allow non-@Mixin
 * inner classes inside a mixin target.
 */
public record DeferredParticle(
        ParticleEffect effect,
        double x, double y, double z,
        double vx, double vy, double vz
) {}