package me.parallax.hydrogen.client.tntoptimizer;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.ParticleTextureSheet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.ArrayDeque;
import java.util.Map;

/**
 * ParticleManagerAccessor — Hydrogen Performance Mod
 *
 * Exposes ParticleManager's private particle storage without reflection.
 *
 * Yarn 1.21.1 field name : "particles"
 * Intermediary name       : field_28477
 *
 * Key   = ParticleTextureSheet  (the render layer / texture sheet)
 * Value = ArrayDeque of every alive Particle in that layer
 */
@Mixin(ParticleManager.class)
public interface ParticleManagerAccessor {

    @Accessor("particles")
    Map<ParticleTextureSheet, ArrayDeque<Particle>> hydrogen$getParticles();
}