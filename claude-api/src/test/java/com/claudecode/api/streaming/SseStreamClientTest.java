package com.claudecode.api.streaming;

import com.claudecode.api.MessageRequest;
import com.claudecode.api.MessageRequestBuilder;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SseStreamClientTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void buildRequestBodyIncludesStreamFlag() {
        SseStreamClient client = new SseStreamClient();

        ObjectNode userMsg = MAPPER.createObjectNode();
        userMsg.put("role", "user");
        var content = userMsg.putArray("content");
        var text = content.addObject();
        text.put("type", "text");
        text.put("text", "Hello");

        MessageRequest request = new MessageRequestBuilder()
                .model("claude-sonnet-4-20250514")
                .addMessage(userMsg)
                .maxTokens(1024)
                .build();

        String body = client.buildRequestBody(request);

        assertThat(body).contains("\"stream\":true");
        assertThat(body).contains("\"model\":\"claude-sonnet-4-20250514\"");
        assertThat(body).contains("\"max_tokens\":1024");
        assertThat(body).contains("Hello");
    }

    @Test
    void buildRequestBodyIncludesSystemPrompt() {
        SseStreamClient client = new SseStreamClient();

        ObjectNode userMsg = MAPPER.createObjectNode();
        userMsg.put("role", "user");
        var content = userMsg.putArray("content");
        content.addObject().put("type", "text").put("text", "Hi");

        MessageRequest request = new MessageRequestBuilder()
                .model("claude-sonnet-4-20250514")
                .addMessage(userMsg)
                .systemPrompt("You are a helpful assistant.")
                .maxTokens(512)
                .build();

        String body = client.buildRequestBody(request);

        assertThat(body).contains("\"system\":\"You are a helpful assistant.\"");
    }

    @Test
    void buildRequestBodyOmitsSystemPromptWhenNull() {
        SseStreamClient client = new SseStreamClient();

        ObjectNode userMsg = MAPPER.createObjectNode();
        userMsg.put("role", "user");
        userMsg.putArray("content").addObject().put("type", "text").put("text", "Hi");

        MessageRequest request = new MessageRequestBuilder()
                .model("claude-sonnet-4-20250514")
                .addMessage(userMsg)
                .maxTokens(512)
                .build();

        String body = client.buildRequestBody(request);

        assertThat(body).doesNotContain("\"system\"");
    }

    @Test
    void buildRequestBodyIncludesTools() {
        SseStreamClient client = new SseStreamClient();

        ObjectNode userMsg = MAPPER.createObjectNode();
        userMsg.put("role", "user");
        userMsg.putArray("content").addObject().put("type", "text").put("text", "Hi");

        ObjectNode tool = MAPPER.createObjectNode();
        tool.put("name", "read_file");
        tool.put("description", "Read a file");
        tool.putObject("input_schema").put("type", "object");

        MessageRequest request = new MessageRequestBuilder()
                .model("claude-sonnet-4-20250514")
                .addMessage(userMsg)
                .addTool(tool)
                .maxTokens(512)
                .build();

        String body = client.buildRequestBody(request);

        assertThat(body).contains("\"tools\"");
        assertThat(body).contains("\"read_file\"");
    }
}
