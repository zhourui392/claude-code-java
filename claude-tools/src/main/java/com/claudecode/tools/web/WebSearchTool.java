package com.claudecode.tools.web;

import com.claudecode.core.tool.ToolCallProgress;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import com.claudecode.tools.AbstractTool;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Web search tool (stub implementation).
 */
public class WebSearchTool extends AbstractTool<JsonNode, String> {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public String name() {
        return "WebSearch";
    }

    @Override
    public String description(ToolContext context) {
        return "Search the web.";
    }

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");
        ObjectNode query = properties.putObject("query");
        query.put("type", "string");
        schema.putArray("required").add("query");
        return schema;
    }

    @Override
    public String prompt(ToolContext context) {
        return "Search the web.";
    }

    @Override
    public boolean isReadOnly(JsonNode input) {
        return true;
    }

    @Override
    public JsonNode parseInput(JsonNode raw) {
        return raw;
    }

    @Override
    public ToolResult<String> execute(JsonNode input, ToolContext context,
                                       ToolCallProgress<String> onProgress) {
        String query = input.has("query") ? input.get("query").asText() : "unknown";
        return ToolResult.success("WebSearch stub: would search for \"" + query + "\"");
    }
}
