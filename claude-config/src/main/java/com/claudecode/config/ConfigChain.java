package com.claudecode.config;

import com.claudecode.core.config.ConfigKey;
import com.claudecode.core.config.SettingsSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Priority-ordered configuration chain that resolves values by checking
 * sources from highest to lowest priority.
 */
public class ConfigChain {

    private final List<ConfigSource> sources;

    /**
     * Creates a ConfigChain from the given sources, sorted by priority descending.
     */
    public ConfigChain(List<ConfigSource> sources) {
        var sorted = new ArrayList<>(sources);
        sorted.sort(Comparator.comparingInt(ConfigSource::priority).reversed());
        this.sources = Collections.unmodifiableList(sorted);
    }

    /**
     * Resolves a configuration key by checking each source in priority order.
     * Returns the first non-null value found, or the key's default value.
     */
    @SuppressWarnings("unchecked")
    public <T> T resolve(ConfigKey<T> key) {
        for (ConfigSource cs : sources) {
            SettingsFile sf = cs.settings();
            if (sf == null) continue;
            Object value = extractValue(sf, key.name());
            if (value != null) {
                return (T) value;
            }
        }
        return key.defaultValue();
    }

    /**
     * Returns the SettingsFile for a specific source, if present.
     */
    public Optional<SettingsFile> getSettings(SettingsSource source) {
        return sources.stream()
                .filter(cs -> cs.source() == source)
                .map(ConfigSource::settings)
                .findFirst();
    }

    /**
     * Returns all sources in priority order (highest first).
     */
    public List<ConfigSource> getAllSources() {
        return sources;
    }

    private Object extractValue(SettingsFile sf, String keyName) {
        return switch (keyName) {
            case "model" -> sf.getModel();
            case "customApiKey" -> sf.getCustomApiKey();
            case "customBaseUrl" -> sf.getCustomBaseUrl();
            case "maxTokens" -> sf.getMaxTokens();
            case "temperature" -> sf.getTemperature();
            case "systemPrompt" -> sf.getSystemPrompt();
            case "permissions" -> sf.getPermissions();
            case "hooks" -> sf.getHooks();
            case "mcpServers" -> sf.getMcpServers();
            default -> null;
        };
    }
}
