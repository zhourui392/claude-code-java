package com.claudecode.cli.commands;

/**
 * Interface for slash commands in the REPL.
 */
public interface SlashCommand {

    /**
     * The command name (without the / prefix).
     */
    String name();

    /**
     * A short description of what this command does.
     */
    String description();

    /**
     * Optional argument hint for help display (e.g., "<instructions>").
     * Returns empty string if the command takes no arguments.
     */
    default String argumentHint() {
        return "";
    }

    /**
     * Whether this command is currently enabled and should appear in /help.
     */
    default boolean isEnabled() {
        return true;
    }

    /**
     * Execute the command.
     *
     * @param args    arguments passed after the command name
     * @param context the command execution context
     */
    void execute(String args, SlashCommandContext context);
}
