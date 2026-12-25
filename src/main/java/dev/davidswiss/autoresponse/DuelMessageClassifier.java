package dev.davidswiss.autoresponse;

import java.util.Locale;
import java.util.regex.Pattern;

/** Conservative classifier for common English duel/lobby server messages. */
final class DuelMessageClassifier {
    enum Event { DUEL_START, DUEL_END, LOBBY, QUEUE_CONFIRMATION, NONE }

    private static final String[] START = {
            "duel started", "the duel has started", "the duel begins", "duel begins",
            "the duel has begun", "match started", "the match has started",
            "match begins", "fight started", "the fight has begun",
            "starting duel", "starting the duel"
    };
    private static final String[] END = {
            "you won the duel", "you have won the duel", "won the duel",
            "you lost the duel", "you have lost the duel", "lost the duel",
            "you were defeated", "you have been defeated", "has defeated you",
            "you forfeited the duel", "the duel has ended", "duel ended",
            "the match has ended", "match ended", "the duel was cancelled",
            "the duel was canceled", "opponent forfeited", "opponent has forfeited",
            "match aborted", "the match was aborted", "duel aborted", "the duel was aborted",
            "game aborted", "the game was aborted", "match was cancelled", "match was canceled"
    };
    private static final String[] LOBBY = {
            "back to the lobby", "back in the lobby", "returned to the lobby",
            "returning to the lobby", "you are now in the lobby",
            "you have been sent to the lobby", "sent you to the lobby",
            "teleported to the lobby", "you have returned to the lobby",
            "sending you back to the lobby",
            "you are being sent back to the lobby", "back to lobby", "back in lobby",
            "returned to lobby"
    };
    private static final String[] QUEUE = {
            "joined the queue", "added to the queue", "you are now queued",
            "queue position", "searching for a match", "searching for an opponent",
            "queued for sword", "sword queue"
    };

    private DuelMessageClassifier() { }

    static Event classify(String raw) {
        String text = normalize(raw);
        if (text.isEmpty()) return Event.NONE;
        if (containsAny(text, QUEUE)) return Event.QUEUE_CONFIRMATION;
        if (containsAny(text, START)) return Event.DUEL_START;
        if (containsAny(text, END) || text.matches("defeat[.! ]*")) {
            return Event.DUEL_END;
        }
        if (containsAny(text, LOBBY) || text.equals("lobby")) return Event.LOBBY;
        return Event.NONE;
    }

    static boolean isLobbyConfirmation(String raw) {
        String text = normalize(raw);
        return containsAny(text, LOBBY) || text.equals("lobby");
    }

    private static String normalize(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("(?i)§[0-9A-FK-OR]", "")
                .toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private static boolean containsAny(String text, String[] phrases) {
        for (String phrase : phrases) {
            String regex = "(?<![a-z0-9])" + Pattern.quote(phrase) + "(?![a-z0-9])";
            if (Pattern.compile(regex).matcher(text).find()) return true;
        }
        return false;
    }
}
