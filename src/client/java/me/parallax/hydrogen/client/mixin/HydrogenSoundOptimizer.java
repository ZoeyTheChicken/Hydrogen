package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import net.minecraft.client.sound.SoundSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundSystem.class)
public abstract class HydrogenSoundOptimizer {

    @Unique
    private static final int TICK_SKIP_INTERVAL = 3;

    @Unique
    private int hydrogen_tickCounter = 0;

    @Inject(method = "tick*", at = @At("HEAD"), cancellable = true)
    private void hydrogen_throttleSoundTicks(CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        hydrogen_tickCounter++;

        if (hydrogen_tickCounter < TICK_SKIP_INTERVAL) {
            ci.cancel();
            return;
        }

        hydrogen_tickCounter = 0;
    }
}