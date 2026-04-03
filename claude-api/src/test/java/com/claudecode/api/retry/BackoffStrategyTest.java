package com.claudecode.api.retry;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BackoffStrategyTest {

    @Test
    void defaultValues() {
        var strategy = new BackoffStrategy();
        assertThat(strategy.getBaseDelayMs()).isEqualTo(1000);
        assertThat(strategy.getMaxDelayMs()).isEqualTo(60_000);
    }

    @Test
    void exponentialBackoffNoJitter() {
        var strategy = new BackoffStrategy(1000, 60_000, 0.0);

        assertThat(strategy.nextDelayNoJitter(0)).isEqualTo(1000);
        assertThat(strategy.nextDelayNoJitter(1)).isEqualTo(2000);
        assertThat(strategy.nextDelayNoJitter(2)).isEqualTo(4000);
        assertThat(strategy.nextDelayNoJitter(3)).isEqualTo(8000);
        assertThat(strategy.nextDelayNoJitter(4)).isEqualTo(16000);
        assertThat(strategy.nextDelayNoJitter(5)).isEqualTo(32000);
    }

    @Test
    void clampsToMaxDelay() {
        var strategy = new BackoffStrategy(1000, 10_000, 0.0);

        assertThat(strategy.nextDelayNoJitter(0)).isEqualTo(1000);
        assertThat(strategy.nextDelayNoJitter(3)).isEqualTo(8000);
        assertThat(strategy.nextDelayNoJitter(4)).isEqualTo(10_000); // clamped
        assertThat(strategy.nextDelayNoJitter(10)).isEqualTo(10_000); // still clamped
    }

    @Test
    void withJitterStaysInBounds() {
        var strategy = new BackoffStrategy(1000, 60_000, 0.25);

        for (int i = 0; i < 100; i++) {
            long delay = strategy.nextDelay(0);
            assertThat(delay).isGreaterThanOrEqualTo(750);  // base - 25%
            assertThat(delay).isLessThanOrEqualTo(1250);    // base + 25%
        }
    }

    @Test
    void highAttemptsDoNotOverflow() {
        var strategy = new BackoffStrategy(1000, 60_000, 0.0);

        // Very high attempt numbers should clamp, not overflow
        assertThat(strategy.nextDelayNoJitter(30)).isEqualTo(60_000);
        assertThat(strategy.nextDelayNoJitter(100)).isEqualTo(60_000);
    }

    @Test
    void zeroJitterIsDeterministic() {
        var strategy = new BackoffStrategy(500, 30_000, 0.0);

        // With no jitter, should be exactly the same every time
        long d1 = strategy.nextDelay(2);
        long d2 = strategy.nextDelay(2);
        assertThat(d1).isEqualTo(d2);
        assertThat(d1).isEqualTo(2000); // 500 * 2^2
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
    void jitterNeverExceedsMax() {
        var strategy = new BackoffStrategy(1000, 5000, 0.5);

        for (int attempt = 0; attempt < 20; attempt++) {
            for (int i = 0; i < 10; i++) {
                long delay = strategy.nextDelay(attempt);
                assertThat(delay).isGreaterThanOrEqualTo(strategy.getBaseDelayMs());
                assertThat(delay).isLessThanOrEqualTo(strategy.getMaxDelayMs());
            }
        }
    }
}
