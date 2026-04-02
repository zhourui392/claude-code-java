package com.claudecode.core.config;

import java.util.List;
import java.util.Map;

public record ProjectConfig(
        String projectRoot,
        List<String> allowedTools,
        List<String> disallowedTools,
        Map<String, String> customInstructions,
        String model
) {
}
