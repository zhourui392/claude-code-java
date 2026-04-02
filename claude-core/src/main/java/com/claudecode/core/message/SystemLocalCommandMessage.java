package com.claudecode.core.message;

import java.time.Instant;
import java.util.UUID;

public record SystemLocalCommandMessage(
        UUID uuid,
        Instant timestamp,
        String command,
        String result
) implements SystemMessage {

    @Override
    public MessageType type() {
        return MessageType.SYSTEM;
    }

    @Override
    public String subtype() {
        return "local_command";
    }
}
