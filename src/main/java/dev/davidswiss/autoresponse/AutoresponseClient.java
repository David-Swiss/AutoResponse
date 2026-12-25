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
    private static Path configPath;

    @Override
    public void onInitializeClient() {
        configPath = FabricLoader.getInstance().getConfigDir().resolve("autoresponse.properties");
        try {
            config = AutoresponseConfig.load(configPath);
            chatDelayQueue = new ChatDelayQueue(
                    config.enabled() ? config.minimumDelayMillis() : 0L,
                    config.enabled() ? config.maximumDelayMillis() : 0L
            );
            AutoresponseKeybinds.register();
            ClientTickEvents.END_CLIENT_TICK.register(AutoresponseClient::tick);
            LOGGER.info("Autoresponse initialized. Open settings with the configured key (default O).");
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

    /** Queues a generated chat line; it is sent only while connected to a server. */
    public static boolean queueChatMessage(String message) {
        if (chatDelayQueue == null || !config.enabled()) return false;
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

    public static void updateConfig(AutoresponseConfig updated) {
        config = updated;
        chatDelayQueue.setDelayRange(
                updated.enabled() ? updated.minimumDelayMillis() : 0L,
                updated.enabled() ? updated.maximumDelayMillis() : 0L
        );
        try {
            updated.save(configPath);
        } catch (IOException exception) {
            LOGGER.log(Level.SEVERE, "Einstellungen konnten nicht gespeichert werden.", exception);
        }
    }
}
