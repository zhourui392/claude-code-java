package com.claudecode.api.error;

/**
 * Represents an API error response.
 */
public record ApiError(int statusCode, String message, String type) {

    public ApiError {
        if (message == null) {
            message = "Unknown error";
        }
        if (type == null) {
            type = "error";
        }
    }

    /**
     * Whether this error represents a rate limit (429).
     */
    public boolean isRateLimit() {
        return statusCode == 429;
    }

    /**
     * Whether this error represents an overload (529).
     */
    public boolean isOverload() {
        return statusCode == 529;
    }

    /**
     * Whether this error represents an authentication failure.
     */
    public boolean isAuthError() {
        return statusCode == 401 || statusCode == 403;
    }
}
