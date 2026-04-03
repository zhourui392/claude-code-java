package com.claudecode.tools;

import com.claudecode.core.tool.Tool;
import com.claudecode.tools.agent.AgentTool;
import com.claudecode.tools.bash.BashTool;
import com.claudecode.tools.file.FileEditTool;
import com.claudecode.tools.file.FileReadTool;
import com.claudecode.tools.file.FileWriteTool;
import com.claudecode.tools.search.GlobTool;
import com.claudecode.tools.search.GrepTool;
import com.claudecode.tools.task.TaskCreateTool;
import com.claudecode.tools.task.TaskGetTool;
import com.claudecode.tools.task.TaskListTool;
import com.claudecode.tools.task.TaskUpdateTool;
import com.claudecode.tools.web.WebFetchTool;
import com.claudecode.tools.web.WebSearchTool;

import java.util.List;

/**
 * Registers all built-in tools and provides access to them.
 * Corresponds to the TS version's getAllBaseTools().
 */
public class ToolRegistrar {

    private final List<Tool<?, ?>> builtinTools;

    public ToolRegistrar() {
        this.builtinTools = registerAllTools();
    }

    private List<Tool<?, ?>> registerAllTools() {
        return List.of(
                new BashTool(),
                new FileReadTool(),
                new FileWriteTool(),
                new FileEditTool(),
                new GlobTool(),
                new GrepTool(),
                new AgentTool(),
                new TaskCreateTool(),
                new TaskGetTool(),
                new TaskUpdateTool(),
                new TaskListTool(),
                new WebFetchTool(),
                new WebSearchTool()
        );
    }

    /**
     * Get all built-in tools.
     */
    public List<Tool<?, ?>> getAllBaseTools() {
        return builtinTools;
    }

    /**
     * Register all built-in tools into a ToolRegistry.
     */
    public void registerAll(DefaultToolRegistry registry) {
        for (Tool<?, ?> tool : builtinTools) {
            registry.register(tool);
        }
    }
}
