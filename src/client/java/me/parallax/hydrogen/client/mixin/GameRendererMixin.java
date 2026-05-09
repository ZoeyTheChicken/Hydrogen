package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.FrameTimeCollector;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    // ThreadLocal so we don't need a field on the mixin target
    private static final ThreadLocal<Long> hydrogen$frameStart = new ThreadLocal<>();

    @Inject(method = "render", at = @At("HEAD"))
    private void hydrogen$onRenderStart(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        hydrogen$frameStart.set(System.nanoTime());
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void hydrogen$onRenderEnd(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        Long start = hydrogen$frameStart.get();
        if (start != null) {
            double frameMs = (System.nanoTime() - start) / 1_000_000.0;
            FrameTimeCollector.getInstance().record(frameMs);
        }
    }
}