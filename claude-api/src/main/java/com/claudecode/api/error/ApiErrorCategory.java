package com.claudecode.api.error;

/**
 * Classification of API errors for retry decisions.
 */
public enum ApiErrorCategory {
    /** Error is transient and the request can be retried (429, 529, 503). */
    RETRYABLE,

    /** Error suggests falling back to an alternative model. */
    FALLBACK,

    /** Error cannot be recovered from and should not be retried (401, 403, etc.). */
    UNRECOVERABLE,

    /** The prompt is too long for the model's context window. */
    CONTEXT_OVERFLOW
}
