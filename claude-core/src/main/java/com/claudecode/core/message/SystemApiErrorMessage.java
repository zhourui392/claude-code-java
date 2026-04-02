package com.claudecode.core.message;

import java.time.Instant;
import java.util.UUID;

public record SystemApiErrorMessage(
        UUID uuid,
        Instant timestamp,
        String error,
        int statusCode
) implements SystemMessage {

    @Override
    public MessageType type() {
        return MessageType.SYSTEM;
    }

    @Override
    public String subtype() {
        return "api_error";
    }
}
