package dev.davidswiss.autoresponse;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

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
            ClientTickEvents.END_CLIENT_TICK.register(AutoresponseClient::tick);
            LOGGER.info("Autoresponse initialized. Chat delay: " + config.minimumDelayMillis() + "-" + config.maximumDelayMillis() + " ms.");
        } catch (IOException exception) {
            LOGGER.log(Level.SEVERE, "Could not load Autoresponse configuration.", exception);
            throw new IllegalStateException("Autoresponse configuration could not be loaded", exception);
        }
    }

    private static void tick(Minecraft client) {
        if (client.getConnection() == null) return;
        chatDelayQueue.tick(System.currentTimeMillis(), message -> {
            if (client.getConnection() != null) client.getConnection().sendChat(message);
        });
    }

    /** Queue an AI-generated chat line; it will be sent on a later client tick. */
    public static boolean queueChatMessage(String message) {
        if (chatDelayQueue == null) return false;
        return chatDelayQueue.enqueue(message, System.currentTimeMillis());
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
