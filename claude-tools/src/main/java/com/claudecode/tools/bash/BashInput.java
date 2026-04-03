package com.claudecode.tools.bash;

/**
 * Input record for BashTool.
 */
public record BashInput(
        String command,
        String description,
        int timeout,
        boolean runInBackground
) {
    public BashInput {
        if (command == null || command.isBlank()) {
            throw new IllegalArgumentException("command must not be null or blank");
        }
        if (timeout <= 0) {
            timeout = 120_000;
        }
    }

    public BashInput(String command) {
        this(command, null, 120_000, false);
    }
}
