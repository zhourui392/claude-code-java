package com.claudecode.api.retry;

import com.claudecode.api.error.ApiErrorCategory;
import com.claudecode.core.exception.ApiException;

/**
 * Classifies API exceptions into error categories for retry decisions.
 * Corresponds to TS version's shouldRetry() in withRetry.ts.
 *
 * Key differences from a naive classifier:
 * - 401 is AUTH_RETRY (triggers API key cache clear and client recreation)
 * - 408 (timeout) and 409 (lock timeout) are RETRYABLE
 * - 5xx errors are RETRYABLE
 * - 400 with "prompt is too long" is CONTEXT_OVERFLOW
 */
public final class ErrorClassifier {

    private ErrorClassifier() {}

    /**
     * Classify an API exception into an error category.
     *
     * @param error the API exception to classify
     * @return the error category
     */
    public static ApiErrorCategory classify(ApiException error) {
        int status = error.statusCode();

        // Rate limit and overload - always retryable
        if (status == 429 || status == 529 || status == 503) {
            return ApiErrorCategory.RETRYABLE;
        }

        // 400 - check for context overflow
        if (status == 400) {
            if (isContextOverflow(error)) {
                return ApiErrorCategory.CONTEXT_OVERFLOW;
            }
            return ApiErrorCategory.UNRECOVERABLE;
        }

        // 401 - authentication error, retryable (triggers API key cache clear + client recreation)
        if (status == 401) {
            return ApiErrorCategory.AUTH_RETRY;
        }

        // 403 - forbidden, not recoverable
        if (status == 403) {
            return ApiErrorCategory.UNRECOVERABLE;
        }

        // 408 - request timeout, retryable
        if (status == 408) {
            return ApiErrorCategory.RETRYABLE;
        }

        // 409 - lock timeout, retryable
        if (status == 409) {
            return ApiErrorCategory.RETRYABLE;
        }

        // 5xx - internal errors, retryable
        if (status >= 500) {
            return ApiErrorCategory.RETRYABLE;
        }

        return ApiErrorCategory.UNRECOVERABLE;
    }

    /**
     * Check if a 400 error is a context overflow (prompt too long).
     * TS: error.message.includes("prompt is too long") ||
     *     error.message.includes("input length and `max_tokens` exceed context limit")
     */
    private static boolean isContextOverflow(ApiException error) {
        String message = error.getMessage();
        return message != null && (
                message.contains("prompt is too long") ||
                message.contains("input length and `max_tokens` exceed context limit")
        );
    }

    /**
     * Check if an error is a 529 overloaded error.
     * TS also checks error.message for '"type":"overloaded_error"'
     * because the SDK sometimes fails to pass the 529 status during streaming.
     */
    public static boolean is529Error(ApiException error) {
        return error.statusCode() == 529 ||
                (error.getMessage() != null && error.getMessage().contains("\"type\":\"overloaded_error\""));
    }
}
