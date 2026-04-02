package com.claudecode.core.message;

import java.time.Instant;
import java.util.UUID;

public record SystemCompactBoundaryMessage(
        UUID uuid,
        Instant timestamp,
        String summary,
        long tokensSaved
) implements SystemMessage {

    @Override
    public MessageType type() {
        return MessageType.SYSTEM;
    }

    @Override
    public String subtype() {
        return "compact_boundary";
    }
}
