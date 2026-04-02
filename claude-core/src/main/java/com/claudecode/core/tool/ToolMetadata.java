package com.claudecode.core.tool;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * Metadata about a tool, used for registration and schema generation.
 */
public record ToolMetadata(
        String name,
        List<String> aliases,
        String description,
        JsonNode inputSchema,
        boolean isReadOnly,
        boolean isConcurrencySafe,
        boolean isDestructive,
        int maxResultSizeChars
) {
}
