package com.claudecode.ui;

import com.claudecode.ui.event.UIEvent;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class UIEventTest {

    @Test
    void queryStartEvent() {
        var event = new UIEvent.QueryStartEvent();
        assertThat(event).isInstanceOf(UIEvent.class);
    }

    @Test
    void streamTextEvent() {
        var event = new UIEvent.StreamTextEvent("hello world");
        assertThat(event.text()).isEqualTo("hello world");
    }

    @Test
    void toolStartEvent() {
        var event = new UIEvent.ToolStartEvent("Read", "use-123");
        assertThat(event.toolName()).isEqualTo("Read");
        assertThat(event.toolUseId()).isEqualTo("use-123");
    }

    @Test
    void toolProgressEvent() {
        var event = new UIEvent.ToolProgressEvent("use-123", "reading file...");
        assertThat(event.toolUseId()).isEqualTo("use-123");
        assertThat(event.content()).isEqualTo("reading file...");
    }

    @Test
    void toolCompleteEventSuccess() {
        var event = new UIEvent.ToolCompleteEvent("use-123", "file contents", false);
        assertThat(event.toolUseId()).isEqualTo("use-123");
        assertThat(event.result()).isEqualTo("file contents");
        assertThat(event.isError()).isFalse();
    }

    @Test
    void toolCompleteEventError() {
        var event = new UIEvent.ToolCompleteEvent("use-456", "file not found", true);
        assertThat(event.isError()).isTrue();
    }

    @Test
    void completionEvent() {
        var event = new UIEvent.CompletionEvent("end_turn");
        assertThat(event.stopReason()).isEqualTo("end_turn");
    }

    @Test
    void errorEvent() {
        var event = new UIEvent.ErrorEvent("something went wrong");
        assertThat(event.error()).isEqualTo("something went wrong");
    }

    @Test
    void recordEquality() {
        assertThat(new UIEvent.StreamTextEvent("a")).isEqualTo(new UIEvent.StreamTextEvent("a"));
        assertThat(new UIEvent.StreamTextEvent("a")).isNotEqualTo(new UIEvent.StreamTextEvent("b"));
        assertThat(new UIEvent.QueryStartEvent()).isEqualTo(new UIEvent.QueryStartEvent());
    }

    @Test
    void patternMatchingWithSwitch() {
        UIEvent event = new UIEvent.StreamTextEvent("test");
        String result = switch (event) {
            case UIEvent.QueryStartEvent e -> "query-start";
            case UIEvent.StreamTextEvent e -> "stream:" + e.text();
            case UIEvent.ToolStartEvent e -> "tool-start:" + e.toolName();
            case UIEvent.ToolProgressEvent e -> "tool-progress";
            case UIEvent.ToolCompleteEvent e -> "tool-complete";
            case UIEvent.CompletionEvent e -> "completion:" + e.stopReason();
            case UIEvent.ErrorEvent e -> "error:" + e.error();
        };
        assertThat(result).isEqualTo("stream:test");
    }
}
