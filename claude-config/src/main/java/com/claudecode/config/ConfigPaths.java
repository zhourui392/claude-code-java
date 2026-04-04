package com.claudecode.config;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Utility class for resolving configuration file paths.
 * Matches TS: getClaudeConfigHomeDir() in envUtils.ts, getGlobalClaudeFile() in env.ts.
 */
public final class ConfigPaths {

    private ConfigPaths() {
        // Utility class
    }

    /**
     * Returns the user configuration directory.
     * TS: process.env.CLAUDE_CONFIG_DIR ?? join(homedir(), '.claude')
     */
    public static Path getUserConfigDir() {
        String configDir = System.getenv("CLAUDE_CONFIG_DIR");
        if (configDir != null && !configDir.isBlank()) {
            return Path.of(configDir);
        }
        return Path.of(System.getProperty("user.home"), ".claude");
    }

    /**
     * Returns the path to the global config file.
     * TS: getGlobalClaudeFile() in env.ts
     * - Legacy: ~/.claude/.config.json (if exists)
     * - Default: ~/.claude.json (at home dir)
     */
    public static Path getGlobalConfigPath() {
        Path legacyPath = getUserConfigDir().resolve(".config.json");
        if (Files.exists(legacyPath)) {
            return legacyPath;
        }
        // Default: ~/.claude.json at home dir (or CLAUDE_CONFIG_DIR)
        String configDir = System.getenv("CLAUDE_CONFIG_DIR");
        if (configDir != null && !configDir.isBlank()) {
            return Path.of(configDir, ".claude.json");
        }
        return Path.of(System.getProperty("user.home"), ".claude.json");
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
