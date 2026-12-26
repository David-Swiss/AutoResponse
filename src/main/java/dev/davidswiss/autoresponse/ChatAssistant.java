package dev.davidswiss.autoresponse;

import net.minecraft.client.Minecraft;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Conversational local AI assistant with bounded per-player context and feedback prompts. */
public final class ChatAssistant {
    private static final long PLAYER_COOLDOWN_MS = 12_000L;
    private static final long GLOBAL_COOLDOWN_MS = 5_000L;
    private static final long DUPLICATE_WINDOW_MS = 45_000L;
    private static final int MAX_HISTORY_ITEMS = 10;

    private final PlayerMemoryStore memory;
    private final LocalAiClient ai;
    private final Map<String, Long> playerCooldowns = new ConcurrentHashMap<>();
    private final Map<String, Long> recentMessages = new ConcurrentHashMap<>();
    private final Map<String, Deque<String>> conversations = new ConcurrentHashMap<>();
    private final Map<String, Long> activeConversationsUntil = new ConcurrentHashMap<>();
    private volatile long globalCooldownUntil;
    private volatile String status = "Waiting for chat messages";

    public String status() { return status; }\n    private volatile String status = "Waiting for chat messages";\n\n    public String status() { return status; }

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

        PollManager feedback = AutoresponseClient.pollManager();
        if (feedback != null && feedback.recordVote(sender, clean)) return;

        AutoresponseConfig config = AutoresponseClient.config();
        if (config == null || !config.aiEnabled() || !AutoresponseClient.assistantRunning()) return;

        String lower = clean.toLowerCase(Locale.ROOT);
        String ownName = client.player.getName().getString().toLowerCase(Locale.ROOT);
        String normalizedSender = sender.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        boolean mentioned = containsMention(lower, ownName) || containsMention(lower, "autoresponse");
        boolean conversationActive = activeConversationsUntil.getOrDefault(normalizedSender, 0L) > now;
        boolean shouldRespond = config.respondToEveryMessage() || mentioned || conversationActive;
        if (!shouldRespond) return;
        if (mentioned || conversationActive) {
            activeConversationsUntil.put(normalizedSender, now + 90_000L);
        }

        String profile = memory.observe(sender, clean);
        String duplicateKey = normalizedSender + ":" + lower;
        Long previous = recentMessages.put(duplicateKey, now);
        if (previous != null && now - previous < DUPLICATE_WINDOW_MS) return;
        recentMessages.entrySet().removeIf(entry -> now - entry.getValue() > DUPLICATE_WINDOW_MS);

        if (now < globalCooldownUntil
                || now - playerCooldowns.getOrDefault(normalizedSender, 0L) < PLAYER_COOLDOWN_MS) return;

        status = "Generating reply for " + sender;\n        status = "Generating reply for " + sender;
        globalCooldownUntil = now + GLOBAL_COOLDOWN_MS;
        playerCooldowns.put(normalizedSender, now);
        long responseSession = AutoresponseClient.sessionEpoch();
        Deque<String> history = conversations.computeIfAbsent(normalizedSender, ignored -> new ArrayDeque<>());
        String context;
        synchronized (history) {
            context = String.join("\n", history);
            history.addLast("Player: " + clean);
            while (history.size() > MAX_HISTORY_ITEMS) history.removeFirst();
        }

        AutoresponseClient.ensureOllamaReady().thenCompose(ignored ->
                ai.generate(config.aiEndpoint(), config.aiModel(), sender, profile, clean, context))
                .thenAccept(reply -> {
                    if (reply == null || reply.isBlank()
                            || AutoresponseClient.sessionEpoch() != responseSession
                            || Minecraft.getInstance().getConnection() == null) return;
                    synchronized (history) {
                        history.addLast("AI: " + reply);
                        while (history.size() > MAX_HISTORY_ITEMS) history.removeFirst();
                    }
                    if (!AutoresponseClient.assistantRunning()) return;
                    boolean queued = AutoresponseClient.queueChatMessage(reply);
                    status = queued ? "Reply queued for " + sender : "Reply blocked: outgoing queue is full";
                    if (queued && feedback != null && feedback.onAiReply()) {
                        AutoresponseClient.queueChatMessage(feedback.pollMessage());
                    }
                })
                .exceptionally(error -> {
                    status = "AI error: " + rootMessage(error);
                    AutoresponseClient.LOGGER.warning("KI-Antwort fehlgeschlagen: " + status);
                    return null;
                });
    }

    private static String rootMessage(Throwable error) {\n        Throwable cause = error;\n        while (cause.getCause() != null) cause = cause.getCause();\n        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();\n    }\n\n    private static String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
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
