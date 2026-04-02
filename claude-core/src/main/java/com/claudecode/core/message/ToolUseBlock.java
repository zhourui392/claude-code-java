package com.claudecode.core.message;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Objects;

public record ToolUseBlock(String id, String name, JsonNode input) implements ContentBlock {

    public ToolUseBlock {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(name, "name must not be null");
    }

    @Override
    public String type() {
        return "tool_use";
    }
}
