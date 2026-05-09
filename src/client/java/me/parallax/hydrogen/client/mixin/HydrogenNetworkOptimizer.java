package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value = ClientCommonNetworkHandler.class, priority = 1100)
public abstract class HydrogenNetworkOptimizer {

    @Unique private static final double POS_EPSILON  = 1.0 / 4096.0;
    @Unique private static final float  LOOK_EPSILON = 0.0005f;

    @Unique private double h_lastX     = Double.MAX_VALUE;
    @Unique private double h_lastY     = Double.MAX_VALUE;
    @Unique private double h_lastZ     = Double.MAX_VALUE;
    @Unique private float  h_lastYaw   = Float.MAX_VALUE;
    @Unique private float  h_lastPitch = Float.MAX_VALUE;

    @Inject(method = "sendPacket", at = @At("HEAD"), cancellable = true)
    private void h_deduplicateMovement(Packet<?> packet, CallbackInfo ci) {
        if (!OptimizationManager.isEnabled()) return;

        if (!(packet instanceof PlayerMoveC2SPacket move)) return;

        if (move instanceof PlayerMoveC2SPacket.OnGroundOnly) return;

        final double newX = move.getX(h_lastX);
        final double newY = move.getY(h_lastY);
        final double newZ = move.getZ(h_lastZ);
        final float  newYaw   = move.getYaw(h_lastYaw);
        final float  newPitch = move.getPitch(h_lastPitch);

        final boolean posUnchanged  = Math.abs(newX - h_lastX) <= POS_EPSILON
                && Math.abs(newY - h_lastY) <= POS_EPSILON
                && Math.abs(newZ - h_lastZ) <= POS_EPSILON;

        final boolean lookUnchanged = Math.abs(newYaw   - h_lastYaw)   <= LOOK_EPSILON
                && Math.abs(newPitch - h_lastPitch) <= LOOK_EPSILON;

        if (posUnchanged && lookUnchanged) {
            ci.cancel();
            return;
        }

        h_lastX     = newX;
        h_lastY     = newY;
        h_lastZ     = newZ;
        h_lastYaw   = newYaw;
        h_lastPitch = newPitch;
    }
}