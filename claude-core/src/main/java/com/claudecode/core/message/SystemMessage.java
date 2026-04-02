package com.claudecode.core.message;

/**
 * System messages have multiple subtypes.
 */
public sealed interface SystemMessage extends Message permits
        SystemInfoMessage,
        SystemCompactBoundaryMessage,
        SystemApiErrorMessage,
        SystemLocalCommandMessage {

    String subtype();
}
