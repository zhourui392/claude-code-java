package com.claudecode.core.message;

import java.time.Instant;
import java.util.UUID;

public record AttachmentMessage(
        UUID uuid,
        Instant timestamp,
        String fileName,
        String mediaType,
        String data
) implements Message {

    @Override
    public MessageType type() {
        return MessageType.ATTACHMENT;
    }
}
