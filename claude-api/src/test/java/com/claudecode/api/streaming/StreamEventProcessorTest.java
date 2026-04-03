package com.claudecode.api.streaming;

import com.claudecode.core.message.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StreamEventProcessorTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private StreamEventProcessor processor;

    @BeforeEach
    void setUp() {
        processor = new StreamEventProcessor();
    }

    @Test
    void messageStartEvent() {
        var usage = new Usage(100, 0, 50, 10);
        List<StreamEvent> events = processor.processMessageStart("msg_123", "claude-3-opus", usage);

        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(StreamEvent.MessageStart.class);
        var start = (StreamEvent.MessageStart) events.get(0);
        assertThat(start.messageId()).isEqualTo("msg_123");
        assertThat(start.usage().inputTokens()).isEqualTo(100);
    }

    @Test
    void contentBlockStartText() {
        var block = new TextBlock("");
        List<StreamEvent> events = processor.processContentBlockStart(0, block);

        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(StreamEvent.ContentBlockStart.class);
        var start = (StreamEvent.ContentBlockStart) events.get(0);
        assertThat(start.index()).isEqualTo(0);
        assertThat(start.block()).isInstanceOf(TextBlock.class);
    }

    @Test
    void contentBlockStartToolUse() {
        var block = new ToolUseBlock("tool_1", "read_file", MAPPER.createObjectNode());
        List<StreamEvent> events = processor.processContentBlockStart(0, block);

        assertThat(events).hasSize(1);
        var start = (StreamEvent.ContentBlockStart) events.get(0);
        assertThat(start.block()).isInstanceOf(ToolUseBlock.class);
        assertThat(((ToolUseBlock) start.block()).name()).isEqualTo("read_file");
    }

    @Test
    void contentBlockDeltaText() {
        processor.processContentBlockStart(0, new TextBlock(""));
        List<StreamEvent> events = processor.processContentBlockDelta(0, "text_delta", "Hello");

        assertThat(events).hasSize(1);
        var delta = (StreamEvent.ContentBlockDelta) events.get(0);
        assertThat(delta.index()).isEqualTo(0);
        assertThat(delta.type()).isEqualTo("text_delta");
        assertThat(delta.text()).isEqualTo("Hello");
    }

    @Test
    void contentBlockDeltaInputJson() {
        processor.processContentBlockStart(0, new ToolUseBlock("t1", "bash", MAPPER.createObjectNode()));
        List<StreamEvent> events = processor.processContentBlockDelta(0, "input_json_delta", "{\"cmd\":\"ls\"}");

        assertThat(events).hasSize(1);
        var delta = (StreamEvent.ContentBlockDelta) events.get(0);
        assertThat(delta.type()).isEqualTo("input_json_delta");
    }

    @Test
    void contentBlockStopEmitsBlock() {
        processor.processContentBlockStart(0, new TextBlock(""));
        processor.processContentBlockDelta(0, "text_delta", "Hello world");
        List<StreamEvent> events = processor.processContentBlockStop(0);

        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(StreamEvent.ContentBlockStop.class);
    }

    @Test
    void toolUseJsonAccumulation() {
        processor.processContentBlockStart(0, new ToolUseBlock("t1", "read_file", MAPPER.createObjectNode()));
        processor.processContentBlockDelta(0, "input_json_delta", "{\"path\":");
        processor.processContentBlockDelta(0, "input_json_delta", "\"/tmp/");
        processor.processContentBlockDelta(0, "input_json_delta", "file.txt\"}");
        List<StreamEvent> events = processor.processContentBlockStop(0);

        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(StreamEvent.ContentBlockStop.class);
    }

    @Test
    void messageDeltaUsageUpdate() {
        processor.processMessageStart("msg_1", "claude-3-opus", new Usage(100, 0, 0, 0));
        List<StreamEvent> events = processor.processMessageDelta("end_turn", new Usage(0, 200, 0, 0));

        assertThat(events).hasSize(1);
        var delta = (StreamEvent.MessageDelta) events.get(0);
        assertThat(delta.stopReason()).isEqualTo("end_turn");
        assertThat(delta.usage().outputTokens()).isEqualTo(200);
        assertThat(delta.usage().inputTokens()).isEqualTo(100);
    }

    @Test
    void messageStop() {
        processor.processMessageStart("msg_1", "claude-3-opus", Usage.EMPTY);
        processor.processContentBlockStart(0, new TextBlock(""));
        processor.processContentBlockDelta(0, "text_delta", "Hi");
        processor.processContentBlockStop(0);
        processor.processMessageDelta("end_turn", Usage.EMPTY);

        List<StreamEvent> events = processor.processMessageStop();

        assertThat(events).hasSize(2);
        assertThat(events.get(0)).isInstanceOf(StreamEvent.MessageStop.class);
        assertThat(events.get(1)).isInstanceOf(StreamEvent.AssistantMessageEvent.class);

        var assistantEvent = (StreamEvent.AssistantMessageEvent) events.get(1);
        assertThat(assistantEvent.message()).isNotNull();
        assertThat(assistantEvent.message().content()).hasSize(1);
        assertThat(assistantEvent.message().content().get(0)).isInstanceOf(TextBlock.class);
    }

    @Test
    void usageAccumulationAcrossEvents() {
        processor.processMessageStart("msg_1", "model", new Usage(100, 0, 50, 10));
        assertThat(processor.getCurrentUsage().inputTokens()).isEqualTo(100);
        assertThat(processor.getCurrentUsage().cacheReadInputTokens()).isEqualTo(50);

        processor.processMessageDelta("end_turn", new Usage(0, 200, 0, 0));
        assertThat(processor.getCurrentUsage().inputTokens()).isEqualTo(100);
        assertThat(processor.getCurrentUsage().outputTokens()).isEqualTo(200);
    }

    @Test
    void multipleContentBlocks() {
        processor.processMessageStart("msg_1", "claude-3-opus", Usage.EMPTY);

        // Text block
        processor.processContentBlockStart(0, new TextBlock(""));
        processor.processContentBlockDelta(0, "text_delta", "Let me help.");
        processor.processContentBlockStop(0);

        // Tool use block
        processor.processContentBlockStart(1, new ToolUseBlock("t1", "bash", MAPPER.createObjectNode()));
        processor.processContentBlockDelta(1, "input_json_delta", "{\"cmd\":\"ls\"}");
        processor.processContentBlockStop(1);

        processor.processMessageDelta("tool_use", Usage.EMPTY);
        List<StreamEvent> stopEvents = processor.processMessageStop();

        var assistantEvent = (StreamEvent.AssistantMessageEvent) stopEvents.get(1);
        assertThat(assistantEvent.message().content()).hasSize(2);
        assertThat(assistantEvent.message().content().get(0)).isInstanceOf(TextBlock.class);
        assertThat(assistantEvent.message().content().get(1)).isInstanceOf(ToolUseBlock.class);
    }

    @Test
    void ttfbIsRecordedOnFirstMessageStart() {
        assertThat(processor.getTtfbMs()).isEqualTo(-1);
        processor.processMessageStart("msg_1", "model", Usage.EMPTY);
        assertThat(processor.getTtfbMs()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void stopReasonIsTracked() {
        assertThat(processor.getStopReason()).isNull();
        processor.processMessageDelta("end_turn", Usage.EMPTY);
        assertThat(processor.getStopReason()).isEqualTo("end_turn");
    }

    @Test
    void processRawMessageStartEvent() {
        ObjectNode data = MAPPER.createObjectNode();
        ObjectNode message = MAPPER.createObjectNode();
        message.put("id", "msg_abc");
        message.put("model", "claude-3-opus");
        ObjectNode usage = MAPPER.createObjectNode();
        usage.put("input_tokens", 50);
        usage.put("output_tokens", 0);
        message.set("usage", usage);
        data.set("message", message);

        List<StreamEvent> events = processor.processRawEvent("message_start", data);
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(StreamEvent.MessageStart.class);
        assertThat(((StreamEvent.MessageStart) events.get(0)).messageId()).isEqualTo("msg_abc");
    }

    @Test
    void processRawContentBlockDeltaEvent() {
        // Start a text block first
        ObjectNode startData = MAPPER.createObjectNode();
        startData.put("index", 0);
        ObjectNode block = MAPPER.createObjectNode();
        block.put("type", "text");
        block.put("text", "");
        startData.set("content_block", block);
        processor.processRawEvent("content_block_start", startData);

        // Now delta
        ObjectNode data = MAPPER.createObjectNode();
        data.put("index", 0);
        ObjectNode delta = MAPPER.createObjectNode();
        delta.put("type", "text_delta");
        delta.put("text", "Hello");
        data.set("delta", delta);

        List<StreamEvent> events = processor.processRawEvent("content_block_delta", data);
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(StreamEvent.ContentBlockDelta.class);
        assertThat(((StreamEvent.ContentBlockDelta) events.get(0)).text()).isEqualTo("Hello");
    }

    @Test
    void processRawErrorEvent() {
        ObjectNode data = MAPPER.createObjectNode();
        ObjectNode error = MAPPER.createObjectNode();
        error.put("status_code", 429);
        error.put("message", "Rate limited");
        error.put("type", "rate_limit_error");
        data.set("error", error);

        List<StreamEvent> events = processor.processRawEvent("error", data);
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(StreamEvent.ErrorEvent.class);
        assertThat(((StreamEvent.ErrorEvent) events.get(0)).error().statusCode()).isEqualTo(429);
    }

    @Test
    void processRawUnknownEventTypeReturnsEmpty() {
        List<StreamEvent> events = processor.processRawEvent("ping", MAPPER.createObjectNode());
        assertThat(events).isEmpty();
    }

    @Test
    void processErrorDirectly() {
        List<StreamEvent> events = processor.processError(500, "Server error", "api_error");
        assertThat(events).hasSize(1);
        var errorEvent = (StreamEvent.ErrorEvent) events.get(0);
        assertThat(errorEvent.error().statusCode()).isEqualTo(500);
        assertThat(errorEvent.error().message()).isEqualTo("Server error");
        assertThat(errorEvent.error().type()).isEqualTo("api_error");
    }
}
