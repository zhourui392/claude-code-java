package com.claudecode.session.storage;

import com.claudecode.core.message.Message;
import com.claudecode.core.message.MessageType;
import com.claudecode.core.message.UserMessage;
import com.claudecode.core.message.TextBlock;
import com.claudecode.core.session.SessionId;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class JsonlSessionStorageTest {

    @TempDir
    Path tempDir;

    private ObjectMapper mapper;
    private SessionId sessionId;

    @BeforeEach
    void setUp() {
        mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        sessionId = SessionId.generate();
    }

    private JsonlSessionStorage createStorage() {
        return new JsonlSessionStorage(tempDir, sessionId, mapper);
    }

    private JsonlSessionStorage createStorage(SessionId id) {
        return new JsonlSessionStorage(tempDir, id, mapper);
    }

    private UserMessage createUserMessage(String text) {
        return new UserMessage(
                UUID.randomUUID(),
                Instant.now(),
                List.of(new TextBlock(text)),
                null,
                null
        );
    }

    @Test
    void testRecordSingleMessage() {
        var storage = createStorage();
        var msg = createUserMessage("Hello");

        storage.recordMessages(List.of(msg));

        Path indexFile = tempDir.resolve(sessionId.toString()).resolve("index.jsonl");
        assertThat(indexFile).exists();
    }

    @Test
    void testRecordMultipleMessages() throws Exception {
        var storage = createStorage();
        var msg1 = createUserMessage("First");
        var msg2 = createUserMessage("Second");

        storage.recordMessages(List.of(msg1, msg2));

        Path indexFile = tempDir.resolve(sessionId.toString()).resolve("index.jsonl");
        List<String> lines = Files.readAllLines(indexFile);
        assertThat(lines).hasSize(2);
    }

    @Test
    void testRecordMetadata() throws Exception {
        var storage = createStorage();
        var data = mapper.createObjectNode().put("summary", "Test session");

        storage.recordMetadata("summary", data);

        Path indexFile = tempDir.resolve(sessionId.toString()).resolve("index.jsonl");
        List<String> lines = Files.readAllLines(indexFile);
        assertThat(lines).hasSize(1);
        assertThat(lines.get(0)).contains("\"entryType\":\"metadata\"");
        assertThat(lines.get(0)).contains("\"type\":\"summary\"");
    }

    @Test
    void testLoadMessages() {
        var storage = createStorage();
        var msg1 = createUserMessage("Hello");
        var msg2 = createUserMessage("World");

        storage.recordMessages(List.of(msg1, msg2));

        List<Message> loaded = storage.loadMessages();
        assertThat(loaded).hasSize(2);
        assertThat(loaded.get(0).type()).isEqualTo(MessageType.USER);
        assertThat(loaded.get(1).type()).isEqualTo(MessageType.USER);
    }

    @Test
    void testLoadMessagesEmpty() {
        var storage = createStorage();
        List<Message> loaded = storage.loadMessages();
        assertThat(loaded).isEmpty();
    }

    @Test
    void testLoadMessagesSkipsMetadata() {
        var storage = createStorage();
        var msg = createUserMessage("Hello");
        var metadata = mapper.createObjectNode().put("summary", "Test");

        storage.recordMessages(List.of(msg));
        storage.recordMetadata("summary", metadata);

        List<Message> loaded = storage.loadMessages();
        assertThat(loaded).hasSize(1);
    }

    @Test
    void testLoadMessagesSkipsCorruptLines() throws Exception {
        var storage = createStorage();
        var msg = createUserMessage("Valid");
        storage.recordMessages(List.of(msg));

        // Manually append a corrupt line
        Path indexFile = tempDir.resolve(sessionId.toString()).resolve("index.jsonl");
        Files.writeString(indexFile, Files.readString(indexFile) + "THIS IS NOT JSON\n");

        // Append another valid message
        var msg2 = createUserMessage("AlsoValid");
        storage.recordMessages(List.of(msg2));

        List<Message> loaded = storage.loadMessages();
        assertThat(loaded).hasSize(2);
    }

    @Test
    void testListSessions() {
        var id1 = SessionId.generate();
        var id2 = SessionId.generate();

        var storage1 = createStorage(id1);
        var storage2 = createStorage(id2);

        storage1.recordMessages(List.of(createUserMessage("Session 1")));
        storage2.recordMessages(List.of(createUserMessage("Session 2")));

        // listSessions operates on the parent dir
        List<SessionMetadata> sessions = storage1.listSessions();
        assertThat(sessions).hasSize(2);
    }

    @Test
    void testFlush() {
        var storage = createStorage();
        var msg = createUserMessage("Flushed");

        storage.recordMessages(List.of(msg));
        storage.flush(); // Should not throw

        Path indexFile = tempDir.resolve(sessionId.toString()).resolve("index.jsonl");
        assertThat(indexFile).exists();
    }

    @Test
    void testSessionDirCreation() {
        var storage = createStorage();
        Path sessionDir = tempDir.resolve(sessionId.toString());

        assertThat(sessionDir).doesNotExist();

        storage.recordMessages(List.of(createUserMessage("Hello")));

        assertThat(sessionDir).exists();
        assertThat(sessionDir).isDirectory();
    }

    @Test
    void testConcurrentWrites() throws Exception {
        var storage = createStorage();
        int threadCount = 10;
        int messagesPerThread = 50;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int t = 0; t < threadCount; t++) {
            executor.submit(() -> {
                try {
                    for (int i = 0; i < messagesPerThread; i++) {
                        storage.recordMessages(List.of(createUserMessage("Concurrent " + i)));
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        storage.flush();

        Path indexFile = tempDir.resolve(sessionId.toString()).resolve("index.jsonl");
        List<String> lines = Files.readAllLines(indexFile);
        // All messages should be recorded (some may be batched)
        assertThat(lines.size()).isEqualTo(threadCount * messagesPerThread);
    }

    @Test
    void testRoundTrip() {
        var storage = createStorage();
        List<Message> messages = List.of(
                createUserMessage("First message"),
                createUserMessage("Second message"),
                createUserMessage("Third message")
        );

        storage.recordMessages(messages);

        List<Message> loaded = storage.loadMessages();
        assertThat(loaded).hasSize(3);

        // Verify UUIDs match
        for (int i = 0; i < messages.size(); i++) {
            assertThat(loaded.get(i).uuid()).isEqualTo(messages.get(i).uuid());
        }
    }
}
