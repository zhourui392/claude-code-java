package com.claudecode.mcp.transport;

import com.claudecode.config.McpServerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransportFactoryTest {

    private TransportFactory factory;

    @BeforeEach
    void setUp() {
        factory = new TransportFactory();
    }

    @Test
    void shouldCreateStdioTransport() {
        var config = new McpServerConfig(
                "stdio", "node", List.of("server.js"), Map.of("KEY", "val"), null, null);

        McpTransport transport = factory.create(config);

        assertThat(transport).isInstanceOf(StdioTransport.class);
        StdioTransport stdio = (StdioTransport) transport;
        assertThat(stdio.getCommand()).isEqualTo("node");
        assertThat(stdio.getArgs()).containsExactly("server.js");
        assertThat(stdio.getEnv()).containsEntry("KEY", "val");
    }

    @Test
    void shouldDefaultToStdioWhenTypeIsNullButCommandPresent() {
        var config = new McpServerConfig(
                null, "python", List.of("-m", "mcp_server"), Map.of(), null, null);

        McpTransport transport = factory.create(config);

        assertThat(transport).isInstanceOf(StdioTransport.class);
    }

    @Test
    void shouldThrowForSseTransport() {
        var config = new McpServerConfig(
                "sse", null, null, null, "http://localhost:8080/sse", Map.of());

        assertThatThrownBy(() -> factory.create(config))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("SSE");
    }

    @Test
    void shouldThrowForHttpTransport() {
        var config = new McpServerConfig(
                "http", null, null, null, "http://localhost:8080", Map.of());

        assertThatThrownBy(() -> factory.create(config))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("HTTP");
    }

    @Test
    void shouldThrowForWebSocketTransport() {
        var config = new McpServerConfig(
                "websocket", null, null, null, "ws://localhost:8080", Map.of());

        assertThatThrownBy(() -> factory.create(config))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("WebSocket");
    }

    @Test
    void shouldThrowForUnknownType() {
        var config = new McpServerConfig(
                "grpc", null, null, null, null, null);

        assertThatThrownBy(() -> factory.create(config))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown transport type: grpc");
    }

    @Test
    void shouldThrowWhenNoTypeAndNoCommand() {
        var config = new McpServerConfig(
                null, null, null, null, null, null);

        assertThatThrownBy(() -> factory.create(config))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Cannot determine transport type");
    }

    @Test
    void shouldThrowForStdioWithBlankCommand() {
        var config = new McpServerConfig(
                "stdio", "  ", null, null, null, null);

        assertThatThrownBy(() -> factory.create(config))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("requires a command");
    }
}
