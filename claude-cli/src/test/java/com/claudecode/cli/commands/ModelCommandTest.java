package com.claudecode.cli.commands;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for ModelCommand - test model display and change.
 */
class ModelCommandTest {

    private ModelCommand modelCommand;
    private StringWriter outputBuffer;
    private SlashCommandContext context;

    @BeforeEach
    void setUp() {
        modelCommand = new ModelCommand();
        outputBuffer = new StringWriter();
        context = new SlashCommandContext(null, null, new PrintWriter(outputBuffer));
    }

    @Test
    void testName() {
        assertThat(modelCommand.name()).isEqualTo("model");
    }

    @Test
    void testDescription() {
        assertThat(modelCommand.description()).isEqualTo("Show or change the current model");
    }

    @Test
    void testArgumentHint() {
        assertThat(modelCommand.argumentHint()).isEqualTo("<model-name>");
    }

    @Test
    void testShowCurrentModel() {
        modelCommand.execute("", context);
        String output = outputBuffer.toString();
        assertThat(output).contains("Current model: claude-sonnet-4-20250514");
    }

    @Test
    void testShowCurrentModelWithNull() {
        modelCommand.execute(null, context);
        String output = outputBuffer.toString();
        assertThat(output).contains("Current model:");
    }

    @Test
    void testChangeModel() {
        modelCommand.execute("claude-opus-4-20250514", context);
        String output = outputBuffer.toString();
        assertThat(output).contains("Model changed from claude-sonnet-4-20250514 to claude-opus-4-20250514");
    }

    @Test
    void testChangeModelUpdatesState() {
        modelCommand.execute("claude-opus-4-20250514", context);
        assertThat(modelCommand.getCurrentModel()).isEqualTo("claude-opus-4-20250514");
    }

    @Test
    void testCustomInitialModel() {
        var cmd = new ModelCommand("custom-model");
        cmd.execute("", context);
        String output = outputBuffer.toString();
        assertThat(output).contains("Current model: custom-model");
    }

    @Test
    void testNullInitialModelUsesDefault() {
        var cmd = new ModelCommand(null);
        assertThat(cmd.getCurrentModel()).isEqualTo("claude-sonnet-4-20250514");
    }

    @Test
    void testIsEnabled() {
        assertThat(modelCommand.isEnabled()).isTrue();
    }
}
