package com.claudecode.session.cost;

import com.claudecode.core.session.CostState;
import com.claudecode.core.session.ModelUsage;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CostFormatterTest {

    @Test
    void testFormatSingleModel() {
        var modelUsage = new ModelUsage(1000, 500, 0, 0, 0, 0.0105, 0, 0);
        var state = new CostState(0.0105, 5000, 0,
                Map.of("claude-sonnet-4-6", modelUsage));

        String formatted = CostFormatter.format(state);

        assertThat(formatted).contains("Total cost: $0.0105");
        assertThat(formatted).contains("API duration: 5s");
        assertThat(formatted).contains("claude-sonnet-4-6");
        assertThat(formatted).contains("1000 input");
        assertThat(formatted).contains("500 output");
    }

    @Test
    void testFormatMultipleModels() {
        var sonnetUsage = new ModelUsage(1000, 500, 0, 0, 0, 0.0105, 0, 0);
        var opusUsage = new ModelUsage(2000, 1000, 0, 0, 0, 0.105, 0, 0);
        var state = new CostState(0.1155, 10000, 0,
                Map.of("claude-sonnet-4-6", sonnetUsage, "claude-opus-4-6", opusUsage));

        String formatted = CostFormatter.format(state);

        assertThat(formatted).contains("Total cost: $0.1155");
        assertThat(formatted).contains("claude-sonnet-4-6");
        assertThat(formatted).contains("claude-opus-4-6");
    }

    @Test
    void testFormatZeroCost() {
        var state = new CostState(0.0, 0, 0, Map.of());

        String formatted = CostFormatter.format(state);

        assertThat(formatted).contains("Total cost: $0.0000");
        assertThat(formatted).contains("API duration: 0s");
        assertThat(formatted).doesNotContain("By model:");
    }

    @Test
    void testFormatLargeCost() {
        var modelUsage = new ModelUsage(10_000_000, 5_000_000, 0, 0, 0, 105.0, 0, 0);
        var state = new CostState(105.0, 300000, 0,
                Map.of("claude-sonnet-4-6", modelUsage));

        String formatted = CostFormatter.format(state);

        assertThat(formatted).contains("Total cost: $105.0000");
        assertThat(formatted).contains("API duration: 300s");
    }

    @Test
    void testFormatWithDuration() {
        var state = new CostState(0.05, 65000, 30000, Map.of());

        String formatted = CostFormatter.format(state);

        assertThat(formatted).contains("API duration: 65s");
    }

    @Test
    void testFormatDollarsSmallAmount() {
        assertThat(CostFormatter.formatDollars(0.001)).isEqualTo("$0.0010");
    }

    @Test
    void testFormatDollarsLargeAmount() {
        assertThat(CostFormatter.formatDollars(1.50)).isEqualTo("$1.50");
    }
}
