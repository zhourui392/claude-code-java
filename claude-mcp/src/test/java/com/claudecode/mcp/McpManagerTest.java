package com.claudecode.mcp;

import com.claudecode.config.McpServerConfig;
import com.claudecode.mcp.transport.McpTransport;
import com.claudecode.mcp.transport.TransportFactory;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class McpManagerTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Mock
    private TransportFactory transportFactory;

    @Mock
    private McpTransport transport;

    private McpManager manager;

    @BeforeEach
    void setUp() {
        manager = new McpManager(transportFactory);
    }

    @Test
    void shouldInitializeWithNoServers() {
        manager.initialize(Map.of());

        assertThat(manager.getConnections()).isEmpty();
        assertThat(manager.getTools()).isEmpty();
    }

    @Test
    void shouldInitializeWithNullServers() {
        manager.initialize(null);

        assertThat(manager.getConnections()).isEmpty();
    }

    @Test
    void shouldInitializeAndConnectToServer() throws Exception {
        when(transportFactory.create(any())).thenReturn(transport);
        mockSuccessfulConnection();

        var servers = Map.of("test-server",
                new McpServerConfig("stdio", "node", List.of("server.js"), Map.of(), null, null));

        manager.initialize(servers);

        assertThat(manager.getConnections()).hasSize(1);
        assertThat(manager.getConnections()).containsKey("test-server");
        assertThat(manager.getConnections().get("test-server").isConnected()).isTrue();
    }

    @Test
    void shouldContinueWhenOneServerFails() throws Exception {
        McpTransport goodTransport = mock(McpTransport.class);
        McpTransport badTransport = mock(McpTransport.class);

        // Bad transport throws on start
        doThrow(new IOException("Connection refused")).when(badTransport).start();

        // Good transport works
        JsonNode initResponse = MAPPER.readTree("""
                {"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2024-11-05","capabilities":{},"serverInfo":{"name":"t","version":"1"}}}
                """);
        JsonNode toolsResponse = MAPPER.readTree("""
                {"jsonrpc":"2.0","id":2,"result":{"tools":[]}}
                """);
        when(goodTransport.sendRequest(any(JsonNode.class)))
                .thenReturn(initResponse)
                .thenReturn(toolsResponse);

        // First call returns bad, second returns good
        var badConfig = new McpServerConfig("stdio", "bad", List.of(), Map.of(), null, null);
        var goodConfig = new McpServerConfig("stdio", "good", List.of(), Map.of(), null, null);
        when(transportFactory.create(badConfig)).thenReturn(badTransport);
        when(transportFactory.create(goodConfig)).thenReturn(goodTransport);

        var servers = new LinkedHashMap<String, McpServerConfig>();
        servers.put("bad-server", badConfig);
        servers.put("good-server", goodConfig);

        manager.initialize(servers);

        // Only the good server should be connected
        assertThat(manager.getConnections()).hasSize(1);
        assertThat(manager.getConnections()).containsKey("good-server");
    }

    @Test
    void shouldReturnToolsFromConnectedServers() throws Exception {
        when(transportFactory.create(any())).thenReturn(transport);

        JsonNode initResponse = MAPPER.readTree("""
                {"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2024-11-05","capabilities":{},"serverInfo":{"name":"t","version":"1"}}}
                """);
        JsonNode toolsResponse = MAPPER.readTree("""
                {"jsonrpc":"2.0","id":2,"result":{"tools":[
                    {"name":"read","description":"Read file","inputSchema":{"type":"object"}},
                    {"name":"write","description":"Write file","inputSchema":{"type":"object"}}
                ]}}
                """);
        when(transport.sendRequest(any(JsonNode.class)))
                .thenReturn(initResponse)
                .thenReturn(toolsResponse);

        var servers = Map.of("fs",
                new McpServerConfig("stdio", "node", List.of(), Map.of(), null, null));

        manager.initialize(servers);

        var tools = manager.getTools();
        assertThat(tools).hasSize(2);
        assertThat(tools.get(0).name()).isEqualTo("mcp__fs__read");
        assertThat(tools.get(1).name()).isEqualTo("mcp__fs__write");
    }

    @Test
    void shouldReturnConnectionStatuses() throws Exception {
        when(transportFactory.create(any())).thenReturn(transport);
        mockSuccessfulConnection();

        var servers = Map.of("server1",
                new McpServerConfig("stdio", "cmd", List.of(), Map.of(), null, null));

        manager.initialize(servers);

        var statuses = manager.getConnectionStatuses();
        assertThat(statuses).containsEntry("server1", ConnectionStatus.CONNECTED);
    }

    @Test
    void shouldShutdownAllConnections() throws Exception {
        when(transportFactory.create(any())).thenReturn(transport);
        mockSuccessfulConnection();

        var servers = Map.of("server1",
                new McpServerConfig("stdio", "cmd", List.of(), Map.of(), null, null));

        manager.initialize(servers);
        assertThat(manager.getConnections()).hasSize(1);

        manager.shutdown();

        assertThat(manager.getConnections()).isEmpty();
        verify(transport).close();
    }

    @Test
    void shouldShutdownViaClose() throws Exception {
        when(transportFactory.create(any())).thenReturn(transport);
        mockSuccessfulConnection();

        var servers = Map.of("server1",
                new McpServerConfig("stdio", "cmd", List.of(), Map.of(), null, null));

        manager.initialize(servers);

        manager.close();

        assertThat(manager.getConnections()).isEmpty();
    }

    private void mockSuccessfulConnection() throws IOException {
        JsonNode initResponse;
        JsonNode toolsResponse;
        try {
            initResponse = MAPPER.readTree("""
                    {"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2024-11-05","capabilities":{},"serverInfo":{"name":"t","version":"1"}}}
                    """);
            toolsResponse = MAPPER.readTree("""
                    {"jsonrpc":"2.0","id":2,"result":{"tools":[]}}
                    """);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        when(transport.sendRequest(any(JsonNode.class)))
                .thenReturn(initResponse)
                .thenReturn(toolsResponse);
    }
}
