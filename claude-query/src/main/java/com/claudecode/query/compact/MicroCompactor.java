package com.claudecode.query.compact;

import com.claudecode.core.message.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Micro-compaction: truncates individual tool results that exceed token budget.
 */
public final class MicroCompactor {

    private static final int MAX_TOOL_RESULT_CHARS = 200_000; // ~50K tokens * 4 chars

    private MicroCompactor() {}

    /**
     * Truncates tool results that exceed the budget.
     * Returns a new list with truncated messages where needed.
     */
    public static List<Message> applyBudget(List<Message> messages) {
        var result = new ArrayList<Message>();
        for (var msg : messages) {
            if (msg instanceof UserMessage um) {
                result.add(truncateToolResults(um));
            } else {
                result.add(msg);
            }
        }
        return result;
    }

    private static UserMessage truncateToolResults(UserMessage msg) {
        boolean needsTruncation = msg.content().stream()
            .anyMatch(b -> b instanceof ToolResultBlock trb &&
                trb.content() != null &&
                trb.content().length() > MAX_TOOL_RESULT_CHARS);

        if (!needsTruncation) return msg;

        var newContent = msg.content().stream()
            .map(block -> {
                if (block instanceof ToolResultBlock trb &&
                    trb.content() != null &&
                    trb.content().length() > MAX_TOOL_RESULT_CHARS) {
                    var truncated = trb.content().substring(0, MAX_TOOL_RESULT_CHARS)
                        + "\n... [truncated]";
                    return new ToolResultBlock(trb.toolUseId(), truncated, trb.isError());
                }
                return block;
            })
            .toList();

        return new UserMessage(msg.uuid(), msg.timestamp(), newContent,
            msg.toolUseResult(), msg.sourceToolAssistantUUID());
    }
}
