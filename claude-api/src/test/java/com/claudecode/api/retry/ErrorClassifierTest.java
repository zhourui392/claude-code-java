package com.claudecode.api.retry;

import com.claudecode.api.error.ApiErrorCategory;
import com.claudecode.core.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorClassifierTest {

    @Test
    void classify429AsRetryable() {
        var error = new ApiException("Rate limited", 429);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.RETRYABLE);
    }

    @Test
    void classify529AsRetryable() {
        var error = new ApiException("Overloaded", 529);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.RETRYABLE);
    }

    @Test
    void classify503AsRetryable() {
        var error = new ApiException("Service unavailable", 503);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.RETRYABLE);
    }

    @ParameterizedTest
    @ValueSource(ints = {429, 529, 503})
    void retryableStatusCodes(int statusCode) {
        var error = new ApiException("Error", statusCode);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.RETRYABLE);
    }

    @Test
    void classify408AsRetryable() {
        var error = new ApiException("Request timeout", 408);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.RETRYABLE);
    }

    @Test
    void classify409AsRetryable() {
        var error = new ApiException("Lock timeout", 409);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.RETRYABLE);
    }

    @Test
    void classify5xxAsRetryable() {
        var error = new ApiException("Internal server error", 500);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.RETRYABLE);

        var error502 = new ApiException("Bad gateway", 502);
        assertThat(ErrorClassifier.classify(error502)).isEqualTo(ApiErrorCategory.RETRYABLE);
    }

    @Test
    void classify400AsUnrecoverable() {
        var error = new ApiException("Bad request", 400);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.UNRECOVERABLE);
    }

    @Test
    void classify400ContextOverflow() {
        var error = new ApiException("prompt is too long: 200000 tokens > 100000 maximum", 400);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.CONTEXT_OVERFLOW);
    }

    @Test
    void classify400ContextOverflowExceedLimit() {
        var error = new ApiException(
                "input length and `max_tokens` exceed context limit: 188059 + 20000 > 200000", 400);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.CONTEXT_OVERFLOW);
    }

    @Test
    void classify401AsAuthRetry() {
        // 401 → clear API key cache → retry with new client
        var error = new ApiException("Unauthorized", 401);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.AUTH_RETRY);
    }

    @Test
    void classify403AsUnrecoverable() {
        var error = new ApiException("Forbidden", 403);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.UNRECOVERABLE);
    }

    @Test
    void classify404AsUnrecoverable() {
        var error = new ApiException("Not found", 404);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.UNRECOVERABLE);
    }

    @Test
    void classify400WithNullMessageAsUnrecoverable() {
        var error = new ApiException(null, 400);
        assertThat(ErrorClassifier.classify(error)).isEqualTo(ApiErrorCategory.UNRECOVERABLE);
    }

    @Test
    void is529ErrorByStatusCode() {
        var error = new ApiException("Overloaded", 529);
        assertThat(ErrorClassifier.is529Error(error)).isTrue();
    }

    @Test
    void is529ErrorByMessageContent() {
        // SDK sometimes fails to pass 529 status, check message body
        var error = new ApiException("{\"type\":\"overloaded_error\"}", 500);
        assertThat(ErrorClassifier.is529Error(error)).isTrue();
    }

    @Test
    void is529ErrorFalseForOtherErrors() {
        var error = new ApiException("Rate limited", 429);
        assertThat(ErrorClassifier.is529Error(error)).isFalse();
    }
}
