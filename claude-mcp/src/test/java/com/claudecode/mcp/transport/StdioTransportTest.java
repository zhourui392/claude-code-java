package com.claudecode.mcp.transport;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StdioTransportTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void shouldStoreCommandAndArgs() {
        var transport = new StdioTransport("node", List.of("server.js"), Map.of("FOO", "bar"));

        assertThat(transport.getCommand()).isEqualTo("node");
        assertThat(transport.getArgs()).containsExactly("server.js");
        assertThat(transport.getEnv()).containsEntry("FOO", "bar");
    }

    @Test
    void shouldNotBeAliveBeforeStart() {
        var transport = new StdioTransport("cat", List.of(), Map.of());
        assertThat(transport.isAlive()).isFalse();
    }

    @Test
    void shouldStartProcess() throws IOException {
        // "cat" echoes stdin to stdout, so it's a good test process
        var transport = new StdioTransport("cat", List.of(), Map.of());
        try {
            transport.start();
            assertThat(transport.isAlive()).isTrue();
        } finally {
            transport.close();
        }
    }

    @Test
    void shouldSendAndReceiveViacat() throws IOException {
        // "cat" simply echoes its input back, so send a JSON line and read it back
        var transport = new StdioTransport("cat", List.of(), Map.of());
        try {
            transport.start();

            ObjectNode request = MAPPER.createObjectNode();
            request.put("jsonrpc", "2.0");
            request.put("id", 1);
            request.put("method", "test");

            JsonNode response = transport.sendRequest(request);

            assertThat(response.get("jsonrpc").asText()).isEqualTo("2.0");
            assertThat(response.get("id").asInt()).isEqualTo(1);
            assertThat(response.get("method").asText()).isEqualTo("test");
        } finally {
            transport.close();
        }
    }

    @Test
    void shouldCloseProcess() throws IOException {
        var transport = new StdioTransport("cat", List.of(), Map.of());
        transport.start();
        assertThat(transport.isAlive()).isTrue();

        transport.close();
        assertThat(transport.isAlive()).isFalse();
    }

    @Test
    void shouldThrowOnSendWhenNotStarted() {
        var transport = new StdioTransport("cat", List.of(), Map.of());
        ObjectNode request = MAPPER.createObjectNode();

        assertThatThrownBy(() -> transport.sendRequest(request))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("not running");
    }

    @Test
    void shouldHandleNullArgsAndEnv() {
        var transport = new StdioTransport("echo", null, null);

        assertThat(transport.getArgs()).isEmpty();
        assertThat(transport.getEnv()).isEmpty();
    }

    @Test
    void shouldThrowOnInvalidCommand() {
        var transport = new StdioTransport("nonexistent_command_xyz_12345", List.of(), Map.of());

        assertThatThrownBy(transport::start)
                .isInstanceOf(IOException.class);
    }

    @Test
    void shouldCloseSafelyWhenNotStarted() {
        var transport = new StdioTransport("cat", List.of(), Map.of());
        // Should not throw
        transport.close();
        assertThat(transport.isAlive()).isFalse();
    }
}
