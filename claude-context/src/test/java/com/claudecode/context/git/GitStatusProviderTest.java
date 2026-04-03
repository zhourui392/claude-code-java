package com.claudecode.context.git;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class GitStatusProviderTest {

    @TempDir
    Path tempDir;

    @Test
    void testIsGitRepoFalse() {
        var provider = new GitStatusProvider(tempDir);
        assertThat(provider.isGitRepo()).isFalse();
    }

    @Test
    void testIsGitRepoTrue() throws Exception {
        initGitRepo(tempDir);
        var provider = new GitStatusProvider(tempDir);
        assertThat(provider.isGitRepo()).isTrue();
    }

    @Test
    void testGetContextNull_notGitRepo() {
        var provider = new GitStatusProvider(tempDir);
        assertThat(provider.getContext()).isNull();
    }

    @Test
    void testGetContext() throws Exception {
        initGitRepo(tempDir);
        Files.writeString(tempDir.resolve("test.txt"), "hello");
        execGit(tempDir, "add", "test.txt");
        execGit(tempDir, "commit", "-m", "Initial commit");

        var provider = new GitStatusProvider(tempDir);
        var context = provider.getContext();

        assertThat(context).isNotNull();
        assertThat(context.branch()).isNotEmpty();
        assertThat(context.recentCommits()).isNotEmpty();
        assertThat(context.recentCommits().get(0)).contains("Initial commit");
    }

    @Test
    void testGetBranch() throws Exception {
        initGitRepo(tempDir);
        Files.writeString(tempDir.resolve("test.txt"), "hello");
        execGit(tempDir, "add", "test.txt");
        execGit(tempDir, "commit", "-m", "init");

        var provider = new GitStatusProvider(tempDir);
        assertThat(provider.getBranch()).isIn("master", "main");
    }

    @Test
    void testGetStatus() throws Exception {
        initGitRepo(tempDir);
        Files.writeString(tempDir.resolve("test.txt"), "hello");
        execGit(tempDir, "add", "test.txt");
        execGit(tempDir, "commit", "-m", "init");

        // Create an untracked file
        Files.writeString(tempDir.resolve("untracked.txt"), "new");

        var provider = new GitStatusProvider(tempDir);
        var status = provider.getStatus();
        assertThat(status).contains("untracked.txt");
    }

    @Test
    void testFindGitRoot() throws Exception {
        initGitRepo(tempDir);
        var subDir = tempDir.resolve("src").resolve("main");
        Files.createDirectories(subDir);

        var root = GitStatusProvider.findGitRoot(subDir);
        assertThat(root).isEqualTo(tempDir);
    }

    @Test
    void testFindGitRootNotFound() {
        var root = GitStatusProvider.findGitRoot(tempDir);
        assertThat(root).isNull();
    }

    @Test
    void testContextToPromptString() {
        var context = new GitContext("main",
            java.util.List.of("abc1234 Initial commit", "def5678 Add feature"),
            "M  src/App.java");

        var prompt = context.toPromptString();
        assertThat(prompt).contains("Current branch: main");
        assertThat(prompt).contains("Initial commit");
        assertThat(prompt).contains("Add feature");
        assertThat(prompt).contains("M  src/App.java");
    }

    @Test
    void testGetRecentCommits() throws Exception {
        initGitRepo(tempDir);
        Files.writeString(tempDir.resolve("a.txt"), "a");
        execGit(tempDir, "add", "a.txt");
        execGit(tempDir, "commit", "-m", "First");

        Files.writeString(tempDir.resolve("b.txt"), "b");
        execGit(tempDir, "add", "b.txt");
        execGit(tempDir, "commit", "-m", "Second");

        var provider = new GitStatusProvider(tempDir);
        var commits = provider.getRecentCommits(5);
        assertThat(commits).hasSize(2);
        assertThat(commits.get(0)).contains("Second");
        assertThat(commits.get(1)).contains("First");
    }

    private void initGitRepo(Path dir) throws Exception {
        execGit(dir, "init");
        execGit(dir, "config", "user.email", "test@test.com");
        execGit(dir, "config", "user.name", "Test");
    }

    private void execGit(Path dir, String... args) throws Exception {
        var cmd = new java.util.ArrayList<String>();
        cmd.add("git");
        cmd.addAll(java.util.List.of(args));
        var process = new ProcessBuilder(cmd)
            .directory(dir.toFile())
            .redirectErrorStream(true)
            .start();
        process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS);
    }
}
