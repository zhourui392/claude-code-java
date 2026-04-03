package com.claudecode.tools.web;

import com.claudecode.core.tool.ToolCallProgress;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import com.claudecode.tools.AbstractTool;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * URL fetch tool (stub implementation).
 */
public class WebFetchTool extends AbstractTool<JsonNode, String> {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public String name() {
        return "WebFetch";
    }

    @Override
    public String description(ToolContext context) {
        return "Fetch content from a URL.";
    }

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");
        ObjectNode url = properties.putObject("url");
        url.put("type", "string");
        schema.putArray("required").add("url");
        return schema;
    }

    @Override
    public String prompt(ToolContext context) {
        return "Fetch content from a URL.";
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
        String url = input.has("url") ? input.get("url").asText() : "unknown";
        return ToolResult.success("WebFetch stub: would fetch " + url);
    }
}
