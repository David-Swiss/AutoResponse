package dev.davidswiss.autoresponse;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DuelMessageClassifierTest {
    @Test void detectsEnglishRoundStartAndEnd() {
        assertEquals(DuelMessageClassifier.Event.DUEL_START, DuelMessageClassifier.classify("The duel has started!"));
        assertEquals(DuelMessageClassifier.Event.DUEL_END, DuelMessageClassifier.classify("You won the duel!"));
        assertEquals(DuelMessageClassifier.Event.DUEL_END, DuelMessageClassifier.classify("You have been defeated."));
    }
    @Test void requiresExplicitLobbyConfirmation() {
        assertEquals(DuelMessageClassifier.Event.NONE, DuelMessageClassifier.classify("The lobby is currently full"));
        assertEquals(DuelMessageClassifier.Event.LOBBY, DuelMessageClassifier.classify("You have been sent to the lobby"));
    }
    @Test void recognizesSwordQueueConfirmation() {
        assertEquals(DuelMessageClassifier.Event.QUEUE_CONFIRMATION, DuelMessageClassifier.classify("You joined the queue for Sword"));
    }
    @Test void ignoresUnrelatedMessages() {
        assertEquals(DuelMessageClassifier.Event.NONE, DuelMessageClassifier.classify("Opponent: Steve"));
        assertEquals(DuelMessageClassifier.Event.NONE, DuelMessageClassifier.classify("Victory is a nice map name"));
    }
}
