package me.parallax.hydrogen.client.mixin;

import me.parallax.hydrogen.client.OptimizationManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class HydrogenCollisionOptimizer {

    @Unique
    private static final double SIMPLIFIED_COLLISION_DISTANCE = 48.0;

    @Inject(method = "getBoundingBox", at = @At("HEAD"), cancellable = true)
    private void hydrogen_simplifyDistantCollision(CallbackInfoReturnable<Box> cir) {
        if (!OptimizationManager.isEnabled()) return;

        Entity self = (Entity) (Object) this;

        if (!(self instanceof MobEntity)) return;

        net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc.player == null) return;

        double dist = self.distanceTo(mc.player);

        if (dist > SIMPLIFIED_COLLISION_DISTANCE) {
            cir.setReturnValue(new Box(
                    self.getX() - 0.1, self.getY(), self.getZ() - 0.1,
                    self.getX() + 0.1, self.getY() + 1.0, self.getZ() + 0.1
            ));
        }
    }
}