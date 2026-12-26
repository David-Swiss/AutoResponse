package dev.davidswiss.autoresponse;

import java.util.ArrayDeque;
import java.util.Objects;
import java.util.Queue;
import java.util.SplittableRandom;
import java.util.function.Consumer;

/** Serializes outgoing assistant messages and applies a configurable, varied typing/pause delay. */
public final class ChatDelayQueue {
    private static final int MAX_PENDING_MESSAGES = 8;
    private static final long MAX_LENGTH_DELAY_MILLIS = 2_200L;
    private static final int LENGTH_DELAY_PER_CHARACTER_MILLIS = 25;

    private final Queue<ScheduledMessage> messages = new ArrayDeque<>();
    private final SplittableRandom random = new SplittableRandom();
    private long minimumDelayMillis;
    private long maximumDelayMillis;
    private long nextAvailableAt;

    public ChatDelayQueue(long minimumDelayMillis, long maximumDelayMillis) {
        setDelayRange(minimumDelayMillis, maximumDelayMillis);
    }

    public synchronized void setDelayRange(long minimum, long maximum) {
        if (minimum < 0 || maximum < minimum || maximum > 120_000L) {
            throw new IllegalArgumentException("Ungültiger Schreibverzögerungsbereich");
        }
        minimumDelayMillis = minimum;
        maximumDelayMillis = maximum;
    }

    public synchronized boolean enqueue(String message, long nowMillis) {
        Objects.requireNonNull(message, "message");
        String normalized = message.replaceAll("[\\r\\n\\t]+", " ").strip();
        if (normalized.isEmpty() || normalized.length() > 240 || normalized.startsWith("/")
                || normalized.chars().anyMatch(Character::isISOControl)
                || messages.size() >= MAX_PENDING_MESSAGES) return false;

        long baseDelay = minimumDelayMillis == maximumDelayMillis
                ? minimumDelayMillis
                : random.nextLong(minimumDelayMillis, maximumDelayMillis + 1L);
        // Longer replies take longer to type. This delay is also the quiet pause
        // between consecutive outgoing assistant messages.
        long lengthDelay = minimumDelayMillis == 0L && maximumDelayMillis == 0L
                ? 0L : Math.min(MAX_LENGTH_DELAY_MILLIS,
                        (long) normalized.length() * LENGTH_DELAY_PER_CHARACTER_MILLIS);
        long scheduledAt = Math.max(nowMillis, nextAvailableAt) + baseDelay + lengthDelay;
        messages.add(new ScheduledMessage(normalized, scheduledAt));
        nextAvailableAt = scheduledAt;
        return true;
    }

    /** Sends at most one due message. A sender exception leaves it queued. */
    public synchronized boolean tick(long nowMillis, Consumer<String> sender) {
        Objects.requireNonNull(sender, "sender");
        ScheduledMessage next = messages.peek();
        if (next == null || nowMillis < next.sendAtMillis()) return false;
        sender.accept(next.content());
        messages.remove();
        return true;
    }

    public synchronized int pendingCount() { return messages.size(); }

    public synchronized void clear() {
        messages.clear();
        nextAvailableAt = 0L;
    }

    private record ScheduledMessage(String content, long sendAtMillis) { }
}
