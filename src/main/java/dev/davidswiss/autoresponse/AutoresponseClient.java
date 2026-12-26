package dev.davidswiss.autoresponse;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;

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
    private static PlayerMemoryStore memoryStore;
    private static LocalAiClient aiClient;
    private static ChatAssistant chatAssistant;
    private static ReconnectManager reconnectManager;
    private static OllamaManager ollamaManager;
    private static PollManager pollManager;
    private static DuelManager duelManager;
    private static volatile long connectionEpoch;
    private static volatile boolean assistantRunning;
    private static volatile boolean assistantStarting;

    @Override
    public void onInitializeClient() {
        configPath = FabricLoader.getInstance().getConfigDir().resolve("autoresponse.properties");
        try {
            config = AutoresponseConfig.load(configPath);
            chatDelayQueue = new ChatDelayQueue(config.delayEnabled() ? config.minimumDelayMillis() : 0L,
                    config.delayEnabled() ? config.maximumDelayMillis() : 0L);
            memoryStore = new PlayerMemoryStore(FabricLoader.getInstance().getConfigDir().resolve("autoresponse-players.properties"));
            memoryStore.load();
            aiClient = new LocalAiClient();
            chatAssistant = new ChatAssistant(memoryStore, aiClient);
            reconnectManager = new ReconnectManager();
            ollamaManager = new OllamaManager();
            pollManager = new PollManager(FabricLoader.getInstance().getConfigDir().resolve("autoresponse-feedback.properties"));
            duelManager = new DuelManager();
            AutoresponseKeybinds.register();
            AutoUpdater.checkForUpdates();

            ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, chatType, timestamp) -> {
                if (sender != null && sender.name() != null) {
                    chatAssistant.onPlayerMessage(sender.name(), message.getString());
                } else {
                    duelManager.onServerMessage(message.getString());
                }
            });
            ClientReceiveMessageEvents.GAME.register((message, overlay) ->
                    duelManager.onServerMessage(message.getString()));

            ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
                connectionEpoch++;
                chatDelayQueue.clear();
                assistantRunning = false;
                assistantStarting = false;
                pollManager.stopSession();
                duelManager.onDisconnect();
                reconnectManager.onDisconnect(client);
            });
            ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
                connectionEpoch++;
                duelManager.onJoin();
            });
            ClientTickEvents.END_CLIENT_TICK.register(AutoresponseClient::tick);
            LOGGER.info("Autoresponse ready. Press O for settings.");
            if (config.aiEnabled()) ollamaManager.ensureReady(config.aiEndpoint(), config.aiModel());
        } catch (IOException exception) {
            LOGGER.log(Level.SEVERE, "Autoresponse configuration could not be loaded.", exception);
            throw new IllegalStateException(exception);
        }
    }

    private static void tick(Minecraft client) {
        if (client.getConnection() != null) {
            chatDelayQueue.tick(System.currentTimeMillis(), message -> {
                if (client.getConnection() != null) {
                    try {
                        client.getConnection().sendChat(message);
                    } catch (RuntimeException exception) {
                        LOGGER.warning("KI-Chatnachricht konnte nicht gesendet werden: " + exception.getMessage());
                    }
                }
            });
        }
        reconnectManager.rememberServer(client);
        reconnectManager.tick(client, config.reconnectEnabled());
        duelManager.tick(client);
    }

    public static boolean queueChatMessage(String message) {
        return chatDelayQueue != null && chatDelayQueue.enqueue(message, System.currentTimeMillis());
    }

    public static String updaterStatus() { return AutoUpdater.status(); }
    public static void checkForUpdates() { AutoUpdater.checkForUpdates(); }

    public static boolean assistantRunning() { return assistantRunning; }
    public static boolean assistantStarting() { return assistantStarting; }

    public static boolean startAssistant() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.getConnection() == null || assistantRunning || assistantStarting || config == null) return false;
        if (!config.aiEnabled()) {
            updateConfig(new AutoresponseConfig(config.delayEnabled(), config.minimumDelayMillis(),
                    config.maximumDelayMillis(), true, config.respondToEveryMessage(),
                    config.reconnectEnabled(), config.aiEndpoint(), config.aiModel()));
        }
        assistantStarting = true;
        long startEpoch = connectionEpoch;
        ensureOllamaReady().whenComplete((ignored, error) -> client.execute(() -> {
            if (!assistantStarting || connectionEpoch != startEpoch) return;
            assistantStarting = false;
            if (error != null) {
                assistantRunning = false;
                LOGGER.warning("KI-Start fehlgeschlagen: " + error.getMessage());
                return;
            }
            if (client.player == null || client.getConnection() == null) return;
            assistantRunning = true;
            pollManager.startSession();
            queueChatMessage("Hello! How are you?");
            LOGGER.info("KI-Chatassistent gestartet.");
        }));
        return true;
    }

    public static void stopAssistant() {
        assistantStarting = false;
        assistantRunning = false;
        if (pollManager != null) pollManager.stopSession();
        if (chatDelayQueue != null) chatDelayQueue.clear();
    }

    public static long sessionEpoch() { return connectionEpoch; }
    public static AutoresponseConfig config() { return config; }
    public static ChatDelayQueue chatDelayQueue() { return chatDelayQueue; }
    public static int playerProfileCount() { return memoryStore == null ? 0 : memoryStore.playerCount(); }
    public static int pendingChatCount() { return chatDelayQueue == null ? 0 : chatDelayQueue.pendingCount(); }
    public static void clearPlayerProfiles() { if (memoryStore != null) memoryStore.clear(); }
    public static String ollamaStatus() { return ollamaManager == null ? "Ollama nicht initialisiert" : ollamaManager.status(); }\n    public static String chatAssistantStatus() { return chatAssistant == null ? "Chat-KI nicht initialisiert" : chatAssistant.status(); }
    public static PollManager pollManager() { return pollManager; }
    public static DuelManager duelManager() { return duelManager; }
    public static void openChatDraft(String message) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && client.getConnection() != null) {
            client.gui.setScreen(new ChatScreen(message, false));
        }
    }

    public static java.util.concurrent.CompletableFuture<Void> ensureOllamaReady() {
        if (ollamaManager == null || config == null) return java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException("Ollama nicht initialisiert"));
        return ollamaManager.ensureReady(config.aiEndpoint(), config.aiModel());
    }

    public static java.util.concurrent.CompletableFuture<String> testAiConnection() {
        if (aiClient == null || config == null || ollamaManager == null) return java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException("KI nicht initialisiert"));
        return ollamaManager.ensureReady(config.aiEndpoint(), config.aiModel())
                .thenCompose(ignored -> aiClient.generate(config.aiEndpoint(), config.aiModel(), "Test", "neutral", "Reply with the single word OK."));
    }

    public static void updateConfig(AutoresponseConfig updated) {
        config = updated;
        if (updated.aiEnabled() && ollamaManager != null) ollamaManager.ensureReady(updated.aiEndpoint(), updated.aiModel());
        chatDelayQueue.setDelayRange(updated.delayEnabled() ? updated.minimumDelayMillis() : 0L,
                updated.delayEnabled() ? updated.maximumDelayMillis() : 0L);
        try { updated.save(configPath); }
        catch (IOException exception) { LOGGER.log(Level.SEVERE, "Settings could not be saved.", exception); }
    }
}
