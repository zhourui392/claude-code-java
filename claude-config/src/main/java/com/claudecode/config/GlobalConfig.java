package com.claudecode.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Representation of the global config file (~/.claude/.config.json or ~/.claude.json).
 * Matches TS GlobalConfig type in src/utils/config.ts.
 *
 * Only includes fields relevant to API key resolution.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class GlobalConfig {

    /**
     * Primary API key for the user when no environment variable is set.
     * Set via /login command. Stored here when macOS Keychain is not available.
     */
    @JsonProperty("primaryApiKey")
    private String primaryApiKey;

    @JsonProperty("apiKeyHelper")
    private String apiKeyHelper;

    public GlobalConfig() {
    }

    public String getPrimaryApiKey() {
        return primaryApiKey;
    }

    public void setPrimaryApiKey(String primaryApiKey) {
        this.primaryApiKey = primaryApiKey;
    }

    public String getApiKeyHelper() {
        return apiKeyHelper;
    }

    public void setApiKeyHelper(String apiKeyHelper) {
        this.apiKeyHelper = apiKeyHelper;
    }
}
