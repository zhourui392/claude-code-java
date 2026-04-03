package com.claudecode.mcp.tool;

import com.claudecode.core.permission.PermissionContext;
import com.claudecode.core.permission.PermissionResult;
import com.claudecode.core.tool.Tool;
import com.claudecode.core.tool.ToolCallProgress;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import com.claudecode.core.tool.ValidationResult;
import com.claudecode.mcp.McpConnection;
import com.claudecode.mcp.McpException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Adapts an MCP tool definition into the unified Tool interface.
 * Delegates execution to the MCP connection.
 */
public class McpToolAdapter implements Tool<McpToolInput, McpToolOutput> {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final String serverName;
    private final String toolName;
    private final String description;
    private final JsonNode inputSchema;
    private final McpConnection connection;

    public McpToolAdapter(
            String serverName,
            String toolName,
            String description,
            JsonNode inputSchema,
            McpConnection connection) {
        this.serverName = serverName;
        this.toolName = toolName;
        this.description = description;
        this.inputSchema = inputSchema;
        this.connection = connection;
    }

    /**
     * Creates an McpToolAdapter from an MCP tool definition and connection.
     */
    public static McpToolAdapter adapt(
            McpConnection.McpToolDefinition def,
            McpConnection connection) {
        return new McpToolAdapter(
                connection.getServerName(),
                def.name(),
                def.description(),
                def.inputSchema(),
                connection);
    }

    @Override
    public String name() {
        return "mcp__" + serverName + "__" + toolName;
    }

    @Override
    public List<String> aliases() {
        return List.of();
    }

    @Override
    public String description(ToolContext context) {
        return description;
    }

    @Override
    public JsonNode inputSchema() {
        return inputSchema != null ? inputSchema : OBJECT_MAPPER.createObjectNode();
    }

    @Override
    public String prompt(ToolContext context) {
        return "";
    }

    @Override
    public McpToolInput parseInput(JsonNode rawInput) {
        return new McpToolInput(serverName, toolName, rawInput);
    }

    @Override
    public ToolResult<McpToolOutput> execute(
            McpToolInput input,
            ToolContext context,
            ToolCallProgress<McpToolOutput> onProgress) {
        try {
            JsonNode result = connection.callTool(input.toolName(), input.arguments());
            return ToolResult.success(McpToolOutput.success(result));
        } catch (McpException e) {
            ObjectNode errorNode = OBJECT_MAPPER.createObjectNode();
            errorNode.put("error", e.getMessage());
            return ToolResult.error(McpToolOutput.error(errorNode));
        }
    }

    @Override
    public ValidationResult validateInput(McpToolInput input, ToolContext context) {
        return ValidationResult.valid();
    }

    @Override
    public PermissionResult checkPermission(McpToolInput input, PermissionContext context) {
        return PermissionResult.allow();
    }

    @Override
    public Predicate<String> permissionMatcher(McpToolInput input) {
        return pattern -> name().equals(pattern);
    }

    @Override
    public boolean isEnabled() {
        return connection.isConnected();
    }

    @Override
    public boolean isReadOnly(McpToolInput input) {
        return false;
    }

    @Override
    public boolean isConcurrencySafe(McpToolInput input) {
        return true;
    }

    @Override
    public boolean isDestructive(McpToolInput input) {
        return false;
    }

    @Override
    public Optional<String> getPath(McpToolInput input) {
        return Optional.empty();
    }

    @Override
    public Optional<String> getActivityDescription(McpToolInput input) {
        return Optional.of("Calling MCP tool " + toolName + " on " + serverName);
    }

    /**
     * Returns the raw MCP tool name (without server prefix).
     */
    public String getToolName() {
        return toolName;
    }

    /**
     * Returns the server name this tool belongs to.
     */
    public String getServerName() {
        return serverName;
    }
}
