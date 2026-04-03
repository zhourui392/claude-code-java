package com.claudecode.tools.file;

/**
 * Input record for FileEditTool.
 */
public record FileEditInput(
        String filePath,
        String oldString,
        String newString,
        boolean replaceAll
) {
    public FileEditInput {
        if (filePath == null || filePath.isBlank()) {
            throw new IllegalArgumentException("filePath must not be null or blank");
        }
        if (oldString == null) {
            throw new IllegalArgumentException("oldString must not be null");
        }
        if (newString == null) {
            throw new IllegalArgumentException("newString must not be null");
        }
    }
}
