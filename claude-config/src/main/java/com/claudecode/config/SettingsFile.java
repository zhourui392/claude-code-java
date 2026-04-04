package com.claudecode.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Complete representation of a settings.json file.
 * Uses Jackson annotations and ignores unknown properties for forward compatibility.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class SettingsFile {

    @JsonProperty("permissions")
    private Map<String, PermissionSettings> permissions;

    @JsonProperty("hooks")
    private Map<String, List<HookRule>> hooks;

    @JsonProperty("mcpServers")
    private Map<String, McpServerConfig> mcpServers;

    @JsonProperty("model")
    private String model;

    @JsonProperty("customApiKey")
    private String customApiKey;

    @JsonProperty("customBaseUrl")
    private String customBaseUrl;

    @JsonProperty("maxTokens")
    private Integer maxTokens;

    @JsonProperty("temperature")
    private Double temperature;

    @JsonProperty("systemPrompt")
    private String systemPrompt;

    @JsonProperty("apiKeyHelper")
    private String apiKeyHelper;

    @JsonProperty("env")
    private Map<String, String> env;

    @JsonProperty("includeCoAuthoredBy")
    private Boolean includeCoAuthoredBy;

    @JsonProperty("skipDangerousModePermissionPrompt")
    private Boolean skipDangerousModePermissionPrompt;

    public SettingsFile() {
    }

    // --- Getters and Setters ---

    public Map<String, PermissionSettings> getPermissions() {
        return permissions;
    }

    public void setPermissions(Map<String, PermissionSettings> permissions) {
        this.permissions = permissions;
    }

    public Map<String, List<HookRule>> getHooks() {
        return hooks;
    }

    public void setHooks(Map<String, List<HookRule>> hooks) {
        this.hooks = hooks;
    }

    public Map<String, McpServerConfig> getMcpServers() {
        return mcpServers;
    }

    public void setMcpServers(Map<String, McpServerConfig> mcpServers) {
        this.mcpServers = mcpServers;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getCustomApiKey() {
        return customApiKey;
    }

    public void setCustomApiKey(String customApiKey) {
        this.customApiKey = customApiKey;
    }

    public String getCustomBaseUrl() {
        return customBaseUrl;
    }

    public void setCustomBaseUrl(String customBaseUrl) {
        this.customBaseUrl = customBaseUrl;
    }

    public Integer getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(Integer maxTokens) {
        this.maxTokens = maxTokens;
    }

    public Double getTemperature() {
        return temperature;
    }

    public void setTemperature(Double temperature) {
        this.temperature = temperature;
    }

    public String getSystemPrompt() {
        return systemPrompt;
    }

    public void setSystemPrompt(String systemPrompt) {
        this.systemPrompt = systemPrompt;
    }

    public String getApiKeyHelper() {
        return apiKeyHelper;
    }

    public void setApiKeyHelper(String apiKeyHelper) {
        this.apiKeyHelper = apiKeyHelper;
    }

    public Map<String, String> getEnv() {
        return env;
    }

    public void setEnv(Map<String, String> env) {
        this.env = env;
    }

    public Boolean getIncludeCoAuthoredBy() {
        return includeCoAuthoredBy;
    }

    public void setIncludeCoAuthoredBy(Boolean includeCoAuthoredBy) {
        this.includeCoAuthoredBy = includeCoAuthoredBy;
    }

    public Boolean getSkipDangerousModePermissionPrompt() {
        return skipDangerousModePermissionPrompt;
    }

    public void setSkipDangerousModePermissionPrompt(Boolean skipDangerousModePermissionPrompt) {
        this.skipDangerousModePermissionPrompt = skipDangerousModePermissionPrompt;
    }
}
