package com.claudecode.core.tool;

import com.claudecode.core.permission.PermissionMode;
import com.claudecode.core.session.SessionId;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Context provided to tool execution.
 */
public record ToolContext(
        SessionId sessionId,
        String cwd,
        String projectRoot,
        PermissionMode permissionMode,
        AtomicBoolean abortSignal
) {
}
