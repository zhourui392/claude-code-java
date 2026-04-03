package com.claudecode.cli.pipe;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for PipeMode - test stdin -> stdout pipeline.
 */
class PipeModeTest {

    private PipeMode createPipeMode(String stdinContent) {
        var stdin = new ByteArrayInputStream(stdinContent.getBytes(StandardCharsets.UTF_8));
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        return new PipeMode(stdin, new PrintStream(stdout), new PrintStream(stderr));
    }

    private String getStdout(PipeMode pipeMode, String stdinContent) {
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        var stdin = new ByteArrayInputStream(stdinContent.getBytes(StandardCharsets.UTF_8));
        var pm = new PipeMode(stdin, new PrintStream(stdout), new PrintStream(stderr));
        pm.run(null);
        return stdout.toString(StandardCharsets.UTF_8);
    }

    @Test
    void testRunWithInitialPrompt() {
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        var stdin = new ByteArrayInputStream(new byte[0]);
        var pipeMode = new PipeMode(stdin, new PrintStream(stdout), new PrintStream(stderr));

        int exitCode = pipeMode.run("hello world");

        assertThat(exitCode).isEqualTo(0);
        assertThat(stdout.toString(StandardCharsets.UTF_8)).isEqualTo("hello world");
    }

    @Test
    void testRunWithStdin() {
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        var stdin = new ByteArrayInputStream("from stdin".getBytes(StandardCharsets.UTF_8));
        var pipeMode = new PipeMode(stdin, new PrintStream(stdout), new PrintStream(stderr));

        int exitCode = pipeMode.run(null);

        assertThat(exitCode).isEqualTo(0);
        assertThat(stdout.toString(StandardCharsets.UTF_8)).isEqualTo("from stdin");
    }

    @Test
    void testRunEmptyInput() {
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        var stdin = new ByteArrayInputStream(new byte[0]);
        var pipeMode = new PipeMode(stdin, new PrintStream(stdout), new PrintStream(stderr));

        int exitCode = pipeMode.run(null);

        assertThat(exitCode).isEqualTo(1);
        assertThat(stderr.toString(StandardCharsets.UTF_8)).contains("No input provided");
    }

    @Test
    void testRunBlankPrompt() {
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        var stdin = new ByteArrayInputStream(new byte[0]);
        var pipeMode = new PipeMode(stdin, new PrintStream(stdout), new PrintStream(stderr));

        int exitCode = pipeMode.run("   ");

        assertThat(exitCode).isEqualTo(1);
    }

    @Test
    void testRunNullPromptReadsStdin() {
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        var stdin = new ByteArrayInputStream("stdin content".getBytes(StandardCharsets.UTF_8));
        var pipeMode = new PipeMode(stdin, new PrintStream(stdout), new PrintStream(stderr));

        int exitCode = pipeMode.run(null);

        assertThat(exitCode).isEqualTo(0);
        assertThat(stdout.toString(StandardCharsets.UTF_8)).isEqualTo("stdin content");
    }

    @Test
    void testRunMultilineStdin() {
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        var stdin = new ByteArrayInputStream("line1\nline2\nline3".getBytes(StandardCharsets.UTF_8));
        var pipeMode = new PipeMode(stdin, new PrintStream(stdout), new PrintStream(stderr));

        int exitCode = pipeMode.run(null);

        assertThat(exitCode).isEqualTo(0);
        assertThat(stdout.toString(StandardCharsets.UTF_8)).isEqualTo("line1\nline2\nline3");
    }

    @Test
    void testPromptTakesPrecedenceOverStdin() {
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        var stdin = new ByteArrayInputStream("stdin content".getBytes(StandardCharsets.UTF_8));
        var pipeMode = new PipeMode(stdin, new PrintStream(stdout), new PrintStream(stderr));

        int exitCode = pipeMode.run("prompt content");

        assertThat(exitCode).isEqualTo(0);
        assertThat(stdout.toString(StandardCharsets.UTF_8)).isEqualTo("prompt content");
    }

    @Test
    void testExitCodeSuccess() {
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        var stdin = new ByteArrayInputStream(new byte[0]);
        var pipeMode = new PipeMode(stdin, new PrintStream(stdout), new PrintStream(stderr));

        assertThat(pipeMode.run("some input")).isEqualTo(0);
    }

    @Test
    void testExitCodeFailure() {
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        var stdin = new ByteArrayInputStream(new byte[0]);
        var pipeMode = new PipeMode(stdin, new PrintStream(stdout), new PrintStream(stderr));

        assertThat(pipeMode.run(null)).isEqualTo(1);
    }
}
