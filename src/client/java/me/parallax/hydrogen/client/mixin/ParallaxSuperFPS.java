package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Throttles hostile mob AI only — passive mobs are handled by
 * HydrogenEntityTickOptimizer to avoid double-injection conflicts.
 * Only applies server-side and only beyond 64 blocks from any player.
 */
@Mixin(net.minecraft.entity.mob.MobEntity.class)
public abstract class ParallaxSuperFPS {

    @Unique private int hydrogen_tickCounter = 0;
    @Unique private static final double HOSTILE_CULL_DIST_SQ = 64.0 * 64.0;
    @Unique private static final int    HOSTILE_THROTTLE      = 2;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void hydrogen_throttleHostileAI(CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        net.minecraft.entity.mob.MobEntity self = (net.minecraft.entity.mob.MobEntity) (Object) this;

        if (!(self instanceof net.minecraft.entity.mob.HostileEntity)) return;

        World world = self.getEntityWorld();
        if (!(world instanceof ServerWorld sw)) return;
        if (sw.getPlayers().isEmpty()) return;

        boolean anyClose = sw.getPlayers().stream().anyMatch(p ->
                self.squaredDistanceTo(p) <= HOSTILE_CULL_DIST_SQ);

        if (anyClose) return;

        hydrogen_tickCounter++;
        if (hydrogen_tickCounter < HOSTILE_THROTTLE) {
            ci.cancel();
        } else {
            hydrogen_tickCounter = 0;
        }
    }
}