package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.locks.LockSupport;

@Mixin(value = GameRenderer.class, priority = 900)
public abstract class HydrogenFrameStabilizer {


    @Unique private static final double ALPHA_FAST       = 0.25;
    @Unique private static final double ALPHA_MID        = 0.08;
    @Unique private static final double ALPHA_MACRO      = 0.02;
    @Unique private static final double SPIKE_SMALL      = 2.0;
    @Unique private static final double SPIKE_LARGE      = 3.0;
    @Unique private static final double SPIKE_HUGE       = 5.0;
    @Unique private static final long   RECOVER_SMALL_NS = 500_000L;
    @Unique private static final long   RECOVER_LARGE_NS = 1_000_000L;
    @Unique private static final long   RECOVER_HUGE_NS  = 2_000_000L;
    @Unique private static final long   SPIN_THRESHOLD_NS  = 2_000_000L;
    @Unique private static final long   BARE_SPIN_NS       = 200_000L;
    @Unique private double  h_emaFast    = 0;
    @Unique private double  h_emaMid    = 0;
    @Unique private double  h_emaMacro  = 0;
    @Unique private long    h_frameStart = 0;
    @Unique private long    h_lastEnd    = 0;
    @Unique private int     h_spikeTier  = 0;
    @Unique private boolean h_boosted    = false;

    @Inject(method = "render", at = @At("HEAD"))
    private void h_head(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        if (!h_boosted) {
            Thread.currentThread().setPriority(Thread.MAX_PRIORITY);
            h_boosted = true;
        }

        if (h_spikeTier > 0) {
            final long parkNs = switch (h_spikeTier) {
                case 1  -> RECOVER_SMALL_NS;
                case 2  -> RECOVER_LARGE_NS;
                default -> RECOVER_HUGE_NS;
            };
            LockSupport.parkNanos(parkNs);
            final long settleEnd = System.nanoTime() + 100_000L;
            while (System.nanoTime() < settleEnd) Thread.onSpinWait();
            h_spikeTier = 0;
        }

        h_frameStart = System.nanoTime();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void h_tail(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;
        if (h_frameStart == 0) return;

        final long now      = System.nanoTime();
        final long duration = now - h_frameStart;

        if (h_emaMacro == 0) {
            h_emaFast  = duration;
            h_emaMid   = duration;
            h_emaMacro = duration;
        } else {
            h_emaFast  = ALPHA_FAST  * duration + (1.0 - ALPHA_FAST)  * h_emaFast;
            h_emaMid   = ALPHA_MID   * duration + (1.0 - ALPHA_MID)   * h_emaMid;
            h_emaMacro = ALPHA_MACRO * duration + (1.0 - ALPHA_MACRO) * h_emaMacro;
        }

        if (h_emaMacro > 0) {
            final double ratio = duration / h_emaMacro;
            if      (ratio >= SPIKE_HUGE)  h_spikeTier = 3;
            else if (ratio >= SPIKE_LARGE) h_spikeTier = 2;
            else if (ratio >= SPIKE_SMALL) h_spikeTier = 1;
            else                           h_spikeTier = 0;
        }

        h_precisionSleep(now);

        h_lastEnd = System.nanoTime();
    }
    @Unique
    private void h_precisionSleep(long frameEndNs) {
        final int fpsCap = MinecraftClient.getInstance().options.getMaxFps().getValue();
        if (fpsCap <= 0 || fpsCap >= 260) return;

        final long frameBudgetNs = 1_000_000_000L / fpsCap;
        final long targetNs      = h_lastEnd + frameBudgetNs;
        final long remaining     = targetNs - frameEndNs;

        if (remaining <= 0) return;

        final long parkUntil = targetNs - SPIN_THRESHOLD_NS;
        if (System.nanoTime() < parkUntil) {
            LockSupport.parkNanos(parkUntil - System.nanoTime());
        }

        final long spinUntil = targetNs - BARE_SPIN_NS;
        while (System.nanoTime() < spinUntil) {
            Thread.onSpinWait();
        }

        while (System.nanoTime() < targetNs) {}
    }
}