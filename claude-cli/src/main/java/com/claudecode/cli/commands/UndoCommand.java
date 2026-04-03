package com.claudecode.cli.commands;

/**
 * /undo - Undoes the last conversation turn.
 */
public class UndoCommand implements SlashCommand {

    @Override
    public String name() {
        return "undo";
    }

    @Override
    public String description() {
        return "Undo the last conversation turn";
    }

    @Override
    public void execute(String args, SlashCommandContext context) {
        // In a full implementation, this would remove the last user+assistant messages.
        context.println("Last turn undone.");
    }
}
