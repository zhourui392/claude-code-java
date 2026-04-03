package com.claudecode.config;

import com.claudecode.core.config.SettingsSource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Main entry point for the configuration system.
 * Loads settings from all sources and builds a ConfigChain for priority-based resolution.
 * Thread-safe with volatile + synchronized.
 */
public class ConfigManager {

    private final Path projectRoot;
    private final SettingsFile cliOverrides;
    private final ConfigLoader loader;
    private volatile ConfigChain chain;

    /**
     * Creates a ConfigManager.
     *
     * @param projectRoot  the project root directory
     * @param cliOverrides CLI override settings, or null if none
     */
    public ConfigManager(Path projectRoot, SettingsFile cliOverrides) {
        this.projectRoot = projectRoot;
        this.cliOverrides = cliOverrides;
        this.loader = new ConfigLoader();
    }

    /**
     * Loads configuration from all sources and builds the config chain.
     */
    public synchronized void loadConfig() {
        List<ConfigSource> sources = new ArrayList<>();

        // Default (priority 0)
        sources.add(new ConfigSource(SettingsSource.DEFAULT, new SettingsFile(), 0));

        // User settings (priority 1)
        loader.load(ConfigPaths.getUserSettingsPath())
                .ifPresent(sf -> sources.add(new ConfigSource(SettingsSource.GLOBAL, sf, 1)));

        // Project settings (priority 2)
        loader.load(ConfigPaths.getProjectSettingsPath(projectRoot))
                .ifPresent(sf -> sources.add(new ConfigSource(SettingsSource.PROJECT, sf, 2)));

        // Local settings (priority 3)
        loader.load(ConfigPaths.getLocalSettingsPath(projectRoot))
                .ifPresent(sf -> sources.add(new ConfigSource(SettingsSource.LOCAL, sf, 3)));

        // CLI overrides (priority 5)
        if (cliOverrides != null) {
            sources.add(new ConfigSource(SettingsSource.CLI_ARG, cliOverrides, 5));
        }

        this.chain = new ConfigChain(sources);
    }

    /**
     * Returns the current config chain.
     *
     * @throws IllegalStateException if loadConfig() has not been called
     */
    public ConfigChain getChain() {
        ConfigChain c = this.chain;
        if (c == null) {
            throw new IllegalStateException("Config not loaded. Call loadConfig() first.");
        }
        return c;
    }

    /**
     * Reloads configuration from all sources.
     */
    public void reload() {
        loadConfig();
    }
}
