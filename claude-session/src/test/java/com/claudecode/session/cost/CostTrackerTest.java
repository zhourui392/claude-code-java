package com.claudecode.session.cost;

import com.claudecode.core.message.Usage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CostTrackerTest {

    private CostTracker tracker;

    @BeforeEach
    void setUp() {
        tracker = new CostTracker();
    }

    @Test
    void testInitialState() {
        var state = tracker.getState();

        assertThat(state.totalCostUSD()).isEqualTo(0.0);
        assertThat(state.totalAPIDurationMs()).isEqualTo(0L);
        assertThat(state.totalToolDurationMs()).isEqualTo(0L);
        assertThat(state.modelUsage()).isEmpty();
    }

    @Test
    void testAddSingleCost() {
        var usage = new Usage(1000, 500, 0, 0);
        tracker.addCost("claude-sonnet-4-6", usage, 150);

        var state = tracker.getState();
        // input: 1000 * 3.0 / 1M = 0.003, output: 500 * 15.0 / 1M = 0.0075
        assertThat(state.totalCostUSD()).isCloseTo(0.0105, within(0.0001));
        assertThat(state.totalAPIDurationMs()).isEqualTo(150);
        assertThat(state.modelUsage()).containsKey("claude-sonnet-4-6");
    }

    @Test
    void testAddMultipleCosts() {
        var usage1 = new Usage(1000, 500, 0, 0);
        var usage2 = new Usage(2000, 1000, 0, 0);

        tracker.addCost("claude-sonnet-4-6", usage1, 100);
        tracker.addCost("claude-sonnet-4-6", usage2, 200);

        var state = tracker.getState();
        // Total input: 3000 * 3.0 / 1M = 0.009, total output: 1500 * 15.0 / 1M = 0.0225
        assertThat(state.totalCostUSD()).isCloseTo(0.0315, within(0.0001));
        assertThat(state.totalAPIDurationMs()).isEqualTo(300);

        var modelUsage = state.modelUsage().get("claude-sonnet-4-6");
        assertThat(modelUsage.inputTokens()).isEqualTo(3000);
        assertThat(modelUsage.outputTokens()).isEqualTo(1500);
    }

    @Test
    void testAddCostDifferentModels() {
        var usage1 = new Usage(1000, 500, 0, 0);
        var usage2 = new Usage(1000, 500, 0, 0);

        tracker.addCost("claude-sonnet-4-6", usage1, 100);
        tracker.addCost("claude-opus-4-6", usage2, 200);

        var state = tracker.getState();
        assertThat(state.modelUsage()).hasSize(2);
        assertThat(state.modelUsage()).containsKey("claude-sonnet-4-6");
        assertThat(state.modelUsage()).containsKey("claude-opus-4-6");

        // Opus costs more
        double sonnetCost = state.modelUsage().get("claude-sonnet-4-6").costUSD();
        double opusCost = state.modelUsage().get("claude-opus-4-6").costUSD();
        assertThat(opusCost).isGreaterThan(sonnetCost);
    }

    @Test
    void testFormatCost() {
        var usage = new Usage(1000, 500, 0, 0);
        tracker.addCost("claude-sonnet-4-6", usage, 5000);

        String formatted = tracker.formatCost();
        assertThat(formatted).contains("Total cost: $");
        assertThat(formatted).contains("API duration:");
        assertThat(formatted).contains("claude-sonnet-4-6");
    }

    @Test
    void testConcurrentAddCost() throws Exception {
        int threadCount = 20;
        int callsPerThread = 100;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        Usage usage = new Usage(100, 50, 0, 0);

        for (int t = 0; t < threadCount; t++) {
            executor.submit(() -> {
                try {
                    for (int i = 0; i < callsPerThread; i++) {
                        tracker.addCost("claude-sonnet-4-6", usage, 10);
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        var state = tracker.getState();
        int totalCalls = threadCount * callsPerThread;

        assertThat(state.totalAPIDurationMs()).isEqualTo((long) totalCalls * 10);
        var modelUsage = state.modelUsage().get("claude-sonnet-4-6");
        assertThat(modelUsage.inputTokens()).isEqualTo((long) totalCalls * 100);
        assertThat(modelUsage.outputTokens()).isEqualTo((long) totalCalls * 50);
    }

    @Test
    void testEmptyModelUsage() {
        var state = tracker.getState();
        assertThat(state.modelUsage()).isEmpty();
    }
}
