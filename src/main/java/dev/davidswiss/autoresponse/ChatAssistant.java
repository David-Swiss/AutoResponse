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
    private static final long DUEL_PLAYER_COOLDOWN_MS = 8_000L;
    private static final long GLOBAL_COOLDOWN_MS = 5_000L;
    private static final long DUPLICATE_WINDOW_MS = 45_000L;
    private static final long CONVERSATION_WINDOW_MS = 90_000L;
    private static final int MAX_HISTORY_ITEMS = 10;
    private static final int MAX_TRACKED_PLAYERS = 200;

    private final PlayerMemoryStore memory;
    private final LocalAiClient ai;
    private final Map<String, Long> playerCooldowns = new ConcurrentHashMap<>();
    private final Map<String, Long> recentMessages = new ConcurrentHashMap<>();
    private final Map<String, Deque<String>> conversations = new ConcurrentHashMap<>();
    private final Map<String, Long> activeConversationsUntil = new ConcurrentHashMap<>();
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

        PollManager feedback = AutoresponseClient.pollManager();
        if (feedback != null && feedback.recordVote(sender, clean)) return;

        AutoresponseConfig config = AutoresponseClient.config();
        if (config == null || !config.aiEnabled() || !AutoresponseClient.assistantRunning()) return;

        boolean duelActive = AutoresponseClient.duelManager() != null
                && AutoresponseClient.duelManager().isActive();
        String lower = clean.toLowerCase(Locale.ROOT);
        String ownName = client.player.getName().getString().toLowerCase(Locale.ROOT);
        String normalizedSender = sender.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        boolean mentioned = containsMention(lower, ownName) || containsMention(lower, "autoresponse");
        boolean conversationActive = activeConversationsUntil.getOrDefault(normalizedSender, 0L) > now;

        // Outside an active duel, respect the GUI switch: mention-only by default,
        // or all public messages when the user explicitly enables that option.
        boolean shouldRespond = duelActive || config.respondToEveryMessage() || mentioned || conversationActive;
        if (!shouldRespond) return;

        if (mentioned || conversationActive) {
            activeConversationsUntil.put(normalizedSender, now + CONVERSATION_WINDOW_MS);
        }

        String profile = memory.observe(sender, clean);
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
        Deque<String> history = conversations.computeIfAbsent(normalizedSender, ignored -> new ArrayDeque<>());
        String context;
        synchronized (history) {
            context = String.join("\n", history);
            history.addLast("Player: " + clean);
            while (history.size() > MAX_HISTORY_ITEMS) history.removeFirst();
        }
        trimPlayerState();

        AutoresponseClient.ensureOllamaReady().thenCompose(ignored ->
                ai.generate(config.aiEndpoint(), config.aiModel(), sender,
                        duelActive ? profile + ", context=active friendly chat duel" : profile,
                        clean, context))
                .thenAccept(reply -> {
                    if (reply == null || reply.isBlank()
                            || AutoresponseClient.sessionEpoch() != responseSession
                            || Minecraft.getInstance().getConnection() == null
                            || !AutoresponseClient.assistantRunning()) return;
                    synchronized (history) {
                        history.addLast("AI: " + reply);
                        while (history.size() > MAX_HISTORY_ITEMS) history.removeFirst();
                    }
                    activeConversationsUntil.put(normalizedSender, System.currentTimeMillis() + CONVERSATION_WINDOW_MS);
                    AutoresponseClient.queueChatMessage(reply);
                    if (feedback != null && feedback.onAiReply()) {
                        AutoresponseClient.queueChatMessage(feedback.pollMessage());
                    }
                })
                .exceptionally(error -> {
                    AutoresponseClient.LOGGER.warning("KI-Antwort fehlgeschlagen: " + error.getMessage());
                    return null;
                });
    }

    private void trimPlayerState() {
        if (conversations.size() <= MAX_TRACKED_PLAYERS) return;
        String oldest = conversations.keySet().stream()
                .filter(key -> !activeConversationsUntil.containsKey(key))
                .findFirst().orElse(null);
        if (oldest != null) {
            conversations.remove(oldest);
            playerCooldowns.remove(oldest);
            activeConversationsUntil.remove(oldest);
        }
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
