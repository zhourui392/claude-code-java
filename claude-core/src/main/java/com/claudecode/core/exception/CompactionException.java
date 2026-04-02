package com.claudecode.core.exception;

public final class CompactionException extends ClaudeException {

    public CompactionException(String message) {
        super(message);
    }

    public CompactionException(String message, Throwable cause) {
        super(message, cause);
    }
}
