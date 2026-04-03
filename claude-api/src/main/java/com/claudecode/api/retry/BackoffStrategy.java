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
     * Base delay: 1s, max delay: 60s, jitter: 0.25
     */
    public BackoffStrategy() {
        this(1000, 60_000, 0.25);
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
     * Calculate the delay for the given attempt number (0-based).
     *
     * @param attempt the attempt number (0-based)
     * @return the delay in milliseconds
     */
    public long nextDelay(int attempt) {
        // Exponential backoff: base * 2^attempt
        long exponentialDelay = baseDelayMs * (1L << Math.min(attempt, 20));
        long delay = Math.min(exponentialDelay, maxDelayMs);

        // Apply jitter
        if (jitterFactor > 0) {
            long jitterRange = (long) (delay * jitterFactor);
            long jitter = ThreadLocalRandom.current().nextLong(-jitterRange, jitterRange + 1);
            delay = Math.max(baseDelayMs, delay + jitter);
            delay = Math.min(delay, maxDelayMs);
        }

        return delay;
    }

    /**
     * Calculate the delay without jitter (deterministic, for testing).
     *
     * @param attempt the attempt number (0-based)
     * @return the delay in milliseconds without jitter
     */
    public long nextDelayNoJitter(int attempt) {
        long exponentialDelay = baseDelayMs * (1L << Math.min(attempt, 20));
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
