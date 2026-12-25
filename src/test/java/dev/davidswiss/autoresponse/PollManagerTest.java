package dev.davidswiss.autoresponse;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PollManagerTest {
    @Test
    void countsOnlyExplicitVotesAndOneVotePerPlayer() {
        PollManager polls = new PollManager();
        assertTrue(polls.prepareDefaultPoll().contains("vote 1"));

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
        assertTrue(polls.prepareDefaultPoll().contains("What should we play next?"));
        assertTrue(polls.prepareDefaultPoll().startsWith("Poll-Cooldown"));
        assertFalse(polls.statistics().isBlank());
    }
}
