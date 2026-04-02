package com.claudecode.core.config;

public record ModelSetting(
        String modelId,
        String displayName,
        long contextWindow,
        long maxOutputTokens,
        boolean supportsExtendedThinking,
        boolean supportsImages,
        double inputCostPerMillionTokens,
        double outputCostPerMillionTokens
) {
}
