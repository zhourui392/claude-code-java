package com.claudecode.mcp.tool;

import com.claudecode.core.permission.PermissionMode;
import com.claudecode.core.session.SessionId;
import com.claudecode.core.tool.ToolContext;

import java.util.UUID;
import com.claudecode.mcp.McpConnection;
import com.claudecode.mcp.McpConnection.McpToolDefinition;
import com.claudecode.mcp.McpException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
class McpToolAdapterTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Mock
    private McpConnection connection;

    private McpToolAdapter adapter;
    private JsonNode inputSchema;

    @BeforeEach
    void setUp() {
        inputSchema = MAPPER.createObjectNode()
                .put("type", "object")
                .<ObjectNode>set("properties", MAPPER.createObjectNode()
                        .set("path", MAPPER.createObjectNode().put("type", "string")));

        when(connection.getServerName()).thenReturn("filesystem");

        adapter = new McpToolAdapter(
                "filesystem", "read_file", "Read a file from disk", inputSchema, connection);
    }

    @Test
    void shouldHavePrefixedName() {
        assertThat(adapter.name()).isEqualTo("mcp__filesystem__read_file");
    }

    @Test
    void shouldReturnDescription() {
        ToolContext ctx = createToolContext();
        assertThat(adapter.description(ctx)).isEqualTo("Read a file from disk");
    }

    @Test
    void shouldReturnInputSchema() {
        assertThat(adapter.inputSchema()).isEqualTo(inputSchema);
    }

    @Test
    void shouldReturnEmptySchemaWhenNull() {
        var adapterNullSchema = new McpToolAdapter(
                "srv", "tool", "desc", null, connection);
        assertThat(adapterNullSchema.inputSchema()).isNotNull();
    }

    @Test
    void shouldParseInput() {
        ObjectNode raw = MAPPER.createObjectNode().put("path", "/tmp/test.txt");
        McpToolInput input = adapter.parseInput(raw);

        assertThat(input.serverName()).isEqualTo("filesystem");
        assertThat(input.toolName()).isEqualTo("read_file");
        assertThat(input.arguments()).isEqualTo(raw);
    }

    @Test
    void shouldExecuteSuccessfully() throws Exception {
        when(connection.isConnected()).thenReturn(true);
        JsonNode toolResult = MAPPER.readTree("""
                {"content":[{"type":"text","text":"file contents here"}]}
                """);
        when(connection.callTool(eq("read_file"), any(JsonNode.class)))
                .thenReturn(toolResult);

        McpToolInput input = new McpToolInput("filesystem", "read_file",
                MAPPER.createObjectNode().put("path", "/tmp/test.txt"));

        var result = adapter.execute(input, createToolContext(), progress -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data().isError()).isFalse();
        assertThat(result.data().result()).isEqualTo(toolResult);
    }

    @Test
    void shouldReturnErrorOnException() throws Exception {
        when(connection.callTool(eq("read_file"), any(JsonNode.class)))
                .thenThrow(new McpException("File not found"));

        McpToolInput input = new McpToolInput("filesystem", "read_file",
                MAPPER.createObjectNode().put("path", "/nonexistent"));

        var result = adapter.execute(input, createToolContext(), progress -> {});

        assertThat(result.isError()).isTrue();
        assertThat(result.data().isError()).isTrue();
        assertThat(result.data().result().get("error").asText()).contains("File not found");
    }

    @Test
    void shouldBeConcurrencySafe() {
        McpToolInput input = new McpToolInput("filesystem", "read_file", MAPPER.createObjectNode());
        assertThat(adapter.isConcurrencySafe(input)).isTrue();
    }

    @Test
    void shouldNotBeReadOnly() {
        McpToolInput input = new McpToolInput("filesystem", "read_file", MAPPER.createObjectNode());
        assertThat(adapter.isReadOnly(input)).isFalse();
    }

    @Test
    void shouldNotBeDestructive() {
        McpToolInput input = new McpToolInput("filesystem", "read_file", MAPPER.createObjectNode());
        assertThat(adapter.isDestructive(input)).isFalse();
    }

    @Test
    void shouldBeEnabledWhenConnected() {
        when(connection.isConnected()).thenReturn(true);
        assertThat(adapter.isEnabled()).isTrue();
    }

    @Test
    void shouldBeDisabledWhenDisconnected() {
        when(connection.isConnected()).thenReturn(false);
        assertThat(adapter.isEnabled()).isFalse();
    }

    @Test
    void shouldReturnActivityDescription() {
        McpToolInput input = new McpToolInput("filesystem", "read_file", MAPPER.createObjectNode());
        assertThat(adapter.getActivityDescription(input))
                .isPresent()
                .get().asString()
                .contains("read_file")
                .contains("filesystem");
    }

    @Test
    void shouldAdaptFromToolDefinition() {
        McpToolDefinition def = new McpToolDefinition("list_dir", "List directory contents", inputSchema);
        when(connection.getServerName()).thenReturn("fs-server");

        McpToolAdapter adapted = McpToolAdapter.adapt(def, connection);

        assertThat(adapted.name()).isEqualTo("mcp__fs-server__list_dir");
        assertThat(adapted.getToolName()).isEqualTo("list_dir");
        assertThat(adapted.getServerName()).isEqualTo("fs-server");
    }

    @Test
    void shouldReturnEmptyPrompt() {
        assertThat(adapter.prompt(createToolContext())).isEmpty();
    }

    private ToolContext createToolContext() {
        return new ToolContext(
                new SessionId(UUID.randomUUID()),
                "/tmp",
                "/tmp",
                PermissionMode.DEFAULT,
                new AtomicBoolean(false));
    }
}
