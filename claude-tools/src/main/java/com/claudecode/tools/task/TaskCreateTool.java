package com.claudecode.tools.task;

import com.claudecode.core.tool.ToolCallProgress;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import com.claudecode.tools.AbstractTool;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Task creation tool (stub implementation).
 */
public class TaskCreateTool extends AbstractTool<JsonNode, String> {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public String name() {
        return "TaskCreate";
    }

    @Override
    public String description(ToolContext context) {
        return "Create a new task.";
    }

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");
        ObjectNode desc = properties.putObject("description");
        desc.put("type", "string");
        schema.putArray("required").add("description");
        return schema;
    }

    @Override
    public String prompt(ToolContext context) {
        return "Create a new task.";
    }

    @Override
    public JsonNode parseInput(JsonNode raw) {
        return raw;
    }

    @Override
    public ToolResult<String> execute(JsonNode input, ToolContext context,
                                       ToolCallProgress<String> onProgress) {
        String desc = input.has("description") ? input.get("description").asText() : "unnamed task";
        return ToolResult.success("Task created: " + desc);
    }
}
