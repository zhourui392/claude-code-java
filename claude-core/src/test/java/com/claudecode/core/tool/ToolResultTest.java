package com.claudecode.core.tool;

import com.claudecode.core.message.Message;
import com.claudecode.core.message.TextBlock;
import com.claudecode.core.message.UserMessage;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class ToolResultTest {

    @Test
    void testSuccessResult() {
        ToolResult<String> result = ToolResult.success("output data");

        assertThat(result.data()).isEqualTo("output data");
        assertThat(result.isError()).isFalse();
        assertThat(result.newMessages()).isEmpty();
        assertThat(result.contextModifier()).isNull();
    }

    @Test
    void testErrorResult() {
        ToolResult<String> result = ToolResult.error("error message");

        assertThat(result.data()).isEqualTo("error message");
        assertThat(result.isError()).isTrue();
        assertThat(result.newMessages()).isEmpty();
        assertThat(result.contextModifier()).isNull();
    }

    @Test
    void testResultWithNewMessages() {
        Message msg = new UserMessage(UUID.randomUUID(), Instant.now(), List.of(new TextBlock("hi")), null, null);
        ToolResult<String> result = new ToolResult<>("data", List.of(msg), null, false);

        assertThat(result.newMessages()).hasSize(1);
    }

    @Test
    void testResultWithContextModifier() {
        ContextModifier modifier = context -> context; // identity
        ToolResult<String> result = new ToolResult<>("data", List.of(), modifier, false);

        assertThat(result.contextModifier()).isNotNull();
    }

    @Test
    void testSuccessResultWithNullData() {
        ToolResult<String> result = ToolResult.success(null);

        assertThat(result.data()).isNull();
        assertThat(result.isError()).isFalse();
    }

    @Test
    void testErrorResultWithNullData() {
        ToolResult<String> result = ToolResult.error(null);

        assertThat(result.data()).isNull();
        assertThat(result.isError()).isTrue();
    }
}
