package com.claudecode.config;

import com.claudecode.core.config.SettingsSource;

/**
 * A configuration source binding a SettingsFile to its origin and priority.
 *
 * @param source   the origin of this configuration
 * @param settings the loaded settings
 * @param priority the priority (higher wins)
 */
public record ConfigSource(
        SettingsSource source,
        SettingsFile settings,
        int priority
) {
}
