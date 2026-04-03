package com.claudecode.cli.commands;

import com.claudecode.session.state.SessionState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for CostCommand - test cost display.
 */
class CostCommandTest {

    private CostCommand costCommand;
    private StringWriter outputBuffer;

    @BeforeEach
    void setUp() {
        costCommand = new CostCommand();
        outputBuffer = new StringWriter();
    }

    @Test
    void testName() {
        assertThat(costCommand.name()).isEqualTo("cost");
    }

    @Test
    void testDescription() {
        assertThat(costCommand.description()).isEqualTo("Show token usage and costs");
    }

    @Test
    void testDisplayZeroCost() {
        SessionState state = SessionState.create(Path.of("/tmp"));
        var context = new SlashCommandContext(state, null, new PrintWriter(outputBuffer));

        costCommand.execute("", context);
        String output = outputBuffer.toString();

        assertThat(output).contains("Total cost: $0.0000");
    }

    @Test
    void testDisplayCostWithNoSession() {
        var context = new SlashCommandContext(null, null, new PrintWriter(outputBuffer));

        costCommand.execute("", context);
        String output = outputBuffer.toString();

        assertThat(output).contains("No cost data available.");
    }

    @Test
    void testDisplayCostWithSession() {
        SessionState state = SessionState.create(Path.of("/tmp"));
        var context = new SlashCommandContext(state, null, new PrintWriter(outputBuffer));

        costCommand.execute("", context);
        String output = outputBuffer.toString();

        assertThat(output).contains("Total cost:");
        assertThat(output).contains("API duration:");
    }

    @Test
    void testIsEnabled() {
        assertThat(costCommand.isEnabled()).isTrue();
    }
}
