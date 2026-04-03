package com.claudecode.ui.spi;

import com.claudecode.ui.*;
import com.claudecode.ui.model.PermissionRequest;
import com.claudecode.ui.model.RenderableMessage;
import com.claudecode.ui.model.RenderableToolResult;

import java.io.PrintStream;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * A non-interactive (headless) UI provider suitable for pipe mode and automated usage.
 * <p>
 * Output is written to a {@link PrintStream}. Permissions are automatically denied.
 * Input operations return empty results.
 */
public class HeadlessUIProvider implements UIProvider {

    private final PrintStream out;
    private final HeadlessRenderer renderer;
    private final HeadlessPermissionPrompter permissionPrompter;
    private final HeadlessInputReader inputReader;
    private final HeadlessProgressReporter progressReporter;

    /**
     * Creates a headless UI provider that writes to the given print stream.
     *
     * @param out the output stream
     */
    public HeadlessUIProvider(PrintStream out) {
        this.out = out;
        this.renderer = new HeadlessRenderer(out);
        this.permissionPrompter = new HeadlessPermissionPrompter();
        this.inputReader = new HeadlessInputReader();
        this.progressReporter = new HeadlessProgressReporter(out);
    }

    /**
     * Creates a headless UI provider that writes to {@link System#out}.
     */
    public HeadlessUIProvider() {
        this(System.out);
    }

    @Override
    public void initialize(UIContext context) {
        // No initialization needed for headless mode
    }

    @Override
    public UIRenderer renderer() {
        return renderer;
    }

    @Override
    public PermissionPrompter permissionPrompter() {
        return permissionPrompter;
    }

    @Override
    public InputReader inputReader() {
        return inputReader;
    }

    @Override
    public ProgressReporter progressReporter() {
        return progressReporter;
    }

    @Override
    public void shutdown() {
        // No cleanup needed for headless mode
    }

    // --- Inner implementations ---

    private static class HeadlessRenderer implements UIRenderer {
        private final PrintStream out;

        HeadlessRenderer(PrintStream out) {
            this.out = out;
        }

        @Override
        public void renderText(String text) {
            out.print(text);
        }

        @Override
        public void renderMessage(RenderableMessage message) {
            out.println("[" + message.role() + "] " + message.content());
        }

        @Override
        public void renderToolResult(RenderableToolResult toolResult) {
            String prefix = toolResult.isError() ? "ERROR" : "RESULT";
            out.println("[" + toolResult.toolName() + " " + prefix + "] " + toolResult.result());
        }

        @Override
        public void renderInfo(String info) {
            out.println("[INFO] " + info);
        }

        @Override
        public void renderWarning(String warning) {
            out.println("[WARN] " + warning);
        }

        @Override
        public void renderError(String error) {
            out.println("[ERROR] " + error);
        }

        @Override
        public void clear() {
            // No-op in headless mode
        }
    }

    private static class HeadlessPermissionPrompter implements PermissionPrompter {
        @Override
        public CompletableFuture<PermissionDecision> promptForPermission(PermissionRequest request) {
            // Auto-deny in headless mode
            return CompletableFuture.completedFuture(
                    PermissionDecision.denied("Headless mode: permissions are automatically denied"));
        }
    }

    private static class HeadlessInputReader implements InputReader {
        @Override
        public CompletableFuture<String> readLine(String prompt) {
            return CompletableFuture.completedFuture("");
        }

        @Override
        public CompletableFuture<String> readMultiLine(String prompt) {
            return CompletableFuture.completedFuture("");
        }

        @Override
        public boolean isInteractive() {
            return false;
        }
    }

    private static class HeadlessProgressReporter implements ProgressReporter {
        private final PrintStream out;

        HeadlessProgressReporter(PrintStream out) {
            this.out = out;
        }

        @Override
        public ProgressHandle startProgress(String label) {
            String id = UUID.randomUUID().toString();
            out.println("[PROGRESS] " + label);
            return new ProgressHandle(id);
        }

        @Override
        public void updateProgress(ProgressHandle handle, String message) {
            out.println("[PROGRESS] " + message);
        }

        @Override
        public void endProgress(ProgressHandle handle) {
            // No-op
        }
    }
}
