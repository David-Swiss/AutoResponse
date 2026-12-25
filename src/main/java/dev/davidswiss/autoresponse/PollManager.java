package dev.davidswiss.autoresponse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Tracks conversational quality feedback locally; prompts are rate-limited per player. */
public final class PollManager {
    private static final int PROMPT_EVERY_REPLIES = 8;
    private static final long FEEDBACK_COOLDOWN_MS = 300_000L;
    private static final int MAX_PLAYERS = 500;

    private final Map<String, Integer> replyCounts = new ConcurrentHashMap<>();
    private final Map<String, Long> lastPromptAt = new ConcurrentHashMap<>();
    private final Map<String, Long> waitingForFeedback = new ConcurrentHashMap<>();
    private final AtomicInteger helpful = new AtomicInteger();
    private final AtomicInteger notHelpful = new AtomicInteger();
    private final AtomicInteger suggestions = new AtomicInteger();
    private final AtomicInteger prompts = new AtomicInteger();
    private final Path statisticsFile;

    public PollManager() {
        this(null);
    }

    public PollManager(Path statisticsFile) {
        this.statisticsFile = statisticsFile;
        loadStatistics();
    }

    private void loadStatistics() {
        if (statisticsFile == null || !Files.isRegularFile(statisticsFile)) return;
        Properties values = new Properties();
        try (var reader = Files.newBufferedReader(statisticsFile)) {
            values.load(reader);
            helpful.set(parseCount(values.getProperty("helpful")));
            notHelpful.set(parseCount(values.getProperty("notHelpful")));
            suggestions.set(parseCount(values.getProperty("suggestions")));
            prompts.set(parseCount(values.getProperty("prompts")));
        } catch (IOException | RuntimeException error) {
            AutoresponseClient.LOGGER.warning("Feedback-Statistiken konnten nicht geladen werden: " + error.getMessage());
        }
    }

    private static int parseCount(String value) {
        try { return Math.max(0, Integer.parseInt(value)); }
        catch (RuntimeException ignored) { return 0; }
    }

    private synchronized void saveStatistics() {
        if (statisticsFile == null) return;
        Properties values = new Properties();
        values.setProperty("helpful", Integer.toString(helpful.get()));
        values.setProperty("notHelpful", Integer.toString(notHelpful.get()));
        values.setProperty("suggestions", Integer.toString(suggestions.get()));
        values.setProperty("prompts", Integer.toString(prompts.get()));
        try {
            Path parent = statisticsFile.getParent();
            if (parent != null) Files.createDirectories(parent);
            try (var writer = Files.newBufferedWriter(statisticsFile)) {
                values.store(writer, "Autoresponse aggregate AI feedback statistics");
            }
        } catch (IOException error) {
            AutoresponseClient.LOGGER.warning("Feedback-Statistiken konnten nicht gespeichert werden: " + error.getMessage());
        }
    }

    public boolean shouldAskFeedback(String player) {
        if (player == null || waitingForFeedback.size() >= MAX_PLAYERS) return false;
        String key = player.toLowerCase(Locale.ROOT);
        int count = replyCounts.merge(key, 1, Integer::sum);
        long now = System.currentTimeMillis();
        long last = lastPromptAt.getOrDefault(key, 0L);
        if (waitingForFeedback.containsKey(key)
                || count % PROMPT_EVERY_REPLIES != 0 || now - last < FEEDBACK_COOLDOWN_MS) return false;
        waitingForFeedback.put(key, now);
        lastPromptAt.put(key, now);
        prompts.incrementAndGet();
        return true;
    }

    public String feedbackPrompt(String player) {
        return "Quick AI feedback: was that helpful? Reply 'helpful', 'not helpful', or use 'improve: ...' to suggest a change.";
    }

    /** Returns true when the message was consumed as feedback rather than conversation input. */
    public boolean recordFeedback(String player, String message) {
        if (player == null || message == null) return false;
        String key = player.toLowerCase(Locale.ROOT);
        Long askedAt = waitingForFeedback.get(key);
        if (askedAt == null) return false;
        if (System.currentTimeMillis() - askedAt > 120_000L) {
            waitingForFeedback.remove(key);
            return false;
        }
        String value = message.strip().toLowerCase(Locale.ROOT);
        if (value.equals("helpful") || value.equals("yes") || value.equals("👍")) {
            helpful.incrementAndGet();
            saveStatistics();
        } else if (value.equals("not helpful") || value.equals("no") || value.equals("👎")) {
            notHelpful.incrementAndGet();
            saveStatistics();
        } else if (value.startsWith("improve:") && value.length() >= 11 && value.length() <= 240
                && !value.contains("http")) {
            suggestions.incrementAndGet();
            saveStatistics();
        } else {
            return false;
        }
        waitingForFeedback.remove(key);
        return true;
    }

    public String statistics() {
        int positive = helpful.get();
        int negative = notHelpful.get();
        int total = positive + negative;
        int percent = total == 0 ? 0 : Math.round(positive * 100f / total);
        return "Feedback " + total + " · hilfreich " + positive + " · nicht hilfreich " + negative
                + " · Verbesserungsvorschläge " + suggestions.get() + " · positiv " + percent + "%";
    }

    public int promptCount() { return prompts.get(); }
    public int helpfulCount() { return helpful.get(); }
    public int notHelpfulCount() { return notHelpful.get(); }
    public int suggestionCount() { return suggestions.get(); }
}
