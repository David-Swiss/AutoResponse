package dev.davidswiss.autoresponse;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Local, opt-in chat poll tracker. It never sends messages: publishing the
 * prepared poll remains a user action. Votes are counted once per player.
 */
public final class PollManager {
    private static final long POLL_DURATION_MS = 120_000L;
    private static final long POLL_COOLDOWN_MS = 300_000L;
    private static final int MAX_VOTERS = 500;

    private String question = "";
    private String[] options = new String[0];
    private final Map<String, Integer> votes = new LinkedHashMap<>();
    private long endsAt;
    private long nextAllowedAt;
    private boolean active;
    private boolean prepared;

    public synchronized String prepareDefaultPoll() {
        long now = System.currentTimeMillis();
        if (now < nextAllowedAt) {
            return "Poll-Cooldown aktiv · noch " + Math.max(1, (nextAllowedAt - now) / 1000) + " s";
        }
        question = "What should we play next?";
        options = new String[]{"Parkour", "Build", "FFA"};
        votes.clear();
        endsAt = 0L;
        prepared = true;
        active = false;
        return question + "  1) " + options[0] + "  2) " + options[1]
                + "  3) " + options[2] + "  (type: vote 1, vote 2 or vote 3)";
    }

    public synchronized void onOwnMessage(String message) {
        if (!prepared || message == null) return;
        String normalized = message.toLowerCase(Locale.ROOT);
        if (!normalized.startsWith(question.toLowerCase(Locale.ROOT))
                || !normalized.contains("1)") || !normalized.contains("2)")) return;
        long now = System.currentTimeMillis();
        prepared = false;
        active = true;
        endsAt = now + POLL_DURATION_MS;
        nextAllowedAt = now + POLL_COOLDOWN_MS;
    }

    public synchronized void onPlayerMessage(String player, String message) {
        if (!active || player == null || message == null) return;
        if (System.currentTimeMillis() >= endsAt) {
            active = false;
            return;
        }
        String value = message.strip().toLowerCase(Locale.ROOT);
        if (!value.matches("vote\\s+[1-3]")) return;
        if (votes.size() >= MAX_VOTERS && !votes.containsKey(player.toLowerCase(Locale.ROOT))) return;
        int choice = Integer.parseInt(value.substring(4).strip()) - 1;
        votes.put(player.toLowerCase(Locale.ROOT), choice);
    }

    public synchronized String statistics() {
        if (question.isBlank()) return "Keine Umfrage gestartet";
        if (prepared) return "Entwurf bereit · noch nicht veröffentlicht";
        int[] counts = new int[options.length];
        for (int choice : votes.values()) {
            if (choice >= 0 && choice < counts.length) counts[choice]++;
        }
        StringBuilder result = new StringBuilder(active ? "LIVE · " : "BEENDET · ");
        result.append(votes.size()).append(" Stimmen");
        for (int i = 0; i < options.length; i++) {
            result.append(" · ").append(i + 1).append(": ").append(options[i]).append(" ")
                    .append(counts[i]);
        }
        return result.toString();
    }

    public synchronized boolean isActive() {
        if (active && System.currentTimeMillis() >= endsAt) active = false;
        return active;
    }
}
