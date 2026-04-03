package com.claudecode.mcp.transport;

import com.claudecode.config.McpServerConfig;

/**
 * Factory for creating McpTransport instances based on server configuration.
 */
public class TransportFactory {

    /**
     * Creates a transport instance for the given server configuration.
     *
     * @param config the MCP server configuration
     * @return a new McpTransport instance (not yet started)
     * @throws IllegalArgumentException if the transport type is unsupported
     */
    public McpTransport create(McpServerConfig config) {
        String type = config.type();
        if (type == null) {
            // Default to stdio if command is present
            if (config.command() != null) {
                type = "stdio";
            } else {
                throw new IllegalArgumentException(
                        "Cannot determine transport type: no type specified and no command present");
            }
        }

        return switch (type) {
            case "stdio" -> createStdio(config);
            case "sse" -> throw new UnsupportedOperationException(
                    "SSE transport is not yet implemented");
            case "http" -> throw new UnsupportedOperationException(
                    "HTTP transport is not yet implemented");
            case "websocket", "ws" -> throw new UnsupportedOperationException(
                    "WebSocket transport is not yet implemented");
            default -> throw new IllegalArgumentException(
                    "Unknown transport type: " + type);
        };
    }

    private StdioTransport createStdio(McpServerConfig config) {
        if (config.command() == null || config.command().isBlank()) {
            throw new IllegalArgumentException(
                    "stdio transport requires a command");
        }
        return new StdioTransport(config.command(), config.args(), config.env());
    }
}
