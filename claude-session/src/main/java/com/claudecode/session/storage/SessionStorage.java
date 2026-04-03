package com.claudecode.session.storage;

import com.claudecode.core.message.Message;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * Interface for session persistence.
 */
public interface SessionStorage {

    /**
     * Record messages to the session transcript.
     */
    void recordMessages(List<Message> messages);

    /**
     * Record metadata (summary, mode, tag, etc.) to the session transcript.
     */
    void recordMetadata(String type, JsonNode data);

    /**
     * Load all messages from the session transcript.
     */
    List<Message> loadMessages();

    /**
     * List all available sessions with metadata.
     */
    List<SessionMetadata> listSessions();

    /**
     * Flush any buffered writes to disk.
     */
    void flush();
}
