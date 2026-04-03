package com.claudecode.tools.search;

import com.claudecode.core.tool.ToolCallProgress;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import com.claudecode.tools.AbstractTool;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.FileSystems;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Content search tool using regex patterns.
 * Falls back to Java regex when ripgrep is not available.
 */
public class GrepTool extends AbstractTool<GrepInput, String> {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int DEFAULT_HEAD_LIMIT = 250;

    @Override
    public String name() {
        return "Grep";
    }

    @Override
    public String description(ToolContext context) {
        return "A powerful search tool built on ripgrep.";
    }

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");

        ObjectNode pattern = properties.putObject("pattern");
        pattern.put("type", "string");
        pattern.put("description", "The regular expression pattern to search for");

        ObjectNode path = properties.putObject("path");
        path.put("type", "string");
        path.put("description", "File or directory to search in");

        ObjectNode glob = properties.putObject("glob");
        glob.put("type", "string");
        glob.put("description", "Glob pattern to filter files");

        ObjectNode outputMode = properties.putObject("output_mode");
        outputMode.put("type", "string");
        outputMode.put("description", "Output mode: content, files_with_matches, count");

        ObjectNode headLimit = properties.putObject("head_limit");
        headLimit.put("type", "integer");
        headLimit.put("description", "Limit output to first N entries");

        schema.putArray("required").add("pattern");
        return schema;
    }

    @Override
    public String prompt(ToolContext context) {
        return "A powerful search tool built on ripgrep.";
    }

    @Override
    public boolean isReadOnly(GrepInput input) {
        return true;
    }

    @Override
    public boolean isConcurrencySafe(GrepInput input) {
        return true;
    }

    @Override
    public GrepInput parseInput(JsonNode raw) {
        return new GrepInput(
                raw.get("pattern").asText(),
                raw.has("path") ? raw.get("path").asText() : null,
                raw.has("glob") ? raw.get("glob").asText() : null,
                raw.has("output_mode") ? raw.get("output_mode").asText() : "files_with_matches",
                raw.has("head_limit") ? raw.get("head_limit").asInt() : null
        );
    }

    @Override
    public ToolResult<String> execute(GrepInput input, ToolContext context,
                                       ToolCallProgress<String> onProgress) {
        String searchDir = input.path();
        if (searchDir == null || searchDir.isBlank()) {
            searchDir = context != null && context.cwd() != null
                    ? context.cwd()
                    : System.getProperty("user.dir");
        }

        Path searchPath = Path.of(searchDir);
        if (!Files.exists(searchPath)) {
            return ToolResult.error("Path not found: " + searchDir);
        }

        try {
            Pattern regex = Pattern.compile(input.pattern());
            int headLimit = input.headLimit() != null ? input.headLimit() : DEFAULT_HEAD_LIMIT;

            // If it's a single file, search just that file
            if (Files.isRegularFile(searchPath)) {
                String result = searchFile(searchPath, regex, input.outputMode(), searchPath.getParent());
                if (result != null) {
                    return ToolResult.success(truncateResult(result));
                }
                return ToolResult.success("No matches found.");
            }

            // Walk directory tree
            List<String> results = new ArrayList<>();
            PathMatcher globMatcher = input.glob() != null
                    ? FileSystems.getDefault().getPathMatcher("glob:" + input.glob())
                    : null;

            Files.walkFileTree(searchPath, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (results.size() >= headLimit) {
                        return FileVisitResult.TERMINATE;
                    }

                    // Apply glob filter
                    if (globMatcher != null) {
                        Path relative = searchPath.relativize(file);
                        if (!globMatcher.matches(file.getFileName())
                                && !globMatcher.matches(relative)) {
                            return FileVisitResult.CONTINUE;
                        }
                    }

                    // Skip binary files
                    try {
                        String contentType = Files.probeContentType(file);
                        if (contentType != null && !contentType.startsWith("text")) {
                            return FileVisitResult.CONTINUE;
                        }
                    } catch (IOException ignored) {
                    }

                    String result = searchFile(file, regex, input.outputMode(), searchPath);
                    if (result != null) {
                        results.add(result);
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    String name = dir.getFileName() != null ? dir.getFileName().toString() : "";
                    if (name.equals(".git") || name.equals(".svn") || name.equals(".hg")
                            || name.equals("node_modules")) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    return FileVisitResult.CONTINUE;
                }
            });

            if (results.isEmpty()) {
                return ToolResult.success("No matches found.");
            }

            String output = String.join("\n", results);
            return ToolResult.success(truncateResult(output));
        } catch (Exception e) {
            return ToolResult.error("Error during grep search: " + e.getMessage());
        }
    }

    private String searchFile(Path file, Pattern regex, String outputMode, Path baseDir) {
        try {
            List<String> lines = Files.readAllLines(file);
            List<String> matchingLines = new ArrayList<>();

            for (int i = 0; i < lines.size(); i++) {
                if (regex.matcher(lines.get(i)).find()) {
                    matchingLines.add((i + 1) + ":" + lines.get(i));
                }
            }

            if (matchingLines.isEmpty()) {
                return null;
            }

            return switch (outputMode) {
                case "files_with_matches" -> file.toString();
                case "count" -> file + ":" + matchingLines.size();
                case "content" -> file + "\n" + String.join("\n", matchingLines);
                default -> file.toString();
            };
        } catch (IOException e) {
            return null;
        }
    }
}
