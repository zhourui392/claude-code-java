package com.claudecode.ui;

import java.util.concurrent.CompletableFuture;

/**
 * Interface for reading user input.
 */
public interface InputReader {

    /**
     * Reads a single line of input from the user.
     *
     * @param prompt the prompt to display
     * @return a future that completes with the user's input
     */
    CompletableFuture<String> readLine(String prompt);

    /**
     * Reads multi-line input from the user.
     *
     * @param prompt the prompt to display
     * @return a future that completes with the user's multi-line input
     */
    CompletableFuture<String> readMultiLine(String prompt);

    /**
     * Returns whether this input reader supports interactive input.
     *
     * @return true if interactive, false otherwise
     */
    boolean isInteractive();
}
