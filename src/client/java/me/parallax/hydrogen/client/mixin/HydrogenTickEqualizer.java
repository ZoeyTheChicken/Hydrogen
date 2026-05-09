package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(MinecraftClient.class)
public abstract class HydrogenTickEqualizer {

    @Unique
    private static final long TARGET_FRAME_TIME = 32_000_000; // 60 FPS in nanoseconds
    @Unique
    private static final long MAX_FRAME_TIME = 50_000_000; // 20 FPS minimum

    @Unique
    private long hydrogen_lastFrameTime = 0;
    @Unique
    private long hydrogen_accumulatedLag = 0;

    @Inject(method = "render", at = @At("HEAD"))
    private void hydrogen_framePacing(CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        long currentTime = System.nanoTime();

        if (hydrogen_lastFrameTime != 0) {
            long frameDuration = currentTime - hydrogen_lastFrameTime;

            if (frameDuration > TARGET_FRAME_TIME) {
                hydrogen_accumulatedLag += frameDuration - TARGET_FRAME_TIME;
            }

            if (frameDuration < TARGET_FRAME_TIME && hydrogen_accumulatedLag <= 0) {
                try {
                    long sleepTime = (TARGET_FRAME_TIME - frameDuration) / 1_000_000;
                    if (sleepTime > 0 && sleepTime < 10) {
                        Thread.sleep(sleepTime);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }

            if (hydrogen_accumulatedLag > 0) {
                hydrogen_accumulatedLag = Math.max(0, hydrogen_accumulatedLag - TARGET_FRAME_TIME);
            }
        }

        hydrogen_lastFrameTime = System.nanoTime();
    }
}