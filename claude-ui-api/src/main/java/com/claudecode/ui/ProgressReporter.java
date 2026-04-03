package com.claudecode.ui;

/**
 * Interface for reporting progress of long-running operations.
 */
public interface ProgressReporter {

    /**
     * Starts a new progress indicator.
     *
     * @param label a description of the operation
     * @return a handle that can be used to update or end the progress
     */
    ProgressHandle startProgress(String label);

    /**
     * Updates the progress message.
     *
     * @param handle  the progress handle
     * @param message the updated message
     */
    void updateProgress(ProgressHandle handle, String message);

    /**
     * Ends the progress indicator.
     *
     * @param handle the progress handle
     */
    void endProgress(ProgressHandle handle);
}
