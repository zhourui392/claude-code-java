package com.claudecode.cli.commands;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for CommandRegistry - register, find, and list commands.
 */
class CommandRegistryTest {

    private CommandRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new CommandRegistry();
    }

    @Test
    void testRegisterAndFind() {
        var cmd = new HelpCommand(registry);
        registry.register(cmd);

        assertThat(registry.find("help")).isSameAs(cmd);
    }

    @Test
    void testFindUnknown() {
        assertThat(registry.find("nonexistent")).isNull();
    }

    @Test
    void testAllCommandNames() {
        registry.register(new HelpCommand(registry));
        registry.register(new ExitCommand());
        registry.register(new ClearCommand());

        assertThat(registry.allCommandNames())
                .containsExactly("help", "exit", "clear");
    }

    @Test
    void testAllCommandNamesFiltersDisabled() {
        registry.register(new HelpCommand(registry));
        registry.register(new SlashCommand() {
            @Override public String name() { return "hidden"; }
            @Override public String description() { return "Hidden command"; }
            @Override public boolean isEnabled() { return false; }
            @Override public void execute(String args, SlashCommandContext context) {}
        });

        assertThat(registry.allCommandNames()).containsExactly("help");
    }

    @Test
    void testAlias() {
        var exitCmd = new ExitCommand();
        registry.register(exitCmd);
        registry.registerAlias("quit", "exit");

        assertThat(registry.find("quit")).isSameAs(exitCmd);
    }

    @Test
    void testAliasForNonexistent() {
        registry.registerAlias("quit", "exit");
        assertThat(registry.find("quit")).isNull();
    }

    @Test
    void testAllCommands() {
        registry.register(new HelpCommand(registry));
        registry.register(new ExitCommand());

        assertThat(registry.allCommands()).hasSize(2);
        assertThat(registry.allCommands()).containsKey("help");
        assertThat(registry.allCommands()).containsKey("exit");
    }

    @Test
    void testEmptyRegistry() {
        assertThat(registry.allCommandNames()).isEmpty();
        assertThat(registry.allCommands()).isEmpty();
    }

    @Test
    void testRegisterMultipleCommands() {
        registry.register(new HelpCommand(registry));
        registry.register(new ExitCommand());
        registry.register(new ClearCommand());
        registry.register(new CompactCommand());
        registry.register(new CostCommand());
        registry.register(new ModelCommand());
        registry.register(new UndoCommand());
        registry.register(new DiffCommand());
        registry.register(new StatusCommand());
        registry.register(new InitCommand());

        assertThat(registry.allCommandNames()).hasSize(10);
    }

    @Test
    void testRegisterOverwritesSameName() {
        var cmd1 = new ClearCommand();
        var cmd2 = new ClearCommand();
        registry.register(cmd1);
        registry.register(cmd2);

        assertThat(registry.find("clear")).isSameAs(cmd2);
        assertThat(registry.allCommandNames()).hasSize(1);
    }
}
