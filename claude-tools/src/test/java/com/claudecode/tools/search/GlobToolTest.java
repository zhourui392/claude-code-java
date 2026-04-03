package com.claudecode.tools.search;

import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class GlobToolTest {

    private GlobTool globTool;
    private ToolContext context;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        globTool = new GlobTool();
        context = new ToolContext(null, tempDir.toString(), null, null, null);
    }

    @Test
    void nameIsGlob() {
        assertThat(globTool.name()).isEqualTo("Glob");
    }

    @Test
    void isReadOnly() {
        assertThat(globTool.isReadOnly(new GlobInput("*.txt"))).isTrue();
    }

    @Test
    void isConcurrencySafe() {
        assertThat(globTool.isConcurrencySafe(new GlobInput("*.txt"))).isTrue();
    }

    @Test
    void matchSimplePattern() throws IOException {
        Files.writeString(tempDir.resolve("file1.txt"), "content1");
        Files.writeString(tempDir.resolve("file2.txt"), "content2");
        Files.writeString(tempDir.resolve("file3.java"), "content3");

        GlobInput input = new GlobInput("*.txt", tempDir.toString());
        ToolResult<String> result = globTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("file1.txt");
        assertThat(result.data()).contains("file2.txt");
        assertThat(result.data()).doesNotContain("file3.java");
    }

    @Test
    void matchRecursivePattern() throws IOException {
        Path subDir = tempDir.resolve("sub");
        Files.createDirectories(subDir);
        Files.writeString(tempDir.resolve("top.java"), "top");
        Files.writeString(subDir.resolve("deep.java"), "deep");

        GlobInput input = new GlobInput("**.java", tempDir.toString());
        ToolResult<String> result = globTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("top.java");
        assertThat(result.data()).contains("deep.java");
    }

    @Test
    void noMatchesReturnsMessage() {
        GlobInput input = new GlobInput("*.xyz", tempDir.toString());
        ToolResult<String> result = globTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("No files matched");
    }

    @Test
    void invalidDirectoryReturnsError() {
        GlobInput input = new GlobInput("*.txt", tempDir.resolve("nonexistent").toString());
        ToolResult<String> result = globTool.execute(input, context, p -> {});

        assertThat(result.isError()).isTrue();
        assertThat(result.data()).contains("Directory not found");
    }

    @Test
    void usesContextCwdWhenPathNotProvided() throws IOException {
        Files.writeString(tempDir.resolve("inCwd.txt"), "hello");

        GlobInput input = new GlobInput("*.txt");
        ToolResult<String> result = globTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("inCwd.txt");
    }

    @Test
    void parseInputFromJson() {
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var json = mapper.createObjectNode();
        json.put("pattern", "**/*.java");
        json.put("path", "/some/dir");

        GlobInput parsed = globTool.parseInput(json);
        assertThat(parsed.pattern()).isEqualTo("**/*.java");
        assertThat(parsed.path()).isEqualTo("/some/dir");
    }
}
