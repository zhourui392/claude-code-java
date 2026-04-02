package com.claudecode.core.config;

import com.claudecode.core.permission.PermissionMode;
import com.claudecode.core.provider.ApiProvider;

import java.util.List;
import java.util.Map;

public record GlobalConfig(
        ApiProvider provider,
        String model,
        PermissionMode permissionMode,
        String customApiUrl,
        Map<String, String> customHeaders,
        List<String> allowedTools,
        List<String> disallowedTools,
        boolean verbose
) {
}
