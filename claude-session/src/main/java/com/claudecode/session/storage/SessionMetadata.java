package com.claudecode.session.storage;

import com.claudecode.core.session.SessionId;

import java.time.Instant;
import java.util.Objects;

/**
 * Metadata about a stored session.
 */
public record SessionMetadata(
        SessionId id,
        Instant startTime,
        Instant lastModified,
        String summary
) {
    public SessionMetadata {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(startTime, "startTime must not be null");
        Objects.requireNonNull(lastModified, "lastModified must not be null");
    }
}
