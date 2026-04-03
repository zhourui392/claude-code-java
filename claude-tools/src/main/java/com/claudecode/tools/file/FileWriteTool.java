package com.claudecode.tools.file;

import com.claudecode.core.tool.ToolCallProgress;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import com.claudecode.tools.AbstractTool;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Writes or creates files on the local filesystem.
 */
public class FileWriteTool extends AbstractTool<FileWriteInput, String> {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public String name() {
        return "Write";
    }

    @Override
    public String description(ToolContext context) {
        return "Writes a file to the local filesystem.";
    }

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");

        ObjectNode filePath = properties.putObject("file_path");
        filePath.put("type", "string");
        filePath.put("description", "The absolute path to the file to write");

        ObjectNode content = properties.putObject("content");
        content.put("type", "string");
        content.put("description", "The content to write to the file");

        var required = schema.putArray("required");
        required.add("file_path");
        required.add("content");
        return schema;
    }

    @Override
    public String prompt(ToolContext context) {
        return "Writes a file to the local filesystem.";
    }

    @Override
    public FileWriteInput parseInput(JsonNode raw) {
        return new FileWriteInput(
                raw.get("file_path").asText(),
                raw.get("content").asText()
        );
    }

    @Override
    public ToolResult<String> execute(FileWriteInput input, ToolContext context,
                                       ToolCallProgress<String> onProgress) {
        Path path = Path.of(input.filePath());

        try {
            // Create parent directories if needed
            Path parent = path.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }

            boolean existed = Files.exists(path);
            Files.writeString(path, input.content());

            String action = existed ? "Updated" : "Created";
            return ToolResult.success(action + " file: " + input.filePath());
        } catch (IOException e) {
            return ToolResult.error("Error writing file: " + e.getMessage());
        }
    }
}
