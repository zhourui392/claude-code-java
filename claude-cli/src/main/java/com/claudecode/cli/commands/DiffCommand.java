package com.claudecode.cli.commands;

/**
 * /diff - Shows file changes made during the session.
 */
public class DiffCommand implements SlashCommand {

    @Override
    public String name() {
        return "diff";
    }

    @Override
    public String description() {
        return "Show file changes made during this session";
    }

    @Override
    public void execute(String args, SlashCommandContext context) {
        // In a full implementation, this would show git diff or tracked file changes.
        context.println("No file changes recorded.");
    }
}
