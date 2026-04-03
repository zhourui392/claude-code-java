package com.claudecode.context.claudemd;

import java.nio.file.Path;

public record MemoryFileInfo(
    MemoryType type,
    Path path
) {}
