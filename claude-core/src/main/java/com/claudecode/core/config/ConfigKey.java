package com.claudecode.core.config;

import java.util.Objects;

/**
 * Generic configuration key with type safety.
 *
 * @param <T> The type of the configuration value
 */
public record ConfigKey<T>(
        String name,
        String description,
        T defaultValue,
        Class<T> type
) {
    public ConfigKey {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(type, "type must not be null");
    }
}
