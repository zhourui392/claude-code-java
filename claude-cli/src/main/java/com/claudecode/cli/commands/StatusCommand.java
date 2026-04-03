package com.claudecode.cli.commands;

import java.time.Duration;
import java.time.Instant;

/**
 * /status - Shows current session status.
 */
public class StatusCommand implements SlashCommand {

    @Override
    public String name() {
        return "status";
    }

    @Override
    public String description() {
        return "Show session status";
    }

    @Override
    public void execute(String args, SlashCommandContext context) {
        var state = context.sessionState();
        if (state == null) {
            context.println("No active session.");
            return;
        }

        var sb = new StringBuilder("Session Status:\n");
        sb.append("  Session ID: ").append(state.sessionId()).append("\n");
        sb.append("  Working Directory: ").append(state.cwd()).append("\n");

        Duration elapsed = Duration.between(state.startTime(), Instant.now());
        sb.append("  Duration: ").append(formatDuration(elapsed)).append("\n");
        sb.append("  Interactive: ").append(state.isInteractive()).append("\n");
        sb.append("  Total Cost: $").append(String.format("%.4f",
                state.costTracker().getState().totalCostUSD())).append("\n");

        context.println(sb.toString());
    }

    private String formatDuration(Duration d) {
        long minutes = d.toMinutes();
        long seconds = d.toSecondsPart();
        if (minutes > 0) {
            return minutes + "m " + seconds + "s";
        }
        return seconds + "s";
    }
}
