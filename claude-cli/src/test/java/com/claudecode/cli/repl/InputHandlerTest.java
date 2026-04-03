package com.claudecode.cli.repl;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for InputHandler - slash command and shell command detection/parsing.
 */
class InputHandlerTest {

    // --- isSlashCommand ---

    @Test
    void testIsSlashCommand_withSlashPrefix() {
        assertThat(InputHandler.isSlashCommand("/help")).isTrue();
    }

    @Test
    void testIsSlashCommand_withSlashAndArgs() {
        assertThat(InputHandler.isSlashCommand("/model claude-opus-4-20250514")).isTrue();
    }

    @Test
    void testIsSlashCommand_withLeadingWhitespace() {
        assertThat(InputHandler.isSlashCommand("  /help")).isTrue();
    }

    @Test
    void testIsSlashCommand_normalInput() {
        assertThat(InputHandler.isSlashCommand("fix the bug")).isFalse();
    }

    @Test
    void testIsSlashCommand_null() {
        assertThat(InputHandler.isSlashCommand(null)).isFalse();
    }

    @Test
    void testIsSlashCommand_blank() {
        assertThat(InputHandler.isSlashCommand("   ")).isFalse();
    }

    @Test
    void testIsSlashCommand_empty() {
        assertThat(InputHandler.isSlashCommand("")).isFalse();
    }

    @Test
    void testIsSlashCommand_shellCommand() {
        assertThat(InputHandler.isSlashCommand("!ls")).isFalse();
    }

    // --- isShellCommand ---

    @Test
    void testIsShellCommand_withBangPrefix() {
        assertThat(InputHandler.isShellCommand("!ls")).isTrue();
    }

    @Test
    void testIsShellCommand_withBangAndArgs() {
        assertThat(InputHandler.isShellCommand("!ls -la")).isTrue();
    }

    @Test
    void testIsShellCommand_withLeadingWhitespace() {
        assertThat(InputHandler.isShellCommand("  !pwd")).isTrue();
    }

    @Test
    void testIsShellCommand_normalInput() {
        assertThat(InputHandler.isShellCommand("hello world")).isFalse();
    }

    @Test
    void testIsShellCommand_null() {
        assertThat(InputHandler.isShellCommand(null)).isFalse();
    }

    @Test
    void testIsShellCommand_blank() {
        assertThat(InputHandler.isShellCommand("  ")).isFalse();
    }

    @Test
    void testIsShellCommand_slashCommand() {
        assertThat(InputHandler.isShellCommand("/help")).isFalse();
    }

    // --- parseSlashCommand ---

    @Test
    void testParseSlashCommand_simpleCommand() {
        String[] result = InputHandler.parseSlashCommand("/help");
        assertThat(result[0]).isEqualTo("help");
        assertThat(result[1]).isEmpty();
    }

    @Test
    void testParseSlashCommand_commandWithArgs() {
        String[] result = InputHandler.parseSlashCommand("/model claude-opus-4-20250514");
        assertThat(result[0]).isEqualTo("model");
        assertThat(result[1]).isEqualTo("claude-opus-4-20250514");
    }

    @Test
    void testParseSlashCommand_commandWithMultipleArgs() {
        String[] result = InputHandler.parseSlashCommand("/compact summarize everything");
        assertThat(result[0]).isEqualTo("compact");
        assertThat(result[1]).isEqualTo("summarize everything");
    }

    @Test
    void testParseSlashCommand_notSlashCommand() {
        assertThatThrownBy(() -> InputHandler.parseSlashCommand("hello"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Not a slash command");
    }

    @Test
    void testParseSlashCommand_withLeadingWhitespace() {
        String[] result = InputHandler.parseSlashCommand("  /exit");
        assertThat(result[0]).isEqualTo("exit");
        assertThat(result[1]).isEmpty();
    }

    // --- parseShellCommand ---

    @Test
    void testParseShellCommand_simpleCommand() {
        String result = InputHandler.parseShellCommand("!ls");
        assertThat(result).isEqualTo("ls");
    }

    @Test
    void testParseShellCommand_commandWithArgs() {
        String result = InputHandler.parseShellCommand("!ls -la /tmp");
        assertThat(result).isEqualTo("ls -la /tmp");
    }

    @Test
    void testParseShellCommand_notShellCommand() {
        assertThatThrownBy(() -> InputHandler.parseShellCommand("hello"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Not a shell command");
    }

    @Test
    void testParseShellCommand_withLeadingWhitespace() {
        String result = InputHandler.parseShellCommand("  !pwd");
        assertThat(result).isEqualTo("pwd");
    }

    // --- Edge cases ---

    @Test
    void testSlashCommandOnly() {
        String[] result = InputHandler.parseSlashCommand("/");
        assertThat(result[0]).isEmpty();
        assertThat(result[1]).isEmpty();
    }

    @Test
    void testShellCommandOnly() {
        String result = InputHandler.parseShellCommand("!");
        assertThat(result).isEmpty();
    }
}
