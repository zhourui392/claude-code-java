package com.claudecode.tools;

import com.claudecode.core.tool.Tool;
import com.claudecode.core.tool.ToolRegistry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Default implementation of ToolRegistry.
 * Stores tools in a map keyed by name, supports lookup by name or alias.
 */
public class DefaultToolRegistry implements ToolRegistry {

    private final Map<String, Tool<?, ?>> toolsByName = new LinkedHashMap<>();

    @Override
    public void register(Tool<?, ?> tool) {
        toolsByName.put(tool.name(), tool);
    }

    @Override
    public Optional<Tool<?, ?>> findByName(String name) {
        // Direct name lookup
        Tool<?, ?> tool = toolsByName.get(name);
        if (tool != null) {
            return Optional.of(tool);
        }
        // Search by alias
        for (Tool<?, ?> t : toolsByName.values()) {
            if (t.aliases().contains(name)) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }

    @Override
    public List<Tool<?, ?>> getAllTools() {
        return new ArrayList<>(toolsByName.values());
    }
}
