package com.claudecode.core.session;

public record ModelUsage(
        long inputTokens,
        long outputTokens,
        long cacheReadInputTokens,
        long cacheCreationInputTokens,
        long webSearchRequests,
        double costUSD,
        long contextWindow,
        long maxOutputTokens
) {
}
