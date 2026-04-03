package com.claudecode.query.context;

import com.claudecode.core.message.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MessageNormalizerTest {

    @Test
    void testPreserveUserMessages() {
        var msg = new UserMessage(UUID.randomUUID(), Instant.now(),
            List.of(new TextBlock("Hello")), "Hello", null);
        var result = MessageNormalizer.normalize(List.of(msg));
        assertThat(result).hasSize(1);
    }

    @Test
    void testPreserveAssistantMessages() {
        var msg = new AssistantMessage(UUID.randomUUID(), Instant.now(), "req1",
            List.of(new TextBlock("Hi")), "end_turn", Usage.EMPTY, "claude-sonnet-4-6", null, 0.0);
        var result = MessageNormalizer.normalize(List.of(msg));
        assertThat(result).hasSize(1);
    }

    @Test
    void testStripProgressMessages() {
        var msg = new ProgressMessage(UUID.randomUUID(), Instant.now(),
            "tool1", "Loading...");
        var result = MessageNormalizer.normalize(List.of(msg));
        assertThat(result).isEmpty();
    }

    @Test
    void testStripAttachmentMessages() {
        var msg = new AttachmentMessage(UUID.randomUUID(), Instant.now(),
            "file.txt", "text/plain", "content");
        var result = MessageNormalizer.normalize(List.of(msg));
        assertThat(result).isEmpty();
    }

    @Test
    void testPreserveCompactBoundary() {
        var msg = new SystemCompactBoundaryMessage(UUID.randomUUID(), Instant.now(),
            "Summary", 5000);
        var result = MessageNormalizer.normalize(List.of(msg));
        assertThat(result).hasSize(1);
    }

    @Test
    void testMixedMessages() {
        var messages = List.<Message>of(
            new UserMessage(UUID.randomUUID(), Instant.now(),
                List.of(new TextBlock("Q")), "Q", null),
            new ProgressMessage(UUID.randomUUID(), Instant.now(),
                "tool1", "Loading..."),
            new AssistantMessage(UUID.randomUUID(), Instant.now(), "req1",
                List.of(new TextBlock("A")), "end_turn", Usage.EMPTY, "claude-sonnet-4-6", null, 0.0),
            new AttachmentMessage(UUID.randomUUID(), Instant.now(),
                "file.txt", "text/plain", "content")
        );
        var result = MessageNormalizer.normalize(messages);
        assertThat(result).hasSize(2); // Only User and Assistant
    }
}
