package com.claudecode.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigPathsTest {

    @Test
    void getUserConfigDir_pointsToHomeDotClaude() {
        Path dir = ConfigPaths.getUserConfigDir();
        assertThat(dir).isEqualTo(Path.of(System.getProperty("user.home"), ".claude"));
    }

    @Test
    void getUserSettingsPath_isSettingsJsonInsideConfigDir() {
        Path path = ConfigPaths.getUserSettingsPath();
        assertThat(path).isEqualTo(ConfigPaths.getUserConfigDir().resolve("settings.json"));
        assertThat(path.getFileName().toString()).isEqualTo("settings.json");
    }

    @Test
    void getProjectSettingsPath_resolvesUnderProjectRoot() {
        Path projectRoot = Path.of("/tmp/myproject");
        Path path = ConfigPaths.getProjectSettingsPath(projectRoot);
        assertThat(path).isEqualTo(projectRoot.resolve(".claude").resolve("settings.json"));
    }

    @Test
    void getLocalSettingsPath_resolvesUnderProjectRoot() {
        Path projectRoot = Path.of("/tmp/myproject");
        Path path = ConfigPaths.getLocalSettingsPath(projectRoot);
        assertThat(path).isEqualTo(projectRoot.resolve(".claude").resolve(".local.settings.json"));
    }

    @Test
    void paths_areConsistentWithEachOther() {
        Path projectRoot = Path.of("/home/user/project");
        Path projectSettings = ConfigPaths.getProjectSettingsPath(projectRoot);
        Path localSettings = ConfigPaths.getLocalSettingsPath(projectRoot);
        // Both should share the same parent directory
        assertThat(projectSettings.getParent()).isEqualTo(localSettings.getParent());
    }
}
