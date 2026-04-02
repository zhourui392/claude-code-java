package com.claudecode.core.tool;

import com.claudecode.core.permission.PermissionContext;
import com.claudecode.core.permission.PermissionResult;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Tool interface. All tools must implement this.
 * Corresponds to the TS version's Tool type.
 *
 * @param <I> Input type (Java POJO corresponding to the JSON schema)
 * @param <O> Output type
 */
public interface Tool<I, O> {

    /** Tool name, used for API tool_use.name matching */
    String name();

    /** Tool aliases (optional) */
    default List<String> aliases() {
        return List.of();
    }

    /** Tool description for API prompts */
    String description(ToolContext context);

    /** JSON Schema definition for input */
    JsonNode inputSchema();

    /** System prompt text for the tool */
    String prompt(ToolContext context);

    // --- Execution ---

    /** Execute the tool, return result */
    ToolResult<O> execute(I input, ToolContext context, ToolCallProgress<O> onProgress);

    /** Parse raw JSON into input type */
    I parseInput(JsonNode rawInput);

    /** Validate input legality */
    default ValidationResult validateInput(I input, ToolContext context) {
        return ValidationResult.valid();
    }

    // --- Permissions ---

    /** Tool-level permission check */
    default PermissionResult checkPermission(I input, PermissionContext context) {
        return PermissionResult.allow();
    }

    /** Construct permission matcher function (for hook matching) */
    default Predicate<String> permissionMatcher(I input) {
        return pattern -> name().equals(pattern);
    }

    // --- Metadata ---

    /** Whether the tool is enabled */
    default boolean isEnabled() {
        return true;
    }

    /** Whether the tool is read-only */
    default boolean isReadOnly(I input) {
        return false;
    }

    /** Whether the tool can be executed concurrently */
    default boolean isConcurrencySafe(I input) {
        return false;
    }

    /** Whether the tool performs destructive operations */
    default boolean isDestructive(I input) {
        return false;
    }

    /** Get associated file path */
    default Optional<String> getPath(I input) {
        return Optional.empty();
    }

    /** Activity description (for progress display) */
    default Optional<String> getActivityDescription(I input) {
        return Optional.empty();
    }

    /** Maximum result size in characters */
    default int maxResultSizeChars() {
        return 100_000;
    }
}
