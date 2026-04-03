package com.claudecode.tools.agent;

/**
 * Input record for AgentTool.
 */
public record AgentInput(
        String prompt,
        String description
) {
    public AgentInput {
        if (prompt == null || prompt.isBlank()) {
            throw new IllegalArgumentException("prompt must not be null or blank");
        }
    }
}
