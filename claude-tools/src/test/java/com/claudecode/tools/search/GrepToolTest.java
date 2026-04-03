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

class GrepToolTest {

    private GrepTool grepTool;
    private ToolContext context;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        grepTool = new GrepTool();
        context = new ToolContext(null, tempDir.toString(), null, null, null);
    }

    @Test
    void nameIsGrep() {
        assertThat(grepTool.name()).isEqualTo("Grep");
    }

    @Test
    void isReadOnly() {
        assertThat(grepTool.isReadOnly(new GrepInput("test"))).isTrue();
    }

    @Test
    void isConcurrencySafe() {
        assertThat(grepTool.isConcurrencySafe(new GrepInput("test"))).isTrue();
    }

    @Test
    void searchContentInFiles() throws IOException {
        Files.writeString(tempDir.resolve("a.txt"), "Hello World\nfoo bar\n");
        Files.writeString(tempDir.resolve("b.txt"), "Goodbye World\nbaz qux\n");

        GrepInput input = new GrepInput("World", tempDir.toString(), null, "files_with_matches", null);
        ToolResult<String> result = grepTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("a.txt");
        assertThat(result.data()).contains("b.txt");
    }

    @Test
    void searchContentModeShowsLines() throws IOException {
        Files.writeString(tempDir.resolve("code.txt"), "line1 match\nline2 no\nline3 match\n");

        GrepInput input = new GrepInput("match", tempDir.toString(), null, "content", null);
        ToolResult<String> result = grepTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("1:line1 match");
        assertThat(result.data()).contains("3:line3 match");
    }

    @Test
    void searchCountMode() throws IOException {
        Files.writeString(tempDir.resolve("count.txt"), "aaa\naaa\nbbb\n");

        GrepInput input = new GrepInput("aaa", tempDir.toString(), null, "count", null);
        ToolResult<String> result = grepTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains(":2");
    }

    @Test
    void searchWithGlobFilter() throws IOException {
        Files.writeString(tempDir.resolve("include.java"), "pattern here\n");
        Files.writeString(tempDir.resolve("exclude.txt"), "pattern here too\n");

        GrepInput input = new GrepInput("pattern", tempDir.toString(), "*.java",
                "files_with_matches", null);
        ToolResult<String> result = grepTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("include.java");
        assertThat(result.data()).doesNotContain("exclude.txt");
    }

    @Test
    void noMatchesReturnsMessage() {
        GrepInput input = new GrepInput("nonexistent_pattern_xyz", tempDir.toString());
        ToolResult<String> result = grepTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("No matches");
    }

    @Test
    void searchSingleFile() throws IOException {
        Path file = tempDir.resolve("single.txt");
        Files.writeString(file, "found it\nnot this\nfound again\n");

        GrepInput input = new GrepInput("found", file.toString(), null, "content", null);
        ToolResult<String> result = grepTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("1:found it");
        assertThat(result.data()).contains("3:found again");
    }

    @Test
    void parseInputFromJson() {
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var json = mapper.createObjectNode();
        json.put("pattern", "test.*pattern");
        json.put("path", "/some/dir");
        json.put("glob", "*.java");
        json.put("output_mode", "content");
        json.put("head_limit", 50);

        GrepInput parsed = grepTool.parseInput(json);
        assertThat(parsed.pattern()).isEqualTo("test.*pattern");
        assertThat(parsed.path()).isEqualTo("/some/dir");
        assertThat(parsed.glob()).isEqualTo("*.java");
        assertThat(parsed.outputMode()).isEqualTo("content");
        assertThat(parsed.headLimit()).isEqualTo(50);
    }
}
