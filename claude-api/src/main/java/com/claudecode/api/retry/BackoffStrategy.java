package com.claudecode.api.retry;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Exponential backoff strategy with jitter for retry delays.
 */
public class BackoffStrategy {

    private final long baseDelayMs;
    private final long maxDelayMs;
    private final double jitterFactor;

    /**
     * Creates a backoff strategy with default settings.
     * Base delay: 500ms, max delay: 32s, jitter: 0.25
     * Matches TS version: BASE_DELAY_MS = 500, maxDelayMs = 32000
     */
    public BackoffStrategy() {
        this(500, 32_000, 0.25);
    }

    /**
     * Creates a backoff strategy with custom settings.
     *
     * @param baseDelayMs base delay in milliseconds
     * @param maxDelayMs  maximum delay in milliseconds
     * @param jitterFactor jitter factor (0.0 to 1.0)
     */
    public BackoffStrategy(long baseDelayMs, long maxDelayMs, double jitterFactor) {
        if (baseDelayMs <= 0) throw new IllegalArgumentException("baseDelayMs must be positive");
        if (maxDelayMs < baseDelayMs) throw new IllegalArgumentException("maxDelayMs must be >= baseDelayMs");
        if (jitterFactor < 0 || jitterFactor > 1) throw new IllegalArgumentException("jitterFactor must be between 0 and 1");
        this.baseDelayMs = baseDelayMs;
        this.maxDelayMs = maxDelayMs;
        this.jitterFactor = jitterFactor;
    }

    /**
     * Calculate the delay for the given attempt number (1-based, matching TS).
     * TS formula: baseDelay = min(BASE_DELAY_MS * 2^(attempt-1), maxDelayMs)
     *             jitter = random() * 0.25 * baseDelay  (additive only, not bidirectional)
     *             return baseDelay + jitter
     *
     * @param attempt the attempt number (1-based, matching TS withRetry)
     * @return the delay in milliseconds
     */
    public long nextDelay(int attempt) {
        // Exponential backoff: base * 2^(attempt-1), matching TS 1-based attempts
        long exponentialDelay = baseDelayMs * (1L << Math.min(Math.max(attempt - 1, 0), 20));
        long delay = Math.min(exponentialDelay, maxDelayMs);

        // Apply additive-only jitter (matching TS: Math.random() * 0.25 * baseDelay)
        if (jitterFactor > 0) {
            long jitterAmount = (long) (ThreadLocalRandom.current().nextDouble() * jitterFactor * delay);
            delay = delay + jitterAmount;
        }

        return delay;
    }

    /**
     * Calculate the delay without jitter (deterministic, for testing).
     *
     * @param attempt the attempt number (1-based)
     * @return the delay in milliseconds without jitter
     */
    public long nextDelayNoJitter(int attempt) {
        long exponentialDelay = baseDelayMs * (1L << Math.min(Math.max(attempt - 1, 0), 20));
        return Math.min(exponentialDelay, maxDelayMs);
    }

    /**
     * Get the base delay.
     */
    public long getBaseDelayMs() {
        return baseDelayMs;
    }

    /**
     * Get the maximum delay.
     */
    public long getMaxDelayMs() {
        return maxDelayMs;
    }

    /**
     * Get the base delay as a Duration.
     */
    public Duration getBaseDelay() {
        return Duration.ofMillis(baseDelayMs);
    }

    /**
     * Get the maximum delay as a Duration.
     */
    public Duration getMaxDelay() {
        return Duration.ofMillis(maxDelayMs);
    }
}
