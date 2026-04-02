package com.claudecode.core.permission;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * Sealed interface representing the result of a permission check.
 */
public sealed interface PermissionResult permits
        PermissionResult.Allow,
        PermissionResult.Deny,
        PermissionResult.Ask {

    record Allow(JsonNode updatedInput) implements PermissionResult {
        public static Allow of() {
            return new Allow(null);
        }
    }

    record Deny(String message, String reason) implements PermissionResult {
    }

    record Ask(String message, List<String> suggestions) implements PermissionResult {
        public Ask {
            suggestions = suggestions == null ? List.of() : List.copyOf(suggestions);
        }
    }

    static PermissionResult allow() {
        return Allow.of();
    }

    static PermissionResult deny(String message) {
        return new Deny(message, null);
    }
}
