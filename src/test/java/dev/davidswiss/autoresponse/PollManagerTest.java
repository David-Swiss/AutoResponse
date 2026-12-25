package dev.davidswiss.autoresponse;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PollManagerTest {
    @Test
    void countsOnlyExplicitVotesAndOneVotePerPlayer() {
        PollManager polls = new PollManager();
        String draft = polls.prepareDefaultPoll();
        assertTrue(draft.contains("vote 1"));
        assertTrue(polls.statistics().contains("Entwurf bereit"));
        polls.onOwnMessage(draft);

        polls.onPlayerMessage("Steve", "1");
        assertTrue(polls.statistics().contains("0 Stimmen"));

        polls.onPlayerMessage("Steve", "vote 2");
        polls.onPlayerMessage("Steve", "vote 3");

        assertTrue(polls.statistics().contains("1 Stimmen"));
        assertTrue(polls.statistics().contains("3: FFA 1"));
    }

    @Test
    void pollCooldownPreventsRapidRestarts() {
        PollManager polls = new PollManager();
        String draft = polls.prepareDefaultPoll();
        assertTrue(draft.contains("What should we play next?"));
        polls.onOwnMessage(draft);
        assertTrue(polls.prepareDefaultPoll().startsWith("Poll-Cooldown"));
        assertFalse(polls.statistics().isBlank());
    }
}
