package com.claudecode.core.context;

import java.time.Instant;

public record ContextMetadata(
        QuerySource source,
        String projectRoot,
        String cwd,
        Instant timestamp,
        long tokenBudget
) {
}
