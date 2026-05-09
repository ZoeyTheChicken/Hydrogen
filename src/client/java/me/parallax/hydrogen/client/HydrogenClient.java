package me.parallax.hydrogen.client;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HydrogenClient implements ClientModInitializer {

    public static final String MOD_ID = "hydrogen";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        LOGGER.info("[Hydrogen] Client initializing...");
        LOGGER.info("[Hydrogen] Client ready.");
    }
}