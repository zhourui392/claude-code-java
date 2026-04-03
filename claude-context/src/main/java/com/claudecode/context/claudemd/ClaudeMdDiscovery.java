package com.claudecode.context.claudemd;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Discovers and processes CLAUDE.md files from multiple levels.
 * Discovery hierarchy (high to low priority):
 * 1. User: ~/.claude/CLAUDE.md
 * 2. Project: {projectRoot}/CLAUDE.md and {projectRoot}/.claude/CLAUDE.md
 * 3. Local: {projectRoot}/.claude/.local.CLAUDE.md
 * 4. CWD ancestors up to project root
 */
public class ClaudeMdDiscovery {

    private final Path userConfigDir;
    private final Path projectRoot;
    private final Path cwd;
    private volatile String cachedContent;

    public ClaudeMdDiscovery(Path userConfigDir, Path projectRoot, Path cwd) {
        this.userConfigDir = userConfigDir;
        this.projectRoot = projectRoot;
        this.cwd = cwd;
    }

    public String discoverAndProcess() {
        if (cachedContent != null) {
            return cachedContent;
        }

        var files = discoverFiles();
        var sb = new StringBuilder();

        for (var file : files) {
            var content = processFile(file);
            if (!content.isEmpty()) {
                sb.append("# ").append(file.type().label())
                  .append(" (").append(file.path()).append(")\n\n");
                sb.append(content).append("\n\n");
            }
        }

        cachedContent = sb.toString().trim();
        return cachedContent;
    }

    public List<MemoryFileInfo> discoverFiles() {
        var files = new ArrayList<MemoryFileInfo>();

        // User-level
        if (userConfigDir != null) {
            addIfExists(files, MemoryType.USER, userConfigDir.resolve("CLAUDE.md"));
        }

        if (projectRoot != null) {
            // Project-level
            addIfExists(files, MemoryType.PROJECT, projectRoot.resolve("CLAUDE.md"));
            addIfExists(files, MemoryType.PROJECT, projectRoot.resolve(".claude").resolve("CLAUDE.md"));

            // Local-level
            addIfExists(files, MemoryType.LOCAL, projectRoot.resolve(".claude").resolve(".local.CLAUDE.md"));
        }

        // CWD ancestors (walk up from CWD to project root, exclusive)
        if (cwd != null && projectRoot != null) {
            var current = cwd.toAbsolutePath().normalize();
            var root = projectRoot.toAbsolutePath().normalize();
            while (current != null && !current.equals(root)) {
                addIfExists(files, MemoryType.PROJECT, current.resolve("CLAUDE.md"));
                current = current.getParent();
            }
        }

        return files;
    }

    private String processFile(MemoryFileInfo file) {
        try {
            var content = Files.readString(file.path());
            return ClaudeMdProcessor.process(content, projectRoot != null ? projectRoot : file.path().getParent());
        } catch (IOException e) {
            return "";
        }
    }

    private void addIfExists(List<MemoryFileInfo> files, MemoryType type, Path path) {
        if (Files.isRegularFile(path)) {
            files.add(new MemoryFileInfo(type, path));
        }
    }

    public void clearCache() {
        cachedContent = null;
    }
}
