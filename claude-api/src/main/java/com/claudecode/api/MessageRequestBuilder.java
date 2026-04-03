package com.claudecode.api;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.*;

/**
 * Builder for constructing MessageRequest instances.
 */
public class MessageRequestBuilder {

    private String model;
    private List<JsonNode> messages = new ArrayList<>();
    private String systemPrompt;
    private List<JsonNode> tools = new ArrayList<>();
    private int maxTokens = 16384;
    private JsonNode thinking;
    private String speed;
    private final Set<String> betas = new LinkedHashSet<>();
    private final Map<String, Object> extraBody = new HashMap<>();

    public MessageRequestBuilder model(String model) {
        this.model = model;
        return this;
    }

    public MessageRequestBuilder messages(List<JsonNode> messages) {
        this.messages = messages != null ? new ArrayList<>(messages) : new ArrayList<>();
        return this;
    }

    public MessageRequestBuilder addMessage(JsonNode message) {
        this.messages.add(message);
        return this;
    }

    public MessageRequestBuilder systemPrompt(String systemPrompt) {
        this.systemPrompt = systemPrompt;
        return this;
    }

    public MessageRequestBuilder tools(List<JsonNode> tools) {
        this.tools = tools != null ? new ArrayList<>(tools) : new ArrayList<>();
        return this;
    }

    public MessageRequestBuilder addTool(JsonNode tool) {
        this.tools.add(tool);
        return this;
    }

    public MessageRequestBuilder maxTokens(int maxTokens) {
        this.maxTokens = maxTokens;
        return this;
    }

    public MessageRequestBuilder thinking(JsonNode thinking) {
        this.thinking = thinking;
        return this;
    }

    public MessageRequestBuilder speed(String speed) {
        this.speed = speed;
        return this;
    }

    public MessageRequestBuilder addBeta(String beta) {
        this.betas.add(beta);
        return this;
    }

    public MessageRequestBuilder betas(Collection<String> betas) {
        this.betas.clear();
        if (betas != null) {
            this.betas.addAll(betas);
        }
        return this;
    }

    public MessageRequestBuilder extraBody(String key, Object value) {
        this.extraBody.put(key, value);
        return this;
    }

    public MessageRequestBuilder extraBody(Map<String, Object> extraBody) {
        this.extraBody.clear();
        if (extraBody != null) {
            this.extraBody.putAll(extraBody);
        }
        return this;
    }

    /**
     * Build the MessageRequest. Validates required fields.
     */
    public MessageRequest build() {
        if (model == null || model.isBlank()) {
            throw new IllegalStateException("model is required");
        }
        return new MessageRequest(
                model,
                List.copyOf(messages),
                systemPrompt,
                List.copyOf(tools),
                maxTokens,
                thinking,
                speed,
                List.copyOf(betas),
                Map.copyOf(extraBody)
        );
    }

    /**
     * Returns the current model set on this builder.
     */
    public String getModel() {
        return model;
    }

    /**
     * Returns the current maxTokens set on this builder.
     */
    public int getMaxTokens() {
        return maxTokens;
    }
}
