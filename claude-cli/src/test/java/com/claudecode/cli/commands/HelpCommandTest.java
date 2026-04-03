package com.claudecode.cli.commands;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for HelpCommand - test help output.
 */
class HelpCommandTest {

    private CommandRegistry registry;
    private HelpCommand helpCommand;
    private StringWriter outputBuffer;
    private SlashCommandContext context;

    @BeforeEach
    void setUp() {
        registry = new CommandRegistry();
        helpCommand = new HelpCommand(registry);
        registry.register(helpCommand);

        outputBuffer = new StringWriter();
        context = new SlashCommandContext(null, null, new PrintWriter(outputBuffer));
    }

    @Test
    void testName() {
        assertThat(helpCommand.name()).isEqualTo("help");
    }

    @Test
    void testDescription() {
        assertThat(helpCommand.description()).isEqualTo("Show available commands");
    }

    @Test
    void testShowsAllRegisteredCommands() {
        registry.register(new ExitCommand());
        registry.register(new ClearCommand());

        helpCommand.execute("", context);
        String output = outputBuffer.toString();

        assertThat(output).contains("/help");
        assertThat(output).contains("/exit");
        assertThat(output).contains("/clear");
    }

    @Test
    void testShowsDescriptions() {
        registry.register(new ExitCommand());

        helpCommand.execute("", context);
        String output = outputBuffer.toString();

        assertThat(output).contains("Show available commands");
        assertThat(output).contains("Exit Claude Code");
    }

    @Test
    void testShowsArgumentHints() {
        registry.register(new CompactCommand());

        helpCommand.execute("", context);
        String output = outputBuffer.toString();

        assertThat(output).contains("/compact <optional instructions>");
    }

    @Test
    void testHeaderPresent() {
        helpCommand.execute("", context);
        String output = outputBuffer.toString();

        assertThat(output).contains("Available commands:");
    }

    @Test
    void testDisabledCommandsNotShown() {
        registry.register(new SlashCommand() {
            @Override public String name() { return "hidden"; }
            @Override public String description() { return "Should not appear"; }
            @Override public boolean isEnabled() { return false; }
            @Override public void execute(String args, SlashCommandContext context) {}
        });

        helpCommand.execute("", context);
        String output = outputBuffer.toString();

        assertThat(output).doesNotContain("/hidden");
    }
}
