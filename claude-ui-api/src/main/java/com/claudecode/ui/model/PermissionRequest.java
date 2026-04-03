package com.claudecode.ui.model;

import java.util.List;

/**
 * A request for the user to approve a tool execution.
 *
 * @param toolName    the name of the tool requesting permission
 * @param description a human-readable description of the operation
 * @param details     detailed information about the tool input
 * @param suggestions suggested actions for the user
 */
public record PermissionRequest(
        String toolName,
        String description,
        String details,
        List<String> suggestions
) {}
