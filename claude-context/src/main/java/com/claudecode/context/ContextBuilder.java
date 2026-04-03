package com.claudecode.context;

import com.claudecode.context.claudemd.ClaudeMdDiscovery;
import com.claudecode.context.git.GitStatusProvider;
import com.claudecode.context.prompt.DateTimePrompt;
import com.claudecode.context.prompt.EnvironmentPrompt;
import com.claudecode.core.context.SystemPromptBlock;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Main context builder that assembles the system prompt from multiple sources.
 */
public class ContextBuilder {

    private final ClaudeMdDiscovery claudeMdDiscovery;
    private final GitStatusProvider gitProvider;
    private final Path workingDir;

    public ContextBuilder(ClaudeMdDiscovery claudeMdDiscovery,
                          GitStatusProvider gitProvider,
                          Path workingDir) {
        this.claudeMdDiscovery = claudeMdDiscovery;
        this.gitProvider = gitProvider;
        this.workingDir = workingDir;
    }

    /**
     * Builds the complete system prompt as a list of blocks.
     */
    public List<SystemPromptBlock> buildSystemPrompt() {
        var blocks = new ArrayList<SystemPromptBlock>();

        // 1. Environment info
        blocks.add(new SystemPromptBlock("environment",
            EnvironmentPrompt.build(workingDir, gitProvider.isGitRepo()), 1));

        // 2. CLAUDE.md content
        var claudeMdContent = claudeMdDiscovery.discoverAndProcess();
        if (!claudeMdContent.isEmpty()) {
            blocks.add(new SystemPromptBlock("claude_md", claudeMdContent, 3));
        }

        // 3. Git context
        var gitContext = gitProvider.getContext();
        if (gitContext != null) {
            blocks.add(new SystemPromptBlock("git", gitContext.toPromptString(), 4));
        }

        // 4. Date/time
        blocks.add(new SystemPromptBlock("datetime", DateTimePrompt.build(), 5));

        return blocks;
    }

    /**
     * Clears all caches (call when CWD changes).
     */
    public void clearCache() {
        claudeMdDiscovery.clearCache();
    }
}
