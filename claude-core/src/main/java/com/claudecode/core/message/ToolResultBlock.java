package com.claudecode.core.message;

import java.util.Objects;

public record ToolResultBlock(String toolUseId, String content, boolean isError) implements ContentBlock {

    public ToolResultBlock {
        Objects.requireNonNull(toolUseId, "toolUseId must not be null");
    }

    @Override
    public String type() {
        return "tool_result";
    }
}
