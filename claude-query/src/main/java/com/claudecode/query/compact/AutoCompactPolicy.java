package com.claudecode.query.compact;

import com.claudecode.core.message.Message;
import com.claudecode.query.context.TokenCounter;

import java.util.List;

/**
 * Policy for determining when automatic conversation compaction should occur.
 */
public class AutoCompactPolicy {

    private static final int AUTOCOMPACT_BUFFER_TOKENS = 13_000;
    private static final int WARNING_THRESHOLD_BUFFER_TOKENS = 20_000;
    private static final int MAX_CONSECUTIVE_FAILURES = 3;
    private static final long DEFAULT_CONTEXT_WINDOW = 200_000;

    private int consecutiveFailures = 0;
    private final long contextWindow;

    public AutoCompactPolicy() {
        this(DEFAULT_CONTEXT_WINDOW);
    }

    public AutoCompactPolicy(long contextWindow) {
        this.contextWindow = contextWindow;
    }

    public boolean shouldAutoCompact(List<Message> messages) {
        if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
            return false;
        }
        long estimatedTokens = TokenCounter.estimateTokens(messages);
        return (contextWindow - estimatedTokens) < AUTOCOMPACT_BUFFER_TOKENS;
    }

    public void recordFailure() {
        consecutiveFailures++;
    }

    public void recordSuccess() {
        consecutiveFailures = 0;
    }

    public TokenWarningState calculateWarningState(long tokenUsage) {
        long remaining = contextWindow - tokenUsage;
        double percentLeft = (double) remaining / contextWindow;

        return new TokenWarningState(
            percentLeft,
            remaining < WARNING_THRESHOLD_BUFFER_TOKENS,
            remaining < AUTOCOMPACT_BUFFER_TOKENS
        );
    }

    public record TokenWarningState(
        double percentLeft,
        boolean isAboveWarningThreshold,
        boolean isAboveAutoCompactThreshold
    ) {}
}
