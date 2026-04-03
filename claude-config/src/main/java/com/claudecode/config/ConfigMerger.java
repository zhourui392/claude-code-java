package com.claudecode.config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Merges two SettingsFile instances with specific strategies:
 * - Scalars: override wins if non-null
 * - Maps: deep merge (override keys win)
 * - Lists: append
 */
public class ConfigMerger {

    /**
     * Merges the override settings on top of the base settings.
     *
     * @param base     the base settings (lower priority)
     * @param override the override settings (higher priority)
     * @return a new merged SettingsFile
     */
    public SettingsFile merge(SettingsFile base, SettingsFile override) {
        if (base == null) return override;
        if (override == null) return base;

        SettingsFile result = new SettingsFile();

        // Scalars: override wins if non-null
        result.setModel(override.getModel() != null ? override.getModel() : base.getModel());
        result.setCustomApiKey(override.getCustomApiKey() != null ? override.getCustomApiKey() : base.getCustomApiKey());
        result.setCustomBaseUrl(override.getCustomBaseUrl() != null ? override.getCustomBaseUrl() : base.getCustomBaseUrl());
        result.setMaxTokens(override.getMaxTokens() != null ? override.getMaxTokens() : base.getMaxTokens());
        result.setTemperature(override.getTemperature() != null ? override.getTemperature() : base.getTemperature());
        result.setSystemPrompt(override.getSystemPrompt() != null ? override.getSystemPrompt() : base.getSystemPrompt());

        // Maps: deep merge
        result.setPermissions(mergeMaps(base.getPermissions(), override.getPermissions()));
        result.setMcpServers(mergeMaps(base.getMcpServers(), override.getMcpServers()));

        // Hooks map: lists are appended
        result.setHooks(mergeHookMaps(base.getHooks(), override.getHooks()));

        return result;
    }

    private <V> Map<String, V> mergeMaps(Map<String, V> base, Map<String, V> override) {
        if (base == null && override == null) return null;
        if (base == null) return new HashMap<>(override);
        if (override == null) return new HashMap<>(base);

        Map<String, V> merged = new HashMap<>(base);
        merged.putAll(override);
        return merged;
    }

    private Map<String, List<HookRule>> mergeHookMaps(
            Map<String, List<HookRule>> base,
            Map<String, List<HookRule>> override
    ) {
        if (base == null && override == null) return null;
        if (base == null) return new HashMap<>(override);
        if (override == null) return new HashMap<>(base);

        Map<String, List<HookRule>> merged = new HashMap<>();

        // Start with all keys from base
        for (var entry : base.entrySet()) {
            merged.put(entry.getKey(), new ArrayList<>(entry.getValue()));
        }

        // Append override lists
        for (var entry : override.entrySet()) {
            merged.merge(entry.getKey(), new ArrayList<>(entry.getValue()), (existing, incoming) -> {
                var combined = new ArrayList<>(existing);
                combined.addAll(incoming);
                return combined;
            });
        }

        return merged;
    }
}
