package com.claudecode.context.prompt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class EnvironmentPromptTest {

    @TempDir
    Path tempDir;

    @Test
    void testBuild() {
        var result = EnvironmentPrompt.build(tempDir, true);
        assertThat(result).contains("Platform:");
        assertThat(result).contains("Shell:");
        assertThat(result).contains("Working directory:");
        assertThat(result).contains("Is git repository: true");
    }

    @Test
    void testBuildNotGitRepo() {
        var result = EnvironmentPrompt.build(tempDir, false);
        assertThat(result).contains("Is git repository: false");
    }
}
