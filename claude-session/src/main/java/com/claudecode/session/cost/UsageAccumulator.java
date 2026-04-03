package com.claudecode.session.cost;

import com.claudecode.core.message.Usage;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Accumulates Usage across multiple API calls in a thread-safe manner.
 */
public class UsageAccumulator {
    private final AtomicReference<Usage> accumulated = new AtomicReference<>(Usage.EMPTY);

    /**
     * Add usage from an API call.
     */
    public void add(Usage usage) {
        accumulated.updateAndGet(prev -> prev.add(usage));
    }

    /**
     * Get the accumulated usage.
     */
    public Usage get() {
        return accumulated.get();
    }

    /**
     * Reset the accumulator to zero.
     */
    public void reset() {
        accumulated.set(Usage.EMPTY);
    }

    /**
     * Get the total number of tokens (input + output).
     */
    public long totalTokens() {
        return accumulated.get().totalTokens();
    }
}
