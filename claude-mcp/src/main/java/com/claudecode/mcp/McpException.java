package com.claudecode.mcp;

/**
 * Exception thrown by MCP operations.
 */
public class McpException extends Exception {

    public McpException(String message) {
        super(message);
    }

    public McpException(String message, Throwable cause) {
        super(message, cause);
    }
}
