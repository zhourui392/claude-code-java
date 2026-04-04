package com.claudecode.api.auth;

import com.claudecode.config.ConfigLoader;
import com.claudecode.config.ConfigPaths;
import com.claudecode.config.GlobalConfig;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Resolves the API key from multiple sources, matching TS auth.ts priority chain.
 *
 * Resolution order (matches TS getAnthropicApiKeyWithSource):
 * 1. ANTHROPIC_API_KEY environment variable
 * 2. apiKeyHelper — external command from ~/.claude/settings.json
 * 3. primaryApiKey — from global config (~/.claude/.config.json or ~/.claude.json)
 *
 * Note: macOS Keychain support (TS-specific) is not implemented.
 * The TS version also supports file descriptors (CLAUDE_CODE_API_KEY_FILE_DESCRIPTOR)
 * which are not implemented here.
 */
public class ApiKeyResolver {

    private static final Logger LOG = Logger.getLogger(ApiKeyResolver.class.getName());
    private static final long API_KEY_HELPER_TIMEOUT_SECONDS = 30;

    private final ObjectMapper objectMapper;

    public ApiKeyResolver() {
        this.objectMapper = new ObjectMapper();
    }

    public ApiKeyResolver(ObjectMapper objectMapper) {
        this.objectMapper = Objects.requireNonNull(objectMapper);
    }

    /**
     * Resolve the API key from all available sources.
     *
     * @return the resolved API key with its source, or null key if not found
     */
    public ApiKeyResolution resolve() {
        // 1. ANTHROPIC_API_KEY environment variable (highest priority)
        String envKey = System.getenv("ANTHROPIC_API_KEY");
        if (envKey != null && !envKey.isBlank()) {
            return new ApiKeyResolution(envKey, ApiKeySource.ANTHROPIC_API_KEY);
        }

        // 2. apiKeyHelper from settings.json (external command)
        String helperKey = resolveFromApiKeyHelper();
        if (helperKey != null && !helperKey.isBlank()) {
            return new ApiKeyResolution(helperKey, ApiKeySource.API_KEY_HELPER);
        }

        // 3. primaryApiKey from global config (~/.claude/.config.json or ~/.claude.json)
        String configKey = resolveFromGlobalConfig();
        if (configKey != null && !configKey.isBlank()) {
            return new ApiKeyResolution(configKey, ApiKeySource.CONFIG);
        }

        return new ApiKeyResolution(null, ApiKeySource.NONE);
    }

    /**
     * Try to resolve API key from the apiKeyHelper command in settings.json.
     * TS: getConfiguredApiKeyHelper() → getApiKeyFromApiKeyHelper()
     */
    private String resolveFromApiKeyHelper() {
        // Read apiKeyHelper from user settings
        String helperCommand = getApiKeyHelperCommand();
        if (helperCommand == null || helperCommand.isBlank()) {
            return null;
        }

        try {
            ProcessBuilder pb = new ProcessBuilder("sh", "-c", helperCommand);
            pb.redirectErrorStream(false);
            Process process = pb.start();

            boolean finished = process.waitFor(API_KEY_HELPER_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                LOG.warning("apiKeyHelper command timed out: " + helperCommand);
                return null;
            }

            if (process.exitValue() != 0) {
                LOG.warning("apiKeyHelper command exited with code " + process.exitValue());
                return null;
            }

            try (var reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String key = reader.readLine();
                return (key != null && !key.isBlank()) ? key.trim() : null;
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Error running apiKeyHelper: " + e.getMessage(), e);
            return null;
        }
    }

    /**
     * Get the apiKeyHelper command from user settings.
     */
    private String getApiKeyHelperCommand() {
        // Check user settings (~/.claude/settings.json)
        ConfigLoader loader = new ConfigLoader(objectMapper);
        return loader.load(ConfigPaths.getUserSettingsPath())
                .map(sf -> sf.getApiKeyHelper())
                .orElse(null);
    }

    /**
     * Try to resolve API key from the global config file.
     * TS: getGlobalConfig().primaryApiKey
     */
    private String resolveFromGlobalConfig() {
        Path configPath = ConfigPaths.getGlobalConfigPath();
        if (!Files.exists(configPath)) {
            return null;
        }
        try {
            byte[] bytes = Files.readAllBytes(configPath);
            GlobalConfig config = objectMapper.readValue(bytes, GlobalConfig.class);
            return config.getPrimaryApiKey();
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to read global config from " + configPath + ": " + e.getMessage(), e);
            return null;
        }
    }

    /**
     * Result of API key resolution.
     */
    public record ApiKeyResolution(String key, ApiKeySource source) {

        /**
         * Whether an API key was found.
         */
        public boolean hasKey() {
            return key != null && !key.isBlank();
        }
    }

    /**
     * Source of the resolved API key.
     * Matches TS ApiKeySource type in auth.ts.
     */
    public enum ApiKeySource {
        /** ANTHROPIC_API_KEY environment variable */
        ANTHROPIC_API_KEY,
        /** apiKeyHelper external command from settings.json */
        API_KEY_HELPER,
        /** primaryApiKey from global config (~/.claude/.config.json or ~/.claude.json) */
        CONFIG,
        /** No API key found */
        NONE
    }
}
