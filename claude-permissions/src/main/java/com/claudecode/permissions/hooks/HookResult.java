package com.claudecode.permissions.hooks;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Result of executing a hook.
 *
 * @param blocking     true if the hook blocks tool execution
 * @param blockReason  reason for blocking (only if blocking is true)
 * @param updatedInput optional modified input from the hook
 * @param error        error message if the hook failed (non-blocking)
 */
public record HookResult(
        boolean blocking,
        String blockReason,
        JsonNode updatedInput,
        String error
) {
    /**
     * Hook executed successfully and does not block.
     */
    public static HookResult passthrough() {
        return new HookResult(false, null, null, null);
    }

    /**
     * Hook blocks tool execution.
     */
    public static HookResult blocking(String reason) {
        return new HookResult(true, reason, null, null);
    }

    /**
     * Hook encountered a non-blocking error.
     */
    public static HookResult error(String error) {
        return new HookResult(false, null, null, error);
    }

    /**
     * Hook wants to modify the input.
     */
    public static HookResult withUpdatedInput(JsonNode updatedInput) {
        return new HookResult(false, null, updatedInput, null);
    }
}
