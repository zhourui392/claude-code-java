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

            // Print tool input parameters
            tool.getActivityDescription(input).ifPresent(desc ->
                    out.println("\u001b[2m⏳ " + toolName + ": " + desc + "\u001b[0m"));
            printToolInput(toolName, rawInput);

            // Execute
            ToolCallProgress<Object> progress = p -> {};
            ToolResult<Object> result = tool.execute(input, toolContext, progress);

            // Convert result to string
            String content = resultToString(result.data(), tool.maxResultSizeChars());

            // Print tool result summary
            printToolResult(toolName, content, result.isError());

            return new ToolExecResult(toolUseId, toolName, content, result.isError());

        } catch (Exception e) {
            return new ToolExecResult(toolUseId, toolName,
                    "Error executing tool '" + toolName + "': " + e.getMessage(), true);
        }
    }

    private static final int TOOL_OUTPUT_PREVIEW_LINES = 8;
    private static final int TOOL_OUTPUT_MAX_LINE_WIDTH = 120;

    /**
     * Print a concise summary of tool input parameters.
     */
    private void printToolInput(String toolName, JsonNode rawInput) {
        if (rawInput == null || rawInput.isEmpty()) return;

        switch (toolName) {
            case "Bash" -> {
                String command = rawInput.has("command") ? rawInput.get("command").asText() : null;
                if (command != null) {
                    out.println("\u001b[2m  $ " + truncateLine(command, TOOL_OUTPUT_MAX_LINE_WIDTH) + "\u001b[0m");
                }
            }
            case "Read" -> {
                String path = rawInput.has("file_path") ? rawInput.get("file_path").asText() : null;
                if (path != null) out.println("\u001b[2m  " + path + "\u001b[0m");
            }
            case "Write" -> {
                String path = rawInput.has("file_path") ? rawInput.get("file_path").asText() : null;
                if (path != null) out.println("\u001b[2m  → " + path + "\u001b[0m");
            }
            case "Edit" -> {
                String path = rawInput.has("file_path") ? rawInput.get("file_path").asText() : null;
                if (path != null) out.println("\u001b[2m  ✎ " + path + "\u001b[0m");
            }
            case "Glob" -> {
                String pattern = rawInput.has("pattern") ? rawInput.get("pattern").asText() : null;
                if (pattern != null) out.println("\u001b[2m  " + pattern + "\u001b[0m");
            }
            case "Grep" -> {
                String pattern = rawInput.has("pattern") ? rawInput.get("pattern").asText() : null;
                if (pattern != null) out.println("\u001b[2m  /" + pattern + "/\u001b[0m");
            }
            default -> {
                // For unknown tools, show all fields compactly
                var fields = rawInput.fieldNames();
                StringBuilder sb = new StringBuilder();
                while (fields.hasNext()) {
                    String field = fields.next();
                    String value = rawInput.get(field).asText();
                    if (sb.length() > 0) sb.append(", ");
                    sb.append(field).append("=").append(truncateLine(value, 60));
                }
                if (sb.length() > 0) {
                    out.println("\u001b[2m  " + sb + "\u001b[0m");
                }
            }
        }
    }

    /**
     * Print a preview of the tool's output.
     */
    private void printToolResult(String toolName, String content, boolean isError) {
        if (content == null || content.isEmpty()) return;

        String color = isError ? "\u001b[31m" : "\u001b[2;32m";  // red for error, dim green for success
        String reset = "\u001b[0m";

        String[] lines = content.split("\n", TOOL_OUTPUT_PREVIEW_LINES + 1);
        int totalLines = content.split("\n").length;

        int displayCount = Math.min(lines.length, TOOL_OUTPUT_PREVIEW_LINES);
        for (int i = 0; i < displayCount; i++) {
            out.println(color + "  " + truncateLine(lines[i], TOOL_OUTPUT_MAX_LINE_WIDTH) + reset);
        }

        if (totalLines > TOOL_OUTPUT_PREVIEW_LINES) {
            out.println(color + "  ... (" + (totalLines - TOOL_OUTPUT_PREVIEW_LINES) + " more lines)" + reset);
        }
    }

    private static String truncateLine(String line, int maxWidth) {
        if (line == null) return "";
        if (line.length() <= maxWidth) return line;
        return line.substring(0, maxWidth - 3) + "...";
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
