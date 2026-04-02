package com.claudecode.core.message;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class UsageTest {

    @Test
    void testEmptyUsage() {
        Usage empty = Usage.EMPTY;

        assertThat(empty.inputTokens()).isZero();
        assertThat(empty.outputTokens()).isZero();
        assertThat(empty.cacheReadInputTokens()).isZero();
        assertThat(empty.cacheCreationInputTokens()).isZero();
        assertThat(empty.totalTokens()).isZero();
    }

    @Test
    void testUsageCreation() {
        Usage usage = new Usage(100, 50, 20, 10);

        assertThat(usage.inputTokens()).isEqualTo(100);
        assertThat(usage.outputTokens()).isEqualTo(50);
        assertThat(usage.cacheReadInputTokens()).isEqualTo(20);
        assertThat(usage.cacheCreationInputTokens()).isEqualTo(10);
    }

    @Test
    void testTotalTokens() {
        Usage usage = new Usage(100, 50, 20, 10);

        assertThat(usage.totalTokens()).isEqualTo(150); // inputTokens + outputTokens
    }

    @Test
    void testUsageAddition() {
        Usage a = new Usage(100, 50, 20, 10);
        Usage b = new Usage(200, 100, 30, 15);

        Usage result = a.add(b);

        assertThat(result.inputTokens()).isEqualTo(300);
        assertThat(result.outputTokens()).isEqualTo(150);
        assertThat(result.cacheReadInputTokens()).isEqualTo(50);
        assertThat(result.cacheCreationInputTokens()).isEqualTo(25);
    }

    @Test
    void testUsageAddWithEmpty() {
        Usage usage = new Usage(100, 50, 20, 10);

        Usage result = usage.add(Usage.EMPTY);

        assertThat(result).isEqualTo(usage);
    }

    @Test
    void testEmptyAddWithUsage() {
        Usage usage = new Usage(100, 50, 20, 10);

        Usage result = Usage.EMPTY.add(usage);

        assertThat(result).isEqualTo(usage);
    }

    @Test
    void testUsageEquality() {
        Usage a = new Usage(100, 50, 20, 10);
        Usage b = new Usage(100, 50, 20, 10);

        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
    }

    @Test
    void testUsageInequality() {
        Usage a = new Usage(100, 50, 20, 10);
        Usage b = new Usage(200, 50, 20, 10);

        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void testNegativeTokensAllowed() {
        // No validation on negative values per spec - records allow them
        Usage usage = new Usage(-1, -1, -1, -1);
        assertThat(usage.totalTokens()).isEqualTo(-2);
    }
}
