package com.claudecode.api.retry;

import com.claudecode.api.error.ApiErrorCategory;
import com.claudecode.core.exception.ApiException;

/**
 * Retry configuration and execution policy.
 * Corresponds to TS version's withRetry.ts.
 */
public class RetryPolicy {

    private final int maxRetries;
    private final int maxConsecutive529;
    private final BackoffStrategy backoff;
    private final String fallbackModel;

    /**
     * Creates a retry policy with default settings.
     */
    public RetryPolicy() {
        this(10, 3, new BackoffStrategy(), null);
    }

    /**
     * Creates a retry policy with custom settings.
     *
     * @param maxRetries maximum number of retries
     * @param maxConsecutive529 maximum consecutive 529 errors before fallback
     * @param backoff backoff strategy
     * @param fallbackModel model to fall back to (or null for no fallback)
     */
    public RetryPolicy(int maxRetries, int maxConsecutive529, BackoffStrategy backoff, String fallbackModel) {
        if (maxRetries < 0) throw new IllegalArgumentException("maxRetries must be non-negative");
        if (maxConsecutive529 < 0) throw new IllegalArgumentException("maxConsecutive529 must be non-negative");
        this.maxRetries = maxRetries;
        this.maxConsecutive529 = maxConsecutive529;
        this.backoff = backoff != null ? backoff : new BackoffStrategy();
        this.fallbackModel = fallbackModel;
    }

    /**
     * Determine whether a failed request should be retried.
     *
     * @param error the API exception
     * @param attempt the current attempt number (0-based)
     * @param consecutive529Count the count of consecutive 529 errors
     * @return the retry decision
     */
    public RetryDecision shouldRetry(ApiException error, int attempt, int consecutive529Count) {
        if (attempt >= maxRetries) {
            return RetryDecision.noRetry("Maximum retries (" + maxRetries + ") exhausted");
        }

        ApiErrorCategory category = ErrorClassifier.classify(error);

        return switch (category) {
            case RETRYABLE -> {
                if (error.statusCode() == 529) {
                    int newCount = consecutive529Count + 1;
                    if (newCount > maxConsecutive529 && fallbackModel != null) {
                        yield RetryDecision.fallback(fallbackModel,
                                "Consecutive 529 errors (" + newCount + ") exceeded threshold");
                    }
                }
                long delay = backoff.nextDelay(attempt);
                yield RetryDecision.retry(delay);
            }
            case CONTEXT_OVERFLOW -> RetryDecision.contextOverflow("Prompt is too long");
            case FALLBACK -> {
                if (fallbackModel != null) {
                    yield RetryDecision.fallback(fallbackModel, "Fallback triggered");
                }
                yield RetryDecision.noRetry("No fallback model configured");
            }
            case UNRECOVERABLE -> RetryDecision.noRetry("Unrecoverable error: " + error.statusCode());
        };
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public int getMaxConsecutive529() {
        return maxConsecutive529;
    }

    public BackoffStrategy getBackoff() {
        return backoff;
    }

    public String getFallbackModel() {
        return fallbackModel;
    }

    /**
     * Result of a retry decision.
     */
    public sealed interface RetryDecision {
        record Retry(long delayMs) implements RetryDecision {}
        record NoRetry(String reason) implements RetryDecision {}
        record Fallback(String model, String reason) implements RetryDecision {}
        record ContextOverflow(String reason) implements RetryDecision {}

        static RetryDecision retry(long delayMs) { return new Retry(delayMs); }
        static RetryDecision noRetry(String reason) { return new NoRetry(reason); }
        static RetryDecision fallback(String model, String reason) { return new Fallback(model, reason); }
        static RetryDecision contextOverflow(String reason) { return new ContextOverflow(reason); }
    }
}
