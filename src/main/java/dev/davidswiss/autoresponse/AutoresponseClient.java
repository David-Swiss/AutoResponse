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
    private static DuelManager duelManager;
    private static PollManager pollManager;
    private static volatile long connectionEpoch;
    private static volatile boolean assistantRunning;\n    private static volatile boolean assistantStarting;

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
            duelManager = new DuelManager();
            pollManager = new PollManager(FabricLoader.getInstance().getConfigDir().resolve("autoresponse-feedback.properties"));
            AutoresponseKeybinds.register();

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
                pollManager.stopSession();
                reconnectManager.onDisconnect(client);
                duelManager.onDisconnect();
            });
            ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
                connectionEpoch++;
                duelManager.onJoin();
            });
            ClientTickEvents.END_CLIENT_TICK.register(AutoresponseClient::tick);
            LOGGER.info("AutoResponse bereit. Einstellungen mit O öffnen.");
            if (config.aiEnabled()) ollamaManager.ensureReady(config.aiEndpoint(), config.aiModel());
        } catch (IOException exception) {
            LOGGER.log(Level.SEVERE, "AutoResponse-Einstellungen konnten nicht geladen werden.", exception);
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

    public static boolean assistantRunning() { return assistantRunning; }

    public static boolean startAssistant() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.getConnection() == null || assistantRunning || assistantStarting || config == null) return false;
        if (!config.aiEnabled()) {
            updateConfig(new AutoresponseConfig(config.delayEnabled(), config.minimumDelayMillis(),
                    config.maximumDelayMillis(), true, config.respondToEveryMessage(),
                    config.reconnectEnabled(), config.aiEndpoint(), config.aiModel()));
        }
        assistantStarting = true;
        ensureOllamaReady().whenComplete((ignored, error) -> client.execute(() -> {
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

    public static boolean assistantStarting() { return assistantStarting; }

