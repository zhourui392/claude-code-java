package com.claudecode.config;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Loads environment variables from settings.json env section and merges them
 * with actual system environment variables.
 *
 * Matches TS managedEnv.ts: settings.json env values are applied as overrides
 * on top of real environment variables (real env takes precedence if set).
 */
public class SettingsEnvLoader {

    private static final Logger LOG = Logger.getLogger(SettingsEnvLoader.class.getName());

    private final Map<String, String> mergedEnv;

    /**
     * Load and merge environment: real System.getenv() + settings.json env section.
     * Settings env values only apply if the real env doesn't already have the key.
     */
    public SettingsEnvLoader() {
        this.mergedEnv = new HashMap<>(System.getenv());

        ConfigLoader loader = new ConfigLoader();
        Optional<SettingsFile> settings = loader.load(ConfigPaths.getUserSettingsPath());
        settings.ifPresent(sf -> {
            Map<String, String> envMap = sf.getEnv();
            if (envMap != null) {
                for (var entry : envMap.entrySet()) {
                    // Settings env overrides (matching TS behavior: settings env IS applied,
                    // real env vars set explicitly would override in a real process,
                    // but since we can't modify System.getenv(), we merge with settings taking
                    // lower priority than explicit env vars)
                    String key = entry.getKey();
                    String value = entry.getValue();
                    if (value != null) {
                        // Only override if not already set in real env
                        mergedEnv.putIfAbsent(key, value);
                    }
                }
                LOG.fine(() -> "Applied " + envMap.size() + " env vars from settings.json");
            }
        });
    }

    /**
     * Get an environment variable, checking settings.json env as fallback.
     */
    public String get(String key) {
        return mergedEnv.get(key);
    }

    /**
     * Get an environment variable with a default value.
     */
    public String getOrDefault(String key, String defaultValue) {
        return mergedEnv.getOrDefault(key, defaultValue);
    }

    /**
     * Get the full merged environment map (unmodifiable).
     */
    public Map<String, String> getAll() {
        return Collections.unmodifiableMap(mergedEnv);
    }

    /**
     * Get the settings model (from settings.json model field).
     */
    public String getSettingsModel() {
        ConfigLoader loader = new ConfigLoader();
        return loader.load(ConfigPaths.getUserSettingsPath())
                .map(SettingsFile::getModel)
                .orElse(null);
    }
}
