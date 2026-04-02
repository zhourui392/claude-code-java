package com.claudecode.core.message;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AssistantMessage(
        UUID uuid,
        Instant timestamp,
        String requestId,
        List<ContentBlock> content,
        String stopReason,
        Usage usage,
        String model,
        String apiError,
        double costUSD
) implements Message {

    public AssistantMessage {
        content = content == null ? List.of() : List.copyOf(content);
    }

    @Override
    public MessageType type() {
        return MessageType.ASSISTANT;
    }
}
