package com.claudecode.core.session;

import java.util.Map;

public record CostState(
        double totalCostUSD,
        long totalAPIDurationMs,
        long totalToolDurationMs,
        Map<String, ModelUsage> modelUsage
) {
    public CostState {
        modelUsage = modelUsage == null ? Map.of() : Map.copyOf(modelUsage);
    }
}
