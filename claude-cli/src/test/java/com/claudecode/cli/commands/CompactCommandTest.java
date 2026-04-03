package com.claudecode.cli.commands;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for CompactCommand - test compact behavior.
 */
class CompactCommandTest {

    private CompactCommand compactCommand;
    private StringWriter outputBuffer;
    private SlashCommandContext context;

    @BeforeEach
    void setUp() {
        compactCommand = new CompactCommand();
        outputBuffer = new StringWriter();
        context = new SlashCommandContext(null, null, new PrintWriter(outputBuffer));
    }

    @Test
    void testName() {
        assertThat(compactCommand.name()).isEqualTo("compact");
    }

    @Test
    void testDescription() {
        assertThat(compactCommand.description()).isEqualTo("Compress conversation history");
    }

    @Test
    void testArgumentHint() {
        assertThat(compactCommand.argumentHint()).isEqualTo("<optional instructions>");
    }

    @Test
    void testExecuteWithoutInstructions() {
        compactCommand.execute("", context);
        String output = outputBuffer.toString();
        assertThat(output).contains("Compacting conversation...");
        assertThat(output).contains("Conversation compacted.");
    }

    @Test
    void testExecuteWithInstructions() {
        compactCommand.execute("keep code blocks", context);
        String output = outputBuffer.toString();
        assertThat(output).contains("Compacting conversation...");
        assertThat(output).contains("Compacted with instructions: keep code blocks");
    }

    @Test
    void testExecuteWithBlankArgs() {
        compactCommand.execute("   ", context);
        String output = outputBuffer.toString();
        assertThat(output).contains("Conversation compacted.");
        assertThat(output).doesNotContain("with instructions");
    }

    @Test
    void testIsEnabled() {
        assertThat(compactCommand.isEnabled()).isTrue();
    }
}
