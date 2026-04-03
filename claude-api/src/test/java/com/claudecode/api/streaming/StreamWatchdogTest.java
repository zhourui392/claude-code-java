package com.claudecode.api.streaming;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class StreamWatchdogTest {

    @Test
    void normalChunkFlowNoTimeout() {
        var warnings = new ArrayList<String>();
        var timedOut = new AtomicBoolean(false);

        // Use the testable constructor
        var watchdog = new StreamWatchdog(warnings::add, () -> timedOut.set(true),
                System::currentTimeMillis);

        // Simulate chunks arriving normally (within 45s)
        long now = System.currentTimeMillis();
        watchdog.recordChunkAt(now);
        watchdog.checkAt(now + 10_000); // 10s idle

        assertThat(watchdog.isStalled()).isFalse();
        assertThat(warnings).isEmpty();
        assertThat(timedOut.get()).isFalse();
    }

    @Test
    void warningAfter45Seconds() {
        var warnings = new ArrayList<String>();
        var timedOut = new AtomicBoolean(false);

        var watchdog = new StreamWatchdog(warnings::add, () -> timedOut.set(true),
                System::currentTimeMillis);

        long now = System.currentTimeMillis();
        watchdog.recordChunkAt(now);
        watchdog.checkAt(now + 50_000); // 50s idle

        assertThat(watchdog.isStalled()).isFalse();
        assertThat(warnings).hasSize(1);
        assertThat(warnings.get(0)).contains("Stream idle for 50s");
        assertThat(timedOut.get()).isFalse();
    }

    @Test
    void timeoutAfter90Seconds() {
        var warnings = new ArrayList<String>();
        var timedOut = new AtomicBoolean(false);

        var watchdog = new StreamWatchdog(warnings::add, () -> timedOut.set(true),
                System::currentTimeMillis);

        long now = System.currentTimeMillis();
        watchdog.recordChunkAt(now);
        watchdog.checkAt(now + 91_000); // 91s idle

        assertThat(watchdog.isStalled()).isTrue();
        assertThat(timedOut.get()).isTrue();
    }

    @Test
    void resetOnChunk() {
        var warnings = new ArrayList<String>();
        var timedOut = new AtomicBoolean(false);

        var watchdog = new StreamWatchdog(warnings::add, () -> timedOut.set(true),
                System::currentTimeMillis);

        long now = System.currentTimeMillis();
        watchdog.recordChunkAt(now);

        // Nearly timed out
        watchdog.checkAt(now + 89_000);
        assertThat(watchdog.isStalled()).isFalse();

        // Record a new chunk, resetting the timer
        watchdog.recordChunkAt(now + 89_000);

        // Check again 10s after the new chunk -- should be fine
        watchdog.checkAt(now + 99_000);
        assertThat(watchdog.isStalled()).isFalse();
        assertThat(timedOut.get()).isFalse();
    }

    @Test
    void closeStopsWatchdog() {
        try (var watchdog = new StreamWatchdog(s -> {}, () -> {})) {
            assertThat(watchdog.isClosed()).isFalse();
            watchdog.close();
            assertThat(watchdog.isClosed()).isTrue();
        }
    }

    @Test
    void closedWatchdogDoesNotFireCallbacks() {
        var timedOut = new AtomicBoolean(false);
        var watchdog = new StreamWatchdog(s -> {}, () -> timedOut.set(true),
                System::currentTimeMillis);

        long now = System.currentTimeMillis();
        watchdog.recordChunkAt(now);
        watchdog.close();

        // Even with a long idle time, closed watchdog should not fire
        watchdog.checkAt(now + 100_000);
        assertThat(timedOut.get()).isFalse();
    }

    @Test
    void recordChunkResetsStalled() {
        var watchdog = new StreamWatchdog(s -> {}, () -> {},
                System::currentTimeMillis);

        long now = System.currentTimeMillis();
        watchdog.recordChunkAt(now);
        watchdog.checkAt(now + 91_000);
        assertThat(watchdog.isStalled()).isTrue();

        // Recording a new chunk resets stalled
        watchdog.recordChunkAt(now + 91_000);
        assertThat(watchdog.isStalled()).isFalse();
    }

    @Test
    void idleTimeoutConstants() {
        assertThat(StreamWatchdog.IDLE_TIMEOUT_MS).isEqualTo(90_000);
        assertThat(StreamWatchdog.WARNING_TIMEOUT_MS).isEqualTo(45_000);
        assertThat(StreamWatchdog.CHECK_INTERVAL_MS).isEqualTo(5_000);
    }

    @Test
    void getLastChunkTime() {
        var watchdog = new StreamWatchdog(s -> {}, () -> {},
                System::currentTimeMillis);

        long now = System.currentTimeMillis();
        watchdog.recordChunkAt(now + 5000);
        assertThat(watchdog.getLastChunkTime()).isEqualTo(now + 5000);
    }

    @Test
    void realWatchdogCreateAndClose() {
        // Ensure the real watchdog with scheduler can be created and closed cleanly
        try (var watchdog = new StreamWatchdog(s -> {}, () -> {})) {
            watchdog.recordChunk();
            assertThat(watchdog.isStalled()).isFalse();
        }
    }
}
