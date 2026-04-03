package com.claudecode.session.storage;

import com.claudecode.core.session.SessionId;

import java.nio.file.Path;

/**
 * Utility for session file path management.
 * Default layout: ~/.claude/sessions/{sessionId}/index.jsonl
 */
public final class SessionFile {

    private static final String SESSIONS_DIR = "sessions";
    private static final String INDEX_FILE = "index.jsonl";

    private SessionFile() {
        // utility class
    }

    /**
     * Get the base sessions directory.
     */
    public static Path sessionsDir(Path claudeHome) {
        return claudeHome.resolve(SESSIONS_DIR);
    }

    /**
     * Get the directory for a specific session.
     */
    public static Path sessionDir(Path claudeHome, SessionId sessionId) {
        return sessionsDir(claudeHome).resolve(sessionId.toString());
    }

    /**
     * Get the index.jsonl file path for a session.
     */
    public static Path indexFile(Path claudeHome, SessionId sessionId) {
        return sessionDir(claudeHome, sessionId).resolve(INDEX_FILE);
    }

    /**
     * Get the sessions directory from a session directory path.
     */
    public static Path parentSessionsDir(Path sessionDir) {
        return sessionDir.getParent();
    }

    /**
     * Extract session ID from a session directory path.
     */
    public static SessionId sessionIdFromDir(Path sessionDir) {
        return SessionId.fromString(sessionDir.getFileName().toString());
    }
}
