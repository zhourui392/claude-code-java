package com.claudecode.core.permission;

public record ToolPermissionContext(
        String toolName,
        String input,
        String cwd
) {
}
