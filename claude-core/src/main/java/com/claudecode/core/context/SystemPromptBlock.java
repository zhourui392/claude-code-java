package com.claudecode.core.context;

public record SystemPromptBlock(
        String type,
        String content,
        int priority
) {
}
