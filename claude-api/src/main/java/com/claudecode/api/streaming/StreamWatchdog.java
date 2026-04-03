package com.claudecode.api.streaming;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Monitors stream idle timeout. If more than 90 seconds pass without
 * receiving a chunk, the stream is considered stalled.
 */
public class StreamWatchdog implements AutoCloseable {

    static final long IDLE_TIMEOUT_MS = 90_000;
    static final long WARNING_TIMEOUT_MS = 45_000;
    static final long CHECK_INTERVAL_MS = 5_000;

    private final ScheduledExecutorService scheduler;
    private final ScheduledFuture<?> checkFuture;
    private final Consumer<String> onWarning;
    private final Runnable onTimeout;
    private volatile long lastChunkTime;
    private volatile boolean stalled;
    private volatile boolean closed;

    /**
     * Creates a new StreamWatchdog.
     *
     * @param onWarning callback invoked when the stream has been idle for more than 45s
     * @param onTimeout callback invoked when the stream has been idle for more than 90s
     */
    public StreamWatchdog(Consumer<String> onWarning, Runnable onTimeout) {
        this.onWarning = onWarning != null ? onWarning : s -> {};
        this.onTimeout = onTimeout != null ? onTimeout : () -> {};
        this.lastChunkTime = System.currentTimeMillis();
        this.stalled = false;
        this.closed = false;

        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = Thread.ofVirtual().name("stream-watchdog").unstarted(r);
            t.setDaemon(true);
            return t;
        });

        this.checkFuture = scheduler.scheduleAtFixedRate(
                this::check, CHECK_INTERVAL_MS, CHECK_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    /**
     * Creates a watchdog with a custom clock source (for testing).
     */
    StreamWatchdog(Consumer<String> onWarning, Runnable onTimeout, ClockSource clock) {
        this.onWarning = onWarning != null ? onWarning : s -> {};
        this.onTimeout = onTimeout != null ? onTimeout : () -> {};
        this.lastChunkTime = clock.currentTimeMillis();
        this.stalled = false;
        this.closed = false;
        this.scheduler = null;
        this.checkFuture = null;
    }

    /**
     * Record that a chunk was received, resetting the idle timer.
     */
    public void recordChunk() {
        lastChunkTime = System.currentTimeMillis();
        stalled = false;
    }

    /**
     * Record a chunk with a specific timestamp (for testing).
     */
    void recordChunkAt(long timeMs) {
        lastChunkTime = timeMs;
        stalled = false;
    }

    /**
     * Check for staleness with a given current time (for testing).
     */
    void checkAt(long currentTimeMs) {
        if (closed) return;
        long idle = currentTimeMs - lastChunkTime;
        if (idle > IDLE_TIMEOUT_MS) {
            stalled = true;
            onTimeout.run();
        } else if (idle > WARNING_TIMEOUT_MS) {
            onWarning.accept("Stream idle for " + (idle / 1000) + "s");
        }
    }

    /**
     * Whether the stream is currently stalled.
     */
    public boolean isStalled() {
        return stalled;
    }

    /**
     * Get the time of the last received chunk (epoch millis).
     */
    public long getLastChunkTime() {
        return lastChunkTime;
    }

    @Override
    public void close() {
        closed = true;
        if (checkFuture != null) {
            checkFuture.cancel(false);
        }
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }

    /**
     * Whether this watchdog has been closed.
     */
    public boolean isClosed() {
        return closed;
    }

    private void check() {
        checkAt(System.currentTimeMillis());
    }

    /**
     * Clock source abstraction for testing.
     */
    interface ClockSource {
        long currentTimeMillis();
    }
}
