package com.claudecode.core.tool;

/**
 * Functional interface for reporting tool execution progress.
 */
@FunctionalInterface
public interface ToolCallProgress<O> {
    void report(ToolProgress progress);
}
