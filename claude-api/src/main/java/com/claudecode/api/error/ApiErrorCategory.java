package com.claudecode.api.error;

/**
 * Classification of API errors for retry decisions.
 * Matches TS version's shouldRetry() logic in withRetry.ts.
 */
public enum ApiErrorCategory {
    /** Error is transient and the request can be retried (429, 529, 503, 408, 409, 5xx). */
    RETRYABLE,

    /**
     * Authentication error that can be recovered by refreshing credentials.
     * 401 → clear API key cache, then create new client.
     * In TS: the retry loop calls clearApiKeyHelperCache() + getClient() to get a fresh client.
     */
    AUTH_RETRY,

    /** Error suggests falling back to an alternative model. */
    FALLBACK,

    /** Error cannot be recovered from and should not be retried (most 400, 403). */
    UNRECOVERABLE,

    /** The prompt is too long for the model's context window (400 with context overflow message). */
    CONTEXT_OVERFLOW
}
