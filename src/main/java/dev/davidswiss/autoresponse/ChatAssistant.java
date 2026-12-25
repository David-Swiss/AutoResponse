package dev.davidswiss.autoresponse;

import net.minecraft.client.Minecraft;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Duel-aware, rate-limited chat assistant with compact per-player memory. */
public final class ChatAssistant {
    private static final long PLAYER_COOLDOWN_MS = 8_000L;
    private static final long DUEL_PLAYER_COOLDOWN_MS = 4_000L;
    private static final long GLOBAL_COOLDOWN_MS = 3_000L;
    private static final long DUPLICATE_WINDOW_MS = 30_000L;

    private final PlayerMemoryStore memory;
    private final LocalAiClient ai;
    private final Map<String, Long> playerCooldowns = new ConcurrentHashMap<>();
    private final Map<String, Long> recentMessages = new ConcurrentHashMap<>();
    private volatile long globalCooldownUntil;

    public ChatAssistant(PlayerMemoryStore memory, LocalAiClient ai) {
        this.memory = memory;
        this.ai = ai;
    }

    public void onPlayerMessage(String sender, String message) {
        if (sender == null || message == null) return;
        String clean = message.strip();
        if (clean.isEmpty() || clean.length() > 500 || clean.startsWith("/")) return;

        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.getConnection() == null
                || sender.equalsIgnoreCase(client.player.getName().getString())) return;

        AutoresponseConfig config = AutoresponseClient.config();
        if (config == null || !config.aiEnabled()) return;

        boolean duelActive = AutoresponseClient.duelManager() != null
                && AutoresponseClient.duelManager().isActive();
        String lower = clean.toLowerCase(Locale.ROOT);
        String ownName = client.player.getName().getString().toLowerCase(Locale.ROOT);
        boolean mentioned = containsMention(lower, ownName) || containsMention(lower, "autoresponse");
        if (!duelActive && !config.respondToEveryMessage() && !mentioned) return;

        String profile = memory.observe(sender, clean);
        long now = System.currentTimeMillis();
        String normalizedSender = sender.toLowerCase(Locale.ROOT);
        String duplicateKey = normalizedSender + ":" + lower;
        Long previous = recentMessages.put(duplicateKey, now);
        if (previous != null && now - previous < DUPLICATE_WINDOW_MS) return;
        recentMessages.entrySet().removeIf(entry -> now - entry.getValue() > DUPLICATE_WINDOW_MS);

        long playerCooldown = duelActive ? DUEL_PLAYER_COOLDOWN_MS : PLAYER_COOLDOWN_MS;
        if (now < globalCooldownUntil
                || now - playerCooldowns.getOrDefault(normalizedSender, 0L) < playerCooldown) return;

        globalCooldownUntil = now + GLOBAL_COOLDOWN_MS;
        playerCooldowns.put(normalizedSender, now);
        long responseSession = AutoresponseClient.sessionEpoch();

        AutoresponseClient.ensureOllamaReady().thenCompose(ignored ->
                ai.generate(config.aiEndpoint(), config.aiModel(), sender,
                        duelActive ? profile + ", context=active sword chat duel; keep it playful and sportsmanlike" : profile,
                        clean))
                .thenAccept(reply -> {
                    if (reply != null && !reply.isBlank()
                            && AutoresponseClient.sessionEpoch() == responseSession
                            && Minecraft.getInstance().getConnection() != null) {
                        AutoresponseClient.queueChatMessage(reply);
                    }
                })
                .exceptionally(error -> {
                    AutoresponseClient.LOGGER.warning("KI-Antwort fehlgeschlagen: " + error.getMessage());
                    return null;
                });
    }

    private static boolean containsMention(String text, String term) {
        if (term == null || term.isBlank()) return false;
        int from = 0;
        while ((from = text.indexOf(term, from)) >= 0) {
            int end = from + term.length();
            boolean left = from == 0 || !Character.isLetterOrDigit(text.charAt(from - 1)) && text.charAt(from - 1) != '_';
            boolean right = end == text.length() || !Character.isLetterOrDigit(text.charAt(end)) && text.charAt(end) != '_';
            if (left && right) return true;
            from = end;
        }
        return false;
    }
}
