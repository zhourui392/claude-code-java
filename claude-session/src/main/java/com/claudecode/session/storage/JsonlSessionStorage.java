package com.claudecode.session.storage;

import com.claudecode.core.message.Message;
import com.claudecode.core.session.SessionId;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * JSONL file-based session storage implementation.
 * File format: {sessionsDir}/{sessionId}/index.jsonl
 * Each line is one JSON object, either a message or metadata entry.
 */
public class JsonlSessionStorage implements SessionStorage {
    private final Path sessionDir;
    private final Path sessionsDir;
    private final ObjectMapper mapper;
    private final Queue<TranscriptEntry> writeQueue = new ConcurrentLinkedQueue<>();

    public JsonlSessionStorage(Path sessionsDir, SessionId sessionId, ObjectMapper mapper) {
        this.sessionsDir = Objects.requireNonNull(sessionsDir);
        this.sessionDir = sessionsDir.resolve(sessionId.toString());
        this.mapper = Objects.requireNonNull(mapper);
    }

    @Override
    public void recordMessages(List<Message> messages) {
        for (var msg : messages) {
            writeQueue.add(TranscriptEntry.message(msg));
        }
        flushQueue();
    }

    @Override
    public void recordMetadata(String type, JsonNode data) {
        writeQueue.add(TranscriptEntry.metadata(type, data));
        flushQueue();
    }

    @Override
    public List<Message> loadMessages() {
        var indexFile = sessionDir.resolve("index.jsonl");
        if (!Files.exists(indexFile)) {
            return List.of();
        }

        try (var reader = Files.newBufferedReader(indexFile)) {
            var messages = new ArrayList<Message>();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                try {
                    var node = mapper.readTree(line);
                    String entryType = node.has("entryType") ? node.get("entryType").asText() : "message";
                    if ("message".equals(entryType)) {
                        // Remove the entryType field before deserializing as Message
                        if (node.isObject()) {
                            ((com.fasterxml.jackson.databind.node.ObjectNode) node).remove("entryType");
                        }
                        Message msg = mapper.treeToValue(node, Message.class);
                        messages.add(msg);
                    }
                    // metadata entries are skipped when loading messages
                } catch (Exception e) {
                    // Skip corrupt lines and continue
                }
            }
            return messages;
        } catch (IOException e) {
            throw new SessionException("Failed to load session", e);
        }
    }

    @Override
    public List<SessionMetadata> listSessions() {
        if (!Files.exists(sessionsDir)) {
            return List.of();
        }
        try (var dirs = Files.list(sessionsDir)) {
            return dirs
                    .filter(Files::isDirectory)
                    .map(this::loadSessionMetadata)
                    .filter(Objects::nonNull)
                    .sorted(Comparator.comparing(SessionMetadata::lastModified).reversed())
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    @Override
    public void flush() {
        flushQueue();
    }

    private void flushQueue() {
        if (writeQueue.isEmpty()) return;

        try {
            Files.createDirectories(sessionDir);
            var indexFile = sessionDir.resolve("index.jsonl");

            try (var writer = Files.newBufferedWriter(indexFile,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
                TranscriptEntry entry;
                while ((entry = writeQueue.poll()) != null) {
                    writer.write(mapper.writeValueAsString(entry.toJson(mapper)));
                    writer.newLine();
                }
                writer.flush();
            }
        } catch (IOException e) {
            throw new SessionException("Failed to write session", e);
        }
    }

    private SessionMetadata loadSessionMetadata(Path dir) {
        try {
            var indexFile = dir.resolve("index.jsonl");
            if (!Files.exists(indexFile)) return null;

            SessionId id = SessionId.fromString(dir.getFileName().toString());
            BasicFileAttributes attrs = Files.readAttributes(indexFile, BasicFileAttributes.class);
            Instant startTime = attrs.creationTime().toInstant();
            Instant lastModified = attrs.lastModifiedTime().toInstant();

            // Try to find a summary from metadata entries
            String summary = loadSummary(indexFile);

            return new SessionMetadata(id, startTime, lastModified, summary);
        } catch (Exception e) {
            return null;
        }
    }

    private String loadSummary(Path indexFile) {
        try (var reader = Files.newBufferedReader(indexFile)) {
            String line;
            String lastSummary = null;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                try {
                    var node = mapper.readTree(line);
                    if (node.has("entryType") && "metadata".equals(node.get("entryType").asText())
                            && node.has("type") && "summary".equals(node.get("type").asText())
                            && node.has("summary")) {
                        lastSummary = node.get("summary").asText();
                    }
                } catch (Exception e) {
                    // skip
                }
            }
            return lastSummary;
        } catch (IOException e) {
            return null;
        }
    }
}
