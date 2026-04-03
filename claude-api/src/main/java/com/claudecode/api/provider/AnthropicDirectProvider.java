package com.claudecode.api.provider;

import com.claudecode.core.provider.ApiProvider;

import java.util.*;

/**
 * Anthropic direct API provider (stub implementation).
 * Does not depend on the actual Anthropic SDK - uses abstractions.
 */
public class AnthropicDirectProvider implements ApiProviderStrategy {

    private final String apiKey;
    private final String baseUrl;
    private final Map<String, String> defaultHeaders;

    public AnthropicDirectProvider(String apiKey) {
        this(apiKey, "https://api.anthropic.com", Map.of());
    }

    public AnthropicDirectProvider(String apiKey, String baseUrl, Map<String, String> customHeaders) {
        this.apiKey = Objects.requireNonNull(apiKey, "apiKey must not be null");
        this.baseUrl = baseUrl != null ? baseUrl : "https://api.anthropic.com";
        this.defaultHeaders = customHeaders != null ? Map.copyOf(customHeaders) : Map.of();
    }

    @Override
    public Object createClient(int attempt) {
        // Stub: returns a map representing client config
        // In real implementation, this would create an actual HTTP client
        var config = new HashMap<String, Object>();
        config.put("apiKey", apiKey);
        config.put("baseUrl", baseUrl);
        config.put("headers", buildHeaders());
        config.put("maxRetries", 0); // manual retry
        config.put("timeoutSeconds", 600);
        config.put("attempt", attempt);
        return Collections.unmodifiableMap(config);
    }

    @Override
    public ApiProvider type() {
        return ApiProvider.FIRST_PARTY;
    }

    @Override
    public Set<String> additionalBetas() {
        return Set.of();
    }

    /**
     * Get the configured API key.
     */
    public String getApiKey() {
        return apiKey;
    }

    /**
     * Get the configured base URL.
     */
    public String getBaseUrl() {
        return baseUrl;
    }

    /**
     * Build the full set of headers for a request.
     */
    public Map<String, String> buildHeaders() {
        var headers = new LinkedHashMap<>(defaultHeaders);
        headers.put("x-app", "cli");
        headers.put("x-client-request-id", UUID.randomUUID().toString());
        return Collections.unmodifiableMap(headers);
    }
}
