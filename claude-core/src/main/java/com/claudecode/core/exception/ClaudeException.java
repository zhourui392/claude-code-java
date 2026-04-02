package com.claudecode.core.exception;

/**
 * Base sealed exception class for all Claude-related exceptions.
 */
public sealed class ClaudeException extends RuntimeException permits
        ApiException, ToolExecutionException, PermissionDeniedException,
        SessionException, ConfigException, CompactionException {

    public ClaudeException(String message) {
        super(message);
    }

    public ClaudeException(String message, Throwable cause) {
        super(message, cause);
    }
}
