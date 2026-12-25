package dev.davidswiss.autoresponse;

import net.minecraft.client.Minecraft;

import java.util.Locale;

/**
 * Chat-only duel state machine. It never controls movement, attacks, or other
 * gameplay actions. Re-queueing is sent once, and only after an explicit
 * server message confirms that the player is back in a lobby.
 */
public final class DuelManager {
    private static final long QUEUE_DELAY_MS = 1_500L;

    private boolean active;
    private boolean pendingRequeue;
    private boolean lobbyConfirmed;
    private boolean waitingQueueConfirmation;
    private long queueAt;
    private String status = "Warte auf Duell";

    public synchronized void onServerMessage(String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) return;
        String message = rawMessage.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();

        if (isQueueConfirmation(message) && waitingQueueConfirmation) {
            waitingQueueConfirmation = false;
            status = "Warteschlange bestätigt";
            return;
        }

        if (isDuelStart(message)) {
            active = true;
            pendingRequeue = false;
            lobbyConfirmed = false;
            waitingQueueConfirmation = false;
            status = "Duell aktiv · Chat-Modus";
            AutoresponseClient.LOGGER.info("Duell erkannt; Chat-Assistent aktiviert.");
            return;
        }

        if (active && isDuelEnd(message)) {
            active = false;
            pendingRequeue = true;
            lobbyConfirmed = isLobbyConfirmation(message);
            queueAt = System.currentTimeMillis() + QUEUE_DELAY_MS;
            waitingQueueConfirmation = false;
            status = lobbyConfirmed ? "Ergebnis erkannt · Requeue wartet" : "Ergebnis erkannt · warte auf Lobby";
            AutoresponseClient.LOGGER.info("Duellende erkannt; warte auf Server-Lobbybestätigung.");
            return;
        }

        if (pendingRequeue && isLobbyConfirmation(message)) {
            lobbyConfirmed = true;
            queueAt = Math.max(queueAt, System.currentTimeMillis() + 750L);
            status = "Lobby bestätigt · Requeue vorbereitet";
        }
    }

    public synchronized void onDisconnect() {
        if (active || pendingRequeue || waitingQueueConfirmation) {
            active = false;
            pendingRequeue = true;
            lobbyConfirmed = false;
            waitingQueueConfirmation = false;
            status = "Getrennt · warte auf Reconnect und Lobby";
        } else {
            active = false;
            status = "Getrennt";
        }
    }

    public synchronized void onJoin() {
        if (pendingRequeue) {
            lobbyConfirmed = false;
            status = "Verbunden · warte auf Lobbybestätigung";
        } else {
            status = "Verbunden · warte auf Duell";
        }
    }

    public synchronized void tick(Minecraft client) {
        if (!pendingRequeue || !lobbyConfirmed || waitingQueueConfirmation
                || client.getConnection() == null || System.currentTimeMillis() < queueAt) return;

        try {
            client.getConnection().sendCommand("queue sword");
            pendingRequeue = false;
            lobbyConfirmed = false;
            waitingQueueConfirmation = true;
            status = " /queue sword gesendet · warte auf Bestätigung";
            AutoresponseClient.LOGGER.info("Einmalig /queue sword gesendet.");
        } catch (RuntimeException exception) {
            pendingRequeue = false;
            lobbyConfirmed = false;
            status = "Queue-Befehl fehlgeschlagen";
            AutoresponseClient.LOGGER.warning("Sword-Requeue fehlgeschlagen: " + exception.getMessage());
        }
    }

    public synchronized boolean isActive() {
        return active;
    }

    public synchronized String status() {
        return status;
    }

    private static boolean isDuelStart(String text) {
        return containsAny(text,
                "duel started", "the duel has started", "duel begins", "duel has begun",
                "match started", "the match has started", "match begins", "fight started",
                "the fight has begun", "starting duel", "starting the duel", "opponent:");
    }

    private static boolean isDuelEnd(String text) {
        return containsAny(text,
                "you won", "you win", "victory", "you lost", "you lose", "defeat",
                "forfeit", "forfeited", "duel ended", "the duel has ended",
                "match ended", "the match has ended", "game over", "has won the duel",
                "has defeated you", "you have been defeated", "round complete");
    }

    private static boolean isLobbyConfirmation(String text) {
        return containsAny(text,
                "back to lobby", "back in the lobby", "returned to lobby",
                "returning to lobby", "return to the lobby", "you are now in the lobby",
                "sent to the lobby", "lobby", "waiting for next duel", "waiting in queue");
    }

    private static boolean isQueueConfirmation(String text) {
        return containsAny(text,
                "joined the queue", "added to the queue", "you are now queued",
                "queue position", "searching for a match", "searching for opponent",
                "queued for sword", "sword queue");
    }

    private static boolean containsAny(String text, String... needles) {
        for (String needle : needles) if (text.contains(needle)) return true;
        return false;
    }
}
