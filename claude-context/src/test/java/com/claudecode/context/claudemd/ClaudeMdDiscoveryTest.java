package com.claudecode.context.claudemd;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ClaudeMdDiscoveryTest {

    @TempDir
    Path tempDir;

    @Test
    void testDiscoverNoFiles() {
        var discovery = new ClaudeMdDiscovery(tempDir.resolve("user"), tempDir, tempDir);
        var files = discovery.discoverFiles();
        assertThat(files).isEmpty();
    }

    @Test
    void testDiscoverUserLevel() throws IOException {
        var userDir = tempDir.resolve("user");
        Files.createDirectories(userDir);
        Files.writeString(userDir.resolve("CLAUDE.md"), "User rules");

        var discovery = new ClaudeMdDiscovery(userDir, tempDir, tempDir);
        var files = discovery.discoverFiles();

        assertThat(files).hasSize(1);
        assertThat(files.get(0).type()).isEqualTo(MemoryType.USER);
    }

    @Test
    void testDiscoverProjectLevel() throws IOException {
        Files.writeString(tempDir.resolve("CLAUDE.md"), "Project rules");

        var discovery = new ClaudeMdDiscovery(tempDir.resolve("user"), tempDir, tempDir);
        var files = discovery.discoverFiles();

        assertThat(files).hasSize(1);
        assertThat(files.get(0).type()).isEqualTo(MemoryType.PROJECT);
    }

    @Test
    void testDiscoverProjectDotClaudeLevel() throws IOException {
        var dotClaude = tempDir.resolve(".claude");
        Files.createDirectories(dotClaude);
        Files.writeString(dotClaude.resolve("CLAUDE.md"), "Dot claude rules");

        var discovery = new ClaudeMdDiscovery(tempDir.resolve("user"), tempDir, tempDir);
        var files = discovery.discoverFiles();

        assertThat(files).hasSize(1);
        assertThat(files.get(0).type()).isEqualTo(MemoryType.PROJECT);
    }

    @Test
    void testDiscoverLocalLevel() throws IOException {
        var dotClaude = tempDir.resolve(".claude");
        Files.createDirectories(dotClaude);
        Files.writeString(dotClaude.resolve(".local.CLAUDE.md"), "Local rules");

        var discovery = new ClaudeMdDiscovery(tempDir.resolve("user"), tempDir, tempDir);
        var files = discovery.discoverFiles();

        assertThat(files).hasSize(1);
        assertThat(files.get(0).type()).isEqualTo(MemoryType.LOCAL);
    }

    @Test
    void testDiscoverMultipleLevels() throws IOException {
        // User
        var userDir = tempDir.resolve("user");
        Files.createDirectories(userDir);
        Files.writeString(userDir.resolve("CLAUDE.md"), "User rules");

        // Project
        Files.writeString(tempDir.resolve("CLAUDE.md"), "Project rules");

        // Local
        var dotClaude = tempDir.resolve(".claude");
        Files.createDirectories(dotClaude);
        Files.writeString(dotClaude.resolve(".local.CLAUDE.md"), "Local rules");

        var discovery = new ClaudeMdDiscovery(userDir, tempDir, tempDir);
        var files = discovery.discoverFiles();

        assertThat(files).hasSize(3);
        assertThat(files.get(0).type()).isEqualTo(MemoryType.USER);
        assertThat(files.get(1).type()).isEqualTo(MemoryType.PROJECT);
        assertThat(files.get(2).type()).isEqualTo(MemoryType.LOCAL);
    }

    @Test
    void testDiscoverAndProcess() throws IOException {
        Files.writeString(tempDir.resolve("CLAUDE.md"), "Use Java 21 features.");

        var discovery = new ClaudeMdDiscovery(tempDir.resolve("user"), tempDir, tempDir);
        var result = discovery.discoverAndProcess();

        assertThat(result).contains("Use Java 21 features.");
        assertThat(result).contains("Project CLAUDE.md");
    }

    @Test
    void testCaching() throws IOException {
        Files.writeString(tempDir.resolve("CLAUDE.md"), "Original content");

        var discovery = new ClaudeMdDiscovery(tempDir.resolve("user"), tempDir, tempDir);
        var first = discovery.discoverAndProcess();

        // Modify file
        Files.writeString(tempDir.resolve("CLAUDE.md"), "Modified content");

        // Should return cached
        var second = discovery.discoverAndProcess();
        assertThat(second).isEqualTo(first);

        // Clear cache and re-read
        discovery.clearCache();
        var third = discovery.discoverAndProcess();
        assertThat(third).contains("Modified content");
    }

    @Test
    void testDiscoverCwdAncestors() throws IOException {
        // Create nested directory structure
        var subDir = tempDir.resolve("src").resolve("main");
        Files.createDirectories(subDir);
        Files.writeString(subDir.resolve("CLAUDE.md"), "Sub dir rules");

        var discovery = new ClaudeMdDiscovery(tempDir.resolve("user"), tempDir, subDir);
        var files = discovery.discoverFiles();

        // Should find the CLAUDE.md in src/main/ (CWD ancestor)
        assertThat(files).anyMatch(f ->
            f.path().toString().contains("src") && f.type() == MemoryType.PROJECT);
    }
}
