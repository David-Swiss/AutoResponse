package dev.davidswiss.autoresponse;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChatDelayQueueTest {
    @Test
    void rejectsCommandsAndNormalizesLineBreaks() {
        ChatDelayQueue queue = new ChatDelayQueue(0, 0);
        assertFalse(queue.enqueue("/op player", 0));
        assertTrue(queue.enqueue("hello\\n/op player", 0));
        List<String> sent = new ArrayList<>();
        queue.tick(Long.MAX_VALUE, sent::add);
        assertEquals(List.of("hello /op player"), sent);
    }

    @Test
    void boundsPendingMessages() {
        ChatDelayQueue queue = new ChatDelayQueue(0, 0);
        for (int i = 0; i < 8; i++) assertTrue(queue.enqueue("message " + i, 0));
        assertFalse(queue.enqueue("overflow", 0));
        assertEquals(8, queue.pendingCount());
    }

    @Test
    void senderFailureKeepsMessageQueued() {
        ChatDelayQueue queue = new ChatDelayQueue(0, 0);
        assertTrue(queue.enqueue("hello", 0));
        assertThrows(IllegalStateException.class, () -> queue.tick(Long.MAX_VALUE,
                ignored -> { throw new IllegalStateException("send failed"); }));
        assertEquals(1, queue.pendingCount());
    }
}
