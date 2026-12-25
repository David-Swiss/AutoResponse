package dev.davidswiss.autoresponse;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class AutoresponseClient implements ClientModInitializer {
    public static final String MOD_ID = "autoresponse";
    public static final Logger LOGGER = Logger.getLogger(MOD_ID);
    private static AutoresponseConfig config;
    private static ChatDelayQueue chatDelayQueue;

    @Override
    public void onInitializeClient() {
        Path configPath = FabricLoader.getInstance().getConfigDir().resolve("autoresponse.properties");
        try {
            config = AutoresponseConfig.load(configPath);
            chatDelayQueue = new ChatDelayQueue(config.minimumDelayMillis(), config.maximumDelayMillis());
            LOGGER.info("Autoresponse initialized. Chat delay: " + config.minimumDelayMillis() + "-" + config.maximumDelayMillis() + " ms.");
        } catch (IOException exception) {
            LOGGER.log(Level.SEVERE, "Could not load Autoresponse configuration.", exception);
            throw new IllegalStateException("Autoresponse configuration could not be loaded", exception);
        }
    }

    public static AutoresponseConfig config() {
        if (config == null) throw new IllegalStateException("Autoresponse has not been initialized");
        return config;
    }

    public static ChatDelayQueue chatDelayQueue() {
        if (chatDelayQueue == null) throw new IllegalStateException("Autoresponse has not been initialized");
        return chatDelayQueue;
    }
}
