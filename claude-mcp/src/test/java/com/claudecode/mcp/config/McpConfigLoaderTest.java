package com.claudecode.mcp.config;

import com.claudecode.config.*;
import com.claudecode.core.config.SettingsSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class McpConfigLoaderTest {

    private final McpConfigLoader loader = new McpConfigLoader();

    @Test
    void shouldLoadFromUserScope() {
        var userSettings = new SettingsFile();
        userSettings.setMcpServers(Map.of(
                "filesystem", new McpServerConfig("stdio", "node", List.of("fs.js"), Map.of(), null, null)));

        ConfigChain chain = mockChain(userSettings, null, null);
        ConfigManager configManager = mockConfigManager(chain);

        var result = loader.loadAll(configManager);

        assertThat(result).hasSize(1);
        assertThat(result).containsKey("filesystem");
        assertThat(result.get("filesystem").command()).isEqualTo("node");
    }

    @Test
    void shouldLoadFromProjectScope() {
        var projectSettings = new SettingsFile();
        projectSettings.setMcpServers(Map.of(
                "db-server", new McpServerConfig("stdio", "python", List.of("db.py"), Map.of(), null, null)));

        ConfigChain chain = mockChain(null, projectSettings, null);
        ConfigManager configManager = mockConfigManager(chain);

        var result = loader.loadAll(configManager);

        assertThat(result).hasSize(1);
        assertThat(result).containsKey("db-server");
    }

    @Test
    void shouldMergeMultipleScopes() {
        var userSettings = new SettingsFile();
        userSettings.setMcpServers(Map.of(
                "shared", new McpServerConfig("stdio", "user-cmd", List.of(), Map.of(), null, null),
                "user-only", new McpServerConfig("stdio", "user-srv", List.of(), Map.of(), null, null)));

        var projectSettings = new SettingsFile();
        projectSettings.setMcpServers(Map.of(
                "shared", new McpServerConfig("stdio", "project-cmd", List.of(), Map.of(), null, null),
                "project-only", new McpServerConfig("stdio", "proj-srv", List.of(), Map.of(), null, null)));

        ConfigChain chain = mockChain(userSettings, projectSettings, null);
        ConfigManager configManager = mockConfigManager(chain);

        var result = loader.loadAll(configManager);

        assertThat(result).hasSize(3);
        // Project scope overrides user for 'shared'
        assertThat(result.get("shared").command()).isEqualTo("project-cmd");
        assertThat(result).containsKey("user-only");
        assertThat(result).containsKey("project-only");
    }

    @Test
    void shouldLetLocalOverrideProjectAndUser() {
        var userSettings = new SettingsFile();
        userSettings.setMcpServers(Map.of(
                "srv", new McpServerConfig("stdio", "user-cmd", List.of(), Map.of(), null, null)));

        var projectSettings = new SettingsFile();
        projectSettings.setMcpServers(Map.of(
                "srv", new McpServerConfig("stdio", "project-cmd", List.of(), Map.of(), null, null)));

        var localSettings = new SettingsFile();
        localSettings.setMcpServers(Map.of(
                "srv", new McpServerConfig("stdio", "local-cmd", List.of(), Map.of(), null, null)));

        ConfigChain chain = mockChain(userSettings, projectSettings, localSettings);
        ConfigManager configManager = mockConfigManager(chain);

        var result = loader.loadAll(configManager);

        assertThat(result).hasSize(1);
        assertThat(result.get("srv").command()).isEqualTo("local-cmd");
    }

    @Test
    void shouldReturnEmptyWhenNoMcpServersConfigured() {
        ConfigChain chain = mockChain(null, null, null);
        ConfigManager configManager = mockConfigManager(chain);

        var result = loader.loadAll(configManager);

        assertThat(result).isEmpty();
    }

    @Test
    void shouldReturnEmptyWhenSettingsHaveNullMcpServers() {
        var userSettings = new SettingsFile();
        // mcpServers is null by default

        ConfigChain chain = mockChain(userSettings, null, null);
        ConfigManager configManager = mockConfigManager(chain);

        var result = loader.loadAll(configManager);

        assertThat(result).isEmpty();
    }

    @Test
    void shouldLoadFromRawMap() {
        var servers = Map.of(
                "s1", new McpServerConfig("stdio", "cmd1", List.of(), Map.of(), null, null),
                "s2", new McpServerConfig("stdio", "cmd2", List.of(), Map.of(), null, null));

        var result = loader.loadFrom(servers);

        assertThat(result).hasSize(2);
        assertThat(result).containsKey("s1");
        assertThat(result).containsKey("s2");
    }

    @Test
    void shouldReturnEmptyForNullRawMap() {
        var result = loader.loadFrom(null);
        assertThat(result).isEmpty();
    }

    private ConfigChain mockChain(SettingsFile globalSettings, SettingsFile projectSettings, SettingsFile localSettings) {
        ConfigChain chain = mock(ConfigChain.class);
        when(chain.getSettings(SettingsSource.GLOBAL))
                .thenReturn(Optional.ofNullable(globalSettings));
        when(chain.getSettings(SettingsSource.PROJECT))
                .thenReturn(Optional.ofNullable(projectSettings));
        when(chain.getSettings(SettingsSource.LOCAL))
                .thenReturn(Optional.ofNullable(localSettings));
        return chain;
    }

    private ConfigManager mockConfigManager(ConfigChain chain) {
        ConfigManager cm = mock(ConfigManager.class);
        when(cm.getChain()).thenReturn(chain);
        return cm;
    }
}
