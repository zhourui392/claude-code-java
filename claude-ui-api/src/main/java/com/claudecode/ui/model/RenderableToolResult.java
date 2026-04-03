package com.claudecode.ui.model;

/**
 * A tool result that can be rendered by a {@link com.claudecode.ui.UIRenderer}.
 *
 * @param toolName the name of the tool
 * @param result   the tool's output
 * @param isError  whether the result represents an error
 */
public record RenderableToolResult(
        String toolName,
        String result,
        boolean isError
) {}
