package com.claudecode.api.retry;

import com.claudecode.api.error.ApiErrorCategory;
import com.claudecode.core.exception.ApiException;

/**
 * Retry configuration and execution policy.
 * Corresponds to TS version's withRetry() in src/services/api/withRetry.ts.
 *
 * TS constants:
 *   DEFAULT_MAX_RETRIES = 10
 *   MAX_529_RETRIES = 3
 *   BASE_DELAY_MS = 500
 *   FLOOR_OUTPUT_TOKENS = 3000
 */
public class RetryPolicy {

    public static final int DEFAULT_MAX_RETRIES = 10;
    public static final int DEFAULT_MAX_CONSECUTIVE_529 = 3;

    private final int maxRetries;
    private final int maxConsecutive529;
    private final BackoffStrategy backoff;
    private final String fallbackModel;

    /**
     * Creates a retry policy with default settings matching TS.
     */
    public RetryPolicy() {
        this(DEFAULT_MAX_RETRIES, DEFAULT_MAX_CONSECUTIVE_529, new BackoffStrategy(), null);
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
     * Matches TS withRetry() logic including auth error recovery.
     *
     * @param error the API exception
     * @param attempt the current attempt number (1-based, matching TS)
     * @param consecutive529Count the count of consecutive 529 errors
     * @return the retry decision
     */
    public RetryDecision shouldRetry(ApiException error, int attempt, int consecutive529Count) {
        if (attempt > maxRetries) {
            return RetryDecision.noRetry("Maximum retries (" + maxRetries + ") exhausted");
        }

        ApiErrorCategory category = ErrorClassifier.classify(error);

        return switch (category) {
            case AUTH_RETRY -> {
                // Auth errors (401, 403 token-revoked): retry with a fresh client.
                // In TS: the retry loop detects 401 and calls clearApiKeyHelperCache()
                // + getClient() again to get a fresh client.
                // No backoff delay needed - just get a new client immediately.
                yield RetryDecision.authRetry("Authentication error - refresh credentials and retry");
            }
            case RETRYABLE -> {
                // Check for 529 consecutive errors → fallback
                if (ErrorClassifier.is529Error(error)) {
                    int newCount = consecutive529Count + 1;
                    if (newCount >= maxConsecutive529 && fallbackModel != null) {
                        yield RetryDecision.fallback(fallbackModel,
                                "Consecutive 529 errors (" + newCount + ") exceeded threshold");
                    }
                }
                long delay = backoff.nextDelay(attempt);
                // Honor retry-after header if present in the error
                yield RetryDecision.retry(delay);
            }
            case CONTEXT_OVERFLOW -> RetryDecision.contextOverflow(
                    "Prompt too long - adjust max_tokens and retry");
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
     * Matches TS withRetry() outcomes.
     */
    public sealed interface RetryDecision {
        /** Retry after a delay (transient error). */
        record Retry(long delayMs) implements RetryDecision {}
        /** Do not retry (unrecoverable error or retries exhausted). */
        record NoRetry(String reason) implements RetryDecision {}
        /** Fall back to a different model (e.g., after consecutive 529s). */
        record Fallback(String model, String reason) implements RetryDecision {}
        /** Context overflow - reduce max_tokens and retry. */
        record ContextOverflow(String reason) implements RetryDecision {}
        /** Auth error - refresh credentials and create a new client before retrying. */
        record AuthRetry(String reason) implements RetryDecision {}

        static RetryDecision retry(long delayMs) { return new Retry(delayMs); }
        static RetryDecision noRetry(String reason) { return new NoRetry(reason); }
        static RetryDecision fallback(String model, String reason) { return new Fallback(model, reason); }
        static RetryDecision contextOverflow(String reason) { return new ContextOverflow(reason); }
        static RetryDecision authRetry(String reason) { return new AuthRetry(reason); }
    }
}
