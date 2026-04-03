package com.claudecode.mcp;

import com.claudecode.mcp.transport.McpTransport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class McpConnectionTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Mock
    private McpTransport transport;

    private McpConnection connection;

    @BeforeEach
    void setUp() {
        connection = new McpConnection("test-server", transport);
    }

    @Test
    void shouldStartDisconnected() {
        assertThat(connection.getStatus()).isEqualTo(ConnectionStatus.DISCONNECTED);
        assertThat(connection.isConnected()).isFalse();
        assertThat(connection.getAvailableTools()).isEmpty();
    }

    @Test
    void shouldReturnServerName() {
        assertThat(connection.getServerName()).isEqualTo("test-server");
    }

    @Test
    void shouldConnectSuccessfully() throws Exception {
        // Mock initialize response
        JsonNode initResponse = MAPPER.readTree("""
                {
                    "jsonrpc": "2.0",
                    "id": 1,
                    "result": {
                        "protocolVersion": "2024-11-05",
                        "capabilities": {"tools": {}},
                        "serverInfo": {"name": "test", "version": "1.0"}
                    }
                }
                """);

        // Mock tools/list response
        JsonNode toolsResponse = MAPPER.readTree("""
                {
                    "jsonrpc": "2.0",
                    "id": 2,
                    "result": {
                        "tools": [
                            {
                                "name": "read_file",
                                "description": "Read a file",
                                "inputSchema": {
                                    "type": "object",
                                    "properties": {
                                        "path": {"type": "string"}
                                    }
                                }
                            },
                            {
                                "name": "write_file",
                                "description": "Write a file",
                                "inputSchema": {
                                    "type": "object",
                                    "properties": {
                                        "path": {"type": "string"},
                                        "content": {"type": "string"}
                                    }
                                }
                            }
                        ]
                    }
                }
                """);

        when(transport.sendRequest(any(JsonNode.class)))
                .thenReturn(initResponse)
                .thenReturn(toolsResponse);

        connection.connect();

        assertThat(connection.getStatus()).isEqualTo(ConnectionStatus.CONNECTED);
        assertThat(connection.isConnected()).isTrue();
        assertThat(connection.getAvailableTools()).hasSize(2);
        assertThat(connection.getAvailableTools().get(0).name()).isEqualTo("read_file");
        assertThat(connection.getAvailableTools().get(1).name()).isEqualTo("write_file");

        verify(transport).start();
        verify(transport, times(2)).sendRequest(any(JsonNode.class));
    }

    @Test
    void shouldTransitionToErrorOnFailedConnect() throws Exception {
        doThrow(new IOException("Connection refused")).when(transport).start();

        assertThatThrownBy(() -> connection.connect())
                .isInstanceOf(McpException.class)
                .hasMessageContaining("Failed to connect to test-server");

        assertThat(connection.getStatus()).isEqualTo(ConnectionStatus.ERROR);
        assertThat(connection.isConnected()).isFalse();
    }

    @Test
    void shouldTransitionToErrorOnBadResponse() throws Exception {
        when(transport.sendRequest(any(JsonNode.class)))
                .thenThrow(new IOException("Broken pipe"));

        assertThatThrownBy(() -> connection.connect())
                .isInstanceOf(McpException.class);

        assertThat(connection.getStatus()).isEqualTo(ConnectionStatus.ERROR);
    }

    @Test
    void shouldDisconnect() throws Exception {
        // First connect
        JsonNode initResponse = MAPPER.readTree("""
                {"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2024-11-05","capabilities":{},"serverInfo":{"name":"t","version":"1"}}}
                """);
        JsonNode toolsResponse = MAPPER.readTree("""
                {"jsonrpc":"2.0","id":2,"result":{"tools":[]}}
                """);
        when(transport.sendRequest(any(JsonNode.class)))
                .thenReturn(initResponse)
                .thenReturn(toolsResponse);

        connection.connect();
        assertThat(connection.isConnected()).isTrue();

        connection.disconnect();

        assertThat(connection.getStatus()).isEqualTo(ConnectionStatus.DISCONNECTED);
        assertThat(connection.isConnected()).isFalse();
        assertThat(connection.getAvailableTools()).isEmpty();
        verify(transport).close();
    }

    @Test
    void shouldCallToolSuccessfully() throws Exception {
        // Connect first
        JsonNode initResponse = MAPPER.readTree("""
                {"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2024-11-05","capabilities":{},"serverInfo":{"name":"t","version":"1"}}}
                """);
        JsonNode toolsResponse = MAPPER.readTree("""
                {"jsonrpc":"2.0","id":2,"result":{"tools":[{"name":"echo","description":"Echo","inputSchema":{"type":"object"}}]}}
                """);
        when(transport.sendRequest(any(JsonNode.class)))
                .thenReturn(initResponse)
                .thenReturn(toolsResponse);
        connection.connect();

        // Now set up tool call response
        JsonNode toolCallResponse = MAPPER.readTree("""
                {"jsonrpc":"2.0","id":3,"result":{"content":[{"type":"text","text":"hello"}]}}
                """);
        when(transport.sendRequest(any(JsonNode.class)))
                .thenReturn(toolCallResponse);

        ObjectNode args = MAPPER.createObjectNode().put("message", "hello");
        JsonNode result = connection.callTool("echo", args);

        assertThat(result).isNotNull();
        assertThat(result.has("content")).isTrue();
    }

    @Test
    void shouldThrowWhenCallingToolWhileDisconnected() {
        ObjectNode args = MAPPER.createObjectNode();
        assertThatThrownBy(() -> connection.callTool("echo", args))
                .isInstanceOf(McpException.class)
                .hasMessageContaining("Not connected");
    }

    @Test
    void shouldDiscoverToolsWithEmptyList() throws Exception {
        JsonNode initResponse = MAPPER.readTree("""
                {"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2024-11-05","capabilities":{},"serverInfo":{"name":"t","version":"1"}}}
                """);
        JsonNode toolsResponse = MAPPER.readTree("""
                {"jsonrpc":"2.0","id":2,"result":{"tools":[]}}
                """);
        when(transport.sendRequest(any(JsonNode.class)))
                .thenReturn(initResponse)
                .thenReturn(toolsResponse);

        connection.connect();

        assertThat(connection.isConnected()).isTrue();
        assertThat(connection.getAvailableTools()).isEmpty();
    }

    @Test
    void closeCallsDisconnect() throws Exception {
        connection.close();

        verify(transport).close();
        assertThat(connection.getStatus()).isEqualTo(ConnectionStatus.DISCONNECTED);
    }
}
