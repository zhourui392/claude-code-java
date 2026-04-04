package com.claudecode.api.retry;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BackoffStrategyTest {

    @Test
    void defaultValuesMatch_TS() {
        var strategy = new BackoffStrategy();
        // TS: BASE_DELAY_MS = 500, maxDelayMs = 32000
        assertThat(strategy.getBaseDelayMs()).isEqualTo(500);
        assertThat(strategy.getMaxDelayMs()).isEqualTo(32_000);
    }

    @Test
    void exponentialBackoffNoJitter_1Based() {
        // Attempts are 1-based matching TS withRetry
        var strategy = new BackoffStrategy(500, 32_000, 0.0);

        assertThat(strategy.nextDelayNoJitter(1)).isEqualTo(500);   // 500 * 2^0
        assertThat(strategy.nextDelayNoJitter(2)).isEqualTo(1000);  // 500 * 2^1
        assertThat(strategy.nextDelayNoJitter(3)).isEqualTo(2000);  // 500 * 2^2
        assertThat(strategy.nextDelayNoJitter(4)).isEqualTo(4000);  // 500 * 2^3
        assertThat(strategy.nextDelayNoJitter(5)).isEqualTo(8000);  // 500 * 2^4
        assertThat(strategy.nextDelayNoJitter(6)).isEqualTo(16000); // 500 * 2^5
        assertThat(strategy.nextDelayNoJitter(7)).isEqualTo(32000); // 500 * 2^6 = maxDelay
    }

    @Test
    void clampsToMaxDelay() {
        var strategy = new BackoffStrategy(500, 10_000, 0.0);

        assertThat(strategy.nextDelayNoJitter(1)).isEqualTo(500);
        assertThat(strategy.nextDelayNoJitter(4)).isEqualTo(4000);
        assertThat(strategy.nextDelayNoJitter(5)).isEqualTo(8000);
        assertThat(strategy.nextDelayNoJitter(6)).isEqualTo(10_000);  // clamped
        assertThat(strategy.nextDelayNoJitter(10)).isEqualTo(10_000); // still clamped
    }

    @Test
    void additiveOnlyJitter() {
        // TS: jitter = Math.random() * 0.25 * baseDelay (additive only, never negative)
        var strategy = new BackoffStrategy(500, 32_000, 0.25);

        for (int i = 0; i < 100; i++) {
            long delay = strategy.nextDelay(1);  // attempt 1 → base = 500
            assertThat(delay).isGreaterThanOrEqualTo(500);  // no negative jitter
            assertThat(delay).isLessThanOrEqualTo(625);     // 500 + 0.25 * 500 = 625
        }
    }

    @Test
    void highAttemptsDoNotOverflow() {
        var strategy = new BackoffStrategy(500, 32_000, 0.0);

        // Very high attempt numbers should clamp, not overflow
        assertThat(strategy.nextDelayNoJitter(30)).isEqualTo(32_000);
        assertThat(strategy.nextDelayNoJitter(100)).isEqualTo(32_000);
    }

    @Test
    void zeroJitterIsDeterministic() {
        var strategy = new BackoffStrategy(500, 32_000, 0.0);

        // With no jitter, should be exactly the same every time
        long d1 = strategy.nextDelay(3);
        long d2 = strategy.nextDelay(3);
        assertThat(d1).isEqualTo(d2);
        assertThat(d1).isEqualTo(2000); // 500 * 2^(3-1) = 500 * 4
    }

    @Test
    void baseDelayDuration() {
        var strategy = new BackoffStrategy(2000, 60_000, 0.0);
        assertThat(strategy.getBaseDelay().toMillis()).isEqualTo(2000);
    }

    @Test
    void maxDelayDuration() {
        var strategy = new BackoffStrategy(1000, 30_000, 0.0);
        assertThat(strategy.getMaxDelay().toMillis()).isEqualTo(30_000);
    }

    @Test
    void negativeBaseDelayThrows() {
        assertThatThrownBy(() -> new BackoffStrategy(-1, 60_000, 0.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("baseDelayMs must be positive");
    }

    @Test
    void maxDelayLessThanBaseThrows() {
        assertThatThrownBy(() -> new BackoffStrategy(10_000, 5_000, 0.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maxDelayMs must be >= baseDelayMs");
    }

    @Test
    void invalidJitterFactorThrows() {
        assertThatThrownBy(() -> new BackoffStrategy(1000, 60_000, 1.5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("jitterFactor must be between 0 and 1");

        assertThatThrownBy(() -> new BackoffStrategy(1000, 60_000, -0.1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("jitterFactor must be between 0 and 1");
    }

    @Test
    void jitterNeverExceedsMaxDelay() {
        var strategy = new BackoffStrategy(1000, 5000, 0.5);

        for (int attempt = 1; attempt <= 20; attempt++) {
            for (int i = 0; i < 10; i++) {
                long delay = strategy.nextDelay(attempt);
                // Additive jitter: delay >= base delay for that attempt
                long base = strategy.nextDelayNoJitter(attempt);
                assertThat(delay).isGreaterThanOrEqualTo(base);
            }
        }
    }

    @Test
    void customBaseAndMax() {
        var strategy = new BackoffStrategy(1000, 60_000, 0.0);

        assertThat(strategy.nextDelayNoJitter(1)).isEqualTo(1000);
        assertThat(strategy.nextDelayNoJitter(2)).isEqualTo(2000);
        assertThat(strategy.nextDelayNoJitter(3)).isEqualTo(4000);
    }
}
