package com.claudecode.tools.agent;

import com.claudecode.core.tool.ToolCallProgress;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import com.claudecode.tools.AbstractTool;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Sub-agent execution tool (stub implementation).
 */
public class AgentTool extends AbstractTool<AgentInput, String> {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public String name() {
        return "Agent";
    }

    @Override
    public String description(ToolContext context) {
        return "Execute a skill within the main conversation.";
    }

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");

        ObjectNode prompt = properties.putObject("prompt");
        prompt.put("type", "string");
        prompt.put("description", "The prompt for the sub-agent");

        ObjectNode desc = properties.putObject("description");
        desc.put("type", "string");
        desc.put("description", "Description of what the agent should do");

        schema.putArray("required").add("prompt");
        return schema;
    }

    @Override
    public String prompt(ToolContext context) {
        return "Execute a skill within the main conversation.";
    }

    @Override
    public AgentInput parseInput(JsonNode raw) {
        return new AgentInput(
                raw.get("prompt").asText(),
                raw.has("description") ? raw.get("description").asText() : null
        );
    }

    @Override
    public ToolResult<String> execute(AgentInput input, ToolContext context,
                                       ToolCallProgress<String> onProgress) {
        // Stub: return description of what would happen
        return ToolResult.success(
                "Agent would execute with prompt: " + input.prompt()
                        + (input.description() != null ? " (" + input.description() + ")" : ""));
    }
}
