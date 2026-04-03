package com.claudecode.tools.file;

import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class FileWriteToolTest {

    private FileWriteTool fileWriteTool;
    private ToolContext context;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        fileWriteTool = new FileWriteTool();
        context = new ToolContext(null, tempDir.toString(), null, null, null);
    }

    @Test
    void nameIsWrite() {
        assertThat(fileWriteTool.name()).isEqualTo("Write");
    }

    @Test
    void createNewFile() throws IOException {
        Path file = tempDir.resolve("new_file.txt");
        FileWriteInput input = new FileWriteInput(file.toString(), "Hello, World!");

        ToolResult<String> result = fileWriteTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("Created");
        assertThat(Files.readString(file)).isEqualTo("Hello, World!");
    }

    @Test
    void overwriteExistingFile() throws IOException {
        Path file = tempDir.resolve("existing.txt");
        Files.writeString(file, "old content");

        FileWriteInput input = new FileWriteInput(file.toString(), "new content");
        ToolResult<String> result = fileWriteTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("Updated");
        assertThat(Files.readString(file)).isEqualTo("new content");
    }

    @Test
    void createFileWithParentDirectories() throws IOException {
        Path file = tempDir.resolve("sub/dir/deep.txt");
        FileWriteInput input = new FileWriteInput(file.toString(), "deep content");

        ToolResult<String> result = fileWriteTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("Created");
        assertThat(Files.readString(file)).isEqualTo("deep content");
    }

    @Test
    void isNotReadOnly() {
        FileWriteInput input = new FileWriteInput("/test.txt", "content");
        assertThat(fileWriteTool.isReadOnly(input)).isFalse();
    }

    @Test
    void parseInputFromJson() {
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var json = mapper.createObjectNode();
        json.put("file_path", "/test/file.txt");
        json.put("content", "file content");

        FileWriteInput parsed = fileWriteTool.parseInput(json);
        assertThat(parsed.filePath()).isEqualTo("/test/file.txt");
        assertThat(parsed.content()).isEqualTo("file content");
    }
}
