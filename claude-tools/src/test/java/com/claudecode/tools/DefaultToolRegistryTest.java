package com.claudecode.tools;

import com.claudecode.core.tool.Tool;
import com.claudecode.core.tool.ToolCallProgress;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultToolRegistryTest {

    private DefaultToolRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new DefaultToolRegistry();
    }

    @Test
    void registerAndFindByName() {
        Tool<?, ?> tool = createStubTool("TestTool");
        registry.register(tool);

        var found = registry.findByName("TestTool");
        assertThat(found).isPresent();
        assertThat(found.get().name()).isEqualTo("TestTool");
    }

    @Test
    void findByNameReturnsEmptyForUnknownTool() {
        var found = registry.findByName("NonExistent");
        assertThat(found).isEmpty();
    }

    @Test
    void getAllToolsReturnsAllRegistered() {
        registry.register(createStubTool("Tool1"));
        registry.register(createStubTool("Tool2"));
        registry.register(createStubTool("Tool3"));

        List<Tool<?, ?>> all = registry.getAllTools();
        assertThat(all).hasSize(3);
        assertThat(all).extracting(Tool::name)
                .containsExactly("Tool1", "Tool2", "Tool3");
    }

    @Test
    void duplicateRegistrationOverwritesPreviousTool() {
        Tool<?, ?> first = createStubTool("Dup");
        Tool<?, ?> second = createStubTool("Dup");
        registry.register(first);
        registry.register(second);

        List<Tool<?, ?>> all = registry.getAllTools();
        assertThat(all).hasSize(1);
        assertThat(all.get(0)).isSameAs(second);
    }

    @Test
    void findByAliasWorks() {
        Tool<?, ?> tool = createStubToolWithAlias("MainName", "AliasName");
        registry.register(tool);

        var found = registry.findByName("AliasName");
        assertThat(found).isPresent();
        assertThat(found.get().name()).isEqualTo("MainName");
    }

    private Tool<JsonNode, String> createStubTool(String name) {
        return new AbstractTool<>() {
            private static final ObjectMapper MAPPER = new ObjectMapper();

            @Override
            public String name() { return name; }

            @Override
            public String description(ToolContext context) { return "stub"; }

            @Override
            public JsonNode inputSchema() { return MAPPER.createObjectNode(); }

            @Override
            public String prompt(ToolContext context) { return "stub"; }

            @Override
            public JsonNode parseInput(JsonNode raw) { return raw; }

            @Override
            public ToolResult<String> execute(JsonNode input, ToolContext context,
                                               ToolCallProgress<String> onProgress) {
                return ToolResult.success("ok");
            }
        };
    }

    private Tool<JsonNode, String> createStubToolWithAlias(String name, String alias) {
        return new AbstractTool<>() {
            private static final ObjectMapper MAPPER = new ObjectMapper();

            @Override
            public String name() { return name; }

            @Override
            public List<String> aliases() { return List.of(alias); }

            @Override
            public String description(ToolContext context) { return "stub"; }

            @Override
            public JsonNode inputSchema() { return MAPPER.createObjectNode(); }

            @Override
            public String prompt(ToolContext context) { return "stub"; }

            @Override
            public JsonNode parseInput(JsonNode raw) { return raw; }

            @Override
            public ToolResult<String> execute(JsonNode input, ToolContext context,
                                               ToolCallProgress<String> onProgress) {
                return ToolResult.success("ok");
            }
        };
    }
}
