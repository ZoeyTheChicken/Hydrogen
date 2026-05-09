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
public abstract class HydrogenMobCullMixin {

    @Unique
    private int hydrogen_tickCounter = 0;

    @Unique
    private static final double CULL_DISTANCE_MULTIPLIER = 1.2;
    @Unique
    private static final int MULTIPLAYER_THROTTLE_INTERVAL = 4;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void hydrogen_throttleMobAI(CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        MobEntity self = (MobEntity) (Object) this;
        World world = self.getEntityWorld();
        if (world == null || world.getServer() == null) return;

        double viewDistance = world.getServer().getPlayerManager().getViewDistance() * 16.0D;
        viewDistance *= CULL_DISTANCE_MULTIPLIER;
        double viewDistanceSq = viewDistance * viewDistance;

        PlayerEntity closestPlayer = world.getClosestPlayer(self, viewDistance);
        boolean farAway = closestPlayer == null
                || self.squaredDistanceTo(closestPlayer) > viewDistanceSq;

        if (!farAway) return;

        boolean isSingleplayer = world.getServer().getPlayerManager().getCurrentPlayerCount() <= 1;

        if (isSingleplayer) {
            ci.cancel();
        } else {
            hydrogen_tickCounter++;
            if (hydrogen_tickCounter < MULTIPLAYER_THROTTLE_INTERVAL) {
                ci.cancel();
            } else {
                hydrogen_tickCounter = 0;
            }
        }
    }
}