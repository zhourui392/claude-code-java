package com.claudecode.session.cost;

import com.claudecode.core.message.Usage;
import com.claudecode.core.session.CostState;
import com.claudecode.core.session.ModelUsage;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe cost accumulation tracker using AtomicReference.
 */
public class CostTracker {
    private static final CostState EMPTY = new CostState(0.0, 0L, 0L, Map.of());

    private final AtomicReference<CostState> state = new AtomicReference<>(EMPTY);

    /**
     * Add an API call cost.
     */
    public void addCost(String model, Usage usage, long apiDurationMs) {
        state.updateAndGet(prev -> {
            double cost = ModelCostTable.calculateCost(model, usage);

            var modelUsageMap = new HashMap<>(prev.modelUsage());
            ModelUsage newUsage = new ModelUsage(
                    usage.inputTokens(),
                    usage.outputTokens(),
                    usage.cacheReadInputTokens(),
                    usage.cacheCreationInputTokens(),
                    0L, // webSearchRequests
                    cost,
                    0L, // contextWindow
                    0L  // maxOutputTokens
            );
            modelUsageMap.merge(model, newUsage, CostTracker::mergeModelUsage);

            return new CostState(
                    prev.totalCostUSD() + cost,
                    prev.totalAPIDurationMs() + apiDurationMs,
                    prev.totalToolDurationMs(),
                    modelUsageMap
            );
        });
    }

    /**
     * Get the current cost state.
     */
    public CostState getState() {
        return state.get();
    }

    /**
     * Format cost information as a human-readable string.
     */
    public String formatCost() {
        return CostFormatter.format(state.get());
    }

    private static ModelUsage mergeModelUsage(ModelUsage a, ModelUsage b) {
        return new ModelUsage(
                a.inputTokens() + b.inputTokens(),
                a.outputTokens() + b.outputTokens(),
                a.cacheReadInputTokens() + b.cacheReadInputTokens(),
                a.cacheCreationInputTokens() + b.cacheCreationInputTokens(),
                a.webSearchRequests() + b.webSearchRequests(),
                a.costUSD() + b.costUSD(),
                Math.max(a.contextWindow(), b.contextWindow()),
                Math.max(a.maxOutputTokens(), b.maxOutputTokens())
        );
    }
}
