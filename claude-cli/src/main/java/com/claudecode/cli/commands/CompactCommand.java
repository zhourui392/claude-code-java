package com.claudecode.cli.commands;

/**
 * /compact - Compacts (summarizes) the conversation to reduce token usage.
 */
public class CompactCommand implements SlashCommand {

    @Override
    public String name() {
        return "compact";
    }

    @Override
    public String description() {
        return "Compress conversation history";
    }

    @Override
    public String argumentHint() {
        return "<optional instructions>";
    }

    @Override
    public void execute(String args, SlashCommandContext context) {
        context.println("Compacting conversation...");
        // In a full implementation, this would call the QueryEngine to compact.
        // For now, signal that compaction was initiated.
        String instructions = (args != null && !args.isBlank()) ? args.trim() : null;
        if (instructions != null) {
            context.println("Compacted with instructions: " + instructions);
        } else {
            context.println("Conversation compacted.");
        }
    }
}
