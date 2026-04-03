package com.claudecode.session.cost;

import com.claudecode.core.message.Usage;

import java.util.Map;

/**
 * Pricing table for Claude models.
 * Prices are in USD per 1M tokens.
 */
public final class ModelCostTable {

    private ModelCostTable() {
        // utility class
    }

    private static final Map<String, ModelPricing> PRICING = Map.of(
            "claude-opus-4-6", new ModelPricing(15.0, 75.0, 3.75, 15.0),
            "claude-sonnet-4-6", new ModelPricing(3.0, 15.0, 0.75, 3.0),
            "claude-haiku-4-5", new ModelPricing(0.80, 4.0, 0.20, 0.80)
    );

    /**
     * Calculate the cost for a given model and usage.
     */
    public static double calculateCost(String model, Usage usage) {
        var pricing = PRICING.getOrDefault(model, ModelPricing.DEFAULT);
        return (usage.inputTokens() * pricing.inputPer1M / 1_000_000.0)
                + (usage.outputTokens() * pricing.outputPer1M / 1_000_000.0)
                + (usage.cacheReadInputTokens() * pricing.cacheReadPer1M / 1_000_000.0)
                + (usage.cacheCreationInputTokens() * pricing.cacheWritePer1M / 1_000_000.0);
    }

    /**
     * Check if a model has known pricing.
     */
    public static boolean isKnownModel(String model) {
        return PRICING.containsKey(model);
    }

    record ModelPricing(
            double inputPer1M,
            double outputPer1M,
            double cacheReadPer1M,
            double cacheWritePer1M
    ) {
        static final ModelPricing DEFAULT = new ModelPricing(3.0, 15.0, 0.75, 3.0);
    }
}
