package com.claudecode.mcp.tool;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Output from an MCP tool call.
 *
 * @param result  the result JSON (may be null if isError is true)
 * @param isError whether the tool call resulted in an error
 */
public record McpToolOutput(JsonNode result, boolean isError) {

    /**
     * Creates a successful output.
     */
    public static McpToolOutput success(JsonNode result) {
        return new McpToolOutput(result, false);
    }

    /**
     * Creates an error output.
     */
    public static McpToolOutput error(JsonNode errorResult) {
        return new McpToolOutput(errorResult, true);
    }
}
