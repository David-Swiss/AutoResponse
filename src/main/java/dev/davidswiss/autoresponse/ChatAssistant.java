package dev.davidswiss.autoresponse;

import net.minecraft.client.Minecraft;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ChatAssistant {
    private final PlayerMemoryStore memory;
    private final LocalAiClient ai;
    private final Map<String, Long> playerCooldowns = new ConcurrentHashMap<>();
    private volatile long globalCooldownUntil;

    public ChatAssistant(PlayerMemoryStore memory, LocalAiClient ai) {
        this.memory = memory;
        this.ai = ai;
    }

    public void onPlayerMessage(String sender, String message) {
        if (sender == null || message == null || message.isBlank()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || sender.equalsIgnoreCase(client.player.getName().getString())) return;

        String profile = memory.observe(sender, message);
        AutoresponseConfig config = AutoresponseClient.config();
        if (!config.aiEnabled()) return;

        String lower = message.toLowerCase(java.util.Locale.ROOT);
        String ownName = client.player.getName().getString().toLowerCase(java.util.Locale.ROOT);
        boolean mentioned = lower.contains(ownName) || lower.contains("autoresponse");
        if (!config.respondToEveryMessage() && !mentioned) return;

        long now = System.currentTimeMillis();
        if (now < globalCooldownUntil || now - playerCooldowns.getOrDefault(sender, 0L) < 20_000L) return;
        globalCooldownUntil = now + 6_000L;
        playerCooldowns.put(sender, now);

        ai.generate(config.aiEndpoint(), config.aiModel(), sender, profile, message)
                .thenAccept(reply -> {
                    if (reply != null && !reply.isBlank()) AutoresponseClient.queueChatMessage(reply);
                })
                .exceptionally(error -> {
                    AutoresponseClient.LOGGER.warning("KI-Antwort fehlgeschlagen: " + error.getMessage());
                    return null;
                });
    }
}
