package com.claudecode.session.storage;

import com.claudecode.core.message.Message;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Sealed interface representing a session transcript entry (message or metadata).
 */
public sealed interface TranscriptEntry permits
        TranscriptEntry.MessageEntry,
        TranscriptEntry.MetadataEntry {

    /**
     * Convert this entry to a JSON node for serialization.
     */
    JsonNode toJson(ObjectMapper mapper);

    record MessageEntry(Message message) implements TranscriptEntry {
        @Override
        public JsonNode toJson(ObjectMapper mapper) {
            ObjectNode node = mapper.valueToTree(message);
            node.put("entryType", "message");
            return node;
        }
    }

    record MetadataEntry(String type, JsonNode data) implements TranscriptEntry {
        @Override
        public JsonNode toJson(ObjectMapper mapper) {
            ObjectNode node = data.deepCopy() instanceof ObjectNode obj ? obj : mapper.createObjectNode();
            node.put("entryType", "metadata");
            node.put("type", type);
            return node;
        }
    }

    static TranscriptEntry message(Message msg) {
        return new MessageEntry(msg);
    }

    static TranscriptEntry metadata(String type, JsonNode data) {
        return new MetadataEntry(type, data);
    }
}
