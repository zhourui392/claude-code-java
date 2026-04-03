package com.claudecode.query.context;

import com.claudecode.core.message.*;

import java.util.List;

/**
 * Estimates token count from messages.
 * Uses rough approximation: 1 token ≈ 4 characters.
 */
public final class TokenCounter {

    private static final double CHARS_PER_TOKEN = 4.0;

    private TokenCounter() {}

    public static long estimateTokens(List<Message> messages) {
        long totalChars = 0;
        for (var msg : messages) {
            totalChars += estimateMessageChars(msg);
        }
        return (long) Math.ceil(totalChars / CHARS_PER_TOKEN);
    }

    public static long estimateTokens(String text) {
        if (text == null || text.isEmpty()) return 0;
        return (long) Math.ceil(text.length() / CHARS_PER_TOKEN);
    }

    private static long estimateMessageChars(Message msg) {
        return switch (msg) {
            case UserMessage um -> estimateContentBlocks(um.content());
            case AssistantMessage am -> estimateContentBlocks(am.content());
            case SystemInfoMessage sim -> sim.message() != null ? sim.message().length() : 0;
            case SystemCompactBoundaryMessage scm -> scm.summary() != null ? scm.summary().length() : 0;
            default -> 50; // rough estimate for other message types
        };
    }

    private static long estimateContentBlocks(List<ContentBlock> blocks) {
        if (blocks == null) return 0;
        long total = 0;
        for (var block : blocks) {
            total += switch (block) {
                case TextBlock tb -> tb.text() != null ? tb.text().length() : 0;
                case ToolUseBlock tub -> (tub.name() != null ? tub.name().length() : 0) +
                    (tub.input() != null ? tub.input().toString().length() : 0);
                case ToolResultBlock trb -> trb.content() != null ? trb.content().length() : 0;
                case ThinkingBlock thb -> thb.thinking() != null ? thb.thinking().length() : 0;
                case ImageBlock ib -> 1000; // rough estimate for images
            };
        }
        return total;
    }
}
