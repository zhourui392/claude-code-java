package com.claudecode.api.streaming;

import com.claudecode.api.error.ApiError;
import com.claudecode.core.message.AssistantMessage;
import com.claudecode.core.message.ContentBlock;
import com.claudecode.core.message.Usage;

/**
 * Sealed interface representing all stream event types from the SSE response.
 * Corresponds to the TS version's BetaRawMessageStreamEvent.
 */
public sealed interface StreamEvent permits
        StreamEvent.MessageStart,
        StreamEvent.ContentBlockStart,
        StreamEvent.ContentBlockDelta,
        StreamEvent.ContentBlockStop,
        StreamEvent.MessageDelta,
        StreamEvent.MessageStop,
        StreamEvent.AssistantMessageEvent,
        StreamEvent.ErrorEvent {

    record MessageStart(String messageId, Usage usage) implements StreamEvent {}

    record ContentBlockStart(int index, ContentBlock block) implements StreamEvent {}

    record ContentBlockDelta(int index, String type, String text) implements StreamEvent {}

    record ContentBlockStop(int index) implements StreamEvent {}

    record MessageDelta(String stopReason, Usage usage) implements StreamEvent {}

    record MessageStop() implements StreamEvent {}

    /** Accumulated complete AssistantMessage from content blocks. */
    record AssistantMessageEvent(AssistantMessage message) implements StreamEvent {}

    record ErrorEvent(ApiError error) implements StreamEvent {}
}
