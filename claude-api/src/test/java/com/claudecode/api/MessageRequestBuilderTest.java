package com.claudecode.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class MessageRequestBuilderTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void buildBasicRequest() {
        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .build();

        assertThat(request.model()).isEqualTo("claude-3-opus");
        assertThat(request.messages()).isEmpty();
        assertThat(request.tools()).isEmpty();
        assertThat(request.betas()).isEmpty();
        assertThat(request.extraBody()).isEmpty();
    }

    @Test
    void defaultMaxTokens() {
        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .build();

        assertThat(request.maxTokens()).isEqualTo(16384);
    }

    @Test
    void overrideMaxTokens() {
        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .maxTokens(4096)
                .build();

        assertThat(request.maxTokens()).isEqualTo(4096);
    }

    @Test
    void buildWithMessages() {
        ObjectNode msg = MAPPER.createObjectNode()
                .put("role", "user")
                .put("content", "Hello");

        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .addMessage(msg)
                .build();

        assertThat(request.messages()).hasSize(1);
        assertThat(request.messages().get(0).get("role").asText()).isEqualTo("user");
    }

    @Test
    void buildWithSystemPrompt() {
        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .systemPrompt("You are a helpful assistant.")
                .build();

        assertThat(request.systemPrompt()).isEqualTo("You are a helpful assistant.");
    }

    @Test
    void buildWithTools() {
        ObjectNode tool = MAPPER.createObjectNode()
                .put("name", "read_file")
                .put("type", "custom");

        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .addTool(tool)
                .build();

        assertThat(request.tools()).hasSize(1);
        assertThat(request.tools().get(0).get("name").asText()).isEqualTo("read_file");
    }

    @Test
    void buildWithSpeed() {
        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .speed("fast")
                .build();

        assertThat(request.speed()).isEqualTo("fast");
    }

    @Test
    void buildWithBetas() {
        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .addBeta("interleaved-thinking-2025-05-14")
                .addBeta("tool-search-2025-04-15")
                .build();

        assertThat(request.betas()).containsExactly(
                "interleaved-thinking-2025-05-14",
                "tool-search-2025-04-15"
        );
    }

    @Test
    void buildWithExtraBody() {
        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .extraBody("temperature", 0.7)
                .extraBody("top_p", 0.9)
                .build();

        assertThat(request.extraBody()).containsEntry("temperature", 0.7);
        assertThat(request.extraBody()).containsEntry("top_p", 0.9);
    }

    @Test
    void buildWithThinking() {
        ObjectNode thinking = MAPPER.createObjectNode()
                .put("type", "enabled")
                .put("budget_tokens", 10000);

        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .thinking(thinking)
                .build();

        assertThat(request.thinking()).isNotNull();
        assertThat(request.thinking().get("type").asText()).isEqualTo("enabled");
    }

    @Test
    void buildFailsWithoutModel() {
        assertThatThrownBy(() -> new MessageRequestBuilder().build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("model is required");
    }

    @Test
    void builderSetMessagesList() {
        ObjectNode msg1 = MAPPER.createObjectNode().put("role", "user").put("content", "Hi");
        ObjectNode msg2 = MAPPER.createObjectNode().put("role", "assistant").put("content", "Hello");

        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .messages(List.of(msg1, msg2))
                .build();

        assertThat(request.messages()).hasSize(2);
    }

    @Test
    void builderSetToolsList() {
        ObjectNode tool1 = MAPPER.createObjectNode().put("name", "tool1");
        ObjectNode tool2 = MAPPER.createObjectNode().put("name", "tool2");

        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .tools(List.of(tool1, tool2))
                .build();

        assertThat(request.tools()).hasSize(2);
    }

    @Test
    void builderSetBetasCollection() {
        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .betas(List.of("beta1", "beta2"))
                .build();

        assertThat(request.betas()).containsExactly("beta1", "beta2");
    }

    @Test
    void builderSetExtraBodyMap() {
        MessageRequest request = new MessageRequestBuilder()
                .model("claude-3-opus")
                .extraBody(Map.of("key1", "val1", "key2", "val2"))
                .build();

        assertThat(request.extraBody()).hasSize(2);
    }

    @Test
    void requestRejectsBlankModel() {
        assertThatThrownBy(() -> new MessageRequest("", List.of(), null, List.of(), 1024, null, null, List.of(), Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("model must not be null or blank");
    }

    @Test
    void requestRejectsNonPositiveMaxTokens() {
        assertThatThrownBy(() -> new MessageRequest("claude-3-opus", List.of(), null, List.of(), 0, null, null, List.of(), Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maxTokens must be positive");
    }

    @Test
    void requestHandlesNullCollections() {
        MessageRequest request = new MessageRequest("claude-3-opus", null, null, null, 1024, null, null, null, null);
        assertThat(request.messages()).isEmpty();
        assertThat(request.tools()).isEmpty();
        assertThat(request.betas()).isEmpty();
        assertThat(request.extraBody()).isEmpty();
    }

    @Test
    void getModelFromBuilder() {
        var builder = new MessageRequestBuilder().model("claude-3-sonnet");
        assertThat(builder.getModel()).isEqualTo("claude-3-sonnet");
    }

    @Test
    void getMaxTokensFromBuilder() {
        var builder = new MessageRequestBuilder().maxTokens(8192);
        assertThat(builder.getMaxTokens()).isEqualTo(8192);
    }
}
