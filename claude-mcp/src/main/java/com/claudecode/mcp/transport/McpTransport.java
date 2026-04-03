package com.claudecode.mcp.transport;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;

/**
 * Abstraction for MCP transport communication.
 * Handles sending JSON-RPC requests and receiving responses.
 */
public interface McpTransport extends AutoCloseable {

    /**
     * Starts the transport (e.g., launches subprocess, opens connection).
     */
    void start() throws IOException;

    /**
     * Sends a JSON-RPC request and returns the response.
     *
     * @param request the JSON-RPC request node
     * @return the JSON-RPC response node
     * @throws IOException if communication fails
     */
    JsonNode sendRequest(JsonNode request) throws IOException;

    /**
     * Returns whether the transport is alive and usable.
     */
    boolean isAlive();

    /**
     * Closes the transport and releases resources.
     */
    @Override
    void close();
}
