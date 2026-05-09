package me.parallax.hydrogen.client;

/**
 * Implemented by HydrogenParticleMixin at runtime via Mixin.
 * Non-mixin classes cast Particle instances to this interface
 * to access the otherwise-protected x/y/z fields.
 */
public interface HydrogenParticleAccessor {
    double hydrogen_getX();
    double hydrogen_getY();
    double hydrogen_getZ();
}