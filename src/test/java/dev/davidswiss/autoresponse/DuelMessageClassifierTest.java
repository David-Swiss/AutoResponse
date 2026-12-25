package dev.davidswiss.autoresponse;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DuelMessageClassifierTest {
    @Test
    void recognizesCommonDuelStartMessages() {
        assertEquals(DuelMessageClassifier.Event.DUEL_START, DuelMessageClassifier.classify("The duel has started!"));
        assertEquals(DuelMessageClassifier.Event.DUEL_START, DuelMessageClassifier.classify("§aDUEL STARTED"));
    }

    @Test
    void recognizesOnlyExplicitDuelResults() {
        assertEquals(DuelMessageClassifier.Event.DUEL_END, DuelMessageClassifier.classify("You won the duel!"));
        assertEquals(DuelMessageClassifier.Event.DUEL_END, DuelMessageClassifier.classify("You have been defeated."));
        assertEquals(DuelMessageClassifier.Event.DUEL_END, DuelMessageClassifier.classify("§c§lDEFEAT"));
        assertEquals(DuelMessageClassifier.Event.DUEL_END, DuelMessageClassifier.classify("DEFEAT!"));
        assertEquals(DuelMessageClassifier.Event.DUEL_END, DuelMessageClassifier.classify("The match was aborted"));
        assertEquals(DuelMessageClassifier.Event.NONE, DuelMessageClassifier.classify("Defeat the dragon in the lobby"));
        assertEquals(DuelMessageClassifier.Event.NONE, DuelMessageClassifier.classify("Victory is a nice map name"));
        assertEquals(DuelMessageClassifier.Event.NONE, DuelMessageClassifier.classify("Defeat the dragon in the lobby"));
    }

    @Test
    void doesNotTreatAnyMentionOfLobbyAsLobbyConfirmation() {
        assertEquals(DuelMessageClassifier.Event.NONE, DuelMessageClassifier.classify("The lobby is currently full"));
        assertEquals(DuelMessageClassifier.Event.LOBBY, DuelMessageClassifier.classify("You have been sent to the lobby"));
        assertEquals(DuelMessageClassifier.Event.LOBBY, DuelMessageClassifier.classify("LOBBY"));
        assertTrue(DuelMessageClassifier.isLobbyConfirmation("Returned to the lobby"));
        assertFalse(DuelMessageClassifier.isLobbyConfirmation("Someone is waiting in the lobby chat"));
    }

    @Test
    void recognizesQueueConfirmation() {
        assertEquals(DuelMessageClassifier.Event.QUEUE_CONFIRMATION,
                DuelMessageClassifier.classify("You joined the queue for Sword"));
    }

    @Test
    void ignoresAmbiguousOpponentMessages() {
        assertEquals(DuelMessageClassifier.Event.NONE, DuelMessageClassifier.classify("Opponent: Steve"));
        assertEquals(DuelMessageClassifier.Event.NONE, DuelMessageClassifier.classify("You won a game of SkyWars"));
    }
}
