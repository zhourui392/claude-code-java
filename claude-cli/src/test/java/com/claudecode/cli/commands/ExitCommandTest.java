package com.claudecode.cli.commands;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for ExitCommand - test exit behavior.
 */
class ExitCommandTest {

    private ExitCommand exitCommand;
    private StringWriter outputBuffer;
    private SlashCommandContext context;

    @BeforeEach
    void setUp() {
        exitCommand = new ExitCommand();
        outputBuffer = new StringWriter();
        context = new SlashCommandContext(null, null, new PrintWriter(outputBuffer));
    }

    @Test
    void testName() {
        assertThat(exitCommand.name()).isEqualTo("exit");
    }

    @Test
    void testDescription() {
        assertThat(exitCommand.description()).isEqualTo("Exit Claude Code");
    }

    @Test
    void testExecuteThrowsExitException() {
        assertThatThrownBy(() -> exitCommand.execute("", context))
                .isInstanceOf(ExitCommand.ExitException.class);
    }

    @Test
    void testExitExceptionHasCodeZero() {
        try {
            exitCommand.execute("", context);
        } catch (ExitCommand.ExitException e) {
            assertThat(e.getExitCode()).isEqualTo(0);
        }
    }

    @Test
    void testPrintsGoodbye() {
        try {
            exitCommand.execute("", context);
        } catch (ExitCommand.ExitException e) {
            // expected
        }
        assertThat(outputBuffer.toString()).contains("Goodbye!");
    }

    @Test
    void testIsEnabled() {
        assertThat(exitCommand.isEnabled()).isTrue();
    }
}
