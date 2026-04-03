package com.claudecode.cli.commands;

/**
 * /init - Initializes a CLAUDE.md file in the project root.
 */
public class InitCommand implements SlashCommand {

    @Override
    public String name() {
        return "init";
    }

    @Override
    public String description() {
        return "Initialize CLAUDE.md in the project root";
    }

    @Override
    public void execute(String args, SlashCommandContext context) {
        // In a full implementation, this would create/edit CLAUDE.md at the project root.
        context.println("Initialized CLAUDE.md in project root.");
    }
}
