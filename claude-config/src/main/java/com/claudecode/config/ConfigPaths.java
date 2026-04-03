package com.claudecode.config;

import java.nio.file.Path;

/**
 * Utility class for resolving configuration file paths.
 */
public final class ConfigPaths {

    private ConfigPaths() {
        // Utility class
    }

    /**
     * Returns the user configuration directory (~/.claude/).
     */
    public static Path getUserConfigDir() {
        return Path.of(System.getProperty("user.home"), ".claude");
    }

    /**
     * Returns the path to the user-level settings file (~/.claude/settings.json).
     */
    public static Path getUserSettingsPath() {
        return getUserConfigDir().resolve("settings.json");
    }

    /**
     * Returns the path to the project-level settings file ({projectRoot}/.claude/settings.json).
     */
    public static Path getProjectSettingsPath(Path projectRoot) {
        return projectRoot.resolve(".claude").resolve("settings.json");
    }

    /**
     * Returns the path to the local settings file ({projectRoot}/.claude/.local.settings.json).
     */
    public static Path getLocalSettingsPath(Path projectRoot) {
        return projectRoot.resolve(".claude").resolve(".local.settings.json");
    }
}
