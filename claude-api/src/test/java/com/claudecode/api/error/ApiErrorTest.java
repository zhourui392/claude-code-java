package com.claudecode.api.error;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApiErrorTest {

    @Test
    void createApiError() {
        var error = new ApiError(429, "Rate limited", "rate_limit_error");

        assertThat(error.statusCode()).isEqualTo(429);
        assertThat(error.message()).isEqualTo("Rate limited");
        assertThat(error.type()).isEqualTo("rate_limit_error");
    }

    @Test
    void nullMessageDefaultsToUnknown() {
        var error = new ApiError(500, null, "server_error");
        assertThat(error.message()).isEqualTo("Unknown error");
    }

    @Test
    void nullTypeDefaultsToError() {
        var error = new ApiError(500, "Something broke", null);
        assertThat(error.type()).isEqualTo("error");
    }

    @Test
    void isRateLimit() {
        assertThat(new ApiError(429, "Rate limited", "rate_limit_error").isRateLimit()).isTrue();
        assertThat(new ApiError(500, "Error", "error").isRateLimit()).isFalse();
    }

    @Test
    void isOverload() {
        assertThat(new ApiError(529, "Overloaded", "overloaded_error").isOverload()).isTrue();
        assertThat(new ApiError(429, "Rate limited", "rate_limit_error").isOverload()).isFalse();
    }

    @Test
    void isAuthError() {
        assertThat(new ApiError(401, "Unauthorized", "auth_error").isAuthError()).isTrue();
        assertThat(new ApiError(403, "Forbidden", "auth_error").isAuthError()).isTrue();
        assertThat(new ApiError(429, "Rate limited", "rate_limit_error").isAuthError()).isFalse();
    }

    @Test
    void recordEquality() {
        var error1 = new ApiError(429, "Rate limited", "rate_limit_error");
        var error2 = new ApiError(429, "Rate limited", "rate_limit_error");
        assertThat(error1).isEqualTo(error2);
    }

    @Test
    void recordToString() {
        var error = new ApiError(429, "Rate limited", "rate_limit_error");
        assertThat(error.toString()).contains("429");
        assertThat(error.toString()).contains("Rate limited");
    }

    @Test
    void bothNullsGetDefaults() {
        var error = new ApiError(500, null, null);
        assertThat(error.message()).isEqualTo("Unknown error");
        assertThat(error.type()).isEqualTo("error");
    }
}
