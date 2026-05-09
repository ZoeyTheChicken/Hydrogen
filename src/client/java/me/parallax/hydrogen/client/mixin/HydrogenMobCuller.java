package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MobEntity.class)
public abstract class HydrogenMobCuller {

    @Unique private static final double NEAR_CULL_DISTANCE    = 64.0;
    @Unique private static final double FAR_THROTTLE_DISTANCE = 128.0;
    @Unique private static final int    THROTTLE_INTERVAL     = 4;

    @Unique private static final double NEAR_CULL_SQ =
            NEAR_CULL_DISTANCE * NEAR_CULL_DISTANCE;
    @Unique private static final double FAR_THROTTLE_SQ =
            FAR_THROTTLE_DISTANCE * FAR_THROTTLE_DISTANCE;

    @Unique private int h_throttleCounter = 0;


    @Unique
    private double h_nearestPlayerDistSq(MobEntity self, World world) {
        PlayerEntity nearest = world.getClosestPlayer(self, FAR_THROTTLE_DISTANCE);
        if (nearest == null) return Double.MAX_VALUE;
        return self.squaredDistanceTo(nearest);
    }

    @Inject(method = "mobTick", at = @At("HEAD"), cancellable = true)
    private void h_cullAI(CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        final MobEntity self  = (MobEntity)(Object)this;
        final World     world = self.getEntityWorld();
        if (world.isClient()) return;

        final double distSq = h_nearestPlayerDistSq(self, world);
        if (distSq > NEAR_CULL_SQ) {
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void h_throttleFarTick(CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        final MobEntity self  = (MobEntity)(Object)this;
        final World     world = self.getEntityWorld();
        if (world.isClient()) return;

        final double distSq = h_nearestPlayerDistSq(self, world);
        if (distSq <= FAR_THROTTLE_SQ) return;

        if (++h_throttleCounter < THROTTLE_INTERVAL) {
            ci.cancel();
        } else {
            h_throttleCounter = 0;
        }
    }
}