package com.claudecode.session.cost;

import com.claudecode.core.message.Usage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ModelCostTableTest {

    @Test
    void testOpusPricing() {
        // Opus: input $15/1M, output $75/1M
        var usage = new Usage(1_000_000, 1_000_000, 0, 0);
        double cost = ModelCostTable.calculateCost("claude-opus-4-6", usage);

        assertThat(cost).isCloseTo(90.0, within(0.001));
    }

    @Test
    void testSonnetPricing() {
        // Sonnet: input $3/1M, output $15/1M
        var usage = new Usage(1_000_000, 1_000_000, 0, 0);
        double cost = ModelCostTable.calculateCost("claude-sonnet-4-6", usage);

        assertThat(cost).isCloseTo(18.0, within(0.001));
    }

    @Test
    void testHaikuPricing() {
        // Haiku: input $0.80/1M, output $4.0/1M
        var usage = new Usage(1_000_000, 1_000_000, 0, 0);
        double cost = ModelCostTable.calculateCost("claude-haiku-4-5", usage);

        assertThat(cost).isCloseTo(4.80, within(0.001));
    }

    @Test
    void testUnknownModelDefaultPricing() {
        // Default: input $3/1M, output $15/1M (same as sonnet)
        var usage = new Usage(1_000_000, 1_000_000, 0, 0);
        double cost = ModelCostTable.calculateCost("unknown-model", usage);

        assertThat(cost).isCloseTo(18.0, within(0.001));
    }

    @Test
    void testZeroUsage() {
        double cost = ModelCostTable.calculateCost("claude-sonnet-4-6", Usage.EMPTY);
        assertThat(cost).isEqualTo(0.0);
    }

    @Test
    void testCacheTokensCost() {
        // Sonnet cache: read $0.75/1M, write $3.0/1M
        var usage = new Usage(0, 0, 1_000_000, 1_000_000);
        double cost = ModelCostTable.calculateCost("claude-sonnet-4-6", usage);

        assertThat(cost).isCloseTo(3.75, within(0.001));
    }

    @Test
    void testOpusCacheTokensCost() {
        // Opus cache: read $3.75/1M, write $15.0/1M
        var usage = new Usage(0, 0, 1_000_000, 1_000_000);
        double cost = ModelCostTable.calculateCost("claude-opus-4-6", usage);

        assertThat(cost).isCloseTo(18.75, within(0.001));
    }

    @Test
    void testLargeUsage() {
        var usage = new Usage(10_000_000, 5_000_000, 0, 0);
        double cost = ModelCostTable.calculateCost("claude-sonnet-4-6", usage);

        // input: 10M * 3/1M = 30, output: 5M * 15/1M = 75
        assertThat(cost).isCloseTo(105.0, within(0.001));
    }

    @Test
    void testIsKnownModel() {
        assertThat(ModelCostTable.isKnownModel("claude-opus-4-6")).isTrue();
        assertThat(ModelCostTable.isKnownModel("claude-sonnet-4-6")).isTrue();
        assertThat(ModelCostTable.isKnownModel("claude-haiku-4-5")).isTrue();
        assertThat(ModelCostTable.isKnownModel("unknown")).isFalse();
    }

    @Test
    void testMixedUsage() {
        // All token types with sonnet
        var usage = new Usage(1000, 500, 2000, 300);
        double cost = ModelCostTable.calculateCost("claude-sonnet-4-6", usage);

        // input: 1000 * 3/1M = 0.003
        // output: 500 * 15/1M = 0.0075
        // cacheRead: 2000 * 0.75/1M = 0.0015
        // cacheWrite: 300 * 3.0/1M = 0.0009
        double expected = 0.003 + 0.0075 + 0.0015 + 0.0009;
        assertThat(cost).isCloseTo(expected, within(0.00001));
    }
}
