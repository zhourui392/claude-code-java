package com.claudecode.api.retry;

import com.claudecode.api.error.ApiErrorCategory;
import com.claudecode.core.exception.ApiException;

/**
 * Classifies API exceptions into error categories for retry decisions.
 * Corresponds to TS version's categorizeRetryableAPIError().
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
        return switch (error.statusCode()) {
            case 429, 529, 503 -> ApiErrorCategory.RETRYABLE;
            case 400 -> {
                if (isContextOverflow(error)) {
                    yield ApiErrorCategory.CONTEXT_OVERFLOW;
                }
                yield ApiErrorCategory.UNRECOVERABLE;
            }
            case 401, 403 -> ApiErrorCategory.UNRECOVERABLE;
            default -> ApiErrorCategory.UNRECOVERABLE;
        };
    }

    /**
     * Check if a 400 error is a context overflow (prompt too long).
     */
    private static boolean isContextOverflow(ApiException error) {
        String message = error.getMessage();
        return message != null && message.contains("prompt is too long");
    }
}
