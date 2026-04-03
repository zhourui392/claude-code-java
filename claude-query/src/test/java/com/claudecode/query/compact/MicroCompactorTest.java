package com.claudecode.query.compact;

import com.claudecode.core.message.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MicroCompactorTest {

    @Test
    void testSmallResultUnchanged() {
        var msg = new UserMessage(UUID.randomUUID(), Instant.now(),
            List.of(new ToolResultBlock("tu_1", "small result", false)),
            "small result", null);

        var result = MicroCompactor.applyBudget(List.of(msg));
        assertThat(result).hasSize(1);
        var um = (UserMessage) result.get(0);
        var trb = (ToolResultBlock) um.content().get(0);
        assertThat(trb.content()).isEqualTo("small result");
    }

    @Test
    void testTruncateLargeResult() {
        var largeContent = "x".repeat(300_000); // over 200K limit
        var msg = new UserMessage(UUID.randomUUID(), Instant.now(),
            List.of(new ToolResultBlock("tu_1", largeContent, false)),
            largeContent, null);

        var result = MicroCompactor.applyBudget(List.of(msg));
        assertThat(result).hasSize(1);
        var um = (UserMessage) result.get(0);
        var trb = (ToolResultBlock) um.content().get(0);
        assertThat(trb.content()).contains("... [truncated]");
        assertThat(trb.content().length()).isLessThan(largeContent.length());
    }

    @Test
    void testNonToolResultMessagesUnchanged() {
        var msg = new AssistantMessage(UUID.randomUUID(), Instant.now(), "req1",
            List.of(new TextBlock("Hello")), "end_turn", Usage.EMPTY, "claude-sonnet-4-6", null, 0.0);

        var result = MicroCompactor.applyBudget(List.of(msg));
        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isSameAs(msg);
    }

    @Test
    void testMultipleMessages() {
        var small = new UserMessage(UUID.randomUUID(), Instant.now(),
            List.of(new ToolResultBlock("tu_1", "small", false)), "small", null);
        var large = new UserMessage(UUID.randomUUID(), Instant.now(),
            List.of(new ToolResultBlock("tu_2", "x".repeat(300_000), false)),
            "large", null);

        var result = MicroCompactor.applyBudget(List.of(small, large));
        assertThat(result).hasSize(2);

        // Small unchanged
        var smallResult = (UserMessage) result.get(0);
        assertThat(((ToolResultBlock) smallResult.content().get(0)).content()).isEqualTo("small");

        // Large truncated
        var largeResult = (UserMessage) result.get(1);
        assertThat(((ToolResultBlock) largeResult.content().get(0)).content()).contains("[truncated]");
    }
}
