package com.claudecode.cli.repl;

/**
 * Detects and parses input types: slash commands, shell commands, and regular input.
 */
public final class InputHandler {

    private InputHandler() {
        // utility class
    }

    /**
     * Returns true if the input is a slash command (starts with /).
     */
    public static boolean isSlashCommand(String input) {
        if (input == null || input.isBlank()) {
            return false;
        }
        return input.trim().startsWith("/");
    }

    /**
     * Returns true if the input is a shell command (starts with !).
     */
    public static boolean isShellCommand(String input) {
        if (input == null || input.isBlank()) {
            return false;
        }
        return input.trim().startsWith("!");
    }

    /**
     * Parses a slash command input into [commandName, args].
     * For input "/help topic", returns ["help", "topic"].
     * For input "/exit", returns ["exit", ""].
     *
     * @param input the raw input string starting with /
     * @return a String array of [commandName, args]
     * @throws IllegalArgumentException if input is not a slash command
     */
    public static String[] parseSlashCommand(String input) {
        if (!isSlashCommand(input)) {
            throw new IllegalArgumentException("Not a slash command: " + input);
        }
        String trimmed = input.trim().substring(1); // remove leading /
        String[] parts = trimmed.split("\\s+", 2);
        String commandName = parts[0];
        String args = parts.length > 1 ? parts[1] : "";
        return new String[]{commandName, args};
    }

    /**
     * Parses a shell command input, stripping the leading !.
     * For input "!ls -la", returns "ls -la".
     *
     * @param input the raw input string starting with !
     * @return the shell command without the ! prefix
     * @throws IllegalArgumentException if input is not a shell command
     */
    public static String parseShellCommand(String input) {
        if (!isShellCommand(input)) {
            throw new IllegalArgumentException("Not a shell command: " + input);
        }
        return input.trim().substring(1).trim();
    }
}
