package com.claudecode.core.message;

public record Usage(
        long inputTokens,
        long outputTokens,
        long cacheReadInputTokens,
        long cacheCreationInputTokens
) {
    public static final Usage EMPTY = new Usage(0, 0, 0, 0);

    public Usage add(Usage other) {
        return new Usage(
                inputTokens + other.inputTokens,
                outputTokens + other.outputTokens,
                cacheReadInputTokens + other.cacheReadInputTokens,
                cacheCreationInputTokens + other.cacheCreationInputTokens
        );
    }

    public long totalTokens() {
        return inputTokens + outputTokens;
    }
}
