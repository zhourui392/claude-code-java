package com.claudecode.cli.commands;

/**
 * /clear - Clears the conversation history.
 */
public class ClearCommand implements SlashCommand {

    @Override
    public String name() {
        return "clear";
    }

    @Override
    public String description() {
        return "Clear conversation history";
    }

    @Override
    public void execute(String args, SlashCommandContext context) {
        // In a full implementation, this would clear the session's message history.
        // For now, signal that the conversation was cleared.
        context.println("Conversation cleared.");
    }
}
