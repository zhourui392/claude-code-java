package com.claudecode.cli.commands;

import com.claudecode.config.ConfigManager;
import com.claudecode.session.state.SessionState;

import java.io.PrintWriter;

/**
 * Context provided to slash commands during execution.
 * Contains references to key system components and output.
 */
public record SlashCommandContext(
    SessionState sessionState,
    ConfigManager configManager,
    PrintWriter output
) {
    /**
     * Write a line to the output.
     */
    public void println(String message) {
        output.println(message);
        output.flush();
    }

    /**
     * Write an error message to the output.
     */
    public void printError(String message) {
        output.println("Error: " + message);
        output.flush();
    }
}
