package com.claudecode.session.storage;

import com.claudecode.core.message.TextBlock;
import com.claudecode.core.message.UserMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TranscriptEntryTest {

    private ObjectMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
    }

    @Test
    void testMessageEntryCreation() {
        var msg = new UserMessage(UUID.randomUUID(), Instant.now(), List.of(new TextBlock("Hello")), null, null);
        var entry = TranscriptEntry.message(msg);

        assertThat(entry).isInstanceOf(TranscriptEntry.MessageEntry.class);
        assertThat(((TranscriptEntry.MessageEntry) entry).message()).isSameAs(msg);
    }

    @Test
    void testMetadataEntryCreation() {
        var data = mapper.createObjectNode().put("summary", "Test");
        var entry = TranscriptEntry.metadata("summary", data);

        assertThat(entry).isInstanceOf(TranscriptEntry.MetadataEntry.class);
        var metaEntry = (TranscriptEntry.MetadataEntry) entry;
        assertThat(metaEntry.type()).isEqualTo("summary");
        assertThat(metaEntry.data()).isEqualTo(data);
    }

    @Test
    void testMessageEntryToJson() {
        var msg = new UserMessage(UUID.randomUUID(), Instant.now(), List.of(new TextBlock("Hello")), null, null);
        var entry = TranscriptEntry.message(msg);

        var json = entry.toJson(mapper);

        assertThat(json.has("entryType")).isTrue();
        assertThat(json.get("entryType").asText()).isEqualTo("message");
        assertThat(json.has("type")).isTrue();
        assertThat(json.get("type").asText()).isEqualTo("user");
    }

    @Test
    void testMetadataEntryToJson() {
        var data = mapper.createObjectNode().put("summary", "My session");
        var entry = TranscriptEntry.metadata("summary", data);

        var json = entry.toJson(mapper);

        assertThat(json.has("entryType")).isTrue();
        assertThat(json.get("entryType").asText()).isEqualTo("metadata");
        assertThat(json.get("type").asText()).isEqualTo("summary");
        assertThat(json.get("summary").asText()).isEqualTo("My session");
    }

    @Test
    void testMetadataEntryPreservesData() {
        ObjectNode data = mapper.createObjectNode();
        data.put("key1", "value1");
        data.put("key2", 42);

        var entry = TranscriptEntry.metadata("custom", data);
        var json = entry.toJson(mapper);

        assertThat(json.get("key1").asText()).isEqualTo("value1");
        assertThat(json.get("key2").asInt()).isEqualTo(42);
        assertThat(json.get("type").asText()).isEqualTo("custom");
        assertThat(json.get("entryType").asText()).isEqualTo("metadata");
    }

    @Test
    void testMessageEntryFactoryMethod() {
        var msg = new UserMessage(UUID.randomUUID(), Instant.now(), List.of(), null, null);
        TranscriptEntry entry = TranscriptEntry.message(msg);

        assertThat(entry).isInstanceOf(TranscriptEntry.MessageEntry.class);
    }

    @Test
    void testMetadataEntryFactoryMethod() {
        var data = mapper.createObjectNode();
        TranscriptEntry entry = TranscriptEntry.metadata("tag", data);

        assertThat(entry).isInstanceOf(TranscriptEntry.MetadataEntry.class);
    }
}
