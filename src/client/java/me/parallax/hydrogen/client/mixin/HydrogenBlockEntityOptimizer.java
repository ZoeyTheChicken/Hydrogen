package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntity.class)
public abstract class HydrogenBlockEntityOptimizer {

    @Unique
    private static final double BLOCK_ENTITY_ACTIVE_DISTANCE = 32.0;

    @Unique
    private static final double BLOCK_ENTITY_THROTTLE_DISTANCE = 64.0;

    @Unique
    private static final int THROTTLE_INTERVAL = 4;

    @Unique
    private int hydrogen_blockEntityTickCounter = 0;

    @Inject(method = "markDirty", at = @At("HEAD"), cancellable = true)
    private void hydrogen_throttleBlockEntityTicks(CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        BlockEntity self = (BlockEntity) (Object) this;
        World world = self.getWorld();
        if (world == null) return;

        // Only optimize on client side
        if (world instanceof net.minecraft.server.world.ServerWorld) return;

        BlockPos pos = self.getPos();
        MinecraftClient mc = MinecraftClient.getInstance();
        PlayerEntity player = mc.player;
        if (player == null) return;

        double distSq = player.squaredDistanceTo(pos.getX(), pos.getY(), pos.getZ());

        // Far away - aggressive throttling
        if (distSq > BLOCK_ENTITY_THROTTLE_DISTANCE * BLOCK_ENTITY_THROTTLE_DISTANCE) {
            hydrogen_blockEntityTickCounter++;
            if (hydrogen_blockEntityTickCounter < THROTTLE_INTERVAL * 2) {
                ci.cancel();
                return;
            }
            hydrogen_blockEntityTickCounter = 0;
        } else {
            hydrogen_blockEntityTickCounter = 0;
        }
    }
}