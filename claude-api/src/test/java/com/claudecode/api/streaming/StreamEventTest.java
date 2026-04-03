package com.claudecode.api.streaming;

import com.claudecode.api.error.ApiError;
import com.claudecode.core.message.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StreamEventTest {

    @Test
    void messageStartCreation() {
        var usage = new Usage(100, 50, 0, 0);
        var event = new StreamEvent.MessageStart("msg_123", usage);

        assertThat(event.messageId()).isEqualTo("msg_123");
        assertThat(event.usage()).isEqualTo(usage);
        assertThat(event).isInstanceOf(StreamEvent.class);
    }

    @Test
    void contentBlockStartCreation() {
        var block = new TextBlock("hello");
        var event = new StreamEvent.ContentBlockStart(0, block);

        assertThat(event.index()).isEqualTo(0);
        assertThat(event.block()).isEqualTo(block);
    }

    @Test
    void contentBlockDeltaCreation() {
        var event = new StreamEvent.ContentBlockDelta(1, "text_delta", "world");

        assertThat(event.index()).isEqualTo(1);
        assertThat(event.type()).isEqualTo("text_delta");
        assertThat(event.text()).isEqualTo("world");
    }

    @Test
    void contentBlockStopCreation() {
        var event = new StreamEvent.ContentBlockStop(2);
        assertThat(event.index()).isEqualTo(2);
    }

    @Test
    void messageDeltaCreation() {
        var usage = new Usage(100, 200, 10, 5);
        var event = new StreamEvent.MessageDelta("end_turn", usage);

        assertThat(event.stopReason()).isEqualTo("end_turn");
        assertThat(event.usage()).isEqualTo(usage);
    }

    @Test
    void messageStopCreation() {
        var event = new StreamEvent.MessageStop();
        assertThat(event).isInstanceOf(StreamEvent.class);
    }

    @Test
    void assistantMessageEventCreation() {
        var message = new AssistantMessage(
                UUID.randomUUID(), Instant.now(), "req_1",
                List.of(new TextBlock("Hello")), "end_turn",
                new Usage(10, 20, 0, 0), "claude-3-opus", null, 0.01);
        var event = new StreamEvent.AssistantMessageEvent(message);

        assertThat(event.message()).isEqualTo(message);
        assertThat(event.message().content()).hasSize(1);
    }

    @Test
    void errorEventCreation() {
        var error = new ApiError(429, "Rate limited", "rate_limit_error");
        var event = new StreamEvent.ErrorEvent(error);

        assertThat(event.error().statusCode()).isEqualTo(429);
        assertThat(event.error().message()).isEqualTo("Rate limited");
    }

    @Test
    void sealedInterfacePatternMatching() {
        StreamEvent event = new StreamEvent.MessageStart("msg_1", Usage.EMPTY);

        String result = switch (event) {
            case StreamEvent.MessageStart e -> "start:" + e.messageId();
            case StreamEvent.ContentBlockStart e -> "block_start:" + e.index();
            case StreamEvent.ContentBlockDelta e -> "delta:" + e.text();
            case StreamEvent.ContentBlockStop e -> "block_stop:" + e.index();
            case StreamEvent.MessageDelta e -> "msg_delta:" + e.stopReason();
            case StreamEvent.MessageStop e -> "stop";
            case StreamEvent.AssistantMessageEvent e -> "assistant";
            case StreamEvent.ErrorEvent e -> "error:" + e.error().statusCode();
        };

        assertThat(result).isEqualTo("start:msg_1");
    }

    @Test
    void sealedInterfacePatternMatchingAllTypes() {
        List<StreamEvent> events = List.of(
                new StreamEvent.MessageStart("msg_1", Usage.EMPTY),
                new StreamEvent.ContentBlockStart(0, new TextBlock("")),
                new StreamEvent.ContentBlockDelta(0, "text_delta", "hi"),
                new StreamEvent.ContentBlockStop(0),
                new StreamEvent.MessageDelta("end_turn", Usage.EMPTY),
                new StreamEvent.MessageStop(),
                new StreamEvent.ErrorEvent(new ApiError(500, "err", "error"))
        );

        assertThat(events).hasSize(7);
        assertThat(events.get(0)).isInstanceOf(StreamEvent.MessageStart.class);
        assertThat(events.get(1)).isInstanceOf(StreamEvent.ContentBlockStart.class);
        assertThat(events.get(2)).isInstanceOf(StreamEvent.ContentBlockDelta.class);
        assertThat(events.get(3)).isInstanceOf(StreamEvent.ContentBlockStop.class);
        assertThat(events.get(4)).isInstanceOf(StreamEvent.MessageDelta.class);
        assertThat(events.get(5)).isInstanceOf(StreamEvent.MessageStop.class);
        assertThat(events.get(6)).isInstanceOf(StreamEvent.ErrorEvent.class);
    }
}
