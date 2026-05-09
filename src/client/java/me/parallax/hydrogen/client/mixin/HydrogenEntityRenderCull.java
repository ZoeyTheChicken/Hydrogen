package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class HydrogenEntityRenderCull {

    @Unique private static final double PASSIVE_CULL_SQ = 48.0 * 48.0;
    @Unique private static final double HOSTILE_CULL_SQ = 64.0 * 64.0;
    @Unique private static final double HOSTILE_SAFE_SQ = 32.0 * 32.0;

    @Unique private boolean hydrogen_lastIsPlayer  = false;
    @Unique private boolean hydrogen_lastIsBoss    = false;
    @Unique private boolean hydrogen_lastIsHostile = false;

    @Inject(method = "updateRenderState", at = @At("HEAD"))
    private void hydrogen_captureEntityClass(Entity entity, EntityRenderState state,
                                             float tickProgress, CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        hydrogen_lastIsPlayer  = entity instanceof PlayerEntity;
        hydrogen_lastIsBoss    = entity instanceof EnderDragonEntity
                || entity instanceof WitherEntity;
        hydrogen_lastIsHostile = entity instanceof HostileEntity;
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void hydrogen_cullByDistance(EntityRenderState state, MatrixStack matrices,
                                         OrderedRenderCommandQueue queue,
                                         CameraRenderState cameraState,
                                         CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        if (hydrogen_lastIsPlayer || hydrogen_lastIsBoss) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;

        double dx = state.x - mc.player.getX();
        double dy = state.y - mc.player.getY();
        double dz = state.z - mc.player.getZ();
        double distSq = dx * dx + dy * dy + dz * dz;

        if (hydrogen_lastIsHostile) {
            if (distSq <= HOSTILE_SAFE_SQ) return;
            if (distSq > HOSTILE_CULL_SQ) ci.cancel();
            return;
        }

        if (distSq > PASSIVE_CULL_SQ) ci.cancel();
    }
}