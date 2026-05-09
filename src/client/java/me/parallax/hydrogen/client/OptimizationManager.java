package me.parallax.hydrogen.client;

import me.parallax.hydrogen.Hydrogen;

public final class OptimizationManager {

    private static volatile boolean enabled = true;

    private OptimizationManager() {}

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        HydrogenClient.LOGGER.info("[Hydrogen] Optimizations {}", value ? "ENABLED" : "DISABLED");
    }
}