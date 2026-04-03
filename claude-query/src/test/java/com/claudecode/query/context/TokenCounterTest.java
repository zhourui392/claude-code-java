package com.claudecode.query.context;

import com.claudecode.core.message.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TokenCounterTest {

    @Test
    void testEstimateTokensFromText() {
        // 20 chars ≈ 5 tokens
        assertThat(TokenCounter.estimateTokens("12345678901234567890")).isEqualTo(5);
    }

    @Test
    void testEstimateTokensEmpty() {
        assertThat(TokenCounter.estimateTokens("")).isEqualTo(0);
        assertThat(TokenCounter.estimateTokens((String) null)).isEqualTo(0);
    }

    @Test
    void testEstimateTokensFromMessages() {
        var messages = List.<Message>of(
            new UserMessage(UUID.randomUUID(), Instant.now(),
                List.of(new TextBlock("Hello, how are you?")), "Hello, how are you?", null),
            new AssistantMessage(UUID.randomUUID(), Instant.now(), "req1",
                List.of(new TextBlock("I'm doing well, thank you!")),
                "end_turn", Usage.EMPTY, "claude-sonnet-4-6", null, 0.0)
        );

        long tokens = TokenCounter.estimateTokens(messages);
        assertThat(tokens).isGreaterThan(0);
    }

    @Test
    void testEstimateTokensToolResult() {
        var longContent = "x".repeat(4000); // ~1000 tokens
        var messages = List.<Message>of(
            new UserMessage(UUID.randomUUID(), Instant.now(),
                List.of(new ToolResultBlock("tu_1", longContent, false)),
                longContent, null)
        );

        long tokens = TokenCounter.estimateTokens(messages);
        assertThat(tokens).isEqualTo(1000);
    }

    @Test
    void testEstimateTokensEmptyList() {
        assertThat(TokenCounter.estimateTokens(List.of())).isEqualTo(0);
    }

    @Test
    void testEstimateTokensMixedContent() {
        var messages = List.<Message>of(
            new UserMessage(UUID.randomUUID(), Instant.now(),
                List.of(
                    new TextBlock("Hello"),
                    new ToolResultBlock("tu_1", "result data", false)
                ), "Hello", null)
        );

        long tokens = TokenCounter.estimateTokens(messages);
        assertThat(tokens).isGreaterThan(0);
    }
}
