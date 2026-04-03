package com.claudecode.context.git;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Provides Git context information for the system prompt.
 */
public class GitStatusProvider {

    private final Path workingDir;

    public GitStatusProvider(Path workingDir) {
        this.workingDir = workingDir;
    }

    public GitContext getContext() {
        if (!isGitRepo()) {
            return null;
        }
        return new GitContext(
            getBranch(),
            getRecentCommits(5),
            getStatus()
        );
    }

    public boolean isGitRepo() {
        return findGitRoot(workingDir) != null;
    }

    /**
     * Find the .git root directory.
     * Supports both normal repos and worktrees.
     */
    public static Path findGitRoot(Path startPath) {
        var current = startPath.toAbsolutePath().normalize();
        while (current != null) {
            var gitDir = current.resolve(".git");
            if (Files.isDirectory(gitDir) || Files.isRegularFile(gitDir)) {
                return current;
            }
            current = current.getParent();
        }
        return null;
    }

    /**
     * Find canonical git root (resolves through worktrees to main repo).
     */
    public static Path findCanonicalGitRoot(Path startPath) {
        var root = findGitRoot(startPath);
        if (root == null) return null;

        var gitPath = root.resolve(".git");
        if (Files.isRegularFile(gitPath)) {
            try {
                var content = Files.readString(gitPath).trim();
                if (content.startsWith("gitdir:")) {
                    var gitdir = Path.of(content.substring(7).trim());
                    if (!gitdir.isAbsolute()) {
                        gitdir = root.resolve(gitdir).normalize();
                    }
                    var commondir = gitdir.resolve("commondir");
                    if (Files.exists(commondir)) {
                        var target = Files.readString(commondir).trim();
                        return gitdir.resolve(target).normalize().getParent();
                    }
                }
            } catch (Exception e) {
                // fallback
            }
        }
        return root;
    }

    public String getBranch() {
        return execGit("rev-parse", "--abbrev-ref", "HEAD").trim();
    }

    public List<String> getRecentCommits(int count) {
        var output = execGit("log", "--oneline", "-" + count);
        if (output.isEmpty()) return List.of();
        return output.lines().filter(l -> !l.isEmpty()).toList();
    }

    public String getStatus() {
        return execGit("status", "--short").trim();
    }

    private String execGit(String... args) {
        try {
            var cmd = new ArrayList<String>();
            cmd.add("git");
            cmd.addAll(List.of(args));
            var process = new ProcessBuilder(cmd)
                .directory(workingDir.toFile())
                .redirectErrorStream(true)
                .start();
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return "";
            }
            return new String(process.getInputStream().readAllBytes());
        } catch (Exception e) {
            return "";
        }
    }
}
