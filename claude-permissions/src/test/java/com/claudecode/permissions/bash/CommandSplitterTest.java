package com.claudecode.permissions.bash;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CommandSplitterTest {

    @Test
    void singleCommand() {
        assertThat(CommandSplitter.split("ls -la"))
                .containsExactly("ls -la");
    }

    @Test
    void andOperator() {
        assertThat(CommandSplitter.split("cd src && ls"))
                .containsExactly("cd src", "ls");
    }

    @Test
    void orOperator() {
        assertThat(CommandSplitter.split("cmd1 || cmd2"))
                .containsExactly("cmd1", "cmd2");
    }

    @Test
    void pipeOperator() {
        assertThat(CommandSplitter.split("grep foo | wc -l"))
                .containsExactly("grep foo", "wc -l");
    }

    @Test
    void semicolonOperator() {
        assertThat(CommandSplitter.split("echo hello ; echo world"))
                .containsExactly("echo hello", "echo world");
    }

    @Test
    void quotedOperatorsNotSplit() {
        assertThat(CommandSplitter.split("echo 'a && b'"))
                .containsExactly("echo 'a && b'");
    }

    @Test
    void doubleQuotedOperatorsNotSplit() {
        assertThat(CommandSplitter.split("echo \"a || b\""))
                .containsExactly("echo \"a || b\"");
    }

    @Test
    void multipleOperators() {
        assertThat(CommandSplitter.split("a && b || c ; d"))
                .containsExactly("a", "b", "c", "d");
    }

    @Test
    void nullReturnsEmpty() {
        assertThat(CommandSplitter.split(null)).isEmpty();
    }

    @Test
    void blankReturnsEmpty() {
        assertThat(CommandSplitter.split("   ")).isEmpty();
    }

    @Test
    void trailingOperator() {
        assertThat(CommandSplitter.split("ls &&"))
                .containsExactly("ls");
    }
}
