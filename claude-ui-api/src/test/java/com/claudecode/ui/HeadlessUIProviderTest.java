package com.claudecode.ui;

import com.claudecode.ui.model.PermissionRequest;
import com.claudecode.ui.model.RenderableMessage;
import com.claudecode.ui.model.RenderableToolResult;
import com.claudecode.ui.spi.HeadlessUIProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class HeadlessUIProviderTest {

    private ByteArrayOutputStream outputStream;
    private HeadlessUIProvider provider;

    @BeforeEach
    void setUp() {
        outputStream = new ByteArrayOutputStream();
        provider = new HeadlessUIProvider(new PrintStream(outputStream));
        provider.initialize(new UIContext(false, false, 80, "default"));
    }

    @Test
    void rendererRenderText() {
        provider.renderer().renderText("hello");
        assertThat(outputStream.toString()).isEqualTo("hello");
    }

    @Test
    void rendererRenderMessage() {
        provider.renderer().renderMessage(
                new RenderableMessage("assistant", "Hi there", Instant.now()));
        assertThat(outputStream.toString()).contains("[assistant] Hi there");
    }

    @Test
    void rendererRenderToolResultSuccess() {
        provider.renderer().renderToolResult(
                new RenderableToolResult("Read", "file content", false));
        assertThat(outputStream.toString()).contains("[Read RESULT] file content");
    }

    @Test
    void rendererRenderToolResultError() {
        provider.renderer().renderToolResult(
                new RenderableToolResult("Write", "permission denied", true));
        assertThat(outputStream.toString()).contains("[Write ERROR] permission denied");
    }

    @Test
    void rendererRenderInfo() {
        provider.renderer().renderInfo("some info");
        assertThat(outputStream.toString()).contains("[INFO] some info");
    }

    @Test
    void rendererRenderWarning() {
        provider.renderer().renderWarning("some warning");
        assertThat(outputStream.toString()).contains("[WARN] some warning");
    }

    @Test
    void rendererRenderError() {
        provider.renderer().renderError("some error");
        assertThat(outputStream.toString()).contains("[ERROR] some error");
    }

    @Test
    void rendererClearDoesNotThrow() {
        assertThatCode(() -> provider.renderer().clear()).doesNotThrowAnyException();
    }

    @Test
    void permissionPrompterAutoDenies() {
        var request = new PermissionRequest("Bash", "run command", "ls -la", List.of());
        var decision = provider.permissionPrompter().promptForPermission(request).join();

        assertThat(decision).isInstanceOf(PermissionDecision.Denied.class);
        assertThat(((PermissionDecision.Denied) decision).reason()).contains("Headless");
    }

    @Test
    void inputReaderIsNotInteractive() {
        assertThat(provider.inputReader().isInteractive()).isFalse();
    }

    @Test
    void inputReaderReadLineReturnsEmpty() {
        String result = provider.inputReader().readLine("prompt> ").join();
        assertThat(result).isEmpty();
    }

    @Test
    void inputReaderReadMultiLineReturnsEmpty() {
        String result = provider.inputReader().readMultiLine("prompt> ").join();
        assertThat(result).isEmpty();
    }

    @Test
    void progressReporterLifecycle() {
        ProgressHandle handle = provider.progressReporter().startProgress("Loading...");
        assertThat(handle).isNotNull();
        assertThat(handle.id()).isNotEmpty();
        assertThat(outputStream.toString()).contains("[PROGRESS] Loading...");

        outputStream.reset();
        provider.progressReporter().updateProgress(handle, "50% done");
        assertThat(outputStream.toString()).contains("[PROGRESS] 50% done");

        assertThatCode(() -> provider.progressReporter().endProgress(handle))
                .doesNotThrowAnyException();
    }

    @Test
    void initializeAndShutdownDoNotThrow() {
        var freshProvider = new HeadlessUIProvider(new PrintStream(outputStream));
        assertThatCode(() -> freshProvider.initialize(
                new UIContext(false, false, 120, "dark"))).doesNotThrowAnyException();
        assertThatCode(freshProvider::shutdown).doesNotThrowAnyException();
    }

    @Test
    void allComponentsAreNonNull() {
        assertThat(provider.renderer()).isNotNull();
        assertThat(provider.permissionPrompter()).isNotNull();
        assertThat(provider.inputReader()).isNotNull();
        assertThat(provider.progressReporter()).isNotNull();
    }
}
