package me.parallax.hydrogen.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Intrinsic;
import net.minecraft.client.particle.Particle;

@Mixin(Particle.class)
public abstract class HydrogenParticleMixin {

    @org.spongepowered.asm.mixin.Shadow
    protected double x;
    @org.spongepowered.asm.mixin.Shadow
    protected double y;
    @org.spongepowered.asm.mixin.Shadow
    protected double z;

    @Intrinsic
    public double hydrogen_getX() { return x; }

    @Intrinsic
    public double hydrogen_getY() { return y; }

    @Intrinsic
    public double hydrogen_getZ() { return z; }
}