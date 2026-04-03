package com.claudecode.context;

import com.claudecode.context.claudemd.ClaudeMdDiscovery;
import com.claudecode.context.git.GitStatusProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ContextBuilderTest {

    @TempDir
    Path tempDir;

    @Test
    void testBuildSystemPrompt_noGitNoClaudeMd() {
        var discovery = new ClaudeMdDiscovery(tempDir.resolve("user"), tempDir, tempDir);
        var gitProvider = new GitStatusProvider(tempDir);
        var builder = new ContextBuilder(discovery, gitProvider, tempDir);

        var blocks = builder.buildSystemPrompt();

        assertThat(blocks).isNotEmpty();
        assertThat(blocks).anyMatch(b -> b.type().equals("environment"));
        assertThat(blocks).anyMatch(b -> b.type().equals("datetime"));
        assertThat(blocks).noneMatch(b -> b.type().equals("git"));
        assertThat(blocks).noneMatch(b -> b.type().equals("claude_md"));
    }

    @Test
    void testBuildSystemPrompt_withClaudeMd() throws IOException {
        Files.writeString(tempDir.resolve("CLAUDE.md"), "Always use TDD.");

        var discovery = new ClaudeMdDiscovery(tempDir.resolve("user"), tempDir, tempDir);
        var gitProvider = new GitStatusProvider(tempDir);
        var builder = new ContextBuilder(discovery, gitProvider, tempDir);

        var blocks = builder.buildSystemPrompt();

        assertThat(blocks).anyMatch(b ->
            b.type().equals("claude_md") && b.content().contains("Always use TDD."));
    }

    @Test
    void testBuildSystemPrompt_withGit() throws Exception {
        // Init git repo
        new ProcessBuilder("git", "init")
            .directory(tempDir.toFile()).redirectErrorStream(true).start().waitFor();
        new ProcessBuilder("git", "config", "user.email", "t@t.com")
            .directory(tempDir.toFile()).redirectErrorStream(true).start().waitFor();
        new ProcessBuilder("git", "config", "user.name", "T")
            .directory(tempDir.toFile()).redirectErrorStream(true).start().waitFor();
        Files.writeString(tempDir.resolve("f.txt"), "x");
        new ProcessBuilder("git", "add", "f.txt")
            .directory(tempDir.toFile()).redirectErrorStream(true).start().waitFor();
        new ProcessBuilder("git", "commit", "-m", "init")
            .directory(tempDir.toFile()).redirectErrorStream(true).start().waitFor();

        var discovery = new ClaudeMdDiscovery(tempDir.resolve("user"), tempDir, tempDir);
        var gitProvider = new GitStatusProvider(tempDir);
        var builder = new ContextBuilder(discovery, gitProvider, tempDir);

        var blocks = builder.buildSystemPrompt();

        assertThat(blocks).anyMatch(b ->
            b.type().equals("git") && b.content().contains("Current branch:"));
    }

    @Test
    void testBuildSystemPrompt_blockOrder() throws IOException {
        Files.writeString(tempDir.resolve("CLAUDE.md"), "Rules");

        var discovery = new ClaudeMdDiscovery(tempDir.resolve("user"), tempDir, tempDir);
        var gitProvider = new GitStatusProvider(tempDir);
        var builder = new ContextBuilder(discovery, gitProvider, tempDir);

        var blocks = builder.buildSystemPrompt();

        // Verify ordering by priority
        var sortedByPriority = blocks.stream()
            .sorted((a, b) -> Integer.compare(a.priority(), b.priority()))
            .toList();
        assertThat(blocks).isEqualTo(sortedByPriority);
    }

    @Test
    void testClearCache() throws IOException {
        Files.writeString(tempDir.resolve("CLAUDE.md"), "V1");

        var discovery = new ClaudeMdDiscovery(tempDir.resolve("user"), tempDir, tempDir);
        var gitProvider = new GitStatusProvider(tempDir);
        var builder = new ContextBuilder(discovery, gitProvider, tempDir);

        var first = builder.buildSystemPrompt();
        Files.writeString(tempDir.resolve("CLAUDE.md"), "V2");

        builder.clearCache();
        var second = builder.buildSystemPrompt();

        var claudeMdBlock = second.stream()
            .filter(b -> b.type().equals("claude_md"))
            .findFirst().orElseThrow();
        assertThat(claudeMdBlock.content()).contains("V2");
    }
}
