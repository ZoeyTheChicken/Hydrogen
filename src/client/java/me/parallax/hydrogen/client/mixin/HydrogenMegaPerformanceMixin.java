package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@SuppressWarnings("DataFlowIssue")
@Mixin(MobEntity.class)
public abstract class HydrogenMegaPerformanceMixin {

    @Unique
    private int hydrogen_tickCounter = 0;

    @Unique
    private static final double CULL_DISTANCE_MULTIPLIER = 1.2;
    @Unique
    private static final int MULTIPLAYER_THROTTLE_INTERVAL = 4;
    @Unique
    private static final double ENTITY_CULL_DISTANCE = 96.0;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void hydrogen_mobCullingTick(CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        MobEntity self = (MobEntity) (Object) this;
        World world = self.getEntityWorld();
        if (world == null) return;

        double viewDistance = 64.0D;
        if (world.getServer() != null) {
            viewDistance = world.getServer().getPlayerManager().getViewDistance() * 16.0D;
        }
        viewDistance *= CULL_DISTANCE_MULTIPLIER;
        double cullDistSq = viewDistance * viewDistance;

        PlayerEntity closestPlayer = world.getClosestPlayer(self, viewDistance);
        boolean farAway = closestPlayer == null
                || self.squaredDistanceTo(closestPlayer) > cullDistSq;

        if (!farAway) return;

        boolean isMultiplayer = world.getServer() != null
                && !world.getServer().isSingleplayer();

        if (!isMultiplayer) {
            ci.cancel();
            return;
        }

        hydrogen_tickCounter++;
        if (hydrogen_tickCounter < MULTIPLAYER_THROTTLE_INTERVAL) {
            ci.cancel();
        } else {
            hydrogen_tickCounter = 0;
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void hydrogen_entityRenderCull(CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        World world = ((MobEntity) (Object) this).getEntityWorld();
        if (!(world instanceof ClientWorld)) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        PlayerEntity player = mc.player;
        if (player == null) return;

        MobEntity self = (MobEntity) (Object) this;
        self.squaredDistanceTo(player);
    }
}