package dev.davidswiss.autoresponse;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PollManagerTest {
    @Test
    void asksForFeedbackPeriodicallyAndCountsHelpfulAnswers() {
        PollManager polls = new PollManager();
        for (int i = 0; i < 7; i++) assertFalse(polls.shouldAskFeedback("Steve"));
        assertTrue(polls.shouldAskFeedback("Steve"));
        assertTrue(polls.feedbackPrompt("Steve").contains("helpful"));
        assertTrue(polls.recordFeedback("Steve", "helpful"));
        assertEquals(1, polls.helpfulCount());
        assertEquals(0, polls.notHelpfulCount());
    }

    @Test
    void recordsImprovementSuggestionsWithoutConsumingNormalChat() {
        PollManager polls = new PollManager();
        for (int i = 0; i < 8; i++) polls.shouldAskFeedback("Alex");

        assertFalse(polls.recordFeedback("Alex", "hey, how are you?"));
        assertTrue(polls.recordFeedback("Alex", "improve: ask fewer questions"));
        assertEquals(1, polls.suggestionCount());
    }

    @Test
    void feedbackStatisticsIncludeAllCategories() {
        PollManager polls = new PollManager();
        for (int i = 0; i < 8; i++) polls.shouldAskFeedback("Notch");
        assertTrue(polls.recordFeedback("Notch", "not helpful"));
        String stats = polls.statistics();
        assertTrue(stats.contains("nicht hilfreich 1"));
        assertTrue(stats.contains("Verbesserungsvorschläge 0"));
    }
}
