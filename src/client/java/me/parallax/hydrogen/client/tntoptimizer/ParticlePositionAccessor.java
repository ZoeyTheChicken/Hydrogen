package me.parallax.hydrogen.client.tntoptimizer;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * ParticlePositionAccessor — Hydrogen Performance Mod
 *
 * Exposes the protected position fields on Particle.
 *
 * In Yarn 1.21.1, Particle has NO getX()/getY()/getZ() methods.
 * Position is stored as protected double fields named "x", "y", "z".
 *
 * Yarn name  | Intermediary  | Field type
 * -----------|---------------|------------
 * x          | field_3874    | double
 * y          | field_3854    | double
 * z          | field_3871    | double
 *
 * These are verified from the Yarn 1.21 Javadoc field listing.
 */
@Mixin(Particle.class)
public interface ParticlePositionAccessor {

    @Accessor("x")
    double hydrogen$getX();

    @Accessor("y")
    double hydrogen$getY();

    @Accessor("z")
    double hydrogen$getZ();
}