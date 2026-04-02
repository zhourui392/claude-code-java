package com.claudecode.core.message;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class ContentBlockTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void testTextBlock() {
        TextBlock block = new TextBlock("Hello, world!");

        assertThat(block.type()).isEqualTo("text");
        assertThat(block.text()).isEqualTo("Hello, world!");
    }

    @Test
    void testTextBlockRequiresNonNullText() {
        assertThatThrownBy(() -> new TextBlock(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void testToolUseBlock() {
        ObjectNode input = mapper.createObjectNode();
        input.put("command", "ls -la");

        ToolUseBlock block = new ToolUseBlock("toolu_123", "bash", input);

        assertThat(block.type()).isEqualTo("tool_use");
        assertThat(block.id()).isEqualTo("toolu_123");
        assertThat(block.name()).isEqualTo("bash");
        assertThat(block.input().get("command").asText()).isEqualTo("ls -la");
    }

    @Test
    void testToolUseBlockRequiresNonNullId() {
        assertThatThrownBy(() -> new ToolUseBlock(null, "bash", mapper.createObjectNode()))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void testToolUseBlockRequiresNonNullName() {
        assertThatThrownBy(() -> new ToolUseBlock("id", null, mapper.createObjectNode()))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void testToolResultBlock() {
        ToolResultBlock block = new ToolResultBlock("toolu_123", "File created", false);

        assertThat(block.type()).isEqualTo("tool_result");
        assertThat(block.toolUseId()).isEqualTo("toolu_123");
        assertThat(block.content()).isEqualTo("File created");
        assertThat(block.isError()).isFalse();
    }

    @Test
    void testToolResultBlockWithError() {
        ToolResultBlock block = new ToolResultBlock("toolu_456", "Permission denied", true);

        assertThat(block.isError()).isTrue();
        assertThat(block.content()).isEqualTo("Permission denied");
    }

    @Test
    void testThinkingBlock() {
        ThinkingBlock block = new ThinkingBlock("Let me think about this...", "sig_abc123");

        assertThat(block.type()).isEqualTo("thinking");
        assertThat(block.thinking()).isEqualTo("Let me think about this...");
        assertThat(block.signature()).isEqualTo("sig_abc123");
    }

    @Test
    void testImageBlock() {
        ImageBlock block = new ImageBlock("image/png", "base64data==", "base64");

        assertThat(block.type()).isEqualTo("image");
        assertThat(block.mediaType()).isEqualTo("image/png");
        assertThat(block.data()).isEqualTo("base64data==");
        assertThat(block.source()).isEqualTo("base64");
    }

    @Test
    void testContentBlockPolymorphism() {
        ContentBlock text = new TextBlock("hello");
        ContentBlock toolUse = new ToolUseBlock("id", "name", mapper.createObjectNode());
        ContentBlock toolResult = new ToolResultBlock("id", "result", false);
        ContentBlock thinking = new ThinkingBlock("thinking", "sig");
        ContentBlock image = new ImageBlock("image/png", "data", "base64");

        assertThat(text).isInstanceOf(ContentBlock.class);
        assertThat(toolUse).isInstanceOf(ContentBlock.class);
        assertThat(toolResult).isInstanceOf(ContentBlock.class);
        assertThat(thinking).isInstanceOf(ContentBlock.class);
        assertThat(image).isInstanceOf(ContentBlock.class);
    }

    @Test
    void testSealedInterfacePatternMatching() {
        ContentBlock block = new TextBlock("test");

        String result = switch (block) {
            case TextBlock t -> "text: " + t.text();
            case ToolUseBlock tu -> "tool_use: " + tu.name();
            case ToolResultBlock tr -> "tool_result: " + tr.toolUseId();
            case ThinkingBlock th -> "thinking";
            case ImageBlock img -> "image";
        };

        assertThat(result).isEqualTo("text: test");
    }
}
