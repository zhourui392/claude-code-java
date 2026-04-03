package com.claudecode.session.state;

import java.util.Optional;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe state container using ThreadLocal with an optional shared fallback.
 * Provides both thread-local and shared access patterns for session state.
 */
public class StateHolder {
    private final ThreadLocal<SessionState> threadLocal = new ThreadLocal<>();
    private volatile SessionState shared;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    /**
     * Get the current state for this thread.
     * First checks thread-local, then falls back to shared state.
     */
    public Optional<SessionState> get() {
        SessionState local = threadLocal.get();
        if (local != null) {
            return Optional.of(local);
        }
        lock.readLock().lock();
        try {
            return Optional.ofNullable(shared);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Set a thread-local state for the current thread.
     */
    public void setLocal(SessionState state) {
        threadLocal.set(state);
    }

    /**
     * Remove the thread-local state for the current thread.
     */
    public void removeLocal() {
        threadLocal.remove();
    }

    /**
     * Set the shared (cross-thread) state.
     */
    public void setShared(SessionState state) {
        lock.writeLock().lock();
        try {
            this.shared = state;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Get the shared state, ignoring thread-local.
     */
    public Optional<SessionState> getShared() {
        lock.readLock().lock();
        try {
            return Optional.ofNullable(shared);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Clear all state (thread-local and shared).
     */
    public void clear() {
        threadLocal.remove();
        lock.writeLock().lock();
        try {
            shared = null;
        } finally {
            lock.writeLock().unlock();
        }
    }
}
