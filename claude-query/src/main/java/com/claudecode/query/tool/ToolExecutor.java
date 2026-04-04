package com.claudecode.query.tool;

import com.claudecode.core.message.ContentBlock;
import com.claudecode.core.message.ToolUseBlock;
import com.claudecode.core.tool.Tool;
import com.claudecode.core.tool.ToolCallProgress;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolRegistry;
import com.claudecode.core.tool.ToolResult;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Dispatches tool_use blocks from the API to registered Tool implementations,
 * executes them, and returns results suitable for feeding back to the API.
 */
public class ToolExecutor {

    private final ToolRegistry toolRegistry;
    private final ToolContext toolContext;
    private final PrintStream out;

    public ToolExecutor(ToolRegistry toolRegistry, ToolContext toolContext, PrintStream out) {
        this.toolRegistry = toolRegistry;
        this.toolContext = toolContext;
        this.out = out;
    }

    /**
     * Execute all tool_use blocks found in the assistant message content.
     *
     * @param contentBlocks the content blocks from the assistant message
     * @return list of tool execution results (one per tool_use block)
     */
    public List<ToolExecResult> executeToolUseBlocks(List<ContentBlock> contentBlocks) {
        List<ToolExecResult> results = new ArrayList<>();

        for (ContentBlock block : contentBlocks) {
            if (block instanceof ToolUseBlock toolUse) {
                ToolExecResult result = executeSingleTool(toolUse);
                results.add(result);
            }
        }

        return results;
    }

    @SuppressWarnings("unchecked")
    private ToolExecResult executeSingleTool(ToolUseBlock toolUse) {
        String toolName = toolUse.name();
        String toolUseId = toolUse.id();
        JsonNode rawInput = toolUse.input();

        Optional<Tool<?, ?>> maybeTool = toolRegistry.findByName(toolName);
        if (maybeTool.isEmpty()) {
            return new ToolExecResult(toolUseId, toolName,
                    "Error: Unknown tool '" + toolName + "'", true);
        }

        Tool<Object, Object> tool = (Tool<Object, Object>) maybeTool.get();

        try {
            // Parse input
            Object input = tool.parseInput(rawInput);

            // Validate input
            var validation = tool.validateInput(input, toolContext);
            if (validation instanceof com.claudecode.core.tool.ValidationResult.Invalid invalid) {
                return new ToolExecResult(toolUseId, toolName,
                        "Validation error: " + invalid.message(), true);
            }

            // Print activity description
            tool.getActivityDescription(input).ifPresent(desc ->
                    out.println("\u001b[2m⏳ " + toolName + ": " + desc + "\u001b[0m"));

            // Execute
            ToolCallProgress<Object> progress = p -> {};
            ToolResult<Object> result = tool.execute(input, toolContext, progress);

            // Convert result to string
            String content = resultToString(result.data(), tool.maxResultSizeChars());

            return new ToolExecResult(toolUseId, toolName, content, result.isError());

        } catch (Exception e) {
            return new ToolExecResult(toolUseId, toolName,
                    "Error executing tool '" + toolName + "': " + e.getMessage(), true);
        }
    }

    private String resultToString(Object data, int maxChars) {
        if (data == null) {
            return "";
        }
        String str = data.toString();
        if (str.length() > maxChars) {
            return str.substring(0, maxChars) + "\n... [truncated, " + str.length() + " total chars]";
        }
        return str;
    }

    /**
     * Result of executing a single tool.
     */
    public record ToolExecResult(
            String toolUseId,
            String toolName,
            String content,
            boolean isError
    ) {}
}
