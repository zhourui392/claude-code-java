package com.claudecode.api.provider;

import com.claudecode.core.provider.ApiProvider;

import java.util.*;

/**
 * Anthropic direct API provider.
 * Matches TS src/services/api/client.ts getAnthropicClient() for firstParty provider.
 *
 * Authentication supports two modes (matching TS configureApiKeyHeaders):
 * 1. API key mode: uses "x-api-key" header (ANTHROPIC_API_KEY)
 * 2. Auth token mode: uses "Authorization: Bearer" header (ANTHROPIC_AUTH_TOKEN)
 */
public class AnthropicDirectProvider implements ApiProviderStrategy {

    /**
     * Authentication mode for the provider.
     */
    public enum AuthMode {
        /** x-api-key header (standard Anthropic API key) */
        API_KEY,
        /** Authorization: Bearer header (auth token / proxy) */
        BEARER_TOKEN
    }

    private final String credential;
    private final AuthMode authMode;
    private final String baseUrl;
    private final Map<String, String> defaultHeaders;

    /**
     * Creates a provider with API key authentication and default base URL.
     */
    public AnthropicDirectProvider(String apiKey) {
        this(apiKey, AuthMode.API_KEY, "https://api.anthropic.com", Map.of());
    }

    /**
     * Creates a provider with explicit auth mode and base URL.
     *
     * @param credential the API key or auth token
     * @param authMode   how to send the credential (API_KEY or BEARER_TOKEN)
     * @param baseUrl    API base URL (e.g. "https://api.anthropic.com" or custom proxy)
     * @param customHeaders additional headers
     */
    public AnthropicDirectProvider(String credential, AuthMode authMode,
                                    String baseUrl, Map<String, String> customHeaders) {
        this.credential = Objects.requireNonNull(credential, "credential must not be null");
        this.authMode = authMode != null ? authMode : AuthMode.API_KEY;
        this.baseUrl = baseUrl != null ? baseUrl : "https://api.anthropic.com";
        this.defaultHeaders = customHeaders != null ? Map.copyOf(customHeaders) : Map.of();
    }

    @Override
    public Object createClient(int attempt) {
        var config = new HashMap<String, Object>();
        config.put("credential", credential);
        config.put("authMode", authMode.name());
        config.put("baseUrl", baseUrl);
        config.put("headers", buildHeaders());
        config.put("maxRetries", 0);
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
     * Get the credential (API key or auth token).
     */
    public String getApiKey() {
        return credential;
    }

    /**
     * Get the authentication mode.
     */
    public AuthMode getAuthMode() {
        return authMode;
    }

    /**
     * Get the configured base URL.
     */
    public String getBaseUrl() {
        return baseUrl;
    }

    /**
     * Build the full set of headers for a request.
     * Matches TS defaultHeaders + configureApiKeyHeaders().
     */
    public Map<String, String> buildHeaders() {
        var headers = new LinkedHashMap<>(defaultHeaders);
        headers.put("x-app", "cli");
        headers.put("x-client-request-id", UUID.randomUUID().toString());
        return Collections.unmodifiableMap(headers);
    }
}
