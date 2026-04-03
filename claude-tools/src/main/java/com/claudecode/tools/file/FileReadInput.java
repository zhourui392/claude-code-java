package com.claudecode.tools.file;

/**
 * Input record for FileReadTool.
 */
public record FileReadInput(
        String filePath,
        Integer offset,
        Integer limit
) {
    public FileReadInput {
        if (filePath == null || filePath.isBlank()) {
            throw new IllegalArgumentException("filePath must not be null or blank");
        }
    }

    public FileReadInput(String filePath) {
        this(filePath, null, null);
    }
}
