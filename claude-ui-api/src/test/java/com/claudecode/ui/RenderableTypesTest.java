package com.claudecode.ui;

import com.claudecode.ui.model.PermissionRequest;
import com.claudecode.ui.model.RenderableMessage;
import com.claudecode.ui.model.RenderableProgress;
import com.claudecode.ui.model.RenderableToolResult;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class RenderableTypesTest {

    @Test
    void renderableMessageFields() {
        Instant now = Instant.now();
        var msg = new RenderableMessage("assistant", "Hello!", now);
        assertThat(msg.role()).isEqualTo("assistant");
        assertThat(msg.content()).isEqualTo("Hello!");
        assertThat(msg.timestamp()).isEqualTo(now);
    }

    @Test
    void renderableMessageEquality() {
        Instant ts = Instant.parse("2025-01-01T00:00:00Z");
        var a = new RenderableMessage("user", "hi", ts);
        var b = new RenderableMessage("user", "hi", ts);
        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
    }

    @Test
    void renderableToolResultFields() {
        var result = new RenderableToolResult("Bash", "output", false);
        assertThat(result.toolName()).isEqualTo("Bash");
        assertThat(result.result()).isEqualTo("output");
        assertThat(result.isError()).isFalse();
    }

    @Test
    void renderableToolResultError() {
        var result = new RenderableToolResult("Write", "failed", true);
        assertThat(result.isError()).isTrue();
    }

    @Test
    void renderableToolResultEquality() {
        var a = new RenderableToolResult("Read", "data", false);
        var b = new RenderableToolResult("Read", "data", false);
        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
    }

    @Test
    void renderableProgressFields() {
        var progress = new RenderableProgress("Loading files", 0.75);
        assertThat(progress.description()).isEqualTo("Loading files");
        assertThat(progress.percentage()).isEqualTo(0.75);
    }

    @Test
    void renderableProgressEquality() {
        var a = new RenderableProgress("task", 0.5);
        var b = new RenderableProgress("task", 0.5);
        assertThat(a).isEqualTo(b);
    }

    @Test
    void permissionRequestFields() {
        var req = new PermissionRequest("Bash", "Run command", "ls -la",
                List.of("Allow", "Deny"));
        assertThat(req.toolName()).isEqualTo("Bash");
        assertThat(req.description()).isEqualTo("Run command");
        assertThat(req.details()).isEqualTo("ls -la");
        assertThat(req.suggestions()).containsExactly("Allow", "Deny");
    }

    @Test
    void permissionRequestEquality() {
        var a = new PermissionRequest("Read", "desc", "details", List.of("a"));
        var b = new PermissionRequest("Read", "desc", "details", List.of("a"));
        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
    }

    @Test
    void permissionRequestEmptySuggestions() {
        var req = new PermissionRequest("tool", "desc", "details", List.of());
        assertThat(req.suggestions()).isEmpty();
    }

    @Test
    void uiContextFields() {
        var ctx = new UIContext(true, true, 120, "dark");
        assertThat(ctx.interactive()).isTrue();
        assertThat(ctx.colorEnabled()).isTrue();
        assertThat(ctx.terminalWidth()).isEqualTo(120);
        assertThat(ctx.theme()).isEqualTo("dark");
    }

    @Test
    void uiContextEquality() {
        var a = new UIContext(false, false, 80, "light");
        var b = new UIContext(false, false, 80, "light");
        assertThat(a).isEqualTo(b);
    }

    @Test
    void progressHandleFields() {
        var handle = new ProgressHandle("abc-123");
        assertThat(handle.id()).isEqualTo("abc-123");
    }

    @Test
    void progressHandleEquality() {
        var a = new ProgressHandle("id1");
        var b = new ProgressHandle("id1");
        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
    }
}
