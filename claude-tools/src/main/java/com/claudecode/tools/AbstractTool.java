package com.claudecode.tools;

import com.claudecode.core.permission.PermissionContext;
import com.claudecode.core.permission.PermissionResult;
import com.claudecode.core.tool.Tool;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ValidationResult;

/**
 * Abstract base class for tool implementations providing common defaults.
 * Corresponds to the TS version's buildTool() + TOOL_DEFAULTS.
 *
 * @param <I> Input type
 * @param <O> Output type
 */
public abstract class AbstractTool<I, O> implements Tool<I, O> {

    @Override
    public boolean isEnabled() {
        return true;
    }

    @Override
    public boolean isReadOnly(I input) {
        return false;
    }

    @Override
    public boolean isConcurrencySafe(I input) {
        return false;
    }

    @Override
    public boolean isDestructive(I input) {
        return false;
    }

    @Override
    public int maxResultSizeChars() {
        return 100_000;
    }

    @Override
    public ValidationResult validateInput(I input, ToolContext context) {
        return ValidationResult.valid();
    }

    @Override
    public PermissionResult checkPermission(I input, PermissionContext context) {
        return PermissionResult.allow();
    }

    /**
     * Truncate result strings that exceed maxResultSizeChars.
     */
    protected String truncateResult(String result) {
        if (result.length() <= maxResultSizeChars()) {
            return result;
        }
        return result.substring(0, maxResultSizeChars())
                + "\n... (truncated, " + result.length() + " total chars)";
    }
}
