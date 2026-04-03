package com.claudecode.query.context;

import com.claudecode.core.message.*;

import java.util.List;

/**
 * Normalizes messages before sending to the API.
 * Strips UI-only messages and handles special cases.
 */
public final class MessageNormalizer {

    private MessageNormalizer() {}

    /**
     * Strip messages that should not be sent to the API.
     */
    public static List<Message> normalize(List<Message> messages) {
        return messages.stream()
            .filter(MessageNormalizer::shouldInclude)
            .toList();
    }

    private static boolean shouldInclude(Message msg) {
        return switch (msg) {
            case ProgressMessage ignored -> false;
            case AttachmentMessage ignored -> false;
            case SystemLocalCommandMessage ignored -> false;
            case UserMessage ignored -> true;
            case AssistantMessage ignored -> true;
            case SystemInfoMessage ignored -> true;
            case SystemCompactBoundaryMessage ignored -> true;
            case SystemApiErrorMessage ignored -> false;
        };
    }
}
