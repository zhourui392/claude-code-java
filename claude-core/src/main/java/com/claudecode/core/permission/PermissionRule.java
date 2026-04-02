package com.claudecode.core.permission;

public record PermissionRule(
        PermissionRuleSource source,
        String behavior,
        String toolName,
        String ruleContent
) {
}
