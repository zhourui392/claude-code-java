package com.claudecode.query.event;

import com.claudecode.core.message.*;
import com.claudecode.core.tool.ToolProgress;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class QueryEventTest {

    @Test
    void testStreamTextEvent() {
        var event = QueryEvent.streamText("Hello");
        assertThat(event).isInstanceOf(QueryEvent.StreamTextEvent.class);
        assertThat(((QueryEvent.StreamTextEvent) event).text()).isEqualTo("Hello");
    }

    @Test
    void testAssistantMessageEvent() {
        var msg = new AssistantMessage(UUID.randomUUID(), Instant.now(), "req1",
            List.of(new TextBlock("Hi")), "end_turn", Usage.EMPTY, "claude-sonnet-4-6", null, 0.0);
        var event = QueryEvent.assistantMessage(msg);
        assertThat(event).isInstanceOf(QueryEvent.AssistantMessageEvent.class);
        assertThat(((QueryEvent.AssistantMessageEvent) event).message()).isEqualTo(msg);
    }

    @Test
    void testToolStartEvent() {
        var event = QueryEvent.toolStart("BashTool", "tu_123");
        assertThat(event).isInstanceOf(QueryEvent.ToolStartEvent.class);
        var tse = (QueryEvent.ToolStartEvent) event;
        assertThat(tse.toolName()).isEqualTo("BashTool");
        assertThat(tse.toolUseId()).isEqualTo("tu_123");
    }

    @Test
    void testToolResultEvent() {
        var msg = new UserMessage(UUID.randomUUID(), Instant.now(),
            List.of(new ToolResultBlock("tu_123", "output", false)), "output", null);
        var event = QueryEvent.toolResult(msg);
        assertThat(event).isInstanceOf(QueryEvent.ToolResultEvent.class);
    }

    @Test
    void testCompactionEvent() {
        var event = QueryEvent.compaction("Summary of conversation", 5000);
        assertThat(event).isInstanceOf(QueryEvent.CompactionEvent.class);
        var ce = (QueryEvent.CompactionEvent) event;
        assertThat(ce.summary()).isEqualTo("Summary of conversation");
        assertThat(ce.tokensSaved()).isEqualTo(5000);
    }

    @Test
    void testErrorEvent() {
        var event = QueryEvent.error("Something went wrong");
        assertThat(event).isInstanceOf(QueryEvent.ErrorEvent.class);
        assertThat(((QueryEvent.ErrorEvent) event).error()).isEqualTo("Something went wrong");
    }

    @Test
    void testRetryEvent() {
        var event = QueryEvent.retry(2, 5000, "Rate limited");
        assertThat(event).isInstanceOf(QueryEvent.RetryEvent.class);
        var re = (QueryEvent.RetryEvent) event;
        assertThat(re.attempt()).isEqualTo(2);
        assertThat(re.delayMs()).isEqualTo(5000);
        assertThat(re.reason()).isEqualTo("Rate limited");
    }

    @Test
    void testPatternMatching() {
        QueryEvent event = QueryEvent.streamText("Hi");
        String result = switch (event) {
            case QueryEvent.StreamTextEvent e -> "text:" + e.text();
            case QueryEvent.AssistantMessageEvent e -> "message";
            case QueryEvent.ToolStartEvent e -> "tool_start";
            case QueryEvent.ToolResultEvent e -> "tool_result";
            case QueryEvent.ToolProgressEvent e -> "progress";
            case QueryEvent.CompactionEvent e -> "compact";
            case QueryEvent.ErrorEvent e -> "error";
            case QueryEvent.RetryEvent e -> "retry";
        };
        assertThat(result).isEqualTo("text:Hi");
    }
}
