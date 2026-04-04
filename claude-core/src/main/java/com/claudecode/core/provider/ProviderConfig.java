package com.claudecode.core.provider;

import java.util.Map;

/**
 * Provider configuration for API clients.
 * Matches TS src/services/api/client.ts getAnthropicClient() parameters.
 *
 * Authentication varies by provider:
 * - FIRST_PARTY: apiKey (ANTHROPIC_API_KEY)
 * - BEDROCK: AWS credentials (STS) or bearer token (AWS_BEARER_TOKEN_BEDROCK)
 * - VERTEX: GCP credentials via google-auth-library
 * - FOUNDRY: Azure AD token provider or API key (ANTHROPIC_FOUNDRY_API_KEY)
 */
public record ProviderConfig(
        ApiProvider provider,
        String apiUrl,
        String apiKey,
        String region,         // AWS region (Bedrock) or GCP region (Vertex)
        String projectId,      // GCP project ID (Vertex)
        Map<String, String> customHeaders
) {
    public ProviderConfig {
        customHeaders = customHeaders == null ? Map.of() : Map.copyOf(customHeaders);
    }
}
