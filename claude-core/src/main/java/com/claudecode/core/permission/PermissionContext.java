package com.claudecode.core.permission;

import java.util.List;

public record PermissionContext(
        PermissionMode mode,
        String projectRoot,
        List<PermissionRule> rules
) {
    public PermissionContext {
        rules = rules == null ? List.of() : List.copyOf(rules);
    }
}
