package com.claudecode.tools.file;

/**
 * Input record for FileWriteTool.
 */
public record FileWriteInput(
        String filePath,
        String content
) {
    public FileWriteInput {
        if (filePath == null || filePath.isBlank()) {
            throw new IllegalArgumentException("filePath must not be null or blank");
        }
        if (content == null) {
            throw new IllegalArgumentException("content must not be null");
        }
    }
}
