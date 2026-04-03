package com.claudecode.permissions.bash;

/**
 * Result of a bash security check.
 */
public sealed interface BashSecurityResult permits
        BashSecurityResult.Allowed,
        BashSecurityResult.Blocked {

    record Allowed() implements BashSecurityResult {
    }

    record Blocked(String reason) implements BashSecurityResult {
    }

    static BashSecurityResult allowed() {
        return new Allowed();
    }

    static BashSecurityResult blocked(String reason) {
        return new Blocked(reason);
    }

    default boolean isAllowed() {
        return this instanceof Allowed;
    }

    default boolean isBlocked() {
        return this instanceof Blocked;
    }
}
