package dev.davidswiss.autoresponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PollManagerTest {
    @Test
    void asksPublicPollAfterFiveAiReplies() {
        PollManager polls = new PollManager();
        for (int i = 0; i < 4; i++) assertFalse(polls.onAiReply());
        assertTrue(polls.onAiReply());
        assertTrue(polls.pollMessage().contains("Was I helpful? Yes or No?"));
    }

    @Test
    void recordsOneYesOrNoVotePerPlayerAndCalculatesPercentages(@TempDir Path directory) throws java.io.IOException {
        PollManager polls = new PollManager(directory.resolve("feedback.properties"));
        for (int i = 0; i < 5; i++) polls.onAiReply();

        assertTrue(polls.recordVote("Steve", "Yes"));
        assertTrue(polls.recordVote("Alex", "no"));
        assertTrue(polls.recordVote("Steve", "No"));
        assertEquals(1, polls.yesCount());
        assertEquals(1, polls.noCount());
        assertEquals(2, polls.totalVotes());
        assertTrue(polls.statistics().contains("Yes 50%"));
        assertTrue(polls.statistics().contains("No 50%"));
        assertNotEquals("no votes yet", polls.lastVoteTime());
        assertTrue(polls.recentVotesSummary().contains("Steve=Yes"));
        assertTrue(polls.recentVotesSummary().contains("Alex=No"));
        assertTrue(polls.pollStatus().startsWith("Poll open"));
        assertTrue(Files.readString(directory.resolve("autoresponse-feedback-votes.csv")).contains("Steve,Yes"));
        PollManager restored = new PollManager(directory.resolve("feedback.properties"));
        assertTrue(restored.recentVotesSummary().contains("Steve=Yes"));
    }

    @Test
    void ignoresOtherMessagesAndPersistsTotalsAcrossRestarts(@TempDir Path directory) {
        Path stats = directory.resolve("feedback.properties");
        PollManager first = new PollManager(stats);
        for (int i = 0; i < 5; i++) first.onAiReply();
        assertFalse(first.recordVote("Alex", "maybe"));
        assertTrue(first.recordVote("Alex", "yes"));

        PollManager restored = new PollManager(stats);
        assertEquals(1, restored.yesCount());
        assertEquals(0, restored.noCount());
        assertNotEquals("no votes yet", restored.lastVoteTime());
    }
}
