package com.claudecode.mcp.config;

import com.claudecode.config.ConfigManager;
import com.claudecode.config.McpServerConfig;
import com.claudecode.config.SettingsFile;
import com.claudecode.core.config.SettingsSource;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Loads MCP server configurations from multiple config scopes.
 * Merges configurations with higher-priority scopes overriding lower ones.
 *
 * Priority order (lowest to highest): GLOBAL (user) -> PROJECT -> LOCAL
 */
public class McpConfigLoader {

    /**
     * Loads all MCP server configs from the given ConfigManager, merging scopes.
     * Higher-priority scopes override lower-priority ones for the same server name.
     *
     * @param configManager the config manager to load from
     * @return merged map of server name to config
     */
    public Map<String, McpServerConfig> loadAll(ConfigManager configManager) {
        var configs = new LinkedHashMap<String, McpServerConfig>();

        // User/global scope (lowest priority)
        configManager.getChain().getSettings(SettingsSource.GLOBAL)
                .map(SettingsFile::getMcpServers)
                .ifPresent(configs::putAll);

        // Project scope
        configManager.getChain().getSettings(SettingsSource.PROJECT)
                .map(SettingsFile::getMcpServers)
                .ifPresent(configs::putAll);

        // Local scope (highest priority for file-based config)
        configManager.getChain().getSettings(SettingsSource.LOCAL)
                .map(SettingsFile::getMcpServers)
                .ifPresent(configs::putAll);

        return configs;
    }

    /**
     * Loads MCP server configs from a raw map (e.g., for direct initialization).
     *
     * @param servers map of server name to server config
     * @return the same map (identity, for API consistency)
     */
    public Map<String, McpServerConfig> loadFrom(Map<String, McpServerConfig> servers) {
        if (servers == null) {
            return Map.of();
        }
        return new LinkedHashMap<>(servers);
    }
}
