package com.claudecode.core.provider;

import java.util.Map;

public record ProviderConfig(
        ApiProvider provider,
        String apiUrl,
        String apiKey,
        String region,
        String projectId,
        Map<String, String> customHeaders
) {
    public ProviderConfig {
        customHeaders = customHeaders == null ? Map.of() : Map.copyOf(customHeaders);
    }
}
