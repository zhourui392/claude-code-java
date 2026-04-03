package com.claudecode.tools.bash;

import com.claudecode.core.tool.ToolCallProgress;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import com.claudecode.tools.AbstractTool;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Executes shell commands via ProcessBuilder.
 * Supports timeout and background mode.
 */
public class BashTool extends AbstractTool<BashInput, String> {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public String name() {
        return "Bash";
    }

    @Override
    public String description(ToolContext context) {
        return "Executes a given bash command and returns its output.";
    }

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");

        ObjectNode command = properties.putObject("command");
        command.put("type", "string");
        command.put("description", "The command to execute");

        ObjectNode desc = properties.putObject("description");
        desc.put("type", "string");
        desc.put("description", "Description of what this command does");

        ObjectNode timeout = properties.putObject("timeout");
        timeout.put("type", "number");
        timeout.put("description", "Optional timeout in milliseconds");

        ObjectNode bg = properties.putObject("run_in_background");
        bg.put("type", "boolean");
        bg.put("description", "Run command in background");

        schema.putArray("required").add("command");
        return schema;
    }

    @Override
    public String prompt(ToolContext context) {
        return "Executes a given bash command and returns its output.";
    }

    @Override
    public boolean isConcurrencySafe(BashInput input) {
        return input.runInBackground();
    }

    @Override
    public BashInput parseInput(JsonNode raw) {
        return new BashInput(
                raw.get("command").asText(),
                raw.has("description") ? raw.get("description").asText() : null,
                raw.has("timeout") ? raw.get("timeout").asInt() : 120_000,
                raw.has("run_in_background") && raw.get("run_in_background").asBoolean()
        );
    }

    @Override
    public ToolResult<String> execute(BashInput input, ToolContext context,
                                       ToolCallProgress<String> onProgress) {
        try {
            String workingDir = context != null && context.cwd() != null
                    ? context.cwd()
                    : System.getProperty("user.dir");

            ProcessBuilder pb = new ProcessBuilder("bash", "-c", input.command())
                    .directory(Path.of(workingDir).toFile())
                    .redirectErrorStream(true);

            Process process = pb.start();

            if (input.runInBackground()) {
                return ToolResult.success("Command started in background (pid: " + process.pid() + ")");
            }

            boolean finished = process.waitFor(input.timeout(), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                return ToolResult.error("Command timed out after " + input.timeout() + "ms");
            }

            String output;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                output = reader.lines().collect(Collectors.joining("\n"));
            }

            if (process.exitValue() != 0) {
                return ToolResult.error(truncateResult(output));
            }

            return ToolResult.success(truncateResult(output));
        } catch (Exception e) {
            return ToolResult.error("Error executing command: " + e.getMessage());
        }
    }
}
