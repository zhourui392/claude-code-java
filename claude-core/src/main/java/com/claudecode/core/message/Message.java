package com.claudecode.core.message;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.time.Instant;
import java.util.UUID;

/**
 * Top-level sealed interface for all message types.
 * Corresponds to the TS version's Message union type.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = UserMessage.class, name = "user"),
        @JsonSubTypes.Type(value = AssistantMessage.class, name = "assistant"),
        @JsonSubTypes.Type(value = SystemInfoMessage.class, name = "system_info"),
        @JsonSubTypes.Type(value = SystemCompactBoundaryMessage.class, name = "system_compact_boundary"),
        @JsonSubTypes.Type(value = SystemApiErrorMessage.class, name = "system_api_error"),
        @JsonSubTypes.Type(value = SystemLocalCommandMessage.class, name = "system_local_command"),
        @JsonSubTypes.Type(value = AttachmentMessage.class, name = "attachment"),
        @JsonSubTypes.Type(value = ProgressMessage.class, name = "progress")
})
public sealed interface Message permits
        UserMessage, AssistantMessage, SystemMessage,
        AttachmentMessage, ProgressMessage {

    UUID uuid();

    MessageType type();

    Instant timestamp();
}
