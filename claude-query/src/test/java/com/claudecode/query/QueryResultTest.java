package com.claudecode.query;

import com.claudecode.core.message.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class QueryResultTest {

    @Test
    void testEndTurnResult() {
        var msg = new AssistantMessage(UUID.randomUUID(), Instant.now(), "req1",
            List.of(new TextBlock("Done")), "end_turn", Usage.EMPTY, "claude-sonnet-4-6", null, 0.0);

        var result = new QueryResult(List.of(msg), msg, Usage.EMPTY, 1, "end_turn");

        assertThat(result.isComplete()).isTrue();
        assertThat(result.hasToolUse()).isFalse();
        assertThat(result.turnCount()).isEqualTo(1);
    }

    @Test
    void testToolUseResult() {
        var msg = new AssistantMessage(UUID.randomUUID(), Instant.now(), "req1",
            List.of(new TextBlock("Using tool")), "tool_use", Usage.EMPTY, "claude-sonnet-4-6", null, 0.0);

        var result = new QueryResult(List.of(msg), msg, Usage.EMPTY, 1, "tool_use");

        assertThat(result.isComplete()).isFalse();
        assertThat(result.hasToolUse()).isTrue();
    }

    @Test
    void testUsageTracking() {
        var usage = new Usage(100, 50, 10, 5);
        var msg = new AssistantMessage(UUID.randomUUID(), Instant.now(), "req1",
            List.of(new TextBlock("Hi")), "end_turn", usage, "claude-sonnet-4-6", null, 0.01);

        var result = new QueryResult(List.of(msg), msg, usage, 3, "end_turn");

        assertThat(result.totalUsage().inputTokens()).isEqualTo(100);
        assertThat(result.totalUsage().outputTokens()).isEqualTo(50);
        assertThat(result.turnCount()).isEqualTo(3);
    }
}
