package me.parallax.hydrogen.mixin;

import net.minecraft.block.Block;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.function.BooleanSupplier;

@Mixin(ServerWorld.class)
public abstract class HydrogenChunkEngine {

    // Pre-allocated primitive array — no boxing, no GC
    @Unique private static final int MAX_TRACKED = 512;
    @Unique private final long[] hydrogen_updatedPositions = new long[MAX_TRACKED];
    @Unique private int  hydrogen_updateCount  = 0;
    @Unique private boolean hydrogen_inTick    = false;
    @Unique private boolean hydrogen_tableFull = false;

    @Inject(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("HEAD"))
    private void hydrogen_tickStart(BooleanSupplier sup, CallbackInfo ci) {
        hydrogen_inTick     = true;
        hydrogen_updateCount = 0;
        hydrogen_tableFull  = false;
    }

    @Inject(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("RETURN"))
    private void hydrogen_tickEnd(BooleanSupplier sup, CallbackInfo ci) {
        hydrogen_inTick = false;
    }

    @Inject(method = "updateNeighbors", at = @At("HEAD"), cancellable = true)
    private void hydrogen_deduplicateNeighborUpdates(BlockPos pos, Block block, CallbackInfo ci) {
        if (!hydrogen_inTick) return;

        // Once table is full stop deduplicating — avoid O(n) scan cost
        if (hydrogen_tableFull) return;

        long packed = pos.asLong();

        // Linear scan — fast for small N, cache-friendly, zero allocation
        for (int i = 0; i < hydrogen_updateCount; i++) {
            if (hydrogen_updatedPositions[i] == packed) {
                ci.cancel(); // duplicate — skip
                return;
            }
        }

        // New position — record it
        if (hydrogen_updateCount < MAX_TRACKED) {
            hydrogen_updatedPositions[hydrogen_updateCount++] = packed;
        } else {
            // Table full — stop deduplicating for rest of this tick
            hydrogen_tableFull = true;
        }
    }
}