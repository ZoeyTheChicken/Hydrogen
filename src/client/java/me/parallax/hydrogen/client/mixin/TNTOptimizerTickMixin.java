package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import me.parallax.hydrogen.client.tntoptimizer.DeferredParticle;
import me.parallax.hydrogen.client.tntoptimizer.TNTOptimizerShared;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Iterator;

@SuppressWarnings({"DataFlowIssue", "RedundantCast"})
@Mixin(ClientWorld.class)
public abstract class TNTOptimizerTickMixin {

    @Inject(method = "tickEntities", at = @At("HEAD"))
    private void hydrogen$onTickEntities(CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null) return;

        long tick = client.world.getTime();
        if (tick != TNTOptimizerShared.lastFrustumTick) {
            TNTOptimizerShared.lastFrustumTick = tick;
            TNTOptimizerShared.activeParticles = 0;
            hydrogen$rebuildFrustum(client);
        }

        hydrogen$drainDeferred(client);
    }

    @Unique
    private static void hydrogen$rebuildFrustum(MinecraftClient client) {
        if (client.gameRenderer == null) return;
        Camera camera = client.gameRenderer.getCamera();
        if (camera == null) return;

        float fov = (float) (double) client.options.getFov().getValue();
        Matrix4f proj = client.gameRenderer.getBasicProjectionMatrix(fov);

        Matrix4f view = new Matrix4f()
                .identity()
                .rotateX((float) Math.toRadians(camera.getPitch()))
                .rotateY((float) Math.toRadians(camera.getYaw() + 180.0f));

        Matrix4f viewProj = new Matrix4f(proj).mul(view);
        TNTOptimizerShared.FRUSTUM.set(viewProj, true);
    }

    @Unique
    private static void hydrogen$drainDeferred(MinecraftClient client) {
        if (TNTOptimizerShared.DEFERRED.isEmpty()) return;

        while (TNTOptimizerShared.DEFERRED.size() > TNTOptimizerShared.MAX_PARTICLES * 2) {
            TNTOptimizerShared.DEFERRED.poll();
        }

        ClientWorld world = (ClientWorld) (Object) client.world;

        int processed = 0;
        Iterator<DeferredParticle> it = TNTOptimizerShared.DEFERRED.iterator();

        while (it.hasNext() && processed < TNTOptimizerShared.BATCH_SIZE) {
            DeferredParticle dp = it.next();
            it.remove();
            processed++;

            if (TNTOptimizerShared.activeParticles >= TNTOptimizerShared.MAX_PARTICLES) break;

            if (client.player != null) {
                double px = client.player.getX();
                double py = client.player.getY();
                double pz = client.player.getZ();
                double dx = dp.x() - px, dy = dp.y() - py, dz = dp.z() - pz;
                if (dx * dx + dy * dy + dz * dz > TNTOptimizerShared.MAX_DIST_SQ) continue;
            }

            if (!TNTOptimizerShared.FRUSTUM.testSphere(
                    (float) dp.x(), (float) dp.y(), (float) dp.z(), 1.5f)) continue;

            world.addParticleClient(dp.effect(), dp.x(), dp.y(), dp.z(), dp.vx(), dp.vy(), dp.vz());
            TNTOptimizerShared.activeParticles++;
        }
    }
}