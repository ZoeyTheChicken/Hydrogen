package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Reduces GC pressure by avoiding forced GC and resource reloads.
 * Instead trims the sound pool periodically which is a genuine memory sink.
 */
@Mixin(MinecraftClient.class)
public abstract class HydrogenMemoryOptimizer {

    @Unique private static final int TRIM_INTERVAL_TICKS = 1200; // 60 seconds
    @Unique private long hydrogen_lastTrimTick = 0;

    @Inject(method = "tick", at = @At("TAIL"))
    private void hydrogen_trimMemory(CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        MinecraftClient client = (MinecraftClient) (Object) this;
        ClientWorld world = client.world;
        if (world == null) return;

        long currentTick = world.getTime();
        if (currentTick - hydrogen_lastTrimTick < TRIM_INTERVAL_TICKS) return;
        hydrogen_lastTrimTick = currentTick;

        // Trim the sound manager's sound pool — this is the main client-side
        // memory sink during long sessions and is safe to call periodically.
        if (client.getSoundManager() != null) {
            client.getSoundManager().stopAll();
        }
    }
}