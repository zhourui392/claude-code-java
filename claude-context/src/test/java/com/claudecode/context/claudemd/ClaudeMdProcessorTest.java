package com.claudecode.context.claudemd;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ClaudeMdProcessorTest {

    @TempDir
    Path tempDir;

    @Test
    void testPlainContent() {
        var content = "Hello, this is plain content.\nLine 2.";
        var result = ClaudeMdProcessor.process(content, tempDir);
        assertThat(result).isEqualTo("Hello, this is plain content.\nLine 2.");
    }

    @Test
    void testEmptyContent() {
        assertThat(ClaudeMdProcessor.process("", tempDir)).isEmpty();
        assertThat(ClaudeMdProcessor.process(null, tempDir)).isEmpty();
    }

    @Test
    void testIfFileExistsTrue() throws IOException {
        Files.writeString(tempDir.resolve("build.gradle"), "plugins {}");
        var content = """
            Before.
            @if-file-exists build.gradle
            Gradle project detected.
            """;
        var result = ClaudeMdProcessor.process(content, tempDir);
        assertThat(result).contains("Before.");
        assertThat(result).contains("Gradle project detected.");
    }

    @Test
    void testIfFileExistsFalse() {
        var content = """
            Before.
            @if-file-exists nonexistent.txt
            This should not appear.
            """;
        var result = ClaudeMdProcessor.process(content, tempDir);
        assertThat(result).contains("Before.");
        assertThat(result).doesNotContain("This should not appear.");
    }

    @Test
    void testIfEnvTrue() {
        // PATH should always be set
        var content = """
            @if-env PATH
            PATH is set.
            """;
        var result = ClaudeMdProcessor.process(content, tempDir);
        assertThat(result).contains("PATH is set.");
    }

    @Test
    void testIfEnvFalse() {
        var content = """
            @if-env CLAUDE_NONEXISTENT_VAR_XYZ123
            Should not appear.
            """;
        var result = ClaudeMdProcessor.process(content, tempDir);
        assertThat(result).doesNotContain("Should not appear.");
    }

    @Test
    void testIfCommandAvailableTrue() {
        // "echo" should be available on any system
        var content = """
            @if-command-available echo
            Echo is available.
            """;
        var result = ClaudeMdProcessor.process(content, tempDir);
        assertThat(result).contains("Echo is available.");
    }

    @Test
    void testIfCommandAvailableFalse() {
        var content = """
            @if-command-available nonexistent_command_xyz123
            Should not appear.
            """;
        var result = ClaudeMdProcessor.process(content, tempDir);
        assertThat(result).doesNotContain("Should not appear.");
    }

    @Test
    void testMultipleConditions() throws IOException {
        Files.writeString(tempDir.resolve("pom.xml"), "<project/>");
        var content = """
            Base content.
            @if-file-exists pom.xml
            Maven project.
            @if-file-exists build.gradle
            Gradle project.
            """;
        var result = ClaudeMdProcessor.process(content, tempDir);
        assertThat(result).contains("Base content.");
        assertThat(result).contains("Maven project.");
        assertThat(result).doesNotContain("Gradle project.");
    }

    @Test
    void testMixedContentAndConditions() throws IOException {
        Files.writeString(tempDir.resolve("README.md"), "# Project");
        var content = """
            Always shown.
            @if-file-exists README.md
            Has README.
            More always shown.""";
        var result = ClaudeMdProcessor.process(content, tempDir);
        assertThat(result).contains("Always shown.");
        assertThat(result).contains("Has README.");
        assertThat(result).contains("More always shown.");
    }
}
