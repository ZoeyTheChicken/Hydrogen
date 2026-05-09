package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import me.parallax.hydrogen.client.tntoptimizer.DeferredParticle;
import me.parallax.hydrogen.client.tntoptimizer.TNTOptimizerShared;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@SuppressWarnings("SpellCheckingInspection")
@Mixin(ParticleManager.class)
public abstract class TNTOptimizerParticleMixin {

    @Inject(
            method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void hydrogen$cullExplosionParticle(
            ParticleEffect parameters,
            double x, double y, double z,
            double velocityX, double velocityY, double velocityZ,
            CallbackInfoReturnable<Particle> cir) {

        if (!OptimizationManager.isEnabled()) return;

        if (!TNTOptimizerShared.isExplosionParticle(parameters)) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) return;

        double px = client.player.getX();
        double py = client.player.getY();
        double pz = client.player.getZ();
        double dx = x - px, dy = y - py, dz = z - pz;
        if (dx * dx + dy * dy + dz * dz > TNTOptimizerShared.MAX_DIST_SQ) {
            cir.setReturnValue(null);
            return;
        }

        if (!TNTOptimizerShared.FRUSTUM.testSphere((float) x, (float) y, (float) z, 1.5f)) {
            cir.setReturnValue(null);
            return;
        }

        if (TNTOptimizerShared.activeParticles >= TNTOptimizerShared.MAX_PARTICLES) {
            TNTOptimizerShared.DEFERRED.add(
                    new DeferredParticle(parameters, x, y, z, velocityX, velocityY, velocityZ));
            cir.setReturnValue(null);
            return;
        }

        TNTOptimizerShared.activeParticles++;
    }
}