package com.claudecode.api;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

/**
 * Immutable API request parameters for a message API call.
 */
public record MessageRequest(
        String model,
        List<JsonNode> messages,
        String systemPrompt,
        List<JsonNode> tools,
        int maxTokens,
        JsonNode thinking,
        String speed,
        List<String> betas,
        Map<String, Object> extraBody
) {
    public MessageRequest {
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("model must not be null or blank");
        }
        if (maxTokens <= 0) {
            throw new IllegalArgumentException("maxTokens must be positive");
        }
        messages = messages == null ? List.of() : List.copyOf(messages);
        tools = tools == null ? List.of() : List.copyOf(tools);
        betas = betas == null ? List.of() : List.copyOf(betas);
        extraBody = extraBody == null ? Map.of() : Map.copyOf(extraBody);
    }
}
