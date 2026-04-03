package com.claudecode.ui.model;

/**
 * A progress indicator that can be rendered by a UI.
 *
 * @param description a description of the operation in progress
 * @param percentage  the completion percentage (0.0 to 1.0)
 */
public record RenderableProgress(
        String description,
        double percentage
) {}
