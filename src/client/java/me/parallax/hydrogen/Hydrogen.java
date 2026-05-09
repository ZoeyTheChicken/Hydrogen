package me.parallax.hydrogen;

import me.parallax.hydrogen.client.BenchmarkCommand;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Path;

public class Hydrogen implements ModInitializer {


    @Override
    public void onInitialize() {
        BenchmarkCommand.register();
        System.out.println("[Hydrogen] BenchmarkCommand registered.");
        System.out.println("[Hydrogen Core] Initialized successfully!");
    }
}