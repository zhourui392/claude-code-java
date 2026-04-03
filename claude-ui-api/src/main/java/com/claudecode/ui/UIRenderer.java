package com.claudecode.ui;

import com.claudecode.ui.model.RenderableMessage;
import com.claudecode.ui.model.RenderableToolResult;

/**
 * Interface for rendering messages and content to the user.
 */
public interface UIRenderer {

    /**
     * Renders plain text output.
     *
     * @param text the text to render
     */
    void renderText(String text);

    /**
     * Renders a complete message.
     *
     * @param message the renderable message
     */
    void renderMessage(RenderableMessage message);

    /**
     * Renders a tool execution result.
     *
     * @param toolResult the renderable tool result
     */
    void renderToolResult(RenderableToolResult toolResult);

    /**
     * Renders an informational message.
     *
     * @param info the info message
     */
    void renderInfo(String info);

    /**
     * Renders a warning message.
     *
     * @param warning the warning message
     */
    void renderWarning(String warning);

    /**
     * Renders an error message.
     *
     * @param error the error message
     */
    void renderError(String error);

    /**
     * Clears the display.
     */
    void clear();
}
