package com.claudecode.core.session;

import java.util.Objects;
import java.util.UUID;

/**
 * Value object wrapping a UUID for session identification.
 */
public record SessionId(UUID value) {

    public SessionId {
        Objects.requireNonNull(value, "Session ID value must not be null");
    }

    public static SessionId generate() {
        return new SessionId(UUID.randomUUID());
    }

    public static SessionId fromString(String id) {
        return new SessionId(UUID.fromString(id));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
