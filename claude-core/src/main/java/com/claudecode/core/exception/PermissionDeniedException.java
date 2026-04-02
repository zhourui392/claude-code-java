package com.claudecode.core.exception;

public final class PermissionDeniedException extends ClaudeException {

    private final String toolName;

    public PermissionDeniedException(String toolName, String message) {
        super(message);
        this.toolName = toolName;
    }

    public String toolName() {
        return toolName;
    }
}
