package com.claudecode.query;

import com.claudecode.core.message.AssistantMessage;
import com.claudecode.core.message.Message;
import com.claudecode.core.message.Usage;

import java.util.List;

/**
 * Result of a complete query execution.
 */
public record QueryResult(
    List<Message> newMessages,
    AssistantMessage lastAssistantMessage,
    Usage totalUsage,
    int turnCount,
    String stopReason
) {
    public boolean hasToolUse() {
        return "tool_use".equals(stopReason);
    }

    public boolean isComplete() {
        return "end_turn".equals(stopReason);
    }
}
