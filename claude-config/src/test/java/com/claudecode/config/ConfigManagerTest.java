package com.claudecode.config;

import com.claudecode.core.config.ConfigKey;
import com.claudecode.core.config.SettingsSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConfigManagerTest {

    private static final ConfigKey<String> MODEL_KEY =
            new ConfigKey<>("model", "The model to use", "default-model", String.class);

    @Test
    void getChain_beforeLoad_throwsIllegalState(@TempDir Path tempDir) {
        ConfigManager mgr = new ConfigManager(tempDir, null);
        assertThatThrownBy(mgr::getChain)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Config not loaded");
    }

    @Test
    void loadConfig_withNoFiles_returnsDefaultSource(@TempDir Path tempDir) {
        ConfigManager mgr = new ConfigManager(tempDir, null);
        mgr.loadConfig();

        ConfigChain chain = mgr.getChain();
        assertThat(chain.getAllSources()).isNotEmpty();
        // Should have at least the DEFAULT source
        assertThat(chain.getSettings(SettingsSource.DEFAULT)).isPresent();
    }

    @Test
    void loadConfig_loadsProjectSettings(@TempDir Path tempDir) throws Exception {
        Path claudeDir = tempDir.resolve(".claude");
        Files.createDirectories(claudeDir);
        Files.writeString(claudeDir.resolve("settings.json"), """
                {"model": "project-model"}
                """);

        ConfigManager mgr = new ConfigManager(tempDir, null);
        mgr.loadConfig();

        ConfigChain chain = mgr.getChain();
        assertThat(chain.getSettings(SettingsSource.PROJECT)).isPresent();
        assertThat(chain.resolve(MODEL_KEY)).isEqualTo("project-model");
    }

    @Test
    void loadConfig_loadsLocalSettings(@TempDir Path tempDir) throws Exception {
        Path claudeDir = tempDir.resolve(".claude");
        Files.createDirectories(claudeDir);
        Files.writeString(claudeDir.resolve(".local.settings.json"), """
                {"model": "local-model"}
                """);

        ConfigManager mgr = new ConfigManager(tempDir, null);
        mgr.loadConfig();

        ConfigChain chain = mgr.getChain();
        assertThat(chain.getSettings(SettingsSource.LOCAL)).isPresent();
        assertThat(chain.resolve(MODEL_KEY)).isEqualTo("local-model");
    }

    @Test
    void loadConfig_localOverridesProject(@TempDir Path tempDir) throws Exception {
        Path claudeDir = tempDir.resolve(".claude");
        Files.createDirectories(claudeDir);
        Files.writeString(claudeDir.resolve("settings.json"), """
                {"model": "project-model"}
                """);
        Files.writeString(claudeDir.resolve(".local.settings.json"), """
                {"model": "local-model"}
                """);

        ConfigManager mgr = new ConfigManager(tempDir, null);
        mgr.loadConfig();

        assertThat(mgr.getChain().resolve(MODEL_KEY)).isEqualTo("local-model");
    }

    @Test
    void loadConfig_cliOverridesAll(@TempDir Path tempDir) throws Exception {
        Path claudeDir = tempDir.resolve(".claude");
        Files.createDirectories(claudeDir);
        Files.writeString(claudeDir.resolve(".local.settings.json"), """
                {"model": "local-model"}
                """);

        SettingsFile cli = new SettingsFile();
        cli.setModel("cli-model");

        ConfigManager mgr = new ConfigManager(tempDir, cli);
        mgr.loadConfig();

        assertThat(mgr.getChain().resolve(MODEL_KEY)).isEqualTo("cli-model");
    }

    @Test
    void loadConfig_withoutCliOverrides_noCLISource(@TempDir Path tempDir) {
        ConfigManager mgr = new ConfigManager(tempDir, null);
        mgr.loadConfig();

        assertThat(mgr.getChain().getSettings(SettingsSource.CLI_ARG)).isEmpty();
    }

    @Test
    void reload_picksUpChanges(@TempDir Path tempDir) throws Exception {
        Path claudeDir = tempDir.resolve(".claude");
        Files.createDirectories(claudeDir);
        Path settingsFile = claudeDir.resolve("settings.json");
        Files.writeString(settingsFile, """
                {"model": "initial"}
                """);

        ConfigManager mgr = new ConfigManager(tempDir, null);
        mgr.loadConfig();
        assertThat(mgr.getChain().resolve(MODEL_KEY)).isEqualTo("initial");

        // Update the file
        Files.writeString(settingsFile, """
                {"model": "updated"}
                """);

        mgr.reload();
        assertThat(mgr.getChain().resolve(MODEL_KEY)).isEqualTo("updated");
    }

    @Test
    void loadConfig_malformedFile_stillLoads(@TempDir Path tempDir) throws Exception {
        Path claudeDir = tempDir.resolve(".claude");
        Files.createDirectories(claudeDir);
        Files.writeString(claudeDir.resolve("settings.json"), "NOT JSON");

        ConfigManager mgr = new ConfigManager(tempDir, null);
        mgr.loadConfig();

        // Should still work, just without the project source
        ConfigChain chain = mgr.getChain();
        assertThat(chain.getSettings(SettingsSource.PROJECT)).isEmpty();
        assertThat(chain.resolve(MODEL_KEY)).isEqualTo("default-model");
    }
}
