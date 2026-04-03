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

class FileEditToolTest {

    private FileEditTool fileEditTool;
    private ToolContext context;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        fileEditTool = new FileEditTool();
        context = new ToolContext(null, tempDir.toString(), null, null, null);
    }

    @Test
    void nameIsEdit() {
        assertThat(fileEditTool.name()).isEqualTo("Edit");
    }

    @Test
    void replaceSingleOccurrence() throws IOException {
        Path file = tempDir.resolve("single.txt");
        Files.writeString(file, "Hello World");

        FileEditInput input = new FileEditInput(file.toString(), "World", "Java", false);
        ToolResult<String> result = fileEditTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(Files.readString(file)).isEqualTo("Hello Java");
        assertThat(result.data()).contains("1 occurrence");
    }

    @Test
    void replaceAllOccurrences() throws IOException {
        Path file = tempDir.resolve("multi.txt");
        Files.writeString(file, "foo bar foo baz foo");

        FileEditInput input = new FileEditInput(file.toString(), "foo", "qux", true);
        ToolResult<String> result = fileEditTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(Files.readString(file)).isEqualTo("qux bar qux baz qux");
        assertThat(result.data()).contains("3 occurrence");
    }

    @Test
    void oldStringNotFoundReturnsError() throws IOException {
        Path file = tempDir.resolve("notfound.txt");
        Files.writeString(file, "Hello World");

        FileEditInput input = new FileEditInput(file.toString(), "xyz", "abc", false);
        ToolResult<String> result = fileEditTool.execute(input, context, p -> {});

        assertThat(result.isError()).isTrue();
        assertThat(result.data()).contains("not found");
    }

    @Test
    void multipleOccurrencesWithoutReplaceAllReturnsError() throws IOException {
        Path file = tempDir.resolve("ambiguous.txt");
        Files.writeString(file, "foo bar foo");

        FileEditInput input = new FileEditInput(file.toString(), "foo", "baz", false);
        ToolResult<String> result = fileEditTool.execute(input, context, p -> {});

        assertThat(result.isError()).isTrue();
        assertThat(result.data()).contains("2 times");
    }

    @Test
    void oldStringEqualsNewStringValidationError() {
        FileEditInput input = new FileEditInput("/test.txt", "same", "same", false);
        ValidationResult result = fileEditTool.validateInput(input, context);

        assertThat(result).isInstanceOf(ValidationResult.Invalid.class);
        assertThat(((ValidationResult.Invalid) result).message()).contains("must be different");
    }

    @Test
    void fileNotFoundReturnsError() {
        FileEditInput input = new FileEditInput(
                tempDir.resolve("ghost.txt").toString(), "a", "b", false);
        ToolResult<String> result = fileEditTool.execute(input, context, p -> {});

        assertThat(result.isError()).isTrue();
        assertThat(result.data()).contains("File not found");
    }

    @Test
    void isNotReadOnly() {
        FileEditInput input = new FileEditInput("/test.txt", "old", "new", false);
        assertThat(fileEditTool.isReadOnly(input)).isFalse();
    }

    @Test
    void parseInputFromJson() {
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var json = mapper.createObjectNode();
        json.put("file_path", "/test.txt");
        json.put("old_string", "old");
        json.put("new_string", "new");
        json.put("replace_all", true);

        FileEditInput parsed = fileEditTool.parseInput(json);
        assertThat(parsed.filePath()).isEqualTo("/test.txt");
        assertThat(parsed.oldString()).isEqualTo("old");
        assertThat(parsed.newString()).isEqualTo("new");
        assertThat(parsed.replaceAll()).isTrue();
    }
}
