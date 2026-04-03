package com.claudecode.ui.event;

/**
 * Sealed interface representing UI events that flow through the event bus.
 */
public sealed interface UIEvent permits
        UIEvent.QueryStartEvent,
        UIEvent.StreamTextEvent,
        UIEvent.ToolStartEvent,
        UIEvent.ToolProgressEvent,
        UIEvent.ToolCompleteEvent,
        UIEvent.CompletionEvent,
        UIEvent.ErrorEvent {

    /**
     * A query has started processing.
     */
    record QueryStartEvent() implements UIEvent {}

    /**
     * A streaming text chunk has been received.
     *
     * @param text the text chunk
     */
    record StreamTextEvent(String text) implements UIEvent {}

    /**
     * A tool invocation has started.
     *
     * @param toolName  the name of the tool
     * @param toolUseId the unique ID for this tool use
     */
    record ToolStartEvent(String toolName, String toolUseId) implements UIEvent {}

    /**
     * Progress update for an in-flight tool invocation.
     *
     * @param toolUseId the unique ID for this tool use
     * @param content   the progress content
     */
    record ToolProgressEvent(String toolUseId, String content) implements UIEvent {}

    /**
     * A tool invocation has completed.
     *
     * @param toolUseId the unique ID for this tool use
     * @param result    the tool result
     * @param isError   whether the result is an error
     */
    record ToolCompleteEvent(String toolUseId, String result, boolean isError) implements UIEvent {}

    /**
     * The query has completed.
     *
     * @param stopReason the reason the query stopped
     */
    record CompletionEvent(String stopReason) implements UIEvent {}

    /**
     * An error occurred.
     *
     * @param error the error description
     */
    record ErrorEvent(String error) implements UIEvent {}
}
