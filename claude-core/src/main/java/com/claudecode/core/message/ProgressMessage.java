package com.claudecode.core.message;

import java.time.Instant;
import java.util.UUID;

public record ProgressMessage(
        UUID uuid,
        Instant timestamp,
        String toolUseId,
        String content
) implements Message {

    @Override
    public MessageType type() {
        return MessageType.PROGRESS;
    }
}
