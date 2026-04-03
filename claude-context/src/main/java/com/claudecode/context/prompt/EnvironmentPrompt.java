package com.claudecode.context.prompt;

import java.nio.file.Path;

/**
 * Builds environment information for the system prompt.
 */
public final class EnvironmentPrompt {

    private EnvironmentPrompt() {}

    public static String build(Path workingDir, boolean isGitRepo) {
        return """
            - Platform: %s
            - Shell: %s
            - Working directory: %s
            - Is git repository: %s""".formatted(
                System.getProperty("os.name"),
                getShell(),
                workingDir.toAbsolutePath(),
                isGitRepo
            );
    }

    private static String getShell() {
        var shell = System.getenv("SHELL");
        return shell != null ? shell : "unknown";
    }
}
