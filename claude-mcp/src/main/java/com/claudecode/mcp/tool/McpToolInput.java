package com.claudecode.mcp.tool;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Input for an MCP tool call.
 *
 * @param serverName the name of the MCP server hosting the tool
 * @param toolName   the tool name on the MCP server
 * @param arguments  the tool arguments as JSON
 */
public record McpToolInput(String serverName, String toolName, JsonNode arguments) {
}
