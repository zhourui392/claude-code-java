package com.claudecode.tools.task;

import com.claudecode.core.tool.ToolCallProgress;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import com.claudecode.tools.AbstractTool;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Task update tool (stub implementation).
 */
public class TaskUpdateTool extends AbstractTool<JsonNode, String> {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public String name() {
        return "TaskUpdate";
    }

    @Override
    public String description(ToolContext context) {
        return "Update an existing task.";
    }

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");
        ObjectNode id = properties.putObject("task_id");
        id.put("type", "string");
        ObjectNode status = properties.putObject("status");
        status.put("type", "string");
        schema.putArray("required").add("task_id");
        return schema;
    }

    @Override
    public String prompt(ToolContext context) {
        return "Update an existing task.";
    }

    @Override
    public JsonNode parseInput(JsonNode raw) {
        return raw;
    }

    @Override
    public ToolResult<String> execute(JsonNode input, ToolContext context,
                                       ToolCallProgress<String> onProgress) {
        String taskId = input.has("task_id") ? input.get("task_id").asText() : "unknown";
        return ToolResult.success("Task " + taskId + " updated (stub)");
    }
}
