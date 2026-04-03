package com.claudecode.session.history;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * Tracks file edits within a session.
 * Thread-safe using CopyOnWriteArrayList.
 */
public class FileHistory {
    private static final int DEFAULT_MAX_SIZE = 10_000;

    private final List<FileHistoryEntry> entries = new CopyOnWriteArrayList<>();
    private final int maxSize;

    public FileHistory() {
        this(DEFAULT_MAX_SIZE);
    }

    public FileHistory(int maxSize) {
        this.maxSize = maxSize;
    }

    /**
     * Track a file edit.
     */
    public void trackEdit(Path path, String operation) {
        if (entries.size() >= maxSize) {
            // Remove oldest entry when at capacity
            if (!entries.isEmpty()) {
                entries.remove(0);
            }
        }
        entries.add(new FileHistoryEntry(path, Instant.now(), operation));
    }

    /**
     * Get all history entries.
     */
    public List<FileHistoryEntry> getHistory() {
        return Collections.unmodifiableList(new ArrayList<>(entries));
    }

    /**
     * Get history entries for a specific file path.
     */
    public List<FileHistoryEntry> getHistoryByPath(Path path) {
        return entries.stream()
                .filter(e -> e.path().equals(path))
                .collect(Collectors.toUnmodifiableList());
    }

    /**
     * Get the number of tracked entries.
     */
    public int size() {
        return entries.size();
    }

    /**
     * Clear all history.
     */
    public void clear() {
        entries.clear();
    }
}
