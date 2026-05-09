package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class HydrogenEntityTickOptimizer {

    @Unique private int hydrogen_tickSkip = 0;

    // Decorative throttle: every 4 ticks beyond 32 blocks
    @Unique private static final int  DECOR_INTERVAL  = 4;
    @Unique private static final double DECOR_DIST_SQ = 32.0 * 32.0;

    // Passive mob AI throttle: every 3 ticks beyond 48 blocks server-side
    @Unique private static final int  PASSIVE_INTERVAL  = 3;
    @Unique private static final double PASSIVE_DIST_SQ = 48.0 * 48.0;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void hydrogen_optimizeEntityTick(CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        Entity self = (Entity) (Object) this;
        World world = self.getEntityWorld();
        if (world == null) return;

        // ── Client-side decorative throttle ───────────────────────────────
        if (!(world instanceof ServerWorld serverWorld)) {
            if (!(self instanceof BoatEntity)
                    && !(self instanceof ArmorStandEntity)
                    && !(self instanceof ItemFrameEntity)) return;

            net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
            PlayerEntity clientPlayer = mc.player;
            if (clientPlayer == null) return;

            if (self.squaredDistanceTo(clientPlayer) > DECOR_DIST_SQ) {
                hydrogen_tickSkip++;
                if (hydrogen_tickSkip < DECOR_INTERVAL) { ci.cancel(); return; }
                hydrogen_tickSkip = 0;
            }
            return;
        }

        // ── Server-side passive mob throttle ──────────────────────────────
        // Only applies to passive mobs (chickens, sheep, cows, etc.)
        // Never applies to players, hostile mobs, or bosses
        if (!(self instanceof PassiveEntity)) return;
        if (self instanceof PlayerEntity) return;

        if (serverWorld.getPlayers().isEmpty()) return;

        boolean anyPlayerClose = serverWorld.getPlayers().stream().anyMatch(p ->
                self.squaredDistanceTo(p) <= PASSIVE_DIST_SQ);

        if (!anyPlayerClose) {
            hydrogen_tickSkip++;
            if (hydrogen_tickSkip < PASSIVE_INTERVAL) { ci.cancel(); return; }
            hydrogen_tickSkip = 0;
        }
    }
}