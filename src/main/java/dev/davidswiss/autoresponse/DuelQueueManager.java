package dev.davidswiss.autoresponse;

import net.minecraft.client.Minecraft;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Optional server-chat based requeue helper. It only submits the configured
 * queue command after a clear match-finished signal; it never automates combat.
 */
public final class DuelQueueManager {
    private static final Pattern FINISHED = Pattern.compile(
            "(\\b(game|match|duel) (has )?(ended|finished|over)\\b|" +
            "\\b(you )?(won|lost|defeated|victory|defeat)\\b|" +
            "\\bmatch cancelled\\b|\\bduel cancelled\\b)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern QUEUED = Pattern.compile(
            "(\\bqueued\\b|\\bsearching for (a )?match\\b|\\bqueue joined\\b)",
            Pattern.CASE_INSENSITIVE);

    private long sendAt;
    private long cooldownUntil;
    private boolean waiting;

    public void onServerMessage(String message) {
        if (message == null || message.isBlank()) return;
        String normalized = message.toLowerCase(Locale.ROOT);
        if (QUEUED.matcher(normalized).find()) {
            waiting = false;
            sendAt = 0L;
            return;
        }
        if (FINISHED.matcher(normalized).find()) {
            AutoresponseConfig config = AutoresponseClient.config();
            long now = System.currentTimeMillis();
            if (!config.autoRequeue() || waiting || now < cooldownUntil) return;
            waiting = true;
            sendAt = now + 3_000L;
            cooldownUntil = now + 15_000L;
        }
    }

    public void tick(Minecraft client) {
        if (!waiting || System.currentTimeMillis() < sendAt || client.getConnection() == null) return;
        AutoresponseConfig config = AutoresponseClient.config();
        waiting = false;
        if (!config.autoRequeue()) return;
        try {
            client.getConnection().sendCommand(config.requeueCommand());
            AutoresponseClient.LOGGER.info("Queue-Befehl gesendet: /" + config.requeueCommand());
        } catch (RuntimeException exception) {
            AutoresponseClient.LOGGER.warning("Queue-Befehl fehlgeschlagen: " + exception.getMessage());
        }
    }

    public void reset() {
        waiting = false;
        sendAt = 0L;
    }
}
