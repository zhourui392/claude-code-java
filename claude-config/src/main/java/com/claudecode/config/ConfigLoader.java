package com.claudecode.config;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Loads SettingsFile instances from JSON files on disk.
 */
public class ConfigLoader {

    private static final Logger LOG = Logger.getLogger(ConfigLoader.class.getName());
    private final ObjectMapper objectMapper;

    public ConfigLoader() {
        this.objectMapper = new ObjectMapper();
    }

    public ConfigLoader(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Loads a SettingsFile from the given path.
     *
     * @param path the path to a settings JSON file
     * @return the parsed SettingsFile, or empty if the file is missing or malformed
     */
    public Optional<SettingsFile> load(Path path) {
        if (path == null || !Files.exists(path)) {
            return Optional.empty();
        }
        try {
            byte[] bytes = Files.readAllBytes(path);
            SettingsFile settings = objectMapper.readValue(bytes, SettingsFile.class);
            return Optional.of(settings);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Failed to load settings from " + path + ": " + e.getMessage(), e);
            return Optional.empty();
        }
    }
}
