package com.claudecode.core.tool;

import java.util.List;
import java.util.Optional;

/**
 * Registry for managing tools.
 */
public interface ToolRegistry {

    /** Find a tool by name or alias */
    Optional<Tool<?, ?>> findByName(String name);

    /** Get all registered tools */
    List<Tool<?, ?>> getAllTools();

    /** Register a tool */
    void register(Tool<?, ?> tool);
}
