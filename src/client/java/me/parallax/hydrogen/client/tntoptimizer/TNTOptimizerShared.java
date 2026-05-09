package me.parallax.hydrogen.client.tntoptimizer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.Queue;

public final class TNTOptimizerShared {

    private TNTOptimizerShared() {}

    // ── Tuning ────────────────────────────────────────────────────────────────
    public static final double MAX_DIST_SQ   = 64.0 * 64.0;
    public static final int    MAX_PARTICLES = 400; // tightened from 512
    public static final int    BATCH_SIZE    = 24;

    // ── Shared state (client thread only) ────────────────────────────────────
    public static final FrustumIntersection FRUSTUM = new FrustumIntersection();
    public static int  activeParticles  = 0;
    public static long lastFrustumTick  = -1L;
    public static long lastResetTick    = -1L;

    // ArrayDeque is faster than ArrayList for queue semantics
    public static final Queue<DeferredParticle> DEFERRED = new ArrayDeque<>();

    // ── Frustum update ────────────────────────────────────────────────────────
    /**
     * Rebuilds the frustum from the current projection and view matrices.
     * Must be called once per frame AFTER the camera is set up.
     * Called from HydrogenFrameStabilizer#h_head.
     */
    public static void updateFrustum() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.gameRenderer == null) return;

        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) return;

        // Build view matrix from camera yaw/pitch/position
        org.joml.Matrix4f view = new org.joml.Matrix4f();
        view.identity();
        view.rotateX((float) Math.toRadians(camera.getPitch()));
        view.rotateY((float) Math.toRadians(camera.getYaw() + 180.0f));
        view.translate(
                (float) -camera.getCameraPos().x,
                (float) -camera.getCameraPos().y,
                (float) -camera.getCameraPos().z
        );

        // Pull the projection matrix from GameRenderer
        // In 1.21.1 getBasicProjectionMatrix returns a Matrix4f
        org.joml.Matrix4f proj = mc.gameRenderer.getBasicProjectionMatrix(
                mc.options.getFov().getValue());

        // Combine into frustum
        FRUSTUM.set(new org.joml.Matrix4f(proj).mul(view));
    }

    // ── Per-tick reset ────────────────────────────────────────────────────────
    /**
     * Resets the per-tick particle counter and drains the deferred queue.
     * Called from TNTOptimizerTickMixin each tick.
     */
    public static void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.world == null) return;

        long tick = mc.world.getTime();
        if (tick == lastResetTick) return;
        lastResetTick = tick;

        activeParticles = 0;

        // Drain deferred queue — spawn up to BATCH_SIZE deferred particles
        int drained = 0;
        while (!DEFERRED.isEmpty() && drained < BATCH_SIZE) {
            DeferredParticle dp = DEFERRED.poll();
            if (dp == null) break;
            if (mc.particleManager != null) {
                mc.particleManager.addParticle(
                        dp.effect(), dp.x(), dp.y(), dp.z(),
                        dp.vx(), dp.vy(), dp.vz());
            }
            drained++;
            activeParticles++;
        }

        // Hard-cap deferred queue size to prevent runaway memory growth
        // e.g. during chain explosions with many TNT blocks
        while (DEFERRED.size() > MAX_PARTICLES * 2) {
            DEFERRED.poll();
        }
    }

    // ── Particle type check ───────────────────────────────────────────────────
    public static boolean isExplosionParticle(ParticleEffect effect) {
        return effect == ParticleTypes.EXPLOSION
                || effect == ParticleTypes.EXPLOSION_EMITTER
                || effect == ParticleTypes.POOF
                || effect == ParticleTypes.LARGE_SMOKE
                || effect == ParticleTypes.SMOKE;
    }
}