package com.claudecode.config;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigMergerTest {

    private final ConfigMerger merger = new ConfigMerger();

    @Test
    void merge_scalarOverride_overrideWins() {
        SettingsFile base = new SettingsFile();
        base.setModel("base-model");
        base.setMaxTokens(1000);

        SettingsFile override = new SettingsFile();
        override.setModel("override-model");

        SettingsFile result = merger.merge(base, override);

        assertThat(result.getModel()).isEqualTo("override-model");
        assertThat(result.getMaxTokens()).isEqualTo(1000); // base preserved when override is null
    }

    @Test
    void merge_scalarOverride_nullFallsToBase() {
        SettingsFile base = new SettingsFile();
        base.setTemperature(0.5);
        base.setSystemPrompt("base prompt");

        SettingsFile override = new SettingsFile();
        // all null

        SettingsFile result = merger.merge(base, override);
        assertThat(result.getTemperature()).isEqualTo(0.5);
        assertThat(result.getSystemPrompt()).isEqualTo("base prompt");
    }

    @Test
    void merge_allScalars_overrideWinsForNonNull() {
        SettingsFile base = new SettingsFile();
        base.setModel("base");
        base.setCustomApiKey("base-key");
        base.setCustomBaseUrl("base-url");
        base.setMaxTokens(100);
        base.setTemperature(0.1);
        base.setSystemPrompt("base-prompt");

        SettingsFile override = new SettingsFile();
        override.setModel("over");
        override.setCustomApiKey("over-key");
        override.setCustomBaseUrl("over-url");
        override.setMaxTokens(200);
        override.setTemperature(0.9);
        override.setSystemPrompt("over-prompt");

        SettingsFile result = merger.merge(base, override);
        assertThat(result.getModel()).isEqualTo("over");
        assertThat(result.getCustomApiKey()).isEqualTo("over-key");
        assertThat(result.getCustomBaseUrl()).isEqualTo("over-url");
        assertThat(result.getMaxTokens()).isEqualTo(200);
        assertThat(result.getTemperature()).isEqualTo(0.9);
        assertThat(result.getSystemPrompt()).isEqualTo("over-prompt");
    }

    @Test
    void merge_maps_deepMerge() {
        SettingsFile base = new SettingsFile();
        Map<String, PermissionSettings> basePerms = new HashMap<>();
        basePerms.put("bash", new PermissionSettings(List.of("ls"), List.of()));
        basePerms.put("read", new PermissionSettings(List.of("*"), List.of()));
        base.setPermissions(basePerms);

        SettingsFile override = new SettingsFile();
        Map<String, PermissionSettings> overPerms = new HashMap<>();
        overPerms.put("bash", new PermissionSettings(List.of("cat"), List.of("rm")));
        override.setPermissions(overPerms);

        SettingsFile result = merger.merge(base, override);

        assertThat(result.getPermissions()).containsKey("bash");
        assertThat(result.getPermissions()).containsKey("read"); // base key preserved
        // Override key wins
        assertThat(result.getPermissions().get("bash").alwaysAllow()).containsExactly("cat");
        assertThat(result.getPermissions().get("bash").alwaysDeny()).containsExactly("rm");
    }

    @Test
    void merge_maps_nullBase() {
        SettingsFile base = new SettingsFile();
        // permissions null

        SettingsFile override = new SettingsFile();
        Map<String, PermissionSettings> overPerms = new HashMap<>();
        overPerms.put("bash", new PermissionSettings(List.of("ls"), List.of()));
        override.setPermissions(overPerms);

        SettingsFile result = merger.merge(base, override);
        assertThat(result.getPermissions()).containsKey("bash");
    }

    @Test
    void merge_maps_nullOverride() {
        SettingsFile base = new SettingsFile();
        Map<String, PermissionSettings> basePerms = new HashMap<>();
        basePerms.put("bash", new PermissionSettings(List.of("ls"), List.of()));
        base.setPermissions(basePerms);

        SettingsFile override = new SettingsFile();
        // permissions null

        SettingsFile result = merger.merge(base, override);
        assertThat(result.getPermissions()).containsKey("bash");
    }

    @Test
    void merge_maps_bothNull() {
        SettingsFile base = new SettingsFile();
        SettingsFile override = new SettingsFile();

        SettingsFile result = merger.merge(base, override);
        assertThat(result.getPermissions()).isNull();
    }

    @Test
    void merge_hooks_listsAppended() {
        SettingsFile base = new SettingsFile();
        Map<String, List<HookRule>> baseHooks = new HashMap<>();
        baseHooks.put("onSave", List.of(new HookRule("fmt", null)));
        base.setHooks(baseHooks);

        SettingsFile override = new SettingsFile();
        Map<String, List<HookRule>> overHooks = new HashMap<>();
        overHooks.put("onSave", List.of(new HookRule("lint", null)));
        override.setHooks(overHooks);

        SettingsFile result = merger.merge(base, override);

        assertThat(result.getHooks().get("onSave")).hasSize(2);
        assertThat(result.getHooks().get("onSave").get(0).command()).isEqualTo("fmt");
        assertThat(result.getHooks().get("onSave").get(1).command()).isEqualTo("lint");
    }

    @Test
    void merge_hooks_disjointKeysPreserved() {
        SettingsFile base = new SettingsFile();
        Map<String, List<HookRule>> baseHooks = new HashMap<>();
        baseHooks.put("onSave", List.of(new HookRule("fmt", null)));
        base.setHooks(baseHooks);

        SettingsFile override = new SettingsFile();
        Map<String, List<HookRule>> overHooks = new HashMap<>();
        overHooks.put("onLoad", List.of(new HookRule("init", null)));
        override.setHooks(overHooks);

        SettingsFile result = merger.merge(base, override);

        assertThat(result.getHooks()).containsKey("onSave");
        assertThat(result.getHooks()).containsKey("onLoad");
    }

    @Test
    void merge_hooks_nullBase() {
        SettingsFile base = new SettingsFile();
        SettingsFile override = new SettingsFile();
        Map<String, List<HookRule>> overHooks = new HashMap<>();
        overHooks.put("onSave", List.of(new HookRule("fmt", null)));
        override.setHooks(overHooks);

        SettingsFile result = merger.merge(base, override);
        assertThat(result.getHooks()).containsKey("onSave");
    }

    @Test
    void merge_hooks_nullOverride() {
        SettingsFile base = new SettingsFile();
        Map<String, List<HookRule>> baseHooks = new HashMap<>();
        baseHooks.put("onSave", List.of(new HookRule("fmt", null)));
        base.setHooks(baseHooks);

        SettingsFile override = new SettingsFile();

        SettingsFile result = merger.merge(base, override);
        assertThat(result.getHooks()).containsKey("onSave");
    }

    @Test
    void merge_mcpServers_deepMerge() {
        SettingsFile base = new SettingsFile();
        Map<String, McpServerConfig> baseMcp = new HashMap<>();
        baseMcp.put("srv1", new McpServerConfig("stdio", "node", List.of("a.js"), null, null, null));
        base.setMcpServers(baseMcp);

        SettingsFile override = new SettingsFile();
        Map<String, McpServerConfig> overMcp = new HashMap<>();
        overMcp.put("srv2", new McpServerConfig("sse", null, null, null, "http://localhost", null));
        override.setMcpServers(overMcp);

        SettingsFile result = merger.merge(base, override);
        assertThat(result.getMcpServers()).containsKey("srv1");
        assertThat(result.getMcpServers()).containsKey("srv2");
    }

    @Test
    void merge_nullBase_returnsOverride() {
        SettingsFile override = new SettingsFile();
        override.setModel("over");

        SettingsFile result = merger.merge(null, override);
        assertThat(result.getModel()).isEqualTo("over");
    }

    @Test
    void merge_nullOverride_returnsBase() {
        SettingsFile base = new SettingsFile();
        base.setModel("base");

        SettingsFile result = merger.merge(base, null);
        assertThat(result.getModel()).isEqualTo("base");
    }
}
