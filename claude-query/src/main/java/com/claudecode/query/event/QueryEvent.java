package com.claudecode.query.event;

import com.claudecode.core.message.AssistantMessage;
import com.claudecode.core.message.UserMessage;
import com.claudecode.core.tool.ToolProgress;

/**
 * Query events emitted during the query loop.
 * UI layer listens to these events to update display.
 */
public sealed interface QueryEvent permits
    QueryEvent.StreamTextEvent,
    QueryEvent.AssistantMessageEvent,
    QueryEvent.ToolStartEvent,
    QueryEvent.ToolResultEvent,
    QueryEvent.ToolProgressEvent,
    QueryEvent.CompactionEvent,
    QueryEvent.ErrorEvent,
    QueryEvent.RetryEvent {

    record StreamTextEvent(String text) implements QueryEvent {}
    record AssistantMessageEvent(AssistantMessage message) implements QueryEvent {}
    record ToolStartEvent(String toolName, String toolUseId) implements QueryEvent {}
    record ToolResultEvent(UserMessage resultMessage) implements QueryEvent {}
    record ToolProgressEvent(ToolProgress progress) implements QueryEvent {}
    record CompactionEvent(String summary, long tokensSaved) implements QueryEvent {}
    record ErrorEvent(String error, Throwable cause) implements QueryEvent {
        public ErrorEvent(String error) { this(error, null); }
    }
    record RetryEvent(int attempt, long delayMs, String reason) implements QueryEvent {}

    static QueryEvent streamText(String text) { return new StreamTextEvent(text); }
    static QueryEvent assistantMessage(AssistantMessage msg) { return new AssistantMessageEvent(msg); }
    static QueryEvent toolStart(String name, String id) { return new ToolStartEvent(name, id); }
    static QueryEvent toolResult(UserMessage msg) { return new ToolResultEvent(msg); }
    static QueryEvent toolProgress(ToolProgress p) { return new ToolProgressEvent(p); }
    static QueryEvent compaction(String summary, long saved) { return new CompactionEvent(summary, saved); }
    static QueryEvent error(String error) { return new ErrorEvent(error); }
    static QueryEvent retry(int attempt, long delay, String reason) { return new RetryEvent(attempt, delay, reason); }
}
