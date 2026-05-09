package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerWorld.class)
public abstract class HydrogenWorldTickOptimizer {

    @Unique
    private static final double TICK_RADIUS_SQ = 128.0 * 128.0;

    @Inject(method = "tickChunk", at = @At("HEAD"), cancellable = true)
    private void hydrogen_cullDistantChunkTicks(WorldChunk chunk, int randomTickSpeed, CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        ServerWorld world = (ServerWorld) (Object) this;

        if (world.getPlayers().isEmpty()) return;

        ChunkPos chunkPos = chunk.getPos();
        double cx = chunkPos.getStartX() + 8;
        double cz = chunkPos.getStartZ() + 8;

        boolean anyPlayerNear = world.getPlayers().stream().anyMatch(player -> {
            double dx = cx - player.getX();
            double dz = cz - player.getZ();
            return dx * dx + dz * dz <= TICK_RADIUS_SQ;
        });

        if (!anyPlayerNear) ci.cancel();
    }
}