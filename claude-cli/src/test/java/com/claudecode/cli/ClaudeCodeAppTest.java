package com.claudecode.cli;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for ClaudeCodeApp CLI argument parsing with Picocli.
 */
class ClaudeCodeAppTest {

    private ClaudeCodeApp parseArgs(String... args) {
        var app = new ClaudeCodeApp();
        new CommandLine(app).parseArgs(args);
        return app;
    }

    @Test
    void testParseMessageFlag() {
        var app = parseArgs("-m", "hello world");
        assertThat(app.getMessage()).isEqualTo("hello world");
    }

    @Test
    void testParseMessageLongFlag() {
        var app = parseArgs("--message", "fix the bug");
        assertThat(app.getMessage()).isEqualTo("fix the bug");
    }

    @Test
    void testParsePipeFlag() {
        var app = parseArgs("-p");
        assertThat(app.isPipe()).isTrue();
    }

    @Test
    void testParsePipeLongFlag() {
        var app = parseArgs("--pipe");
        assertThat(app.isPipe()).isTrue();
    }

    @Test
    void testParseContinueFlag() {
        var app = parseArgs("-c");
        assertThat(app.isContinueSession()).isTrue();
    }

    @Test
    void testParseContinueLongFlag() {
        var app = parseArgs("--continue");
        assertThat(app.isContinueSession()).isTrue();
    }

    @Test
    void testParseResumeWithSessionId() {
        var app = parseArgs("--resume", "abc123");
        assertThat(app.getResumeSessionId()).isEqualTo("abc123");
    }

    @Test
    void testParseResumeWithoutSessionId() {
        var app = parseArgs("--resume");
        assertThat(app.getResumeSessionId()).isEqualTo("last");
    }

    @Test
    void testParseCwd() {
        var app = parseArgs("--cwd", "/tmp/project");
        assertThat(app.getCwd()).isEqualTo(Path.of("/tmp/project"));
    }

    @Test
    void testParseDebug() {
        var app = parseArgs("--debug");
        assertThat(app.isDebug()).isTrue();
    }

    @Test
    void testParseModel() {
        var app = parseArgs("--model", "claude-opus-4-20250514");
        assertThat(app.getModel()).isEqualTo("claude-opus-4-20250514");
    }

    @Test
    void testParseMaxTurns() {
        var app = parseArgs("--max-turns", "10");
        assertThat(app.getMaxTurns()).isEqualTo(10);
    }

    @Test
    void testParseNoTrust() {
        var app = parseArgs("--no-trust");
        assertThat(app.isNoTrust()).isTrue();
    }

    @Test
    void testParsePositionalArgs() {
        var app = parseArgs("fix", "the", "bug");
        assertThat(app.getPositionalArgs()).containsExactly("fix", "the", "bug");
    }

    @Test
    void testParseMultipleFlags() {
        var app = parseArgs("-p", "--debug", "--model", "claude-opus-4-20250514", "--max-turns", "5");
        assertThat(app.isPipe()).isTrue();
        assertThat(app.isDebug()).isTrue();
        assertThat(app.getModel()).isEqualTo("claude-opus-4-20250514");
        assertThat(app.getMaxTurns()).isEqualTo(5);
    }

    @Test
    void testDefaultValues() {
        var app = parseArgs();
        assertThat(app.getMessage()).isNull();
        assertThat(app.isPipe()).isFalse();
        assertThat(app.isContinueSession()).isFalse();
        assertThat(app.getResumeSessionId()).isNull();
        assertThat(app.getCwd()).isNull();
        assertThat(app.isDebug()).isFalse();
        assertThat(app.getModel()).isNull();
        assertThat(app.getMaxTurns()).isEqualTo(0);
        assertThat(app.isNoTrust()).isFalse();
        assertThat(app.getPositionalArgs()).isNull();
    }

    @Test
    void testVersionFlag() {
        var app = parseArgs("--version");
        assertThat(app.isVersionRequested()).isTrue();
    }

    @Test
    void testMessageWithPipe() {
        var app = parseArgs("-m", "explain this code", "-p");
        assertThat(app.getMessage()).isEqualTo("explain this code");
        assertThat(app.isPipe()).isTrue();
    }
}
