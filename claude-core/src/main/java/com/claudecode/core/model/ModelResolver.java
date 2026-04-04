package com.claudecode.core.model;

import java.util.Map;

/**
 * Resolves model aliases to full model IDs.
 * Matches TS src/utils/model/model.ts parseUserSpecifiedModel().
 *
 * Supports short aliases like "opus", "sonnet", "haiku" and maps them
 * to the current default full model IDs.
 */
public final class ModelResolver {

    private static final Map<String, String> ALIASES = Map.of(
            "opus", "claude-opus-4-6-20250514",
            "sonnet", "claude-sonnet-4-6-20250605",
            "haiku", "claude-haiku-4-5-20251001",
            "best", "claude-opus-4-6-20250514"
    );

    /** Default model if none specified. */
    public static final String DEFAULT_MODEL = "claude-sonnet-4-6-20250605";

    private ModelResolver() {}

    /**
     * Resolve a model input to a full model ID.
     * If the input is an alias (opus, sonnet, haiku, best), returns the full ID.
     * Otherwise returns the input as-is (for custom model names).
     *
     * @param modelInput the model alias or full model ID (may be null)
     * @return the resolved full model ID
     */
    public static String resolve(String modelInput) {
        if (modelInput == null || modelInput.isBlank()) {
            return DEFAULT_MODEL;
        }
        String normalized = modelInput.trim().toLowerCase();
        return ALIASES.getOrDefault(normalized, modelInput.trim());
    }

    /**
     * Check if a string is a known model alias.
     */
    public static boolean isAlias(String input) {
        if (input == null) return false;
        return ALIASES.containsKey(input.trim().toLowerCase());
    }
}
