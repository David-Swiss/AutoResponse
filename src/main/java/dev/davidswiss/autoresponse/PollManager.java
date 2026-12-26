package dev.davidswiss.autoresponse;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Collects public yes/no feedback polls and persists each vote with its local timestamp. */
public final class PollManager {
    private static final int REPLIES_BETWEEN_POLLS = 5;
    private static final long POLL_DURATION_MS = 60_000L;
    private static final long POLL_COOLDOWN_MS = 300_000L;
    private static final int MAX_VOTERS_PER_POLL = 500;
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(ZoneId.systemDefault());

    private final Path statisticsFile;
    private final Path votesFile;
    private final AtomicInteger yesVotes = new AtomicInteger();
    private final AtomicInteger noVotes = new AtomicInteger();
    private final Map<String, Boolean> currentVotes = new ConcurrentHashMap<>();
    private final Deque<String> recentVotes = new ArrayDeque<>();
    private volatile long pollClosesAt;
    private volatile long lastPollAt;
    private volatile long lastVoteAt;
    private int repliesSincePoll;

    public PollManager() { this(null); }

    public PollManager(Path statisticsFile) {
        this.statisticsFile = statisticsFile;
        this.votesFile = statisticsFile == null ? null
                : statisticsFile.resolveSibling("autoresponse-feedback-votes.csv");
        loadStatistics();
        loadRecentVotes();
    }

    private void loadStatistics() {
        if (statisticsFile == null || !Files.isRegularFile(statisticsFile)) return;
        java.util.Properties values = new java.util.Properties();
        try (var reader = Files.newBufferedReader(statisticsFile, StandardCharsets.UTF_8)) {
            values.load(reader);
            yesVotes.set(parseCount(values.getProperty("yes")));
            noVotes.set(parseCount(values.getProperty("no")));
            lastVoteAt = parseLong(values.getProperty("lastVoteAt"));
            lastPollAt = parseLong(values.getProperty("lastPollAt"));
        } catch (IOException | RuntimeException error) {
            AutoresponseClient.LOGGER.warning("Feedback-Statistiken konnten nicht geladen werden: " + error.getMessage());
        }
    }

    private synchronized void loadRecentVotes() {
        if (votesFile == null || !Files.isRegularFile(votesFile)) return;
        try (var reader = Files.newBufferedReader(votesFile, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("timestamp,")) continue;
                String[] fields = line.split(",", 3);
                if (fields.length == 3) addRecentVote(fields[1] + "=" + fields[2]);
            }
        } catch (IOException error) {
            AutoresponseClient.LOGGER.warning("Letzte Feedback-Stimmen konnten nicht geladen werden: " + error.getMessage());
        }
    }

    private void addRecentVote(String vote) {
        recentVotes.addLast(vote);
        while (recentVotes.size() > 5) recentVotes.removeFirst();
    }

    private static int parseCount(String value) {
        try { return Math.max(0, Integer.parseInt(value)); }
        catch (RuntimeException ignored) { return 0; }
    }

    private static long parseLong(String value) {
        try { return Math.max(0L, Long.parseLong(value)); }
        catch (RuntimeException ignored) { return 0L; }
    }

    private synchronized void saveStatistics() {
        if (statisticsFile == null) return;
        java.util.Properties values = new java.util.Properties();
        values.setProperty("yes", Integer.toString(yesVotes.get()));
        values.setProperty("no", Integer.toString(noVotes.get()));
        values.setProperty("lastVoteAt", Long.toString(lastVoteAt));
        values.setProperty("lastPollAt", Long.toString(lastPollAt));
        try {
            Path parent = statisticsFile.getParent();
            if (parent != null) Files.createDirectories(parent);
            try (var writer = Files.newBufferedWriter(statisticsFile, StandardCharsets.UTF_8)) {
                values.store(writer, "Autoresponse yes/no feedback totals");
            }
        } catch (IOException error) {
            AutoresponseClient.LOGGER.warning("Feedback-Statistiken konnten nicht gespeichert werden: " + error.getMessage());
        }
    }

    /** Starts a fresh poll cycle when the assistant is switched on. */
    public synchronized void startSession() {
        repliesSincePoll = 0;
        pollClosesAt = 0L;
        currentVotes.clear();
    }

    public synchronized void stopSession() {
        pollClosesAt = 0L;
        currentVotes.clear();
    }

    /** Called after each AI answer; true means the public poll should be queued. */
    public synchronized boolean onAiReply() {
        long now = System.currentTimeMillis();
        if (pollClosesAt > now) return false;
        if (pollClosesAt != 0L) pollClosesAt = 0L;
        repliesSincePoll++;
        if (repliesSincePoll < REPLIES_BETWEEN_POLLS || now - lastPollAt < POLL_COOLDOWN_MS) return false;
        repliesSincePoll = 0;
        lastPollAt = now;
        pollClosesAt = now + POLL_DURATION_MS;
        currentVotes.clear();
        saveStatistics();
        return true;
    }

    public String pollMessage() {
        return "Was I helpful? Yes or No? Please answer Yes or No in chat.";
    }

    /** Consumes only explicit yes/no answers while a poll is open. */
    public synchronized boolean recordVote(String player, String message) {
        if (player == null || message == null || pollClosesAt == 0L) return false;
        long now = System.currentTimeMillis();
        if (now > pollClosesAt) {
            pollClosesAt = 0L;
            currentVotes.clear();
            return false;
        }
        String answer = message.strip().toLowerCase(Locale.ROOT)
                .replaceAll("^[\\p{Punct}\\s]+|[\\p{Punct}\\s]+$", "");
        boolean yes;
        if (answer.equals("yes") || answer.equals("y")) yes = true;
        else if (answer.equals("no") || answer.equals("n")) yes = false;
        else return false;

        String key = player.toLowerCase(Locale.ROOT);
        if (!currentVotes.containsKey(key) && currentVotes.size() >= MAX_VOTERS_PER_POLL) return false;
        if (currentVotes.containsKey(key)) return true;
        currentVotes.put(key, yes);
        if (yes) yesVotes.incrementAndGet(); else noVotes.incrementAndGet();
        lastVoteAt = now;
        appendVote(player, yes, now);
        synchronized (this) { addRecentVote(player + "=" + (yes ? "Yes" : "No")); }
        saveStatistics();
        return true;
    }

    private void appendVote(String player, boolean yes, long timestamp) {
        if (votesFile == null) return;
        try {
            Path parent = votesFile.getParent();
            if (parent != null) Files.createDirectories(parent);
            boolean needsHeader = !Files.exists(votesFile) || Files.size(votesFile) == 0L;
            try (BufferedWriter writer = Files.newBufferedWriter(votesFile, StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND)) {
                if (needsHeader) writer.write("timestamp,player,answer\n");
                String safePlayer = player.replace("\\", "_").replace(",", "_")
                        .replace("\r", " ").replace("\n", " ");
                writer.write(TIME_FORMAT.format(Instant.ofEpochMilli(timestamp)) + ","
                        + safePlayer + "," + (yes ? "Yes" : "No") + "\n");
            }
        } catch (IOException error) {
            AutoresponseClient.LOGGER.warning("Feedback-Stimme konnte nicht gespeichert werden: " + error.getMessage());
        }
    }

    public synchronized String recentVotesSummary() {
        return recentVotes.isEmpty() ? "No answers yet" : String.join(" · ", recentVotes);
    }

    public synchronized String pollStatus() {
        long remaining = pollClosesAt - System.currentTimeMillis();
        if (remaining <= 0L) {
            if (pollClosesAt != 0L) { pollClosesAt = 0L; currentVotes.clear(); }
            return "Poll closed";
        }
        return "Poll open · " + currentVotes.size() + " votes · " + Math.max(1L, (remaining + 999L) / 1000L) + "s left";
    }

    public String statistics() {
        int yes = yesVotes.get();
        int no = noVotes.get();
        int total = yes + no;
        int yesPercent = total == 0 ? 0 : Math.round(yes * 100f / total);
        int noPercent = total == 0 ? 0 : 100 - yesPercent;
        String last = lastVoteAt == 0L ? "no votes yet" : TIME_FORMAT.format(Instant.ofEpochMilli(lastVoteAt));
        return "Yes " + yesPercent + "% (" + yes + ") · No " + noPercent + "% (" + no + ") · "
                + total + " votes · Last: " + last;
    }

    public int yesCount() { return yesVotes.get(); }
    public int noCount() { return noVotes.get(); }
    public int totalVotes() { return yesVotes.get() + noVotes.get(); }
    public String lastVoteTime() {
        return lastVoteAt == 0L ? "no votes yet" : TIME_FORMAT.format(Instant.ofEpochMilli(lastVoteAt));
    }
}
