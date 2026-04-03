package com.claudecode.tools.search;

/**
 * Input record for GrepTool.
 */
public record GrepInput(
        String pattern,
        String path,
        String glob,
        String outputMode,
        Integer headLimit
) {
    public GrepInput {
        if (pattern == null || pattern.isBlank()) {
            throw new IllegalArgumentException("pattern must not be null or blank");
        }
        if (outputMode == null) {
            outputMode = "files_with_matches";
        }
    }

    public GrepInput(String pattern) {
        this(pattern, null, null, "files_with_matches", null);
    }

    public GrepInput(String pattern, String path) {
        this(pattern, path, null, "files_with_matches", null);
    }
}
