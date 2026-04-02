package com.claudecode.core.message;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class MessageTest {

    @Test
    void testUserMessageCreation() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        List<ContentBlock> content = List.of(new TextBlock("Hello"));

        UserMessage msg = new UserMessage(id, now, content, null, null);

        assertThat(msg.uuid()).isEqualTo(id);
        assertThat(msg.timestamp()).isEqualTo(now);
        assertThat(msg.type()).isEqualTo(MessageType.USER);
        assertThat(msg.content()).hasSize(1);
        assertThat(msg.toolUseResult()).isNull();
        assertThat(msg.sourceToolAssistantUUID()).isNull();
    }

    @Test
    void testUserMessageWithToolResult() {
        UUID id = UUID.randomUUID();
        UUID assistantUUID = UUID.randomUUID();
        Instant now = Instant.now();
        List<ContentBlock> content = List.of(new ToolResultBlock("tool-1", "result", false));

        UserMessage msg = new UserMessage(id, now, content, "tool_result", assistantUUID);

        assertThat(msg.toolUseResult()).isEqualTo("tool_result");
        assertThat(msg.sourceToolAssistantUUID()).isEqualTo(assistantUUID);
    }

    @Test
    void testAssistantMessageCreation() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        Usage usage = new Usage(100, 50, 10, 5);
        List<ContentBlock> content = List.of(new TextBlock("Response"));

        AssistantMessage msg = new AssistantMessage(
                id, now, "req-123", content, "end_turn", usage, "claude-3-opus", null, 0.05);

        assertThat(msg.uuid()).isEqualTo(id);
        assertThat(msg.timestamp()).isEqualTo(now);
        assertThat(msg.type()).isEqualTo(MessageType.ASSISTANT);
        assertThat(msg.requestId()).isEqualTo("req-123");
        assertThat(msg.stopReason()).isEqualTo("end_turn");
        assertThat(msg.usage()).isEqualTo(usage);
        assertThat(msg.model()).isEqualTo("claude-3-opus");
        assertThat(msg.apiError()).isNull();
        assertThat(msg.costUSD()).isEqualTo(0.05);
    }

    @Test
    void testAssistantMessageWithApiError() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();

        AssistantMessage msg = new AssistantMessage(
                id, now, "req-456", List.of(), null, Usage.EMPTY, "claude-3-opus", "rate_limited", 0.0);

        assertThat(msg.apiError()).isEqualTo("rate_limited");
    }

    @Test
    void testSystemInfoMessage() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();

        SystemInfoMessage msg = new SystemInfoMessage(id, now, "Session started", "info");

        assertThat(msg.type()).isEqualTo(MessageType.SYSTEM);
        assertThat(msg.subtype()).isEqualTo("info");
        assertThat(msg.message()).isEqualTo("Session started");
        assertThat(msg.level()).isEqualTo("info");
    }

    @Test
    void testSystemCompactBoundaryMessage() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();

        SystemCompactBoundaryMessage msg = new SystemCompactBoundaryMessage(id, now, "Summary text", 5000L);

        assertThat(msg.type()).isEqualTo(MessageType.SYSTEM);
        assertThat(msg.subtype()).isEqualTo("compact_boundary");
        assertThat(msg.summary()).isEqualTo("Summary text");
        assertThat(msg.tokensSaved()).isEqualTo(5000L);
    }

    @Test
    void testSystemApiErrorMessage() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();

        SystemApiErrorMessage msg = new SystemApiErrorMessage(id, now, "API rate limit exceeded", 429);

        assertThat(msg.type()).isEqualTo(MessageType.SYSTEM);
        assertThat(msg.subtype()).isEqualTo("api_error");
        assertThat(msg.error()).isEqualTo("API rate limit exceeded");
        assertThat(msg.statusCode()).isEqualTo(429);
    }

    @Test
    void testSystemLocalCommandMessage() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();

        SystemLocalCommandMessage msg = new SystemLocalCommandMessage(id, now, "/help", "Help output");

        assertThat(msg.type()).isEqualTo(MessageType.SYSTEM);
        assertThat(msg.subtype()).isEqualTo("local_command");
        assertThat(msg.command()).isEqualTo("/help");
        assertThat(msg.result()).isEqualTo("Help output");
    }

    @Test
    void testAttachmentMessage() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();

        AttachmentMessage msg = new AttachmentMessage(id, now, "file.txt", "text/plain", "content-data");

        assertThat(msg.type()).isEqualTo(MessageType.ATTACHMENT);
        assertThat(msg.fileName()).isEqualTo("file.txt");
        assertThat(msg.mediaType()).isEqualTo("text/plain");
        assertThat(msg.data()).isEqualTo("content-data");
    }

    @Test
    void testProgressMessage() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();

        ProgressMessage msg = new ProgressMessage(id, now, "tool-use-1", "Processing...");

        assertThat(msg.type()).isEqualTo(MessageType.PROGRESS);
        assertThat(msg.toolUseId()).isEqualTo("tool-use-1");
        assertThat(msg.content()).isEqualTo("Processing...");
    }

    @Test
    void testMessagePolymorphism() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();

        Message userMsg = new UserMessage(id, now, List.of(), null, null);
        Message assistantMsg = new AssistantMessage(id, now, null, List.of(), null, Usage.EMPTY, null, null, 0.0);
        Message systemMsg = new SystemInfoMessage(id, now, "info", "info");
        Message attachmentMsg = new AttachmentMessage(id, now, "f.txt", "text/plain", "data");
        Message progressMsg = new ProgressMessage(id, now, "tu-1", "prog");

        assertThat(userMsg).isInstanceOf(Message.class);
        assertThat(assistantMsg).isInstanceOf(Message.class);
        assertThat(systemMsg).isInstanceOf(Message.class);
        assertThat(attachmentMsg).isInstanceOf(Message.class);
        assertThat(progressMsg).isInstanceOf(Message.class);
    }

    @Test
    void testMessageTypeEnum() {
        assertThat(MessageType.values()).containsExactly(
                MessageType.USER, MessageType.ASSISTANT, MessageType.SYSTEM,
                MessageType.ATTACHMENT, MessageType.PROGRESS);
    }

    @Test
    void testSealedInterfacePatternMatching() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        Message msg = new UserMessage(id, now, List.of(), null, null);

        String result = switch (msg) {
            case UserMessage u -> "user";
            case AssistantMessage a -> "assistant";
            case SystemMessage s -> "system";
            case AttachmentMessage att -> "attachment";
            case ProgressMessage p -> "progress";
        };

        assertThat(result).isEqualTo("user");
    }

    @Test
    void testUserMessageContentIsImmutable() {
        List<ContentBlock> content = List.of(new TextBlock("Hello"));
        UserMessage msg = new UserMessage(UUID.randomUUID(), Instant.now(), content, null, null);

        assertThatThrownBy(() -> msg.content().add(new TextBlock("World")))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
