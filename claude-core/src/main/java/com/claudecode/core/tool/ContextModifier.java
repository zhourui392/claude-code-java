package com.claudecode.core.tool;

/**
 * Functional interface for modifying tool execution context.
 */
@FunctionalInterface
public interface ContextModifier {
    ToolContext apply(ToolContext context);
}
