package com.claudecode.ui;

import com.claudecode.ui.model.PermissionRequest;

import java.util.concurrent.CompletableFuture;

/**
 * Interface for prompting the user for permission to execute tools.
 */
public interface PermissionPrompter {

    /**
     * Prompts the user to approve or deny a permission request.
     *
     * @param request the permission request details
     * @return a future that completes with the user's decision
     */
    CompletableFuture<PermissionDecision> promptForPermission(PermissionRequest request);
}
