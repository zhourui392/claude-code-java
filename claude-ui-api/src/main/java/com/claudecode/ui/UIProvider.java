package com.claudecode.ui;

/**
 * SPI main interface for UI providers.
 * Implementations are discovered via {@link java.util.ServiceLoader}.
 */
public interface UIProvider {

    /**
     * Initializes the UI provider with the given context.
     *
     * @param context the UI context
     */
    void initialize(UIContext context);

    /**
     * Returns the renderer for displaying messages and content.
     */
    UIRenderer renderer();

    /**
     * Returns the permission prompter for requesting user approval.
     */
    PermissionPrompter permissionPrompter();

    /**
     * Returns the input reader for reading user input.
     */
    InputReader inputReader();

    /**
     * Returns the progress reporter for displaying progress indicators.
     */
    ProgressReporter progressReporter();

    /**
     * Shuts down the UI provider and releases resources.
     */
    void shutdown();
}
