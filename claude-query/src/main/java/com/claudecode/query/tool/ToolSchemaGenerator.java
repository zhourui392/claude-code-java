package com.claudecode.query.tool;

import com.claudecode.core.tool.Tool;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolRegistry;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates the JSON tool definitions required by the Anthropic Messages API.
 * Converts registered Tool instances into the API's tools parameter format.
 */
public class ToolSchemaGenerator {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * Generate API tool definitions for all enabled tools in the registry.
     *
     * @param registry    the tool registry
     * @param toolContext context for generating descriptions
     * @return list of JSON tool definitions suitable for the API tools parameter
     */
    public static List<JsonNode> generateToolDefinitions(ToolRegistry registry, ToolContext toolContext) {
        List<JsonNode> toolDefs = new ArrayList<>();

        for (Tool<?, ?> tool : registry.getAllTools()) {
            if (!tool.isEnabled()) {
                continue;
            }
            toolDefs.add(toApiToolDefinition(tool, toolContext));
        }

        return toolDefs;
    }

    private static JsonNode toApiToolDefinition(Tool<?, ?> tool, ToolContext toolContext) {
        ObjectNode def = MAPPER.createObjectNode();
        def.put("name", tool.name());
        def.put("description", tool.description(toolContext));
        def.set("input_schema", tool.inputSchema());
        return def;
    }
}
