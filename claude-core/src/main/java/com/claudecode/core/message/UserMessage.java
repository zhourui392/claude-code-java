package com.claudecode.core.message;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record UserMessage(
        UUID uuid,
        Instant timestamp,
        List<ContentBlock> content,
        String toolUseResult,
        UUID sourceToolAssistantUUID
) implements Message {

    public UserMessage {
        content = content == null ? List.of() : List.copyOf(content);
    }

    @Override
    public MessageType type() {
        return MessageType.USER;
    }
}
