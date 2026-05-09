package me.parallax.hydrogen.client;

import me.parallax.hydrogen.client.HydrogenParticleAccessor;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class HydrogenParticleManager {

    private final List<Particle> particles = new ArrayList<>();
    private double cullDistance = 64.0; // configurable
    private int maxParticles = 500;     // configurable cap

    public HydrogenParticleManager(double cullDistance, int maxParticles) {
        this.cullDistance = cullDistance;
        this.maxParticles = maxParticles;
    }

    public void addParticle(Particle p) {
        if (particles.size() < maxParticles) {
            particles.add(p);
        }
    }

    public void tick(ClientWorld world, PlayerEntity player) {
        if (player == null) return;
        Vec3d playerPos = new Vec3d(player.getX(), player.getY(), player.getZ());

        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            HydrogenParticleAccessor mp = (HydrogenParticleAccessor) p;

            double dx = mp.hydrogen_getX() - playerPos.x;
            double dy = mp.hydrogen_getY() - playerPos.y;
            double dz = mp.hydrogen_getZ() - playerPos.z;
            double sqDist = dx*dx + dy*dy + dz*dz;

            // Cull far-away particles
            if (sqDist > cullDistance * cullDistance) {
                it.remove();
            } else {
                p.tick();
            }
        }
    }

    public void clear() {
        particles.clear();
    }
}