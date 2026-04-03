package com.claudecode.cli.commands;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for ClearCommand - test clear behavior.
 */
class ClearCommandTest {

    private ClearCommand clearCommand;
    private StringWriter outputBuffer;
    private SlashCommandContext context;

    @BeforeEach
    void setUp() {
        clearCommand = new ClearCommand();
        outputBuffer = new StringWriter();
        context = new SlashCommandContext(null, null, new PrintWriter(outputBuffer));
    }

    @Test
    void testName() {
        assertThat(clearCommand.name()).isEqualTo("clear");
    }

    @Test
    void testDescription() {
        assertThat(clearCommand.description()).isEqualTo("Clear conversation history");
    }

    @Test
    void testExecuteOutputsClearedMessage() {
        clearCommand.execute("", context);
        assertThat(outputBuffer.toString()).contains("Conversation cleared.");
    }

    @Test
    void testIsEnabled() {
        assertThat(clearCommand.isEnabled()).isTrue();
    }

    @Test
    void testArgumentHintIsEmpty() {
        assertThat(clearCommand.argumentHint()).isEmpty();
    }
}
