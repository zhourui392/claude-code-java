package com.claudecode.session.cost;

import com.claudecode.core.session.CostState;

/**
 * Formats cost information for human-readable display.
 */
public final class CostFormatter {

    private CostFormatter() {
        // utility class
    }

    /**
     * Format a CostState into a human-readable string.
     */
    public static String format(CostState state) {
        var sb = new StringBuilder();
        sb.append("Total cost: $%.4f\n".formatted(state.totalCostUSD()));
        sb.append("API duration: %ds\n".formatted(state.totalAPIDurationMs() / 1000));

        if (!state.modelUsage().isEmpty()) {
            sb.append("\nBy model:\n");
            state.modelUsage().forEach((model, usage) -> {
                sb.append("  %s: $%.4f (%d input, %d output tokens)\n".formatted(
                        model, usage.costUSD(),
                        usage.inputTokens(), usage.outputTokens()));
            });
        }

        return sb.toString();
    }

    /**
     * Format a cost value as a dollar string.
     */
    public static String formatDollars(double costUSD) {
        if (costUSD < 0.01) {
            return "$%.4f".formatted(costUSD);
        }
        return "$%.2f".formatted(costUSD);
    }
}
