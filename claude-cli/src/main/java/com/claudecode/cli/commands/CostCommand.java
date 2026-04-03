package com.claudecode.cli.commands;

/**
 * /cost - Shows cost summary for the current session.
 */
public class CostCommand implements SlashCommand {

    @Override
    public String name() {
        return "cost";
    }

    @Override
    public String description() {
        return "Show token usage and costs";
    }

    @Override
    public void execute(String args, SlashCommandContext context) {
        if (context.sessionState() != null && context.sessionState().costTracker() != null) {
            String formatted = context.sessionState().costTracker().formatCost();
            context.println(formatted);
        } else {
            context.println("No cost data available.");
        }
    }
}
