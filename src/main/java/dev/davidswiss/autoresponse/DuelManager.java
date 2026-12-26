package dev.davidswiss.autoresponse;

import net.minecraft.client.Minecraft;

/** Announces the assistant at round start and requeues Sword after a confirmed lobby return. */
public final class DuelManager {
    private static final long QUEUE_DELAY_MS = 1500L;
    private static final long CONFIRMATION_TIMEOUT_MS = 15000L;
    private static final long PENDING_TIMEOUT_MS = 10 * 60_000L;
    private boolean active, pendingRequeue, lobbyConfirmed, waitingQueueConfirmation;
    private long queueAt, pendingSince, confirmationDeadline;
    private String status = "Waiting for a round";

    public synchronized void onServerMessage(String rawMessage) {
        DuelMessageClassifier.Event event = DuelMessageClassifier.classify(rawMessage);
        if (event == DuelMessageClassifier.Event.NONE) return;
        if (event == DuelMessageClassifier.Event.QUEUE_CONFIRMATION && waitingQueueConfirmation) {
            waitingQueueConfirmation = false;
            status = "Sword queue confirmed";
            return;
        }
        if (event == DuelMessageClassifier.Event.DUEL_START) {
            if (!active) {
                active = true;
                pendingRequeue = false;
                lobbyConfirmed = false;
                waitingQueueConfirmation = false;
                status = "Round active";
                AutoresponseClient.queueChatMessage("Hi! I'm AutoResponse, a local AI chat assistant. I answer players' questions, explain things, and can keep a friendly conversation going. I'm powered by a local Ollama model. Just mention me or ask a question if you need help!");
                AutoresponseClient.LOGGER.info("Round start detected; English introduction queued.");
            }
            return;
        }
        if (active && event == DuelMessageClassifier.Event.DUEL_END) {
            active = false;
            pendingRequeue = true;
            lobbyConfirmed = DuelMessageClassifier.isLobbyConfirmation(rawMessage);
            pendingSince = System.currentTimeMillis();
            queueAt = pendingSince + QUEUE_DELAY_MS;
            waitingQueueConfirmation = false;
            status = lobbyConfirmed ? "Round ended; requeue pending" : "Round ended; waiting for lobby";
            return;
        }
        if (pendingRequeue && event == DuelMessageClassifier.Event.LOBBY) {
            lobbyConfirmed = true;
            queueAt = System.currentTimeMillis() + QUEUE_DELAY_MS;
            status = "Lobby confirmed; preparing Sword queue";
        }
    }

    public synchronized void onDisconnect() {
        if (waitingQueueConfirmation) {
            pendingRequeue = false;
            lobbyConfirmed = false;
            waitingQueueConfirmation = false;
            active = false;
            status = "Disconnected after queue; no duplicate retry";
        } else if (active || pendingRequeue) {
            active = false;
            pendingRequeue = true;
            lobbyConfirmed = false;
            pendingSince = System.currentTimeMillis();
            status = "Disconnected; waiting for reconnect and lobby confirmation";
        } else {
            active = false;
            status = "Disconnected";
        }
    }

    public synchronized void onJoin() {
        lobbyConfirmed = false;
        status = pendingRequeue ? "Reconnected; waiting for lobby confirmation" : "Connected; waiting for round";
    }

    public synchronized void tick(Minecraft client) {
        long now = System.currentTimeMillis();
        if (pendingRequeue && now - pendingSince > PENDING_TIMEOUT_MS) {
            pendingRequeue = false;
            lobbyConfirmed = false;
            status = "Requeue expired; waiting for next round";
        }
        if (waitingQueueConfirmation && now > confirmationDeadline) {
            waitingQueueConfirmation = false;
            status = "Queue sent; no confirmation received";
        }
        if (!pendingRequeue || !lobbyConfirmed || waitingQueueConfirmation || client.getConnection() == null || now < queueAt) return;
        try {
            client.getConnection().sendCommand("queue Sword");
            pendingRequeue = false;
            lobbyConfirmed = false;
            waitingQueueConfirmation = true;
            confirmationDeadline = now + CONFIRMATION_TIMEOUT_MS;
            status = "/queue Sword sent; waiting for confirmation";
            AutoresponseClient.LOGGER.info("Automatically sent /queue Sword after confirmed round end.");
        } catch (RuntimeException exception) {
            pendingRequeue = false;
            lobbyConfirmed = false;
            status = "Sword queue command failed";
            AutoresponseClient.LOGGER.warning("Automatic Sword requeue failed: " + exception.getMessage());
        }
    }

    public synchronized boolean isActive() { return active; }
    public synchronized String status() { return status; }
}
