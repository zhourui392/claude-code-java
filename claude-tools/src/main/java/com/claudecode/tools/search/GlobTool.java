package com.claudecode.tools.search;

import com.claudecode.core.tool.ToolCallProgress;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import com.claudecode.tools.AbstractTool;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;

/**
 * File pattern matching tool using glob patterns.
 */
public class GlobTool extends AbstractTool<GlobInput, String> {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_RESULTS = 100;

    @Override
    public String name() {
        return "Glob";
    }

    @Override
    public String description(ToolContext context) {
        return "Fast file pattern matching tool that works with any codebase size.";
    }

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");

        ObjectNode pattern = properties.putObject("pattern");
        pattern.put("type", "string");
        pattern.put("description", "The glob pattern to match files against");

        ObjectNode path = properties.putObject("path");
        path.put("type", "string");
        path.put("description", "The directory to search in");

        schema.putArray("required").add("pattern");
        return schema;
    }

    @Override
    public String prompt(ToolContext context) {
        return "Fast file pattern matching tool that works with any codebase size.";
    }

    @Override
    public boolean isReadOnly(GlobInput input) {
        return true;
    }

    @Override
    public boolean isConcurrencySafe(GlobInput input) {
        return true;
    }

    @Override
    public GlobInput parseInput(JsonNode raw) {
        return new GlobInput(
                raw.get("pattern").asText(),
                raw.has("path") ? raw.get("path").asText() : null
        );
    }

    @Override
    public ToolResult<String> execute(GlobInput input, ToolContext context,
                                       ToolCallProgress<String> onProgress) {
        String searchDir = input.path();
        if (searchDir == null || searchDir.isBlank()) {
            searchDir = context != null && context.cwd() != null
                    ? context.cwd()
                    : System.getProperty("user.dir");
        }

        Path searchPath = Path.of(searchDir);
        if (!Files.isDirectory(searchPath)) {
            return ToolResult.error("Directory not found: " + searchDir);
        }

        try {
            PathMatcher matcher = FileSystems.getDefault()
                    .getPathMatcher("glob:" + input.pattern());

            List<String> matches = new ArrayList<>();
            Files.walkFileTree(searchPath, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (matches.size() >= MAX_RESULTS) {
                        return FileVisitResult.TERMINATE;
                    }
                    Path relative = searchPath.relativize(file);
                    if (matcher.matches(relative) || matcher.matches(file.getFileName())) {
                        matches.add(file.toString());
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    // Skip hidden directories
                    if (dir.getFileName() != null
                            && dir.getFileName().toString().startsWith(".")
                            && !dir.equals(searchPath)) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    return FileVisitResult.CONTINUE;
                }
            });

            if (matches.isEmpty()) {
                return ToolResult.success("No files matched the pattern: " + input.pattern());
            }

            StringBuilder sb = new StringBuilder();
            for (String match : matches) {
                sb.append(match).append("\n");
            }
            if (matches.size() >= MAX_RESULTS) {
                sb.append("... (results truncated at ").append(MAX_RESULTS).append(")");
            }
            return ToolResult.success(truncateResult(sb.toString().trim()));
        } catch (IOException e) {
            return ToolResult.error("Error during glob search: " + e.getMessage());
        }
    }
}
