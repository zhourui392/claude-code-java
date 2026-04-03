package com.claudecode.ui;

/**
 * Sealed interface representing a user's decision on a permission request.
 */
public sealed interface PermissionDecision permits
        PermissionDecision.Approved,
        PermissionDecision.Denied,
        PermissionDecision.AlwaysAllow {

    /**
     * The user approved the request.
     */
    record Approved() implements PermissionDecision {}

    /**
     * The user denied the request.
     *
     * @param reason optional reason for denial
     */
    record Denied(String reason) implements PermissionDecision {}

    /**
     * The user approved the request and wants to always allow this tool.
     */
    record AlwaysAllow() implements PermissionDecision {}

    /**
     * Factory method for an approved decision.
     */
    static PermissionDecision approved() {
        return new Approved();
    }

    /**
     * Factory method for a denied decision.
     */
    static PermissionDecision denied(String reason) {
        return new Denied(reason);
    }

    /**
     * Factory method for an always-allow decision.
     */
    static PermissionDecision alwaysAllow() {
        return new AlwaysAllow();
    }
}
