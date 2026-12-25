package dev.davidswiss.autoresponse;

import net.minecraft.client.Minecraft;

/**
 * Chat-only duel state machine. It never controls movement, attacks, or other
 * gameplay actions. A single requeue is sent only after an explicit lobby
 * confirmation; ambiguous messages never trigger a queue command.
 */
public final class DuelManager {
    private static final long QUEUE_DELAY_MS = 1_500L;
    private static final long QUEUE_CONFIRMATION_TIMEOUT_MS = 15_000L;
    private static final long PENDING_REQUEUE_TIMEOUT_MS = 10 * 60_000L;

    private boolean active;
    private boolean pendingRequeue;
    private boolean lobbyConfirmed;
    private boolean waitingQueueConfirmation;
    private long queueAt;
    private long pendingSince;
    private long queueConfirmationDeadline;
    private String status = "Warte auf Duell";

    public synchronized void onServerMessage(String rawMessage) {
        DuelMessageClassifier.Event event = DuelMessageClassifier.classify(rawMessage);
        if (event == DuelMessageClassifier.Event.NONE) return;

        if (event == DuelMessageClassifier.Event.QUEUE_CONFIRMATION && waitingQueueConfirmation) {
            waitingQueueConfirmation = false;
            status = "Warteschlange bestätigt";
            return;
        }

        if (event == DuelMessageClassifier.Event.DUEL_START) {
            active = true;
            pendingRequeue = false;
            lobbyConfirmed = false;
            waitingQueueConfirmation = false;
            status = "Duell aktiv · Chat-Modus";
            AutoresponseClient.LOGGER.info("Duell erkannt; Chat-Assistent aktiviert.");
            return;
        }

        if (active && (event == DuelMessageClassifier.Event.DUEL_END
                || event == DuelMessageClassifier.Event.LOBBY)) {
            active = false;
            pendingRequeue = true;
            lobbyConfirmed = event == DuelMessageClassifier.Event.LOBBY
                    || DuelMessageClassifier.isLobbyConfirmation(rawMessage);
            pendingSince = System.currentTimeMillis();
            queueAt = pendingSince + QUEUE_DELAY_MS;
            waitingQueueConfirmation = false;
            status = lobbyConfirmed ? "Match beendet · Requeue wartet" : "Defeat erkannt · warte auf Lobby";
            AutoresponseClient.LOGGER.info("Match-Ende/Defeat erkannt; warte auf Lobbybestätigung vor Requeue.");
            return;
        }

        if (pendingRequeue && event == DuelMessageClassifier.Event.LOBBY) {
            lobbyConfirmed = true;
            queueAt = System.currentTimeMillis() + QUEUE_DELAY_MS;
            status = "Lobby bestätigt · Requeue vorbereitet";
        }
    }

    public synchronized void onDisconnect() {
        if (waitingQueueConfirmation) {
            active = false;
            pendingRequeue = false;
            lobbyConfirmed = false;
            waitingQueueConfirmation = false;
            status = "Getrennt nach Queue · kein automatischer Doppelversuch";
            return;
        }
        if (active || pendingRequeue) {
            active = false;
            pendingRequeue = true;
            lobbyConfirmed = false;
            pendingSince = System.currentTimeMillis();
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
        long now = System.currentTimeMillis();
        if (pendingRequeue && now - pendingSince > PENDING_REQUEUE_TIMEOUT_MS) {
            pendingRequeue = false;
            lobbyConfirmed = false;
            status = "Requeue abgelaufen · warte auf neues Duell";
        }
        if (waitingQueueConfirmation && now > queueConfirmationDeadline) {
            waitingQueueConfirmation = false;
            status = "Queue gesendet · keine Bestätigung erhalten";
        }
        if (!pendingRequeue || !lobbyConfirmed || waitingQueueConfirmation
                || client.getConnection() == null || now < queueAt) return;

        try {
            client.getConnection().sendCommand("queue sword");
            pendingRequeue = false;
            lobbyConfirmed = false;
            waitingQueueConfirmation = true;
            queueConfirmationDeadline = now + QUEUE_CONFIRMATION_TIMEOUT_MS;
            status = "/queue sword gesendet · warte auf Bestätigung";
            AutoresponseClient.LOGGER.info("Einmalig /queue sword gesendet.");
        } catch (RuntimeException exception) {
            pendingRequeue = false;
            lobbyConfirmed = false;
            status = "Queue-Befehl fehlgeschlagen";
            AutoresponseClient.LOGGER.warning("Sword-Requeue fehlgeschlagen: " + exception.getMessage());
        }
    }

    public synchronized boolean isActive() { return active; }
    public synchronized String status() { return status; }
}
