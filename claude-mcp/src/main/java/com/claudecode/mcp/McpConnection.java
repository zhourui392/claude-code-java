package com.claudecode.mcp;

import com.claudecode.mcp.transport.McpTransport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Represents a single MCP server connection.
 * Manages the lifecycle and communication with one MCP server.
 */
public class McpConnection implements AutoCloseable {

    private final String serverName;
    private final McpTransport transport;
    private final ObjectMapper objectMapper;
    private final AtomicInteger requestIdCounter = new AtomicInteger(1);

    private volatile ConnectionStatus status = ConnectionStatus.DISCONNECTED;
    private List<McpToolDefinition> availableTools = List.of();

    /**
     * Simple representation of an MCP tool definition discovered from the server.
     */
    public record McpToolDefinition(String name, String description, JsonNode inputSchema) {
    }

    public McpConnection(String serverName, McpTransport transport) {
        this.serverName = serverName;
        this.transport = transport;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Establishes the connection: starts transport, sends initialize, discovers tools.
     */
    public void connect() throws McpException {
        try {
            status = ConnectionStatus.CONNECTING;

            // Start the transport
            transport.start();

            // Send initialize request
            JsonNode initResponse = sendJsonRpc("initialize", objectMapper.createObjectNode()
                    .put("protocolVersion", "2024-11-05")
                    .<ObjectNode>set("capabilities", objectMapper.createObjectNode())
                    .set("clientInfo", objectMapper.createObjectNode()
                            .put("name", "claude-code-java")
                            .put("version", "0.1.0")));

            // Send initialized notification (no response expected for notifications,
            // but in our simple protocol we treat everything as request/response)
            // For a real implementation, notifications would be fire-and-forget.

            // Discover tools
            discoverTools();

            status = ConnectionStatus.CONNECTED;
        } catch (Exception e) {
            status = ConnectionStatus.ERROR;
            throw new McpException("Failed to connect to " + serverName, e);
        }
    }

    /**
     * Discovers available tools from the MCP server.
     */
    private void discoverTools() throws McpException {
        try {
            JsonNode response = sendJsonRpc("tools/list", objectMapper.createObjectNode());
            JsonNode result = response.get("result");
            if (result != null && result.has("tools")) {
                ArrayNode toolsArray = (ArrayNode) result.get("tools");
                List<McpToolDefinition> tools = new ArrayList<>();
                for (JsonNode toolNode : toolsArray) {
                    tools.add(new McpToolDefinition(
                            toolNode.get("name").asText(),
                            toolNode.has("description") ? toolNode.get("description").asText() : "",
                            toolNode.get("inputSchema")));
                }
                this.availableTools = Collections.unmodifiableList(tools);
            }
        } catch (IOException e) {
            throw new McpException("Failed to discover tools from " + serverName, e);
        }
    }

    /**
     * Calls an MCP tool and returns the result.
     */
    public JsonNode callTool(String toolName, JsonNode arguments) throws McpException {
        if (status != ConnectionStatus.CONNECTED) {
            throw new McpException("Not connected to " + serverName);
        }
        try {
            ObjectNode params = objectMapper.createObjectNode();
            params.put("name", toolName);
            params.set("arguments", arguments);

            JsonNode response = sendJsonRpc("tools/call", params);
            JsonNode result = response.get("result");
            if (result != null) {
                return result;
            }
            JsonNode error = response.get("error");
            if (error != null) {
                throw new McpException("Tool call error: " + error.toString());
            }
            return objectMapper.createObjectNode();
        } catch (IOException e) {
            throw new McpException("Tool call failed: " + toolName, e);
        }
    }

    /**
     * Sends a JSON-RPC request to the MCP server.
     */
    private JsonNode sendJsonRpc(String method, JsonNode params) throws IOException {
        ObjectNode request = objectMapper.createObjectNode();
        request.put("jsonrpc", "2.0");
        request.put("id", requestIdCounter.getAndIncrement());
        request.put("method", method);
        request.set("params", params);

        return transport.sendRequest(request);
    }

    /**
     * Disconnects from the MCP server.
     */
    public void disconnect() {
        transport.close();
        status = ConnectionStatus.DISCONNECTED;
        availableTools = List.of();
    }

    @Override
    public void close() {
        disconnect();
    }

    public ConnectionStatus getStatus() {
        return status;
    }

    public String getServerName() {
        return serverName;
    }

    public List<McpToolDefinition> getAvailableTools() {
        return availableTools;
    }

    public boolean isConnected() {
        return status == ConnectionStatus.CONNECTED;
    }
}
