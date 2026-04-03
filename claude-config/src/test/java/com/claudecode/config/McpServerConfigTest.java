package com.claudecode.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class McpServerConfigTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void stdioTransport() {
        McpServerConfig cfg = new McpServerConfig(
                "stdio", "node", List.of("server.js"), Map.of("PORT", "3000"),
                null, null
        );

        assertThat(cfg.type()).isEqualTo("stdio");
        assertThat(cfg.command()).isEqualTo("node");
        assertThat(cfg.args()).containsExactly("server.js");
        assertThat(cfg.env()).containsEntry("PORT", "3000");
        assertThat(cfg.url()).isNull();
        assertThat(cfg.headers()).isEmpty();
    }

    @Test
    void sseTransport() {
        McpServerConfig cfg = new McpServerConfig(
                "sse", null, null, null,
                "http://localhost:8080", Map.of("Authorization", "Bearer token")
        );

        assertThat(cfg.type()).isEqualTo("sse");
        assertThat(cfg.command()).isNull();
        assertThat(cfg.args()).isEmpty();
        assertThat(cfg.env()).isEmpty();
        assertThat(cfg.url()).isEqualTo("http://localhost:8080");
        assertThat(cfg.headers()).containsEntry("Authorization", "Bearer token");
    }

    @Test
    void nullArgs_defaultsToEmptyList() {
        McpServerConfig cfg = new McpServerConfig("stdio", "cmd", null, null, null, null);
        assertThat(cfg.args()).isEmpty();
    }

    @Test
    void nullEnv_defaultsToEmptyMap() {
        McpServerConfig cfg = new McpServerConfig("stdio", "cmd", null, null, null, null);
        assertThat(cfg.env()).isEmpty();
    }

    @Test
    void nullHeaders_defaultsToEmptyMap() {
        McpServerConfig cfg = new McpServerConfig("sse", null, null, null, "http://x", null);
        assertThat(cfg.headers()).isEmpty();
    }

    @Test
    void argsAreImmutable() {
        McpServerConfig cfg = new McpServerConfig("stdio", "cmd", List.of("a"), null, null, null);
        assertThat(cfg.args()).isUnmodifiable();
    }

    @Test
    void envIsImmutable() {
        McpServerConfig cfg = new McpServerConfig("stdio", "cmd", null, Map.of("K", "V"), null, null);
        assertThat(cfg.env()).isUnmodifiable();
    }

    @Test
    void headersAreImmutable() {
        McpServerConfig cfg = new McpServerConfig("sse", null, null, null, "http://x", Map.of("H", "V"));
        assertThat(cfg.headers()).isUnmodifiable();
    }

    @Test
    void deserialize_stdioConfig() throws Exception {
        String json = """
                {
                  "type": "stdio",
                  "command": "python",
                  "args": ["-m", "server"],
                  "env": {"PYTHONPATH": "/usr/lib"}
                }
                """;
        McpServerConfig cfg = mapper.readValue(json, McpServerConfig.class);
        assertThat(cfg.type()).isEqualTo("stdio");
        assertThat(cfg.command()).isEqualTo("python");
        assertThat(cfg.args()).containsExactly("-m", "server");
        assertThat(cfg.env()).containsEntry("PYTHONPATH", "/usr/lib");
    }

    @Test
    void deserialize_sseConfig() throws Exception {
        String json = """
                {
                  "type": "sse",
                  "url": "https://api.example.com/mcp",
                  "headers": {"X-API-Key": "abc123"}
                }
                """;
        McpServerConfig cfg = mapper.readValue(json, McpServerConfig.class);
        assertThat(cfg.type()).isEqualTo("sse");
        assertThat(cfg.url()).isEqualTo("https://api.example.com/mcp");
        assertThat(cfg.headers()).containsEntry("X-API-Key", "abc123");
    }

    @Test
    void deserialize_ignoresUnknownFields() throws Exception {
        String json = """
                {"type": "stdio", "command": "x", "futureField": 42}
                """;
        McpServerConfig cfg = mapper.readValue(json, McpServerConfig.class);
        assertThat(cfg.type()).isEqualTo("stdio");
        assertThat(cfg.command()).isEqualTo("x");
    }

    @Test
    void deserialize_minimalConfig() throws Exception {
        String json = """
                {"type": "stdio"}
                """;
        McpServerConfig cfg = mapper.readValue(json, McpServerConfig.class);
        assertThat(cfg.type()).isEqualTo("stdio");
        assertThat(cfg.command()).isNull();
        assertThat(cfg.args()).isEmpty();
        assertThat(cfg.env()).isEmpty();
    }
}
