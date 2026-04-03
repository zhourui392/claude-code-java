package com.claudecode.api.provider;

import com.claudecode.core.provider.ApiProvider;

import java.util.Set;

/**
 * Strategy interface for different API providers (Anthropic, Bedrock, Vertex, etc.).
 */
public interface ApiProviderStrategy {

    /**
     * Create an API client instance for the given attempt.
     * Returns Object since we don't depend on any specific SDK.
     *
     * @param attempt the current retry attempt number
     * @return the client instance
     */
    Object createClient(int attempt);

    /**
     * Get the provider type.
     */
    ApiProvider type();

    /**
     * Additional beta headers that this provider requires.
     */
    default Set<String> additionalBetas() {
        return Set.of();
    }
}
