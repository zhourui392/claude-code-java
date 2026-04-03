package com.claudecode.session.history;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Objects;

/**
 * A record of a file operation within a session.
 */
public record FileHistoryEntry(
        Path path,
        Instant timestamp,
        String operation
) {
    public FileHistoryEntry {
        Objects.requireNonNull(path, "path must not be null");
        Objects.requireNonNull(timestamp, "timestamp must not be null");
        Objects.requireNonNull(operation, "operation must not be null");
    }
}
