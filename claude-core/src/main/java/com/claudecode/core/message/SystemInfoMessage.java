package com.claudecode.core.message;

import java.time.Instant;
import java.util.UUID;

public record SystemInfoMessage(
        UUID uuid,
        Instant timestamp,
        String message,
        String level
) implements SystemMessage {

    @Override
    public MessageType type() {
        return MessageType.SYSTEM;
    }

    @Override
    public String subtype() {
        return "info";
    }
}
