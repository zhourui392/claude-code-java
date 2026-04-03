package com.claudecode.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigLoaderTest {

    private final ConfigLoader loader = new ConfigLoader();

    @Test
    void load_validFile(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("settings.json");
        Files.writeString(file, """
                {
                  "model": "claude-3-opus",
                  "maxTokens": 2048
                }
                """);

        Optional<SettingsFile> result = loader.load(file);

        assertThat(result).isPresent();
        assertThat(result.get().getModel()).isEqualTo("claude-3-opus");
        assertThat(result.get().getMaxTokens()).isEqualTo(2048);
    }

    @Test
    void load_missingFile_returnsEmpty(@TempDir Path tempDir) {
        Path nonExistent = tempDir.resolve("does-not-exist.json");
        Optional<SettingsFile> result = loader.load(nonExistent);
        assertThat(result).isEmpty();
    }

    @Test
    void load_nullPath_returnsEmpty() {
        Optional<SettingsFile> result = loader.load(null);
        assertThat(result).isEmpty();
    }

    @Test
    void load_malformedJson_returnsEmpty(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("bad.json");
        Files.writeString(file, "{ this is not valid json }}}");

        Optional<SettingsFile> result = loader.load(file);
        assertThat(result).isEmpty();
    }

    @Test
    void load_emptyJson_returnsSettingsWithNulls(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("empty.json");
        Files.writeString(file, "{}");

        Optional<SettingsFile> result = loader.load(file);

        assertThat(result).isPresent();
        assertThat(result.get().getModel()).isNull();
        assertThat(result.get().getMaxTokens()).isNull();
    }

    @Test
    void load_withUnknownFields_ignoresThem(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("settings.json");
        Files.writeString(file, """
                {
                  "model": "test",
                  "futureField": "should be ignored"
                }
                """);

        Optional<SettingsFile> result = loader.load(file);
        assertThat(result).isPresent();
        assertThat(result.get().getModel()).isEqualTo("test");
    }

    @Test
    void load_complexSettings(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("settings.json");
        Files.writeString(file, """
                {
                  "model": "opus",
                  "permissions": {
                    "bash": {
                      "alwaysAllow": ["ls"],
                      "alwaysDeny": []
                    }
                  },
                  "hooks": {
                    "onSave": [
                      {"command": "fmt", "timeout": 5000}
                    ]
                  },
                  "mcpServers": {
                    "srv": {
                      "type": "stdio",
                      "command": "node"
                    }
                  }
                }
                """);

        Optional<SettingsFile> result = loader.load(file);
        assertThat(result).isPresent();
        SettingsFile sf = result.get();
        assertThat(sf.getPermissions()).containsKey("bash");
        assertThat(sf.getHooks()).containsKey("onSave");
        assertThat(sf.getMcpServers()).containsKey("srv");
    }
}
