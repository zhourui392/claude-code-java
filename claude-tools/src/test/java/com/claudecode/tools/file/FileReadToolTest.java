package com.claudecode.tools.file;

import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import com.claudecode.core.tool.ValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class FileReadToolTest {

    private FileReadTool fileReadTool;
    private ToolContext context;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        fileReadTool = new FileReadTool();
        context = new ToolContext(null, tempDir.toString(), null, null, null);
    }

    @Test
    void nameIsRead() {
        assertThat(fileReadTool.name()).isEqualTo("Read");
    }

    @Test
    void isReadOnly() {
        assertThat(fileReadTool.isReadOnly(new FileReadInput("/test"))).isTrue();
    }

    @Test
    void isConcurrencySafe() {
        assertThat(fileReadTool.isConcurrencySafe(new FileReadInput("/test"))).isTrue();
    }

    @Test
    void readFileWithLineNumbers() throws IOException {
        Path file = tempDir.resolve("test.txt");
        Files.writeString(file, "line1\nline2\nline3\n");

        FileReadInput input = new FileReadInput(file.toString());
        ToolResult<String> result = fileReadTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("1\tline1");
        assertThat(result.data()).contains("2\tline2");
        assertThat(result.data()).contains("3\tline3");
    }

    @Test
    void readFileWithOffset() throws IOException {
        Path file = tempDir.resolve("offset.txt");
        Files.writeString(file, "line1\nline2\nline3\nline4\nline5\n");

        FileReadInput input = new FileReadInput(file.toString(), 2, null);
        ToolResult<String> result = fileReadTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        // Offset 2 means start at line index 2 (3rd line), line number 3
        assertThat(result.data()).contains("3\tline3");
        assertThat(result.data()).doesNotContain("1\tline1");
        assertThat(result.data()).doesNotContain("2\tline2");
    }

    @Test
    void readFileWithLimit() throws IOException {
        Path file = tempDir.resolve("limit.txt");
        Files.writeString(file, "line1\nline2\nline3\nline4\nline5\n");

        FileReadInput input = new FileReadInput(file.toString(), 0, 2);
        ToolResult<String> result = fileReadTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("1\tline1");
        assertThat(result.data()).contains("2\tline2");
        assertThat(result.data()).doesNotContain("3\tline3");
    }

    @Test
    void readFileWithOffsetAndLimit() throws IOException {
        Path file = tempDir.resolve("both.txt");
        Files.writeString(file, "line1\nline2\nline3\nline4\nline5\n");

        FileReadInput input = new FileReadInput(file.toString(), 1, 2);
        ToolResult<String> result = fileReadTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("2\tline2");
        assertThat(result.data()).contains("3\tline3");
        assertThat(result.data()).doesNotContain("1\tline1");
        assertThat(result.data()).doesNotContain("4\tline4");
    }

    @Test
    void readMissingFileReturnsError() {
        FileReadInput input = new FileReadInput(tempDir.resolve("nonexistent.txt").toString());
        ToolResult<String> result = fileReadTool.execute(input, context, p -> {});

        assertThat(result.isError()).isTrue();
        assertThat(result.data()).contains("File not found");
    }

    @Test
    void readDirectoryReturnsError() {
        FileReadInput input = new FileReadInput(tempDir.toString());
        ToolResult<String> result = fileReadTool.execute(input, context, p -> {});

        assertThat(result.isError()).isTrue();
        assertThat(result.data()).contains("directory");
    }

    @Test
    void validateBlockedDevicePath() {
        FileReadInput input = new FileReadInput("/dev/zero");
        ValidationResult result = fileReadTool.validateInput(input, context);

        assertThat(result).isInstanceOf(ValidationResult.Invalid.class);
        assertThat(((ValidationResult.Invalid) result).message()).contains("Blocked");
    }

    @Test
    void validateNonAbsolutePath() {
        FileReadInput input = new FileReadInput("relative/path.txt");
        ValidationResult result = fileReadTool.validateInput(input, context);

        assertThat(result).isInstanceOf(ValidationResult.Invalid.class);
        assertThat(((ValidationResult.Invalid) result).message()).contains("absolute");
    }

    @Test
    void validateAbsolutePathSucceeds() {
        FileReadInput input = new FileReadInput("/absolute/path.txt");
        ValidationResult result = fileReadTool.validateInput(input, context);

        assertThat(result).isInstanceOf(ValidationResult.Valid.class);
    }
}
