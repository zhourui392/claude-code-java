package com.claudecode.cli.commands;

/**
 * /help - Lists all available slash commands.
 */
public class HelpCommand implements SlashCommand {

    private final CommandRegistry registry;

    public HelpCommand(CommandRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String name() {
        return "help";
    }

    @Override
    public String description() {
        return "Show available commands";
    }

    @Override
    public void execute(String args, SlashCommandContext context) {
        var sb = new StringBuilder("Available commands:\n\n");
        for (String cmdName : registry.allCommandNames()) {
            SlashCommand cmd = registry.find(cmdName);
            sb.append("  /").append(cmdName);
            if (!cmd.argumentHint().isEmpty()) {
                sb.append(" ").append(cmd.argumentHint());
            }
            sb.append("\n    ").append(cmd.description()).append("\n\n");
        }
        context.println(sb.toString());
    }
}
