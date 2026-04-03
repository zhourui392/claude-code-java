package com.claudecode.tools.search;

/**
 * Input record for GlobTool.
 */
public record GlobInput(
        String pattern,
        String path
) {
    public GlobInput {
        if (pattern == null || pattern.isBlank()) {
            throw new IllegalArgumentException("pattern must not be null or blank");
        }
    }

    public GlobInput(String pattern) {
        this(pattern, null);
    }
}
