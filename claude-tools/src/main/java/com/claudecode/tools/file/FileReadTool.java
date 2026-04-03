package com.claudecode.tools.file;

import com.claudecode.core.tool.ToolCallProgress;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import com.claudecode.core.tool.ValidationResult;
import com.claudecode.tools.AbstractTool;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Reads files with optional offset and limit, outputting content with line numbers.
 */
public class FileReadTool extends AbstractTool<FileReadInput, String> {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int DEFAULT_LINE_LIMIT = 2000;
    private static final Set<String> BLOCKED_PATHS = Set.of(
            "/dev/zero", "/dev/random", "/dev/urandom",
            "/dev/stdin", "/dev/stdout", "/dev/stderr"
    );

    @Override
    public String name() {
        return "Read";
    }

    @Override
    public String description(ToolContext context) {
        return "Reads a file from the local filesystem.";
    }

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");

        ObjectNode filePath = properties.putObject("file_path");
        filePath.put("type", "string");
        filePath.put("description", "The absolute path to the file to read");

        ObjectNode offset = properties.putObject("offset");
        offset.put("type", "integer");
        offset.put("description", "Line number to start reading from (0-based)");

        ObjectNode limit = properties.putObject("limit");
        limit.put("type", "integer");
        limit.put("description", "Number of lines to read");

        schema.putArray("required").add("file_path");
        return schema;
    }

    @Override
    public String prompt(ToolContext context) {
        return "Reads a file from the local filesystem.";
    }

    @Override
    public boolean isReadOnly(FileReadInput input) {
        return true;
    }

    @Override
    public boolean isConcurrencySafe(FileReadInput input) {
        return true;
    }

    @Override
    public ValidationResult validateInput(FileReadInput input, ToolContext context) {
        if (BLOCKED_PATHS.contains(input.filePath())) {
            return ValidationResult.invalid("Blocked device path: " + input.filePath());
        }
        if (!Path.of(input.filePath()).isAbsolute()) {
            return ValidationResult.invalid("Path must be absolute");
        }
        return ValidationResult.valid();
    }

    @Override
    public FileReadInput parseInput(JsonNode raw) {
        return new FileReadInput(
                raw.get("file_path").asText(),
                raw.has("offset") ? raw.get("offset").asInt() : null,
                raw.has("limit") ? raw.get("limit").asInt() : null
        );
    }

    @Override
    public ToolResult<String> execute(FileReadInput input, ToolContext context,
                                       ToolCallProgress<String> onProgress) {
        Path path = Path.of(input.filePath());

        if (!Files.exists(path)) {
            return ToolResult.error("File not found: " + input.filePath());
        }

        if (Files.isDirectory(path)) {
            return ToolResult.error("Path is a directory, not a file: " + input.filePath());
        }

        try {
            List<String> allLines = Files.readAllLines(path);
            int totalLines = allLines.size();

            int offset = input.offset() != null ? input.offset() : 0;
            int limit = input.limit() != null ? input.limit() : DEFAULT_LINE_LIMIT;

            int startIdx = Math.min(offset, totalLines);
            int endIdx = Math.min(offset + limit, totalLines);

            List<String> selectedLines = allLines.subList(startIdx, endIdx);

            // Add line numbers (1-based)
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < selectedLines.size(); i++) {
                int lineNum = startIdx + i + 1;
                sb.append(lineNum).append("\t").append(selectedLines.get(i));
                if (i < selectedLines.size() - 1) {
                    sb.append("\n");
                }
            }

            String result = sb.toString();
            return ToolResult.success(truncateResult(result));
        } catch (IOException e) {
            return ToolResult.error("Error reading file: " + e.getMessage());
        }
    }
}
