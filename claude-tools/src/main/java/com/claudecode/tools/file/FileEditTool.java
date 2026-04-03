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

/**
 * Performs string replacement edits in files.
 */
public class FileEditTool extends AbstractTool<FileEditInput, String> {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public String name() {
        return "Edit";
    }

    @Override
    public String description(ToolContext context) {
        return "Performs exact string replacements in files.";
    }

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");

        ObjectNode filePath = properties.putObject("file_path");
        filePath.put("type", "string");
        filePath.put("description", "The absolute path to the file to modify");

        ObjectNode oldStr = properties.putObject("old_string");
        oldStr.put("type", "string");
        oldStr.put("description", "The text to replace");

        ObjectNode newStr = properties.putObject("new_string");
        newStr.put("type", "string");
        newStr.put("description", "The text to replace it with");

        ObjectNode replaceAll = properties.putObject("replace_all");
        replaceAll.put("type", "boolean");
        replaceAll.put("description", "Replace all occurrences");

        var required = schema.putArray("required");
        required.add("file_path");
        required.add("old_string");
        required.add("new_string");
        return schema;
    }

    @Override
    public String prompt(ToolContext context) {
        return "Performs exact string replacements in files.";
    }

    @Override
    public ValidationResult validateInput(FileEditInput input, ToolContext context) {
        if (input.oldString().equals(input.newString())) {
            return ValidationResult.invalid("old_string and new_string must be different");
        }
        return ValidationResult.valid();
    }

    @Override
    public FileEditInput parseInput(JsonNode raw) {
        return new FileEditInput(
                raw.get("file_path").asText(),
                raw.get("old_string").asText(),
                raw.get("new_string").asText(),
                raw.has("replace_all") && raw.get("replace_all").asBoolean()
        );
    }

    @Override
    public ToolResult<String> execute(FileEditInput input, ToolContext context,
                                       ToolCallProgress<String> onProgress) {
        Path path = Path.of(input.filePath());

        if (!Files.exists(path)) {
            return ToolResult.error("File not found: " + input.filePath());
        }

        try {
            String original = Files.readString(path);

            if (!original.contains(input.oldString())) {
                return ToolResult.error(
                        "old_string not found in file. Make sure it matches exactly.");
            }

            // Check uniqueness when replaceAll is false
            if (!input.replaceAll()) {
                int count = countOccurrences(original, input.oldString());
                if (count > 1) {
                    return ToolResult.error(
                            "old_string appears " + count + " times. "
                                    + "Use replace_all=true or provide more context to make it unique.");
                }
            }

            // Perform replacement
            String modified;
            if (input.replaceAll()) {
                modified = original.replace(input.oldString(), input.newString());
            } else {
                int idx = original.indexOf(input.oldString());
                modified = original.substring(0, idx)
                        + input.newString()
                        + original.substring(idx + input.oldString().length());
            }

            Files.writeString(path, modified);

            // Generate a simple diff summary
            int replacements = input.replaceAll()
                    ? countOccurrences(original, input.oldString())
                    : 1;
            return ToolResult.success(
                    "Replaced " + replacements + " occurrence(s) in " + input.filePath());
        } catch (IOException e) {
            return ToolResult.error("Error editing file: " + e.getMessage());
        }
    }

    private int countOccurrences(String text, String search) {
        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf(search, idx)) != -1) {
            count++;
            idx += search.length();
        }
        return count;
    }
}
