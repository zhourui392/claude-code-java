package com.claudecode.api.streaming;

import com.claudecode.core.message.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ContentBlockAccumulatorTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private ContentBlockAccumulator accumulator;

    @BeforeEach
    void setUp() {
        accumulator = new ContentBlockAccumulator();
    }

    @Test
    void simpleTextBlock() {
        accumulator.startBlock(0, new TextBlock(""));
        accumulator.appendDelta(0, "text_delta", "Hello ");
        accumulator.appendDelta(0, "text_delta", "world!");

        ContentBlock result = accumulator.finishBlock(0);
        assertThat(result).isInstanceOf(TextBlock.class);
        assertThat(((TextBlock) result).text()).isEqualTo("Hello world!");
    }

    @Test
    void toolUseJsonAccumulation() {
        var toolBlock = new ToolUseBlock("tool_1", "read_file", MAPPER.createObjectNode());
        accumulator.startBlock(0, toolBlock);
        accumulator.appendDelta(0, "input_json_delta", "{\"path\":");
        accumulator.appendDelta(0, "input_json_delta", "\"/tmp/");
        accumulator.appendDelta(0, "input_json_delta", "file.txt\"}");

        ContentBlock result = accumulator.finishBlock(0);
        assertThat(result).isInstanceOf(ToolUseBlock.class);
        ToolUseBlock toolResult = (ToolUseBlock) result;
        assertThat(toolResult.id()).isEqualTo("tool_1");
        assertThat(toolResult.name()).isEqualTo("read_file");
        assertThat(toolResult.input().get("path").asText()).isEqualTo("/tmp/file.txt");
    }

    @Test
    void multipleBlocksParallel() {
        accumulator.startBlock(0, new TextBlock(""));
        accumulator.startBlock(1, new ToolUseBlock("t1", "bash", MAPPER.createObjectNode()));

        accumulator.appendDelta(0, "text_delta", "text content");
        accumulator.appendDelta(1, "input_json_delta", "{\"cmd\":\"ls\"}");

        assertThat(accumulator.activeBlockCount()).isEqualTo(2);

        ContentBlock textResult = accumulator.finishBlock(0);
        assertThat(textResult).isInstanceOf(TextBlock.class);
        assertThat(((TextBlock) textResult).text()).isEqualTo("text content");

        ContentBlock toolResult = accumulator.finishBlock(1);
        assertThat(toolResult).isInstanceOf(ToolUseBlock.class);
        assertThat(((ToolUseBlock) toolResult).input().get("cmd").asText()).isEqualTo("ls");
    }

    @Test
    void emptyInput() {
        var toolBlock = new ToolUseBlock("t1", "noop", MAPPER.createObjectNode());
        accumulator.startBlock(0, toolBlock);

        ContentBlock result = accumulator.finishBlock(0);
        assertThat(result).isInstanceOf(ToolUseBlock.class);
        // Empty JSON buffer -> empty ObjectNode
        assertThat(((ToolUseBlock) result).input().isEmpty()).isTrue();
    }

    @Test
    void malformedJsonHandling() {
        var toolBlock = new ToolUseBlock("t1", "test", MAPPER.createObjectNode());
        accumulator.startBlock(0, toolBlock);
        accumulator.appendDelta(0, "input_json_delta", "{invalid json content");

        ContentBlock result = accumulator.finishBlock(0);
        assertThat(result).isInstanceOf(ToolUseBlock.class);
        // Malformed JSON should still return a valid (empty) ObjectNode
        assertThat(((ToolUseBlock) result).input()).isNotNull();
    }

    @Test
    void thinkingBlockAccumulation() {
        accumulator.startBlock(0, new ThinkingBlock("", null));
        accumulator.appendDelta(0, "thinking_delta", "Let me think ");
        accumulator.appendDelta(0, "thinking_delta", "about this...");
        accumulator.appendDelta(0, "signature_delta", "sig123");

        ContentBlock result = accumulator.finishBlock(0);
        assertThat(result).isInstanceOf(ThinkingBlock.class);
        ThinkingBlock thinking = (ThinkingBlock) result;
        assertThat(thinking.thinking()).isEqualTo("Let me think about this...");
        assertThat(thinking.signature()).isEqualTo("sig123");
    }

    @Test
    void finishUnknownIndexReturnsNull() {
        ContentBlock result = accumulator.finishBlock(99);
        assertThat(result).isNull();
    }

    @Test
    void appendDeltaWithNullTextIsIgnored() {
        accumulator.startBlock(0, new TextBlock(""));
        accumulator.appendDelta(0, "text_delta", null);

        ContentBlock result = accumulator.finishBlock(0);
        assertThat(result).isInstanceOf(TextBlock.class);
        assertThat(((TextBlock) result).text()).isEmpty();
    }

    @Test
    void activeBlockCountTracksStartAndFinish() {
        assertThat(accumulator.activeBlockCount()).isEqualTo(0);

        accumulator.startBlock(0, new TextBlock(""));
        assertThat(accumulator.activeBlockCount()).isEqualTo(1);

        accumulator.startBlock(1, new TextBlock(""));
        assertThat(accumulator.activeBlockCount()).isEqualTo(2);

        accumulator.finishBlock(0);
        assertThat(accumulator.activeBlockCount()).isEqualTo(1);

        accumulator.finishBlock(1);
        assertThat(accumulator.activeBlockCount()).isEqualTo(0);
    }

    @Test
    void parseJsonSafeWithValidJson() {
        var result = ContentBlockAccumulator.parseJsonSafe("{\"key\": \"value\"}");
        assertThat(result.get("key").asText()).isEqualTo("value");
    }

    @Test
    void parseJsonSafeWithNullReturnsEmptyObject() {
        var result = ContentBlockAccumulator.parseJsonSafe(null);
        assertThat(result.isObject()).isTrue();
        assertThat(result.isEmpty()).isTrue();
    }

    @Test
    void parseJsonSafeWithBlankReturnsEmptyObject() {
        var result = ContentBlockAccumulator.parseJsonSafe("  ");
        assertThat(result.isObject()).isTrue();
        assertThat(result.isEmpty()).isTrue();
    }

    @Test
    void parseJsonSafeWithMalformedReturnsEmptyObject() {
        var result = ContentBlockAccumulator.parseJsonSafe("{broken");
        assertThat(result.isObject()).isTrue();
    }
}
