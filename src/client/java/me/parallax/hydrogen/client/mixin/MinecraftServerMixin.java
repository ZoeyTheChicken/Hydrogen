package me.parallax.hydrogen.client.mixin;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import me.parallax.hydrogen.client.TickTimeCollector;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.function.BooleanSupplier;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {

    private long hydrogen$tickStart;

    @Inject(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("HEAD"))
    private void hydrogen$onTickStart(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
        hydrogen$tickStart = System.nanoTime();
    }

    @Inject(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("RETURN"))
    private void hydrogen$onTickEnd(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
        long duration = System.nanoTime() - hydrogen$tickStart;
        TickTimeCollector.getInstance().record(duration);
    }
}