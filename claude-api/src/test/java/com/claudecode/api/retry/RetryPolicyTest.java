package com.claudecode.api.retry;

import com.claudecode.core.exception.ApiException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RetryPolicyTest {

    @Test
    void defaultValues() {
        var policy = new RetryPolicy();
        assertThat(policy.getMaxRetries()).isEqualTo(10);
        assertThat(policy.getMaxConsecutive529()).isEqualTo(3);
        assertThat(policy.getFallbackModel()).isNull();
    }

    @Test
    void retryOn429() {
        var policy = new RetryPolicy();
        var error = new ApiException("Rate limited", 429);
        var decision = policy.shouldRetry(error, 0, 0);

        assertThat(decision).isInstanceOf(RetryPolicy.RetryDecision.Retry.class);
        assertThat(((RetryPolicy.RetryDecision.Retry) decision).delayMs()).isGreaterThan(0);
    }

    @Test
    void retryOn529() {
        var policy = new RetryPolicy();
        var error = new ApiException("Overloaded", 529);
        var decision = policy.shouldRetry(error, 0, 0);

        assertThat(decision).isInstanceOf(RetryPolicy.RetryDecision.Retry.class);
    }

    @Test
    void retryOn503() {
        var policy = new RetryPolicy();
        var error = new ApiException("Unavailable", 503);
        var decision = policy.shouldRetry(error, 0, 0);

        assertThat(decision).isInstanceOf(RetryPolicy.RetryDecision.Retry.class);
    }

    @Test
    void noRetryOn400() {
        var policy = new RetryPolicy();
        var error = new ApiException("Bad request", 400);
        var decision = policy.shouldRetry(error, 0, 0);

        assertThat(decision).isInstanceOf(RetryPolicy.RetryDecision.NoRetry.class);
    }

    @Test
    void noRetryOn401() {
        var policy = new RetryPolicy();
        var error = new ApiException("Unauthorized", 401);
        var decision = policy.shouldRetry(error, 0, 0);

        assertThat(decision).isInstanceOf(RetryPolicy.RetryDecision.NoRetry.class);
    }

    @Test
    void contextOverflowOn400PromptTooLong() {
        var policy = new RetryPolicy();
        var error = new ApiException("prompt is too long", 400);
        var decision = policy.shouldRetry(error, 0, 0);

        assertThat(decision).isInstanceOf(RetryPolicy.RetryDecision.ContextOverflow.class);
    }

    @Test
    void maxRetriesExhausted() {
        var policy = new RetryPolicy(3, 3, new BackoffStrategy(), null);
        var error = new ApiException("Rate limited", 429);
        var decision = policy.shouldRetry(error, 3, 0);

        assertThat(decision).isInstanceOf(RetryPolicy.RetryDecision.NoRetry.class);
        assertThat(((RetryPolicy.RetryDecision.NoRetry) decision).reason()).contains("Maximum retries");
    }

    @Test
    void consecutive529FallbackTrigger() {
        var policy = new RetryPolicy(10, 2, new BackoffStrategy(), "claude-3-haiku");
        var error = new ApiException("Overloaded", 529);

        // First 2 consecutive 529s should retry
        var decision1 = policy.shouldRetry(error, 0, 1);
        assertThat(decision1).isInstanceOf(RetryPolicy.RetryDecision.Retry.class);

        // 3rd consecutive 529 should trigger fallback (count > maxConsecutive529)
        var decision2 = policy.shouldRetry(error, 1, 2);
        assertThat(decision2).isInstanceOf(RetryPolicy.RetryDecision.Fallback.class);
        assertThat(((RetryPolicy.RetryDecision.Fallback) decision2).model()).isEqualTo("claude-3-haiku");
    }

    @Test
    void consecutive529WithoutFallbackModelRetries() {
        var policy = new RetryPolicy(10, 2, new BackoffStrategy(), null);
        var error = new ApiException("Overloaded", 529);

        // Without fallback model, keeps retrying even after consecutive 529s
        var decision = policy.shouldRetry(error, 1, 5);
        assertThat(decision).isInstanceOf(RetryPolicy.RetryDecision.Retry.class);
    }

    @Test
    void backoffDelayIncrease() {
        var backoff = new BackoffStrategy(1000, 60000, 0.0); // no jitter
        var policy = new RetryPolicy(10, 3, backoff, null);

        var error = new ApiException("Rate limited", 429);
        var d0 = (RetryPolicy.RetryDecision.Retry) policy.shouldRetry(error, 0, 0);
        var d1 = (RetryPolicy.RetryDecision.Retry) policy.shouldRetry(error, 1, 0);
        var d2 = (RetryPolicy.RetryDecision.Retry) policy.shouldRetry(error, 2, 0);

        assertThat(d0.delayMs()).isEqualTo(1000);
        assertThat(d1.delayMs()).isEqualTo(2000);
        assertThat(d2.delayMs()).isEqualTo(4000);
    }

    @Test
    void retryDecisionPatternMatching() {
        RetryPolicy.RetryDecision decision = RetryPolicy.RetryDecision.retry(1000);

        String result = switch (decision) {
            case RetryPolicy.RetryDecision.Retry r -> "retry:" + r.delayMs();
            case RetryPolicy.RetryDecision.NoRetry n -> "no:" + n.reason();
            case RetryPolicy.RetryDecision.Fallback f -> "fallback:" + f.model();
            case RetryPolicy.RetryDecision.ContextOverflow c -> "overflow:" + c.reason();
        };

        assertThat(result).isEqualTo("retry:1000");
    }

    @Test
    void negativeMaxRetriesThrows() {
        assertThatThrownBy(() -> new RetryPolicy(-1, 3, new BackoffStrategy(), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void negativeMaxConsecutive529Throws() {
        assertThatThrownBy(() -> new RetryPolicy(10, -1, new BackoffStrategy(), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nullBackoffUsesDefault() {
        var policy = new RetryPolicy(10, 3, null, null);
        assertThat(policy.getBackoff()).isNotNull();
    }
}
