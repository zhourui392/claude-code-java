package com.claudecode.mcp;

import com.claudecode.config.McpServerConfig;
import com.claudecode.core.tool.Tool;
import com.claudecode.mcp.tool.McpToolAdapter;
import com.claudecode.mcp.tool.McpToolInput;
import com.claudecode.mcp.tool.McpToolOutput;
import com.claudecode.mcp.transport.McpTransport;
import com.claudecode.mcp.transport.TransportFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Manages all MCP server connections.
 * Handles initialization, tool discovery, and lifecycle management.
 */
public class McpManager implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(McpManager.class.getName());

    private final TransportFactory transportFactory;
    private final Map<String, McpConnection> connections = new ConcurrentHashMap<>();

    public McpManager() {
        this(new TransportFactory());
    }

    public McpManager(TransportFactory transportFactory) {
        this.transportFactory = transportFactory;
    }

    /**
     * Initializes connections to all configured MCP servers.
     * Failures for individual servers are logged but do not prevent other servers
     * from connecting.
     *
     * @param servers map of server name to server configuration
     */
    public void initialize(Map<String, McpServerConfig> servers) {
        if (servers == null || servers.isEmpty()) {
            return;
        }

        for (var entry : servers.entrySet()) {
            String name = entry.getKey();
            McpServerConfig config = entry.getValue();
            try {
                McpTransport transport = transportFactory.create(config);
                McpConnection connection = new McpConnection(name, transport);
                connection.connect();
                connections.put(name, connection);
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Failed to connect to MCP server: " + name, e);
                // Continue with other servers - don't block everything
            }
        }
    }

    /**
     * Returns all active connections.
     */
    public Map<String, McpConnection> getConnections() {
        return Collections.unmodifiableMap(connections);
    }

    /**
     * Returns all tools from all connected MCP servers, adapted to the Tool interface.
     */
    public List<Tool<McpToolInput, McpToolOutput>> getTools() {
        List<Tool<McpToolInput, McpToolOutput>> tools = new ArrayList<>();
        for (McpConnection connection : connections.values()) {
            if (connection.isConnected()) {
                for (McpConnection.McpToolDefinition def : connection.getAvailableTools()) {
                    tools.add(McpToolAdapter.adapt(def, connection));
                }
            }
        }
        return Collections.unmodifiableList(tools);
    }

    /**
     * Returns the connection status for all known servers.
     */
    public Map<String, ConnectionStatus> getConnectionStatuses() {
        var statuses = new ConcurrentHashMap<String, ConnectionStatus>();
        for (var entry : connections.entrySet()) {
            statuses.put(entry.getKey(), entry.getValue().getStatus());
        }
        return statuses;
    }

    /**
     * Shuts down all connections and clears state.
     */
    public void shutdown() {
        for (McpConnection connection : connections.values()) {
            try {
                connection.close();
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Error closing MCP connection: " + connection.getServerName(), e);
            }
        }
        connections.clear();
    }

    @Override
    public void close() {
        shutdown();
    }
}
