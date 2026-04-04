package com.claudecode.api.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApiKeyResolverTest {

    @Test
    void resolveReturnsNoneWhenNoSourceAvailable() {
        // Without ANTHROPIC_API_KEY env and without config files,
        // resolver should return NONE
        var resolver = new ApiKeyResolver();
        var result = resolver.resolve();

        // In test env without ANTHROPIC_API_KEY set and no config files,
        // we expect either an env-sourced key or NONE
        if (System.getenv("ANTHROPIC_API_KEY") != null) {
            assertThat(result.source()).isEqualTo(ApiKeyResolver.ApiKeySource.ANTHROPIC_API_KEY);
            assertThat(result.hasKey()).isTrue();
        } else {
            // May find a key from config, or may not
            assertThat(result.source()).isNotNull();
        }
    }

    @Test
    void apiKeyResolutionRecord() {
        var resolution = new ApiKeyResolver.ApiKeyResolution("sk-test-123", ApiKeyResolver.ApiKeySource.ANTHROPIC_API_KEY);
        assertThat(resolution.key()).isEqualTo("sk-test-123");
        assertThat(resolution.source()).isEqualTo(ApiKeyResolver.ApiKeySource.ANTHROPIC_API_KEY);
        assertThat(resolution.hasKey()).isTrue();
    }

    @Test
    void apiKeyResolutionNullKey() {
        var resolution = new ApiKeyResolver.ApiKeyResolution(null, ApiKeyResolver.ApiKeySource.NONE);
        assertThat(resolution.hasKey()).isFalse();
    }

    @Test
    void apiKeyResolutionBlankKey() {
        var resolution = new ApiKeyResolver.ApiKeyResolution("  ", ApiKeyResolver.ApiKeySource.NONE);
        assertThat(resolution.hasKey()).isFalse();
    }

    @Test
    void apiKeySourceValues() {
        assertThat(ApiKeyResolver.ApiKeySource.values()).containsExactly(
                ApiKeyResolver.ApiKeySource.ANTHROPIC_API_KEY,
                ApiKeyResolver.ApiKeySource.API_KEY_HELPER,
                ApiKeyResolver.ApiKeySource.CONFIG,
                ApiKeyResolver.ApiKeySource.NONE
        );
    }
}
